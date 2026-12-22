package nl.hospimc.client.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import nl.hospimc.hud.HudState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** The active buffs list: armor set bonus and sub-specialties first, then every effect with its icon and time left. */
final class BuffsList implements HudPanels.Content {
    private static final int PAD = 3, ICON = 9, LINE = 10, ROW_GAP = 2, TEXT_X = PAD + ICON + 3, TIMER_GAP = 6;
    private static final int GOOD = 0xFFE6F0E6, BAD = 0xFFFF7A6E, DIM = 0xFFA8A8A8, ENDING = 0xFFFF5555;
    private static final String[] LEVELS = {"", " II", " III", " IV", " V", " VI", " VII", " VIII", " IX", " X"};

    /** Shown in the settings screen when you have nothing active. */
    static final List<HudState.Perk> EXAMPLE = List.of(new HudState.Perk("hospimc:surgeon_gown", "Chirurg set", "+6 hearts, bleeding hits", 0xF0C24B),
            new HudState.Perk("hospimc:scalpel", "Algemene heelkunde", "+15% melee damage", 0xFF5555));

    /** item for a perk, sprite for an effect. detail is a second line or null, timer the text on the right (may be empty). */
    private record Row(ItemStack item, Identifier sprite, String name, int color, String detail, String timer, int timerColor) {
        int height() { return detail == null ? LINE : 2 * LINE - 1; }
    }

    private final Font font;
    private final List<Row> rows;
    private final int hidden, width, height;
    private final boolean right;

    private BuffsList(Font font, List<Row> rows, int hidden, boolean right) {
        this.font = font;
        this.rows = rows;
        this.hidden = hidden;
        this.right = right;
        int w = hidden > 0 ? font.width(more()) : 0, h = PAD;
        for (Row r : rows) {
            w = Math.max(w, font.width(r.name) + (r.timer.isEmpty() ? 0 : TIMER_GAP + font.width(r.timer)));
            if (r.detail != null) w = Math.max(w, font.width(r.detail));
            h += r.height() + ROW_GAP;
        }
        width = TEXT_X + w + PAD;
        height = h - ROW_GAP + PAD + (hidden > 0 ? LINE : 0);
    }

    /** null when there is nothing to show. room is the height it may take; what doesn't fit is counted at the bottom. */
    static BuffsList of(Minecraft mc, List<HudState.Perk> perks, int room, boolean right) {
        List<Row> rows = new ArrayList<>();
        for (HudState.Perk p : perks)
            rows.add(new Row(new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(p.icon()))), null, p.name(), 0xFF000000 | p.color(), p.text(), "", DIM));
        List<MobEffectInstance> effects = new ArrayList<>(mc.player.getActiveEffects());
        effects.removeIf(e -> !e.showIcon());
        // good ones first, then the ones that run out first; the name keeps the order from jumping around
        effects.sort(Comparator.comparing((MobEffectInstance e) -> harmful(e)).thenComparing(e -> !constant(e)).thenComparing(e -> name(e)));
        for (MobEffectInstance e : effects) {
            int secs = e.getDuration() / 20;
            String timer = constant(e) ? "" : secs >= 3600 ? secs / 3600 + "h" : secs / 60 + ":" + (secs % 60 < 10 ? "0" : "") + secs % 60;
            rows.add(new Row(null, Hud.getMobEffectSprite(e.getEffect()), name(e), harmful(e) ? BAD : GOOD, null, timer, secs < 10 ? ENDING : DIM));
        }
        if (rows.isEmpty()) return null;
        int h = 2 * PAD - ROW_GAP, fit = 0;
        while (fit < rows.size() && h + rows.get(fit).height() + ROW_GAP + (fit < rows.size() - 1 ? LINE : 0) <= room) h += rows.get(fit++).height() + ROW_GAP;
        return new BuffsList(mc.font, rows.subList(0, fit), rows.size() - fit, right);
    }

    private static boolean harmful(MobEffectInstance e) { return e.getEffect().value().getCategory() == MobEffectCategory.HARMFUL; }

    /** Topped up all the time by a set, a room or a sub-specialty (or endless): a countdown would only flicker. */
    private static boolean constant(MobEffectInstance e) { return e.isInfiniteDuration() || e.isAmbient() && (!e.isVisible() || e.getDuration() <= 80); }

    private static String name(MobEffectInstance e) {
        int a = e.getAmplifier();
        return I18n.get(e.getDescriptionId()) + (a >= 0 && a < LEVELS.length ? LEVELS[a] : " " + (a + 1));
    }

    private String more() { return "+" + hidden + " more"; }

    @Override
    public int width() { return width; }

    @Override
    public int height() { return height; }

    @Override
    public void draw(GuiGraphicsExtractor g) {
        g.fill(0, 0, width, height, 0x90100E0C);
        g.fill(right ? width - 1 : 0, 0, right ? width : 1, height, 0xFFF0C24B);
        int y = PAD;
        for (Row r : rows) {
            if (r.item != null) {
                g.pose().pushMatrix();
                g.pose().translate(PAD - 1, y);
                g.pose().scale(11 / 16f, 11 / 16f);
                g.fakeItem(r.item, 0, 0);
                g.pose().popMatrix();
            } else {
                g.blitSprite(GuiPipeline.TEXTURED, r.sprite, PAD, y - 1, ICON, ICON);
            }
            g.text(font, r.name, TEXT_X, y, r.color, true);
            if (!r.timer.isEmpty()) g.text(font, r.timer, width - PAD - font.width(r.timer), y, r.timerColor, true);
            if (r.detail != null) g.text(font, r.detail, TEXT_X, y + LINE - 1, DIM, true);
            y += r.height() + ROW_GAP;
        }
        if (hidden > 0) g.text(font, more(), TEXT_X, y, DIM, true);
    }
}
