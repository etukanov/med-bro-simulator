package nl.hospimc.world;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathType;
import nl.hospimc.Config;
import nl.hospimc.HospiMC;
import nl.hospimc.block.HospitalDoorBlock;
import nl.hospimc.helper.HelperEntity;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** A Bewakingsagent on patrol. Never saved with the world: {@link Guards} keeps the contract and brings them back. */
public class GuardEntity extends PathfinderMob {
    /** Blocks outside the border where they still finish a fight with someone who is after the staff. */
    private static final int CHASE_MARGIN = 8;
    private static final int CATCH_BREATH = 100, LOST_SECONDS = 10, LOST_HEIGHT = 12, GLOW_TICKS = 50;

    private static final List<String> STAFF_LINES = List.of("\"Badge? ...Oh, it's you, dokter.\"", "\"Quiet night. I don't trust it.\"",
            "\"I did judo. In 1994.\"", "\"That's a tactical flashlight. It was €9 at the Action.\"", "\"Somebody parked in the ambulance bay again. I took their plate. The actual plate.\"");
    private static final List<String> VISITOR_LINES = List.of("\"Visiting hours are over. They were always over.\"", "\"Hands where I can see them. And a klevertje.\"",
            "\"The cafeteria is for staff. Everything is for staff.\"");
    private static final List<String> WARNINGS = List.of("\"Ho ho ho. Do you have an appointment?\"", "\"Reception is that way. The exit is also that way.\"", "\"Sir, madam, whatever you are: OUT.\"");

    private UUID hospital;
    private String name = "";
    private long lastHurt;
    /** Seconds without a fight and far from where they should be. */
    private int lost;
    /** The doors they opened and still have to close. */
    private final Set<BlockPos> doors = new HashSet<>();

    public GuardEntity(EntityType<? extends GuardEntity> type, Level level) {
        super(type, level);
        getNavigation().setCanOpenDoors(true);
        setPathfindingMalus(PathType.DOOR_IRON_CLOSED, 0);   // they have the keys, see doors()
    }

    static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 60).add(Attributes.MOVEMENT_SPEED, 0.32).add(Attributes.ATTACK_DAMAGE, 6.5)
                .add(Attributes.ARMOR, 8).add(Attributes.FOLLOW_RANGE, 20).add(Attributes.KNOCKBACK_RESISTANCE, 0.4);
    }

    /** Starts the shift. A bigger hospital gets tougher visitors, so it hires tougher guards. */
    void report(UUID hospital, String name, Hospital.Tier tier) {
        this.hospital = hospital;
        this.name = name;
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(60 + 10 * tier.ordinal());
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(6.5 + 0.6 * tier.ordinal());
        setHealth(getMaxHealth());
        ItemStack flashlight = new ItemStack(Items.STICK);
        flashlight.set(DataComponents.ITEM_MODEL, HospiMC.id("flashlight"));
        setItemSlot(EquipmentSlot.MAINHAND, flashlight);
        setDropChance(EquipmentSlot.MAINHAND, 0f);
        setCustomName(Component.literal("🔦 Bewakingsagent " + name).withStyle(ChatFormatting.AQUA));
        goHome();
    }

    public UUID hospital() { return hospital; }

    String guardName() { return name; }

    /** Their beat: around the desk, inside the border; they only go into an annex after someone they saw there. Follows the hospital when it grows or moves. */
    private void goHome() {
        GlobalPos core = Claims.coreOf(hospital);
        if (core != null) setHomeTo(core.pos(), Claims.radius(hospital) - 1);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.15, true));
        goalSelector.addGoal(2, new MoveTowardsRestrictionGoal(this, 1.0));
        goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 0.7, 0.02f));
        goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8f));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, (e, l) -> mayFight(e)));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Mob.class, 10, true, true, (e, l) -> mayFight(e)));
    }

    // ── who they fight, and who can fight them ──

    private boolean isStaff(Entity e) {
        return hospital != null && (e instanceof ServerPlayer p && Claims.isMember(p, hospital) || e instanceof GuardEntity g && hospital.equals(g.hospital)
                || e instanceof HelperEntity h && h.employerId() != null && Claims.role(hospital, h.employerId()) != null);
    }

    /** Wanted outsiders and monsters inside the border. Not examiners (an exam is something you do alone), not creepers. */
    private boolean mayFight(LivingEntity e) {
        if (hospital == null || !e.isAlive()) return false;
        if (e instanceof ServerPlayer p) return Guards.wanted(hospital, p) && Guards.inside(hospital, p, Guards.violent(hospital, p) ? CHASE_MARGIN : 0);
        if (!(e instanceof Mob m) || !(m instanceof Enemy) || m instanceof Creeper || Exams.isExaminer(m)) return false;
        if (m instanceof ZombieVillager z && z.isConverting()) return false;   // a patient under treatment
        boolean angry = isStaff(m.getTarget());
        return (angry || !(m instanceof NeutralMob)) && Guards.inside(hospital, m, angry ? CHASE_MARGIN : 0);
    }

    @Override
    protected boolean considersEntityAsAlly(Entity e) { return isStaff(e) || super.considersEntityAsAlly(e); }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        Entity by = source.getEntity();
        if (source.is(DamageTypeTags.IS_FALL) || isStaff(by) || by instanceof ServerPlayer && !Config.get().pvpEnabled) return false;
        boolean hurt = super.hurtServer(level, source, amount);
        if (hurt) lastHurt = level.getGameTime();
        return hurt;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!level().isClientSide()) Guards.onDeath(this);
    }

    // ── every tick ──

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (hospital == null) return;
        long now = level.getGameTime();
        if (now % 5 == 0) doors(level);
        LivingEntity target = getTarget();
        if (target != null && now % 10 == 0) {
            if (!mayFight(target)) setTarget(null);
            else if (hasLineOfSight(target)) target.addEffect(new MobEffectInstance(MobEffects.GLOWING, GLOW_TICKS, 0, true, false), this);   // the flashlight
        }
        if (now % 20 != 0) return;
        goHome();
        warn(level);
        if (now - lastHurt > CATCH_BREATH && getHealth() < getMaxHealth()) heal(1f);
        boolean astray = getTarget() == null && (!Guards.inside(hospital, this, 0) || Math.abs(getBlockY() - getHomePosition().getY()) > LOST_HEIGHT);
        lost = astray ? lost + 1 : 0;
        BlockPos spot = lost >= LOST_SECONDS ? Guards.spotNear(level, getHomePosition()) : null;
        if (spot != null) {
            lost = 0;
            getNavigation().stop();
            teleportTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        }
    }

    private void warn(ServerLevel level) {
        for (ServerPlayer p : level.players()) {
            if (distanceToSqr(p) > 16 * 16 || !Guards.unwelcome(hospital, p) || !Guards.inside(hospital, p, 0) || !hasLineOfSight(p)) continue;
            if (!Guards.firstWarning(hospital, p)) continue;
            getLookControl().setLookAt(p);
            p.sendSystemMessage(Component.literal("🔦 Bewakingsagent " + name + ": " + line(WARNINGS)).withStyle(ChatFormatting.GOLD)
                    .append(Component.literal(" You have " + Guards.GRACE_TICKS / 20 + " seconds to leave " + Hospital.name(hospital) + ".").withStyle(ChatFormatting.RED)));
        }
    }

    /** Staff keys: opens the doors on their way, and closes them again behind them. */
    private void doors(ServerLevel level) {
        doors.removeIf(pos -> {
            if (pos.distToCenterSqr(position()) < 2.5 * 2.5) return false;
            HospitalDoorBlock.staffDoor(level, pos, false);
            return true;
        });
        var path = getNavigation().getPath();
        if (path == null || path.isDone()) return;
        for (int i = path.getNextNodeIndex(); i < Math.min(path.getNodeCount(), path.getNextNodeIndex() + 2); i++) {
            BlockPos pos = path.getNodePos(i);
            if (pos.distToCenterSqr(position()) < 2.5 * 2.5 && HospitalDoorBlock.staffDoor(level, pos, true)) doors.add(pos);
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (level() instanceof ServerLevel level && reason.shouldDestroy()) for (BlockPos pos : doors) HospitalDoorBlock.staffDoor(level, pos, false);
        doors.clear();
        super.remove(reason);
    }

    // ── the rest ──

    private String line(List<String> lines) { return lines.get(getRandom().nextInt(lines.size())); }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer p && hand == InteractionHand.MAIN_HAND)
            p.sendOverlayMessage(Component.literal("Bewakingsagent " + name + ": " + line(isStaff(p) ? STAFF_LINES : VISITOR_LINES)).withStyle(ChatFormatting.AQUA));
        return InteractionResult.SUCCESS;
    }

    @Override public boolean removeWhenFarAway(double d) { return false; }
    @Override public boolean canBeLeashed() { return false; }
    @Override public boolean canUsePortal(boolean b) { return false; }
}
