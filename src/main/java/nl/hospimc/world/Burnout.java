package nl.hospimc.world;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import nl.hospimc.Config;
import nl.hospimc.HospiMC;
import nl.hospimc.registry.ModEffects;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Two kinds of burnout:
 * <ul>
 *   <li>The meter (0-100, saved with the player): every call you fight on adds to it. It goes down by itself while you're
 *       not on a call or wachtdienst, and a night's sleep or the PAAZ couch clears it. High enough and you get the
 *       Burnout effect (levels I-III, see {@link nl.hospimc.effect.BurnoutEffect}).</li>
 *   <li>The ANIOS DECT's after-effect: when the night shift ends, a short crash hits.</li>
 * </ul>
 */
public final class Burnout {
    public static final AttachmentType<Float> METER = AttachmentRegistry.create(HospiMC.id("burnout"), b -> b.persistent(Codec.FLOAT).copyOnDeath());
    public static final int MAX = 100;
    /** Meter needed for Burnout I, II and III. */
    private static final int[] STAGES = {45, 70, 90};

    private static final Map<UUID, Long> PENDING = new HashMap<>();

    private Burnout() {}

    public static void init() {
        // A proper sleep in a real bed (the PAAZ couch has its own rules, see Paaz).
        EntitySleepEvents.STOP_SLEEPING.register((entity, pos) -> {
            if (entity instanceof ServerPlayer p && p.getSleepTimer() >= 100 && !Paaz.isCouch(p.level(), pos) && get(p) > 0) {
                set(p, 0);
                p.sendOverlayMessage(Component.literal("😴 Slept like a baby. Burnout gone.").withStyle(ChatFormatting.GREEN));
            }
        });
    }

    public static void clear() { PENDING.clear(); }

    // ── the meter ──

    public static float get(ServerPlayer p) {
        Float v = p.getAttached(METER);
        return v == null ? 0f : v;
    }

    /** Sets the meter and updates the effect right away. */
    public static void set(ServerPlayer p, float value) {
        float v = Math.max(0f, Math.min(MAX, value));
        if (v <= 0f) p.removeAttached(METER); else p.setAttached(METER, v);
        applyEffect(p);
    }

    /** Admin: no burnout, and no DECT crash on its way either. */
    public static void reset(ServerPlayer p) {
        PENDING.remove(p.getUUID());
        set(p, 0);
    }

    /** 0 = fine, 1-3 = Burnout I-III. */
    public static int stage(float meter) {
        int s = 0;
        for (int need : STAGES) if (meter >= need) s++;
        return s;
    }

    /** Called once per call for everyone who shows up in its zone. */
    public static void onCallStarted(ServerPlayer p) {
        if (!Config.get().burnoutEnabled || p.isCreative()) return;
        int before = stage(get(p));
        set(p, get(p) + Config.get().burnoutPerCall);
        int now = stage(get(p));
        if (now >= 3) Advancements.grant(p, "burnout");
        if (now > before) p.sendSystemMessage(Component.literal(switch (now) {
            case 1 -> "🥱 Burnout I: another call already? You're getting slower.";
            case 2 -> "😵 Burnout II: you just called a zombie \"collega\".";
            default -> "💀 Burnout III: you tried to auscultate a tree.";
        } + " Rest between calls, sleep, or lie down on the PAAZ couch.").withStyle(ChatFormatting.DARK_PURPLE));
    }

    /** True while p gets no rest: on a call, or on wachtdienst. */
    private static boolean working(ServerPlayer p) { return Calls.onCall(p) || Rampenplan.isDefending(p) || OnCall.isOnCall(p); }

    /** One line for /medbro and the PAAZ menu. */
    public static String statusText(ServerPlayer p) {
        if (!Config.get().burnoutEnabled) return "switched off on this server";
        float v = get(p);
        int s = stage(v);
        String text = (int) Math.ceil(v) + "/" + MAX + (s > 0 ? " (Burnout " + Rooms.roman(s) + ")" : "");
        if (v <= 0) return text;
        return text + (working(p) ? ", no rest while you're working" : ", going down while you rest");
    }

    private static void applyEffect(ServerPlayer p) {
        int want = Config.get().burnoutEnabled && !p.isCreative() && !p.isSpectator() ? stage(get(p)) : 0;
        MobEffectInstance cur = p.getEffect(ModEffects.BURNOUT);
        int have = cur == null ? 0 : cur.getAmplifier() + 1;
        if (want == have) return;
        if (cur != null) p.removeEffect(ModEffects.BURNOUT);   // a weaker effect can't replace a stronger one
        if (want > 0) p.addEffect(new MobEffectInstance(ModEffects.BURNOUT, MobEffectInstance.INFINITE_DURATION, want - 1, true, false, true));
    }

    private static void tickMeter(MinecraftServer server) {
        if (!Config.get().burnoutEnabled) {   // switched off: wipe what players still had from before
            for (ServerPlayer p : server.getPlayerList().getPlayers()) if (get(p) > 0) set(p, 0);
            return;
        }
        float perSecond = (float) Math.max(0, Config.get().burnoutRecoveryPerMinute) / 60f;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!p.isAlive()) continue;
            float v = get(p);
            if (v > 0 && !working(p)) {
                int before = stage(v);
                set(p, v - perSecond);
                if (before > 0 && stage(get(p)) == 0)
                    p.sendOverlayMessage(Component.literal("😌 You feel human again. Burnout gone.").withStyle(ChatFormatting.GREEN));
            } else applyEffect(p);   // back after milk, a death or a config change
        }
    }

    // ── the DECT crash ──

    public static void schedule(ServerPlayer p, int delayTicks) {
        PENDING.put(p.getUUID(), p.level().getGameTime() + delayTicks);
    }

    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % 20 == 3) tickMeter(server);
        if (PENDING.isEmpty()) return;
        long now = server.overworld().getGameTime();
        Iterator<Map.Entry<UUID, Long>> it = PENDING.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Long> e = it.next();
            if (now < e.getValue()) continue;
            it.remove();
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            if (p == null || !p.isAlive()) continue;
            p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200, 1));
            p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 200, 0));
            p.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, 200, 1));
            p.sendOverlayMessage(Component.literal("😵 Night shift crash... take a breather.").withStyle(ChatFormatting.DARK_PURPLE));
        }
    }
}
