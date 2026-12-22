package nl.hospimc.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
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
    /** One big hit when a player throws it. */
    public static final float DAMAGE = 12f;
    /** Call bosses throw one every 3 seconds, so theirs hit less hard and only the target. */
    public static final float BOSS_DAMAGE = 8f;
    /** Blocks around the target in which other enemies get the information overload too (not the damage). */
    public static final double OVERLOAD_RADIUS = 3;
    /** 8s: about 1.5 damage per second, far below the Legendary class weapons, because you throw it on top of your own weapon. */
    private static final int COOLDOWN = 160;

    public DeBoronItem(Properties props) {
        super(props);
    }

    /** Information overload: nausea 5s, Slowness II 2s, Weakness 3s. */
    public static void overload(LivingEntity target) {
        target.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 100, 0));
        target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1));
        target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0));
    }

    /** A player's throw also overloads every other enemy close to the one it hit. */
    public static void overloadAround(ServerLevel level, ServerPlayer thrower, LivingEntity hit) {
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, hit.getBoundingBox().inflate(OVERLOAD_RADIUS),
                e -> e != hit && e.isAlive() && ClassKit.mayHurt(thrower, e) && !(e instanceof Player p && (p.isSpectator() || p.isCreative())))) {
            overload(e);
            if (e instanceof ServerPlayer sp) sp.sendOverlayMessage(Component.literal("📕 1,300 pages landed next to you. Information overload!").withStyle(ChatFormatting.DARK_RED));
        }
        level.sendParticles(ParticleTypes.ENCHANT, hit.getX(), hit.getY() + 1, hit.getZ(), 60, OVERLOAD_RADIUS / 2, 0.6, OVERLOAD_RADIUS / 2, 0.2);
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
        out.accept(Component.literal("Right-click: throw it (12 damage + information overload within 3 blocks: nausea, slowness, weakness)").withStyle(ChatFormatting.GRAY));
        out.accept(Component.literal("Stays in your inventory: you know it by heart by now (8s cooldown)").withStyle(ChatFormatting.AQUA));
    }
}
