package nl.hospimc.item;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import nl.hospimc.Config;
import nl.hospimc.registry.ModEffects;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The mechanics behind the five final classes, shared by their weapons:
 * <ul>
 *   <li>Chirurg: surgical crits and stacking bleeding</li>
 *   <li>Anesthesist: heavy (fully charged) hits that slow and weaken</li>
 *   <li>Internist: life-steal</li>
 *   <li>Radioloog: piercing X-ray beams and fluoroscopy (enemies glow through walls)</li>
 *   <li>Huisarts: melee/ranged stance on the weapon, ranged darts</li>
 * </ul>
 */
public final class ClassKit {
    private ClassKit() {}

    /** Attack charge (0-1) of each player's last melee swing, read before vanilla resets it. */
    private static final Map<UUID, Float> LAST_CHARGE = new HashMap<>();
    /** Game time when each radioloog may use fluoroscopy again. */
    private static final Map<UUID, Long> SCAN_READY = new HashMap<>();
    /** Cell saver: the health a surgeon in the full set gets back for a hit on a bleeding monster, and the ticks until it works again. */
    private static final float CELL_SAVER_HEAL = 3f;
    private static final int CELL_SAVER_TICKS = 16;
    private static final Map<UUID, Long> CELL_SAVER_READY = new HashMap<>();
    private static final ThreadLocal<Boolean> BONUS_HIT = ThreadLocal.withInitial(() -> false);
    private static final ThreadLocal<Boolean> SWEEP_HIT = ThreadLocal.withInitial(() -> false);

    /** Damage factor of the weapon whose ability or throw is being handled right now; null during a plain swing. */
    private static final ThreadLocal<Float> FACTOR = new ThreadLocal<>();
    /** On a thrown weapon: the damage factor it had when it left the hand. */
    private static final String FACTOR_TAG = "hospimc_factor";

    public static final String DART_TAG = "hospimc_dart";
    /** Which weapon threw the dart, for its onDartHit: the item shown in flight can be a pill or a cup of coffee. */
    private static final String DART_WEAPON_TAG = "hospimc_dart_weapon";

    public static void init() {
        // Vanilla ignores right-clicks with an item that is recharging, so the stance switch needs its own way in.
        // The recharge itself keeps running; off cooldown the weapon handles the click as usual.
        UseItemCallback.EVENT.register((player, level, hand) -> {
            ItemStack stack = player.getItemInHand(hand);
            if (!(stack.getItem() instanceof MedicalWeapon weapon) || !weapon.hasStances() || !player.isShiftKeyDown()
                    || player.isSpectator() || !player.getCooldowns().isOnCooldown(stack)) return InteractionResult.PASS;
            if (player instanceof ServerPlayer p) {
                if (!weapon.canUse(p)) {
                    weapon.denyMessage(p);
                    return InteractionResult.FAIL;
                }
                switchStance(p, stack);
            }
            return InteractionResult.SUCCESS;
        });
        AttackEntityCallback.EVENT.register((player, level, hand, target, hit) -> {
            if (!level.isClientSide()) LAST_CHARGE.put(player.getUUID(), player.getAttackStrengthScale(0.5f));
            return InteractionResult.PASS;
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, taken, blocked) -> {
            if (!blocked && taken > 0 && !BONUS_HIT.get() && !SWEEP_HIT.get() && source.getEntity() instanceof ServerPlayer p && source.getDirectEntity() == p
                    && source.is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK) && heavy(p)) nl.hospimc.career.SubSpecialty.onChargedHit(p, victim);
        });
        // A killing blow drops the loot before the weapon's own hit effects run, so a fire weapon lights its victim here: cooked meat.
        ServerLivingEntityEvents.ALLOW_DEATH.register((victim, source, amount) -> {
            if (!BONUS_HIT.get() && !SWEEP_HIT.get() && source.getEntity() instanceof ServerPlayer p && source.getDirectEntity() == p
                    && source.is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK)
                    && p.getMainHandItem().getItem() instanceof MedicalWeapon w && w.fireSeconds() > 0 && w.canUse(p))
                nl.hospimc.world.Exams.ignite(p, victim, w.fireSeconds());
            return true;
        });
        // Huisarts darts: a tagged snowball that shows the weapon; the tag carries the damage.
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> {
            Entity proj = source.getDirectEntity();
            if (proj == null || BONUS_HIT.get() || !(victim.level() instanceof ServerLevel sl)) return true;
            String tag = proj.entityTags().stream().filter(t -> t.startsWith(DART_TAG + ":")).findFirst().orElse(null);
            if (tag == null) return true;
            proj.removeTag(tag);
            if (!(source.getEntity() instanceof ServerPlayer shooter) || !mayHurt(shooter, victim)) return false;
            float dmg = Float.parseFloat(tag.substring(DART_TAG.length() + 1));
            String by = proj.entityTags().stream().filter(t -> t.startsWith(DART_WEAPON_TAG + ":")).findFirst().orElse(null);
            MedicalWeapon weapon = by != null && net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(nl.hospimc.HospiMC.id(by.substring(DART_WEAPON_TAG.length() + 1)))
                    instanceof MedicalWeapon w ? w : null;
            if (weapon != null) weapon.beforeDartHit(sl, shooter, victim);
            with(thrownFactor(proj), () -> { bonusDamage(sl, shooter, victim, dmg); return true; });
            if (weapon != null) weapon.onDartHit(sl, shooter, victim);
            sl.sendParticles(ParticleTypes.CRIT, victim.getX(), victim.getY() + 1, victim.getZ(), 6, 0.2, 0.3, 0.2, 0.1);
            return false;
        });
    }

    /** Server stopped: forget everything that belonged to that world. */
    public static void clear() { LAST_CHARGE.clear(); SCAN_READY.clear(); CELL_SAVER_READY.clear(); }

    /** PvP toggle, teams and somebody else's exam: may this player hurt that entity? */
    public static boolean mayHurt(ServerPlayer p, LivingEntity target) {
        if (target == p || target.isAlliedTo(p) || nl.hospimc.world.Exams.offLimits(p, target)) return false;
        return !(target instanceof Player) || Config.get().pvpEnabled;
    }

    // ── The Lecture Hall's damage course (Bijscholing) ──────────────────
    /** Runs a weapon's ability or the impact of its throw; what it deals counts for that weapon, whatever the player holds by then. */
    public static boolean with(float factor, java.util.function.BooleanSupplier action) {
        Float before = FACTOR.get();
        FACTOR.set(factor);
        try {
            return action.getAsBoolean();
        } finally {
            if (before == null) FACTOR.remove(); else FACTOR.set(before);
        }
    }

    /** Remembers the weapon's damage course on what it throws. */
    static void markThrown(ServerLevel level, Entity projectile, ItemStack weapon) {
        float f = nl.hospimc.world.Bijscholing.damageFactor(level, weapon);
        if (f != 1f) projectile.addTag(FACTOR_TAG + ":" + f);
    }

    public static float thrownFactor(Entity projectile) {
        return projectile.entityTags().stream().filter(t -> t.startsWith(FACTOR_TAG + ":")).findFirst()
                .map(t -> Float.parseFloat(t.substring(FACTOR_TAG.length() + 1))).orElse(1f);
    }

    /** What the damage course does to this hit: the weapon being used or thrown, otherwise the one swung. */
    public static float courseFactor(ServerLevel level, net.minecraft.world.damagesource.DamageSource source) {
        if (!(source.getEntity() instanceof ServerPlayer p)) return 1f;
        Float f = FACTOR.get();
        if (f != null) return f;
        return source.getDirectEntity() == p ? nl.hospimc.world.Bijscholing.damageFactor(level, p.getMainHandItem()) : 1f;
    }

    /** Extra damage on top of a hit, attributed to the player, ignoring the hurt cooldown once. */
    static void bonusDamage(ServerLevel level, ServerPlayer p, LivingEntity target, float amount) {
        BONUS_HIT.set(true);
        try {
            target.damageCooldownTime = 0;   // not invulnerableTime: that one is the respawn protection
            target.hurtServer(level, level.damageSources().playerAttack(p), amount);
        } finally {
            BONUS_HIT.set(false);
        }
    }

    public static boolean isBonusHit() { return BONUS_HIT.get(); }

    /**
     * The Lecture Hall's sweep course, in place of vanilla's sweep: enemies next to the target take {@code share} of the hit.
     * Damage only, no on-hit effects or set bonuses. Unlike vanilla it leaves villagers, staff, pets and farm animals alone.
     */
    public static void sweep(ServerLevel level, ServerPlayer p, Entity target, float damage) {
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, p.getSoundSource(), 1f, 1f);
        Vec3 dir = Vec3.directionFromRotation(0, p.getYRot());
        level.sendParticles(ParticleTypes.SWEEP_ATTACK, p.getX() + dir.x, p.getY(0.5), p.getZ() + dir.z, 0, dir.x, 0, dir.z, 0);
        SWEEP_HIT.set(true);
        try {
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(1.0, 0.25, 1.0),
                    e -> e != target && e.isAlive() && p.distanceToSqr(e) < 9 && hostile(p, e) && mayHurt(p, e))) {
                // Keeps the normal hurt cooldown, so a group of sweeping doctors doesn't add up
                if (e.hurtServer(level, level.damageSources().playerAttack(p), damage))
                    e.knockback(0.4, -dir.x, -dir.z, level.damageSources().playerAttack(p), damage);
            }
        } finally {
            SWEEP_HIT.set(false);
        }
    }

    /** A monster, a player, or a mob that is after this player. */
    static boolean hostile(ServerPlayer p, LivingEntity e) {
        return e instanceof net.minecraft.world.entity.monster.Enemy || e instanceof Player
                || e instanceof net.minecraft.world.entity.Mob m && m.getTarget() == p;
    }

    /** True while {@link #sweep} deals its damage: bonuses for landing a hit don't count for those enemies. */
    public static boolean isSweepHit() { return SWEEP_HIT.get(); }

    // ── Anesthesist ─────────────────────────────────────────────────────
    /** True if the player's last melee swing was (almost) fully charged. */
    static boolean heavy(ServerPlayer p) {
        return LAST_CHARGE.getOrDefault(p.getUUID(), 1f) >= 0.9f;
    }

    static void sedate(ServerLevel level, ServerPlayer p, LivingEntity target, int ticks, int slowAmp, int weakAmp) {
        target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, slowAmp), p);
        target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, weakAmp), p);
        level.sendParticles(ParticleTypes.SNEEZE, target.getX(), target.getY() + target.getBbHeight(), target.getZ(), 6, 0.3, 0.2, 0.3, 0.02);
    }

    // ── Chirurg ─────────────────────────────────────────────────────────
    /**
     * Surgical crit: a jump crit always counts, otherwise a 25% chance (50% with Oftalmologie). Adds {@code bonus} damage.
     * Returns true when it crit.
     */
    static boolean surgicalCrit(ServerLevel level, ServerPlayer p, LivingEntity target, float bonus) {
        boolean jumpCrit = p.fallDistance > 0 && !p.onGround() && !p.isInWater() && !p.onClimbable();
        if (!jumpCrit && p.getRandom().nextFloat() >= nl.hospimc.career.SubSpecialty.precisionChance(p)) return false;
        bonusDamage(level, p, target, bonus);
        level.sendParticles(ParticleTypes.ENCHANTED_HIT, target.getX(), target.getY() + 1, target.getZ(), 14, 0.3, 0.4, 0.3, 0.3);
        level.playSound(null, target.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1f, 1.3f);
        p.sendOverlayMessage(Component.literal("✂ Precision cut! +" + (int) bonus).withStyle(ChatFormatting.RED));
        return true;
    }

    /**
     * The Surgeon set's cell saver washes what a bleeding monster loses and gives it back to the surgeon. Only for charged melee swings,
     * and never from players, so duels don't change. The pause keeps a fast scalpel from healing more than an Internist.
     */
    public static void cellSaver(ServerPlayer p, LivingEntity victim, net.minecraft.world.damagesource.DamageSource source) {
        if (!(victim instanceof net.minecraft.world.entity.monster.Enemy) || !(victim.level() instanceof ServerLevel level) || p.getHealth() >= p.getMaxHealth()) return;
        if (BONUS_HIT.get() || SWEEP_HIT.get() || source.getDirectEntity() != p || !source.is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK)) return;
        if (!heavy(p) || !victim.hasEffect(ModEffects.BLEEDING) || !nl.hospimc.world.ArmorSets.surgeonSet(p)) return;
        long now = level.getServer().getTickCount();
        if (now < CELL_SAVER_READY.getOrDefault(p.getUUID(), 0L)) return;
        CELL_SAVER_READY.put(p.getUUID(), now + CELL_SAVER_TICKS);
        p.heal(CELL_SAVER_HEAL);
        level.sendParticles(ParticleTypes.HEART, p.getX(), p.getY() + 1.9, p.getZ(), 1, 0.2, 0.1, 0.2, 0);
    }

    /** Adds one level of bleeding (up to maxLevel, 1 = Bleeding I) and refreshes it. */
    static void stackBleed(ServerPlayer p, LivingEntity target, int ticks, int maxLevel) {
        var cur = target.getEffect(ModEffects.BLEEDING);
        int amp = cur == null ? 0 : Math.min(maxLevel - 1, cur.getAmplifier() + 1);
        target.addEffect(new MobEffectInstance(ModEffects.BLEEDING, ticks, amp), p);
    }

    // ── Internist ───────────────────────────────────────────────────────
    static void drain(ServerLevel level, ServerPlayer p, LivingEntity from, float heal) {
        p.heal(heal);
        Vec3 a = from.position().add(0, from.getBbHeight() * 0.6, 0), b = p.position().add(0, 1.2, 0);
        for (int i = 0; i <= 6; i++) {
            Vec3 v = a.lerp(b, i / 6.0);
            level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, v.x, v.y, v.z, 1, 0, 0, 0, 0);
        }
    }

    // ── Radioloog ───────────────────────────────────────────────────────
    /**
     * Fires a straight X-ray beam that passes through every enemy in its path (stops at walls).
     * Returns the entities it hit, nearest first.
     */
    static List<LivingEntity> beam(ServerLevel level, ServerPlayer p, double range, float damage, ParticleOptions particle) {
        Vec3 from = p.getEyePosition();
        Vec3 dir = p.getViewVector(1f);
        Vec3 to = from.add(dir.scale(range));
        HitResult wall = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (wall.getType() != HitResult.Type.MISS) to = wall.getLocation();
        final Vec3 end = to;
        List<LivingEntity> hit = level.getEntitiesOfClass(LivingEntity.class, new AABB(from, end).inflate(1),
                        e -> e != p && e.isAlive() && e.getBoundingBox().inflate(0.3).clip(from, end).isPresent());
        for (LivingEntity e : hit) if (nl.hospimc.world.Exams.offLimits(p, e)) nl.hospimc.world.Exams.tellOff(p, e);
        hit.removeIf(e -> !mayHurt(p, e));
        hit.sort(Comparator.comparingDouble(e -> e.distanceToSqr(p)));
        if (nl.hospimc.world.ArmorSets.radioloogSet(p)) damage += 1f;
        for (LivingEntity e : hit) {
            bonusDamage(level, p, e, damage);
            level.sendParticles(ParticleTypes.END_ROD, e.getX(), e.getY() + 1, e.getZ(), 6, 0.2, 0.4, 0.2, 0.05);
        }
        double len = from.distanceTo(end);
        for (double d = 1; d < len; d += 0.6) {
            Vec3 v = from.add(dir.scale(d));
            level.sendParticles(particle, v.x, v.y - 0.2, v.z, 1, 0, 0, 0, 0);
        }
        level.playSound(null, p.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.6f, 2f);
        return hit;
    }

    /** Sneak + right-click with any radioloog weapon: every enemy within 40 blocks glows (visible through walls) for 10s. */
    static boolean fluoroscopy(ServerLevel level, ServerPlayer p) {
        long now = level.getGameTime();
        long ready = SCAN_READY.getOrDefault(p.getUUID(), 0L);
        if (now < ready) {
            p.sendOverlayMessage(Component.literal("Fluoroscopy is warming up: " + ((ready - now) / 20 + 1) + "s").withStyle(ChatFormatting.GRAY));
            return false;
        }
        SCAN_READY.put(p.getUUID(), now + 30 * 20);
        int n = 0;
        for (LivingEntity e : Weapons.enemiesNear(level, p, 40)) {
            if (!(e instanceof net.minecraft.world.entity.monster.Enemy) && !(e instanceof Player)) continue;
            e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 200, 0), p);
            n++;
        }
        level.playSound(null, p.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1f, 1.8f);
        p.sendOverlayMessage(Component.literal("☢ Fluoroscopy: " + n + " enemies light up through the walls (10s)").withStyle(ChatFormatting.DARK_AQUA));
        return true;
    }

    // ── Huisarts ────────────────────────────────────────────────────────
    public static boolean ranged(ItemStack stack) {
        CustomData d = stack.get(DataComponents.CUSTOM_DATA);
        return d != null && d.copyTag().getBooleanOr("hospimc_ranged", false);
    }

    /** Sneak + right-click: flip between melee and ranged stance. The weapon glints while ranged. */
    static void switchStance(ServerPlayer p, ItemStack stack) {
        boolean nowRanged = !ranged(stack);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, t -> t.putBoolean("hospimc_ranged", nowRanged));
        // Always set, so an enchanted weapon doesn't glint in melee stance
        stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, nowRanged);
        p.level().playSound(null, p.blockPosition(), SoundEvents.CROSSBOW_LOADING_END.value(), SoundSource.PLAYERS, 0.8f, 1.4f);
        p.sendOverlayMessage(Component.literal(nowRanged ? "🎯 Ranged stance: right-click to throw" : "⚔ Melee stance")
                .withStyle(nowRanged ? ChatFormatting.AQUA : ChatFormatting.GOLD));
    }

    /**
     * Throws a dart from {@code weapon} that shows {@code look} and deals {@code damage} on impact. {@code look} must be in the
     * item tag minecraft:knocks_back_players_even_with_zero_damage, or vanilla drops the hit when the target is a player.
     */
    static void dart(ServerLevel level, ServerPlayer p, ItemStack weapon, ItemStack look, float damage, float speed) {
        Snowball dart = new Snowball(level, p, look.copyWithCount(1));
        dart.addTag(DART_TAG + ":" + damage);
        dart.addTag(DART_WEAPON_TAG + ":" + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(weapon.getItem()).getPath());
        markThrown(level, dart, weapon);
        dart.shootFromRotation(p, p.getXRot(), p.getYRot(), 0f, speed, 0.5f);
        level.addFreshEntity(dart);
        level.playSound(null, p.blockPosition(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 0.6f, 1.8f);
    }
}
