package nl.hospimc.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/** Armor (and other things you wear or carry) with a {@link GearText} description. */
public class ArmorPiece extends Item {
    private final GearText text;

    public ArmorPiece(Properties props, GearText text) {
        super(props);
        this.text = text;
    }

    @Override
    public Component getName(ItemStack stack) {
        return GearTier.name(this, super.getName(stack));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        text.append(stack, out);
    }
}
