package nl.hospimc.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import nl.hospimc.world.SiteLock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Nobody builds in a Code Zwart building that isn't cleared yet. The same spot where adventure mode stops it, so clicking a loket or
 * a barrel with a block in your hand still works, and so does eating.
 */
@Mixin(ItemStack.class)
public abstract class ItemStackMixin {
    @Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
    private void hospimc$sealed(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
        if (context.getPlayer() instanceof ServerPlayer p && SiteLock.stopsBuilding(p, context.getClickedPos(), context.getClickedFace(), (ItemStack) (Object) this))
            cir.setReturnValue(InteractionResult.PASS);
    }
}
