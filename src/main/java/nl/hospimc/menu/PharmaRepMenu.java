package nl.hospimc.menu;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.Blocks;
import nl.hospimc.career.Wallet;
import nl.hospimc.world.EventPharmaRep;

import java.util.ArrayList;
import java.util.List;

/** The five deals of the Farma-rep event. The first click asks, the second one buys. */
public class PharmaRepMenu extends ButtonMenu {
    private static final int INFO = 0;
    private static final int[] DEALS = {2, 3, 4, 5, 6};

    private final EventPharmaRep event;
    private EventPharmaRep.Deal confirm;

    public PharmaRepMenu(int id, Inventory inv, EventPharmaRep event) {
        super(MenuType.GENERIC_9x1, id, inv, new SimpleContainer(0), 1, 0, 1, BlockPos.ZERO, Blocks.AIR);
        this.event = event;
        refreshIcons();
    }

    @Override
    protected void refreshIcons() {
        for (int i = 0; i < 9; i++) icons.setItem(i, icon(Items.STAINED_GLASS_PANE.gray(), Component.literal(" "), List.of(), false));
        icons.setItem(INFO, icon(Items.BOOK, Component.literal("Small print").withStyle(ChatFormatting.LIGHT_PURPLE), List.of(
                line("Everything is there once. No refunds.", ChatFormatting.GRAY),
                line("One of the five is a placebo.", ChatFormatting.GOLD),
                line("What Didier says about it gives it away.", ChatFormatting.GOLD)), false));
        for (int i = 0; i < DEALS.length; i++) {
            EventPharmaRep.Deal d = event.deals().get(i);
            if (d.buyer() != null) {
                icons.setItem(DEALS[i], icon(Items.BARRIER, Component.literal("Sold").withStyle(ChatFormatting.DARK_GRAY), List.of(line("To " + d.buyer(), ChatFormatting.GRAY)), false));
                continue;
            }
            // the real tooltip stays, with the sales talk under it
            ItemStack shown = d.stack.copy();
            List<Component> lore = new ArrayList<>(shown.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines());
            for (Component c : List.of(line("\"" + d.pitch + "\"", ChatFormatting.LIGHT_PURPLE), line("Price: " + Wallet.format(d.euros), ChatFormatting.GOLD),
                    d == confirm ? line("⚠ Click again to buy it", ChatFormatting.RED) : line("▶ Click to buy", ChatFormatting.YELLOW))) lore.add(c.copy().withStyle(s -> s.withItalic(false)));
            shown.set(DataComponents.LORE, new ItemLore(lore));
            icons.setItem(DEALS[i], shown);
        }
    }

    @Override
    protected void onButton(int column, ServerPlayer player) {
        EventPharmaRep.Deal asked = confirm;
        confirm = null;
        for (int i = 0; i < DEALS.length; i++) if (DEALS[i] == column) {
            EventPharmaRep.Deal d = event.deals().get(i);
            if (d == asked) event.buy(player, d);
            else if (d.buyer() == null) confirm = d;
        }
    }

    @Override public boolean stillValid(Player player) { return event.reachable(player); }
}
