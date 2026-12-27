package nl.hospimc.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** The clocks in the Wachtzaal. Sometimes they run backwards, and then something is wrong. */
public class WallClockBlock extends FurnitureBlock {
    public static final BooleanProperty INVERTED = BlockStateProperties.INVERTED;

    public WallClockBlock(Properties props) {
        super(props, box(1, 1, 14.5, 15, 15, 16));
        registerDefaultState(defaultBlockState().setValue(INVERTED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(INVERTED);
    }
}
