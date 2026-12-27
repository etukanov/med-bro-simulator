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
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.AABB;
import nl.hospimc.Config;
import nl.hospimc.career.Career;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Night shift: every in-game night, delirious patients stagger towards occupied bases.
 * At dawn, everyone who fought gets bonus XP (more if they made it through without dying).
 */
public final class NightShift {
    public static final String TAG = "hospimc_shift";
    private static final int WAVE_TICKS = 20 * 60;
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
        if (active && server.getTickCount() % WAVE_TICKS == 0) spawnWave(server);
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

    /** Per hospital: a few new patients for every colleague at home, but never more than maxPatients around the building at once. */
    private static void spawnWave(MinecraftServer server) {
        ServerLevel level = server.overworld();
        Map<UUID, List<ServerPlayer>> home = new HashMap<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            UUID hospital = Claims.hospitalOf(p);
            GlobalPos core = hospital == null ? null : Claims.coreOf(hospital);
            if (core == null || !core.dimension().equals(level.dimension()) || p.level() != level) continue;
            if (p.blockPosition().distSqr(core.pos()) > 64 * 64 || p.isSpectator()) continue;
            home.computeIfAbsent(hospital, h -> new ArrayList<>()).add(p);
        }
        home.forEach((hospital, players) -> spawnWave(level, hospital, players));
    }

    private static void spawnWave(ServerLevel level, UUID hospital, List<ServerPlayer> players) {
        BlockPos core = Claims.coreOf(hospital).pos();
        int r = Claims.radius(hospital);
        // Counted around the desk, not around a player: at a big hospital patients arrive too far from the player to be seen there.
        int around = level.getEntitiesOfClass(Mob.class, new AABB(core).inflate(r + 48), m -> m.entityTags().contains(TAG)).size();
        int room = maxPatients(players.size()) - around;
        for (ServerPlayer p : players) {
            int tier = Career.rank(p).tier;
            for (int i = waveSize(tier); i > 0 && room > 0; i--) {
                BlockPos pos = spot(level, hospital, core, r);
                if (pos == null) continue;
                Zombie z = Spawning.spawn(level, net.minecraft.world.entity.EntityTypes.ZOMBIE, pos, "Delirious Patient", 27 + 8 * tier, TAG);
                if (z == null) continue;
                z.setTarget(p);
                room--;
            }
        }
    }

    /**
     * Where a patient appears: 4 to 14 blocks outside the border. If they respect light and it's all lit there, they
     * come from further away, up to 44 blocks: light decides where they start, it doesn't call off the shift.
     */
    private static BlockPos spot(ServerLevel level, UUID hospital, BlockPos core, int r) {
        int furthest = Config.get().nightShiftRespectsLight ? 34 : 4;
        for (int out = 4; out <= furthest; out += 10) {
            for (int tries = 0; tries < 6; tries++) {
                BlockPos pos = Spawning.surfaceNear(level, core, r + out, r + out + 10);
                if (pos == null) break;
                if (allowed(level, hospital, pos)) return pos;
            }
        }
        return null;
    }

    /** Not inside the border (an annex can reach here). If patients respect light: not in light, and not in a neighbour's hospital either. */
    private static boolean allowed(ServerLevel level, UUID hospital, BlockPos pos) {
        UUID owner = Claims.ownerAt(level, pos);
        if (!Config.get().nightShiftRespectsLight) return !hospital.equals(owner);
        return owner == null && level.getBrightness(LightLayer.BLOCK, pos) == 0;
    }

    /** New patients per wave for one player: 2, from tier 3 on 3. */
    static int waveSize(int tier) { return tier < 3 ? 2 : 3; }

    /** Patients around one hospital at once: 4 for one player at home, 1 more per extra colleague, never over 8. */
    static int maxPatients(int playersHome) { return Math.min(8, 3 + playersHome); }

    /** Called for every death; counts shift kills and shift deaths. */
    public static void onDeath(LivingEntity dead, ServerPlayer killer) {
        if (!active) return;
        if (dead instanceof ServerPlayer p) { DIED.add(p.getUUID()); return; }
        if (killer != null && dead.entityTags().contains(TAG)) KILLS.merge(killer.getUUID(), 1, Integer::sum);
    }
}
