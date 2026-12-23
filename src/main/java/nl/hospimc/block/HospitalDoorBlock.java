package nl.hospimc.block;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import nl.hospimc.world.Claims;

import java.util.UUID;

/**
 * SPOED and hospital doors. Two of them side by side are a pair and open together. Inside a hospital's border only its
 * members can open them; elsewhere everyone can. Redstone, wind charges and mobs never open them.
 */
public class HospitalDoorBlock extends DoorBlock {
    /** The other leaf stands next to this one (the lettering runs over both leaves). */
    public static final BooleanProperty PAIRED = BooleanProperty.create("paired");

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
        boolean open = !state.getValue(OPEN);
        level.setBlock(pos, state.setValue(OPEN, open), Block.UPDATE_CLIENTS | Block.UPDATE_IMMEDIATE);
        BlockPos op = partnerPos(pos, state);
        BlockState other = level.getBlockState(op);
        if (isPartner(state, other) && other.getValue(OPEN) != open && mayOpen(player, level, op))
            level.setBlock(op, other.setValue(OPEN, open), Block.UPDATE_CLIENTS | Block.UPDATE_IMMEDIATE);
        level.playSound(null, pos, open ? type().doorOpen() : type().doorClose(), SoundSource.BLOCKS, 0.8f, 1.15f + level.getRandom().nextFloat() * 0.1f);
        level.gameEvent(player, open ? GameEvent.BLOCK_OPEN : GameEvent.BLOCK_CLOSE, pos);
        return InteractionResult.SUCCESS;
    }

    /** A security guard opens or closes this door (any kind but the entrance, which does it by itself). False if there was nothing to do. */
    public static boolean staffDoor(Level level, BlockPos pos, boolean open) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof DoorBlock door) || door instanceof EntranceDoorBlock || state.getValue(OPEN) == open) return false;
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

    /** No redstone: a lever or a pressure plate would let anyone in. */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, Orientation orientation, boolean moved) {}
}
