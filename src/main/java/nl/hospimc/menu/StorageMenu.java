package nl.hospimc.menu;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import nl.hospimc.block.DeskBlockEntity;
import nl.hospimc.registry.ModBlocks;
import nl.hospimc.registry.ModItems;
import nl.hospimc.ui.Dossier;
import nl.hospimc.world.Claims;
import nl.hospimc.world.Hospital;
import nl.hospimc.world.Rooms;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The Reception Desk's shared storage (4 rows). The top row has a button back to the hospital upgrade screen.
 * Only hospital-upgrade items go in (whatever a tier, room, room level or the vaccine brew costs, plus room
 * blocks). Deliveries (coffee, supply crates, call loot) still land here; players just can't put other stuff back.
 * For everything else there's the Centraal Archief.
 */
public class StorageMenu extends ButtonMenu {
    private final UUID owner;

    public StorageMenu(int id, Inventory inv, DeskBlockEntity desk, UUID owner) {
        super(MenuType.GENERIC_9x5, id, inv, desk.storage, 5, 0, desk.getBlockPos(), ModBlocks.RECEPTION_DESK);
        this.owner = owner;
        refreshIcons();
    }

    @Override
    protected void refreshIcons() {
        icons.setItem(0, icon(Items.NETHER_STAR, Component.literal("◀ Upgrades").withStyle(ChatFormatting.YELLOW),
                List.of(line("Back to the hospital upgrades.", ChatFormatting.GRAY)), false));
        icons.setItem(4, icon(Items.CHEST, Component.literal("📦 " + Hospital.name(owner)).withStyle(ChatFormatting.AQUA),
                List.of(line("Shared storage for every member.", ChatFormatting.GRAY),
                        line("Upgrades are paid from it.", ChatFormatting.GRAY),
                        line("Only hospital-upgrade items fit in here.", ChatFormatting.GOLD),
                        line("Rooms, coffee and supply crates are delivered here.", ChatFormatting.GRAY),
                        line("Bandages, pills and coffee stop coming at 64 each.", ChatFormatting.GRAY),
                        line("Your cobblestone goes in an Archiefkast.", ChatFormatting.DARK_GRAY)), false));
        for (int i : new int[]{1, 2, 3, 5, 6, 7, 8}) icons.setItem(i, icon(Items.STAINED_GLASS_PANE.gray(), Component.literal(" "), List.of(), false));
    }

    @Override
    protected void onButton(int column, ServerPlayer player) {
        if (column == 0) {
            player.closeContainer();
            Dossier.open(player, Dossier.Source.RECEPTION_DESK, pos, owner, "hospital");
        }
    }

    @Override
    protected boolean mayStore(ItemStack stack) { return isUpgradeItem(stack); }

    @Override
    protected void refused(ServerPlayer player, ItemStack stack) {
        player.sendOverlayMessage(Component.literal("🧾 The administration only accepts hospital-upgrade items. Put " + stack.getHoverName().getString()
                + " in an Archiefkast.").withStyle(ChatFormatting.RED));
    }

    private static Set<Item> upgradeItems;

    /** Items some hospital upgrade costs (tiers, rooms and their levels, the vaccine brew), and the room blocks. */
    public static boolean isUpgradeItem(ItemStack stack) {
        if (upgradeItems == null) {
            Set<Item> s = new HashSet<>();
            for (Hospital.Tier t : Hospital.Tier.values()) for (Rooms.Cost c : t.costs) s.add(c.item().get());
            for (Rooms.Room r : Rooms.Room.values()) {
                for (Rooms.Cost c : r.costs) s.add(c.item().get());
                s.add(r.block().asItem());
            }
            s.add(ModItems.BOUWVERGUNNING);
            // Pandemic.brewFromStorage
            s.addAll(List.of(ModItems.BLOOD_SAMPLE, ModItems.TEXTBOOK, ModItems.ADRENALINE, ModItems.ECTS));
            upgradeItems = s;
        }
        return upgradeItems.contains(stack.getItem());
    }

    @Override
    public boolean stillValid(Player player) {
        return super.stillValid(player) && player instanceof ServerPlayer sp && Claims.isMember(sp, owner);
    }
}
