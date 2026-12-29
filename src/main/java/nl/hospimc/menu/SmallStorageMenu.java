package nl.hospimc.menu;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import nl.hospimc.block.StorageFurnitureBlock;

/** The few slots of a piece of furniture (medicine fridge, morgue drawer), without any buttons. */
public class SmallStorageMenu extends ButtonMenu {
    private final StorageFurnitureBlock.Entity furniture;
    private final StorageFurnitureBlock kind;

    public SmallStorageMenu(int id, Inventory inv, StorageFurnitureBlock.Entity furniture, StorageFurnitureBlock kind) {
        super(kind.rows == 1 ? MenuType.GENERIC_9x1 : MenuType.GENERIC_9x2, id, inv, furniture.storage, kind.rows, kind.rows, 0, furniture.getBlockPos(), kind);
        this.furniture = furniture;
        this.kind = kind;
        furniture.startLooking();
    }

    @Override
    protected void refreshIcons() {}

    @Override
    protected void onButton(int column, ServerPlayer player) {}

    @Override
    protected boolean mayStore(ItemStack stack) { return kind.refusal(stack) == null; }

    @Override
    protected void refused(ServerPlayer player, ItemStack stack) {
        player.sendOverlayMessage(Component.literal(kind.refusal(stack)).withStyle(ChatFormatting.RED));
    }

    @Override
    public boolean stillValid(Player player) { return super.stillValid(player) && !furniture.isRemoved(); }

    @Override
    public void removed(Player player) {
        super.removed(player);
        furniture.stopLooking();
    }
}
