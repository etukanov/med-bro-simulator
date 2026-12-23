package nl.hospimc.item;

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

/** Hospital badge: everyone's ranged weapon. Thrown like a shuriken, used up on throw. */
public class BadgeItem extends Item {
    public static final String TAG = "hospimc_badge";

    private static final GearText TEXT = GearText.of("anyone", "Opens every door except the one you need.",
            GearText.rightClick(6, "throw it, 3 damage"), "Used up when thrown");

    public BadgeItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 0.5f, 1.8f);
        if (level instanceof ServerLevel sl) {
            Snowball badge = new Snowball(sl, player, stack.copyWithCount(1));
            badge.addTag(TAG);
            badge.shootFromRotation(player, player.getXRot(), player.getYRot(), 0f, 2.0f, 0.8f);
            sl.addFreshEntity(badge);
        }
        player.getCooldowns().addCooldown(stack, 6);
        stack.consume(1, player);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        TEXT.append(stack, out);
    }
}
