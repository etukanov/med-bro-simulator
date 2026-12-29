package nl.hospimc.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import nl.hospimc.career.SubSpecialty;
import nl.hospimc.gear.Gear;
import nl.hospimc.item.TrinketItem;
import nl.hospimc.item.ClassKit;
import nl.hospimc.world.BossMoves;
import nl.hospimc.world.Calls;
import nl.hospimc.world.Exams;
import nl.hospimc.world.ThemedMobs;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The Lecture Hall's damage course, trinkets and sub-specialties that change damage, a boss's weak moment, the double damage of ★★ monsters (all before armor), or the length of bad effects. Also keeps everyone but the student away from an examiner, and mini-bosses and their patients off each other. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
    private void hospimc$onlyTheStudentHurts(ServerLevel level, DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        if (Exams.blocksDamage((LivingEntity) (Object) this, source) || Calls.sameSide((LivingEntity) (Object) this, source)) cir.setReturnValue(false);
    }

    @Inject(method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z", at = @At("HEAD"), cancellable = true)
    private void hospimc$onlyTheStudentsEffects(MobEffectInstance effect, Entity source, CallbackInfoReturnable<Boolean> cir) {
        if (Exams.blocksEffect((LivingEntity) (Object) this, source) || (Object) this instanceof ServerPlayer p && Gear.blocksEffect(p, effect)) cir.setReturnValue(false);
    }

    /** Kersenpitkussen. */
    @Inject(method = "canFreeze", at = @At("HEAD"), cancellable = true)
    private void hospimc$staysWarm(CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof Player p && Gear.has(p, TrinketItem.Perk.WARM)) cir.setReturnValue(false);
    }

    @ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
    private float hospimc$subSpecialtyDamage(float amount, ServerLevel level, DamageSource source) {
        return Gear.scaleDamage((LivingEntity) (Object) this, source, SubSpecialty.scaleDamage((LivingEntity) (Object) this, source, amount * ClassKit.courseFactor(level, source) * BossMoves.weakness((LivingEntity) (Object) this) * ThemedMobs.damageFactor(source)));
    }

    @ModifyVariable(method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z", at = @At("HEAD"), argsOnly = true)
    private MobEffectInstance hospimc$shorterBadEffects(MobEffectInstance effect, MobEffectInstance same, Entity source) {
        return (Object) this instanceof ServerPlayer p ? Gear.filterEffect(p, SubSpecialty.filterEffect(p, effect)) : effect;
    }
}
