package nl.hospimc.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;

import java.util.function.Consumer;

/** One leaf of a SPOED, hospital or entrance door. */
public class HospitalDoorItem extends DoubleHighBlockItem {
    private final String how, joke;

    public HospitalDoorItem(Block block, Properties props, String how, String joke) {
        super(block, props);
        this.how = how;
        this.joke = joke;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.literal("Place two side by side: " + how).withStyle(ChatFormatting.GRAY));
        out.accept(Component.literal("Inside a hospital it only opens for its staff").withStyle(ChatFormatting.GRAY));
        out.accept(Component.literal(joke).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }
}
