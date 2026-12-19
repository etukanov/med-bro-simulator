package nl.hospimc.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/** Armor with tooltip lines (set bonus, class lock). */
public class ArmorPiece extends Item {
    private final String[] lines;

    public ArmorPiece(Properties props, String... lines) {
        super(props);
        this.lines = lines;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        for (int i = 0; i < lines.length; i++) out.accept(Component.literal(lines[i]).withStyle(i == 0 ? ChatFormatting.GOLD : ChatFormatting.GRAY));
    }
}
