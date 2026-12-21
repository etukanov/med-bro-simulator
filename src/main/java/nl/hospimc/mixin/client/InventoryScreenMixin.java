package nl.hospimc.mixin.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.InventoryMenu;
import nl.hospimc.HospiMC;
import nl.hospimc.gear.Gear;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws the slot frames behind the trinket and backpack slots (vanilla's inventory texture has none there). */
@Mixin(InventoryScreen.class)
public abstract class InventoryScreenMixin extends AbstractContainerScreen<InventoryMenu> {
    @Unique
    private static final Identifier HOSPIMC_SLOT_FRAME = HospiMC.id("container/slot/frame");

    private InventoryScreenMixin(InventoryMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Inject(method = "extractBackground", at = @At("TAIL"))
    private void hospimc$drawGearFrames(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        for (int i = 0; i < Gear.SIZE; i++) {
            graphics.blitSprite(GuiPipeline.TEXTURED, HOSPIMC_SLOT_FRAME, this.leftPos + Gear.SLOT_X - 1, this.topPos + Gear.SLOT_Y - 1 + i * 18, 18, 18);
        }
    }
}
