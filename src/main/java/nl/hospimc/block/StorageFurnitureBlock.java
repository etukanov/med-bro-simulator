package nl.hospimc.block;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;
import nl.hospimc.menu.SmallStorageMenu;
import nl.hospimc.registry.ModBlocks;

/**
 * Furniture that holds a few items behind a door or in a drawer. It opens while somebody looks inside; sneak + right-click
 * leaves it open (or shuts it), for the looks.
 */
public abstract class StorageFurnitureBlock extends FurnitureBlock implements EntityBlock {
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    /** Rows of nine slots. */
    public final int rows;

    protected StorageFurnitureBlock(Properties props, VoxelShape shape, int rows) {
        super(props, shape);
        this.rows = rows;
        registerDefaultState(defaultBlockState().setValue(OPEN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(OPEN);
    }

    /** What it says above the slots. */
    protected abstract Component title();

    /** Why this doesn't go in, or null if it does. */
    public String refusal(ItemStack stack) { return null; }

    protected abstract SoundEvent sound(boolean open);

    /** What the block looks like with (or without) something inside. */
    protected BlockState withContents(BlockState state, boolean any) { return state; }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer p) || !(level.getBlockEntity(pos) instanceof Entity e)) return InteractionResult.SUCCESS;
        if (p.isSecondaryUseActive()) e.swing(!state.getValue(OPEN));
        else p.openMenu(new SimpleMenuProvider((id, inv, pl) -> new SmallStorageMenu(id, inv, e, this), title()));
        return InteractionResult.SUCCESS;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Entity(pos, state); }

    public static class Entity extends BlockEntity {
        public final SimpleContainer storage;
        private int viewers;
        /** It already stood open before somebody looked inside. */
        private boolean leftOpen;

        public Entity(BlockPos pos, BlockState state) {
            super(ModBlocks.STORAGE_FURNITURE_ENTITY, pos, state);
            storage = new SimpleContainer(((StorageFurnitureBlock) state.getBlock()).rows * 9) {
                @Override
                public void setChanged() {
                    super.setChanged();
                    changed();
                }
            };
        }

        /** The block as it is in the world now, or null while something else is taking its place. */
        private BlockState here() {
            if (level == null || level.isClientSide()) return null;
            BlockState now = level.getBlockState(worldPosition);
            return now.is(getBlockState().getBlock()) ? now : null;
        }

        private void changed() {
            setChanged();
            BlockState now = here();
            if (now == null) return;
            BlockState then = ((StorageFurnitureBlock) now.getBlock()).withContents(now, !storage.isEmpty());
            if (then != now) level.setBlock(worldPosition, then, Block.UPDATE_ALL);
        }

        void swing(boolean open) {
            BlockState now = here();
            if (now == null || now.getValue(OPEN) == open) return;
            level.setBlock(worldPosition, now.setValue(OPEN, open), Block.UPDATE_ALL);
            level.playSound(null, worldPosition, ((StorageFurnitureBlock) now.getBlock()).sound(open), SoundSource.BLOCKS, 0.8f, 0.7f);
        }

        public void startLooking() {
            BlockState now = here();
            if (viewers++ == 0) leftOpen = now != null && now.getValue(OPEN);
            swing(true);
        }

        public void stopLooking() {
            viewers = Math.max(0, viewers - 1);
            if (viewers == 0 && !leftOpen) swing(false);
        }

        @Override
        protected void loadAdditional(ValueInput in) {
            super.loadAdditional(in);
            storage.getItems().clear();
            ContainerHelper.loadAllItems(in, storage.getItems());
        }

        @Override
        protected void saveAdditional(ValueOutput out) {
            super.saveAdditional(out);
            ContainerHelper.saveAllItems(out, storage.getItems());
        }

        @Override
        public void preRemoveSideEffects(BlockPos pos, BlockState state) {
            if (level != null) Containers.dropContents(level, pos, storage);
            super.preRemoveSideEffects(pos, state);
        }
    }
}
