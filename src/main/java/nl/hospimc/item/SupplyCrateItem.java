package nl.hospimc.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;

import java.util.function.Consumer;

/** A closed supply crate, with its rarity in the tooltip. */
public class SupplyCrateItem extends BlockItem {
    private final String joke;

    public SupplyCrateItem(Block block, Properties props, String joke) {
        super(block, props);
        this.joke = joke;
    }

    @Override
    public Component getName(ItemStack stack) {
        return GearTier.name(this, super.getName(stack));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(GearTier.of(this).line());
        out.accept(Component.literal("Place it and right-click to open").withStyle(ChatFormatting.GRAY));
        out.accept(Component.literal(joke).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }
}
