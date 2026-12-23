package nl.hospimc.mixin.client;

import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.world.entity.EntityType;
import nl.hospimc.client.boss.BossRenderer;
import nl.hospimc.client.staff.StaffRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;

/** Builds the hospital staff and boss renderers whenever the entity renderers are (re)built. */
@Mixin(EntityRenderers.class)
public class EntityRenderersMixin {
    @Inject(method = "createEntityRenderers", at = @At("HEAD"))
    private static void hospimc$staff(EntityRendererProvider.Context context, CallbackInfoReturnable<Map<EntityType<?>, EntityRenderer<?, ?>>> cir) {
        StaffRenderer.create(context);
        BossRenderer.create(context);
    }
}
