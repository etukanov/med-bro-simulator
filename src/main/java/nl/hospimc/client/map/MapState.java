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
    /** Width and height of the minimap in gui pixels (it shrinks by itself on a small window). */
    static final int MIN_SIZE = 48, MAX_SIZE = 160, SIZE_STEP = 16;
    static int minimapSize = 96;
    static boolean minimapRight, minimapRound, playerHeads = true;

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
            minimapSize = Math.max(MIN_SIZE, Math.min(MAX_SIZE, Integer.parseInt(p.getProperty("minimapSize", "96"))));
            minimapRight = Boolean.parseBoolean(p.getProperty("minimapRight", "false"));
            minimapRound = Boolean.parseBoolean(p.getProperty("minimapRound", "false"));
            playerHeads = Boolean.parseBoolean(p.getProperty("playerHeads", "true"));
        } catch (Exception ignored) {
            // a broken file just means defaults
        }
    }

    static void save() {
        try {
            Properties p = new Properties();
            // start from what is there: other HUD elements keep their settings in this file too
            if (Files.exists(file())) try (Reader r = Files.newBufferedReader(file())) { p.load(r); }
            p.setProperty("minimapZoomIndex", Integer.toString(Math.floorMod(minimapZoomIndex, MINIMAP_ZOOMS.length)));
            p.setProperty("mapZoomIndex", Integer.toString(screenZoomIndex));
            p.setProperty("minimapSize", Integer.toString(minimapSize));
            p.setProperty("minimapRight", Boolean.toString(minimapRight));
            p.setProperty("minimapRound", Boolean.toString(minimapRound));
            p.setProperty("playerHeads", Boolean.toString(playerHeads));
            try (Writer w = Files.newBufferedWriter(file())) { p.store(w, "HospiMC HUD settings"); }
        } catch (Exception ignored) {
            // not worth crashing over
        }
    }
}
