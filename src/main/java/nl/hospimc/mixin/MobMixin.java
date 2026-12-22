package nl.hospimc.mixin;

import net.minecraft.world.entity.Mob;
import nl.hospimc.world.Calls;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Patients and mini-bosses on a call don't burn in daylight, so a call by day is worth as much as one by night. */
@Mixin(Mob.class)
public abstract class MobMixin {
    @Inject(method = "isSunBurnTick", at = @At("HEAD"), cancellable = true)
    private void hospimc$sunproofPatients(CallbackInfoReturnable<Boolean> cir) {
        if (((Mob) (Object) this).entityTags().contains(Calls.TAG)) cir.setReturnValue(false);
    }
}
