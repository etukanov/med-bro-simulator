package nl.hospimc.client.map;

import net.fabricmc.loader.api.FabricLoader;
import nl.hospimc.map.MapMarkers;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;

/** What the client knows: the markers the server sent, plus the player's own minimap settings (config/hospimc-client.properties). */
final class MapState {
    /** Blocks per minimap pixel; 0 = minimap hidden. */
    static final int[] MINIMAP_ZOOMS = {1, 2, 4, 0};
    static final int[] SCREEN_ZOOMS = {1, 2, 4, 8, 16};

    static volatile List<MapMarkers.Marker> markers = List.of();
    static int minimapZoomIndex = 1;
    static int screenZoomIndex = 2;

    private MapState() {}

    static int minimapZoom() { return MINIMAP_ZOOMS[Math.floorMod(minimapZoomIndex, MINIMAP_ZOOMS.length)]; }

    static int screenZoom() { return SCREEN_ZOOMS[Math.max(0, Math.min(SCREEN_ZOOMS.length - 1, screenZoomIndex))]; }

    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("hospimc-client.properties"); }

    static void load() {
        try {
            if (!Files.exists(file())) return;
            Properties p = new Properties();
            try (Reader r = Files.newBufferedReader(file())) { p.load(r); }
            minimapZoomIndex = Integer.parseInt(p.getProperty("minimapZoomIndex", "1"));
            screenZoomIndex = Integer.parseInt(p.getProperty("mapZoomIndex", "2"));
        } catch (Exception ignored) {
            // a broken file just means defaults
        }
    }

    static void save() {
        try {
            Properties p = new Properties();
            p.setProperty("minimapZoomIndex", Integer.toString(Math.floorMod(minimapZoomIndex, MINIMAP_ZOOMS.length)));
            p.setProperty("mapZoomIndex", Integer.toString(screenZoomIndex));
            try (Writer w = Files.newBufferedWriter(file())) { p.store(w, "HospiMC minimap settings"); }
        } catch (Exception ignored) {
            // not worth crashing over
        }
    }
}
