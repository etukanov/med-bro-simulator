package nl.hospimc.world;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.zombie.Zombie;
import nl.hospimc.Config;
import nl.hospimc.career.Career;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Night shift: every in-game night, delirious patients stagger towards occupied bases.
 * At dawn, everyone who fought gets bonus XP (more if they made it through without dying).
 */
public final class NightShift {
    public static final String TAG = "hospimc_shift";
    private static boolean active = false;
    private static Boolean wasDark = null;
    private static final Map<UUID, Integer> KILLS = new HashMap<>();
    private static final Set<UUID> DIED = new HashSet<>();

    private NightShift() {}

    public static void clear() { active = false; wasDark = null; KILLS.clear(); DIED.clear(); }

    public static boolean isActive() { return active; }

    public static void tick(MinecraftServer server) {
        ServerLevel level = server.overworld();
        boolean dark = level.isDarkOutside();
        if (wasDark == null) wasDark = dark;
        if (dark && !wasDark && !active && Config.get().nightShiftEnabled) start(server);
        if (!dark && wasDark) end(server);
        wasDark = dark;
        if (active && server.getTickCount() % (20 * 30) == 0) spawnWave(server);
    }

    public static void start(MinecraftServer server) {
        active = true;
        KILLS.clear();
        DIED.clear();
        server.getPlayerList().broadcastSystemMessage(Component.literal("🌙 The night shift begins! Delirious patients are heading for your bases. Hold the line until dawn.")
                .withStyle(ChatFormatting.DARK_PURPLE), false);
        spawnWave(server);
    }

    public static void end(MinecraftServer server) {
        if (!active) return;
        active = false;
        server.getPlayerList().broadcastSystemMessage(Component.literal("☀ The night shift is over.").withStyle(ChatFormatting.GOLD), false);
        for (Map.Entry<UUID, Integer> e : KILLS.entrySet()) {
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            if (p == null) continue;
            int xp = Math.min(80, e.getValue() * 10) + (DIED.contains(p.getUUID()) ? 0 : 30);
            Career.set(p, Career.get(p).addXp(xp));
            p.sendSystemMessage(Component.literal("🌅 Shift report: " + e.getValue() + " patients handled"
                    + (DIED.contains(p.getUUID()) ? "" : ", no deaths") + ". +" + xp + " XP").withStyle(ChatFormatting.GREEN));
        }
        KILLS.clear();
        DIED.clear();
    }

    private static void spawnWave(MinecraftServer server) {
        ServerLevel level = server.overworld();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            UUID hospital = Claims.hospitalOf(p);
            GlobalPos core = hospital == null ? null : Claims.coreOf(hospital);
            if (core == null || !core.dimension().equals(level.dimension()) || p.level() != level) continue;
            if (p.blockPosition().distSqr(core.pos()) > 64 * 64 || p.isSpectator()) continue;
            int existing = level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(48), m -> m.entityTags().contains(TAG)).size();
            int tier = Career.rank(p).tier;
            int r = Claims.radius(hospital);
            for (int i = existing; i < Math.min(8, existing + 2 + tier / 2); i++) {
                BlockPos pos = Spawning.surfaceNear(level, core.pos(), r + 4, r + 14);
                for (int tries = 0; tries < 5 && pos != null && hospital.equals(Claims.ownerAt(level, pos)); tries++)   // not in an annex
                    pos = Spawning.surfaceNear(level, core.pos(), r + 4, r + 14);
                if (pos != null && hospital.equals(Claims.ownerAt(level, pos))) continue;
                if (pos == null) continue;
                Zombie z = Spawning.spawn(level, net.minecraft.world.entity.EntityTypes.ZOMBIE, pos, "Delirious Patient", 20 + 6 * tier, TAG);
                if (z != null) z.setTarget(p);
            }
        }
    }

    /** Called for every death; counts shift kills and shift deaths. */
    public static void onDeath(LivingEntity dead, ServerPlayer killer) {
        if (!active) return;
        if (dead instanceof ServerPlayer p) { DIED.add(p.getUUID()); return; }
        if (killer != null && dead.entityTags().contains(TAG)) KILLS.merge(killer.getUUID(), 1, Integer::sum);
    }
}
