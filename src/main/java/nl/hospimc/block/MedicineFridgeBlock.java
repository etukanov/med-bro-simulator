package nl.hospimc.block;

import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import nl.hospimc.item.ItemOrder;
import nl.hospimc.registry.ModItems;

/** The fridge of the Pharmacy, for medication only. Through the glass you see whether there is anything in it. */
public class MedicineFridgeBlock extends StorageFurnitureBlock {
    public static final BooleanProperty FILLED = RmaVatBlock.FILLED;

    public MedicineFridgeBlock(Properties props) {
        super(props, box(1, 0, 1, 15, 16, 16), 6);
        registerDefaultState(defaultBlockState().setValue(FILLED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(FILLED);
    }

    @Override
    protected BlockState withContents(BlockState state, boolean any) { return state.setValue(FILLED, any); }

    /** What belongs in here, and in the Pill Cart. */
    static boolean medication(ItemStack stack) {
        return ItemOrder.type(stack) == ItemOrder.Type.MEDICATION || stack.is(ModItems.PILL_STRIP) || stack.is(ModItems.ADRENALINE) || stack.is(ModItems.BANDAGE);
    }

    @Override
    public String refusal(ItemStack stack) {
        return medication(stack) ? null : "❄ Medication only. Yes, that also means your yoghurt.";
    }

    @Override
    protected Component title() { return Component.literal("❄ Medicine Fridge"); }

    @Override
    protected SoundEvent sound(boolean open) { return open ? SoundEvents.BARREL_OPEN : SoundEvents.BARREL_CLOSE; }
}
