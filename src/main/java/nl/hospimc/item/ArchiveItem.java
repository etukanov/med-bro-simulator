package nl.hospimc.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;
import nl.hospimc.block.ArchiveBlock;

import java.util.function.Consumer;

/** The Archiefkast item. A packed one carries its contents; it never fits in a shulker box, bundle or another archive. */
public class ArchiveItem extends BlockItem {
    public ArchiveItem(Block block, Properties props) {
        super(block, props);
    }

    @Override
    public boolean canFitInsideContainerItems() {
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.literal("Big shared hospital storage: " + ArchiveBlock.SIZE + " slots in " + ArchiveBlock.PAGES + " drawers.").withStyle(ChatFormatting.GOLD));
        out.accept(Component.literal("Place it inside your hospital. Members only.").withStyle(ChatFormatting.GRAY));
        ItemContainerContents c = stack.get(DataComponents.CONTAINER);
        long n = c == null ? 0 : c.nonEmptyItemCopyStream().count();
        if (n > 0) out.accept(Component.literal("📦 Packed for moving: " + n + " stacks inside.").withStyle(ChatFormatting.GREEN));
        else out.accept(Component.literal("Every patient file since 1987. Except 1994.").withStyle(ChatFormatting.DARK_GRAY));
    }
}
