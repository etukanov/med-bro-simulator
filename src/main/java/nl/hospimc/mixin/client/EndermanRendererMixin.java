package nl.hospimc.mixin.client;

import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.renderer.entity.EndermanRenderer;
import net.minecraft.client.renderer.entity.state.EndermanRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.monster.Enderman;
import nl.hospimc.HospiMC;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The endermen of the Wachtzaal wear a patient gown. Recognised by their number, because clients don't know a mob's tags. */
@Mixin(EndermanRenderer.class)
public class EndermanRendererMixin {
    @Unique private static final Identifier GOWN = HospiMC.id("textures/entity/enderman_gown.png");
    @Unique private static final RenderStateDataKey<Boolean> PATIENT = RenderStateDataKey.create(() -> "hospimc:enderman patient");

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/monster/Enderman;Lnet/minecraft/client/renderer/entity/state/EndermanRenderState;F)V", at = @At("TAIL"))
    private void hospimc$patient(Enderman e, EndermanRenderState state, float partialTick, CallbackInfo ci) {
        state.setData(PATIENT, e.getCustomName() != null && e.getCustomName().getString().startsWith("Nr. 98,"));
    }

    @Inject(method = "getTextureLocation(Lnet/minecraft/client/renderer/entity/state/EndermanRenderState;)Lnet/minecraft/resources/Identifier;", at = @At("HEAD"), cancellable = true)
    private void hospimc$gown(EndermanRenderState state, CallbackInfoReturnable<Identifier> cir) {
        if (state.getDataOrDefault(PATIENT, false)) cir.setReturnValue(GOWN);
    }
}
