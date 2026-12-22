package nl.hospimc.client.hud;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws the HUD panels and finds each one a free spot: a panel starts at its anchor and slides away from whatever is
 * already there (the minimap, vanilla's effect icons, another panel).
 */
final class HudPanels implements HudElement {
    /** Kept free at the bottom: hotbar, hearts and the chat line. */
    private static final int MARGIN = 4, GAP = 4, BOTTOM = 48;

    /** One panel's content, measured and drawn at 100% with (0, 0) as its top left corner. */
    interface Content {
        int width();

        int height();

        void draw(GuiGraphicsExtractor g);
    }

    private record Box(int x, int y, int w, int h) {
        boolean overlaps(Box o) { return x < o.x + o.w && o.x < x + w && y < o.y + o.h && o.y < y + h; }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.gui.hud.getDebugOverlay().showDebugScreen()) return;
        List<Box> taken = new ArrayList<>();
        place(g, HudConfig.CALL, CallTracker.of(mc, HudClient.state.call()), taken);
        int room = (g.guiHeight() - MARGIN - BOTTOM) * 100 / HudConfig.BUFFS.size;
        place(g, HudConfig.BUFFS, BuffsList.of(mc, HudClient.state.perks(), room, HudConfig.BUFFS.anchor.right()), taken);
    }

    private static void place(GuiGraphicsExtractor g, HudConfig.Panel p, Content c, List<Box> taken) {
        if (!p.on || c == null) return;
        float scale = p.size / 100f;
        int w = (int) Math.ceil(c.width() * scale), h = (int) Math.ceil(c.height() * scale);
        int x = p.anchor.right() ? g.guiWidth() - MARGIN - w : MARGIN;
        int lowest = Math.max(MARGIN, g.guiHeight() - BOTTOM - h);
        int start = p.anchor.top() ? MARGIN : p.anchor.bottom() ? lowest : Math.max(MARGIN, Math.min(lowest, (g.guiHeight() - h) / 2));
        int y = free(taken, x, start, w, h, lowest, !p.anchor.bottom());
        taken.add(new Box(x, y, w, h));
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        c.draw(g);
        g.pose().popMatrix();
    }

    /** The free spot closest to start, looking down first (or up first for the bottom anchors). Stays put if nothing is free. */
    private static int free(List<Box> taken, int x, int start, int w, int h, int lowest, boolean downFirst) {
        for (int dir : downFirst ? new int[]{1, -1} : new int[]{-1, 1}) {
            for (int y = start; y >= MARGIN && y <= lowest; y += dir) {
                Box b = new Box(x, y - GAP, w, h + 2 * GAP);
                if (taken.stream().noneMatch(b::overlaps)) return y;
            }
        }
        return start;
    }
}
