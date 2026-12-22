package nl.hospimc.menu;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.state.BlockState;
import nl.hospimc.registry.ModBlocks;
import nl.hospimc.world.Claims;
import nl.hospimc.world.Hospital;

import java.util.List;
import java.util.UUID;

/** Renaming the hospital, opened from the desk menu. Type the new name and click the result to pay euros. */
public class RenameMenu extends TextMenu {
    private final UUID owner;
    private final ServerPlayer viewer;

    public RenameMenu(int id, Inventory inv, ServerPlayer viewer, UUID owner, BlockPos pos) {
        super(id, inv, ContainerLevelAccess.create(viewer.level(), pos));
        this.owner = owner;
        this.viewer = viewer;
        start(Hospital.baseName(owner));
    }

    @Override
    ItemStack result(String name) {
        if (name.isEmpty()) return ItemStack.EMPTY;
        ItemStack out = new ItemStack(Items.NAME_TAG);
        out.set(DataComponents.CUSTOM_NAME, Component.literal(Hospital.tier(owner).prefix + " " + name).withStyle(s -> s.withItalic(false)));
        String why = Hospital.renameBlocker(viewer, owner);
        out.set(DataComponents.LORE, new ItemLore(List.of(
                Component.literal("Cost: " + nl.hospimc.career.Wallet.format(Hospital.RENAME_COST) + " from your wallet").withStyle(s -> s.withColor(ChatFormatting.GRAY).withItalic(false)),
                (why == null ? Component.literal("Click to rename").withStyle(ChatFormatting.YELLOW) : Component.literal(why).withStyle(ChatFormatting.RED))
                        .copy().withStyle(s -> s.withItalic(false)))));
        return out;
    }

    @Override
    protected boolean isValidBlock(BlockState state) {
        return state.is(ModBlocks.RECEPTION_DESK);
    }

    @Override
    boolean confirm(ServerPlayer p, String name) {
        if (!Claims.isMember(p, owner) || !Hospital.renamePaid(p, owner, name)) return false;
        p.level().playSound(null, p.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.6f, 1.3f);
        p.closeContainer();
        return true;
    }
}
