package nl.hospimc.block;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;
import nl.hospimc.world.Calls;

/** The emergency generator and the director's NEXT button in the Jessa Ziekenhuis bouwwerf: they only do something during a call there. */
public class SiteSwitchBlock extends FurnitureBlock {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    private final String otherwise;

    /** otherwise: what it says when there is no call. */
    public SiteSwitchBlock(Properties props, VoxelShape shape, String otherwise) {
        super(props, shape);
        this.otherwise = otherwise;
        registerDefaultState(defaultBlockState().setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(LIT);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer p && !Calls.useSite(p, pos, this)) {
            level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.6f, 0.6f);
            p.sendOverlayMessage(Component.literal(otherwise).withStyle(ChatFormatting.GRAY));
        }
        return InteractionResult.SUCCESS;
    }
}
