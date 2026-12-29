package nl.hospimc.menu;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.List;

/**
 * A server-side chest menu (vanilla 9×N chest screen, so no client code) where one row holds
 * clickable icon "buttons" and the other slots are a normal storage. Icons can't be taken or replaced.
 */
public abstract class ButtonMenu extends AbstractContainerMenu {
    protected final SimpleContainer icons;
    protected final int buttonRows;
    protected final Container storage;
    protected final int buttonRow;
    protected final int topSize;
    protected final int storageStart;
    protected final int storageEnd;
    protected final BlockPos pos;
    protected final Block block;

    /** rows = total chest rows; buttonRow = 0 (top) or rows-1 (bottom); storage fills the other rows. */
    protected ButtonMenu(MenuType<?> type, int id, Inventory inv, Container storage, int rows, int buttonRow, BlockPos pos, Block block) {
        this(type, id, inv, storage, rows, buttonRow, 1, pos, block);
    }

    /** buttonRows rows of icons starting at buttonRow (0 = top, or the bottom rows). */
    protected ButtonMenu(MenuType<?> type, int id, Inventory inv, Container storage, int rows, int buttonRow, int buttonRows, BlockPos pos, Block block) {
        super(type, id);
        this.buttonRows = buttonRows;
        this.icons = new SimpleContainer(9 * buttonRows);
        this.storage = storage;
        this.buttonRow = buttonRow;
        this.topSize = rows * 9;
        this.storageStart = buttonRow == 0 ? 9 * buttonRows : 0;
        this.storageEnd = storageStart + (rows - buttonRows) * 9;
        this.pos = pos;
        this.block = block;
        int s = 0;
        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < 9; col++) {
                int x = 8 + col * 18, y = 18 + row * 18;
                if (row >= buttonRow && row < buttonRow + buttonRows) addSlot(new IconSlot(icons, (row - buttonRow) * 9 + col, x, y));
                else addSlot(new Slot(storage, s++, x, y, Slot.Section.CONTAINER) {
                    @Override public boolean mayPlace(ItemStack stack) { return mayStore(stack); }
                });
            }
        }
        addStandardInventorySlots(inv, 8, 18 + rows * 18 + 13);
    }

    protected boolean isButton(int slot) {
        return slot >= buttonRow * 9 && slot < (buttonRow + buttonRows) * 9;
    }

    /** Whether a player may put this stack in the storage slots. Everything, unless a menu says otherwise. */
    protected boolean mayStore(ItemStack stack) { return true; }

    /** Told when a player tried to put a stack in the storage that mayStore refuses. */
    protected void refused(ServerPlayer player, ItemStack stack) {}

    /** Called when an icon is clicked; column counts across the button rows (0..9*rows-1). */
    protected abstract void onButton(int column, ServerPlayer player);

    /** Rebuilds the icon row. */
    protected abstract void refreshIcons();

    @Override
    public void clicked(int slot, int button, ContainerInput input, Player player) {
        if (slot >= 0 && slot < topSize && isButton(slot)) {
            if ((input == ContainerInput.PICKUP || input == ContainerInput.QUICK_MOVE) && player instanceof ServerPlayer sp) {
                onButton(slot - buttonRow * 9, sp);
                if (sp.containerMenu == this) refreshIcons();
            }
            if (player.containerMenu == this) sendAllDataToRemote();
            return;
        }
        if (player instanceof ServerPlayer sp) {
            ItemStack tried = ItemStack.EMPTY;
            if (slot >= 0 && slot < topSize && (input == ContainerInput.PICKUP || input == ContainerInput.QUICK_CRAFT)) tried = getCarried();
            else if (slot >= topSize && slot < slots.size() && input == ContainerInput.QUICK_MOVE) tried = slots.get(slot).getItem();
            else if (slot >= 0 && slot < topSize && input == ContainerInput.SWAP && button >= 0 && button < 9) tried = sp.getInventory().getItem(button);
            if (!tried.isEmpty() && !mayStore(tried)) refused(sp, tried);
        }
        super.clicked(slot, button, input, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem() || isButton(index) && index < topSize) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index < topSize) {
            if (!moveItemStackTo(stack, topSize, slots.size(), true)) return ItemStack.EMPTY;
        } else if (!moveItemStackTo(stack, storageStart, storageEnd, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.level().getBlockState(pos).is(block) && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64;
    }

    // ── icon helpers ──

    /**
     * A button that only looks like the item: it's paper wearing the item's model, so the item's own
     * description, stats and id stay out of the tooltip. Use goods() for things a player really buys or sells.
     */
    protected static ItemStack icon(Item item, Component name, List<Component> lore, boolean glint) {
        ItemStack real = new ItemStack(item);
        ItemStack s = new ItemStack(Items.PAPER);
        s.set(DataComponents.ITEM_MODEL, real.get(DataComponents.ITEM_MODEL));
        return label(s, name, lore, glint || real.hasFoil());
    }

    /** The real item with its full description, for things a player buys or sells. */
    protected static ItemStack goods(Item item, Component name, List<Component> lore, boolean glint) {
        return label(new ItemStack(item), name, lore, glint);
    }

    private static ItemStack label(ItemStack s, Component name, List<Component> lore, boolean glint) {
        s.set(DataComponents.CUSTOM_NAME, name.copy().withStyle(st -> st.withItalic(false)));
        List<Component> lines = new ArrayList<>();
        for (Component c : lore) lines.add(c.copy().withStyle(st -> st.withItalic(false)));
        s.set(DataComponents.LORE, new ItemLore(lines));
        if (glint) s.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        return s;
    }

    protected static Component line(String text, ChatFormatting color) {
        return Component.literal(text).withStyle(color);
    }

    /** A slot that only shows an icon. */
    static class IconSlot extends Slot {
        IconSlot(Container c, int i, int x, int y) { super(c, i, x, y, Slot.Section.CONTAINER); }
        @Override public boolean mayPlace(ItemStack stack) { return false; }
        @Override public boolean mayPickup(Player player) { return false; }
    }
}
