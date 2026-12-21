package nl.hospimc.menu;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Items;
import nl.hospimc.block.DeskBlockEntity;
import nl.hospimc.registry.ModBlocks;
import nl.hospimc.ui.Dossier;
import nl.hospimc.world.Claims;
import nl.hospimc.world.Hospital;

import java.util.List;
import java.util.UUID;

/** The Reception Desk's shared storage (4 rows). The top row has a button back to the hospital upgrade screen. */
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
                        line("Upgrades and staff are paid from it.", ChatFormatting.GRAY),
                        line("Rooms, coffee and supply crates are delivered here.", ChatFormatting.GRAY)), false));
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
    public boolean stillValid(Player player) {
        return super.stillValid(player) && player instanceof ServerPlayer sp && Claims.isMember(sp, owner);
    }
}
