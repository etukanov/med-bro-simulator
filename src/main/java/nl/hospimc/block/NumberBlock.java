package nl.hospimc.block;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;
import nl.hospimc.registry.ModBlocks;
import nl.hospimc.world.Calls;
import nl.hospimc.world.Places;

/** The two halves of every waiting room: the ticket machine, which remembers the last number it gave, and the display with the number whose turn it is. */
public class NumberBlock extends FurnitureBlock implements EntityBlock {
    private static final int LAST = 999, REACH = 16, UP = 5;
    private final boolean display;

    public NumberBlock(Properties props, VoxelShape shape, boolean display) {
        super(props, shape);
        this.display = display;
    }

    public static String text(int number) { return String.format(java.util.Locale.ROOT, "%03d", number); }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer p) || Calls.useSite(p, pos, this) || Places.use(p, pos, this, hit) || !(level.getBlockEntity(pos) instanceof Entity e)) return InteractionResult.SUCCESS;
        if (display) {
            e.set(p.isSecondaryUseActive() ? 0 : e.number % LAST + 1);
            level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 1.5f, 1.2f);
            Component text = Component.literal(e.number == 0 ? "The waiting room starts over." : "Number " + text(e.number) + ", please!").withStyle(ChatFormatting.AQUA);
            for (ServerPlayer near : p.level().players()) if (near.blockPosition().distSqr(pos) < REACH * REACH) near.sendOverlayMessage(text);
        } else {
            e.set(e.number % LAST + 1);
            level.playSound(null, pos, SoundEvents.VILLAGER_WORK_CARTOGRAPHER, SoundSource.BLOCKS, 1f, 1.5f);
            Integer now = serving(level, pos);
            int before = now == null ? 0 : Math.floorMod(e.number - now - 1, LAST);
            p.sendOverlayMessage(Component.literal("🎫 You are number " + text(e.number) + ". " + (now == null ? "Nobody knows whose turn it is: hang up a number display."
                    : "Now serving " + text(now) + (before == 0 ? ". You're next! In theory." : ": " + before + " before you."))).withStyle(ChatFormatting.AQUA));
        }
        return InteractionResult.SUCCESS;
    }

    /** The number on the nearest display, or null. */
    private static Integer serving(Level level, BlockPos pos) {
        Entity best = null;
        for (BlockPos q : BlockPos.betweenClosed(pos.offset(-REACH, -UP, -REACH), pos.offset(REACH, UP, REACH)))
            if (level.getBlockState(q).is(ModBlocks.NUMBER_DISPLAY) && level.getBlockEntity(q) instanceof Entity e
                    && (best == null || q.distSqr(pos) < best.getBlockPos().distSqr(pos))) best = e;
        return best == null ? null : best.number;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Entity(pos, state); }

    public static class Entity extends BlockEntity {
        private int number;

        public Entity(BlockPos pos, BlockState state) { super(ModBlocks.NUMBER_ENTITY, pos, state); }

        public int number() { return number; }

        public void set(int n) {
            if (n == number) return;
            number = n;
            setChanged();
            if (level instanceof ServerLevel l) l.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }

        @Override
        protected void saveAdditional(ValueOutput out) {
            super.saveAdditional(out);
            out.putInt("number", number);
        }

        @Override
        protected void loadAdditional(ValueInput in) {
            super.loadAdditional(in);
            number = in.getIntOr("number", 0);
        }

        @Override
        public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

        @Override
        public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
            CompoundTag tag = new CompoundTag();
            tag.putInt("number", number);
            return tag;
        }
    }
}
