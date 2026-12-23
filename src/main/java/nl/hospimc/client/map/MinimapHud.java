package nl.hospimc.client.map;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import nl.hospimc.client.hud.HudClient;
import nl.hospimc.map.MapMarkers;
import nl.hospimc.mixin.client.BossHealthOverlayAccessor;

import java.util.ArrayList;
import java.util.List;

/**
 * The minimap in an upper corner, with the coordinates above it and the call below it: north is up, the player in the middle, discovered hospitals and calls on top.
 * Markers outside the map are pinned to its edge, so you can always see which way your call is.
 */
final class MinimapHud implements HudElement {
    static final int MARGIN = 4, PAD = 8, LINE = 9;

    private static int[] colors;
    private static int sampleX, sampleZ, sampleZoom, sampleCells;
    private static String sampleDim = "";

    /** Re-reads the terrain around the player. Called from the client tick every few ticks. */
    static void refresh(Minecraft mc) {
        int zoom = MapState.minimapZoom();
        if (zoom == 0 || mc.level == null || mc.player == null) {
            colors = null;
            return;
        }
        int cells = MapState.minimapSize + 2 * PAD;
        int px = mc.player.getBlockX(), pz = mc.player.getBlockZ();
        // snap to the zoom so terrain doesn't shimmer while walking
        px = Math.floorDiv(px, zoom) * zoom;
        pz = Math.floorDiv(pz, zoom) * zoom;
        colors = Terrain.sample(mc.level, px - cells / 2 * zoom, pz - cells / 2 * zoom, zoom, cells, cells, mc.player.getBlockY());
        sampleX = px;
        sampleZ = pz;
        sampleZoom = zoom;
        sampleCells = cells;
        sampleDim = mc.level.dimension().identifier().toString();
    }

    /** Where everything goes: the map square, and the coordinates above it on one line or two. */
    private record Layout(int x0, int y0, int size, int coordsY, List<String> coords, int callW) {}

    /** What vanilla draws at the top of the screen: the boss bars (the rank HUD is one) and, on the right, the effect icons. */
    static List<ScreenRectangle> obstacles(Minecraft mc, int gw, int gh) {
        List<ScreenRectangle> out = new ArrayList<>();
        int y = 12;
        for (LerpingBossEvent e : ((BossHealthOverlayAccessor) mc.gui.hud.getBossOverlay()).hospimc$events().values()) {
            int w = mc.font.width(e.getName());
            out.add(new ScreenRectangle(gw / 2 - w / 2, y - 9, w, 9));
            out.add(new ScreenRectangle(gw / 2 - 91, y, 182, 5));
            y += 19;
            if (y >= gh / 3) break;
        }
        if (!HudClient.hidesVanillaEffects()) {
            int good = 0, bad = 0;
            for (MobEffectInstance e : mc.player.getActiveEffects()) {
                if (!e.showIcon()) continue;
                if (e.getEffect().value().isBeneficial()) good++;
                else bad++;
            }
            if (good > 0) out.add(new ScreenRectangle(gw - 25 * good, 1, 25 * good, 24));
            if (bad > 0) out.add(new ScreenRectangle(gw - 25 * bad, 27, 25 * bad, 24));
        }
        return out;
    }

    /** The first y from the given one down where a box touches none of the obstacles. */
    private static int place(List<ScreenRectangle> obstacles, int x, int y, int w, int h) {
        boolean moved = true;
        while (moved) {
            moved = false;
            for (ScreenRectangle o : obstacles) {
                if (!o.overlaps(new ScreenRectangle(x, y, w, h))) continue;
                y = o.bottom() + 2;
                moved = true;
            }
        }
        return y;
    }

    private static Layout layout(Minecraft mc, int gw, int gh) {
        int size = Math.max(MapState.MIN_SIZE, Math.min(MapState.minimapSize, Math.min(gw / 3, gh / 2))) / 2 * 2;
        boolean right = MapState.minimapRight;
        int x0 = right ? gw - MARGIN - size : MARGIN;
        List<ScreenRectangle> obstacles = obstacles(mc, gw, gh);
        String x = "X " + mc.player.getBlockX(), z = "Z " + mc.player.getBlockZ();
        // one line in the corner; two short ones when the rank HUD is so wide that it would run through it
        List<String> coords = List.of(x + "  " + z);
        int w = mc.font.width(coords.getFirst());
        int coordsY = place(obstacles, right ? gw - MARGIN - w : MARGIN, MARGIN, w, LINE);
        if (coordsY != MARGIN) {
            int w2 = Math.max(mc.font.width(x), mc.font.width(z));
            int y2 = place(obstacles, right ? gw - MARGIN - w2 : MARGIN, MARGIN, w2, 2 * LINE + 1);
            if (y2 < coordsY) {
                coordsY = y2;
                coords = List.of(x, z);
            }
        }
        int top = coordsY + coords.size() * (LINE + 1) + 1;
        int y0 = place(obstacles, x0 - 2, top, size + 4, size + 4) + 2;
        String call = callLine(mc);
        return new Layout(x0, y0, size, coordsY, coords, call == null ? 0 : mc.font.width(call));
    }

    /** The space the minimap takes, everything included; empty when it's off. */
    static ScreenRectangle bounds(Minecraft mc, int gw, int gh) {
        if (MapState.minimapZoom() == 0 || mc.player == null || mc.level == null) return ScreenRectangle.empty();
        Layout l = layout(mc, gw, gh);
        int w = Math.max(l.size + 2, l.callW);
        for (String line : l.coords) w = Math.max(w, mc.font.width(line));
        int bottom = l.y0 + l.size + (l.callW > 0 ? 4 + LINE : 2);
        int x = MapState.minimapRight ? gw - MARGIN - w : MARGIN - 2;
        return new ScreenRectangle(x, l.coordsY, w + 2, bottom - l.coordsY);
    }

    private static MapMarkers.Marker nearestCall(Minecraft mc) {
        MapMarkers.Marker best = null;
        double bestDist = Double.MAX_VALUE;
        String dim = mc.level.dimension().identifier().toString();
        for (MapMarkers.Marker m : MapState.markers) {
            if (m.kind() != MapMarkers.Kind.OWN_CALL) continue;
            // a call in another dimension only counts when there is none here
            double dx = m.x() + 0.5 - mc.player.getX(), dz = m.z() + 0.5 - mc.player.getZ();
            double dist = m.dim().equals(dim) ? dx * dx + dz * dz : Double.MAX_VALUE / 2;
            if (dist < bestDist) {
                best = m;
                bestDist = dist;
            }
        }
        return best;
    }

    /** "Call: 230 m NE", or null when your hospital has no call running or the call tracker already shows it. */
    private static String callLine(Minecraft mc) {
        if (HudClient.showsCall()) return null;
        MapMarkers.Marker m = nearestCall(mc);
        if (m == null) return null;
        if (!m.dim().equals(mc.level.dimension().identifier().toString())) return "Call: in another dimension";
        return "Call: " + MapDraw.distance(m.x() + 0.5 - mc.player.getX(), m.z() + 0.5 - mc.player.getZ());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        int zoom = MapState.minimapZoom();
        if (zoom == 0 || p == null || mc.level == null) return;
        String dim = mc.level.dimension().identifier().toString();
        Layout l = layout(mc, g.guiWidth(), g.guiHeight());
        int size = l.size, x0 = l.x0, y0 = l.y0, x1 = x0 + size, y1 = y0 + size;
        int cx = x0 + size / 2, cy = y0 + size / 2;
        long time = mc.level.getGameTime();

        for (int i = 0; i < l.coords.size(); i++) line(g, mc, l.coords.get(i), l, l.coordsY + i * (LINE + 1), 0xFFE6DCCB);

        MapDraw.Clip clip = new MapDraw.Clip(x0, y0, x1, y1, MapState.minimapRound);
        clip.grow(2).fill(g, MapDraw.BLACK);
        clip.grow(1).fill(g, 0xFF6B5638);
        clip.fill(g, MapDraw.BACKGROUND);
        if (colors != null && sampleZoom == zoom && sampleDim.equals(dim)) {
            // keep the terrain where it belongs while the player walks between refreshes
            int ox = (int) Math.round((sampleX - p.getX()) / zoom), oz = (int) Math.round((sampleZ - p.getZ()) / zoom);
            MapDraw.terrain(g, colors, sampleCells, sampleCells, cx - sampleCells / 2 + ox, cy - sampleCells / 2 + oz, clip);
        }
        // zones first, icons on top
        for (MapMarkers.Marker m : MapState.markers) {
            if (!m.dim().equals(dim) || m.radius() <= 0 || m.kind() == MapMarkers.Kind.COLLEAGUE) continue;
            int sx = cx + (int) Math.round((m.x() + 0.5 - p.getX()) / zoom), sy = cy + (int) Math.round((m.z() + 0.5 - p.getZ()) / zoom);
            int r = m.radius() / zoom;
            boolean call = m.kind() == MapMarkers.Kind.OWN_CALL || m.kind() == MapMarkers.Kind.OTHER_CALL;
            if (call) {
                MapDraw.disc(g, sx, sy, r, 0x30000000 | m.color(), clip);
                MapDraw.ring(g, sx, sy, r, 0xC0000000 | m.color(), clip);
            } else {
                double side = (m.radius() + 0.5) / zoom;
                MapDraw.square(g, (int) Math.round(cx + (m.x() + 0.5 - p.getX()) / zoom - side), (int) Math.round(cy + (m.z() + 0.5 - p.getZ()) / zoom - side), (int) Math.round(cx + (m.x() + 0.5 - p.getX()) / zoom + side) - 1, (int) Math.round(cy + (m.z() + 0.5 - p.getZ()) / zoom + side) - 1, 0x90000000 | m.color(), clip);
            }
        }
        double half = size / 2.0 - 4;
        for (MapMarkers.Marker m : MapState.markers) {
            if (!m.dim().equals(dim) || m.kind() == MapMarkers.Kind.COLLEAGUE) continue;
            double sx = (m.x() + 0.5 - p.getX()) / zoom, sy = (m.z() + 0.5 - p.getZ()) / zoom;
            double reach = reach(sx, sy);
            boolean off = reach > half;
            if (off) {
                sx *= half / reach;
                sy *= half / reach;
            }
            MapDraw.icon(g, m, cx + (int) Math.round(sx), cy + (int) Math.round(sy), off, time);
        }
        for (MapPlayers.Entry o : MapPlayers.list(mc, dim)) {
            double sx = (o.x() - p.getX()) / zoom, sy = (o.z() - p.getZ()) / zoom;
            if (reach(sx, sy) <= half) MapDraw.other(g, o, cx + (int) Math.round(sx), cy + (int) Math.round(sy));
        }
        MapDraw.player(g, cx, cy, p.getYRot());
        g.centeredText(mc.font, "N", cx, y0 + 2, 0xFFFFFFFF);

        String call = callLine(mc);
        if (call != null) line(g, mc, call, l, y1 + 4, 0xFF000000 | nearestCall(mc).color());
    }

    /** How far from the middle a point is, measured the way the map is shaped: a circle or a square. */
    private static double reach(double sx, double sy) {
        return MapState.minimapRound ? Math.hypot(sx, sy) : Math.max(Math.abs(sx), Math.abs(sy));
    }

    /** A line of text on the side of the screen the map is on. */
    private static void line(GuiGraphicsExtractor g, Minecraft mc, String text, Layout l, int y, int color) {
        g.text(mc.font, text, MapState.minimapRight ? g.guiWidth() - MARGIN - mc.font.width(text) : l.x0, y, color, true);
    }
}
