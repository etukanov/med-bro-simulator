package nl.hospimc.client.settings;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.List;

/**
 * Settings of the HUD elements (see {@link HudSettings}), one tab per element. The game behind it is not blurred or
 * darkened, so you see every change on the real HUD straight away.
 */
public class HudSettingsScreen extends Screen {
    private static final int ROW_H = 18, TITLE_H = 18, TAB_H = 16, FOOT_H = 22, VALUE_W = 92;
    private static final int TEXT = 0xFFF2F2F2, BROWN = 0xFF4A3B30, BROWN_HOVER = 0xFF5C4A3C, TAN = 0xFFCFB07C, EDGE = 0xFF3A2E25;
    private static int tab;

    private final Screen parent;
    private final List<Hit> hits = new ArrayList<>();

    private record Hit(int x, int y, int w, int h, Runnable action) {
        boolean contains(double mx, double my) { return mx >= x && my >= y && mx < x + w && my < y + h; }
    }

    /** parent: where "Done" goes back to, or null for the game. */
    public HudSettingsScreen(Screen parent) {
        super(Component.literal("HUD settings"));
        this.parent = parent;
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void onClose() { Minecraft.getInstance().gui.setScreen(parent); }

    @Override
    public void extractBackground(GuiGraphicsExtractor g) { /* keep the HUD visible: it's the preview */ }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        hits.clear();
        List<HudSettings.Section> sections = HudSettings.sections();
        if (sections.isEmpty()) return;
        tab = Math.min(tab, sections.size() - 1);
        List<HudSettings.Row> rows = sections.get(tab).rows();
        int mx = g.mouseX(), my = g.mouseY();
        int w = Math.min(width - 8, 230), h = TITLE_H + TAB_H + 6 + rows.size() * ROW_H + FOOT_H;
        // low on the screen, because most of the HUD that is being set up is at the top
        int x0 = (width - w) / 2, y0 = Math.max(4, height - h - 30);

        g.fill(x0 - 2, y0 - 2, x0 + w + 2, y0 + h + 2, 0xFF1C1A18);
        g.text(font, getTitle(), x0 + 6, y0 + 5, 0xFFF0C24B, true);
        g.fill(x0, y0 + TITLE_H, x0 + w, y0 + h, TAN);

        int tx = x0 + 4, ty = y0 + TITLE_H + 3;
        for (int i = 0; i < sections.size(); i++) {
            int index = i;
            String title = sections.get(i).title();
            int tw = font.width(title) + 12;
            button(g, tx, ty, tw, TAB_H - 2, title, i == tab ? 0xFFF0C24B : TEXT, mx, my, () -> tab = index);
            tx += tw + 3;
        }

        int y = ty + TAB_H + 3;
        String hint = null;
        for (HudSettings.Row row : rows) {
            int vx = x0 + w - 4 - VALUE_W;
            g.text(font, row.label(), x0 + 6, y + 4, EDGE, false);
            button(g, vx, y, 14, ROW_H - 3, "<", TEXT, mx, my, () -> row.change().accept(-1));
            button(g, vx + 16, y, VALUE_W - 32, ROW_H - 3, row.value().get(), TEXT, mx, my, () -> row.change().accept(1));
            button(g, vx + VALUE_W - 14, y, 14, ROW_H - 3, ">", TEXT, mx, my, () -> row.change().accept(1));
            if (row.hint() != null && mx >= x0 && mx < x0 + w && my >= y && my < y + ROW_H) hint = row.hint();
            y += ROW_H;
        }
        button(g, x0 + w - 54, y0 + h - 19, 50, 15, "Done", TEXT, mx, my, this::onClose);
        if (hint != null) {
            int hy = y0 + h - FOOT_H + 1;
            for (var line : font.split(Component.literal(hint), w - 66)) {
                g.text(font, line, x0 + 6, hy, 0xFF6B5638, false);
                hy += 9;
            }
        }
    }

    private void button(GuiGraphicsExtractor g, int x, int y, int w, int h, String label, int color, int mx, int my, Runnable action) {
        Hit hit = new Hit(x, y, w, h, action);
        g.fill(x, y, x + w, y + h, hit.contains(mx, my) ? BROWN_HOVER : BROWN);
        g.outline(x, y, w, h, EDGE);
        g.centeredText(font, label, x + w / 2, y + (h - 7) / 2, color);
        hits.add(hit);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.isLeftMouse()) {
            for (Hit hit : hits) {
                if (!hit.contains(event.x(), event.y())) continue;
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
                hit.action().run();
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }
}
