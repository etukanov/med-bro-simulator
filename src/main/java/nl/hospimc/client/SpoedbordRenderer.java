package nl.hospimc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import nl.hospimc.block.SpoedbordBlock;
import nl.hospimc.block.SpoedbordBlockEntity;
import nl.hospimc.block.SpoedbordBlockEntity.Call;
import nl.hospimc.block.SpoedbordBlockEntity.Running;
import nl.hospimc.block.SpoedbordBlockEntity.Screen;

import java.util.List;

/** Draws what's on the Spoedbord: the running calls and the ones you can still take. The screen itself is part of the block model. */
public class SpoedbordRenderer implements BlockEntityRenderer<SpoedbordBlockEntity, SpoedbordRenderer.State> {
    private static final int FULL_BRIGHT = 0xF000F0, LINE = 10, PAD = 4, HEADER = 13;
    private static final int RED = 0xFFC81E20, WHITE = 0xFFF4F4F0, TEXT = 0xFFDCE8F0, DIM = 0xFF7F95A8, PANEL = 0xFF1B2C3F, TRACK = 0xFF35495E, INK = 0xFF10161E;
    /** Blocks between two layers of the picture: enough to keep them apart from afar, too little to see from the side. */
    private static final float LAYER = 0.003f;
    /** How small the waiting calls may get so that they all fit, and how wide a column has to be for a readable name. */
    private static final float SMALLEST = 0.4f;
    private static final int COLUMN = 120, GAP = 6;

    private final Font font;

    public SpoedbordRenderer(BlockEntityRendererProvider.Context ctx) { font = ctx.font(); }

    public static class State extends BlockEntityRenderState {
        Screen screen = Screen.NO_SIGNAL;
        long now;
        float yaw;
        boolean small, standing;
    }

    @Override
    public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(SpoedbordBlockEntity be, State s, float partial, Vec3 camera, ModelFeatureRenderer.CrumblingOverlay crumbling) {
        BlockEntityRenderer.super.extractRenderState(be, s, partial, camera, crumbling);
        BlockState b = be.getBlockState();
        s.screen = be.screen();
        s.now = be.getLevel() == null ? 0 : be.getLevel().getGameTime();
        s.yaw = b.getValue(SpoedbordBlock.FACING).toYRot();
        s.small = b.getValue(SpoedbordBlock.PART) == SpoedbordBlock.Part.SINGLE;
        s.standing = b.getValue(SpoedbordBlock.STANDING);
    }

    /** The picture is much bigger than the block that draws it. */
    @Override
    public boolean shouldRenderOffScreen() { return true; }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
        // Keep in step with tools/spoedbord_assets.py: a frame of 1 pixel, legs of 4 pixels, and how deep the glass sits.
        float perPixel = s.small ? 8 : 4;
        int w = Math.round(((s.small ? 16 : 48) - 2) * perPixel), h = Math.round(((s.small ? 16 : 32) - 2 - (s.standing ? 4 : 0)) * perPixel);
        float unit = 1 / (16 * perPixel);
        pose.pushPose();
        pose.translate(0.5f, 0, 0.5f);
        pose.rotateDegrees(Axis.YP, -s.yaw);
        pose.translate(-w * unit / 2, (s.small ? 1 : 2) - 1 / 16f, s.standing ? 0.5f - 7.25f / 16 : 0.5f - 14.75f / 16);
        pose.scale(unit, -unit, unit);
        draw(new Canvas(pose, out, unit), s.screen, s.now, w, h);
        pose.popPose();
    }

    private void draw(Canvas c, Screen s, long now, int w, int h) {
        c.rect(0, 0, w, HEADER, RED, 1);
        c.rect(PAD + 3, 3, PAD + 5, 10, WHITE, 2);
        c.rect(PAD, 5, PAD + 8, 8, WHITE, 2);
        c.text("SPOED", PAD + 12, 3, WHITE);
        if (s.hospital().isEmpty()) {
            c.centred("NO SIGNAL", w, h / 2 - 6, TEXT);
            c.centred(fit("This screen is not in a hospital", w - 2 * PAD), w, h / 2 + 6, DIM);
            return;
        }
        int left = PAD + 16 + font.width("SPOED");
        c.right(fit(s.hospital(), w - PAD - left), w - PAD, 3, WHITE);

        int y = HEADER + 3;
        List<Running> running = s.running();
        if (running.size() == 1) y = running(c, running.getFirst(), now, w, y);
        else if (!running.isEmpty()) y = running(c, running, now, w, y);
        else {
            c.centred(fit("No call running. Suspiciously quiet.", w - 2 * PAD), w, y + 3, DIM);
            y += LINE + 8;
        }
        c.text("WAITING", PAD, y, DIM);
        y += LINE;
        List<Call> calls = s.waiting();
        if (calls.isEmpty()) {
            c.text(fit("Nobody on duty, no calls", w - 2 * PAD), PAD, y, TEXT);
            return;
        }
        int room = h - y;
        if (calls.size() * LINE > room) {
            waiting(c, calls, PAD, y, w - 2 * PAD, room);
            return;
        }
        boolean tall = calls.size() * 2 * (LINE + 1) <= room;
        int spare = tall ? 0 : room / LINE - calls.size();   // lines left for calls that don't fit on one
        for (Call call : calls) {
            int x = chip(c, call, PAD, y), space = w - PAD - x;
            boolean two = tall || spare > 0 && font.width(call.name()) + 6 + font.width(call.place()) > space;
            if (two) {
                c.text(fit(call.name(), space), x, y, TEXT);
                c.text(fit(call.place(), space), x, y + LINE, DIM);
                if (!tall) spare--;
            } else {
                line(c, call, x, y, space);
            }
            y += tall ? 2 * (LINE + 1) : two ? 2 * LINE : LINE;
        }
    }

    /** A call's name on the left and its place on the right. */
    private void line(Canvas c, Call call, int x, int y, int space) {
        String place = fit(call.place(), Math.max(space / 2, space - font.width(call.name()) - 6));
        c.text(fit(call.name(), space - font.width(place) - 6), x, y, TEXT);
        c.right(place, x + space, y, DIM);
    }

    /** More waiting calls than lines: smaller, in one or two columns, whichever gives the biggest letters. */
    private void waiting(Canvas c, List<Call> calls, int left, int top, int width, int room) {
        float one = Math.min(1, (float) room / (calls.size() * LINE));
        float two = Math.min((width - GAP) / 2f / COLUMN, (float) room / ((calls.size() + 1) / 2 * LINE));
        int columns = two > one ? 2 : 1;
        float scale = Math.max(SMALLEST, Math.max(one, two));
        int rows = (int) (room / (LINE * scale) + 0.01f), all = calls.size();
        // If even that is too small, the last place says how many more there are.
        int fits = all <= rows * columns ? all : Math.max(0, rows * columns - 1), perColumn = all <= rows * columns ? (all + columns - 1) / columns : Math.max(1, rows);
        int space = (int) ((width - GAP * (columns - 1)) / columns / scale), step = (int) ((width + GAP) / columns / scale);
        c.scaled(left, top, scale, () -> {
            for (int i = 0; i < fits; i++) {
                int x = i / perColumn * step, y = i % perColumn * LINE, name = chip(c, calls.get(i), x, y), end = x + space;
                if (columns == 1) line(c, calls.get(i), name, y, end - name);
                else c.text(fit(calls.get(i).name(), end - name), name, y, TEXT);
            }
            if (fits < all) c.text("+" + (all - fits) + " more", fits / perColumn * step, fits % perColumn * LINE, DIM);
        });
    }

    /** The running call's box. Returns where the rest of the screen starts. */
    private int running(Canvas c, Running r, long now, int w, int y) {
        int color = 0xFF000000 | r.call().color(), height = 3 * LINE + 8, x = PAD + 6, end = w - PAD - 3;
        c.rect(PAD, y, w - PAD, y + height, PANEL, 1);
        c.rect(PAD, y, PAD + 3, y + height, color, 2);
        y += 3;
        int name = chip(c, r.call(), x, y);
        String time = "";
        if (r.endsAt() > 0) {
            time = time(r, now);
            c.right(time, end, y, r.endsAt() - now < 120 * 20 ? 0xFFFF6B6B : TEXT);
        }
        c.text(fit(r.call().name(), end - name - (time.isEmpty() ? 0 : font.width(time) + 6)), name, y, WHITE);
        y += LINE + 1;
        c.text(fit(r.objective(), end - x), x, y, TEXT);
        y += LINE;
        if (r.goal() > 0) {
            c.rect(x, y, end, y + 3, TRACK, 2);
            c.rect(x, y, x + (end - x) * r.done() / r.goal(), y + 3, color, 3);
        }
        y += 5;
        String place = fit(r.call().place(), end - x);
        c.text(place, x, y, DIM);
        c.right(fit(r.team(), end - x - font.width(place) - 8), end, y, DIM);
        return y + LINE + 4;
    }

    /** Several calls at once: a smaller box each, from three on only one line, so the calls that wait still fit. */
    private int running(Canvas c, List<Running> calls, long now, int w, int y) {
        boolean small = calls.size() > 2;
        int height = small ? LINE + 3 : 2 * LINE + 4, x = PAD + 6, end = w - PAD - 3;
        for (Running r : calls) {
            int color = 0xFF000000 | r.call().color(), top = y + 2, name = chip(c, r.call(), x, top);
            c.rect(PAD, y, w - PAD, y + height, PANEL, 1);
            c.rect(PAD, y, PAD + 3, y + height, color, 2);
            if (r.goal() > 0) {
                c.rect(x, y + height - 2, end, y + height - 1, TRACK, 2);
                c.rect(x, y + height - 2, x + (end - x) * r.done() / r.goal(), y + height - 1, color, 3);
            }
            if (small) {
                String objective = fit(r.objective(), (end - name) * 7 / 10);
                c.right(objective, end, top, TEXT);
                c.text(fit(r.call().name(), end - name - font.width(objective) - 6), name, top, WHITE);
            } else {
                String team = fit(r.team(), (end - x) / 2);
                String time = "";
                if (r.endsAt() > 0) {
                    time = time(r, now);
                    c.right(time, end, top, r.endsAt() - now < 120 * 20 ? 0xFFFF6B6B : TEXT);
                }
                c.text(fit(r.call().name(), end - name - (time.isEmpty() ? 0 : font.width(time) + 6)), name, top, WHITE);
                c.right(team, end, top + LINE, DIM);
                c.text(fit(r.objective(), end - x - font.width(team) - 6), x, top + LINE, TEXT);
            }
            y += height + 1;
        }
        return y + 2;
    }

    private static String time(Running r, long now) {
        long s = Math.max(0, r.endsAt() - now) / 20;
        return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60;
    }

    /** The triage level on its own colour. Returns where the text after it starts. */
    private int chip(Canvas c, Call call, int x, int y) {
        int rgb = call.color(), w = font.width("ORANJE") + 3;   // the longest one, so the names line up
        boolean bright = (rgb >> 16 & 255) * 3 + (rgb >> 8 & 255) * 6 + (rgb & 255) > 1500;
        c.rect(x, y - 1, x + w, y + 8, 0xFF000000 | rgb, 2);
        c.text(call.level(), x + (w - font.width(call.level())) / 2 + 1, y, bright ? INK : WHITE);
        return x + w + 4;
    }

    /** The text, cut off with dots if it is wider than this. */
    private String fit(String text, int width) {
        if (font.width(text) <= width) return text;
        int dots = font.width("...");
        return width < dots ? "" : font.plainSubstrByWidth(text, width - dots).stripTrailing() + "...";
    }

    /** Draws in pixels from the top left of the screen; a higher layer lies on top. */
    private final class Canvas {
        private final PoseStack pose;
        private final SubmitNodeCollector out;
        private final float unit;

        Canvas(PoseStack pose, SubmitNodeCollector out, float unit) {
            this.pose = pose;
            this.out = out;
            this.unit = unit;
        }

        void rect(int x0, int y0, int x1, int y1, int color, int layer) {
            if (x1 <= x0) return;
            onLayer(layer, () -> out.order(layer).submitTextBackground(pose, x0, y0, x1, y1, color, Font.DisplayMode.NORMAL, FULL_BRIGHT));
        }

        void text(String text, int x, int y, int color) {
            if (text.isEmpty()) return;
            onLayer(4, () -> out.order(4).submitText(pose, x, y, Component.literal(text).getVisualOrderText(), false, Font.DisplayMode.NORMAL, FULL_BRIGHT, color, 0, 0));
        }

        void right(String text, int x, int y, int color) { text(text, x - font.width(text), y, color); }

        void centred(String text, int width, int y, int color) { text(text, (width - font.width(text)) / 2, y, color); }

        /** Whatever draws does is this much smaller, counted from x and y. */
        void scaled(int x, int y, float scale, Runnable draws) {
            pose.pushPose();
            pose.translate(x, y, 0);
            pose.scale(scale, scale, 1);
            draws.run();
            pose.popPose();
        }

        private void onLayer(int layer, Runnable draw) {
            pose.pushPose();
            pose.translate(0, 0, layer * LAYER / unit);
            draw.run();
            pose.popPose();
        }
    }
}
