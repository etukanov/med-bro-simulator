package nl.hospimc.client.map;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import nl.hospimc.map.MapMarkers;

/** Drawing bits shared by the minimap and the full map. Plain fills, except for the big map's terrain ({@link MapTexture}). */
public final class MapDraw {
    static final int BLACK = 0xFF000000, WHITE = 0xFFFFFFFF, CROSS = 0xFFE02424, BACKGROUND = 0xFF15120F;

    private MapDraw() {}

    /** The part of the screen a map may draw on: a rectangle, or the circle inside it. left/right give the edges of one pixel row. */
    record Clip(int x0, int y0, int x1, int y1, boolean round) {
        private int half(int y) {
            double r = (x1 - x0) / 2.0, dy = y + 0.5 - (y0 + y1) / 2.0;
            return (int) Math.round(Math.sqrt(Math.max(0, r * r - dy * dy)));
        }

        int left(int y) { return round ? (x0 + x1) / 2 - half(y) : x0; }

        int right(int y) { return round ? (x0 + x1) / 2 + half(y) : x1; }

        boolean contains(int x, int y) { return y >= y0 && y < y1 && x >= left(y) && x < right(y); }

        Clip grow(int n) { return new Clip(x0 - n, y0 - n, x1 + n, y1 + n, round); }

        void fill(GuiGraphicsExtractor g, int argb) {
            if (!round) g.fill(x0, y0, x1, y1, argb);
            else for (int y = y0; y < y1; y++) g.fill(left(y), y, right(y), y + 1, argb);
        }
    }

    /** The terrain grid, one gui pixel per cell, with runs of equal color merged into one fill. */
    static void terrain(GuiGraphicsExtractor g, int[] colors, int cols, int rows, int x, int y, Clip clip) {
        if (colors == null || colors.length < cols * rows) return;
        for (int r = Math.max(0, clip.y0 - y); r < Math.min(rows, clip.y1 - y); r++) {
            int c = Math.max(0, clip.left(y + r) - x), stop = Math.min(cols, clip.right(y + r) - x);
            while (c < stop) {
                int color = colors[r * cols + c];
                int end = c + 1;
                while (end < stop && colors[r * cols + end] == color) end++;
                if (color != 0) g.fill(x + c, y + r, x + end, y + r + 1, color);
                c = end;
            }
        }
    }

    /** A filled disc (the zone of a call), clipped to the map. */
    static void disc(GuiGraphicsExtractor g, int cx, int cy, int radius, int argb, Clip clip) {
        if (radius <= 0) return;
        for (int dy = -radius; dy <= radius; dy++) {
            int yy = cy + dy;
            if (yy < clip.y0 || yy >= clip.y1) continue;
            int half = (int) Math.sqrt((double) radius * radius - (double) dy * dy);
            int x1 = Math.max(clip.left(yy), cx - half), x2 = Math.min(clip.right(yy), cx + half + 1);
            if (x2 > x1) g.fill(x1, yy, x2, yy + 1, argb);
        }
    }

    /** A ring: the outline of a zone. */
    static void ring(GuiGraphicsExtractor g, int cx, int cy, int radius, int argb, Clip clip) {
        if (radius <= 1) return;
        int steps = Math.max(16, radius * 6);
        for (int i = 0; i < steps; i++) {
            double a = i * Math.PI * 2 / steps;
            int px = cx + (int) Math.round(Math.cos(a) * radius), py = cy + (int) Math.round(Math.sin(a) * radius);
            if (clip.contains(px, py)) g.fill(px, py, px + 1, py + 1, argb);
        }
    }

    /**
     * The border around a hospital's grounds, on the inside of its outermost blocks. (cx, cy) is the screen position of the
     * block coordinates (worldX, worldZ).
     */
    static void border(GuiGraphicsExtractor g, java.util.List<nl.hospimc.world.Area> areas, double cx, double cy, double worldX, double worldZ, int zoom, int argb, Clip clip) {
        for (nl.hospimc.world.Area.Edge e : nl.hospimc.world.Area.outline(areas)) {
            double across = e.alongX() ? cy - worldZ / zoom : cx - worldX / zoom, along = e.alongX() ? cx - worldX / zoom : cy - worldZ / zoom;
            int line = (int) Math.round(across + (double) e.line() / zoom) - (e.far() ? 1 : 0);
            int from = (int) Math.round(along + (double) e.from() / zoom), to = (int) Math.round(along + (double) e.to() / zoom);
            for (int t = Math.max(from, e.alongX() ? clip.x0 : clip.y0); t < Math.min(to, e.alongX() ? clip.x1 : clip.y1); t++) {
                int x = e.alongX() ? t : line, y = e.alongX() ? line : t;
                if (clip.contains(x, y)) g.fill(x, y, x + 1, y + 1, argb);
            }
        }
    }

    /** The icon of one marker, centred on (x, y). small: a marker pinned to the edge because it's off the map. */
    static void icon(GuiGraphicsExtractor g, MapMarkers.Marker m, int x, int y, boolean small, long time) {
        int color = 0xFF000000 | m.color();
        switch (m.kind()) {
            case OWN_HOSPITAL, OTHER_HOSPITAL -> {
                int s = small ? 3 : 4;
                g.fill(x - s - 1, y - s - 1, x + s + 2, y + s + 2, BLACK);
                g.fill(x - s, y - s, x + s + 1, y + s + 1, color);
                g.fill(x - s + 1, y - s + 1, x + s, y + s, WHITE);
                // the red cross
                g.fill(x - s + 2, y, x + s - 1, y + 1, CROSS);
                g.fill(x, y - s + 2, x + 1, y + s - 1, CROSS);
            }
            case OWN_CALL, OTHER_CALL -> {
                int s = small ? 3 : 4;
                boolean blink = m.kind() == MapMarkers.Kind.OTHER_CALL || (time / 10) % 2 == 0;
                for (int dy = -s - 1; dy <= s + 1; dy++) {
                    int w = s + 1 - Math.abs(dy);
                    g.fill(x - w, y + dy, x + w + 1, y + dy + 1, BLACK);
                }
                for (int dy = -s; dy <= s; dy++) {
                    int w = s - Math.abs(dy);
                    g.fill(x - w, y + dy, x + w + 1, y + dy + 1, blink ? color : darker(color));
                }
                // an ambulance-white dot in the middle; other hospitals' calls get a black one ("not yours")
                g.fill(x, y, x + 1, y + 1, m.kind() == MapMarkers.Kind.OWN_CALL ? WHITE : BLACK);
            }
            case COLLEAGUE -> { } // players are drawn by other()
        }
    }

    /** Another player: their head with a colored edge, or a dot when heads are turned off. */
    static void other(GuiGraphicsExtractor g, MapPlayers.Entry p, int x, int y) {
        int edge = p.colleague() ? MapPlayers.COLLEAGUE : MapPlayers.STRANGER;
        if (p.skin() == null) {
            g.fill(x - 2, y - 2, x + 3, y + 3, BLACK);
            g.fill(x - 1, y - 1, x + 2, y + 2, edge);
            return;
        }
        g.fill(x - 5, y - 5, x + 5, y + 5, edge);
        PlayerFaceExtractor.extractRenderState(g, p.skin(), x - 4, y - 4, 8);
    }

    /** The player: a white arrow with a black edge, turned to where they look (yaw in degrees, Minecraft style). */
    static void player(GuiGraphicsExtractor g, int x, int y, float yaw) {
        g.pose().pushMatrix();
        g.pose().translate(x + 0.5f, y + 0.5f);
        g.pose().rotate((float) Math.toRadians(yaw + 180));
        for (int r = -1; r < 8; r++) {
            int w = (r + 1) / 2 + 1;
            g.fill(-w, -5 + r, w + 1, -4 + r, BLACK);
        }
        for (int r = 0; r < 7; r++) {
            int w = r / 2;
            g.fill(-w, -4 + r, w + 1, -3 + r, r == 6 ? 0xFFBBBBBB : WHITE);
        }
        g.pose().popMatrix();
    }

    static int darker(int argb) {
        int r = (argb >> 16 & 0xFF) * 3 / 5, gg = (argb >> 8 & 0xFF) * 3 / 5, b = (argb & 0xFF) * 3 / 5;
        return argb & 0xFF000000 | r << 16 | gg << 8 | b;
    }

    /** "230 m NE". Minecraft's north is -Z. */
    public static String distance(double dx, double dz) {
        int d = (int) Math.round(Math.sqrt(dx * dx + dz * dz));
        if (d < 8) return "here";
        double deg = (Math.toDegrees(Math.atan2(dx, -dz)) + 360) % 360;
        String[] dirs = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
        return d + " m " + dirs[(int) Math.round(deg / 45) % 8];
    }
}
