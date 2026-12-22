package nl.hospimc.client.hud;

import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** The player's own HUD panel settings: on/off, position and size per panel (config/hospimc-hud.properties). */
public final class HudConfig {
    /** Where a panel sticks to the screen. */
    public enum Anchor {
        TOP_LEFT("Top left"), MIDDLE_LEFT("Middle left"), BOTTOM_LEFT("Bottom left"),
        TOP_RIGHT("Top right"), MIDDLE_RIGHT("Middle right"), BOTTOM_RIGHT("Bottom right");

        public final String label;

        Anchor(String label) { this.label = label; }

        boolean right() { return ordinal() >= 3; }

        boolean top() { return ordinal() % 3 == 0; }

        boolean bottom() { return ordinal() % 3 == 2; }
    }

    public static final int[] SIZES = {50, 75, 100, 125, 150, 200};

    /** The settings of one panel. */
    public static final class Panel {
        private final String id;
        private final Anchor defaultAnchor;
        public boolean on = true;
        public Anchor anchor;
        /** Percent of the normal size, one of {@link #SIZES}. */
        public int size = 100;

        private Panel(String id, Anchor anchor) {
            this.id = id;
            this.defaultAnchor = anchor;
            this.anchor = anchor;
        }

        public void toggle() {
            on = !on;
            changed();
        }

        public void move(int dir) {
            anchor = Anchor.values()[Math.floorMod(anchor.ordinal() + dir, Anchor.values().length)];
            changed();
        }

        /** One step bigger (dir 1) or smaller (dir -1); stops at the ends. */
        public void resize(int dir) {
            int i = 0;
            while (i < SIZES.length - 1 && SIZES[i] < size) i++;
            size = SIZES[Math.max(0, Math.min(SIZES.length - 1, i + dir))];
            changed();
        }

        private void read(Properties p) {
            on = !"false".equals(p.getProperty(id + ".on"));
            try { anchor = Anchor.valueOf(p.getProperty(id + ".position", defaultAnchor.name())); } catch (IllegalArgumentException e) { anchor = defaultAnchor; }
            try { size = Math.max(SIZES[0], Math.min(SIZES[SIZES.length - 1], Integer.parseInt(p.getProperty(id + ".size", "100")))); } catch (NumberFormatException e) { size = 100; }
        }

        private void write(Properties p) {
            p.setProperty(id + ".on", Boolean.toString(on));
            p.setProperty(id + ".position", anchor.name());
            p.setProperty(id + ".size", Integer.toString(size));
        }
    }

    public static final Panel BUFFS = new Panel("buffs", Anchor.MIDDLE_RIGHT);
    public static final Panel CALL = new Panel("call", Anchor.MIDDLE_LEFT);
    private static final Panel[] ALL = {BUFFS, CALL};

    private HudConfig() {}

    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("hospimc-hud.properties"); }

    static void load() {
        Properties p = new Properties();
        if (Files.exists(file())) {
            try (Reader r = Files.newBufferedReader(file())) { p.load(r); } catch (Exception ignored) { /* a broken file just means defaults */ }
        }
        for (Panel panel : ALL) panel.read(p);
    }

    private static void changed() {
        Properties p = new Properties();
        for (Panel panel : ALL) panel.write(p);
        try (Writer w = Files.newBufferedWriter(file())) { p.store(w, "HospiMC HUD panels"); } catch (Exception ignored) { /* not worth crashing over */ }
        HudClient.sendReplaces();
    }
}
