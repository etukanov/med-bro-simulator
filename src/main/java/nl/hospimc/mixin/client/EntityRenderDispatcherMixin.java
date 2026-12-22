package nl.hospimc.mixin.client;

import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import nl.hospimc.client.boss.BossRenderer;
import nl.hospimc.client.staff.StaffRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hospital NPCs and call bosses are vanilla mobs with a look of their own: they get the staff or boss renderer. */
@Mixin(EntityRenderDispatcher.class)
public class EntityRenderDispatcherMixin {
    @Inject(method = "getRenderer(Lnet/minecraft/world/entity/Entity;)Lnet/minecraft/client/renderer/entity/EntityRenderer;", at = @At("HEAD"), cancellable = true)
    private void hospimc$staff(Entity entity, CallbackInfoReturnable<EntityRenderer<?, ?>> cir) {
        EntityRenderer<?, ?> r = StaffRenderer.forEntity(entity);
        if (r == null) r = BossRenderer.forEntity(entity);
        if (r != null) cir.setReturnValue(r);
    }

    @Inject(method = "getRenderer(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;)Lnet/minecraft/client/renderer/entity/EntityRenderer;", at = @At("HEAD"), cancellable = true)
    private void hospimc$staffState(EntityRenderState state, CallbackInfoReturnable<EntityRenderer<?, ?>> cir) {
        EntityRenderer<?, ?> r = StaffRenderer.forState(state);
        if (r == null) r = BossRenderer.forState(state);
        if (r != null) cir.setReturnValue(r);
    }
}
