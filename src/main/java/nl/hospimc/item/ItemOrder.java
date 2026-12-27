package nl.hospimc.item;

import net.fabricmc.fabric.api.tag.convention.v2.ConventionalItemTags;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import nl.hospimc.HospiMC;
import nl.hospimc.registry.ModItems;

import java.util.Comparator;

/**
 * Storage order: by type, then Common to Legendary like the creative tabs. Within that, items keep the order they were
 * registered in, which keeps armor sets, wood types and colors together.
 */
public final class ItemOrder {
    /** In storage order. */
    public enum Type { WEAPON, THROWABLE, ARMOR, TRINKET, BACKPACK, TOOL, MEDICATION, FOOD, LOOT, STUDY, KEY_ITEM, ORE_AND_METAL, HOSPITAL_BLOCK, BLOCK, OTHER }

    public static final Comparator<ItemStack> BY_TYPE = Comparator.comparing(ItemOrder::type)
            .thenComparing(s -> GearTier.of(s.getItem()))
            .thenComparing(s -> BuiltInRegistries.ITEM.getId(s.getItem()))
            .thenComparing(s -> s.getHoverName().getString())
            .thenComparing(s -> -s.getCount());

    public static Type type(ItemStack stack) {
        Item item = stack.getItem();
        return BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(HospiMC.MOD_ID) ? modType(item) : otherType(stack);
    }

    private static Type modType(Item item) {
        if (item instanceof BlockItem) return Type.HOSPITAL_BLOCK;
        if (ModItems.isGear(item)) return switch (ModItems.gearType(item)) {
            case WEAPON -> Type.WEAPON;
            case THROWABLE -> Type.THROWABLE;
            case ARMOR -> Type.ARMOR;
            case TRINKET -> Type.TRINKET;
            case BACKPACK -> Type.BACKPACK;
        };
        if (ModItems.MEDICATION.contains(item)) return Type.MEDICATION;
        if (item.components().has(DataComponents.FOOD)) return Type.FOOD;
        if (item instanceof ResourceItem) return Type.STUDY;
        if (item instanceof KeyItem) return Type.KEY_ITEM;
        return Type.LOOT; // klevertjes, invoices, ambulance prescriptions
    }

    /** Vanilla items and those of other mods. */
    private static Type otherType(ItemStack stack) {
        // Tools first: pickaxes and axes also count as weapons in vanilla.
        if (stack.is(ItemTags.PICKAXES) || stack.is(ItemTags.AXES) || stack.is(ItemTags.SHOVELS) || stack.is(ItemTags.HOES)) return Type.TOOL;
        if (stack.is(ItemTags.SWORDS) || stack.is(ItemTags.SPEARS) || stack.is(ItemTags.ARROWS)
                || stack.is(ConventionalItemTags.MELEE_WEAPON_TOOLS) || stack.is(ConventionalItemTags.RANGED_WEAPON_TOOLS)) return Type.WEAPON;
        if (stack.has(DataComponents.POTION_CONTENTS)) return Type.MEDICATION;
        if (stack.has(DataComponents.FOOD)) return Type.FOOD;
        if (stack.is(ConventionalItemTags.ORES) || stack.is(ConventionalItemTags.RAW_MATERIALS) || stack.is(ConventionalItemTags.INGOTS)
                || stack.is(ConventionalItemTags.NUGGETS) || stack.is(ConventionalItemTags.GEMS) || stack.is(ConventionalItemTags.DUSTS)
                || stack.is(Items.COAL) || stack.is(Items.CHARCOAL) || stack.is(Items.NETHERITE_SCRAP)) return Type.ORE_AND_METAL;
        if (stack.is(ConventionalItemTags.SEEDS)) return Type.OTHER; // block items in vanilla
        if (stack.getItem() instanceof BlockItem) return Type.BLOCK;
        if (stack.is(ConventionalItemTags.SHIELD_TOOLS)) return Type.ARMOR;
        var worn = stack.get(DataComponents.EQUIPPABLE);
        if (worn != null && worn.slot().isArmor() && stack.isDamageableItem()) return Type.ARMOR; // not saddles or horse armor
        if (stack.has(DataComponents.TOOL) || stack.isDamageableItem()) return Type.TOOL;
        return Type.OTHER;
    }

    private ItemOrder() {}
}
