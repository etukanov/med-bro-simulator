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
import net.minecraft.world.phys.Vec3;
import nl.hospimc.block.FurnitureBlock;
import nl.hospimc.block.HospitalClockBlock;

/** The hands of the Hospital Clock. */
public class ClockRenderer implements BlockEntityRenderer<HospitalClockBlock.Entity, ClockRenderer.State> {
    private static final int BLACK = 0xFF1E2026, RED = 0xFFCE2426;

    public ClockRenderer(BlockEntityRendererProvider.Context ctx) {}

    public static class State extends BlockEntityRenderState {
        float yaw;
        /** Hours since midnight. */
        double hours;
    }

    @Override
    public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(HospitalClockBlock.Entity be, State s, float partial, Vec3 camera, ModelFeatureRenderer.CrumblingOverlay crumbling) {
        BlockEntityRenderer.super.extractRenderState(be, s, partial, camera, crumbling);
        s.yaw = be.getBlockState().getValue(FurnitureBlock.FACING).toYRot();
        s.hours = be.getLevel() == null ? 10 : Math.floorMod(be.getLevel().getOverworldClockTime() + 6000, 24_000L) / 1000.0;
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0.5f, 0.5f, 0.5f);
        pose.rotateDegrees(Axis.YP, -s.yaw);
        pose.translate(0, 0, 0.5f - 14 / 16f);
        pose.scale(1 / 16f, -1 / 16f, 1 / 16f);   // from here in pixels, y down
        hand((float) (s.hours % 12 * 30), 0.55f, 3.1f, 0.1f, BLACK, s.lightCoords, pose, out);
        hand((float) (s.hours % 1 * 360), 0.35f, 4.7f, 0.18f, BLACK, s.lightCoords, pose, out);
        hand(45, 0.5f, 0.5f, 0.26f, RED, s.lightCoords, pose, out);
        pose.popPose();
    }

    private static void hand(float angle, float half, float length, float height, int color, int light, PoseStack pose, SubmitNodeCollector out) {
        pose.pushPose();
        pose.translate(0, 0, height);
        pose.rotateDegrees(Axis.ZP, angle);
        out.submitTextBackground(pose, -half, -length, half, half, color, Font.DisplayMode.NORMAL, light);
        pose.popPose();
    }
}
