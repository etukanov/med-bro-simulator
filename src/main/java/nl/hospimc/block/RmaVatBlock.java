package nl.hospimc.block;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import nl.hospimc.item.GearTier;
import nl.hospimc.menu.RmaVatMenu;
import nl.hospimc.registry.ModBlocks;
import nl.hospimc.world.DayLength;

/**
 * The RMA-vat ("risicohoudend medisch afval"): a trash bin. What you put in stays there, and can be taken back out,
 * until the next in-game day starts; then it's gone for good. The bin remembers the day it was last used, so it also
 * catches up when nobody was near or the server was off at sunrise.
 */
public class RmaVatBlock extends FurnitureBlock implements EntityBlock {
    public static final int SIZE = 27;
    /** Something is inside: a glove hangs over the edge. */
    public static final BooleanProperty FILLED = BooleanProperty.create("filled");

    public RmaVatBlock(Properties props) {
        super(props, Shapes.or(box(3, 0, 3, 13, 12, 13), box(2.5, 12, 2.5, 13.5, 14.75, 13.5)));
        registerDefaultState(defaultBlockState().setValue(FILLED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(FILLED);
    }

    /** Why this can't be thrown away, or null if it can. */
    public static String refusal(ItemStack stack) {
        if (GearTier.of(stack.getItem()) == GearTier.LEGENDARY) return "That's Legendary. The bin has more sense than you.";
        if (HospitalCoreBlock.packedOwner(stack) != null) return "That's an entire hospital. Budget cuts have to stop somewhere.";
        boolean full = stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyItemCopyStream().findAny().isPresent()
                || !stack.getOrDefault(DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY).isEmpty();
        return full ? "There's still something in there. Empty it first." : null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer p && level.getBlockEntity(pos) instanceof Entity vat) {
            vat.collect();
            level.playSound(null, pos, SoundEvents.BARREL_OPEN, SoundSource.BLOCKS, 0.7f, 1.5f);
            p.openMenu(new SimpleMenuProvider((id, inv, pl) -> new RmaVatMenu(id, inv, vat), Component.literal("☣ RMA-vat")));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Entity(pos, state); }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlocks.RMA_VAT_ENTITY) return null;
        return (BlockEntityTicker<T>) (BlockEntityTicker<Entity>) (l, pos, s, vat) -> { if (s.getValue(FILLED)) vat.collect(); };
    }

    /** The waste, and the day it was thrown away. */
    public static class Entity extends BlockEntity {
        public final SimpleContainer storage = new SimpleContainer(SIZE) {
            @Override
            public void setChanged() {
                super.setChanged();
                changed();
            }
        };
        /** The in-game day the waste went in. */
        long day;

        public Entity(BlockPos pos, BlockState state) { super(ModBlocks.RMA_VAT_ENTITY, pos, state); }

        /** A new day has started since the waste went in: it's gone. */
        void collect() {
            if (!(level instanceof ServerLevel sl) || storage.isEmpty()) return;
            long today = DayLength.dayNumber(sl.getServer().overworld());
            if (today < day) {   // someone turned the clock back: that's no reason to keep the waste for weeks
                day = today;
                setChanged();
            }
            if (today <= day) return;
            storage.clearContent();
            sl.playSound(null, worldPosition, SoundEvents.COMPOSTER_EMPTY, SoundSource.BLOCKS, 0.8f, 0.7f);
            sl.sendParticles(ParticleTypes.POOF, worldPosition.getX() + 0.5, worldPosition.getY() + 1, worldPosition.getZ() + 0.5, 6, 0.2, 0.1, 0.2, 0.01);
            for (ServerPlayer p : sl.players()) if (p.containerMenu instanceof RmaVatMenu m && m.isFor(this))
                p.sendOverlayMessage(Component.literal("☣ The waste has been collected. It's Antwerp's problem now.").withStyle(ChatFormatting.YELLOW));
        }

        /** Something went in or out. */
        private void changed() {
            setChanged();
            // While the block is being removed there's another block here already.
            if (!(level instanceof ServerLevel sl) || !sl.getBlockState(worldPosition).is(ModBlocks.RMA_VAT)) return;
            boolean filled = !storage.isEmpty();
            BlockState state = sl.getBlockState(worldPosition);
            if (state.getValue(FILLED) == filled) return;
            if (filled) day = DayLength.dayNumber(sl.getServer().overworld());
            sl.setBlock(worldPosition, state.setValue(FILLED, filled), 3);
        }

        @Override
        protected void loadAdditional(ValueInput in) {
            super.loadAdditional(in);
            storage.getItems().clear();
            ContainerHelper.loadAllItems(in, storage.getItems());
            day = in.getLongOr("day", 0);
        }

        @Override
        protected void saveAdditional(ValueOutput out) {
            super.saveAdditional(out);
            ContainerHelper.saveAllItems(out, storage.getItems());
            out.putLong("day", day);
        }

        @Override
        public void preRemoveSideEffects(BlockPos pos, BlockState state) {
            if (level != null) Containers.dropContents(level, pos, storage);
            super.preRemoveSideEffects(pos, state);
        }
    }
}
