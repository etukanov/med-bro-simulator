package nl.hospimc.block;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import nl.hospimc.career.Career;
import nl.hospimc.registry.ModItems;
import nl.hospimc.world.Claims;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The reception desk: the heart of your hospital, clinic or practice.
 * Placing it claims the area around it; right-clicking opens the shared storage and the upgrade tree.
 * A member who breaks it "packs up" the hospital: the desk item keeps the storage and remembers the owner, and the
 * hospital's tier, rooms, levels, staff and XP stay saved (they belong to the owner, not the block). Placing the packed
 * desk again reopens the same hospital at the new spot.
 */
public class HospitalCoreBlock extends Block implements net.minecraft.world.level.block.EntityBlock {
    public HospitalCoreBlock(Properties props) {
        super(props);
    }

    @Override
    public net.minecraft.world.level.block.entity.BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DeskBlockEntity(pos, state);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!(level instanceof ServerLevel sl) || !(placer instanceof ServerPlayer p)) return;

        UUID owner = packedOwner(stack);
        if (owner == null) owner = p.getUUID();
        else if (!owner.equals(p.getUUID()) && !Claims.isMember(p, owner)) {
            refuse(sl, pos, p, stack, "This desk belongs to " + Claims.ownerName(owner) + "'s hospital. Only its members can unpack it.");
            return;
        }
        GlobalPos existing = Claims.coreOf(owner);
        if (existing != null) {
            ServerLevel otherLevel = sl.getServer().getLevel(existing.dimension());
            boolean stillThere = otherLevel != null && otherLevel.getBlockState(existing.pos()).getBlock() == this;
            if (stillThere) {
                refuse(sl, pos, p, stack, "This hospital already has a reception desk at " + existing.pos().toShortString() + ". Break that one first to move it.");
                return;
            }
        }
        UUID clash = Claims.overlaps(sl, pos, Claims.radius(owner), owner);
        if (clash != null) {
            refuse(sl, pos, p, stack, "Too close to " + Claims.baseName(clash) + ".");
            return;
        }
        Claims.add(owner, GlobalPos.of(sl.dimension(), pos));
        if (owner.equals(p.getUUID())) Claims.rememberTier(p);
        net.minecraft.network.chat.Component custom = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME);
        if (custom != null) nl.hospimc.world.Hospital.rename(owner, custom.getString());
        ItemContainerContents packed = stack.get(DataComponents.CONTAINER);
        if (packed != null && sl.getBlockEntity(pos) instanceof DeskBlockEntity desk) {
            packed.copyInto(desk.storage.getItems());
            desk.storage.setChanged();
        }
        int r = Claims.radius(owner);
        if (packedOwner(stack) != null) {
            sl.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1f, 1.2f);
            nl.hospimc.world.Receptionist.ensure(sl, pos);
            Component msg = Component.literal("🚚 " + p.getPlainTextName() + " moved " + nl.hospimc.world.Hospital.name(owner) + " to " + pos.toShortString()
                    + ". Everything came along: tier, rooms, staff, XP and storage. Move your room blocks inside the new border ("
                    + (2 * r + 1) + "×" + (2 * r + 1) + ").").withStyle(ChatFormatting.GREEN);
            for (ServerPlayer o : sl.getServer().getPlayerList().getPlayers()) if (Claims.isMember(o, owner)) o.sendSystemMessage(msg);
            return;
        }
        p.sendSystemMessage(Component.literal("🏥 " + Claims.baseName(owner) + " is open! Area: " + (2 * r + 1) + "×" + (2 * r + 1)
                + " blocks around the desk (grows with the hospital tier).").withStyle(ChatFormatting.GREEN));
        p.sendSystemMessage(Component.literal("Right-click the desk or its Receptionist for the hospital upgrades and shared storage. Teammates (/team) can use it too.").withStyle(ChatFormatting.GRAY));
        sl.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1f, 1.2f);
        nl.hospimc.world.Receptionist.ensure(sl, pos);
    }

    private void refuse(ServerLevel level, BlockPos pos, ServerPlayer p, ItemStack placed, String msg) {
        // Empty the new block entity first so nothing spills, then hand back exactly what was placed (packed storage included).
        if (level.getBlockEntity(pos) instanceof DeskBlockEntity desk) desk.storage.clearContent();
        level.removeBlock(pos, false);
        ItemStack back = placed.copyWithCount(1);
        if (!p.isCreative() || packedOwner(back) != null) Career.give(p, back);
        p.sendSystemMessage(Component.literal(msg).withStyle(ChatFormatting.RED));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        UUID owner = Claims.ownerOfCore(sl, pos);
        if (owner == null) {
            // Desk placed before claims existed or with commands: let the clicker claim it.
            Claims.add(p.getUUID(), GlobalPos.of(sl.dimension(), pos));
            owner = p.getUUID();
        }
        if (Claims.isMember(p, owner) && sl.getBlockEntity(pos) instanceof DeskBlockEntity desk) {
            if (owner.equals(p.getUUID())) Claims.rememberTier(p);
            nl.hospimc.world.Receptionist.ensure(sl, pos); // desks from before the receptionist get one too
            UUID o = owner;
            // The hospital upgrade screen; old clients without the menu get the chest layout.
            if (!nl.hospimc.ui.Dossier.open(p, nl.hospimc.ui.Dossier.Source.RECEPTION_DESK, pos, o, "hospital"))
                p.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inv, pl) -> new nl.hospimc.menu.DeskMenu(id, inv, desk, o),
                        Component.literal(Claims.baseName(owner))));
        } else {
            p.sendSystemMessage(Component.literal("This is " + Claims.baseName(owner) + " (" + Claims.ownerName(owner) + "). No entry.").withStyle(ChatFormatting.RED));
        }
        return InteractionResult.SUCCESS;
    }

    private static final String OWNER_KEY = "hospimc_hospital";
    /** Desks that were packed up this tick (so the removal message is the friendly one). */
    private static final java.util.Set<GlobalPos> PACKED = new java.util.HashSet<>();

    /** The hospital owner a packed desk belongs to, or null for a fresh desk. */
    public static UUID packedOwner(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) return null;
        String id = data.copyTag().getStringOr(OWNER_KEY, "");
        if (id.isEmpty()) return null;
        try { return UUID.fromString(id); } catch (IllegalArgumentException e) { return null; }
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (level instanceof ServerLevel sl) {
            UUID owner = Claims.ownerOfCore(sl, pos);
            if (owner != null && player instanceof ServerPlayer sp && Claims.isMember(sp, owner) && sl.getBlockEntity(pos) instanceof DeskBlockEntity desk) {
                // A member moves the hospital: pack the storage into the desk item and hand it to them.
                ItemStack packed = new ItemStack(ModItems.RECEPTION_DESK);
                List<ItemStack> items = new ArrayList<>();
                int n = 0;
                for (ItemStack it : desk.storage.getItems()) { items.add(it.copy()); if (!it.isEmpty()) n++; }
                packed.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(items));
                CompoundTag tag = new CompoundTag();
                tag.putString(OWNER_KEY, owner.toString());
                packed.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
                packed.set(DataComponents.ITEM_NAME, Component.literal("Packed Reception Desk: " + nl.hospimc.world.Hospital.name(owner)));
                packed.set(DataComponents.LORE, new ItemLore(List.of(
                        Component.literal("Moving house! Place it to reopen the hospital.").withStyle(ChatFormatting.GREEN),
                        Component.literal("Tier, rooms, staff and XP are kept.").withStyle(ChatFormatting.GRAY),
                        Component.literal(n + " stacks of desk storage packed inside.").withStyle(ChatFormatting.GRAY),
                        Component.literal("(The patients in the waiting room were not informed.)").withStyle(ChatFormatting.DARK_GRAY))));
                packed.set(DataComponents.MAX_STACK_SIZE, 1);
                desk.storage.clearContent();
                PACKED.add(GlobalPos.of(sl.dimension(), pos));
                Career.give(sp, packed);
            } else if (!player.isCreative()) {
                Block.popResource(sl, pos, new ItemStack(ModItems.RECEPTION_DESK));
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        nl.hospimc.world.Receptionist.remove(level, pos);
        UUID owner = Claims.ownerOfCore(level, pos);
        boolean packed = PACKED.remove(GlobalPos.of(level.dimension(), pos));
        if (owner != null) {
            Claims.removeAt(GlobalPos.of(level.dimension(), pos));
            Component msg = packed
                    ? Component.literal("📦 " + nl.hospimc.world.Hospital.name(owner) + " is packed up for a move. Tier, rooms, staff, XP and storage are safe; "
                            + "place the packed desk again to reopen. Until then the base isn't protected.").withStyle(ChatFormatting.GOLD)
                    : Component.literal("⚠ Your reception desk is gone: the base is no longer protected! The hospital itself (tier, rooms, staff, XP) is kept; "
                            + "place a new Reception Desk to reopen it.").withStyle(ChatFormatting.RED);
            for (ServerPlayer o : level.getServer().getPlayerList().getPlayers()) if (Claims.isMember(o, owner)) o.sendSystemMessage(msg);
        }
    }
}
