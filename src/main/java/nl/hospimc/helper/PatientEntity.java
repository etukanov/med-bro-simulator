package nl.hospimc.helper;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.Vec3;
import nl.hospimc.block.DoorKeys;
import nl.hospimc.world.Claims;
import nl.hospimc.world.Spreekuur;

import java.util.UUID;

/**
 * Somebody who came to see the doctor. Walks where {@link Spreekuur} sends them, opens the doors of the hospital they visit, and
 * can't be hurt. Never saved with the world: Spreekuur remembers who is waiting.
 */
public class PatientEntity extends PathfinderMob {
    private static final EntityDataAccessor<String> LOOK = SynchedEntityData.defineId(PatientEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> PATIENCE = SynchedEntityData.defineId(PatientEntity.class, EntityDataSerializers.INT);
    private static final int NO_PATIENCE = -1;
    /** Ticks without getting any further before they take the lift, the longest walk, and how long they walk away before they're gone. */
    private static final int LIFT_AFTER = 600, LONGEST_WALK = 3000, LEAVE_TICKS = 600;
    private static final int MAX_PATH = 128;

    private final DoorKeys keys = new DoorKeys();
    private UUID hospital, visit;
    private BlockPos goal;
    private int walked, stuck, leaving = -1;
    private Vec3 before = Vec3.ZERO;

    public PatientEntity(EntityType<? extends PatientEntity> type, Level level) {
        super(type, level);
        getNavigation().setCanOpenDoors(true);
        getNavigation().setRequiredPathLength(MAX_PATH);
        getNavigation().setMaxVisitedNodesMultiplier(4);   // the way in may go all around the building
    }

    /** To a patient, a hospital door is as good as open (see DoorKeys). Normally a path can go up to an iron door, but never through it. */
    @Override
    protected PathNavigation createNavigation(Level level) {
        return new GroundPathNavigation(this, level) {
            @Override
            protected PathFinder createPathFinder(int maxNodes) {
                nodeEvaluator = new WalkNodeEvaluator() {
                    @Override
                    public PathType getPathType(PathfindingContext context, int x, int y, int z) {
                        PathType type = super.getPathType(context, x, y, z);
                        return type == PathType.DOOR_IRON_CLOSED ? PathType.WALKABLE_DOOR : type;
                    }
                };
                return new PathFinder(nodeEvaluator, maxNodes);
            }
        };
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0.33).add(Attributes.FOLLOW_RANGE, 64)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(LOOK, "patient_senior");
        b.define(PATIENCE, NO_PATIENCE);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8f) {
            @Override public boolean canUse() { return !isSleeping() && super.canUse(); }
            @Override public boolean canContinueToUse() { return !isSleeping() && super.canContinueToUse(); }
        });
    }

    public void admit(UUID hospital, UUID visit, String look, String name) {
        this.hospital = hospital;
        this.visit = visit;
        entityData.set(LOOK, look);
        showPatience(NO_PATIENCE);
        setCustomName(Component.literal("🤒 " + name).withStyle(ChatFormatting.YELLOW));
        setCustomNameVisible(true);
    }

    public String look() { return entityData.get(LOOK); }

    /** Shows this many hearts under their name. */
    public void showPatience(int left) { entityData.set(PATIENCE, left); }

    /** The hearts to show, or below 0 for none: on the Ward, or on their way home. */
    public int patience() { return entityData.get(PATIENCE); }

    public UUID hospital() { return hospital; }

    public boolean isLeaving() { return leaving >= 0; }

    // ── walking ──

    /** Walk to this spot. {@link #arrived} says when they're there. */
    public void walkTo(BlockPos to) {
        if (isPassenger()) stopRiding();
        if (isSleeping()) stopSleeping();
        goal = to;
        walked = stuck = 0;
        step();
    }

    /** Can they get from where they are to that spot? */
    public boolean canReach(BlockPos to) {
        var path = getNavigation().createPath(to, 1);
        return path != null && path.canReach();
    }

    public boolean arrived() { return goal != null && goal.closerToCenterThan(position(), 1.6); }

    private void step() { getNavigation().moveTo(goal.getX() + 0.5, goal.getY(), goal.getZ() + 0.5, 1.0); }

    /** The visit is over: they walk off, and are gone a little later. */
    public void leave(BlockPos exit) {
        if (isLeaving()) return;
        setCustomNameVisible(false);
        showPatience(NO_PATIENCE);
        leaving = LEAVE_TICKS;
        if (exit != null) walkTo(exit);
        else leaving = 0;
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (hospital == null) { discard(); return; }
        if (tickCount % 5 == 0) keys.use(this, pos -> hospital.equals(Claims.ownerAt(level, pos)));
        if (isLeaving() && (leaving-- == 0 || arrived())) {
            level.sendParticles(ParticleTypes.POOF, getX(), getY() + 1, getZ(), 12, 0.3, 0.6, 0.3, 0.02);
            discard();
            return;
        }
        if (goal == null || isPassenger() || isSleeping() || arrived()) return;
        if (++walked % 20 == 0) {
            stuck = position().distanceTo(before) < 1 ? stuck + 20 : 0;
            before = position();
            if (getNavigation().isDone()) step();
        }
        if (stuck < LIFT_AFTER && walked < LONGEST_WALK || isLeaving()) return;
        getNavigation().stop();
        teleportTo(goal.getX() + 0.5, goal.getY(), goal.getZ() + 0.5);
        for (ServerPlayer p : level.players()) if (distanceToSqr(p) < 12 * 12)
            p.sendOverlayMessage(Component.literal(getName().getString() + " took the lift. Which lift? Exactly.").withStyle(ChatFormatting.GRAY));
    }

    @Override
    public void remove(RemovalReason reason) {
        if (level() instanceof ServerLevel level && reason.shouldDestroy()) keys.closeAll(level);
        keys.forget();
        super.remove(reason);
    }

    // ── the rest ──

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer p && hand == InteractionHand.MAIN_HAND) openFile(p);
        return InteractionResult.SUCCESS;
    }

    public void openFile(ServerPlayer p) {
        if (!isLeaving()) Spreekuur.openFile(p, hospital, visit);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && super.hurtServer(level, source, amount);
    }

    @Override public boolean removeWhenFarAway(double d) { return false; }
    @Override public boolean canBeLeashed() { return false; }
    @Override public boolean canUsePortal(boolean b) { return false; }
    @Override public boolean isPushable() { return false; }
}
