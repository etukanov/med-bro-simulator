package nl.hospimc.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import nl.hospimc.registry.ModBlocks;
import nl.hospimc.world.Claims;

import java.util.UUID;

/**
 * The main entrance: glass doors that slide into the wall when hospital staff walk up. A visitor who is already inside
 * (under a roof, on the reception desk's side of the door) can always walk out.
 */
public class EntranceDoorBlock extends HospitalDoorBlock implements EntityBlock {
    /** How far the leaf has slid: 0 closed, 3 open. */
    public static final IntegerProperty SLIDE = IntegerProperty.create("slide", 0, 3);
    /** Pixels per SLIDE step; tools/door_assets.py uses the same numbers. */
    private static final int[] SHIFT = {0, 5, 10, 13};
    private static final double REACH = 2.5;
    private static final int STAY_OPEN_TICKS = 20;
    private static final VoxelShape[][] SHAPES = shapes();

    public EntranceDoorBlock(Properties props) {
        super(props);
        registerDefaultState(defaultBlockState().setValue(SLIDE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(SLIDE);
    }

    /** By the direction the leaf slides in (2D data value), then by SLIDE. */
    private static VoxelShape[][] shapes() {
        VoxelShape[][] out = new VoxelShape[4][4];
        for (Direction d : Direction.Plane.HORIZONTAL) for (int i = 0; i < 4; i++) {
            boolean positive = d.getAxisDirection() == Direction.AxisDirection.POSITIVE;
            double from = positive ? SHIFT[i] : 0, to = positive ? 16 : 16 - SHIFT[i];
            out[d.get2DDataValue()][i] = d.getAxis() == Direction.Axis.X ? Block.box(from, 0, 7, to, 16, 9) : Block.box(7, 0, from, 9, 16, to);
        }
        return out;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPES[hingeSide(state).get2DDataValue()][state.getValue(SLIDE)];
    }

    /** Nothing to push: it opens when you walk up. Outsiders are told why it doesn't (see PvpRules). */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return InteractionResult.PASS;
    }

    /** No need for plates: the sensor already sees everyone who could stand on one. */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, Orientation orientation, boolean moved) {}

    /** It has its own timer, see tick. */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {}

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? new Sensor(pos, state) : null;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlocks.ENTRANCE_DOOR_ENTITY) return null;
        return (BlockEntityTicker<T>) (BlockEntityTicker<Sensor>) EntranceDoorBlock::tick;
    }

    private static void tick(Level l, BlockPos pos, BlockState state, Sensor be) {
        long now = l.getGameTime();
        if (now % 2 != 0 || !(l instanceof ServerLevel level)) return;
        // Both leaves look at the same area, so they always move together.
        AABB door = doorway(pos, state, state.getValue(PAIRED));
        if (now % 4 == 0 && wanted(level, pos, state, door)) be.openUntil = now + STAY_OPEN_TICKS;

        int slide = state.getValue(SLIDE), next = now < be.openUntil ? Math.min(3, slide + 1) : Math.max(0, slide - 1);
        if (next == slide) return;
        boolean opening = next > slide;
        // Don't close on somebody. Monsters get pushed out, also while it is closing.
        if (!opening && !clearDoorway(level, pos, state, state.getValue(PAIRED)) && slide == 3) return;
        level.setBlock(pos, state.setValue(SLIDE, next).setValue(OPEN, next == 3), Block.UPDATE_CLIENTS | Block.UPDATE_IMMEDIATE);
        if ((slide == 0 || slide == 3) && (!state.getValue(PAIRED) || state.getValue(HINGE) == DoorHingeSide.LEFT))
            level.playSound(null, pos, opening ? SoundEvents.PISTON_EXTEND : SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 0.2f, 1.6f);
    }

    /** Holds this door (pos = its lower block) open for a while, whoever is in front of it. */
    public static void hold(Level level, BlockPos pos, int ticks) {
        if (level.getBlockEntity(pos) instanceof Sensor s) s.openUntil = Math.max(s.openUntil, level.getGameTime() + ticks);
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof EntranceDoorBlock && state.getValue(PAIRED) && level.getBlockEntity(partnerPos(pos, state)) instanceof Sensor s)
            s.openUntil = Math.max(s.openUntil, level.getGameTime() + ticks);
    }

    private static boolean wanted(ServerLevel level, BlockPos pos, BlockState state, AABB door) {
        AABB area = door.inflate(REACH, 0.5, REACH);
        UUID hospital = hospitalAt(level, pos);
        boolean open = nl.hospimc.world.Guards.guardIn(level, hospital, area) || nl.hospimc.world.Spreekuur.patientIn(level, hospital, area);
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || !p.isAlive() || !area.intersects(p.getBoundingBox())) continue;
            if (mayOpen(p, level, pos) || mayLeave(level, pos, state, p)) open = true;
            else if (level.getGameTime() % 20 == 0 && state.getValue(SLIDE) == 0 && door.inflate(1, 0, 1).intersects(p.getBoundingBox())) refuse(p, level, pos);
        }
        return open;
    }

    /** Inside = under a roof, on the same side of the door as the reception desk. So nobody gets locked in. */
    private static boolean mayLeave(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer p) {
        UUID h = hospitalAt(level, pos);
        GlobalPos desk = h == null ? null : Claims.coreOf(h);
        if (desk == null) return false;
        Direction.Axis axis = state.getValue(FACING).getAxis();
        double middle = pos.get(axis) + 0.5;
        return (desk.pos().get(axis) + 0.5 - middle) * (p.position().get(axis) - middle) > 0 && !level.canSeeSky(p.blockPosition());
    }

    /** Remembers until when the door stays open. Not saved: after a restart it just looks again. */
    public static class Sensor extends BlockEntity {
        long openUntil;

        public Sensor(BlockPos pos, BlockState state) {
            super(ModBlocks.ENTRANCE_DOOR_ENTITY, pos, state);
        }
    }
}
