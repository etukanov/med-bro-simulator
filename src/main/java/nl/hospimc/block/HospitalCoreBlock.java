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
import net.minecraft.world.phys.shapes.VoxelShape;
import nl.hospimc.career.Career;
import nl.hospimc.registry.ModItems;
import nl.hospimc.world.Claims;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The reception desk: the heart of your hospital, clinic or practice.
 * A fresh desk belongs to nobody: the first right-click asks "Do you want to open your own praktijk?" and binds the
 * desk to that player's hospital, which claims the area around it. After that only the owner (or an operator, if the
 * config allows) can break it; right-clicking opens the hospital menu for members only.
 * The owner who breaks it "packs up" the hospital: the desk item keeps the storage and remembers the owner, and the
 * hospital's tier, rooms and levels stay saved (they belong to the owner, not the block). Placing the packed
 * desk again reopens the same hospital at the new spot.
 */
public class HospitalCoreBlock extends FurnitureBlock implements net.minecraft.world.level.block.EntityBlock {
    public HospitalCoreBlock(Properties props, VoxelShape shape) {
        super(props, shape);
    }

    @Override
    public net.minecraft.world.level.block.entity.BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DeskBlockEntity(pos, state);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!(level instanceof ServerLevel sl) || !(placer instanceof ServerPlayer p)) return;
        if (sl.getBlockEntity(pos) instanceof DeskBlockEntity d) {
            d.behind = p.getDirection();
            d.setChanged();
        }

        UUID owner = packedOwner(stack);
        if (owner != null && !Claims.exists(owner)) {
            // That hospital was wiped (/medbro admin resethospital): this is a fresh desk now, with the packed storage still inside.
            unpack(sl, pos, stack);
            owner = null;
        }
        if (owner == null) {
            // A fresh desk belongs to nobody until someone right-clicks it and opens their praktijk.
            if (stack.get(DataComponents.CUSTOM_NAME) != null && sl.getBlockEntity(pos) instanceof DeskBlockEntity d) d.pendingName = stack.get(DataComponents.CUSTOM_NAME).getString();
            String why = adminTest(p) ? null : tierBlocker(p);
            p.sendSystemMessage(why == null ? Component.literal("🛎 Reception Desk placed. Right-click it to open your own praktijk.").withStyle(ChatFormatting.GREEN)
                    : Component.literal("🛎 Reception Desk placed, but it stays closed for now. " + why).withStyle(ChatFormatting.GOLD));
            return;
        }
        if (!Claims.ownerOf(owner).equals(p.getUUID()) && !mayOverride(p)) {
            refuse(sl, pos, p, stack, "This desk belongs to " + Claims.ownerName(owner) + "'s hospital. Only its Hoofdgeneesheer can unpack it.");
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
        Claims.found(owner, Claims.ownerOf(owner));
        if (Claims.ownerOf(owner).equals(p.getUUID())) Claims.rememberTier(p);
        unpack(sl, pos, stack);
        int r = Claims.radius(owner);
        sl.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1f, 1.2f);
        nl.hospimc.world.Receptionist.ensure(sl, pos);
        Component msg = Component.literal("🚚 " + p.getPlainTextName() + " moved " + nl.hospimc.world.Hospital.name(owner) + " to " + pos.toShortString()
                + ". Everything came along: tier, rooms and storage. Move your room blocks inside the new border ("
                + (2 * r + 1) + "×" + (2 * r + 1) + ").").withStyle(ChatFormatting.GREEN);
        for (ServerPlayer o : sl.getServer().getPlayerList().getPlayers()) if (Claims.isMember(o, owner)) o.sendSystemMessage(msg);
    }

    /** Puts the storage packed inside a desk item back in the placed desk. */
    private static void unpack(ServerLevel sl, BlockPos pos, ItemStack stack) {
        ItemContainerContents packed = stack.get(DataComponents.CONTAINER);
        if (packed == null || !(sl.getBlockEntity(pos) instanceof DeskBlockEntity desk)) return;
        packed.copyInto(desk.storage.getItems());
        desk.storage.setChanged();
    }

    /** Operators may break or unpack any desk, unless the config says otherwise. */
    public static boolean mayOverride(ServerPlayer p) {
        return nl.hospimc.Config.get().operatorsCanBreakDesks
                && p.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER);
    }

    /** p is testing in creative mode as an operator: the rank check is skipped. */
    private static boolean adminTest(ServerPlayer p) {
        return p.isCreative() && p.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER);
    }

    /** "You need to be at least a specialist or huisarts", or null if p's rank is high enough (or they already own a hospital). */
    private static String tierBlocker(ServerPlayer p) {
        int need = nl.hospimc.Config.get().minTierToOpenPraktijk;
        var rank = Career.rank(p);
        if (rank.tier >= need || Claims.ownsHospital(p.getUUID())) return null;
        return "You need to be at least " + (need == 5 ? "a specialist or huisarts (tier 5)" : "tier " + need) + " to open your own praktijk. You are "
                + rank.displayName + " (tier " + rank.tier + "). The RIZIV checked. Until then, work for a colleague: ask a hospital owner to invite you.";
    }

    /** Why p can't open a praktijk at this desk, or null if they can. */
    public static String foundBlocker(ServerPlayer p, ServerLevel sl, BlockPos pos) {
        if (!sl.getBlockState(pos).is(nl.hospimc.registry.ModBlocks.RECEPTION_DESK)) return "The desk is gone.";
        if (Claims.ownerOfCore(sl, pos) != null) return "This desk already belongs to " + Claims.baseName(Claims.ownerOfCore(sl, pos)) + ".";
        UUID mine = Claims.hospitalOf(p);
        if (tierBlocker(p) != null && !adminTest(p))
            return tierBlocker(p);
        if (mine != null && !Claims.ownerOf(mine).equals(p.getUUID()))
            return "You work at " + Claims.baseName(mine) + ". Leave it first: /medbro hospital leave";
        if (mine != null) {
            GlobalPos existing = Claims.coreOf(mine);
            if (existing != null) {
                ServerLevel otherLevel = sl.getServer().getLevel(existing.dimension());
                if (otherLevel != null && otherLevel.getBlockState(existing.pos()).is(nl.hospimc.registry.ModBlocks.RECEPTION_DESK))
                    return "Your praktijk already has a desk at " + existing.pos().toShortString() + ".";
            }
        }
        UUID id = mine != null ? mine : Claims.newHospitalId(p.getUUID());
        UUID clash = Claims.overlaps(sl, pos, Claims.radius(id), id);
        if (clash != null) return "Too close to " + Claims.baseName(clash) + ".";
        return null;
    }

    /** "Yes, open my praktijk": binds this desk to p's hospital (a new one, or their existing one without a desk). */
    public static boolean found(ServerPlayer p, ServerLevel sl, BlockPos pos) {
        String why = foundBlocker(p, sl, pos);
        if (why != null) {
            p.sendSystemMessage(Component.literal(why).withStyle(ChatFormatting.RED));
            return false;
        }
        UUID mine = Claims.ownedBy(p.getUUID());
        boolean reopened = mine != null;
        UUID owner = reopened ? mine : Claims.newHospitalId(p.getUUID());
        Claims.add(owner, GlobalPos.of(sl.dimension(), pos));
        Claims.found(owner, p.getUUID());
        Claims.rememberTier(p);
        if (sl.getBlockEntity(pos) instanceof DeskBlockEntity d && d.pendingName != null) {
            nl.hospimc.world.Hospital.rename(owner, d.pendingName);
            d.pendingName = null;
        }
        int r = Claims.radius(owner);
        sl.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1f, 1.2f);
        nl.hospimc.world.Receptionist.ensure(sl, pos);
        if (reopened) {
            p.sendSystemMessage(Component.literal("🏥 " + Claims.baseName(owner) + " reopened at " + pos.toShortString()
                    + ". Tier and rooms are still yours.").withStyle(ChatFormatting.GREEN));
        } else {
            p.sendSystemMessage(Component.literal("🏥 " + Claims.baseName(owner) + " is open! Area: " + (2 * r + 1) + "×" + (2 * r + 1)
                    + " blocks around the desk (grows with the hospital tier).").withStyle(ChatFormatting.GREEN));
            p.sendSystemMessage(Component.literal("This desk is now bound to you: only you can break (and move) it. "
                    + "Invite colleagues with /medbro hospital invite <player>.").withStyle(ChatFormatting.GRAY));
        }
        return true;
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
            String tier = tierBlocker(p);
            if (tier != null && !adminTest(p)) {
                // Not a specialist or huisarts yet: say so straight away instead of opening a menu that only says no.
                p.sendSystemMessage(Component.literal("🚫 " + tier).withStyle(ChatFormatting.RED));
                p.sendOverlayMessage(Component.literal("🚫 You need to be at least a specialist or huisarts to open a praktijk").withStyle(ChatFormatting.RED));
                sl.playSound(null, pos, SoundEvents.VILLAGER_NO, SoundSource.BLOCKS, 1f, 1f);
                return InteractionResult.SUCCESS;
            }
            if (tier != null) p.sendSystemMessage(Component.literal("(Operator in creative mode: the rank check is skipped. In survival you would see: \"" + tier + "\")").withStyle(ChatFormatting.GRAY));
            // Nobody's desk yet: "Do you want to open your own praktijk?"
            if (!nl.hospimc.ui.Dossier.askFound(p, pos)) found(p, sl, pos);
            return InteractionResult.SUCCESS;
        }
        if (Claims.isMember(p, owner) && sl.getBlockEntity(pos) instanceof DeskBlockEntity desk) {
            if (Claims.ownerOf(owner).equals(p.getUUID())) Claims.rememberTier(p);
            nl.hospimc.world.Receptionist.ensure(sl, pos); // desks from before the receptionist get one too
            UUID o = owner;
            // The hospital menu; old clients without the menu get the chest layout.
            if (!nl.hospimc.ui.Dossier.open(p, nl.hospimc.ui.Dossier.Source.RECEPTION_DESK, pos, o, "hospital"))
                p.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inv, pl) -> new nl.hospimc.menu.DeskMenu(id, inv, desk, o),
                        Component.literal(Claims.baseName(owner))));
        } else {
            p.sendSystemMessage(Component.literal("🚫 You are not part of " + Claims.baseName(owner) + ". Ask " + Claims.ownerName(owner)
                    + " for an invite (/medbro hospital invite " + p.getPlainTextName() + ").").withStyle(ChatFormatting.RED));
        }
        return InteractionResult.SUCCESS;
    }

    /** Only the bound owner (or an operator, see the config) may break a hospital's desk. Called before the break. */
    public static boolean mayBreak(ServerPlayer p, ServerLevel sl, BlockPos pos) {
        UUID owner = Claims.ownerOfCore(sl, pos);
        if (owner == null || Claims.ownerOf(owner).equals(p.getUUID()) || mayOverride(p)) return true;
        p.sendOverlayMessage(Component.literal("🔒 This desk is bound to " + Claims.ownerName(owner) + ". Only they can move it.").withStyle(ChatFormatting.RED));
        return false;
    }

    private static final String OWNER_KEY = "hospimc_hospital";
    /** Desks that were packed up this tick (so the removal message is the friendly one). */
    private static final java.util.Set<GlobalPos> PACKED = new java.util.HashSet<>();

    /** The hospital (id) a packed desk belongs to, or null for a fresh desk. */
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
            if (owner != null && player instanceof ServerPlayer sp && (Claims.ownerOf(owner).equals(sp.getUUID()) || mayOverride(sp)) && sl.getBlockEntity(pos) instanceof DeskBlockEntity desk) {
                // The owner moves the hospital: pack the storage into the desk item and hand it to them.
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
                        Component.literal("Tier and rooms are kept.").withStyle(ChatFormatting.GRAY),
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
                    ? Component.literal("📦 " + nl.hospimc.world.Hospital.name(owner) + " is packed up for a move. Tier, rooms and storage are safe; "
                            + "place the packed desk again to reopen. Until then the base isn't protected.").withStyle(ChatFormatting.GOLD)
                    : Component.literal("⚠ Your reception desk is gone: the base is no longer protected! The hospital itself (tier, rooms) is kept; "
                            + "place a new Reception Desk to reopen it.").withStyle(ChatFormatting.RED);
            for (ServerPlayer o : level.getServer().getPlayerList().getPlayers()) if (Claims.isMember(o, owner)) o.sendSystemMessage(msg);
        }
    }
}
