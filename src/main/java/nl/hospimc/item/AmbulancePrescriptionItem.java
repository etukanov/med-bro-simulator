package nl.hospimc.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import nl.hospimc.world.Ambulance;

import java.util.function.Consumer;

/** "Voorschrift liggend vervoer": right-click, wait for the ambulance, get driven back to your hospital. */
public class AmbulancePrescriptionItem extends Item {
    public AmbulancePrescriptionItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer sp) Ambulance.start(sp);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.literal("Non-urgent patient transport, signed by a huisarts. Probably.").withStyle(ChatFormatting.ITALIC, ChatFormatting.DARK_GRAY));
        out.accept(Component.literal("Right-click: call an ambulance back to your hospital").withStyle(ChatFormatting.GRAY));
        out.accept(Component.literal("Stand still for " + (Ambulance.CHANNEL_TICKS / 20) + "s; taking damage cancels it").withStyle(ChatFormatting.GRAY));
        out.accept(Component.literal("Not on calls, not with unfiled call loot, overworld only").withStyle(ChatFormatting.GRAY));
        out.accept(Component.literal("One ride per " + (Ambulance.COOLDOWN_TICKS / 1200) + " minutes (mutualiteit rules)").withStyle(ChatFormatting.GRAY));
    }
}
