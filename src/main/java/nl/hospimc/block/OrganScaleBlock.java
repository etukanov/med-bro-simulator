package nl.hospimc.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import nl.hospimc.world.RoomDecor;

/** The hanging scale of the Morgue. Weighs whatever you hold, in livers. */
public class OrganScaleBlock extends FurnitureBlock {
    public OrganScaleBlock(Properties props) { super(props, Shapes.or(box(3, 0, 5, 13, 1.5, 15), box(3.5, 6, 1.5, 12.5, 16, 13))); }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty()) return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (player instanceof ServerPlayer p) RoomDecor.weigh(p, pos, stack);
        return InteractionResult.SUCCESS;   // also for blocks: they go on the scale, not on the floor
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer p) RoomDecor.weigh(p, pos, ItemStack.EMPTY);
        return InteractionResult.SUCCESS;
    }
}
