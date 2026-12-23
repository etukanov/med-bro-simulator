package nl.hospimc.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import nl.hospimc.career.SubSpecialty;
import nl.hospimc.item.ClassKit;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** The Lecture Hall's damage course and sub-specialties that change damage (before armor), or the length of bad effects. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
    private float hospimc$subSpecialtyDamage(float amount, ServerLevel level, DamageSource source) {
        return SubSpecialty.scaleDamage((LivingEntity) (Object) this, source, amount * ClassKit.courseFactor(level, source));
    }

    @ModifyVariable(method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z", at = @At("HEAD"), argsOnly = true)
    private MobEffectInstance hospimc$shorterBadEffects(MobEffectInstance effect, MobEffectInstance same, Entity source) {
        return (Object) this instanceof ServerPlayer p ? SubSpecialty.filterEffect(p, effect) : effect;
    }
}
