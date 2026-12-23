package nl.hospimc.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import nl.hospimc.block.HospitalFloorBlock;

import java.util.function.Consumer;

/** A colored line for on the hospital floor. The floor block does the sticking, see {@link HospitalFloorBlock}. */
public class WayfindingLineItem extends Item {
    private final HospitalFloorBlock.Line line;
    private final String joke;

    public WayfindingLineItem(Properties props, HospitalFloorBlock.Line line, String joke) {
        super(props);
        this.line = line;
        this.joke = joke;
    }

    public HospitalFloorBlock.Line line() { return line; }

    /** Only reached when the clicked block didn't take the line. */
    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Player player = ctx.getPlayer();
        if (player == null || ctx.getLevel().getBlockState(ctx.getClickedPos()).getBlock() instanceof HospitalFloorBlock) return InteractionResult.PASS;
        if (!ctx.getLevel().isClientSide())
            player.sendOverlayMessage(Component.literal("Lines only stick to full blocks of linoleum or checkered tiles.").withStyle(ChatFormatting.RED));
        return InteractionResult.FAIL;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.literal("Right-click linoleum or checkered tiles").withStyle(ChatFormatting.GRAY));
        out.accept(Component.literal("Joins lines of the same color. Shears peel it off").withStyle(ChatFormatting.GRAY));
        out.accept(Component.literal(joke).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }
}
