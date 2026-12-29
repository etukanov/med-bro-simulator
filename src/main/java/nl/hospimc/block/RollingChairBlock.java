package nl.hospimc.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import nl.hospimc.world.Claims;
import nl.hospimc.world.RoomDecor;

import java.util.Objects;

/** An office chair on wheels: sit down, or sneak + right-click to give it a push. It rolls until something is in the way, and never leaves the hospital. */
public class RollingChairBlock extends SeatBlock {
    /** How many blocks it still rolls, backwards: it looks at whoever pushed it. */
    public static final IntegerProperty ROLL = IntegerProperty.create("roll", 0, 5);
    private static final int PUSH = 5, TICKS = 3;

    public RollingChairBlock(Properties props) {
        super(props, Shapes.or(box(2, 0, 2, 14, 8, 14), box(2.5, 8, 12.5, 13.5, 16, 14)), "It slowly sinks. They all do.");
        registerDefaultState(defaultBlockState().setValue(ROLL, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(ROLL);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.isSecondaryUseActive()) return super.useWithoutItem(state, level, pos, player, hit);
        if (!(player instanceof ServerPlayer p) || state.getValue(ROLL) > 0 || RoomDecor.tooSoon(p)) return InteractionResult.SUCCESS;
        if (BenchSeat.taken(level, pos)) {
            RoomDecor.say(p, "Somebody is sitting on it. Tempting, though.");
            return InteractionResult.SUCCESS;
        }
        BlockState pushed = state.setValue(FACING, p.getDirection().getOpposite()).setValue(ROLL, PUSH);
        if (!canRoll(p.level(), pos, pushed)) {
            level.setBlock(pos, pushed.setValue(ROLL, 0), Block.UPDATE_ALL);
            RoomDecor.say(p, "It turns around, but there's nowhere to roll.");
            return InteractionResult.SUCCESS;
        }
        level.setBlock(pos, pushed, Block.UPDATE_ALL);
        level.scheduleTick(pos, this, 1);
        RoomDecor.say(p, "Wheeee.");
        return InteractionResult.SUCCESS;
    }

    /** Only over a real floor, through empty air, and within the same hospital. */
    private static boolean canRoll(ServerLevel level, BlockPos pos, BlockState state) {
        BlockPos to = pos.relative(state.getValue(FACING).getOpposite());
        return level.isLoaded(to) && level.getBlockState(to).isAir() && level.getBlockState(to.below()).isFaceSturdy(level, to.below(), Direction.UP)
                && level.getWorldBorder().isWithinBounds(to) && level.getEntitiesOfClass(LivingEntity.class, new AABB(to)).isEmpty()
                && Objects.equals(Claims.ownerAt(level, pos), Claims.ownerAt(level, to));
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int left = state.getValue(ROLL);
        if (left == 0) return;
        if (BenchSeat.taken(level, pos) || !canRoll(level, pos, state)) {
            level.setBlock(pos, state.setValue(ROLL, 0), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.BLOCKS, 0.8f, 0.8f);
            return;
        }
        BlockPos to = pos.relative(state.getValue(FACING).getOpposite());
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(to, state.setValue(ROLL, left - 1), Block.UPDATE_ALL);
        level.playSound(null, to, SoundEvents.MINECART_RIDING, SoundSource.BLOCKS, 0.12f, 1.6f);
        if (left > 1) level.scheduleTick(to, this, TICKS);
    }
}
