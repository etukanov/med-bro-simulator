package nl.hospimc.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SplashPotionItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/** Medication you throw at someone: works like a splash potion, but keeps its own name and texture. */
public class ThrownMedicationItem extends SplashPotionItem {
    private final String joke;

    public ThrownMedicationItem(Properties props, String joke) {
        super(props);
        this.joke = joke;
    }

    @Override
    public ItemStack getDefaultInstance() { return new ItemStack(this); }

    @Override
    public Component getName(ItemStack stack) { return Component.translatable(getDescriptionId()); }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.literal("Right-click: throw it").withStyle(ChatFormatting.GRAY));
        out.accept(Component.literal("\"" + joke + "\"").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }
}
