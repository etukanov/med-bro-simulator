package nl.hospimc.gear;

import net.minecraft.resources.Identifier;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import nl.hospimc.HospiMC;
import org.jspecify.annotations.Nullable;

/** One of the extra inventory slots: trinket (0, 1) or backpack (2). Added to the inventory screen by InventoryMenuMixin. */
public class GearSlot extends Slot {
    public static final Identifier TRINKET_ICON = HospiMC.id("container/slot/trinket");
    public static final Identifier BACKPACK_ICON = HospiMC.id("container/slot/backpack");

    public GearSlot(Container gear, int slot, int x, int y) {
        super(gear, slot, x, y, Section.EQUIPMENT);
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return Gear.fits(container, getContainerSlot(), stack);
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    @Override
    public @Nullable Identifier getNoItemIcon() {
        return getContainerSlot() == Gear.BACKPACK ? BACKPACK_ICON : TRINKET_ICON;
    }
}
