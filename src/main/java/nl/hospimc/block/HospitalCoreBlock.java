package nl.hospimc.block;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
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

import java.util.UUID;

/**
 * The reception desk: the heart of your hospital, clinic or practice.
 * Placing it claims the area around it; right-clicking opens the shared storage and the upgrade tree.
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

        GlobalPos existing = Claims.coreOf(p.getUUID());
        if (existing != null) {
            ServerLevel otherLevel = sl.getServer().getLevel(existing.dimension());
            boolean stillThere = otherLevel != null && otherLevel.getBlockState(existing.pos()).getBlock() == this;
            if (stillThere) {
                refuse(sl, pos, p, "You already have a reception desk at " + existing.pos().toShortString() + ". Break that one first.");
                return;
            }
        }
        UUID clash = Claims.overlaps(sl, pos, Claims.radius(p.getUUID()), p.getUUID());
        if (clash != null) {
            refuse(sl, pos, p, "Too close to " + Claims.baseName(clash) + ".");
            return;
        }
        Claims.add(p.getUUID(), GlobalPos.of(sl.dimension(), pos));
        Claims.rememberTier(p);
        net.minecraft.network.chat.Component custom = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME);
        if (custom != null) nl.hospimc.world.Hospital.rename(p.getUUID(), custom.getString());
        int r = Claims.radius(p.getUUID());
        p.sendSystemMessage(Component.literal("🏥 " + Claims.baseName(p.getUUID()) + " is open! Area: " + (2 * r + 1) + "×" + (2 * r + 1)
                + " blocks around the desk (grows with the hospital tier).").withStyle(ChatFormatting.GREEN));
        p.sendSystemMessage(Component.literal("Right-click the desk or its Receptionist for the hospital upgrades and shared storage. Teammates (/team) can use it too.").withStyle(ChatFormatting.GRAY));
        sl.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1f, 1.2f);
        nl.hospimc.world.Receptionist.ensure(sl, pos);
    }

    private void refuse(ServerLevel level, BlockPos pos, ServerPlayer p, String msg) {
        level.removeBlock(pos, false);
        if (!p.isCreative()) Career.give(p, new ItemStack(ModItems.RECEPTION_DESK));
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

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (level instanceof ServerLevel sl && !player.isCreative()) {
            Block.popResource(sl, pos, new ItemStack(ModItems.RECEPTION_DESK));
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        nl.hospimc.world.Receptionist.remove(level, pos);
        UUID owner = Claims.ownerOfCore(level, pos);
        if (owner != null) {
            Claims.removeAt(GlobalPos.of(level.dimension(), pos));
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(owner);
            if (p != null) p.sendSystemMessage(Component.literal("⚠ Your reception desk is gone — your base is no longer protected!").withStyle(ChatFormatting.RED));
        }
    }
}
