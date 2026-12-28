package nl.hospimc.client;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import nl.hospimc.client.settings.HudSettingsScreen;
import nl.hospimc.ui.PanelData;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws a page of Het Dossier: a framed panel with a title bar, tabs, a scrollable grid of perk-style tiles
 * (claimed / unclaimed / locked), optional connector lines (class tree) and a footer with buttons.
 * Everything is plain fills and text, so no textures are needed.
 */
public class PanelScreen extends Screen {
    // palette, after the "Profession Perks" style: dark frame, tan panel, dark-brown tiles
    private static final int FRAME = 0xFF1C1A18, TITLE_BG = 0xFF2B2724, TITLE_TEXT = 0xFFF0C24B, PANEL = 0xFFCFB07C,
            PANEL_EDGE = 0xFFB18F5C, HINT_TEXT = 0xFF6B5638, GRID_BG = 0xFF3A2E25, TILE = 0xFF4A3B30, TILE_DIM = 0xFF33291F,
            TILE_HOVER = 0xFF5C4A3C, TILE_EDGE = 0xFF241C16, TEXT = 0xFFF2F2F2, TEXT_DIM = 0xFF9A8E80, DESC = 0xFFE6DCCB,
            SELECT = 0xFFFFE066, BUTTON = 0xFF8C7454, BUTTON_HOVER = 0xFFA38963, BUTTON_OFF = 0xFF6E6150, TAB = 0xFF9E8158,
            TAB_ON = 0xFF3A2E25, CLOSE = 0xFFC0392B;
    private static final int TITLE_H = 18, TAB_H = 15, HINT_H = 12, FOOT_H = 24, PAD = 5;

    /** The page; null when only a question is shown (asked from a chest menu). */
    private PanelData data;
    /** The "Are you sure?" pop-up on top of the page, or null. */
    private PanelData question;
    private String selected;
    private double scroll;
    private int maxScroll;

    /** Clickable areas found while drawing the last frame. */
    private record Hit(int x, int y, int w, int h, String action, List<Component> tooltip, boolean enabled) {
        boolean contains(double mx, double my) { return mx >= x && my >= y && mx < x + w && my < y + h; }
    }

    private final List<Hit> hits = new ArrayList<>();

    public PanelScreen(PanelData data) {
        super(data.title());
        if (isQuestion(data)) this.question = data;
        else this.data = data;
    }

    /** News from the server for a page that may be open: keeps the pop-up on top, and does nothing on another page. */
    public void update(PanelData next) {
        if (data == null || !data.tab().equals(next.tab())) return;
        PanelData asking = question;
        accept(next);
        question = asking;
    }

    /** A fresh page from the server (after a click or a tab change). */
    public void accept(PanelData next) {
        if (isQuestion(next)) {
            question = next;
            return;
        }
        question = null;
        if (data == null || !next.tab().equals(data.tab())) {
            scroll = 0;
            selected = null;
        }
        data = next;
        if (selected != null && next.tiles().stream().noneMatch(t -> t.action().equals(selected))) selected = null;
    }

    private static boolean isQuestion(PanelData d) { return d.tab().equals(PanelData.CONFIRM); }

    /** The personal menu (key Y), as opposed to the hospital menu. */
    private boolean isPersonalPage() { return data.tab().equals("tree") || data.tab().equals("perks"); }

    /** "No": back to the page, or close when there is none. */
    private void closeQuestion() {
        question = null;
        if (data == null) onClose();
    }

    @Override
    public boolean isPauseScreen() { return false; }

    // ───────────────────────── drawing ─────────────────────────

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        hits.clear();
        if (question == null) {
            if (data != null) drawPage(g, g.mouseX(), g.mouseY());
            return;
        }
        if (data != null) {
            drawPage(g, -1000, -1000); // no hover behind the pop-up
            hits.clear();
            g.nextStratum();
            g.fill(0, 0, width, height, 0x99000000);
        }
        drawQuestion(g, g.mouseX(), g.mouseY());
    }

    /** The small "You sure you want to…?" box in the middle of the screen. */
    private void drawQuestion(GuiGraphicsExtractor g, int mx, int my) {
        PanelData.Tile q = question.tiles().get(0);
        int w = Math.min(width - 16, 250), textW = w - 38;
        List<FormattedCharSequence> title = font.split(q.title(), textW);
        List<FormattedCharSequence> details = new ArrayList<>();
        for (Component c : q.tooltip()) details.addAll(font.split(c, (int) ((w - 20) / 0.85f)));
        int bodyH = Math.max(18, title.size() * 10) + 6 + details.size() * 9;
        int h = TITLE_H + 2 + 8 + bodyH + 8 + 18 + 6;
        int x0 = (width - w) / 2, y0 = Math.max(4, (height - h) / 2);
        g.fill(x0 - 2, y0 - 2, x0 + w + 2, y0 + h + 2, FRAME);
        g.fill(x0, y0, x0 + w, y0 + TITLE_H, TITLE_BG);
        g.text(font, question.title(), x0 + 6, y0 + 5, TITLE_TEXT, true);
        int by = y0 + TITLE_H;
        g.fill(x0, by, x0 + w, y0 + h, PANEL);
        g.outline(x0, by, w, h - TITLE_H, PANEL_EDGE);
        int y = by + 6;
        g.fill(x0 + 6, y, x0 + w - 6, y + bodyH + 8, GRID_BG);
        g.outline(x0 + 6, y, w - 12, bodyH + 8, TILE_EDGE);
        y += 5;
        if (!q.icon().isEmpty()) g.item(q.icon(), x0 + 10, y);
        for (int i = 0; i < title.size(); i++) g.text(font, title.get(i), x0 + 31, y + (title.size() == 1 ? 4 : 0) + i * 10, SELECT, true);
        y += Math.max(18, title.size() * 10) + 4;
        g.pose().pushMatrix();
        g.pose().translate(x0 + 11, y);
        g.pose().scale(0.85f, 0.85f);
        for (int i = 0; i < details.size(); i++) g.text(font, details.get(i), 0, i * 10, DESC, true);
        g.pose().popMatrix();
        // No on the left, Yes on the right: a double click on the button behind can't hit Yes by accident as easily
        int btnY = y0 + h - 21, bx = x0 + 6;
        for (int i = 0; i < question.buttons().size(); i++) {
            PanelData.Button b = question.buttons().get(i);
            int bw = font.width(b.label()) + 14;
            if (i == question.buttons().size() - 1) bx = x0 + w - 6 - bw;
            boolean hover = mx >= bx && my >= btnY && mx < bx + bw && my < btnY + 16;
            g.fill(bx, btnY, bx + bw, btnY + 16, hover ? BUTTON_HOVER : BUTTON);
            g.outline(bx, btnY, bw, 16, TILE_EDGE);
            g.text(font, b.label(), bx + 7, btnY + 4, TEXT, true);
            hits.add(new Hit(bx, btnY, bw, 16, b.action(), b.tooltip(), b.enabled()));
            bx += bw + 4;
        }
    }

    private void drawPage(GuiGraphicsExtractor g, int mx, int my) {
        List<Component> tooltip = null;

        int cols = Math.max(1, data.cols());
        int rows = 1;
        for (PanelData.Tile t : data.tiles()) rows = Math.max(rows, t.gy() + 1);
        boolean tree = !data.links().isEmpty();
        int gapX = tree ? 8 : 4, gapY = tree ? 10 : 4;
        int pw = Math.min(width - 12, cols >= 5 ? 480 : cols >= 4 ? 420 : 390);
        int gridW = pw - 2 * PAD;
        int tileW = (gridW - (cols + 1) * gapX) / cols;
        int tileH = data.tileHeight();
        int gridContentH = rows * (tileH + gapY) + gapY;
        int chrome = 3 + TITLE_H + 3 + TAB_H + HINT_H + FOOT_H + 3 + 4;
        int gridH = Math.min(gridContentH, height - 12 - chrome);
        int ph = chrome + gridH;
        int x0 = (width - pw) / 2, y0 = (height - ph) / 2;
        maxScroll = Math.max(0, gridContentH - gridH);
        scroll = Math.max(0, Math.min(scroll, maxScroll));

        // frame + title bar
        g.fill(x0 - 2, y0 - 2, x0 + pw + 2, y0 + ph + 2, FRAME);
        g.fill(x0, y0, x0 + pw, y0 + TITLE_H + 2, TITLE_BG);
        g.pose().pushMatrix();
        g.pose().translate(x0 + 6, y0 + 5);
        g.pose().scale(1.25f, 1.25f);
        g.text(font, data.title(), 0, 0, TITLE_TEXT, true);
        g.pose().popMatrix();
        int cx = x0 + pw - 16, cy = y0 + 3;
        boolean closeHover = mx >= cx && my >= cy && mx < cx + 13 && my < cy + 13;
        g.fill(cx, cy, cx + 13, cy + 13, closeHover ? 0xFFE74C3C : CLOSE);
        g.outline(cx, cy, 13, 13, 0xFF000000);
        g.centeredText(font, "✖", cx + 7, cy + 3, TEXT);
        hits.add(new Hit(cx, cy, 13, 13, "#close", null, true));
        if (isPersonalPage()) {
            Component label = Component.literal("Settings");
            int sw = font.width(label) + 10, sx = cx - sw - 4;
            boolean settingsHover = mx >= sx && my >= cy && mx < sx + sw && my < cy + 13;
            g.fill(sx, cy, sx + sw, cy + 13, settingsHover ? BUTTON_HOVER : BUTTON);
            g.outline(sx, cy, sw, 13, 0xFF000000);
            g.text(font, label, sx + 5, cy + 3, TEXT, true);
            hits.add(new Hit(sx, cy, sw, 13, "#settings", null, true));
        }

        // tan body
        int by = y0 + TITLE_H + 2;
        g.fill(x0, by, x0 + pw, y0 + ph, PANEL);
        g.outline(x0, by, pw, ph - TITLE_H - 2, PANEL_EDGE);

        // tabs
        int tx = x0 + PAD, ty = by + 3;
        for (PanelData.Tab tab : data.tabs()) {
            int tw = font.width(tab.label()) + 12;
            boolean hover = mx >= tx && my >= ty && mx < tx + tw && my < ty + TAB_H;
            g.fill(tx, ty, tx + tw, ty + TAB_H, tab.selected() ? TAB_ON : hover ? BUTTON_HOVER : TAB);
            g.outline(tx, ty, tw, TAB_H, TILE_EDGE);
            g.text(font, tab.label(), tx + 6, ty + 4, tab.selected() ? TITLE_TEXT : TEXT, true);
            if (!tab.selected()) hits.add(new Hit(tx, ty, tw, TAB_H, tab.action(), null, true));
            tx += tw + 3;
        }

        // hint line
        int hy = ty + TAB_H + 3;
        drawScaledFit(g, data.hint(), x0 + PAD + 1, hy, gridW, HINT_TEXT, 0.85f);

        // grid
        int gx0 = x0 + PAD, gy0 = hy + HINT_H;
        g.fill(gx0, gy0, gx0 + gridW, gy0 + gridH, GRID_BG);
        g.outline(gx0 - 1, gy0 - 1, gridW + 2, gridH + 2, TILE_EDGE);
        g.enableScissor(gx0, gy0, gx0 + gridW, gy0 + gridH);
        int sc = (int) scroll;
        int[][] rects = new int[data.tiles().size()][];
        for (int i = 0; i < data.tiles().size(); i++) {
            PanelData.Tile t = data.tiles().get(i);
            rects[i] = new int[]{gx0 + gapX + t.gx() * (tileW + gapX), gy0 + gapY + t.gy() * (tileH + gapY) - sc};
        }
        for (PanelData.Link l : data.links()) {
            if (l.from() >= rects.length || l.to() >= rects.length) continue;
            int[] a = rects[l.from()], b = rects[l.to()];
            if (b[1] >= a[1] + tileH) {
                // top-down: bottom middle of a → top middle of b
                int ax = a[0] + tileW / 2, ay = a[1] + tileH, bx = b[0] + tileW / 2, byy = b[1];
                int mid = (ay + byy) / 2;
                g.fill(ax - 1, ay, ax + 1, mid + 1, l.color());
                g.fill(Math.min(ax, bx) - 1, mid - 1, Math.max(ax, bx) + 1, mid + 1, l.color());
                g.fill(bx - 1, mid - 1, bx + 1, byy, l.color());
            } else {
                // left → right
                int ax = a[0] + tileW, ay = a[1] + tileH / 2, bx = b[0], byy = b[1] + tileH / 2;
                int mid = (ax + bx) / 2;
                g.fill(ax, ay - 1, mid + 1, ay + 1, l.color());
                g.fill(mid - 1, Math.min(ay, byy) - 1, mid + 1, Math.max(ay, byy) + 1, l.color());
                g.fill(mid - 1, byy - 1, bx, byy + 1, l.color());
            }
        }
        boolean inGrid = mx >= gx0 && my >= gy0 && mx < gx0 + gridW && my < gy0 + gridH;
        for (int i = 0; i < data.tiles().size(); i++) {
            PanelData.Tile t = data.tiles().get(i);
            int x = rects[i][0], y = rects[i][1];
            if (y + tileH < gy0 || y > gy0 + gridH) continue;
            boolean hover = inGrid && mx >= x && my >= y && mx < x + tileW && my < y + tileH;
            boolean clickable = !t.action().isEmpty();
            drawTile(g, t, x, y, tileW, tileH, hover && clickable, t.action().equals(selected));
            if (hover) tooltip = t.tooltip();
            if (clickable && inGrid) hits.add(new Hit(x, Math.max(y, gy0), tileW, Math.min(y + tileH, gy0 + gridH) - Math.max(y, gy0), t.action(), null, true));
        }
        g.disableScissor();
        if (maxScroll > 0) {
            int barH = Math.max(12, gridH * gridH / gridContentH);
            int barY = gy0 + (int) ((gridH - barH) * (scroll / maxScroll));
            g.fill(gx0 + gridW - 3, gy0, gx0 + gridW - 1, gy0 + gridH, 0x55000000);
            g.fill(gx0 + gridW - 3, barY, gx0 + gridW - 1, barY + barH, 0xFFB8A27E);
        }

        // footer: info + buttons
        int fy = gy0 + gridH + 4;
        int fx = x0 + PAD;
        List<FooterButton> buttons = new ArrayList<>();
        for (PanelData.Button b : data.buttons()) buttons.add(new FooterButton(b.action(), b.label(), b.enabled(), b.tooltip()));
        if (data.confirm()) buttons.add(new FooterButton("#confirm", Component.literal("Confirm Selection"), selected != null,
                List.of(Component.literal(selected == null ? "Click a sub-specialty first." : "This one it is."))));
        int bxr = x0 + pw - PAD;
        int btnH = 16, btnY = fy + (FOOT_H - btnH) / 2 - 2;
        for (int i = buttons.size() - 1; i >= 0; i--) {
            FooterButton b = buttons.get(i);
            int bw = font.width(b.label) + 12;
            int bx = bxr - bw;
            boolean hover = mx >= bx && my >= btnY && mx < bx + bw && my < btnY + btnH;
            g.fill(bx, btnY, bx + bw, btnY + btnH, !b.enabled ? BUTTON_OFF : hover ? BUTTON_HOVER : BUTTON);
            g.outline(bx, btnY, bw, btnH, TILE_EDGE);
            g.text(font, b.label, bx + 6, btnY + 4, b.enabled ? TEXT : TEXT_DIM, true);
            hits.add(new Hit(bx, btnY, bw, btnH, b.action, b.tooltip, b.enabled));
            if (hover && !b.tooltip.isEmpty()) tooltip = b.tooltip;
            bxr = bx - 3;
        }
        // the round blue "i" and the footer text
        int ix = fx + 1, iy = fy + 3;
        g.fill(ix + 1, iy, ix + 10, iy + 11, 0xFF2D6FB5);
        g.fill(ix, iy + 1, ix + 11, iy + 10, 0xFF2D6FB5);
        g.centeredText(font, "i", ix + 6, iy + 2, TEXT);
        int textW = bxr - (ix + 15) - 2;
        List<FormattedCharSequence> lines = font.split(data.footer(), (int) (textW / 0.75f));
        g.pose().pushMatrix();
        g.pose().translate(ix + 15, fy + 2);
        g.pose().scale(0.75f, 0.75f);
        for (int i = 0; i < Math.min(2, lines.size()); i++) g.text(font, lines.get(i), 0, i * 10, HINT_TEXT, false);
        g.pose().popMatrix();

        if (tooltip != null && !tooltip.isEmpty()) {
            // Long lines wrap: Minecraft itself lets a tooltip run off the screen.
            List<FormattedCharSequence> tip = new ArrayList<>();
            for (Component c : tooltip) {
                List<FormattedCharSequence> wrapped = font.split(c, Math.min(260, width - 30));
                if (wrapped.isEmpty()) tip.add(FormattedCharSequence.EMPTY); else tip.addAll(wrapped);
            }
            g.setTooltipForNextFrame(font, tip, mx, my);
        }
    }

    private record FooterButton(String action, Component label, boolean enabled, List<Component> tooltip) {}

    private void drawTile(GuiGraphicsExtractor g, PanelData.Tile t, int x, int y, int w, int h, boolean hover, boolean sel) {
        g.fill(x, y, x + w, y + h, t.dim() ? TILE_DIM : hover ? TILE_HOVER : TILE);
        g.outline(x, y, w, h, t.highlight() ? t.statusColor() : TILE_EDGE);
        if (sel) {
            g.outline(x - 1, y - 1, w + 2, h + 2, SELECT);
            g.outline(x, y, w, h, SELECT);
        }
        int textColor = t.dim() ? TEXT_DIM : TEXT;
        // title, centered and shrunk to fit
        float ts = Math.min(1f, (w - 6) / (float) Math.max(1, font.width(t.title())));
        ts = Math.max(0.6f, ts);
        g.pose().pushMatrix();
        g.pose().translate(x + w / 2f, y + 4);
        g.pose().scale(ts, ts);
        g.text(font, t.title(), -font.width(t.title()) / 2, 0, textColor, true);
        g.pose().popMatrix();
        // status, centered at the bottom
        float ss = Math.max(0.6f, Math.min(1f, (w - 6) / (float) Math.max(1, font.width(t.status()))));
        g.pose().pushMatrix();
        g.pose().translate(x + w / 2f, y + h - 11);
        g.pose().scale(ss, ss);
        g.text(font, t.status(), -font.width(t.status()) / 2, 0, t.statusColor(), true);
        g.pose().popMatrix();
        // icon (+ description)
        boolean hasDesc = !t.desc().getString().isEmpty();
        int midTop = y + 14, midBottom = y + h - 13;
        if (!hasDesc) {
            if (!t.icon().isEmpty()) g.item(t.icon(), x + (w - 16) / 2, midTop + (midBottom - midTop - 16) / 2);
            return;
        }
        int textX = x + 4;
        if (!t.icon().isEmpty()) {
            g.item(t.icon(), x + 4, midTop + Math.max(0, (midBottom - midTop - 16) / 2));
            textX = x + 23;
        }
        float ds = 0.72f;
        int maxW = (int) ((x + w - 3 - textX) / ds);
        List<FormattedCharSequence> lines = font.split(t.desc(), Math.max(20, maxW));
        int lineH = 9;
        int maxLines = Math.max(1, (int) ((midBottom - midTop) / (lineH * ds)));
        g.pose().pushMatrix();
        g.pose().translate(textX, midTop + 1);
        g.pose().scale(ds, ds);
        for (int i = 0; i < Math.min(maxLines, lines.size()); i++) {
            FormattedCharSequence line = lines.get(i);
            if (i == maxLines - 1 && lines.size() > maxLines) {
                String s = flatten(line);
                line = Component.literal(font.plainSubstrByWidth(s, maxW - font.width("…")) + "…").getVisualOrderText();
            }
            g.text(font, line, 0, i * lineH, t.dim() ? TEXT_DIM : DESC, false);
        }
        g.pose().popMatrix();
    }

    private static String flatten(FormattedCharSequence seq) {
        StringBuilder sb = new StringBuilder();
        seq.accept((idx, style, cp) -> { sb.appendCodePoint(cp); return true; });
        return sb.toString();
    }

    private void drawScaledFit(GuiGraphicsExtractor g, Component text, int x, int y, int maxW, int color, float scale) {
        float s = Math.min(scale, maxW / (float) Math.max(1, font.width(text)));
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(s, s);
        g.text(font, text, 0, 0, color, false);
        g.pose().popMatrix();
    }

    // ───────────────────────── input ─────────────────────────

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.isLeftMouse()) { // 26.4 numbers buttons like SDL (left = 1), not GLFW (left = 0)
            for (Hit h : hits) {
                if (!h.contains(event.x(), event.y())) continue;
                if (!h.enabled()) return true;
                click(h.action());
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    private void click(String action) {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
        if (action.equals("#close")) {
            onClose();
            return;
        }
        if (action.equals("#settings")) {
            minecraft.gui.setScreen(new HudSettingsScreen(this)); // "Done" comes back here
            return;
        }
        if (action.equals("#back")) {
            closeQuestion();
            return;
        }
        if (action.startsWith("pick:")) {
            selected = action.equals(selected) ? null : action;
            return;
        }
        if (action.equals("#confirm")) {
            if (selected == null) return;
            action = "claim:" + selected.substring("pick:".length());
            selected = null;
        }
        if (action.startsWith("!")) onClose();
        else if (question != null) closeQuestion();
        if (ClientPlayNetworking.canSend(PanelData.Action.TYPE)) ClientPlayNetworking.send(new PanelData.Action(action));
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (question != null) return true;
        scroll = Math.max(0, Math.min(maxScroll, scroll - scrollY * 16));
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (question != null && data != null && event.isEscape()) {
            closeQuestion();
            return true;
        }
        if ((HospiMCClient.MENU_KEY != null && HospiMCClient.MENU_KEY.matches(event))
                || (HospiMCClient.HOSPITAL_KEY != null && HospiMCClient.HOSPITAL_KEY.matches(event))) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }
}
