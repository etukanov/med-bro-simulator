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
import net.minecraft.world.phys.Vec3;
import nl.hospimc.block.NumberBlock;
import nl.hospimc.registry.ModBlocks;

/** The red digits on a number display. The ticket machine keeps its number to itself. */
public class NumberRenderer implements BlockEntityRenderer<NumberBlock.Entity, NumberRenderer.State> {
    private static final int FULL_BRIGHT = 0xF000F0, RED = 0xFFFF3B30, DIM = 0xFF8A2A26;
    /** Blocks per font pixel. */
    private static final float DIGITS = 0.75f / 18, LABEL = 0.4f / 60;

    private final Font font;

    public NumberRenderer(BlockEntityRendererProvider.Context ctx) { font = ctx.font(); }

    public static class State extends BlockEntityRenderState {
        String number = "";
        float yaw;
    }

    @Override
    public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(NumberBlock.Entity be, State s, float partial, Vec3 camera, ModelFeatureRenderer.CrumblingOverlay crumbling) {
        BlockEntityRenderer.super.extractRenderState(be, s, partial, camera, crumbling);
        s.number = be.getBlockState().is(ModBlocks.NUMBER_DISPLAY) ? NumberBlock.text(be.number()) : "";
        s.yaw = be.getBlockState().getValue(NumberBlock.FACING).toYRot();
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
        if (s.number.isEmpty()) return;
        pose.pushPose();
        pose.translate(0.5f, 8 / 16f, 0.5f);
        pose.rotateDegrees(Axis.YP, -s.yaw);
        pose.translate(0, 0, 0.5f - 13.4f / 16);
        text(s.number, 0.09f, DIGITS, RED, pose, out);
        text("NOW SERVING", 0.23f, LABEL, DIM, pose, out);
        pose.popPose();
    }

    private void text(String text, float top, float scale, int color, PoseStack pose, SubmitNodeCollector out) {
        pose.pushPose();
        pose.translate(-font.width(text) * scale / 2, top, 0);
        pose.scale(scale, -scale, scale);
        out.submitText(pose, 0, 0, Component.literal(text).getVisualOrderText(), false, Font.DisplayMode.NORMAL, FULL_BRIGHT, color, 0, 0);
        pose.popPose();
    }
}
