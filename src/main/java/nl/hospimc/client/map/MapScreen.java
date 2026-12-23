package nl.hospimc.client.map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import nl.hospimc.client.settings.HudSettingsScreen;
import nl.hospimc.map.MapMarkers;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The big map (default key M): drag to look around, scroll to zoom, right-click to jump back to yourself.
 * The list on the right shows everything you have discovered in this dimension; click an entry to look at it.
 * It shows all land you have explored ({@link MapMemory}); the rest stays dark, apart from the markers.
 */
public class MapScreen extends Screen {
    private static final int LIST_W = 150, PAD = 8, TITLE_H = 18;
    private double centerX, centerZ;
    private boolean following = true;
    /** Extra terrain around the view, in pixels, so dragging doesn't need a new picture every frame. */
    private static final int MARGIN = 32;
    private final MapTexture terrain = new MapTexture();
    private int sampledCols, sampledRows, sampledZoom, sampledX0, sampledZ0, sampledVersion;
    private long sampledAt;
    private static final int SETTINGS_H = 15;
    private int settingsX, settingsY, settingsW;
    private final List<Hit> hits = new ArrayList<>();

    private record Hit(int x, int y, int w, int h, MapMarkers.Marker marker) {
        boolean contains(double mx, double my) { return mx >= x && my >= y && mx < x + w && my < y + h; }
    }

    public MapScreen() {
        super(Component.literal("Kaart van de zorgregio"));
        LocalPlayer p = Minecraft.getInstance().player;
        if (p != null) {
            centerX = p.getX();
            centerZ = p.getZ();
        }
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void removed() {
        super.removed();
        terrain.close();
        sampledCols = 0;
    }

    private int mapX0() { return PAD; }

    private int mapY0() { return PAD + TITLE_H; }

    private int mapW() { return Math.max(40, width - LIST_W - 3 * PAD); }

    private int mapH() { return Math.max(40, height - TITLE_H - 2 * PAD); }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null) return;
        hits.clear();
        if (following) {
            centerX = p.getX();
            centerZ = p.getZ();
        }
        int zoom = MapState.screenZoom();
        int x0 = mapX0(), y0 = mapY0(), w = mapW(), h = mapH(), x1 = x0 + w, y1 = y0 + h;
        String dim = mc.level.dimension().identifier().toString();
        long time = mc.level.getGameTime();
        int mx = g.mouseX(), my = g.mouseY();

        // terrain: a new picture when the view leaves the current one, or when there is something new to show
        int cols = w + 2 * MARGIN, rows = h + 2 * MARGIN;
        int wantX0 = Math.floorDiv((int) Math.floor(centerX) - cols / 2 * zoom, zoom) * zoom;
        int wantZ0 = Math.floorDiv((int) Math.floor(centerZ) - rows / 2 * zoom, zoom) * zoom;
        long age = time - sampledAt;
        if (sampledZoom != zoom || sampledCols != cols || sampledRows != rows || sampledVersion != MapMemory.version() && (age < 0 || age >= 5)
                || Math.abs(wantX0 - sampledX0) >= MARGIN * zoom || Math.abs(wantZ0 - sampledZ0) >= MARGIN * zoom) {
            terrain.upload(MapMemory.sample(wantX0, wantZ0, zoom, cols, rows), cols, rows);
            sampledCols = cols;
            sampledRows = rows;
            sampledZoom = zoom;
            sampledX0 = wantX0;
            sampledZ0 = wantZ0;
            sampledVersion = MapMemory.version();
            sampledAt = time;
        } else MapMemory.touch(sampledX0, sampledZ0, zoom, cols, rows);

        // frame and title
        g.fill(x0 - 3, PAD - 3, width - PAD + 3, y1 + 3, 0xFF1C1A18);
        g.text(font, getTitle(), x0 + 2, PAD + 3, 0xFFF0C24B, true);
        String zoomText = "1 px = " + zoom + (zoom == 1 ? " block" : " blocks") + "   scroll: zoom   drag: move   right-click: me";
        int hintRight = width - PAD, hintRoom = hintRight - (x0 + 2 + font.width(getTitle()) + 10);
        if (font.width(zoomText) > hintRoom) zoomText = "scroll: zoom   drag: move";   // small windows
        if (font.width(zoomText) <= hintRoom) g.text(font, zoomText, hintRight - font.width(zoomText), PAD + 3, 0xFF9A8E80, false);

        g.fill(x0, y0, x1, y1, MapDraw.BACKGROUND);
        g.enableScissor(x0, y0, x1, y1);
        int tx = x0 + (int) Math.round((sampledX0 - (centerX - w / 2.0 * zoom)) / zoom);
        int tz = y0 + (int) Math.round((sampledZ0 - (centerZ - h / 2.0 * zoom)) / zoom);
        MapDraw.Clip clip = new MapDraw.Clip(x0, y0, x1, y1, false);
        terrain.draw(g, tx, tz);
        g.disableScissor();

        double cxs = x0 + w / 2.0, cys = y0 + h / 2.0;
        // zones
        for (MapMarkers.Marker m : MapState.markers) {
            if (!m.dim().equals(dim) || m.radius() <= 0 || m.kind() == MapMarkers.Kind.COLLEAGUE) continue;
            int sx = (int) Math.round(cxs + (m.x() + 0.5 - centerX) / zoom), sy = (int) Math.round(cys + (m.z() + 0.5 - centerZ) / zoom);
            int r = Math.max(2, m.radius() / zoom);
            boolean call = m.kind() == MapMarkers.Kind.OWN_CALL || m.kind() == MapMarkers.Kind.OTHER_CALL;
            if (call) {
                MapDraw.disc(g, sx, sy, r, 0x30000000 | m.color(), clip);
                MapDraw.ring(g, sx, sy, r, 0xC0000000 | m.color(), clip);
            } else {
                double side = (m.radius() + 0.5) / zoom;
                MapDraw.square(g, (int) Math.round(cxs + (m.x() + 0.5 - centerX) / zoom - side), (int) Math.round(cys + (m.z() + 0.5 - centerZ) / zoom - side), (int) Math.round(cxs + (m.x() + 0.5 - centerX) / zoom + side) - 1, (int) Math.round(cys + (m.z() + 0.5 - centerZ) / zoom + side) - 1, 0x90000000 | m.color(), clip);
            }
        }
        // icons
        MapMarkers.Marker hover = null;
        for (MapMarkers.Marker m : MapState.markers) {
            if (!m.dim().equals(dim) || m.kind() == MapMarkers.Kind.COLLEAGUE) continue;
            int sx = (int) Math.round(cxs + (m.x() + 0.5 - centerX) / zoom), sy = (int) Math.round(cys + (m.z() + 0.5 - centerZ) / zoom);
            if (sx < x0 + 3 || sy < y0 + 3 || sx >= x1 - 3 || sy >= y1 - 3) continue;
            MapDraw.icon(g, m, sx, sy, false, time);
            if (Math.abs(mx - sx) <= 5 && Math.abs(my - sy) <= 5) hover = m;
        }
        for (MapPlayers.Entry o : MapPlayers.list(mc, dim)) {
            int sx = (int) Math.round(cxs + (o.x() - centerX) / zoom), sy = (int) Math.round(cys + (o.z() - centerZ) / zoom);
            if (sx < x0 + 5 || sy < y0 + 5 || sx >= x1 - 5 || sy >= y1 - 5) continue;
            MapDraw.other(g, o, sx, sy);
            if (Math.abs(mx - sx) <= 5 && Math.abs(my - sy) <= 5) hover = o.marker(dim);
        }
        int psx = (int) Math.round(cxs + (p.getX() - centerX) / zoom), psy = (int) Math.round(cys + (p.getZ() - centerZ) / zoom);
        if (psx >= x0 + 4 && psy >= y0 + 4 && psx < x1 - 4 && psy < y1 - 4) MapDraw.player(g, psx, psy, p.getYRot());
        g.centeredText(font, "N", x0 + w / 2, y0 + 3, 0xFFFFFFFF);

        // the coordinates under the mouse
        if (mx >= x0 && my >= y0 && mx < x1 && my < y1) {
            int wx = (int) Math.floor(centerX + (mx - cxs) * zoom), wz = (int) Math.floor(centerZ + (my - cys) * zoom);
            String c = "X " + wx + "  Z " + wz;
            g.text(font, c, x0 + 3, y1 - 11, 0xFFE6DCCB, true);
        }

        // the list on the right
        int lx = x1 + PAD, ly = y0;
        g.fill(lx, y0, width - PAD, y1, 0xFFCFB07C);
        g.text(font, "Discovered here", lx + 5, ly + 5, 0xFF3A2E25, false);
        ly += 18;
        int listEnd = y1 - 20;
        settingsX = lx + 3;
        settingsY = y1 - 18;
        settingsW = width - PAD - lx - 6;
        g.fill(settingsX, settingsY, settingsX + settingsW, settingsY + SETTINGS_H, overSettings(mx, my) ? 0xFF5C4A3C : 0xFF4A3B30);
        g.centeredText(font, "HUD settings", settingsX + settingsW / 2, settingsY + 4, 0xFFF0C24B);
        List<MapMarkers.Marker> list = new ArrayList<>();
        int elsewhere = 0;
        for (MapMarkers.Marker m : MapState.markers) {
            if (m.kind() == MapMarkers.Kind.COLLEAGUE) continue;
            if (m.dim().equals(dim)) list.add(m);
            else elsewhere++;
        }
        list.sort(Comparator.comparingInt((MapMarkers.Marker m) -> m.kind().ordinal() == 2 ? 0 : m.kind().ordinal() == 3 ? 1 : 2)
                .thenComparingDouble(m -> sq(m.x() - p.getX()) + sq(m.z() - p.getZ())));
        if (list.isEmpty()) {
            g.text(font, "Nothing yet. Walk past", lx + 5, ly, 0xFF6B5638, false);
            g.text(font, "hospitals and calls to", lx + 5, ly + 10, 0xFF6B5638, false);
            g.text(font, "put them on your map.", lx + 5, ly + 20, 0xFF6B5638, false);
        }
        for (MapMarkers.Marker m : list) {
            if (ly + 22 > listEnd) break;
            int rowW = width - PAD - lx - 6;
            boolean rowHover = mx >= lx + 3 && my >= ly - 1 && mx < lx + 3 + rowW && my < ly + 21;
            g.fill(lx + 3, ly - 1, lx + 3 + rowW, ly + 21, rowHover ? 0xFF5C4A3C : 0xFF4A3B30);
            MapDraw.icon(g, m, lx + 10, ly + 10, false, time);
            g.text(font, font.plainSubstrByWidth(m.label(), rowW - 22), lx + 20, ly + 1, 0xFFF2F2F2, false);
            g.text(font, MapDraw.distance(m.x() + 0.5 - p.getX(), m.z() + 0.5 - p.getZ()), lx + 20, ly + 11, 0xFF9A8E80, false);
            hits.add(new Hit(lx + 3, ly - 1, rowW, 22, m));
            if (rowHover) hover = m;
            ly += 24;
        }
        if (elsewhere > 0 && ly + 10 <= listEnd) g.text(font, "+" + elsewhere + " in other dimensions", lx + 5, ly + 2, 0xFF6B5638, false);

        if (hover != null) {
            g.setComponentTooltipForNextFrame(font, List.of(Component.literal(hover.label()),
                    Component.literal("X " + hover.x() + ", Z " + hover.z() + " (" + MapDraw.distance(hover.x() + 0.5 - p.getX(), hover.z() + 0.5 - p.getZ()) + ")")
                            .withStyle(net.minecraft.ChatFormatting.GRAY)), mx, my);
        }
    }

    private boolean overSettings(double mx, double my) {
        return mx >= settingsX && my >= settingsY && mx < settingsX + settingsW && my < settingsY + SETTINGS_H;
    }

    private static double sq(double v) { return v * v; }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.isRightMouse()) {
            following = true;
            return true;
        }
        if (event.isLeftMouse()) {
            if (overSettings(event.x(), event.y())) {
                Minecraft.getInstance().gui.setScreen(new HudSettingsScreen(this));
                return true;
            }
            for (Hit hit : hits) {
                if (hit.contains(event.x(), event.y())) {
                    following = false;
                    centerX = hit.marker.x() + 0.5;
                    centerZ = hit.marker.z() + 0.5;
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (event.isLeftMouse() && event.x() < mapX0() + mapW()) {
            following = false;
            int zoom = MapState.screenZoom();
            centerX -= dx * zoom;
            centerZ -= dy * zoom;
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (scrollY == 0) return false;
        int before = MapState.screenZoomIndex;
        MapState.screenZoomIndex = Math.max(0, Math.min(MapState.SCREEN_ZOOMS.length - 1, before + (scrollY > 0 ? -1 : 1)));
        if (before != MapState.screenZoomIndex) MapState.save();
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (MapClient.MAP_KEY != null && MapClient.MAP_KEY.matches(event)) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }
}
