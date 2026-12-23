package nl.hospimc.world;

import net.fabricmc.fabric.api.item.v1.DefaultItemComponentEvents;
import net.fabricmc.fabric.api.item.v1.EnchantmentEvents;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import nl.hospimc.HospiMC;
import nl.hospimc.career.Wallet;
import nl.hospimc.registry.ModItems;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * "Bijscholing": enchanting mod gear at the Lecture Hall's podium (level II and III).
 * Only the courses below exist, and the podium is the only way to put an enchantment on mod gear: enchanting tables,
 * books and /enchant refuse it. Damage and protection enchantments are left out on purpose, because they would undo
 * the balance between the five final classes. Paid in euros plus vanilla XP levels (Minecraft XP is for gear; career XP is for your rank).
 */
public final class Bijscholing {
    /** What the courses are called in the menu. */
    public static final String NAME = "Bijscholing";

    /** Course levels a level II Lecture Hall can teach; level III goes up to the maximum. */
    private static final int LEVEL_2_CAP = 2;

    /** Prices are per enchantment level: level 3 costs 3 times as much as level 1. */
    public enum Course {
        UNBREAKING(Enchantments.UNBREAKING, 3, 2, 150, 5, "Lasts longer. So does the course."),
        MENDING(Enchantments.MENDING, 1, 3, 1500, 30, "XP orbs repair it. Self-care, but for equipment."),
        RESPIRATION(Enchantments.RESPIRATION, 3, 2, 150, 5, "Breathe longer under water. Pneumologie hates this trick."),
        AQUA_AFFINITY(Enchantments.AQUA_AFFINITY, 1, 2, 200, 5, "Mine normally under water. For the hydrotherapy ward."),
        FEATHER_FALLING(Enchantments.FEATHER_FALLING, 4, 2, 150, 5, "Fall prevention, module 1: don't."),
        DEPTH_STRIDER(Enchantments.DEPTH_STRIDER, 3, 2, 150, 5, "Walk faster in water. Aquagym, reimbursed by the mutualiteit."),
        LOOTING(Enchantments.LOOTING, 3, 3, 400, 10, "More loot. Officially called 'billing optimisation'.");

        public final ResourceKey<Enchantment> key;
        public final int maxLevel;
        /** The Lecture Hall level that starts teaching it. */
        public final int hallLevel;
        private final int euros;
        private final int xpLevels;
        public final String joke;

        Course(ResourceKey<Enchantment> key, int maxLevel, int hallLevel, int euros, int xpLevels, String joke) {
            this.key = key;
            this.maxLevel = maxLevel;
            this.hallLevel = hallLevel;
            this.euros = euros;
            this.xpLevels = xpLevels;
            this.joke = joke;
        }

        public int euros(int level) { return euros * level; }

        public int xpLevels(int level) { return xpLevels * level; }

        public Holder<Enchantment> holder(ServerPlayer p) {
            return p.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
        }

        /** Whether this course makes sense for the item. Gear that never breaks has no use for Unbreaking and Mending. */
        public boolean fits(ItemStack stack) {
            var worn = stack.get(DataComponents.EQUIPPABLE);
            EquipmentSlot slot = worn == null ? null : worn.slot();
            return switch (this) {
                case UNBREAKING, MENDING -> stack.isDamageableItem();
                case RESPIRATION, AQUA_AFFINITY -> slot == EquipmentSlot.HEAD;
                case FEATHER_FALLING, DEPTH_STRIDER -> slot == EquipmentSlot.FEET;
                case LOOTING -> ModItems.gearType(stack.getItem()) == ModItems.GearType.WEAPON;
            };
        }
    }

    private Bijscholing() {}

    public static void init() {
        // The enchanting table shows nothing for mod gear; the event also refuses books on an anvil and /enchant.
        DefaultItemComponentEvents.MODIFY.register(ctx -> ctx.modify(Bijscholing::fromMod, (builder, item) -> builder.set(DataComponents.ENCHANTABLE, null)));
        EnchantmentEvents.ALLOW_ENCHANTING.register((enchantment, target, context) -> fromMod(target.getItem()) ? TriState.FALSE : TriState.DEFAULT);
    }

    public static boolean fromMod(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(HospiMC.MOD_ID);
    }

    /** Mod weapons and worn armor. Not trinkets, backpacks or throwables. */
    public static boolean isGear(ItemStack stack) {
        if (stack.isEmpty() || !fromMod(stack.getItem()) || !ModItems.isGear(stack.getItem())) return false;
        return switch (ModItems.gearType(stack.getItem())) {
            case WEAPON -> true;
            case ARMOR -> stack.has(DataComponents.EQUIPPABLE);
            default -> false;
        };
    }

    public static List<Course> coursesFor(ItemStack stack) {
        return Arrays.stream(Course.values()).filter(c -> c.fits(stack)).toList();
    }

    public static int level(ServerPlayer p, ItemStack stack, Course c) {
        return EnchantmentHelper.getItemEnchantmentLevel(c.holder(p), stack);
    }

    /** Why the next level of this course can't be followed, or null if it can. */
    public static String blocker(ServerPlayer p, UUID owner, ItemStack stack, Course c) {
        if (!isGear(stack) || !c.fits(stack)) return "This course isn't for that item.";
        int next = level(p, stack, c) + 1;
        if (next > c.maxLevel) return "Already fully trained.";
        int hall = Rooms.working(owner, Rooms.Room.LECTURE_HALL);
        if (hall < 1) return "The Lecture Hall isn't working.";
        int needed = Math.max(c.hallLevel, next > LEVEL_2_CAP ? 3 : 2);
        if (hall < needed) return "Needs a level " + Rooms.roman(needed) + " Lecture Hall.";
        if (!p.isCreative() && p.experienceLevel < c.xpLevels(next)) return "Needs " + c.xpLevels(next) + " XP levels (you have " + p.experienceLevel + ").";
        if (Wallet.balance(p) < c.euros(next)) return "Costs " + Wallet.format(c.euros(next)) + " (you have " + Wallet.format(Wallet.balance(p)) + ").";
        return null;
    }

    /** Puts the next level of the course on the item, paid by p. */
    public static boolean follow(ServerPlayer p, UUID owner, ItemStack stack, Course c) {
        String why = blocker(p, owner, stack, c);
        if (why != null) {
            p.sendOverlayMessage(Component.literal(why).withStyle(ChatFormatting.RED));
            return false;
        }
        int next = level(p, stack, c) + 1;
        if (!Wallet.spend(p, c.euros(next))) return false;
        if (!p.isCreative()) p.giveExperienceLevels(-c.xpLevels(next));
        EnchantmentHelper.updateEnchantments(stack, m -> m.set(c.holder(p), next));
        Advancements.grant(p, "bijscholing");
        p.level().playSound(null, p.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 1f, 1f);
        p.sendOverlayMessage(Component.literal("🎓 Certificate of attendance: ").append(stack.getHoverName()).append(" now has ")
                .append(Enchantment.getFullname(c.holder(p), next)).withStyle(ChatFormatting.GREEN));
        return true;
    }
}
