package nl.hospimc.world;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import nl.hospimc.registry.ModItems;

import java.util.Map;

/**
 * Gives hostile overworld mobs a hospital theme the moment they first load: a themed name (shown when
 * you look at them), hospital clothes on zombies and skeletons, and resource-pack skins for creepers,
 * spiders and witches. About 1 in 60 is a rare variant: bigger (if there is room), tougher, with a gold name, and it drops
 * Patient Files and sometimes a key item when a player kills it. Each mob is only rolled once.
 * The gold name only shows while you can see the mob, never through walls (MobRendererMixin).
 */
public final class ThemedMobs {
    public static final String RARE = "hospimc_rare";
    private static final String STAR = "★ ";
    private static final String ROLLED = "hospimc_rolled";
    private static final float RARE_CHANCE = 1f / 60f;
    private static final float RARE_SCALE = 1.3f;

    /** entity id → {normal name, rare name} */
    private static final Map<String, String[]> NAMES = Map.ofEntries(
            Map.entry("zombie", new String[]{"Delirious Patient", "Escaped Patient"}),
            Map.entry("zombie_villager", new String[]{"Confused Outpatient", "Patient Zero"}),
            Map.entry("husk", new String[]{"Dehydrated Patient", "Heatstroke Case"}),
            Map.entry("drowned", new String[]{"Near-Drowning Case", "Hypothermia Case"}),
            Map.entry("skeleton", new String[]{"Bone Density Case", "Anatomy Lab Skeleton"}),
            Map.entry("stray", new String[]{"Frostbite Case", "Frozen Cadaver"}),
            Map.entry("bogged", new String[]{"Swamp Fever Case", "Mouldy Specimen"}),
            Map.entry("creeper", new String[]{"Code Red", "Mass Casualty Event"}),
            Map.entry("spider", new String[]{"Lab Spider", "Escaped Lab Specimen"}),
            Map.entry("cave_spider", new String[]{"Venom Sample", "Antivenom Donor"}),
            Map.entry("witch", new String[]{"Quack Doctor", "Homeopath"}),
            Map.entry("enderman", new String[]{"Sleepwalker", "Night-Shift Ghost"}),
            Map.entry("slime", new String[]{"Mucus Sample", "Giant Phlegm"}),
            Map.entry("phantom", new String[]{"Insomniac", "36-Hour Shift"}),
            Map.entry("silverfish", new String[]{"Head Lice", "Super Lice"}),
            Map.entry("pillager", new String[]{"Pharma Rep", "Big Pharma"}),
            Map.entry("vindicator", new String[]{"Hospital Administrator", "Chief Financial Officer"}),
            Map.entry("evoker", new String[]{"Insurance Assessor", "Health Insurance CEO"}));

    private ThemedMobs() {}

    public static void init() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (!(entity instanceof Mob mob) || !(entity instanceof Enemy) || level.dimension() != Level.OVERWORLD) return;
            if (mob.entityTags().stream().anyMatch(t -> t.startsWith("hospimc_"))) return; // rolled, examiners, night shift
            mob.addTag(ROLLED);
            String[] names = NAMES.get(BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getPath());
            if (names == null || mob.hasCustomName()) return;
            boolean rare = !mob.isBaby() && level.getRandom().nextFloat() < RARE_CHANCE;
            if (rare) {
                mob.addTag(RARE);
                mob.setCustomName(Component.literal(STAR + names[1]).withStyle(ChatFormatting.GOLD));
                mob.setCustomNameVisible(true);
                if (fitsAt(level, mob, RARE_SCALE)) scale(mob, Attributes.SCALE, RARE_SCALE);
                scale(mob, Attributes.MAX_HEALTH, 2.0);
                mob.setHealth(mob.getMaxHealth());
            } else {
                mob.setCustomName(Component.literal(names[0]));
                mob.setCustomNameVisible(false);
            }
            dress(mob, rare);
            Kerstwacht.maybeGiveHat(mob);
        });

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (!entity.entityTags().contains(RARE) || !(entity.level() instanceof ServerLevel level)) return;
            if (nl.hospimc.helper.Helpers.killer(source, entity) == null) return;
            var r = level.getRandom();
            Block.popResource(level, entity.blockPosition(), new ItemStack(ModItems.PATIENT_FILE, 1 + r.nextInt(2)));
            float roll = r.nextFloat();
            if (roll < 0.05f) Block.popResource(level, entity.blockPosition(), new ItemStack(ModItems.RIZIV_NUMBER));
            else if (roll < 0.20f) Block.popResource(level, entity.blockPosition(), new ItemStack(ModItems.TRAINING_POSITION));
        });
    }

    /** Recognised by its name, because clients don't know a mob's tags. */
    public static boolean isRare(Mob mob) {
        return mob.getCustomName() != null && mob.getCustomName().getString().startsWith(STAR);
    }

    /**
     * Whether the mob has room to be this many times its size where it stands. The game picked the spot for its
     * normal size, so in a 2-block-high cave a bigger one would have its head in the ceiling and suffocate.
     */
    private static boolean fitsAt(ServerLevel level, Mob mob, float factor) {
        if (mob.isPassenger()) return false;
        AABB box = mob.getDimensions(mob.getPose()).scale(factor).makeBoundingBox(mob.position());
        // This runs while chunks load: asking for a neighbour that isn't there yet could hang the server.
        AABB around = box.inflate(1);
        for (int x = SectionPos.blockToSectionCoord(around.minX); x <= SectionPos.blockToSectionCoord(around.maxX); x++)
            for (int z = SectionPos.blockToSectionCoord(around.minZ); z <= SectionPos.blockToSectionCoord(around.maxZ); z++)
                if (level.getChunkSource().getChunkNow(x, z) == null) return false;
        return level.noCollision(mob, box);
    }

    private static void scale(Mob mob, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attr, double factor) {
        AttributeInstance a = mob.getAttribute(attr);
        if (a != null) a.setBaseValue(a.getBaseValue() * factor);
    }

    /** Patients wear gowns; rare ones are dressed as (fake) staff. Clothes never drop, except the rare gown. */
    private static void dress(Mob mob, boolean rare) {
        if (mob instanceof Zombie) {
            wear(mob, EquipmentSlot.CHEST, ModItems.PATIENT_GOWN, rare ? 0.25f : 0f);
            if (rare) wear(mob, EquipmentSlot.HEAD, ModItems.SURGICAL_CAP, 0f);
        } else if (mob instanceof AbstractSkeleton) {
            if (rare) {
                wear(mob, EquipmentSlot.HEAD, ModItems.SCRUB_CAP, 0f);
                wear(mob, EquipmentSlot.CHEST, ModItems.WHITE_COAT, 0f);
            } else if (mob.getRandom().nextBoolean()) {
                wear(mob, EquipmentSlot.CHEST, ModItems.PATIENT_GOWN, 0f);
            }
        }
    }

    private static void wear(Mob mob, EquipmentSlot slot, Item item, float dropChance) {
        if (!mob.getItemBySlot(slot).isEmpty()) return;
        mob.setItemSlot(slot, new ItemStack(item));
        mob.setDropChance(slot, dropChance);
    }
}
