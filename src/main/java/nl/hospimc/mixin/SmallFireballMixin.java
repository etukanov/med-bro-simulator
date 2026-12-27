package nl.hospimc.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball;
import nl.hospimc.world.Claims;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The fireballs of blazes light no fires inside a hospital's border. Follows the protectBases config. */
@Mixin(SmallFireball.class)
public abstract class SmallFireballMixin {
    @WrapWithCondition(method = "onHitBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlockAndUpdate(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private boolean hospimc$noFireInHospitals(Level level, BlockPos pos, BlockState fire) {
        return !Claims.isProtected(level, pos);
    }
}
