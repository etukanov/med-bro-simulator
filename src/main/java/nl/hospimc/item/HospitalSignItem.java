package nl.hospimc.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;

import java.util.function.Consumer;

/** A blank hospital sign; you pick the room once it hangs. */
public class HospitalSignItem extends BlockItem {
    public HospitalSignItem(Block block, Properties props) { super(block, props); }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.literal("Hang it on a wall or from the ceiling").withStyle(ChatFormatting.GRAY));
        out.accept(Component.literal("Right-click it to pick the room and an arrow").withStyle(ChatFormatting.GRAY));
        out.accept(Component.literal("You will still get lost.").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }
}
