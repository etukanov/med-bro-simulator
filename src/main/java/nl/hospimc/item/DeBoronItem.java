package nl.hospimc.item;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.Consumer;

/**
 * "Boron & Boulpaep": a doorstop of a physiology textbook and a very rare (Epic) throwable.
 * Not craftable or for sale: it only drops (rarely) from hostile mobs, good chests and supply crates.
 * Thrown as a tagged snowball-type projectile that shows this item; the hit is handled in PvpRules.
 * Wherever it lands, the book drops back on the floor so you can go and pick it up again.
 */
public class DeBoronItem extends Item {
    public static final String TAG = "hospimc_boron";
    /** Damage per hit: strong, but below every Legendary weapon (MRI Magnet 9, Amputation Saw 14). */
    public static final float DAMAGE = 8f;
    private static final int COOLDOWN = 40;

    /** Books in flight; when one lands (hit or not) the book is dropped where it stopped. */
    private static final List<Snowball> IN_FLIGHT = new ArrayList<>();

    public DeBoronItem(Properties props) {
        super(props);
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (Iterator<Snowball> it = IN_FLIGHT.iterator(); it.hasNext(); ) {
                Snowball book = it.next();
                if (!book.isRemoved()) continue;
                it.remove();
                Entity.RemovalReason why = book.getRemovalReason();
                if (why == null || !why.shouldDestroy() || !(book.level() instanceof ServerLevel sl)) continue;
                ItemEntity dropped = new ItemEntity(sl, book.getX(), book.getY() + 0.2, book.getZ(), book.getItem().copyWithCount(1));
                dropped.setDefaultPickUpDelay();
                sl.addFreshEntity(dropped);
                sl.playSound(null, book.getX(), book.getY(), book.getZ(), SoundEvents.BOOK_PUT, SoundSource.PLAYERS, 1f, 0.6f);
            }
        });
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
            IN_FLIGHT.add(book);
        }
        player.getCooldowns().addCooldown(stack, COOLDOWN);
        stack.consume(1, player);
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
        out.accept(Component.literal("Lands on the floor after the throw: go pick it up (2s)").withStyle(ChatFormatting.AQUA));
    }
}
