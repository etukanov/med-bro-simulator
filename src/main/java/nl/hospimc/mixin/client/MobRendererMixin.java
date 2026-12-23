package nl.hospimc.mixin.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import nl.hospimc.world.ThemedMobs;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Vanilla draws an always-visible name through walls. A rare ★ mob only shows its name while you can see its head or body. */
@Mixin(MobRenderer.class)
public class MobRendererMixin {
    @Inject(method = "shouldShowName(Lnet/minecraft/world/entity/Mob;D)Z", at = @At("RETURN"), cancellable = true)
    private void hospimc$rareNameNeedsSight(Mob mob, double distanceSq, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() || !ThemedMobs.isRare(mob)) return;
        Vec3 camera = Minecraft.getInstance().gameRenderer.mainCamera().position();
        if (!hospimc$clear(mob, camera, mob.getEyePosition()) && !hospimc$clear(mob, camera, mob.getBoundingBox().getCenter())) {
            cir.setReturnValue(false);
        }
    }

    /** VISUAL, so glass doesn't block the view. */
    @Unique
    private static boolean hospimc$clear(Mob mob, Vec3 from, Vec3 to) {
        return mob.level().clip(new ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mob)).getType() == HitResult.Type.MISS;
    }
}
