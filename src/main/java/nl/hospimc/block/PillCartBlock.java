package nl.hospimc.block;

import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** The cart for the pill round of the Ward, for medication only. The cups on top show whether there is anything in it. */
public class PillCartBlock extends StorageFurnitureBlock {
    public static final BooleanProperty FILLED = RmaVatBlock.FILLED;

    public PillCartBlock(Properties props) {
        super(props, box(1, 0, 1, 15, 15, 15.5), 3);
        registerDefaultState(defaultBlockState().setValue(FILLED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(FILLED);
    }

    @Override
    protected BlockState withContents(BlockState state, boolean any) { return state.setValue(FILLED, any); }

    @Override
    public String refusal(ItemStack stack) { return MedicineFridgeBlock.medication(stack) ? null : "💊 Medication only. The patients eat whatever is on it."; }

    @Override
    protected Component title() { return Component.literal("💊 Pill Cart"); }

    @Override
    protected SoundEvent sound(boolean open) { return open ? SoundEvents.BARREL_OPEN : SoundEvents.BARREL_CLOSE; }
}
