package nl.hospimc.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.state.BlockState;
import nl.hospimc.world.Claims;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Fire burns no blocks inside a hospital's border and doesn't spread there, also not from outside. A fire that a
 * colleague lights still burns, so a fireplace works. Follows the protectBases config.
 */
@Mixin(FireBlock.class)
public abstract class FireBlockMixin {
    @Inject(method = "checkBurnOut", at = @At("HEAD"), cancellable = true)
    private void hospimc$burnsNothing(Level level, BlockPos pos, int chance, RandomSource random, int age, CallbackInfo ci) {
        if (Claims.isProtected(level, pos)) ci.cancel();
    }

    /** Only used to see if fire can spread to the air block at pos. */
    @Inject(method = "getIgniteOdds(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)I", at = @At("RETURN"), cancellable = true)
    private void hospimc$spreadsNowhere(LevelReader reader, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
        if (cir.getReturnValueI() > 0 && reader instanceof Level level && Claims.isProtected(level, pos)) cir.setReturnValue(0);
    }

    /** Fire on wood normally ends when the wood is gone. Here the wood stays, so an old fire goes out by itself (not on netherrack). */
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void hospimc$goesOut(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        if (state.getValue(FireBlock.AGE) < FireBlock.MAX_AGE || random.nextInt(4) != 0) return;
        if (level.getBlockState(pos.below()).is(level.dimensionType().infiniburn()) || !Claims.isProtected(level, pos)) return;
        level.removeBlock(pos, false);
        ci.cancel();
    }
}
