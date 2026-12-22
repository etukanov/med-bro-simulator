package nl.hospimc.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.List;
import java.util.function.Consumer;

/** Armor with its gear tier and tooltip lines. What it does for you is gold; everything else (who wears it, jokes) is gray. */
public class ArmorPiece extends Item {
    private final Text text;

    /** bonus: the gold lines, info: the gray lines below them. */
    public record Text(List<String> bonus, List<String> info) {
        public static Text of(String info, String... bonus) { return new Text(List.of(bonus), List.of(info)); }
    }

    public ArmorPiece(Properties props, Text text) {
        super(props);
        this.text = text;
    }

    @Override
    public Component getName(ItemStack stack) {
        return GearTier.name(this, super.getName(stack));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(GearTier.of(this).line());
        for (String line : text.bonus()) out.accept(Component.literal(line).withStyle(ChatFormatting.GOLD));
        for (String line : text.info()) out.accept(Component.literal(line).withStyle(ChatFormatting.GRAY));
        GearTier.durabilityLine(stack, out);
    }
}
