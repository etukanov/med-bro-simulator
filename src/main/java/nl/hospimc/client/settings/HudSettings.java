package nl.hospimc.client.settings;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

/**
 * What the HUD settings screen shows. Every HUD element registers its own section at client start; each section is a tab.
 * To add settings for a new element, call {@link #register} with its rows. The screen itself needs no change.
 */
public final class HudSettings {
    private static final List<Section> SECTIONS = new ArrayList<>();

    /** A tab: its name and its settings, top to bottom. */
    public record Section(String title, List<Row> rows) {}

    /**
     * One setting. value is the text shown now; change gets +1 (next) or -1 (previous) and should also save.
     * hint shows at the bottom while you point at the row: two short lines at most, or null.
     */
    public record Row(String label, String hint, Supplier<String> value, IntConsumer change) {}

    private HudSettings() {}

    public static void register(Section section) { SECTIONS.add(section); }

    public static List<Section> sections() { return SECTIONS; }

    /** The index delta steps further in a list of n options, wrapping around. */
    public static int cycle(int index, int delta, int n) { return Math.floorMod(index + delta, n); }
}
