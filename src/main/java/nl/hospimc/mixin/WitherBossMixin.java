package nl.hospimc.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import nl.hospimc.world.Claims;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A Wither doesn't smash through blocks inside a hospital's border (its skulls are explosions). Follows the protectBases config. */
@Mixin(WitherBoss.class)
public abstract class WitherBossMixin {
    @ModifyExpressionValue(method = "customServerAiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/boss/wither/WitherBoss;canDestroy(Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private boolean hospimc$smashesNothing(boolean canDestroy, @Local(argsOnly = true) ServerLevel level, @Local BlockPos pos) {
        return canDestroy && !Claims.isProtected(level, pos);
    }
}
