package nl.hospimc.client.hud;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import nl.hospimc.client.map.MapClient;
import nl.hospimc.client.settings.HudSettingsScreen;
import nl.hospimc.hud.HudState;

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

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.gui.hud.getDebugOverlay().showDebugScreen()) return;
        List<ScreenRectangle> taken = MapClient.hudObstacles(g.guiWidth(), g.guiHeight());
        // the settings screen shows an example when there is nothing to show, so you can see what you're moving
        boolean preview = mc.gui.screen() instanceof HudSettingsScreen;
        HudState.Call call = HudClient.state.call();
        List<HudState.Perk> perks = HudClient.state.perks();
        if (preview && call == null) call = CallTracker.example(mc);
        if (preview && perks.isEmpty()) perks = BuffsList.EXAMPLE;
        place(g, HudConfig.CALL, CallTracker.of(mc, call), taken);
        int room = (g.guiHeight() - MARGIN - BOTTOM) * 100 / HudConfig.BUFFS.size;
        place(g, HudConfig.BUFFS, BuffsList.of(mc, perks, room, HudConfig.BUFFS.anchor.right()), taken);
    }

    private static void place(GuiGraphicsExtractor g, HudConfig.Panel p, Content c, List<ScreenRectangle> taken) {
        if (!p.on || c == null) return;
        // its own side first, then the other side, then the same again a bit smaller
        ScreenRectangle spot = null;
        int size = p.size;
        for (; spot == null && size >= HudConfig.SIZES[0]; size -= 25) {
            spot = spot(g, p.anchor, p.anchor.right(), c, size, taken);
            if (spot == null) spot = spot(g, p.anchor, !p.anchor.right(), c, size, taken);
        }
        size += 25;
        if (spot == null) {   // a very full screen: better on top of something than gone
            size = p.size;
            spot = spot(g, p.anchor, p.anchor.right(), c, size, List.of());
            if (spot == null) return;
        }
        taken.add(spot);
        float scale = size / 100f;
        g.pose().pushMatrix();
        g.pose().translate(spot.left(), spot.top());
        g.pose().scale(scale, scale);
        c.draw(g);
        g.pose().popMatrix();
    }

    /** The free spot closest to the anchor, looking down first (or up first for the bottom anchors); null if there is none. */
    private static ScreenRectangle spot(GuiGraphicsExtractor g, HudConfig.Anchor anchor, boolean right, Content c, int size, List<ScreenRectangle> taken) {
        int w = (c.width() * size + 99) / 100, h = (c.height() * size + 99) / 100;
        int x = right ? g.guiWidth() - MARGIN - w : MARGIN, lowest = g.guiHeight() - BOTTOM - h;
        if (x < MARGIN || lowest < MARGIN) return null;
        int start = anchor.top() ? MARGIN : anchor.bottom() ? lowest : Math.max(MARGIN, Math.min(lowest, (g.guiHeight() - h) / 2));
        for (int dir : anchor.bottom() ? new int[]{-1, 1} : new int[]{1, -1}) {
            for (int y = start; y >= MARGIN && y <= lowest; y += dir) {
                ScreenRectangle b = new ScreenRectangle(x, y - GAP, w, h + 2 * GAP);
                if (taken.stream().noneMatch(b::overlaps)) return new ScreenRectangle(x, y, w, h);
            }
        }
        return null;
    }
}
