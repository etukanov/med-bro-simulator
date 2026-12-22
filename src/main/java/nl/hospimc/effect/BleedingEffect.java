package nl.hospimc.effect;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

/** Bleeding: 1 damage per second, faster at higher levels. */
public class BleedingEffect extends MobEffect {
    public BleedingEffect() {
        super(MobEffectCategory.HARMFUL, 0x9B0000);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int remainingDuration, int amplifier) {
        int interval = Math.max(5, 20 >> amplifier);
        return remainingDuration % interval == 0;
    }

    @Override
    public boolean applyEffectTick(ServerLevel level, LivingEntity entity, int amplifier) {
        entity.hurtServer(level, source(level, entity), 1.0f);
        return true;
    }

    /**
     * Magic damage in the name of the player who hit the victim last, so that bleeding to death counts as their kill
     * (XP, loot, patients treated on a call). There is no direct attacker, so it gives no knockback or on-hit bonuses.
     */
    private static DamageSource source(ServerLevel level, LivingEntity victim) {
        DamageSource magic = level.damageSources().magic();
        return victim.getKillCredit() instanceof ServerPlayer p && p != victim ? new DamageSource(magic.typeHolder(), null, p) : magic;
    }
}
