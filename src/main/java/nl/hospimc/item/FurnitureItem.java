package nl.hospimc.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;

import java.util.function.Consumer;

/** A piece of hospital furniture: what it does, and a joke. */
public class FurnitureItem extends BlockItem {
    private final String[] does;
    private final String joke;

    public FurnitureItem(Block block, Properties props, String joke, String... does) {
        super(block, props);
        this.joke = joke;
        this.does = does;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        for (String line : does) out.accept(Component.literal(line).withStyle(ChatFormatting.GRAY));
        out.accept(Component.literal(joke).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }
}
