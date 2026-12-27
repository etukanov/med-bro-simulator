package nl.hospimc.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import nl.hospimc.world.Claims;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Endermen put no blocks down inside a hospital's border. Follows the protectBases config. */
@Mixin(targets = "net.minecraft.world.entity.monster.Enderman$EndermanLeaveBlockGoal")
public abstract class EndermanLeaveBlockGoalMixin {
    @Inject(method = "canPlaceBlock", at = @At("RETURN"), cancellable = true)
    private void hospimc$leavesNothing(Level level, BlockPos pos, BlockState carried, BlockState target, BlockState belowState, BlockPos below, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && Claims.isProtected(level, pos)) cir.setReturnValue(false);
    }
}
