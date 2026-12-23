package nl.hospimc.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The description of a weapon, throwable or armor piece. All of them read the same, top to bottom:
 * <ol>
 *   <li>the tier ("★★★★☆ Epic")</li>
 *   <li>what it does, one line per effect (gold)</li>
 *   <li>"For: ..." who can use or wear it (gray)</li>
 *   <li>one joke, in quotes (dark gray, italic)</li>
 *   <li>durability and repair item (gray), if it can break</li>
 * </ol>
 * Wording: effects by name with level and time ("Slowness II for 3s"), damage as a plain number ("7 damage", like vanilla's
 * Attack Damage), healing and health in hearts ("+4 ♥"), the cooldown behind the button ("Right-click (15s): ...").
 */
public record GearText(List<String> effects, String who, String joke) {
    /** Characters per line. Minecraft doesn't wrap item descriptions, so a long line would run off the screen. */
    private static final int LINE = 50;

    public static GearText of(String who, String joke, String... effects) { return new GearText(List.of(effects), who, joke); }

    // ── The effect lines ──
    public static String hit(String text) { return "On hit: " + text; }
    /** A hit with a (nearly) full attack bar. */
    public static String chargedHit(String text) { return "Charged hit: " + text; }
    public static String rightClick(int cooldownTicks, String text) { return "Right-click" + seconds(cooldownTicks) + ": " + text; }
    public static String sneakRightClick(int cooldownTicks, String text) { return "Sneak + right-click" + seconds(cooldownTicks) + ": " + text; }
    /** Right-click of a Huisarts weapon, in melee or ranged stance. */
    public static String melee(int cooldownTicks, String text) { return "Melee right-click" + seconds(cooldownTicks) + ": " + text; }
    public static String ranged(int cooldownTicks, String text) { return "Ranged right-click" + seconds(cooldownTicks) + ": " + text; }

    /** " (0.75s)", or nothing without a cooldown. */
    private static String seconds(int ticks) {
        if (ticks <= 0) return "";
        return " (" + (ticks % 20 == 0 ? String.valueOf(ticks / 20) : String.valueOf(ticks / 20.0)) + "s)";
    }

    /** Adds the whole description to the tooltip. */
    public void append(ItemStack stack, Consumer<Component> out) {
        out.accept(GearTier.of(stack.getItem()).line());
        for (String effect : effects) add(out, effect, ChatFormatting.GOLD);
        add(out, "For: " + who, ChatFormatting.GRAY);
        if (joke != null) add(out, "\"" + joke + "\"", ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC);
        GearTier.durabilityLine(stack, out);
    }

    private static void add(Consumer<Component> out, String text, ChatFormatting... style) {
        for (String line : wrap(text)) out.accept(Component.literal(line).withStyle(style));
    }

    /**
     * Breaks text between words. The lines after the first are indented, so you can see where the next effect starts.
     * Text that starts with a space is indented as a whole (what a full set does, below the "Full ... set:" line).
     */
    static List<String> wrap(String text) {
        List<String> lines = new ArrayList<>();
        String indent = text.startsWith(" ") ? " " : "";
        StringBuilder line = new StringBuilder(indent);
        boolean first = true;
        for (String word : text.strip().split(" ")) {
            if (!first && line.length() + 1 + word.length() > LINE) {
                lines.add(line.toString());
                line = new StringBuilder(indent + "  ");
                first = true;
            }
            if (!first) line.append(' ');
            line.append(word);
            first = false;
        }
        lines.add(line.toString());
        return lines;
    }
}
