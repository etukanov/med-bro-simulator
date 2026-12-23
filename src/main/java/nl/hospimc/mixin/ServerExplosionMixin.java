package nl.hospimc.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ServerExplosion;
import nl.hospimc.world.Claims;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * Creepers, TNT and other explosions break no blocks (and light no fires) inside a hospital's border, wherever they went
 * off. They still hurt players and mobs. Follows the protectBases config.
 */
@Mixin(ServerExplosion.class)
public abstract class ServerExplosionMixin {
    @Shadow @Final private ServerLevel level;

    @Inject(method = "calculateExplodedPositions", at = @At("RETURN"))
    private void hospimc$spareHospitals(CallbackInfoReturnable<List<BlockPos>> cir) {
        // In place: vanilla shuffles this list afterwards, so it has to stay a mutable one.
        cir.getReturnValue().removeIf(pos -> Claims.isProtected(level, pos));
    }
}
