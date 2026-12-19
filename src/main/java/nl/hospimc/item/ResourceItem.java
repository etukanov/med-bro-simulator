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

import java.util.function.Consumer;

/**
 * A resource found in the world. Bank it at your reception desk for career XP.
 * Some resources can also be used directly (right-click), which spends them instead.
 */
public class ResourceItem extends Item {
    public final int xpValue;
    private final Consumer<ServerPlayer> useEffect;
    private final int useCooldown;
    private final String useText;

    public ResourceItem(Properties props, int xpValue) {
        this(props, xpValue, null, 0, null);
    }

    public ResourceItem(Properties props, int xpValue, Consumer<ServerPlayer> useEffect, int useCooldown, String useText) {
        super(props);
        this.xpValue = xpValue;
        this.useEffect = useEffect;
        this.useCooldown = useCooldown;
        this.useText = useText;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (useEffect == null) return InteractionResult.PASS;
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp) {
            useEffect.accept(sp);
            if (!sp.isCreative()) stack.shrink(1);
            if (useCooldown > 0) sp.getCooldowns().addCooldown(stack, useCooldown);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        if (xpValue > 0) out.accept(Component.literal("Study at a Study Desk: +" + xpValue + " XP").withStyle(ChatFormatting.GREEN));
        if (useText != null) out.accept(Component.literal("Right-click: " + useText).withStyle(ChatFormatting.GRAY));
    }
}
