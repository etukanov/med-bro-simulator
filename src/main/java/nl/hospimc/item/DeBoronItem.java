package nl.hospimc.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

/**
 * "de Boron": a doorstop of a physiology textbook, best used as a projectile.
 * Thrown as a tagged snowball-type projectile that shows this item; the hit is handled in PvpRules.
 */
public class DeBoronItem extends Item {
    public static final String TAG = "hospimc_boron";

    public DeBoronItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 0.6f, 0.5f);
        if (level instanceof ServerLevel sl) {
            Snowball book = new Snowball(sl, player, stack.copyWithCount(1));
            book.addTag(TAG);
            book.shootFromRotation(player, player.getXRot(), player.getYRot(), 0f, 1.3f, 1f);
            sl.addFreshEntity(book);
        }
        player.getCooldowns().addCooldown(stack, 15);
        stack.consume(1, player);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.literal("Medical Physiology, 1,300 pages. Heavy.").withStyle(ChatFormatting.ITALIC, ChatFormatting.DARK_GRAY));
        out.accept(Component.literal("Right-click: throw it (5 damage + information overload)").withStyle(ChatFormatting.GRAY));
    }
}
