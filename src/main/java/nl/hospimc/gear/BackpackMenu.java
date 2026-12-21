package nl.hospimc.gear;

import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import nl.hospimc.item.BackpackItem;

/**
 * The open backpack: a plain chest screen (vanilla clients draw it) whose slots write straight back to the
 * backpack item on every change, so a crash, a disconnect or a death mid-click can't duplicate or lose anything.
 * Only valid while the very same bag is still worn in the backpack slot.
 */
public class BackpackMenu extends ChestMenu {
    final ServerPlayer owner;
    final ItemStack bag;
    final SimpleContainer contents;

    public static BackpackMenu create(int id, Inventory inv, ServerPlayer owner, ItemStack bag) {
        BackpackItem item = (BackpackItem) bag.getItem();
        BackpackMenu[] menu = new BackpackMenu[1];
        SimpleContainer box = new SimpleContainer(item.size()) {
            @Override
            public void setChanged() {
                super.setChanged();
                if (menu[0] != null) menu[0].save();   // every change goes straight onto the bag
            }
        };
        NonNullList<ItemStack> list = NonNullList.withSize(item.size(), ItemStack.EMPTY);
        bag.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(list);
        for (int i = 0; i < list.size(); i++) box.setItem(i, list.get(i));
        menu[0] = new BackpackMenu(id, inv, owner, bag, box, item.rows);
        return menu[0];
    }

    private BackpackMenu(int id, Inventory inv, ServerPlayer owner, ItemStack bag, SimpleContainer box, int rows) {
        super(type(rows), id, inv, box, rows);
        this.owner = owner;
        this.bag = bag;
        this.contents = box;
        // No bags in bags (and no shulker boxes): swap the chest slots for ones that refuse them.
        for (int i = 0; i < box.getContainerSize(); i++) {
            Slot old = slots.get(i);
            Slot s = new Slot(box, i, old.x, old.y, Slot.Section.CONTAINER) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return stack.getItem().canFitInsideContainerItems();
                }
            };
            s.index = i;
            slots.set(i, s);
        }
    }

    private static MenuType<ChestMenu> type(int rows) {
        return switch (rows) {
            case 1 -> MenuType.GENERIC_9x1;
            case 2 -> MenuType.GENERIC_9x2;
            case 3 -> MenuType.GENERIC_9x3;
            case 4 -> MenuType.GENERIC_9x4;
            case 5 -> MenuType.GENERIC_9x5;
            default -> MenuType.GENERIC_9x6;
        };
    }

    /** Writes the slots back onto the bag (only while it's still the worn one). */
    void save() {
        if (!wearing()) return;
        java.util.List<ItemStack> items = new java.util.ArrayList<>(contents.getContainerSize());
        for (int i = 0; i < contents.getContainerSize(); i++) items.add(contents.getItem(i).copy());
        bag.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(items));
        Gear.of(owner).setChanged();
    }

    boolean wearing() {
        return Gear.of(owner).getItem(Gear.BACKPACK) == bag;
    }

    @Override
    public boolean stillValid(Player player) {
        return player == owner && owner.isAlive() && wearing();
    }

    @Override
    public void removed(Player player) {
        save();
        super.removed(player);
    }
}
