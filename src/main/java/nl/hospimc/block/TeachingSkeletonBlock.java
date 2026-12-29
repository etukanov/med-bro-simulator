package nl.hospimc.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import nl.hospimc.career.Career;
import nl.hospimc.registry.ModBlocks;
import nl.hospimc.world.RoomDecor;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntitySpawnRequest;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import org.jspecify.annotations.Nullable;

/**
 * The skeleton of the Lecture Hall, on a stand. It wears a hat you give it, and rattles when you walk by. The bones are
 * drawn by client/SkeletonRenderer; the block model is only the stand.
 */
public class TeachingSkeletonBlock extends TallFurnitureBlock implements EntityBlock {
    public TeachingSkeletonBlock(Properties props) { super(props, box(3, 0, 4, 13, 16, 12)); }

    static boolean isHat(ItemStack stack) {
        var worn = stack.get(DataComponents.EQUIPPABLE);
        return worn != null && worn.slot() == EquipmentSlot.HEAD;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!isHat(stack)) return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (!(player instanceof ServerPlayer p) || !(level.getBlockEntity(lower(pos, state)) instanceof Entity bones) || RoomDecor.tooSoon(p)) return InteractionResult.SUCCESS;
        ItemStack old = bones.hat;
        bones.wear(stack.consumeAndReturn(1, p));
        if (!old.isEmpty()) Career.give(p, old);
        level.playSound(null, pos, SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.BLOCKS, 1f, 1f);
        RoomDecor.say(p, "It suits him better than you.");
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer p) || !(level.getBlockEntity(lower(pos, state)) instanceof Entity bones) || RoomDecor.tooSoon(p)) return InteractionResult.SUCCESS;
        ItemStack old = bones.hat;
        if (old.isEmpty()) {
            level.playSound(null, pos, SoundEvents.SKELETON_AMBIENT, SoundSource.BLOCKS, 0.6f, 1.2f);
            RoomDecor.bone(p);
            return InteractionResult.SUCCESS;
        }
        bones.wear(ItemStack.EMPTY);
        Career.give(p, old);
        level.playSound(null, pos, SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.BLOCKS, 1f, 0.8f);
        RoomDecor.say(p, "You take the hat back. He looks naked now.");
        return InteractionResult.SUCCESS;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return isLower(state) ? new Entity(pos, state) : null; }

    /** Only on the client: everybody hears it for themselves. */
    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (!level.isClientSide() || type != ModBlocks.TEACHING_SKELETON_ENTITY) return null;
        return (BlockEntityTicker<T>) (BlockEntityTicker<Entity>) (l, pos, s, bones) -> bones.watch(l);
    }

    public static class Entity extends BlockEntity {
        private static final double NEAR = 2.5, GONE = 4;
        private static final int SHAKE = 14, PAUSE = 60;
        private ItemStack hat = ItemStack.EMPTY;
        /** Client only: ticks he still shakes, ticks until he may again, and whether he already did for whoever is near. */
        private int shaking, pause;
        private boolean greeted;
        private @Nullable Skeleton bones;

        public Entity(BlockPos pos, BlockState state) { super(ModBlocks.TEACHING_SKELETON_ENTITY, pos, state); }

        public ItemStack hat() { return hat; }

        /** Client only: what hangs on the stand, for the renderer. Never in the world, so it also hangs there on Peaceful. */
        public @Nullable Skeleton bones() {
            if (bones == null && level != null) {
                bones = EntityTypes.SKELETON.create(level, new EntitySpawnRequest(EntitySpawnReason.LOAD, true));
                if (bones != null) bones.setId(-1);   // the renderer refuses anything without a number, as with a monster spawner
            }
            return bones;
        }

        public boolean isShaking() { return shaking > 0; }

        void wear(ItemStack stack) {
            hat = stack;
            setChanged();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }

        /** Rattles once when somebody walks by, and again only after they have gone away. */
        private void watch(Level l) {
            if (shaking > 0) shaking--;
            if (pause > 0) pause--;
            double x = worldPosition.getX() + 0.5, y = worldPosition.getY() + 0.5, z = worldPosition.getZ() + 0.5;
            Player near = l.getNearestPlayer(x, y, z, greeted ? GONE : NEAR, false);
            if (near == null) {
                greeted = false;
                return;
            }
            if (greeted || pause > 0 || near.isSteppingCarefully()) return;
            greeted = true;
            shaking = SHAKE;
            pause = PAUSE;
            l.playLocalSound(x, y + 1, z, SoundEvents.SKELETON_STEP, SoundSource.BLOCKS, 0.9f, 1.5f, false);
            l.playLocalSound(x, y + 1, z, SoundEvents.SKELETON_AMBIENT, SoundSource.BLOCKS, 0.4f, 1.3f, false);
        }

        @Override
        protected void loadAdditional(ValueInput in) {
            super.loadAdditional(in);
            hat = in.read("hat", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        }

        @Override
        protected void saveAdditional(ValueOutput out) {
            super.saveAdditional(out);
            out.store("hat", ItemStack.OPTIONAL_CODEC, hat);
        }

        @Override
        public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

        @Override
        public CompoundTag getUpdateTag(HolderGetter.Provider registries) { return saveCustomOnly(registries); }

        @Override
        public void preRemoveSideEffects(BlockPos pos, BlockState state) {
            if (level != null) Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), hat);
            hat = ItemStack.EMPTY;
            super.preRemoveSideEffects(pos, state);
        }
    }
}
