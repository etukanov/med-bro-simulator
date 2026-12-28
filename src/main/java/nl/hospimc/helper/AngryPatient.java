package nl.hospimc.helper;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import nl.hospimc.registry.ModItems;
import nl.hospimc.world.Spreekuur;

/** A patient of the Spreekuur who got the wrong diagnosis and wants to speak to the manager. An ordinary monster: no keys to any door. */
public class AngryPatient extends Monster {
    private static final EntityDataAccessor<String> LOOK = SynchedEntityData.defineId(AngryPatient.class, EntityDataSerializers.STRING);
    /** After this long they give up and write a letter instead. */
    private static final int PATIENCE = 20 * 180;
    /** Health and damage by hospital tier: about a Groen mini-boss for a Praktijk. */
    private static final int[] HEALTH = {60, 90, 120, 160, 200}, DAMAGE = {4, 5, 6, 8, 10};

    public AngryPatient(EntityType<? extends AngryPatient> type, Level level) {
        super(type, level);
        xpReward = 20;
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MOVEMENT_SPEED, 0.28).add(Attributes.FOLLOW_RANGE, 24).add(Attributes.KNOCKBACK_RESISTANCE, 0.3);
    }

    /** Takes the place of patient. False if the world is peaceful. */
    public static boolean replace(PatientEntity patient, ServerPlayer doctor, String name, int tier) {
        ServerLevel level = doctor.level();
        AngryPatient a = level.getDifficulty() == Difficulty.PEACEFUL ? null : Spreekuur.ANGRY.create(level, EntitySpawnReason.EVENT);
        if (a == null) return false;
        patient.stopRiding();
        if (patient.isSleeping()) patient.stopSleeping();
        a.snapTo(patient.getX(), patient.getY(), patient.getZ(), patient.getYRot(), 0);
        a.entityData.set(LOOK, patient.look());
        a.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HEALTH[tier]);
        a.setHealth(HEALTH[tier]);
        a.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(DAMAGE[tier]);
        a.setCustomName(Component.literal("💢 " + name).withStyle(ChatFormatting.RED));
        a.setCustomNameVisible(true);
        a.setTarget(doctor);
        patient.discard();
        level.addFreshEntity(a);
        level.playSound(null, a.blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 0.7f, 1.4f);
        return true;
    }

    public String look() { return entityData.get(LOOK); }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(LOOK, "patient_senior");
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, false));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (tickCount < PATIENCE) return;
        level.sendParticles(ParticleTypes.POOF, getX(), getY() + 1, getZ(), 12, 0.3, 0.6, 0.3, 0.02);
        discard();
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean byPlayer) {
        if (byPlayer) spawnAtLocation(level, new ItemStack(ModItems.KLEVERTJE, 1 + random.nextInt(3)));
    }
}
