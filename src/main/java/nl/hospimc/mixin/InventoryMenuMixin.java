package nl.hospimc.mixin;

import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractCraftingMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import nl.hospimc.gear.Gear;
import nl.hospimc.gear.GearSlot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Adds the two trinket slots and the backpack slot to the survival inventory, in a column between the character
 * and the crafting grid (above the off-hand slot). They come after every vanilla slot (indexes 46-48), so
 * nothing in vanilla that counts slots by number moves.
 */
@Mixin(InventoryMenu.class)
public abstract class InventoryMenuMixin extends AbstractCraftingMenu {
    @Unique
    private int hospimc$firstGearSlot = -1;

    private InventoryMenuMixin(MenuType<?> type, int id, int w, int h) {
        super(type, id, w, h);
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void hospimc$addGearSlots(Inventory inventory, boolean active, Player owner, CallbackInfo ci) {
        SimpleContainer gear = Gear.of(owner);
        hospimc$firstGearSlot = this.slots.size();
        for (int i = 0; i < Gear.SIZE; i++) this.addSlot(new GearSlot(gear, i, Gear.SLOT_X, Gear.SLOT_Y + i * 18));
    }

    /** Shift-click: trinkets and backpacks from your pockets jump into a free gear slot first. */
    @Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
    private void hospimc$quickMoveGear(Player player, int slotIndex, CallbackInfoReturnable<ItemStack> cir) {
        int first = hospimc$firstGearSlot;
        if (first < 0 || slotIndex < InventoryMenu.INV_SLOT_START || slotIndex >= InventoryMenu.USE_ROW_SLOT_END) return;
        Slot from = this.slots.get(slotIndex);
        ItemStack stack = from.getItem();
        if (stack.isEmpty()) return;
        for (int i = 0; i < Gear.SIZE; i++) {
            Slot target = this.slots.get(first + i);
            if (target.hasItem() || !target.mayPlace(stack)) continue;
            ItemStack before = stack.copy();
            target.setByPlayer(stack.split(1));
            if (stack.isEmpty()) from.setByPlayer(ItemStack.EMPTY, before);
            else from.setChanged();
            cir.setReturnValue(ItemStack.EMPTY);
            return;
        }
    }
}
