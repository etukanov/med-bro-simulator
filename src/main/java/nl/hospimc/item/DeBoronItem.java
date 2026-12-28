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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import nl.hospimc.helper.PatientEntity;
import nl.hospimc.mixin.LivingEntityAccessor;
import nl.hospimc.world.Claims;

import java.util.UUID;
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
    public static final float DAMAGE = 18f;
    /** What a player's throw does to every other enemy close to the one it hit: half. */
    public static final float SPLASH_DAMAGE = 9f;
    /** Call bosses throw one every 3 seconds, so theirs hit less hard and only the target. */
    public static final float BOSS_DAMAGE = 8f;
    /** Blocks around the target in which other enemies get the splash damage and the information overload too. */
    public static final double SPLASH_RADIUS = 3;
    /** 8s: about 2.25 damage per second (1.1 for each enemy next to the target), far below the Legendary class weapons, because you throw it on top of your own weapon. */
    private static final int COOLDOWN = 160;

    private static final GearText TEXT = GearText.of("anyone", "Medical Physiology, 1,300 pages. Nobody returns it to the library.",
            GearText.rightClick(COOLDOWN, "throw it, 18 damage, and 9 to other enemies within 3 blocks. All of them get Nausea for 5s, Slowness II for 2s and Weakness I for 3s"),
            "Never used up: you know it by heart by now");

    public DeBoronItem(Properties props) {
        super(props);
    }

    /** Information overload: nausea 5s, Slowness II 2s, Weakness 3s. */
    public static void overload(LivingEntity target) {
        target.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 100, 0));
        target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1));
        target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0));
    }

    /** A player's throw also hurts and overloads every other enemy close to the one it hit. */
    public static void splash(ServerLevel level, Entity book, ServerPlayer thrower, LivingEntity hit) {
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, hit.getBoundingBox().inflate(SPLASH_RADIUS),
                e -> e != hit && e.isAlive() && mayHit(thrower, e) && !isPatient(e) && !(e instanceof Player p && (p.isSpectator() || p.isCreative())))) {
            hurt(level, book, thrower, e, SPLASH_DAMAGE);
            overload(e);
            if (e instanceof ServerPlayer sp) sp.sendOverlayMessage(Component.literal("📕 1,300 pages landed next to you. Information overload!").withStyle(ChatFormatting.DARK_RED));
        }
        level.sendParticles(ParticleTypes.ENCHANT, hit.getX(), hit.getY() + 1, hit.getZ(), 60, SPLASH_RADIUS / 2, 0.6, SPLASH_RADIUS / 2, 0.2);
    }

    /**
     * Damage of a player's throw. It stands apart from the hurt cooldown: the book always does its full damage, also
     * right after another hit, and the next weapon hit counts as if the book was never there.
     */
    public static void hurt(ServerLevel level, Entity book, ServerPlayer thrower, LivingEntity target, float damage) {
        var last = (LivingEntityAccessor) target;
        int cooldown = target.damageCooldownTime;
        float lastHurt = last.hospimc$lastHurt();
        target.damageCooldownTime = 0;
        target.hurtServer(level, level.damageSources().thrown(book, thrower), damage);
        target.damageCooldownTime = cooldown;
        last.hospimc$setLastHurt(lastHurt);
    }

    /** Not your colleagues, and not the animals you or they tamed. Vanilla doesn't count a horse, or the pet of somebody offline, as a friend. */
    public static boolean mayHit(ServerPlayer thrower, LivingEntity target) {
        if (!ClassKit.mayHurt(thrower, target)) return false;
        if (!(target instanceof OwnableEntity pet) || pet.getOwnerReference() == null) return true;
        UUID owner = pet.getOwnerReference().getUUID();
        return !owner.equals(thrower.getUUID()) && !Claims.colleagues(owner, thrower.getUUID())
                && !(pet.getOwner() instanceof LivingEntity o && o.isAlliedTo(thrower));
    }

    /** Villagers (the hospital staff too), zombie villagers being cured and walk-in patients: the splash leaves them alone. */
    private static boolean isPatient(LivingEntity e) {
        return e instanceof AbstractVillager || e instanceof PatientEntity || e instanceof ZombieVillager z && z.isConverting();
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
        TEXT.append(stack, out);
    }
}
