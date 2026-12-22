package nl.hospimc.menu;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Asks for a line of text with the vanilla anvil screen (so you can type). Click the result to confirm it.
 * The paper never leaves the menu. Subclasses call {@link #start} at the end of their constructor.
 */
abstract class TextMenu extends AnvilMenu {
    private String text = "";
    private boolean started;

    TextMenu(int id, Inventory inv, ContainerLevelAccess access) {
        super(id, inv, access);
    }

    /** Puts the paper with the current text in, once the subclass is ready. */
    void start(String initial) {
        started = true;
        ItemStack paper = new ItemStack(Items.PAPER);
        paper.set(DataComponents.CUSTOM_NAME, Component.literal(initial));
        inputSlots.setItem(0, paper);
    }

    /** The item to click for this text, or EMPTY if it can't be confirmed. */
    abstract ItemStack result(String text);

    /** The result was clicked. Return true if it worked. */
    abstract boolean confirm(ServerPlayer p, String text);

    @Override
    public boolean setItemName(String s) {
        this.text = s == null ? "" : s.strip();
        boolean changed = super.setItemName(s);
        // The client works out a vanilla anvil price ("Enchantment Cost: 1") by itself: overwrite it with ours, which is none.
        sendAllDataToRemote();
        return changed;
    }

    @Override
    public void createResult() {
        resultSlots.setItem(0, started ? result(text) : ItemStack.EMPTY);
    }

    @Override
    public void clicked(int slot, int button, ContainerInput input, Player player) {
        if (slot >= 0 && slot <= RESULT_SLOT) {
            if (slot == RESULT_SLOT && player instanceof ServerPlayer sp && !result(text).isEmpty() && confirm(sp, text)) return;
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
