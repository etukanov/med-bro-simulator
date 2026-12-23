package nl.hospimc.block;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;
import nl.hospimc.career.Career;
import nl.hospimc.menu.ArchiveMenu;
import nl.hospimc.registry.ModBlocks;
import nl.hospimc.registry.ModItems;
import nl.hospimc.world.Claims;
import nl.hospimc.world.Hospital;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The Archiefkast ("Centraal Archief"): big shared storage for a hospital's members, 4 pages of 45 slots (180, more
 * than three double chests). Only placeable inside a hospital you belong to; it stays bound to that hospital.
 * Breaking it packs everything inside the item (like a shulker box), so you can move it.
 */
public class ArchiveBlock extends FurnitureBlock implements EntityBlock {
    public static final int PAGE = 45;
    public static final int PAGES = 4;
    public static final int SIZE = PAGE * PAGES;

    public ArchiveBlock(Properties props, VoxelShape shape) {
        super(props, shape);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Entity(pos, state);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!(level instanceof ServerLevel sl) || !(placer instanceof ServerPlayer p) || !(sl.getBlockEntity(pos) instanceof Entity be)) return;
        UUID owner = Claims.ownerAt(sl, pos);
        if (owner == null || !Claims.isMember(p, owner) && !HospitalCoreBlock.mayOverride(p)) {
            // Hand back exactly what was placed, contents included.
            ItemStack back = pack(be);
            be.storage.clearContent();
            sl.removeBlock(pos, false);
            if (!p.isCreative() || back.has(DataComponents.CONTAINER)) Career.give(p, back);
            p.sendOverlayMessage(Component.literal(owner == null
                    ? "🗄 The Archiefkast only goes inside your hospital. Nobody files patient records in a field."
                    : "🗄 This is " + Claims.baseName(owner) + ". Put your archive in your own hospital.").withStyle(ChatFormatting.RED));
            return;
        }
        be.owner = owner;
        be.setChanged();
        sl.playSound(null, pos, SoundEvents.BARREL_CLOSE, SoundSource.BLOCKS, 1f, 0.7f);
        p.sendOverlayMessage(Component.literal("🗄 Centraal Archief installed for " + Hospital.name(owner) + ". The secretariat thanks you.").withStyle(ChatFormatting.GREEN));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer p && level.getBlockEntity(pos) instanceof Entity be) {
            if (!mayUse(p, be)) {
                p.sendOverlayMessage(Component.literal(Claims.isMember(p, be.owner) ? MANAGERS_ONLY : "You are not part of the hospital. The archive is confidential (GDPR!).").withStyle(ChatFormatting.RED));
                return InteractionResult.SUCCESS;
            }
            level.playSound(null, pos, SoundEvents.BARREL_OPEN, SoundSource.BLOCKS, 0.8f, 0.8f);
            p.openMenu(new SimpleMenuProvider((id, inv, pl) -> new ArchiveMenu(id, inv, be),
                    Component.literal("🗄 Centraal Archief" + (be.owner == null ? "" : ": " + Hospital.name(be.owner)))));
        }
        return InteractionResult.SUCCESS;
    }

    private static final String MANAGERS_ONLY = "🔒 Only a Ziekenhuismanager or the Hoofdgeneesheer can use the archive (hospital settings).";

    /** Members of the hospital it's bound to, or only its managers if it's set that way (or an operator, per the config). */
    public static boolean mayUse(ServerPlayer p, Entity be) {
        return be.owner == null || nl.hospimc.world.HospitalSettings.mayUseArchive(p, be.owner) || HospitalCoreBlock.mayOverride(p);
    }

    /** Called before a break: non-members can't take the archive (even when the base border moved away from it). */
    public static boolean mayBreak(ServerPlayer p, Level level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof Entity be) || mayUse(p, be)) return true;
        p.sendOverlayMessage(Component.literal(Claims.isMember(p, be.owner) ? MANAGERS_ONLY : "🔒 This archive belongs to " + Claims.baseName(be.owner) + ".").withStyle(ChatFormatting.RED));
        return false;
    }

    /** An Archiefkast item with the contents packed inside (none if it's empty). */
    public static ItemStack pack(Entity be) {
        ItemStack out = new ItemStack(ModItems.ARCHIEFKAST);
        if (be.storage.isEmpty()) return out;
        List<ItemStack> items = new ArrayList<>();
        for (ItemStack it : be.storage.getItems()) items.add(it.copy());
        out.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(items));
        return out;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (level instanceof ServerLevel sl && sl.getBlockEntity(pos) instanceof Entity be) {
            boolean full = !be.storage.isEmpty();
            if (full || !player.isCreative()) {
                ItemStack packed = pack(be);
                be.storage.clearContent();
                if (player instanceof ServerPlayer sp && full) {
                    Career.give(sp, packed);
                    sp.sendOverlayMessage(Component.literal("🗄 Archive packed into moving boxes. Nothing got lost. Probably.").withStyle(ChatFormatting.GOLD));
                } else Block.popResource(sl, pos, packed);
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** The archive's contents. */
    public static class Entity extends BlockEntity {
        public final SimpleContainer storage = new SimpleContainer(SIZE) {
            @Override
            public void setChanged() {
                super.setChanged();
                Entity.this.setChanged();
            }
        };
        public UUID owner;

        public Entity(BlockPos pos, BlockState state) {
            super(ModBlocks.ARCHIVE_ENTITY, pos, state);
        }

        @Override
        protected void loadAdditional(ValueInput in) {
            super.loadAdditional(in);
            storage.getItems().clear();
            ContainerHelper.loadAllItems(in, storage.getItems());
            String o = in.getStringOr("hospital", "");
            try { owner = o.isEmpty() ? null : UUID.fromString(o); } catch (IllegalArgumentException e) { owner = null; }
        }

        @Override
        protected void saveAdditional(ValueOutput out) {
            super.saveAdditional(out);
            ContainerHelper.saveAllItems(out, storage.getItems());
            if (owner != null) out.putString("hospital", owner.toString());
        }

        @Override
        protected void applyImplicitComponents(DataComponentGetter components) {
            super.applyImplicitComponents(components);
            ItemContainerContents packed = components.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
            storage.getItems().clear();
            packed.copyInto(storage.getItems());
        }

        @Override
        public void preRemoveSideEffects(BlockPos pos, BlockState state) {
            // Blown up or removed without a player: spill whatever is still inside (a player break packed it already).
            if (level != null) Containers.dropContents(level, pos, storage);
            super.preRemoveSideEffects(pos, state);
        }
    }
}
