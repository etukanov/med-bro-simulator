package nl.hospimc.mixin.client;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.world.inventory.ContainerInput;
import nl.hospimc.client.DropGuard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The drop key on a slot of an open inventory: Legendary gear asks for a second press. Dragging it out doesn't come through here. */
@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenMixin {
    @WrapWithCondition(method = "keyPressed", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;slotClicked(Lnet/minecraft/client/gui/components/inventory/SlotWidget;IILnet/minecraft/world/inventory/ContainerInput;)V"))
    private boolean hospimc$confirmDrop(AbstractContainerScreen<?> screen, SlotWidget widget, int slotId, int button, ContainerInput input,
                                        @Local(argsOnly = true) KeyEvent event) {
        return input != ContainerInput.THROW || DropGuard.allowInScreen(widget.slot(), event.repeat());
    }
}
