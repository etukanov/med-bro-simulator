package nl.hospimc.menu;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import nl.hospimc.registry.ModItems;
import nl.hospimc.world.EventCorpusAlienum;

import java.util.List;

/** The patient of the Corpus alienum event: what is stuck, and three ways to get it out. */
public class StuckPatientMenu extends ButtonMenu {
    private static final int COMPLAINT = 1;
    private static final int[] METHODS = {4, 5, 6};

    private final EventCorpusAlienum event;

    public StuckPatientMenu(int id, Inventory inv, EventCorpusAlienum event) {
        super(MenuType.GENERIC_9x1, id, inv, new SimpleContainer(0), 1, 0, 1, BlockPos.ZERO, Blocks.AIR);
        this.event = event;
        refreshIcons();
    }

    @Override
    protected void refreshIcons() {
        for (int i = 0; i < 9; i++) icons.setItem(i, icon(Items.STAINED_GLASS_PANE.gray(), Component.literal(" "), List.of(), false));
        icons.setItem(COMPLAINT, icon(event.patient().object(), Component.literal(event.patient().who()).withStyle(ChatFormatting.YELLOW),
                List.of(line(event.patient().complaint(), ChatFormatting.GRAY)), true));
        List<Item> tools = List.of(ModItems.STETHOSCOPE, ModItems.TONGUE_DEPRESSOR, ModItems.SURGICAL_SCISSORS);
        for (int i = 0; i < METHODS.length; i++) {
            String method = event.methods().get(i);
            boolean tried = event.tried(method);
            icons.setItem(METHODS[i], icon(tried ? Items.BARRIER : tools.get(i), Component.literal(method).withStyle(tried ? ChatFormatting.DARK_GRAY : ChatFormatting.AQUA),
                    List.of(tried ? line("✖ Tried that. Ow.", ChatFormatting.RED) : line("▶ Click to try this", ChatFormatting.YELLOW)), false));
        }
    }

    @Override
    protected void onButton(int column, ServerPlayer player) {
        for (int i = 0; i < METHODS.length; i++) if (METHODS[i] == column) event.treat(player, event.methods().get(i));
    }

    @Override public boolean stillValid(Player player) { return event.reachable(player); }
}
