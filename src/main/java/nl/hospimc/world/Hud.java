package nl.hospimc.world;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import nl.hospimc.career.Career;
import nl.hospimc.career.CareerData;
import nl.hospimc.career.Rank;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Rank HUD: a bar at the top of the screen with your class, banked XP, euro wallet and the next exam.
 * Drawn with a per-player boss bar, so it works without any client-side code. Toggle with /medbro hud.
 */
public final class Hud {
    private static final Map<UUID, ServerBossEvent> BARS = new HashMap<>();
    private static final Set<UUID> HIDDEN = new HashSet<>();

    private Hud() {}

    public static boolean toggle(ServerPlayer p) {
        boolean on = Prefs.toggle(p, Prefs.HUD_OFF);
        if (on) HIDDEN.remove(p.getUUID()); else { HIDDEN.add(p.getUUID()); remove(p); }
        return on;
    }

    /** Server stopped: forget everything that belonged to that world. */
    public static void clear() { BARS.values().forEach(ServerBossEvent::removeAllPlayers); BARS.clear(); HIDDEN.clear(); }

    public static void remove(ServerPlayer p) {
        ServerBossEvent bar = BARS.remove(p.getUUID());
        if (bar != null) bar.removeAllPlayers();
    }

    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % 20 != 0) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (HIDDEN.contains(p.getUUID()) || Prefs.off(p, Prefs.HUD_OFF)) continue;
            CareerData d = Career.get(p);
            Rank rank = d.rank();
            Rank next = rank.next().stream().min((a, b) -> Integer.compare(a.xpRequired, b.xpRequired)).orElse(null);
            String text;
            float progress;
            if (next == null) {
                text = rank.displayName + " — " + d.xp() + " XP — " + nl.hospimc.career.Wallet.format(d.euros()) + " — fully trained";
                progress = 1f;
            } else {
                int from = rank.xpRequired;
                progress = Math.max(0f, Math.min(1f, (d.xp() - from) / (float) Math.max(1, next.xpRequired - from)));
                // Kept short: the bar has to fit between the minimap and the edge of a small screen.
                String nextName = rank.next().size() > 1 && next.tier == 5 ? "specialist" : rank.next().size() > 1 ? String.join(" / ", rank.next().stream().map(r -> r.displayName).toList()) : next.displayName;
                text = rank.displayName + " — " + d.xp() + "/" + next.xpRequired + " XP — " + nl.hospimc.career.Wallet.format(d.euros()) + " — next: " + nextName
                        + (d.xp() >= next.xpRequired ? " (ready!)" : "");
            }
            ServerBossEvent bar = BARS.computeIfAbsent(p.getUUID(), id -> new ServerBossEvent(UUID.randomUUID(),
                    Component.empty(), BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.NOTCHED_10));
            bar.setName(Component.literal(text).withStyle(rank.color));
            bar.setColor(colorFor(rank));
            bar.setProgress(progress);
            if (!bar.getPlayers().contains(p)) {
                bar.removeAllPlayers();
                bar.addPlayer(p);
            }
        }
        BARS.entrySet().removeIf(e -> {
            if (server.getPlayerList().getPlayer(e.getKey()) == null) { e.getValue().removeAllPlayers(); return true; }
            return false;
        });
    }

    private static BossEvent.BossBarColor colorFor(Rank r) {
        return switch (r.tier) {
            case 0 -> BossEvent.BossBarColor.WHITE;
            case 1, 2 -> BossEvent.BossBarColor.YELLOW;
            case 3 -> BossEvent.BossBarColor.GREEN;
            case 4 -> BossEvent.BossBarColor.BLUE;
            default -> BossEvent.BossBarColor.PURPLE;
        };
    }
}
