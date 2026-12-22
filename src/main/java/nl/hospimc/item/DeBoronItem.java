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
 * "Boron & Boulpaep": a doorstop of a physiology textbook and a very rare Legendary throwable.
 * Not craftable or for sale: it only drops (rarely) from hostile mobs, good chests and supply crates.
 * Thrown as a tagged snowball-type projectile that shows this item; the hit is handled in PvpRules.
 * The book never leaves your inventory: only a copy flies, and nothing is left on the floor.
 */
public class DeBoronItem extends Item {
    public static final String TAG = "hospimc_boron";
    /** Damage per hit: strong, but below every Legendary class weapon (MRI Magnet 9, Amputation Saw 14). */
    public static final float DAMAGE = 8f;
    /** 5s. You never have to fetch the book, so this alone keeps it below the Legendary class weapons (and its Slowness from being permanent). */
    private static final int COOLDOWN = 100;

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
        player.getCooldowns().addCooldown(stack, COOLDOWN);
        return InteractionResult.SUCCESS;
    }

    @Override
    public Component getName(ItemStack stack) {
        return GearTier.name(this, super.getName(stack));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(GearTier.of(this).line());
        out.accept(Component.literal("Medical Physiology, 1,300 pages. Heavy. Very rare: nobody returns it to the library.").withStyle(ChatFormatting.ITALIC, ChatFormatting.DARK_GRAY));
        out.accept(Component.literal("Right-click: throw it (8 damage + information overload: nausea, slowness, weakness)").withStyle(ChatFormatting.GRAY));
        out.accept(Component.literal("Stays in your inventory: you know it by heart by now (5s cooldown)").withStyle(ChatFormatting.AQUA));
    }
}
