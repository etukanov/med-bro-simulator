package nl.hospimc.mixin.client;

import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.item.CreativeModeTab;
import nl.hospimc.gear.GearHolder;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The creative inventory tab copies every survival slot and lays out the ones it doesn't know on top of the hotbar.
 * Creative edits to extra slots also wouldn't reach the server, so the gear slots are left out of that tab
 * (switch to survival, or use the normal inventory, to change trinkets).
 */
@Mixin(CreativeModeInventoryScreen.class)
public abstract class CreativeModeInventoryScreenMixin {
    @Inject(method = "selectTab", at = @At("TAIL"))
    private void hospimc$hideGearSlots(CreativeModeTab tab, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        var gear = ((GearHolder) mc.player).hospimc$gear();
        ((CreativeModeInventoryScreen) (Object) this).getMenu().slots.removeIf(s -> s.container == gear);
    }
}
