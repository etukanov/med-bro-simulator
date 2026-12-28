package nl.hospimc.menu;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import nl.hospimc.block.RmaVatBlock;
import nl.hospimc.registry.ModBlocks;
import nl.hospimc.world.DayLength;

import java.util.List;

/** The RMA-vat: 3 rows of waste, and a bottom row that says when it gets emptied. */
public class RmaVatMenu extends ButtonMenu {
    private static final int CLOCK = 4;
    private final RmaVatBlock.Entity vat;
    private final ServerLevel overworld;
    private int minutes = -1;

    public RmaVatMenu(int id, Inventory inv, RmaVatBlock.Entity vat) {
        super(MenuType.GENERIC_9x4, id, inv, vat.storage, 4, 3, vat.getBlockPos(), ModBlocks.RMA_VAT);
        this.vat = vat;
        this.overworld = ((ServerPlayer) inv.player).level().getServer().overworld();
        refreshIcons();
    }

    public boolean isFor(RmaVatBlock.Entity other) { return vat == other; }

    private int minutesLeft() { return (int) Math.max(1, Math.ceil(DayLength.ticksUntilNextDay(overworld) / 1200.0)); }

    @Override
    protected void refreshIcons() {
        if (overworld == null) return; // called again once the fields are set
        minutes = minutesLeft();
        icons.setItem(CLOCK, icon(Items.CLOCK, Component.literal("☣ Emptied at the next sunrise").withStyle(ChatFormatting.YELLOW),
                List.of(line("In about " + minutes + (minutes == 1 ? " minute" : " minutes") + ", or sooner if you sleep.", ChatFormatting.GOLD),
                        line("Until then you can take things back out.", ChatFormatting.GRAY),
                        line("After that they're gone for good.", ChatFormatting.RED),
                        line("No Legendary items, no bags that aren't empty.", ChatFormatting.GRAY),
                        line("Please don't put the intern in here.", ChatFormatting.DARK_GRAY)), false));
        for (int i = 0; i < 9; i++) if (i != CLOCK) icons.setItem(i, icon(Items.STAINED_GLASS_PANE.yellow(), Component.literal(" "), List.of(), false));
    }

    /** Keeps the time right while the screen is open. */
    @Override
    public void broadcastChanges() {
        if (overworld != null && minutesLeft() != minutes) refreshIcons();
        super.broadcastChanges();
    }

    @Override
    protected void onButton(int column, ServerPlayer player) {}

    @Override
    protected boolean mayStore(ItemStack stack) { return RmaVatBlock.refusal(stack) == null; }

    @Override
    protected void refused(ServerPlayer player, ItemStack stack) {
        player.sendOverlayMessage(Component.literal("☣ " + RmaVatBlock.refusal(stack)).withStyle(ChatFormatting.RED));
    }

    @Override
    public boolean stillValid(Player player) { return super.stillValid(player) && !vat.isRemoved(); }
}
