package nl.hospimc.mixin;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.ItemCombinerMenuSlotDefinition;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import nl.hospimc.world.Bijscholing;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** In creative an anvil puts any book on anything. Not on mod gear: that only gets enchantments at the Lecture Hall. Repairs and renames still work. */
@Mixin(AnvilMenu.class)
public abstract class AnvilMenuMixin extends ItemCombinerMenu {
    @Shadow @Final private DataSlot cost;

    private AnvilMenuMixin(MenuType<?> type, int id, Inventory inv, ContainerLevelAccess access, ItemCombinerMenuSlotDefinition slots) {
        super(type, id, inv, access, slots);
    }

    @Inject(method = "createResult", at = @At("TAIL"))
    private void hospimc$noBooksOnGear(CallbackInfo ci) {
        ItemStack in = inputSlots.getItem(0), out = resultSlots.getItem(0);
        if (out.isEmpty() || !Bijscholing.fromMod(in.getItem())) return;
        if (EnchantmentHelper.getEnchantmentsForCrafting(in).equals(EnchantmentHelper.getEnchantmentsForCrafting(out))) return;
        resultSlots.setItem(0, ItemStack.EMPTY);
        cost.set(0);
    }
}
