package nl.hospimc.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

import java.util.HashMap;
import java.util.Map;

/**
 * Loot tier of a weapon, shown as the first tooltip line ("★★★ Rare").
 * Common to Epic follow the item's vanilla rarity; Legendary is set by hand for the class ultimates
 * (vanilla has no Legendary rarity, so those items are Epic underneath and get a gold name here).
 */
public enum GearTier {
    COMMON("Common", ChatFormatting.WHITE, 1, "Standard issue"),
    UNCOMMON("Uncommon", ChatFormatting.YELLOW, 2, "Slightly sterilised"),
    RARE("Rare", ChatFormatting.AQUA, 3, "Signed out from the supply room"),
    EPIC("Epic", ChatFormatting.LIGHT_PURPLE, 4, "Hospital property. Do not remove."),
    LEGENDARY("Legendary", ChatFormatting.GOLD, 5, "Mentioned by name in the department's Christmas speech");

    private static final Map<Item, GearTier> OVERRIDES = new HashMap<>();

    public final String label;
    public final ChatFormatting color;
    public final int stars;
    public final String flavour;

    GearTier(String label, ChatFormatting color, int stars, String flavour) {
        this.label = label;
        this.color = color;
        this.stars = stars;
        this.flavour = flavour;
    }

    /** Marks an item with a tier that its vanilla rarity can't express (Legendary). */
    public static Item set(Item item, GearTier tier) {
        OVERRIDES.put(item, tier);
        return item;
    }

    public static GearTier of(Item item) {
        GearTier t = OVERRIDES.get(item);
        if (t != null) return t;
        Rarity r = item.components().getOrDefault(DataComponents.RARITY, Rarity.COMMON);
        return switch (r) {
            case COMMON -> COMMON;
            case UNCOMMON -> UNCOMMON;
            case RARE -> RARE;
            case EPIC -> EPIC;
        };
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
