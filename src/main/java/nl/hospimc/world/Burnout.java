package nl.hospimc.world;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/** The ANIOS DECT's after-effect: when the night shift ends, the burn-out hits. */
public final class Burnout {
    private static final Map<UUID, Long> PENDING = new HashMap<>();

    public static void clear() { PENDING.clear(); }

    private Burnout() {}

    public static void schedule(ServerPlayer p, int delayTicks) {
        PENDING.put(p.getUUID(), p.level().getGameTime() + delayTicks);
    }

    public static void tick(MinecraftServer server) {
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
            p.sendOverlayMessage(Component.literal("😵 Burnout... take a breather.").withStyle(ChatFormatting.DARK_PURPLE));
        }
    }
}
