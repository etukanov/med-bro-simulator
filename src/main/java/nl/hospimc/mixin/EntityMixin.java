package nl.hospimc.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import nl.hospimc.world.Claims;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Colleagues in the same hospital (owner + invited members) count as allies, like a vanilla /team: team heals and
 * buffs reach them and area attacks skip them. Server side only; vanilla teams still work as well.
 */
@Mixin(Entity.class)
public abstract class EntityMixin {
    @Inject(method = "considersEntityAsAlly", at = @At("RETURN"), cancellable = true)
    private void hospimc$hospitalColleagues(Entity other, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() && (Object) this instanceof ServerPlayer me && other instanceof ServerPlayer them
                && Claims.colleagues(me.getUUID(), them.getUUID())) cir.setReturnValue(true);
    }
}
