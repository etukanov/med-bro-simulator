package nl.hospimc.client.map;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import nl.hospimc.map.MapMarkers;

/**
 * The minimap in the top-left corner: north is up, the player in the middle, discovered hospitals and calls on top.
 * Markers outside the map are pinned to its edge, so you can always see which way your call is.
 */
final class MinimapHud implements HudElement {
    static final int SIZE = 96, MARGIN = 4, PAD = 8;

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
        int cells = SIZE + 2 * PAD;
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

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        int zoom = MapState.minimapZoom();
        if (zoom == 0 || p == null || mc.level == null) return;
        String dim = mc.level.dimension().identifier().toString();
        int x0 = MARGIN, y0 = MARGIN, x1 = x0 + SIZE, y1 = y0 + SIZE;
        int cx = x0 + SIZE / 2, cy = y0 + SIZE / 2;
        long time = mc.level.getGameTime();

        g.fill(x0 - 2, y0 - 2, x1 + 2, y1 + 2, MapDraw.BLACK);
        g.fill(x0 - 1, y0 - 1, x1 + 1, y1 + 1, 0xFF6B5638);
        g.fill(x0, y0, x1, y1, MapDraw.BACKGROUND);
        g.enableScissor(x0, y0, x1, y1);
        if (colors != null && sampleZoom == zoom && sampleDim.equals(dim)) {
            // keep the terrain where it belongs while the player walks between refreshes
            int ox = (int) Math.round((sampleX - p.getX()) / zoom), oz = (int) Math.round((sampleZ - p.getZ()) / zoom);
            MapDraw.terrain(g, colors, sampleCells, sampleCells, cx - sampleCells / 2 + ox, cy - sampleCells / 2 + oz);
        }
        // zones first, icons on top
        for (MapMarkers.Marker m : MapState.markers) {
            if (!m.dim().equals(dim) || m.radius() <= 0 || m.kind() == MapMarkers.Kind.COLLEAGUE) continue;
            int sx = cx + (int) Math.round((m.x() + 0.5 - p.getX()) / zoom), sy = cy + (int) Math.round((m.z() + 0.5 - p.getZ()) / zoom);
            int r = m.radius() / zoom;
            boolean call = m.kind() == MapMarkers.Kind.OWN_CALL || m.kind() == MapMarkers.Kind.OTHER_CALL;
            if (call) MapDraw.disc(g, sx, sy, r, 0x30000000 | m.color(), x0, y0, x1, y1);
            MapDraw.ring(g, sx, sy, r, (call ? 0xC0000000 : 0x90000000) | m.color(), x0, y0, x1, y1);
        }
        g.disableScissor();
        MapMarkers.Marker nearestCall = null;
        double nearestCallDist = Double.MAX_VALUE;
        for (MapMarkers.Marker m : MapState.markers) {
            if (!m.dim().equals(dim)) continue;
            double dx = m.x() + 0.5 - p.getX(), dz = m.z() + 0.5 - p.getZ();
            if (m.kind() == MapMarkers.Kind.OWN_CALL && dx * dx + dz * dz < nearestCallDist) {
                nearestCall = m;
                nearestCallDist = dx * dx + dz * dz;
            }
            double sx = dx / zoom, sy = dz / zoom;
            int inset = 4;
            double half = SIZE / 2.0 - inset;
            boolean off = Math.abs(sx) > half || Math.abs(sy) > half;
            if (off) {
                if (m.kind() == MapMarkers.Kind.COLLEAGUE) continue;
                double f = half / Math.max(Math.abs(sx), Math.abs(sy));
                sx *= f;
                sy *= f;
            }
            MapDraw.icon(g, m, cx + (int) Math.round(sx), cy + (int) Math.round(sy), off, time);
        }
        MapDraw.player(g, cx, cy, p.getYRot());
        g.centeredText(mc.font, "N", cx, y0 + 2, 0xFFFFFFFF);

        // a line or two below: where you are and where your call is
        int ty = y1 + 4;
        g.text(mc.font, "X " + p.getBlockX() + "  Z " + p.getBlockZ(), x0, ty, 0xFFE6DCCB, true);
        if (nearestCall != null) {
            String d = MapDraw.distance(nearestCall.x() + 0.5 - p.getX(), nearestCall.z() + 0.5 - p.getZ());
            g.text(mc.font, "Call: " + d, x0, ty + 10, 0xFF000000 | nearestCall.color(), true);
        } else {
            for (MapMarkers.Marker m : MapState.markers) {
                if (m.kind() == MapMarkers.Kind.OWN_CALL) {
                    g.text(mc.font, "Call: in another dimension", x0, ty + 10, 0xFF000000 | m.color(), true);
                    break;
                }
            }
        }
    }
}
