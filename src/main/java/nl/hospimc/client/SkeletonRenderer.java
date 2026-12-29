package nl.hospimc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.SkeletonRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.phys.Vec3;
import nl.hospimc.block.FurnitureBlock;
import nl.hospimc.block.TeachingSkeletonBlock;

/** The bones on the stand: a vanilla skeleton that is never in the world, so any hat sits right. */
public class SkeletonRenderer implements BlockEntityRenderer<TeachingSkeletonBlock.Entity, SkeletonRenderer.State> {
    private final EntityRenderDispatcher entities;

    public SkeletonRenderer(BlockEntityRendererProvider.Context ctx) { entities = ctx.entityRenderer(); }

    public static class State extends BlockEntityRenderState {
        EntityRenderState skeleton;
        float yaw, sway;
    }

    @Override
    public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(TeachingSkeletonBlock.Entity be, State s, float partial, Vec3 camera, ModelFeatureRenderer.CrumblingOverlay crumbling) {
        BlockEntityRenderer.super.extractRenderState(be, s, partial, camera, crumbling);
        s.skeleton = null;
        Skeleton k = be.bones();
        if (k == null) return;
        if (k.getItemBySlot(EquipmentSlot.HEAD) != be.hat()) k.setItemSlot(EquipmentSlot.HEAD, be.hat());
        s.yaw = be.getBlockState().getValue(FurnitureBlock.FACING).toYRot();
        s.skeleton = entities.extractEntity(k, partial);
        s.skeleton.lightCoords = s.lightCoords;
        s.skeleton.shadowPieces.clear();
        s.skeleton.nameTag = null;
        if (s.skeleton instanceof SkeletonRenderState r) {
            r.bodyRot = r.yRot = r.xRot = 0;
            r.ageInTicks = 0;   // hangs still, unless he rattles
        }
        s.sway = be.isShaking() ? (float) Math.sin((be.getLevel().getGameTime() + partial) * 2.3) * 5 : 0;
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
        if (s.skeleton == null) return;
        pose.pushPose();
        pose.translate(0.5f, 1.5f / 16, 0.5f);
        pose.rotateDegrees(Axis.YP, -s.yaw);
        pose.rotateDegrees(Axis.ZP, s.sway);
        pose.scale(0.94f, 0.94f, 0.94f);
        entities.submit(s.skeleton, camera, 0, 0, 0, pose, out);
        pose.popPose();
    }
}
