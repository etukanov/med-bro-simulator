package nl.hospimc.menu;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;

/** Typing a number, for the admin menu. The number shows up as the result item, and a click on it confirms. */
public class NumberMenu extends TextMenu {
    private final Function<String, String> preview;
    private final BiConsumer<ServerPlayer, String> done;

    /**
     * @param preview what a typed text would become ("€500"), or null if it isn't a number that will do
     * @param done    gets the typed text when it is confirmed, with the typing screen already closed
     */
    public NumberMenu(int id, Inventory inv, String now, Function<String, String> preview, BiConsumer<ServerPlayer, String> done) {
        super(id, inv, ContainerLevelAccess.NULL);   // works anywhere, not only at a desk
        this.preview = preview;
        this.done = done;
        start(now);
    }

    @Override
    ItemStack result(String text) {
        String value = preview.apply(text);
        if (value == null) return ItemStack.EMPTY;
        ItemStack out = new ItemStack(Items.WRITABLE_BOOK);
        out.set(DataComponents.CUSTOM_NAME, Component.literal(value).withStyle(st -> st.withItalic(false)));
        out.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("Click to save")
                .withStyle(st -> st.withColor(ChatFormatting.YELLOW).withItalic(false)))));
        return out;
    }

    @Override
    boolean confirm(ServerPlayer p, String text) {
        p.closeContainer();
        done.accept(p, text);
        return true;
    }
}
