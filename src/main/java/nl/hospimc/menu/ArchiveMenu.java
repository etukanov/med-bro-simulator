package nl.hospimc.menu;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import nl.hospimc.block.ArchiveBlock;
import nl.hospimc.item.ArchiveItem;
import nl.hospimc.registry.ModBlocks;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The Centraal Archief: a 6-row chest screen with 5 rows of storage per page and a bottom row to flip pages and sort.
 * Server-side only (vanilla chest screen): the 45 visible slots are a window onto the 180-slot archive.
 */
public class ArchiveMenu extends ButtonMenu {
    private static final String[] PAGE_NAMES = {"1987–1994", "1995–2006", "2007–2019", "\"Nog in te scannen\""};
    private final ArchiveBlock.Entity archive;
    private final PageView view;

    public ArchiveMenu(int id, Inventory inv, ArchiveBlock.Entity archive) {
        this(id, inv, archive, new PageView(archive.storage));
    }

    private ArchiveMenu(int id, Inventory inv, ArchiveBlock.Entity archive, PageView view) {
        super(MenuType.GENERIC_9x6, id, inv, view, 6, 5, archive.getBlockPos(), ModBlocks.ARCHIEFKAST);
        this.archive = archive;
        this.view = view;
        refreshIcons();
    }

    @Override
    protected void refreshIcons() {
        if (view == null) return; // called again once the fields are set
        int page = view.page;
        int used = 0;
        for (ItemStack s : archive.storage.getItems()) if (!s.isEmpty()) used++;
        icons.setItem(0, icon(Items.ARROW, Component.literal("◀ Previous drawer").withStyle(page > 0 ? ChatFormatting.YELLOW : ChatFormatting.DARK_GRAY),
                List.of(line(page > 0 ? "Archive " + PAGE_NAMES[page - 1] : "This is the first drawer.", ChatFormatting.GRAY)), false));
        icons.setItem(8, icon(Items.ARROW, Component.literal("Next drawer ▶").withStyle(page < ArchiveBlock.PAGES - 1 ? ChatFormatting.YELLOW : ChatFormatting.DARK_GRAY),
                List.of(line(page < ArchiveBlock.PAGES - 1 ? "Archive " + PAGE_NAMES[page + 1] : "This is the last drawer.", ChatFormatting.GRAY)), false));
        icons.setItem(4, icon(Items.WRITABLE_BOOK, Component.literal("🗄 Drawer " + (page + 1) + "/" + ArchiveBlock.PAGES + ": " + PAGE_NAMES[page]).withStyle(ChatFormatting.AQUA),
                List.of(line(used + "/" + ArchiveBlock.SIZE + " slots in use.", ChatFormatting.GRAY),
                        line("Shared by every member of the hospital.", ChatFormatting.GRAY),
                        line("Shift-click fills other drawers once this one is full.", ChatFormatting.GRAY),
                        line("Rumour has it the 1994 files are in the basement.", ChatFormatting.DARK_GRAY)), false));
        icons.setItem(6, icon(Items.HOPPER, Component.literal("🗂 Sort the archive").withStyle(ChatFormatting.GREEN),
                List.of(line("Merges stacks and sorts every drawer.", ChatFormatting.GRAY),
                        line("The secretary sighs, but does it.", ChatFormatting.DARK_GRAY)), false));
        for (int i : new int[]{1, 2, 3, 5, 7}) icons.setItem(i, icon(Items.STAINED_GLASS_PANE.gray(), Component.literal(" "), List.of(), false));
    }

    @Override
    protected void onButton(int column, ServerPlayer player) {
        switch (column) {
            case 0 -> flip(player, -1);
            case 8 -> flip(player, 1);
            case 6 -> {
                sort(archive.storage);
                player.level().playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1f, 1f);
                player.sendOverlayMessage(Component.literal("🗂 Archive sorted. Alphabetically, finally.").withStyle(ChatFormatting.GREEN));
            }
            default -> {}
        }
    }

    private void flip(ServerPlayer player, int delta) {
        int next = view.page + delta;
        if (next < 0 || next >= ArchiveBlock.PAGES) return;
        view.page = next;
        player.level().playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.7f, 1.2f);
    }

    /** Archives don't go in archives (it would never end). */
    @Override
    protected boolean mayStore(ItemStack stack) { return !(stack.getItem() instanceof ArchiveItem); }

    @Override
    protected void refused(ServerPlayer player, ItemStack stack) {
        player.sendOverlayMessage(Component.literal("An archive in an archive? Even the administration draws the line there.").withStyle(ChatFormatting.RED));
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < topSize) return super.quickMoveStack(player, index);
        Slot slot = slots.get(index);
        if (!slot.hasItem() || !mayStore(slot.getItem())) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        moveItemStackTo(stack, storageStart, storageEnd, false);
        if (!stack.isEmpty()) insertAnywhere(archive.storage, stack);
        if (stack.getCount() == copy.getCount()) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return copy;
    }

    /** Puts as much of stack as fits into c: first onto matching stacks, then into empty slots. */
    static void insertAnywhere(Container c, ItemStack stack) {
        for (int pass = 0; pass < 2 && !stack.isEmpty(); pass++) {
            for (int i = 0; i < c.getContainerSize() && !stack.isEmpty(); i++) {
                ItemStack in = c.getItem(i);
                if (pass == 0 && !in.isEmpty() && ItemStack.isSameItemSameComponents(in, stack)) {
                    int move = Math.min(stack.getCount(), in.getMaxStackSize() - in.getCount());
                    if (move > 0) { in.grow(move); stack.shrink(move); }
                } else if (pass == 1 && in.isEmpty()) {
                    c.setItem(i, stack.split(Math.min(stack.getCount(), stack.getMaxStackSize())));
                }
            }
        }
        c.setChanged();
    }

    /** Merges equal stacks and sorts by item id, then by count. */
    static void sort(Container c) {
        List<ItemStack> merged = new ArrayList<>();
        for (int i = 0; i < c.getContainerSize(); i++) {
            ItemStack s = c.getItem(i);
            if (s.isEmpty()) continue;
            ItemStack rest = s.copy();
            for (ItemStack m : merged) {
                if (rest.isEmpty()) break;
                if (ItemStack.isSameItemSameComponents(m, rest)) {
                    int move = Math.min(rest.getCount(), m.getMaxStackSize() - m.getCount());
                    m.grow(move);
                    rest.shrink(move);
                }
            }
            if (!rest.isEmpty()) merged.add(rest);
        }
        merged.sort(Comparator.comparing((ItemStack s) -> BuiltInRegistries.ITEM.getKey(s.getItem()).toString())
                .thenComparing(s -> s.getHoverName().getString()).thenComparing(s -> -s.getCount()));
        for (int i = 0; i < c.getContainerSize(); i++) c.setItem(i, i < merged.size() ? merged.get(i) : ItemStack.EMPTY);
        c.setChanged();
    }

    @Override
    public boolean stillValid(Player player) {
        return super.stillValid(player) && !archive.isRemoved() && (!(player instanceof ServerPlayer sp) || ArchiveBlock.mayUse(sp, archive));
    }

    /** A 45-slot window onto one drawer of the archive. */
    static final class PageView implements Container {
        private final Container all;
        int page;

        PageView(Container all) { this.all = all; }

        private int at(int slot) { return page * ArchiveBlock.PAGE + slot; }

        @Override public int getContainerSize() { return ArchiveBlock.PAGE; }
        @Override public boolean isEmpty() {
            for (int i = 0; i < ArchiveBlock.PAGE; i++) if (!getItem(i).isEmpty()) return false;
            return true;
        }
        @Override public ItemStack getItem(int slot) { return all.getItem(at(slot)); }
        @Override public ItemStack removeItem(int slot, int count) { return all.removeItem(at(slot), count); }
        @Override public ItemStack removeItemNoUpdate(int slot) { return all.removeItemNoUpdate(at(slot)); }
        @Override public void setItem(int slot, ItemStack stack) { all.setItem(at(slot), stack); }
        @Override public void setChanged() { all.setChanged(); }
        @Override public boolean stillValid(Player player) { return true; }
        @Override public void clearContent() {
            for (int i = 0; i < ArchiveBlock.PAGE; i++) all.setItem(at(i), ItemStack.EMPTY);
        }
    }
}
