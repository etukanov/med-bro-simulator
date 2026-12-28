package nl.hospimc.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import nl.hospimc.HospiMC;

/**
 * What you really sit on: an invisible entity on the waiting bench, or on any other {@link Seat}. It goes when you get up or the bench does.
 * It is only saved together with a player who logs out while sitting (the game lets nobody ride an entity type that can't be saved).
 */
public class BenchSeat extends Entity {
    private static final ResourceKey<EntityType<?>> KEY = ResourceKey.create(Registries.ENTITY_TYPE, HospiMC.id("bench_seat"));
    public static final EntityType<BenchSeat> TYPE = Registry.register(BuiltInRegistries.ENTITY_TYPE, KEY,
            EntityType.Builder.<BenchSeat>of(BenchSeat::new, MobCategory.MISC).sized(0, 0).clientTrackingRange(10).noSummon().noLootTable().build(KEY));
    private static final double HEIGHT = 8 / 16.0, BACK = 0.1;

    /** A block you can sit on. */
    interface Seat {}

    public BenchSeat(EntityType<? extends BenchSeat> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    /** Registers the entity type. */
    public static void init() {}

    /** Whoever sits on the bench at pos, or null. */
    static Player sitter(ServerLevel level, BlockPos pos) {
        for (BenchSeat s : level.getEntitiesOfClass(BenchSeat.class, new AABB(pos))) if (s.getFirstPassenger() instanceof Player p) return p;
        return null;
    }

    /** Is somebody sitting here, player or patient? */
    public static boolean taken(Level level, BlockPos pos) {
        return !level.getEntitiesOfClass(BenchSeat.class, new AABB(pos), s -> !s.getPassengers().isEmpty()).isEmpty();
    }

    /** Which way somebody on this seat looks, or null if you can't sit here. Stairs are chairs too, for patients. */
    public static Direction front(BlockState state) {
        if (state.getBlock() instanceof Seat) return state.getValue(FurnitureBlock.FACING);
        return state.getBlock() instanceof StairBlock && state.getValue(StairBlock.HALF) == Half.BOTTOM ? state.getValue(StairBlock.FACING).getOpposite() : null;
    }

    public static boolean sit(LivingEntity p, BlockPos pos, Direction front) {
        if (p.isPassenger() || p.isSleeping() || p.isSpectator() || taken(p.level(), pos)) return false;
        BenchSeat seat = new BenchSeat(TYPE, p.level());
        float yaw = front.toYRot();
        seat.snapTo(pos.getX() + 0.5 - front.getStepX() * BACK, pos.getY() + HEIGHT, pos.getZ() + 0.5 - front.getStepZ() * BACK, yaw, 0);
        p.level().addFreshEntity(seat);
        if (!p.startRiding(seat)) {
            seat.discard();
            return false;
        }
        if (p instanceof ServerPlayer) p.forceSetRotation(yaw, false, 0, false);   // looking into the room
        else p.snapTo(p.getX(), p.getY(), p.getZ(), yaw, 0);
        return true;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide() && (getPassengers().isEmpty() || front(level().getBlockState(blockPosition())) == null)) {
            ejectPassengers();
            discard();
        }
    }

    /** You sit with your back against the bench, and can look around as far as in a boat. */
    @Override
    public void onPassengerTurned(Entity passenger) {
        passenger.setYBodyRot(getYRot());
        float turned = Mth.wrapDegrees(passenger.getYRot() - getYRot()), allowed = Math.clamp(turned, -105f, 105f);
        passenger.yRotO += allowed - turned;
        passenger.setYRot(passenger.getYRot() + allowed - turned);
        passenger.setYHeadRot(passenger.getYRot());
    }

    @Override
    protected void positionRider(Entity passenger, MoveFunction move) {
        super.positionRider(passenger, move);
        if (passenger instanceof LivingEntity) onPassengerTurned(passenger);
    }

    /** You get up in front of the bench if there is room. */
    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        Direction front = Direction.fromYRot(getYRot());
        for (Direction d : new Direction[]{front, front.getClockWise(), front.getCounterClockWise()}) {
            Vec3 at = DismountHelper.findSafeDismountLocation(passenger.getType(), level(), blockPosition().relative(d), false);
            if (at != null) return at;
        }
        return super.getDismountLocationForPassenger(passenger);
    }

    @Override
    public boolean shouldBeSaved() { return false; }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {}

    @Override
    protected void readAdditionalSaveData(ValueInput in) {}

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {}

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) { return false; }
}
