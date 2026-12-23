package nl.hospimc.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import nl.hospimc.career.Wallet;
import nl.hospimc.world.Shop;

import java.util.function.Consumer;

/**
 * Mutualiteit klevertje: the health-insurance sticker that every patient is supposed to bring and never does.
 * Zombies (escaped patients) drop them. Hand them in for euros: right-click a receptionist with them, or use the Facturation department.
 */
public class KlevertjeItem extends Item {
    public KlevertjeItem(Properties props) { super(props); }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.literal("Right-click your hospital's receptionist with these: " + Wallet.format(Shop.KLEVERTJES.euros()) + " each").withStyle(ChatFormatting.GOLD));
        out.accept(Component.literal("Facturation department takes them too").withStyle(ChatFormatting.GRAY));
        out.accept(Component.literal("Huisartsen and specialists add their ereloonsupplement").withStyle(ChatFormatting.GRAY));
        out.accept(Component.literal("Only worth something once you bring it home: lost if you die").withStyle(ChatFormatting.RED));
        out.accept(Component.literal("\"Ah nee, die liggen nog thuis in de schuif.\"").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }
}
