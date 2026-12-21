package nl.hospimc.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import nl.hospimc.career.Wallet;
import nl.hospimc.world.Calls;

import java.util.function.Consumer;

/**
 * Ereloonnota: an unpaid doctor's invoice, the main loot of a call. Worth euros, but only once you carry it
 * into your own hospital (your secretary files it automatically). Drops on death like any other item, so
 * whoever picks it up can cash it at their hospital instead.
 */
public class EreloonnotaItem extends Item {
    public EreloonnotaItem(Properties props) { super(props); }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.literal("Worth " + Wallet.format(Calls.NOTA_EUROS) + " (+ ereloonsupplement)").withStyle(ChatFormatting.GOLD));
        out.accept(Component.literal("Filed automatically when you step into your own hospital").withStyle(ChatFormatting.GRAY));
        out.accept(Component.literal("Lost if you die: anyone can pick it up and cash it").withStyle(ChatFormatting.RED));
        out.accept(Component.literal("\"Betaling binnen 30 dagen.\" (It never is.)").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }
}
