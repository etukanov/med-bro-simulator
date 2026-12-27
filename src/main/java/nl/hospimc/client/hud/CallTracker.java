package nl.hospimc.client.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import nl.hospimc.career.Wallet;
import nl.hospimc.client.map.MapDraw;
import nl.hospimc.hud.HudState;

import java.util.List;

/**
 * The call tracker: what to do, where to go (with an arrow that turns with you), the time left and the loot you still have to bring home.
 * For a call that only colleagues are on, who they are and how to join instead of the loot.
 */
final class CallTracker implements HudPanels.Content {
    private static final int PAD = 4, LINE = 10, MIN_WIDTH = 116, MAX_TEXT = 165, ARROW = 9;
    private static final String JOIN = "Walk into the zone to join";
    private static final int TEXT = 0xFFF2F2F2, DIM = 0xFFA8A8A8, GOLD = 0xFFF0C24B, URGENT = 0xFFFF5555;

    private final Font font;
    private final HudState.Call call;
    private final String where, time, loot, bonus;
    private final boolean late;
    /** Degrees to turn the arrow, 0 = straight ahead; null = no arrow (you're there, or it's in another dimension). */
    private final Float arrow;
    /** Long names ("The Head Nurse of the Closed Ward") wrap instead of making the panel wide. */
    private final List<FormattedCharSequence> title, objective, team;
    private final int width, height;

    private CallTracker(Font font, HudState.Call call, String where, Float arrow, long ticksLeft) {
        this.font = font;
        this.call = call;
        this.where = where;
        this.arrow = arrow;
        long s = Math.max(0, ticksLeft) / 20;
        this.time = call.endsAt() == 0 ? "" : s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60;
        this.late = s < 120;
        String reports = call.reports() + (call.reports() == 1 ? " report" : " reports");
        String invoices = call.invoices() + (call.invoices() == 1 ? " invoice (" : " invoices (") + Wallet.format(call.invoiceEuros()) + ")";
        this.loot = call.invoices() > 0 && call.reports() > 0 ? invoices + ", " + reports : call.invoices() > 0 ? invoices : call.reports() > 0 ? reports : "none yet";
        this.bonus = "Bonus at home: " + Wallet.format(call.bonusEuros());
        this.title = font.split(Component.literal(call.title()), MAX_TEXT);
        this.objective = font.split(Component.literal(call.goal() > 0 ? call.objective() + ": " + call.done() + "/" + call.goal() : call.objective()), MAX_TEXT);
        this.team = call.joinable() ? font.split(Component.literal("Team: " + call.team()), MAX_TEXT) : List.of();
        int w = MIN_WIDTH;
        for (FormattedCharSequence line : title) w = Math.max(w, font.width(line));
        for (FormattedCharSequence line : objective) w = Math.max(w, font.width(line));
        w = Math.max(w, (arrow == null ? 0 : ARROW + 3) + font.width(where) + (time.isEmpty() ? 0 : 8 + font.width(time)));
        for (FormattedCharSequence line : team) w = Math.max(w, font.width(line));
        w = Math.max(w, call.joinable() ? font.width(JOIN) : Math.max(font.width("Loot: " + loot), font.width(bonus)));
        width = w + 2 * PAD;
        height = 2 * PAD + (title.size() + objective.size() + 1 + (call.joinable() ? team.size() + 1 : 2)) * LINE + 1 + (call.goal() > 0 ? 5 : 0);
    }

    /** Shown in the settings screen when you're not on a call. */
    static HudState.Call example(Minecraft mc) {
        return new HudState.Call("Geel: Full Moon", 0xFFFF55, "Treat patients", 5, 12, mc.level.dimension().identifier().toString(),
                mc.player.getBlockX() + 160, mc.player.getBlockZ() - 160, 40, "In the zone", mc.level.getGameTime() + 20 * 600, 3, 45, 1, 60, "");
    }

    static CallTracker of(Minecraft mc, HudState.Call c) {
        if (c == null) return null;
        LocalPlayer p = mc.player;
        String where;
        Float arrow = null;
        if (c.dim().isEmpty()) where = "No reception desk!";
        else if (!mc.level.dimension().identifier().toString().equals(c.dim())) {
            where = "In " + switch (c.dim()) {
                case "minecraft:overworld" -> "the overworld";
                case "minecraft:the_nether" -> "the Nether";
                case "minecraft:the_end" -> "the End";
                default -> "another dimension";
            };
        } else {
            double dx = c.x() + 0.5 - p.getX(), dz = c.z() + 0.5 - p.getZ();
            if (dx * dx + dz * dz < (double) c.radius() * c.radius()) where = c.arrived();
            else {
                where = MapDraw.distance(dx, dz);
                arrow = (float) (Math.toDegrees(Math.atan2(-dx, dz)) - p.getYRot());
            }
        }
        return new CallTracker(mc.font, c, where, arrow, c.endsAt() - mc.level.getGameTime());
    }

    @Override
    public int width() { return width; }

    @Override
    public int height() { return height; }

    @Override
    public void draw(GuiGraphicsExtractor g) {
        int color = 0xFF000000 | call.color();
        g.fill(0, 0, width, height, 0x90100E0C);
        g.fill(0, 0, width, 1, color);
        int y = PAD;
        for (FormattedCharSequence line : title) {
            g.text(font, line, PAD, y, color, true);
            y += LINE;
        }
        y++;
        for (FormattedCharSequence line : objective) {
            g.text(font, line, PAD, y, TEXT, true);
            y += LINE;
        }
        if (call.goal() > 0) {
            int w = width - 2 * PAD;
            g.fill(PAD, y, PAD + w, y + 3, 0xFF3A3430);
            g.fill(PAD, y, PAD + w * call.done() / call.goal(), y + 3, color);
            y += 5;
        }
        int x = PAD;
        if (arrow != null) {
            arrow(g, PAD + ARROW / 2f, y + 3.5f, arrow, color);
            x += ARROW + 3;
        }
        g.text(font, where, x, y, TEXT, true);
        if (!time.isEmpty()) g.text(font, time, width - PAD - font.width(time), y, late ? URGENT : DIM, true);
        y += LINE;
        if (call.joinable()) {
            for (FormattedCharSequence line : team) {
                g.text(font, line, PAD, y, DIM, true);
                y += LINE;
            }
            g.text(font, JOIN, PAD, y, GOLD, true);
            return;
        }
        g.text(font, "Loot: ", PAD, y, DIM, true);
        g.text(font, loot, PAD + font.width("Loot: "), y, call.invoices() + call.reports() > 0 ? GOLD : DIM, true);
        y += LINE;
        g.text(font, bonus, PAD, y, DIM, true);
    }

    /** An arrow head centred on (x, y), turned clockwise by deg. */
    private static void arrow(GuiGraphicsExtractor g, float x, float y, float deg, int color) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().rotate((float) Math.toRadians(deg));
        for (int r = 0; r < 7; r++) {
            int half = r / 2 + 1;
            if (r < 5) g.fill(-half, r - 4, half, r - 3, color);
            else {   // the notch that makes it an arrow instead of a triangle
                g.fill(-4, r - 4, r == 5 ? -1 : -2, r - 3, color);
                g.fill(r == 5 ? 1 : 2, r - 4, 4, r - 3, color);
            }
        }
        g.pose().popMatrix();
    }
}
