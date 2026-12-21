package nl.hospimc.menu;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerInput;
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

/**
 * Renaming the hospital: the vanilla anvil screen (so you can type), opened from the desk menu.
 * Type the new name and click the result to pay euros. The paper never leaves the menu.
 */
public class RenameMenu extends AnvilMenu {
    private final UUID owner;
    private final ServerPlayer viewer;
    private String name = "";

    public RenameMenu(int id, Inventory inv, ServerPlayer viewer, UUID owner, BlockPos pos) {
        super(id, inv, ContainerLevelAccess.create(viewer.level(), pos));
        this.owner = owner;
        this.viewer = viewer;
        ItemStack paper = new ItemStack(Items.PAPER);
        paper.set(DataComponents.CUSTOM_NAME, Component.literal(Hospital.baseName(owner)));
        inputSlots.setItem(0, paper);
    }

    @Override
    public boolean setItemName(String s) {
        this.name = s == null ? "" : s.strip();
        return super.setItemName(s);
    }

    @Override
    public void createResult() {
        if (name.isEmpty() || owner == null) {
            resultSlots.setItem(0, ItemStack.EMPTY);
            return;
        }
        ItemStack out = new ItemStack(Items.NAME_TAG);
        out.set(DataComponents.CUSTOM_NAME, Component.literal(Hospital.tier(owner).prefix + " " + name).withStyle(s -> s.withItalic(false)));
        String why = Hospital.renameBlocker(viewer, owner);
        out.set(DataComponents.LORE, new ItemLore(List.of(
                Component.literal("Cost: " + nl.hospimc.career.Wallet.format(Hospital.RENAME_COST) + " from your wallet").withStyle(s -> s.withColor(ChatFormatting.GRAY).withItalic(false)),
                (why == null ? Component.literal("Click to rename").withStyle(ChatFormatting.YELLOW) : Component.literal(why).withStyle(ChatFormatting.RED))
                        .copy().withStyle(s -> s.withItalic(false)))));
        resultSlots.setItem(0, out);
    }

    @Override
    protected boolean isValidBlock(BlockState state) {
        return state.is(ModBlocks.RECEPTION_DESK);
    }

    @Override
    public void clicked(int slot, int button, ContainerInput input, Player player) {
        if (slot >= 0 && slot <= RESULT_SLOT) {
            if (slot == RESULT_SLOT && player instanceof ServerPlayer sp && !name.isEmpty() && Claims.isMember(sp, owner)) {
                if (Hospital.renamePaid(sp, owner, name)) {
                    sp.level().playSound(null, sp.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.6f, 1.3f);
                    sp.closeContainer();
                    return;
                }
            }
            sendAllDataToRemote();
            return;
        }
        super.clicked(slot, button, input, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return index <= RESULT_SLOT ? ItemStack.EMPTY : super.quickMoveStack(player, index);
    }

    @Override
    protected void onTake(Player player, ItemStack stack) {}

    @Override
    public void removed(Player player) {
        inputSlots.setItem(0, ItemStack.EMPTY);
        inputSlots.setItem(1, ItemStack.EMPTY);
        resultSlots.setItem(0, ItemStack.EMPTY);
        super.removed(player);
    }
}
