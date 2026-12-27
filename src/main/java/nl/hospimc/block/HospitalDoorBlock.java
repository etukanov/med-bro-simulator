package nl.hospimc.block;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BasePressurePlateBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import nl.hospimc.world.Claims;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * SPOED and hospital doors. Two of them side by side are a pair and open together. Inside a hospital's border only its
 * members can open them; elsewhere everyone can. A pressure plate opens them too, but only when somebody who may open the
 * door stands on it. Other redstone, wind charges and mobs never open them.
 * They close by themselves, and push monsters out of the doorway when they do.
 */
public class HospitalDoorBlock extends DoorBlock {
    /** The other leaf stands next to this one (the lettering runs over both leaves). */
    public static final BooleanProperty PAIRED = BooleanProperty.create("paired");
    private static final int STAY_OPEN_TICKS = 60, RETRY_TICKS = 10;

    public HospitalDoorBlock(Properties props) {
        super(BlockSetType.IRON, props);   // iron: zombies can't break it and mobs can't open it
        registerDefaultState(defaultBlockState().setValue(PAIRED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(PAIRED);
    }

    /** The side the hinge is on. The other leaf of a pair stands on the opposite side. */
    static Direction hingeSide(BlockState state) {
        Direction f = state.getValue(FACING);
        return state.getValue(HINGE) == DoorHingeSide.LEFT ? f.getCounterClockWise() : f.getClockWise();
    }

    static BlockPos partnerPos(BlockPos pos, BlockState state) {
        return pos.relative(hingeSide(state).getOpposite());
    }

    boolean isPartner(BlockState state, BlockState other) {
        return other.is(this) && other.getValue(FACING) == state.getValue(FACING) && other.getValue(HALF) == state.getValue(HALF)
                && other.getValue(HINGE) != state.getValue(HINGE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState s = super.getStateForPlacement(ctx);
        if (s == null) return null;
        s = s.setValue(OPEN, false).setValue(POWERED, false);
        BlockState other = ctx.getLevel().getBlockState(partnerPos(ctx.getClickedPos(), s));
        boolean pair = isPartner(s, other);
        return s.setValue(PAIRED, pair).setValue(OPEN, pair && other.getValue(OPEN));
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
                                     BlockPos otherPos, BlockState other, RandomSource random) {
        BlockState s = super.updateShape(state, level, ticks, pos, dir, otherPos, other, random);
        // The upper half copies the lower one, so only the lower half looks for its partner.
        if (!s.is(this) || s.getValue(HALF) != DoubleBlockHalf.LOWER) return s;
        if (dir == hingeSide(s).getOpposite()) return s.setValue(PAIRED, isPartner(s, other));
        // A second leaf was put on this one's hinge side: move the hinge over, so any two doors side by side become a pair.
        if (dir == hingeSide(s) && !s.getValue(PAIRED) && !s.getValue(OPEN) && isPartner(s.cycle(HINGE), other) && !other.getValue(PAIRED))
            return s.cycle(HINGE).setValue(PAIRED, true);
        return s;
    }

    /** The hospital whose border this door stands in, or null. */
    static UUID hospitalAt(Level level, BlockPos pos) {
        return Claims.ownerAt(level, pos);
    }

    /** Hospital staff only (any role), or everyone if the door isn't in a hospital. */
    public static boolean mayOpen(Player player, Level level, BlockPos pos) {
        if (!(player instanceof ServerPlayer p)) return false;
        UUID h = hospitalAt(level, pos);
        return h == null || Claims.isMember(p, h)
                || p.isCreative() && p.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER);
    }

    public static void refuse(Player player, Level level, BlockPos pos) {
        UUID h = hospitalAt(level, pos);
        if (h != null && player instanceof ServerPlayer p)
            p.sendOverlayMessage(Component.literal("Staff of " + Claims.baseName(h) + " only. Visiting hours were yesterday.").withStyle(ChatFormatting.RED));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;   // the server knows who works here
        if (!mayOpen(player, level, pos)) {
            refuse(player, level, pos);
            return InteractionResult.FAIL;
        }
        swing(player, level, pos, state, !state.getValue(OPEN));
        return InteractionResult.SUCCESS;
    }

    /** Opens or closes this leaf, and the other one if this player may use that too. */
    private void swing(Player player, Level level, BlockPos pos, BlockState state, boolean open) {
        level.setBlock(pos, state.setValue(OPEN, open), Block.UPDATE_CLIENTS | Block.UPDATE_IMMEDIATE);
        BlockPos op = partnerPos(pos, state);
        BlockState other = level.getBlockState(op);
        if (isPartner(state, other) && other.getValue(OPEN) != open && mayOpen(player, level, op))
            level.setBlock(op, other.setValue(OPEN, open), Block.UPDATE_CLIENTS | Block.UPDATE_IMMEDIATE);
        level.playSound(null, pos, open ? type().doorOpen() : type().doorClose(), SoundSource.BLOCKS, 0.8f, 1.15f + level.getRandom().nextFloat() * 0.1f);
        level.gameEvent(player, open ? GameEvent.BLOCK_OPEN : GameEvent.BLOCK_CLOSE, pos);
    }

    /** However it got opened, the lower half closes it again after a while. */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        if (!(level instanceof ServerLevel sl) || state.getValue(HALF) != DoubleBlockHalf.LOWER) return;
        if (!state.getValue(OPEN) || old.is(this) && old.getValue(OPEN)) return;
        sl.getBlockTicks().clearArea(new BoundingBox(pos));   // left over from the previous time it was open
        sl.scheduleTick(pos, this, STAY_OPEN_TICKS);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.getValue(OPEN)) {
            checkPlates(level, pos, state, false);
            return;
        }
        BlockPos op = partnerPos(pos, state);
        BlockState other = level.getBlockState(op);
        boolean both = isPartner(state, other) && other.getValue(OPEN);
        // Stays open while staff stand on a plate, on either side of either leaf.
        if (staffOnPlate(level, pos) || both && staffOnPlate(level, op) || !clearDoorway(level, pos, state, both)) {
            level.scheduleTick(pos, this, RETRY_TICKS);
            return;
        }
        level.setBlock(pos, state.setValue(OPEN, false), Block.UPDATE_CLIENTS | Block.UPDATE_IMMEDIATE);
        if (both) level.setBlock(op, other.setValue(OPEN, false), Block.UPDATE_CLIENTS | Block.UPDATE_IMMEDIATE);
        level.playSound(null, pos, type().doorClose(), SoundSource.BLOCKS, 0.8f, 1.15f + random.nextFloat() * 0.1f);
        level.gameEvent(null, GameEvent.BLOCK_CLOSE, pos);
    }

    /** The whole opening: both blocks of this leaf (pos = the lower one), and of the other leaf too if asked. */
    static AABB doorway(BlockPos pos, BlockState state, boolean both) {
        AABB door = new AABB(pos).expandTowards(0, 1, 0);
        return both ? door.minmax(new AABB(partnerPos(pos, state))) : door;
    }

    /** Pushes monsters out of the doorway. True if nobody else is in it, so the door can close. */
    static boolean clearDoorway(ServerLevel level, BlockPos pos, BlockState state, boolean both) {
        AABB door = doorway(pos, state, both);
        boolean clear = true;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, door, e -> e.isAlive() && !e.isSpectator())) {
            if (e instanceof Enemy) pushOut(level, pos, state, door, e.getRootVehicle());
            else if (!(e.getFirstPassenger() instanceof Enemy)) clear = false;   // a jockey's mount goes with its rider
        }
        return clear;
    }

    /** Away from the reception desk; without a hospital, to the side it is already on. */
    private static void pushOut(ServerLevel level, BlockPos pos, BlockState state, AABB door, Entity e) {
        if (e instanceof Player) return;
        Direction.Axis axis = state.getValue(FACING).getAxis();
        double middle = pos.get(axis) + 0.5;
        UUID h = hospitalAt(level, pos);
        GlobalPos desk = h == null ? null : Claims.coreOf(h);
        boolean up = desk == null ? e.position().get(axis) >= middle : desk.pos().get(axis) + 0.5 < middle;
        AABB box = e.getBoundingBox();
        double shift = up ? door.max(axis) - box.min(axis) + 0.05 : door.min(axis) - box.max(axis) - 0.05;
        if (up == shift < 0) return;   // it is out already
        double dx = axis == Direction.Axis.X ? shift : 0, dz = axis == Direction.Axis.Z ? shift : 0;
        for (double dy = 0; dy <= 1; dy += 0.5) {   // there may be a step outside
            if (!level.noCollision(e, box.move(dx, dy, dz).deflate(1e-3))) continue;
            e.teleportTo(e.getX() + dx, e.getY() + dy, e.getZ() + dz);
            e.setDeltaMovement(Math.signum(dx) * 0.4, 0.1, Math.signum(dz) * 0.4);
            e.needsSync = true;
            return;
        }
    }

    /** A security guard opens or closes this door (any kind but the entrance, which does it by itself). False if there was nothing to do. */
    public static boolean staffDoor(Level level, BlockPos pos, boolean open) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof DoorBlock door) || door instanceof EntranceDoorBlock || state.getValue(OPEN) == open) return false;
        // Somebody still in the doorway? Then it closes by itself once they're gone (see tick).
        if (!open && door instanceof HospitalDoorBlock && level instanceof ServerLevel sl && !clearDoorway(sl, pos, state, state.getValue(PAIRED))) return false;
        level.setBlock(pos, state.setValue(OPEN, open), Block.UPDATE_CLIENTS | Block.UPDATE_IMMEDIATE);
        BlockPos op = partnerPos(pos, state);
        BlockState other = level.getBlockState(op);
        if (door instanceof HospitalDoorBlock h && h.isPartner(state, other)) level.setBlock(op, other.setValue(OPEN, open), Block.UPDATE_CLIENTS | Block.UPDATE_IMMEDIATE);
        level.playSound(null, pos, open ? door.type().doorOpen() : door.type().doorClose(), SoundSource.BLOCKS, 0.8f, 1.2f);
        return true;
    }

    /** Mobs and wind charges come through here: staff only. */
    @Override
    public void setOpen(Entity source, Level level, BlockState state, BlockPos pos, boolean open) {}

    /** Redstone doesn't say who sent it, so a lever or a button would let anyone in. On a pressure plate we can see who it is. */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, Orientation orientation, boolean moved) {
        if (!(level instanceof ServerLevel sl)) return;
        BlockPos lower = state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos : pos.below();
        BlockState s = level.getBlockState(lower);
        if (s.is(this) && !s.getValue(OPEN)) checkPlates(sl, lower, s, true);
    }

    /**
     * Opens this closed door (pos = its lower half) if somebody on a plate next to it may open it. As long as a plate is
     * down it keeps looking, because a plate doesn't report a second person who steps on it.
     */
    private void checkPlates(ServerLevel level, BlockPos pos, BlockState state, boolean tellOutsiders) {
        List<BlockPos> plates = pressedPlates(level, pos);
        if (plates.isEmpty()) return;
        for (ServerPlayer p : playersOn(level, plates)) {
            if (mayOpen(p, level, pos)) {
                swing(p, level, pos, state, true);
                return;
            }
            if (tellOutsiders) refuse(p, level, pos);
        }
        level.scheduleTick(pos, this, RETRY_TICKS);
    }

    private static boolean staffOnPlate(ServerLevel level, BlockPos pos) {
        return playersOn(level, pressedPlates(level, pos)).stream().anyMatch(p -> mayOpen(p, level, pos));
    }

    /** Plates that are down next to either half of the door (next to the upper half = on a step). */
    private static List<BlockPos> pressedPlates(Level level, BlockPos pos) {
        List<BlockPos> plates = new ArrayList<>();
        for (int up = 0; up <= 1; up++) for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos at = pos.above(up).relative(d);
            BlockState plate = level.getBlockState(at);
            if (plate.getBlock() instanceof BasePressurePlateBlock && plate.getSignal(level, at, Direction.UP) > 0) plates.add(at);
        }
        return plates;
    }

    /** On foot or riding something. */
    private static List<ServerPlayer> playersOn(ServerLevel level, List<BlockPos> plates) {
        if (plates.isEmpty()) return List.of();
        return level.getPlayers(p -> p.isAlive() && !p.isSpectator()
                && plates.stream().anyMatch(at -> p.getRootVehicle().getBoundingBox().intersects(new AABB(at).setMaxY(at.getY() + 0.25))));
    }
}
