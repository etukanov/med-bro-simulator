package nl.hospimc.item;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** What the weapons below tier 5 remember between hits: streaks, exam answers, launches, heartbeats and stitches. */
final class Tricks {
    private Tricks() {}

    /** Hits in a row with one weapon; target is null when any target counts. */
    private record Streak(MedicalWeapon weapon, UUID target, int hits, long last) {}
    /** Two enemies stitched together by a Suture Needle. */
    private record Tie(ServerLevel level, UUID a, UUID b, long until) {}

    private static final int LAUNCH_RECHARGE = 60, TIE_TICKS = 100;
    private static final double TIE_RANGE = 8;
    private static final float TIE_SHARE = 0.3f;

    private static final Map<UUID, Streak> STREAKS = new HashMap<>();
    /** Exam Pencil: hits since the last question. */
    private static final Map<UUID, Integer> QUESTION = new HashMap<>();
    /** Exam Pencil: the answer that the next hit will give. */
    private static final Map<UUID, Character> ANSWER = new HashMap<>();
    /** Reflex Hammer: when each target can be launched again. */
    private static final Map<UUID, Long> LAUNCH_READY = new HashMap<>();
    /** Stethoscope: per player, the glowing targets already listened to and until when that counts. */
    private static final Map<UUID, Map<UUID, Long>> HEARD = new HashMap<>();
    private static final Map<UUID, Long> NIGHT_SHIFT = new HashMap<>();
    private static final Map<UUID, Tie> TIES = new HashMap<>();

    static void init() {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, taken, blocked) -> {
            if (!blocked && taken > 0 && !ClassKit.isBonusHit() && source.getEntity() instanceof ServerPlayer p && source.getDirectEntity() == p
                    && source.is(DamageTypes.PLAYER_ATTACK) && p.getMainHandItem().getItem() instanceof Weapons.SutureNeedle w && w.canUse(p)) shareDamage(p, victim, taken);
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % 5 == 0 && !TIES.isEmpty()) TIES.values().removeIf(t -> !drawTie(t));
            if (server.getTickCount() % 1200 == 0) LAUNCH_READY.values().removeIf(t -> t < server.overworld().getGameTime());
        });
    }

    static void clear() {
        STREAKS.clear(); QUESTION.clear(); ANSWER.clear(); LAUNCH_READY.clear(); HEARD.clear(); NIGHT_SHIFT.clear(); TIES.clear();
    }

    /** Monsters, players and whatever is attacking you: area tricks shouldn't slap the villagers standing next to your target. */
    static boolean hostile(ServerPlayer p, LivingEntity e) {
        return e instanceof Enemy || e instanceof Player || (e instanceof Mob m && m.getTarget() == p);
    }

    // ── Streaks ─────────────────────────────────────────────────────────
    /** Charged hits in a row so far with this weapon on this target (null: any target), at most window ticks apart. */
    static int streak(ServerPlayer p, MedicalWeapon weapon, LivingEntity target, int window) {
        Streak s = STREAKS.get(p.getUUID());
        boolean same = s != null && s.weapon == weapon && (target == null || target.getUUID().equals(s.target)) && p.level().getGameTime() - s.last <= window;
        return same ? s.hits : 0;
    }

    /** Counts a hit and returns the new length of the streak. */
    static int addHit(ServerPlayer p, MedicalWeapon weapon, LivingEntity target, int window) {
        int hits = streak(p, weapon, target, window) + 1;
        STREAKS.put(p.getUUID(), new Streak(weapon, target == null ? null : target.getUUID(), hits, p.level().getGameTime()));
        return hits;
    }

    static void resetStreak(ServerPlayer p) { STREAKS.remove(p.getUUID()); }

    // ── Exam Pencil ─────────────────────────────────────────────────────
    /** The answer ('A' to 'D') that the next charged hit gives, or 0 if it isn't a question. */
    static char answer(ServerPlayer p) { return ANSWER.getOrDefault(p.getUUID(), (char) 0); }

    /** Every 4th charged hit is a question; the answer is drawn one hit ahead, because double damage has to be known before the hit. */
    static void nextQuestion(ServerPlayer p) {
        int n = (QUESTION.getOrDefault(p.getUUID(), 0) + 1) % 4;
        QUESTION.put(p.getUUID(), n);
        if (n == 3) ANSWER.put(p.getUUID(), (char) ('A' + p.getRandom().nextInt(4)));
        else ANSWER.remove(p.getUUID());
    }

    // ── Reflex Hammer ───────────────────────────────────────────────────
    /** Kicks the target about five blocks up, less with knockback resistance. False if it isn't standing on something or was launched just now. */
    static boolean launch(ServerLevel level, LivingEntity target) {
        long now = level.getGameTime();
        double up = 1.0 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
        if (up < 0.15 || !target.onGround() || now < LAUNCH_READY.getOrDefault(target.getUUID(), 0L)) return false;
        LAUNCH_READY.put(target.getUUID(), now + LAUNCH_RECHARGE);
        Vec3 v = target.getDeltaMovement();
        target.setDeltaMovement(v.x * 0.3, up, v.z * 0.3);
        target.needsSync = true;
        level.sendParticles(ParticleTypes.POOF, target.getX(), target.getY(), target.getZ(), 10, 0.3, 0.1, 0.3, 0.05);
        level.playSound(null, target.blockPosition(), SoundEvents.SLIME_JUMP, SoundSource.PLAYERS, 1f, 1.4f);
        if (target instanceof ServerPlayer tp) tp.sendOverlayMessage(Component.literal("🔨 Reflexes: very lively.").withStyle(ChatFormatting.DARK_PURPLE));
        return true;
    }

    // ── Stethoscope ─────────────────────────────────────────────────────
    /** True if the target glows and this player hasn't had the critical hit for that glow yet. */
    static boolean unheard(ServerPlayer p, LivingEntity target) {
        if (!target.hasEffect(MobEffects.GLOWING)) return false;
        Long until = HEARD.getOrDefault(p.getUUID(), Map.of()).get(target.getUUID());
        return until == null || until < p.level().getGameTime();
    }

    static void heard(ServerPlayer p, LivingEntity target) {
        long now = p.level().getGameTime();
        var glow = target.getEffect(MobEffects.GLOWING);
        // At least 10s, so a glow that is refreshed all the time (Radiology, an ear doctor) can't make every hit a critical one.
        int left = glow == null || glow.isInfiniteDuration() ? 200 : Math.max(200, glow.getDuration());
        Map<UUID, Long> m = HEARD.computeIfAbsent(p.getUUID(), k -> new HashMap<>());
        m.values().removeIf(t -> t < now);
        m.put(target.getUUID(), now + left);
    }

    // ── DECT ────────────────────────────────────────────────────────────
    static void startNightShift(ServerPlayer p, int ticks) { NIGHT_SHIFT.put(p.getUUID(), p.level().getGameTime() + ticks); }

    static boolean onNightShift(ServerPlayer p) { return NIGHT_SHIFT.getOrDefault(p.getUUID(), 0L) > p.level().getGameTime(); }

    // ── Suture Needle ───────────────────────────────────────────────────
    /** Ties the enemy the player looks at to the nearest other enemy. */
    static boolean tie(ServerLevel level, ServerPlayer p) {
        LivingEntity a = Weapons.lookTarget(p, TIE_RANGE);
        LivingEntity b = a == null ? null : Weapons.enemiesNear(level, p, TIE_RANGE * 2).stream()
                .filter(e -> e != a && hostile(p, e) && e.distanceToSqr(a) <= TIE_RANGE * TIE_RANGE)
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(a))).orElse(null);
        if (b == null) {
            p.sendOverlayMessage(Component.literal(a == null ? "Look at an enemy to stitch (sneak to stitch yourself)."
                    : "You need two enemies close together to stitch (sneak to stitch yourself).").withStyle(ChatFormatting.GRAY));
            return false;
        }
        Tie t = new Tie(level, a.getUUID(), b.getUUID(), level.getGameTime() + TIE_TICKS);
        TIES.put(p.getUUID(), t);
        for (LivingEntity e : new LivingEntity[]{a, b}) {
            e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, TIE_TICKS, 1), p);
            if (e instanceof ServerPlayer tp) tp.sendOverlayMessage(Component.literal("🪡 You've been stitched to " + (e == a ? b : a).getPlainTextName() + ".").withStyle(ChatFormatting.DARK_PURPLE));
        }
        drawTie(t);
        level.playSound(null, a.blockPosition(), SoundEvents.LEAD_TIED, SoundSource.PLAYERS, 1f, 1.2f);
        p.sendOverlayMessage(Component.literal("🪡 Stitched together. Till death do them part.").withStyle(ChatFormatting.GREEN));
        return true;
    }

    /** Draws the thread. False once the tie is over: time's up, one of them is gone, or they are too far apart. */
    private static boolean drawTie(Tie t) {
        if (t.level.getGameTime() > t.until || !(t.level.getEntity(t.a) instanceof LivingEntity a) || !(t.level.getEntity(t.b) instanceof LivingEntity b)
                || !a.isAlive() || !b.isAlive() || a.distanceToSqr(b) > 4 * TIE_RANGE * TIE_RANGE) return false;
        Vec3 from = a.position().add(0, a.getBbHeight() * 0.6, 0), to = b.position().add(0, b.getBbHeight() * 0.6, 0);
        int steps = Math.max(2, (int) (from.distanceTo(to) * 3));
        for (int i = 0; i <= steps; i++) {
            Vec3 v = from.lerp(to, i / (double) steps);
            t.level.sendParticles(ParticleTypes.END_ROD, v.x, v.y, v.z, 1, 0, 0, 0, 0);
        }
        return true;
    }

    /** Part of a needle hit on one of a tied pair also goes to the other, past its armor (the first one's already took its share). */
    private static void shareDamage(ServerPlayer p, LivingEntity victim, float taken) {
        Tie t = TIES.get(p.getUUID());
        if (t == null || t.level != victim.level() || t.level.getGameTime() > t.until) return;
        UUID other = victim.getUUID().equals(t.a) ? t.b : victim.getUUID().equals(t.b) ? t.a : null;
        if (other == null || !(t.level.getEntity(other) instanceof LivingEntity o) || !o.isAlive() || !ClassKit.mayHurt(p, o)) return;
        o.damageCooldownTime = 0;
        o.hurtServer(t.level, new DamageSource(t.level.damageSources().magic().typeHolder(), null, p), taken * TIE_SHARE);
    }
}
