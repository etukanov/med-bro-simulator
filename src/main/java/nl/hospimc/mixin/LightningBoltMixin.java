package nl.hospimc.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.LightningBolt;
import nl.hospimc.world.Claims;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Lightning lights no fires inside a hospital's border. Follows the protectBases config. */
@Mixin(LightningBolt.class)
public abstract class LightningBoltMixin {
    @WrapWithCondition(method = "spawnFire", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;setBlockAndUpdate(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private boolean hospimc$noFireInHospitals(ServerLevel level, BlockPos pos, BlockState fire) {
        return !Claims.isProtected(level, pos);
    }
}
