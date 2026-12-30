package nl.hospimc.helper;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import nl.hospimc.Config;
import nl.hospimc.world.Calls;
import nl.hospimc.world.Claims;
import nl.hospimc.world.Exams;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

/**
 * A hired helper on a call. Follows whoever pays them, never touches a player, and is never saved with the world:
 * {@link Helpers} keeps the contract and brings them back when their chunk unloads or their employer changes dimension.
 */
public class HelperEntity extends PathfinderMob {
    private static final EntityDataAccessor<Integer> TYPE = SynchedEntityData.defineId(HelperEntity.class, EntityDataSerializers.INT);
    /** How far from their employer a helper picks fights, and from where they catch up by "taking the ambulance". */
    private static final double FIGHT_RANGE = 14, CATCH_UP = 22;
    /** A little further than you can click them from, or helping would stop the moment it starts. */
    private static final double HELP_RANGE = 4.5;
    private static final float HEAL = 2f, ZWART_HEAL = 6f, FAINT_CHANCE = 0.2f, STUDENT_FAINT_CHANCE = 0.12f;
    private static final int HEAL_EVERY = 100, HEAL_RANGE = 10, HELPER_HEAL_RANGE = 16, FAINT_TICKS = 80, FAINT_PAUSE = 400, STUDENT_FAINT_PAUSE = 1200,
            TAUNT_EVERY = 60, TAUNT_RANGE = 8, TAUNT_MAX = 4, BOSS_TAUNT_EVERY = 200, BOSS_TAUNT_TICKS = 80, LEAVE_TICKS = 80, HELP_TICKS = 50, CATCH_BREATH = 100, LOST_SECONDS = 8;

    private UUID employer, hospital;
    /** A helper has a lot more health than a doctor, so a treatment gives them at least this part of it. */
    private static final float HELPER_HEAL = 0.08f;
    /** What one treatment by the Verpleegkundige gives back. */
    private float heals = HEAL;
    private long lastHurt, healReady, tauntReady, bossTauntReady, bossTauntUntil, faintUntil, faintReady;
    private UUID tauntedBoss;
    private int leaving = -1;
    /** Who is getting a fainted Stagiair back on their feet, and how long they have been at it. */
    private UUID helpedBy;
    private int helped;
    /** Seconds without a fight and without seeing their employer: stuck in a hole or behind a wall. */
    private int outOfSight;
    private Vec3 exit;

    public HelperEntity(EntityType<? extends HelperEntity> type, Level level) { super(type, level); }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 30).add(Attributes.MOVEMENT_SPEED, 0.32).add(Attributes.ATTACK_DAMAGE, 4)
                .add(Attributes.ARMOR, 4).add(Attributes.FOLLOW_RANGE, 24).add(Attributes.ATTACK_KNOCKBACK, 0).add(Attributes.KNOCKBACK_RESISTANCE, 0);
    }

    void hire(ServerPlayer boss, UUID hospital, HelperType type, int triage, float health) {
        this.employer = boss.getUUID();
        this.hospital = hospital;
        entityData.set(TYPE, type.ordinal());
        if (HelperType.isZwart(triage)) {
            heals = ZWART_HEAL;
            getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(HelperType.ZWART_TOUGHNESS);
        }
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(type.health(triage));
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(type.damage(triage));
        getAttribute(Attributes.ARMOR).setBaseValue(type.armor(triage));
        if (type == HelperType.AMBULANCIER) getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.6);
        setHealth(health > 0 ? Math.min(health, getMaxHealth()) : getMaxHealth());
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(type.held.get()));
        setDropChance(EquipmentSlot.MAINHAND, 0f);
        setCustomNameVisible(true);
        updateName();
        if (type.damage > 0) {
            goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.15, true));
            targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Mob.class, 10, true, false, (e, l) -> e instanceof Mob m && mayFight(m)));
        }
        goalSelector.addGoal(2, new FollowGoal(type == HelperType.VERPLEEGKUNDIGE));
    }

    public HelperType helperType() {
        HelperType[] all = HelperType.values();
        return all[Math.floorMod(entityData.get(TYPE), all.length)];
    }

    public UUID employerId() { return employer; }

    private ServerPlayer employer() {
        if (employer == null || !(level() instanceof ServerLevel sl)) return null;
        ServerPlayer p = sl.getServer().getPlayerList().getPlayer(employer);
        return p != null && p.isAlive() && !p.isSpectator() && p.level() == sl ? p : null;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(TYPE, 0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this) {
            @Override public boolean canUse() { return super.canUse() && !(employer() instanceof ServerPlayer p && p.isUnderWater()); }
        });
        goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8f));
    }

    // ── who they fight, and who can fight them ──

    private boolean isColleague(Entity e) {
        return e instanceof ServerPlayer p && (p.getUUID().equals(employer) || employer != null && Claims.colleagues(p.getUUID(), employer));
    }

    /** Patients of this call, and anything else that is after their team. Not examiners (an exam is something you do alone), not creepers. */
    private boolean mayFight(Mob m) {
        if (!canAttack(m) || Exams.isExaminer(m)) return false;
        ServerPlayer p = employer();
        if (p == null || p.distanceToSqr(m) > FIGHT_RANGE * FIGHT_RANGE) return false;
        LivingEntity after = m.getTarget();
        return Calls.belongsTo(m, hospital) || after == this || isColleague(after) || after instanceof HelperEntity h && isAlliedTo(h);
    }

    @Override
    public boolean canAttack(LivingEntity e) { return e instanceof Enemy && !(e instanceof Creeper) && super.canAttack(e); }

    @Override
    protected boolean considersEntityAsAlly(Entity e) {
        if (isColleague(e)) return true;
        if (e instanceof HelperEntity h && employer != null && h.employer != null)
            return employer.equals(h.employer) || Claims.colleagues(employer, h.employer);
        return super.considersEntityAsAlly(e);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (leaving >= 0 || source.is(DamageTypeTags.IS_FALL)) return false;
        Entity by = source.getEntity();
        if (by instanceof HelperEntity || by instanceof ServerPlayer && (isColleague(by) || !Config.get().pvpEnabled)) return false;
        // Out cold, a Stagiair is only worth something to somebody who wants the bag.
        if (isStudent() && fainted() && !(by instanceof ServerPlayer) && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        boolean hurt = super.hurtServer(level, source, amount);
        if (hurt) {
            lastHurt = level.getGameTime();
            updateName();
        }
        return hurt;
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        // Like a tamed wolf: what they kill counts as their employer's.
        if (target instanceof LivingEntity e && employer != null) e.setLastHurtByPlayer(employer, 100);
        return super.doHurtTarget(level, target);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level().isClientSide()) return;
        if (isStudent()) Students.onDeath(this);
        else Helpers.onDeath(this);
    }

    // ── every tick ──

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        long now = level.getGameTime();
        if (leaving >= 0) {
            if (leaving-- == 0) {
                level.sendParticles(ParticleTypes.POOF, getX(), getY() + 1, getZ(), 12, 0.3, 0.6, 0.3, 0.02);
                discard();
            } else if (exit != null && leaving % 20 == 0) getNavigation().moveTo(exit.x, exit.y, exit.z, 1.0);
            return;
        }
        ServerPlayer p = employer();
        if (p == null) return;
        if (now % 20 == 0) {
            outOfSight = getTarget() == null && !fainted() && !hasLineOfSight(p) ? outOfSight + 1 : 0;
            if (distanceToSqr(p) > CATCH_UP * CATCH_UP || outOfSight >= LOST_SECONDS) catchUp(level, p);
            if (now - lastHurt > CATCH_BREATH && getHealth() < getMaxHealth()) {   // patches themselves up between patients
                heal(1f);
                updateName();
            }
            if (getTarget() != null && p.distanceToSqr(getTarget()) > CATCH_UP * CATCH_UP) setTarget(null);
        }
        switch (helperType()) {
            case VERPLEEGKUNDIGE -> { if (now >= healReady && now % 10 == 0) heal(level, now); }
            case AMBULANCIER -> { if (now >= tauntReady) taunt(level, now); }
            default -> { }
        }
    }

    private void catchUp(ServerLevel level, ServerPlayer p) {
        BlockPos spot = Helpers.spotBeside(level, p);
        if (spot == null) {
            if (!p.onGround()) return;
            spot = p.blockPosition();
        }
        outOfSight = 0;
        setTarget(null);
        getNavigation().stop();
        teleportTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
    }

    /** The most wounded doctor nearby, and the most wounded helper (or herself) too: they don't have to wait for each other. */
    private void heal(ServerLevel level, long now) {
        boolean doctor = treat(level, worst(level, HEAL_RANGE, this::isColleague), heals);
        LivingEntity helper = worst(level, HELPER_HEAL_RANGE, e -> e == this || e instanceof HelperEntity h && isAlliedTo(h));
        boolean any = treat(level, helper, helper == null ? 0 : Math.max(heals, helper.getMaxHealth() * HELPER_HEAL)) || doctor;
        if (!any) return;
        healReady = now + HEAL_EVERY;
        swing(InteractionHand.MAIN_HAND, getMainHandItem().getInteractAnimation(), false);
    }

    private LivingEntity worst(ServerLevel level, int range, java.util.function.Predicate<LivingEntity> who) {
        return level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(range), e -> e.isAlive() && !e.isSpectator() && e.getHealth() < e.getMaxHealth() && who.test(e))
                .stream().min(Comparator.comparingDouble(e -> e.getHealth() / e.getMaxHealth())).orElse(null);
    }

    private boolean treat(ServerLevel level, LivingEntity worst, float amount) {
        if (worst == null) return false;
        worst.heal(amount);
        if (worst instanceof HelperEntity h) h.updateName();
        level.sendParticles(ParticleTypes.HEART, worst.getX(), worst.getY() + worst.getBbHeight() + 0.2, worst.getZ(), 2, 0.3, 0.1, 0.3, 0);
        if (worst instanceof ServerPlayer sp && getRandom().nextFloat() < 0.2f) say(sp);
        return true;
    }

    private void taunt(ServerLevel level, long now) {
        List<Mob> near = level.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(TAUNT_RANGE),
                m -> m.isAlive() && m.getTarget() != this && mayFight(m) && hasLineOfSight(m));
        if (near.isEmpty()) return;
        tauntReady = now + TAUNT_EVERY;
        int n = 0;
        for (Mob m : near) {
            if (m.entityTags().contains(Calls.BOSS_TAG)) {
                if (now < bossTauntReady) continue;
                bossTauntReady = now + BOSS_TAUNT_EVERY;
                bossTauntUntil = now + BOSS_TAUNT_TICKS;
                tauntedBoss = m.getUUID();
            } else if (n++ >= TAUNT_MAX) continue;
            m.setTarget(this);
            level.sendParticles(ParticleTypes.ANGRY_VILLAGER, m.getX(), m.getY() + m.getBbHeight() + 0.2, m.getZ(), 1, 0, 0, 0, 0);
        }
        playSound(SoundEvents.NOTE_BLOCK_BELL.value(), 0.7f, 1.4f);
    }

    /** True while this helper has the mini-boss's attention. */
    boolean holds(Mob boss) {
        return isAlive() && leaving < 0 && boss.getUUID().equals(tauntedBoss) && level().getGameTime() < bossTauntUntil;
    }

    // ── fainting ──

    private boolean fainted() { return !level().isClientSide() && level().getGameTime() < faintUntil; }

    @Override
    protected boolean isImmobile() { return super.isImmobile() || fainted(); }

    private boolean isStudent() { return helperType() == HelperType.STAGIAIR; }

    /** A patient died nearby: that's a lot of blood for a co-assistent, let alone a student. */
    void seeBlood() {
        long now = level().getGameTime();
        if (helperType() != HelperType.CO_ASSISTENT && !isStudent() || leaving >= 0 || fainted() || now < faintReady
                || getRandom().nextFloat() >= (isStudent() ? STUDENT_FAINT_CHANCE : FAINT_CHANCE)) return;
        if (isStudent()) {
            collapse();
            return;
        }
        faint(now);
    }

    private void faint(long now) {
        faintUntil = now + FAINT_TICKS;
        faintReady = faintUntil + FAINT_PAUSE;
        setPose(Pose.SLEEPING);
        getNavigation().stop();
        setTarget(null);
        for (Mob m : level().getEntitiesOfClass(Mob.class, getBoundingBox().inflate(16), m -> m.getTarget() == this)) m.setTarget(null);
        updateName();
        if (!isStudent() && employer() instanceof ServerPlayer p)
            p.sendOverlayMessage(Component.literal("💫 Your Co-assistent saw blood and fainted. Give them a moment.").withStyle(helperType().color));
    }

    /** A Stagiair goes down and stays down until somebody helps. */
    void collapse() {
        if (fainted() || leaving >= 0) return;
        lieDown();
        playSound(SoundEvents.PLAYER_BIG_FALL, 0.8f, 0.9f);
        Students.fainted(this);
    }

    void lieDown() {
        faint(level().getGameTime());
        faintUntil = Long.MAX_VALUE;
        updateName();
    }

    /** A colleague helps them up: stay close until they're standing. */
    private void helpUp(ServerLevel level) {
        if (helpedBy == null) {
            if (level.getGameTime() % 30 == 0) level.sendParticles(ParticleTypes.ENCHANTED_HIT, getX(), getY() + 0.7, getZ(), 3, 0.3, 0.1, 0.3, 0);
            return;
        }
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(helpedBy);
        if (p == null || !p.isAlive() || p.level() != level || distanceToSqr(p) > HELP_RANGE * HELP_RANGE) {
            helpedBy = null;
            helped = 0;
            if (p != null) p.sendOverlayMessage(Component.literal("You walked off. The Stagiair is still lying there.").withStyle(net.minecraft.ChatFormatting.RED));
            return;
        }
        if (helped % 10 == 0) p.sendOverlayMessage(Component.literal("🖐 Legs up, deep breaths, don't look at the blood... "
                + "■".repeat(helped / 10) + "□".repeat(HELP_TICKS / 10 - helped / 10)).withStyle(helperType().color));
        if (++helped <= HELP_TICKS) return;
        helpedBy = null;
        helped = 0;
        faintUntil = 0;
        faintReady = level.getGameTime() + STUDENT_FAINT_PAUSE;
        setPose(Pose.STANDING);
        updateName();
        playSound(SoundEvents.VILLAGER_YES, 1f, 1.3f);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 1, getZ(), 8, 0.4, 0.6, 0.4, 0);
        p.sendOverlayMessage(Component.literal("Stagiair: \"I was just checking the floor. The floor is fine.\"").withStyle(helperType().color));
        Students.pickedUp(this, p);
    }

    /** Lying down they are almost flat; make them easy to click. */
    @Override
    public float getPickRadius() { return hasPose(Pose.SLEEPING) && isStudent() ? 0.8f : super.getPickRadius(); }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level) || !hasPose(Pose.SLEEPING) || !isAlive()) return;
        if (!fainted()) {
            setPose(Pose.STANDING);
            updateName();
        } else if (isStudent()) helpUp(level);
    }

    // ── the rest ──

    /** The shift is over: they walk off and are gone a few seconds later. */
    void leave() {
        if (leaving >= 0) return;
        leaving = LEAVE_TICKS;
        faintUntil = 0;
        setTarget(null);
        goalSelector.removeAllGoals(g -> true);
        targetSelector.removeAllGoals(g -> true);
        for (Mob m : level().getEntitiesOfClass(Mob.class, getBoundingBox().inflate(24), m -> m.getTarget() == this)) m.setTarget(null);
        double angle = getRandom().nextDouble() * Math.PI * 2;
        exit = position().add(Math.cos(angle) * 14, 0, Math.sin(angle) * 14);
        getNavigation().moveTo(exit.x, exit.y, exit.z, 1.0);
    }

    void updateName() {
        HelperType t = helperType();
        if (isStudent() && fainted()) {
            setCustomName(Component.literal(t.displayName).withStyle(t.color).append(Component.literal(" 💫 fainted").withStyle(net.minecraft.ChatFormatting.YELLOW)));
            return;
        }
        setCustomName(Component.literal(t.displayName).withStyle(t.color)
                .append(Component.literal(" ❤ " + (int) Math.ceil(getHealth()) + "/" + (int) getMaxHealth()).withStyle(net.minecraft.ChatFormatting.RED)));
    }

    void say(ServerPlayer p) {
        HelperType t = helperType();
        p.sendOverlayMessage(Component.literal(t.displayName + ": " + t.lines.get(getRandom().nextInt(t.lines.size()))).withStyle(t.color));
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer p) || hand != InteractionHand.MAIN_HAND || leaving >= 0) return InteractionResult.SUCCESS;
        if (isStudent() && fainted()) {
            if (!isColleague(p)) p.sendOverlayMessage(Component.literal("Not your student. Nobody is watching that bag, though.").withStyle(net.minecraft.ChatFormatting.GRAY));
            else if (helpedBy == null) helpedBy = p.getUUID();
        } else if (isStudent() && p.getUUID().equals(employer)) Students.openBag(this, p);
        else say(p);
        return InteractionResult.SUCCESS;
    }

    @Override public boolean removeWhenFarAway(double d) { return false; }
    @Override public boolean canBeLeashed() { return false; }
    @Override public boolean canBreatheUnderwater() { return true; }
    @Override public boolean canUsePortal(boolean b) { return false; }

    /** Walks along with their employer; the Verpleegkundige keeps them between herself and the trouble. */
    private class FollowGoal extends Goal {
        private final boolean behind;
        private int wait;

        FollowGoal(boolean behind) {
            this.behind = behind;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        private Vec3 spot(ServerPlayer p) {
            if (!behind) return p.position();
            Vec3 look = p.getViewVector(1f);
            Vec3 flat = new Vec3(look.x, 0, look.z);
            return flat.lengthSqr() < 0.01 ? p.position() : p.position().subtract(flat.normalize().scale(3));
        }

        private double near() { return behind ? 2 : 4; }

        @Override public boolean canUse() {
            ServerPlayer p = employer();
            return p != null && getTarget() == null && distanceToSqr(spot(p)) > near() * near();
        }

        @Override public boolean canContinueToUse() {
            ServerPlayer p = employer();
            return p != null && getTarget() == null && distanceToSqr(spot(p)) > near() * near() / 2;
        }

        @Override public void start() { wait = 0; }

        @Override public void stop() { getNavigation().stop(); }

        @Override public void tick() {
            ServerPlayer p = employer();
            if (p == null) return;
            getLookControl().setLookAt(p, 10f, getMaxHeadXRot());
            if (--wait > 0) return;
            wait = adjustedTickDelay(10);
            Vec3 to = spot(p);
            double speed = distanceToSqr(p) > 64 ? 1.35 : 1.1;
            if (!getNavigation().moveTo(to.x, to.y, to.z, speed)) getNavigation().moveTo(p, speed);
        }
    }
}
