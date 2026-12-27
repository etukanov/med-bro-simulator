package nl.hospimc.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.BlockAttachedEntity;
import net.minecraft.world.level.ServerExplosion;
import nl.hospimc.world.Claims;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.ArrayList;
import java.util.List;

/**
 * Creepers, TNT and other explosions break no blocks, paintings, item frames or armor stands (and light no fires) inside
 * a hospital's border, wherever they went off. They still hurt players and mobs. Follows the protectBases config.
 */
@Mixin(ServerExplosion.class)
public abstract class ServerExplosionMixin {
    @Shadow @Final private ServerLevel level;

    /**
     * On the result where it is used, not at the end of calculateExplodedPositions: Lithium (part of Fabulously Optimized)
     * fills the list right there, and which of the two mods goes first depends on the load order.
     */
    @ModifyExpressionValue(method = "explode", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/ServerExplosion;calculateExplodedPositions()Ljava/util/List;"))
    private List<BlockPos> hospimc$spareHospitals(List<BlockPos> blocks) {
        List<BlockPos> left = new ArrayList<>(blocks);   // vanilla shuffles it afterwards, so it has to be a mutable one
        left.removeIf(pos -> Claims.isProtected(level, pos));
        return left;
    }

    @ModifyExpressionValue(method = "hurtEntities", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;ignoreExplosion(Lnet/minecraft/world/level/Explosion;)Z"))
    private boolean hospimc$spareDecorations(boolean ignores, @Local Entity entity) {
        return ignores || (entity instanceof BlockAttachedEntity || entity instanceof ArmorStand) && Claims.isProtected(level, entity.blockPosition());
    }
}
