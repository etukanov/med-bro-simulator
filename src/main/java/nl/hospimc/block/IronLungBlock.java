package nl.hospimc.block;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

/** The iron lung: two blocks long, like a bed. FACING is where the head end goes. Right-click and it takes one breath. */
public class IronLungBlock extends FurnitureBlock {
    public static final EnumProperty<BedPart> PART = BlockStateProperties.BED_PART;

    public IronLungBlock(Properties props) {
        super(props, box(1, 0, 0, 15, 14, 16));
        registerDefaultState(defaultBlockState().setValue(PART, BedPart.HEAD));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(PART);
    }

    private static Direction toOther(BlockState s) { return s.getValue(PART) == BedPart.FOOT ? s.getValue(FACING) : s.getValue(FACING).getOpposite(); }

    private boolean isOther(BlockState s, BlockState other) {
        return other.is(this) && other.getValue(PART) != s.getValue(PART) && other.getValue(FACING) == s.getValue(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction away = ctx.getHorizontalDirection();
        BlockPos head = ctx.getClickedPos().relative(away);
        if (!ctx.getLevel().getBlockState(head).canBeReplaced(ctx) || !ctx.getLevel().getWorldBorder().isWithinBounds(head)) return null;
        return defaultBlockState().setValue(FACING, away).setValue(PART, BedPart.FOOT);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity by, ItemStack stack) {
        super.setPlacedBy(level, pos, state, by, stack);
        if (!level.isClientSide()) level.setBlock(pos.relative(state.getValue(FACING)), state.setValue(PART, BedPart.HEAD), 3);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
                                     BlockPos otherPos, BlockState other, RandomSource random) {
        if (dir == toOther(state) && !isOther(state, other)) return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, level, ticks, pos, dir, otherPos, other, random);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        // Creative: breaking the foot must not leave a drop from the head.
        if (!level.isClientSide() && player.isCreative() && state.getValue(PART) == BedPart.FOOT) {
            BlockPos head = pos.relative(toOther(state));
            if (isOther(state, level.getBlockState(head))) level.setBlock(head, Blocks.AIR.defaultBlockState(), 35);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer p) {
            boolean in = level.getGameTime() / 40 % 2 == 0;
            level.playSound(null, pos, in ? SoundEvents.PISTON_EXTEND : SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 0.7f, 0.5f);
            p.sendOverlayMessage(Component.literal(in ? "Pssshhh... (breathe in)" : "...hhhhhk. (and out. Good as new, since 1953)").withStyle(ChatFormatting.AQUA));
        }
        return InteractionResult.SUCCESS;
    }
}
