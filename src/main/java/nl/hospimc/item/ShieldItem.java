package nl.hospimc.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/** A hospital "shield" (hold right-click to block). Shows its gear tier, a joke and what it blocks. */
public class ShieldItem extends Item {
    private final String joke;
    private final String blocks;

    public ShieldItem(Properties props, String joke, String blocks) {
        super(props);
        this.joke = joke;
        this.blocks = blocks;
    }

    @Override
    public Component getName(ItemStack stack) {
        return GearTier.name(this, super.getName(stack));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(GearTier.of(this).line());
        out.accept(Component.literal(joke).withStyle(ChatFormatting.ITALIC, ChatFormatting.DARK_GRAY));
        out.accept(Component.literal("Hold right-click: " + blocks).withStyle(ChatFormatting.AQUA));
        GearTier.durabilityLine(stack, out);
    }
}
