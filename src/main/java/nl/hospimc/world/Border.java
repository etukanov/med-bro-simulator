package nl.hospimc.world;

import net.minecraft.ChatFormatting;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Shows where a base ends: a particle outline on request, and an action-bar note when you walk in or out of a hospital's area. */
public final class Border {
    private static final Map<UUID, long[]> SHOWING = new HashMap<>();     // player -> {until game time}
    private static final Map<UUID, Optional<UUID>> INSIDE = new HashMap<>(); // player -> owner of the claim they're in

    /** "player hospital" → server tick of the last alert / welcome, so hopping over the border doesn't spam anyone. */
    private static final Map<String, Integer> ALERTED = new HashMap<>(), WELCOMED = new HashMap<>();
    private static final int REPEAT_TICKS = 1200;

    private Border() {}

    /** Draw the outline of owner's base for this player for 30 seconds. */
    public static void show(ServerPlayer p, UUID owner) {
        SHOWING.put(p.getUUID(), new long[]{p.level().getGameTime() + 600, owner.getMostSignificantBits(), owner.getLeastSignificantBits()});
        int r = Claims.radius(owner);
        p.sendSystemMessage(Component.literal("📏 " + Hospital.name(owner) + ": base of " + (2 * r + 1) + "×" + (2 * r + 1)
                + " blocks (radius " + r + "). The border is shown for 30 seconds.").withStyle(ChatFormatting.AQUA));
    }

    public static void tick(MinecraftServer s) {
        if (s.getTickCount() % 10 != 0) return;
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            // entering / leaving a base
            UUID now = Claims.ownerAt(p.level(), p.blockPosition());
            Optional<UUID> before = INSIDE.getOrDefault(p.getUUID(), Optional.empty());
            if (!before.equals(Optional.ofNullable(now))) {
                INSIDE.put(p.getUUID(), Optional.ofNullable(now));
                if (now != null) alert(s, p, now);
                if (Prefs.off(p, Prefs.AREA_MESSAGES_OFF)) {
                    // the player turned these off with /medbro messages
                } else if (now != null) {
                    boolean mine = Claims.isMember(p, now);
                    p.sendOverlayMessage(Component.literal((mine ? "🏥 Home: " : "⚠ Entering ") + Hospital.name(now))
                            .withStyle(mine ? ChatFormatting.GREEN : ChatFormatting.GOLD));
                    String welcome = HospitalSettings.welcome(now);
                    if (!mine && !welcome.isEmpty() && due(WELCOMED, s, p, now))
                        p.sendSystemMessage(Component.literal("🏥 " + Hospital.name(now) + ": ").withStyle(ChatFormatting.GOLD)
                                .append(Component.literal("“" + welcome + "”").withStyle(ChatFormatting.WHITE, ChatFormatting.ITALIC)));
                } else if (before.isPresent()) {
                    p.sendOverlayMessage(Component.literal("Leaving " + Hospital.name(before.get())).withStyle(ChatFormatting.GRAY));
                }
            }
            // particle outline
            long[] show = SHOWING.get(p.getUUID());
            if (show == null) continue;
            if (p.level().getGameTime() > show[0]) { SHOWING.remove(p.getUUID()); continue; }
            UUID owner = new UUID(show[1], show[2]);
            GlobalPos core = Claims.coreOf(owner);
            if (core == null || !core.dimension().equals(p.level().dimension())) continue;
            outline((ServerLevel) p.level(), p, core.pos().getX(), core.pos().getZ(), Claims.radius(owner));
        }
    }

    /** The intruder alert of the hospital settings. A working Radiology already warns everyone itself. */
    private static void alert(MinecraftServer s, ServerPlayer p, UUID hospital) {
        if (p.isCreative() || p.isSpectator() || Claims.isMember(p, hospital)) return;
        if (!HospitalSettings.on(hospital, HospitalSettings.Switch.INTRUDER_ALERT) || Rooms.active(hospital, Rooms.Room.RADIOLOGY)) return;
        if (!due(ALERTED, s, p, hospital)) return;
        HospitalSettings.tellMembers(hospital, Component.literal("🚨 " + p.getPlainTextName() + " just walked into " + Hospital.name(hospital) + " without an appointment!")
                .withStyle(ChatFormatting.RED));
    }

    /** True at most once a minute per player and hospital. */
    private static boolean due(Map<String, Integer> last, MinecraftServer s, ServerPlayer p, UUID hospital) {
        String key = p.getUUID() + " " + hospital;
        Integer t = last.get(key);
        if (t != null && s.getTickCount() - t < REPEAT_TICKS) return false;
        last.put(key, s.getTickCount());
        return true;
    }

    private static void outline(ServerLevel level, ServerPlayer p, int cx, int cz, int r) {
        double y = p.getY() + 0.2;
        double minX = cx - r, maxX = cx + r + 1, minZ = cz - r, maxZ = cz + r + 1;
        for (double t = 0; t <= 2 * r + 1; t += 1) {
            dot(level, p, minX + t, y, minZ); dot(level, p, minX + t, y, maxZ);
            dot(level, p, minX, y, minZ + t); dot(level, p, maxX, y, minZ + t);
        }
    }

    private static void dot(ServerLevel level, ServerPlayer p, double x, double y, double z) {
        double dx = x - p.getX(), dz = z - p.getZ();
        if (dx * dx + dz * dz > 48 * 48) return;
        level.sendParticles(p, ParticleTypes.END_ROD, true, false, x, y, z, 1, 0, 0.6, 0, 0);
        level.sendParticles(p, ParticleTypes.END_ROD, true, false, x, y + 1.5, z, 1, 0, 0.6, 0, 0);
    }

    /** Server stopped: forget everything that belonged to that world. */
    public static void clear() { SHOWING.clear(); INSIDE.clear(); ALERTED.clear(); WELCOMED.clear(); }

    public static void forget(ServerPlayer p) {
        SHOWING.remove(p.getUUID());
        INSIDE.remove(p.getUUID());
    }
}
