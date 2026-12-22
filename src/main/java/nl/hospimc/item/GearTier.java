package nl.hospimc.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Loot tier of gear, shown as the first tooltip line ("★★★ Rare"). Rarer gear lasts longer; Legendary gear never breaks.
 * Common to Epic follow the item's vanilla rarity; Legendary is set by hand for the class ultimates and class sets
 * (vanilla has no Legendary rarity, so those items are Epic underneath and get a gold name here).
 */
public enum GearTier {
    COMMON("Common", ChatFormatting.WHITE, 1, "Standard issue", 250, 15, 200),
    UNCOMMON("Uncommon", ChatFormatting.YELLOW, 2, "Slightly sterilised", 500, 25, 500),
    RARE("Rare", ChatFormatting.AQUA, 3, "Signed out from the supply room", 1000, 40, 800),
    EPIC("Epic", ChatFormatting.LIGHT_PURPLE, 4, "Hospital property. Do not remove.", 2000, 60, 1200),
    LEGENDARY("Legendary", ChatFormatting.GOLD, 5, "Mentioned by name in the department's Christmas speech", 0, 0, 0);

    private static final Map<Item, GearTier> OVERRIDES = new HashMap<>();

    public final String label;
    public final ChatFormatting color;
    public final int stars;
    public final String flavour;
    /** Uses before a weapon breaks (0: never). */
    public final int weaponDurability;
    /** Armor durability per piece, times the vanilla slot factor (helmet 11, chest 16, legs 15, boots 13). Iron is 15, diamond 33. */
    public final int armorDurability;
    public final int shieldDurability;

    GearTier(String label, ChatFormatting color, int stars, String flavour, int weaponDurability, int armorDurability, int shieldDurability) {
        this.label = label;
        this.color = color;
        this.stars = stars;
        this.flavour = flavour;
        this.weaponDurability = weaponDurability;
        this.armorDurability = armorDurability;
        this.shieldDurability = shieldDurability;
    }

    /** Marks an item with a tier that its vanilla rarity can't express (Legendary). */
    public static Item set(Item item, GearTier tier) {
        OVERRIDES.put(item, tier);
        return item;
    }

    public static GearTier of(Item item) {
        GearTier t = OVERRIDES.get(item);
        if (t != null) return t;
        return of(item.components().getOrDefault(DataComponents.RARITY, Rarity.COMMON));
    }

    public static GearTier of(Rarity r) {
        return switch (r) {
            case COMMON -> COMMON;
            case UNCOMMON -> UNCOMMON;
            case RARE -> RARE;
            case EPIC -> EPIC;
        };
    }

    /** "Durability 480 / 1000, repair with Sterile Steel (anvil)", for gear that can break. Unbreakable gear gets vanilla's own line. */
    public static void durabilityLine(ItemStack stack, Consumer<Component> out) {
        if (!stack.isDamageableItem()) return;
        MutableComponent line = Component.literal("Durability " + (stack.getMaxDamage() - stack.getDamageValue()) + " / " + stack.getMaxDamage());
        var repair = stack.get(DataComponents.REPAIRABLE);
        if (repair != null && repair.items().size() > 0) {
            line.append(", repair with ");
            int shown = Math.min(3, repair.items().size());
            for (int i = 0; i < shown; i++) {
                if (i > 0) line.append(" / ");
                line.append(new ItemStack(repair.items().get(i)).getItemName());
            }
            line.append(" (anvil)");
        }
        out.accept(line.withStyle(ChatFormatting.DARK_GRAY));
    }

    /** "★★★☆☆ Rare" in the tier's colour. */
    public Component line() {
        return Component.literal("★".repeat(stars) + "☆".repeat(5 - stars) + " " + label).withStyle(color, ChatFormatting.BOLD);
    }

    /** The item's name, recoloured gold for Legendary (the other tiers already get their colour from vanilla rarity). */
    public static Component name(Item item, Component base) {
        if (of(item) != LEGENDARY) return base;
        MutableComponent c = base.copy();
        return c.withStyle(LEGENDARY.color);
    }
}
