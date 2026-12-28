package nl.hospimc.client.staff;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import nl.hospimc.HospiMC;

/**
 * Hospital staff: a villager's head and nose on a body with separate arms and legs. Every look shares this model; hair,
 * coats, beards, buns and glasses are extra boxes that a look simply leaves transparent when it doesn't have them.
 * The box list and texture offsets are repeated in tools/staff_looks.py: change them together.
 */
public class StaffModel extends HumanoidModel<StaffRenderState> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(HospiMC.id("staff"), "main");

    public StaffModel(ModelPart root) {
        super(root);
    }

    /** The guard holds the flashlight up, always. */
    @Override
    public void setupAnim(StaffRenderState state) {
        super.setupAnim(state);
        if (state.look.equals(GuardRenderer.LOOK)) rightArm.xRot = rightArm.xRot * 0.5f - 1.1f;
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4, -10, -4, 8, 10, 8), PartPose.ZERO);
        head.addOrReplaceChild("hat", CubeListBuilder.create()
                .texOffs(32, 0).addBox(-4, -10, -4, 8, 10, 8, new CubeDeformation(0.5f)), PartPose.ZERO);
        head.addOrReplaceChild("extras", CubeListBuilder.create()
                .texOffs(24, 0).addBox(-1, -3, -6, 2, 4, 2)                                  // nose
                .texOffs(64, 0).addBox(-4.5f, -6, -5.3f, 9, 3, 1)                          // glasses, in front of the face
                .texOffs(64, 4).addBox(-2, -9, 4.2f, 4, 4, 3)                                 // bun
                .texOffs(78, 4).addBox(-3, -1.5f, -5, 6, 5, 2)                                // beard
                .texOffs(64, 12).addBox(-4.5f, -11.5f, -4.5f, 9, 3, 9, new CubeDeformation(0.2f)) // cap
                .texOffs(94, 4).addBox(-1.5f, -10, -6, 3, 3, 2)                               // headlamp
                .texOffs(104, 0).addBox(-5.4f, -6, -1.5f, 1, 3, 3)                            // headset, ear side
                .texOffs(112, 0).addBox(-5.2f, -3, -5, 1, 1, 5), PartPose.ZERO);              // headset, microphone
        head.addOrReplaceChild("visor", CubeListBuilder.create()
                .texOffs(0, 68).addBox(-4.5f, 0, -4, 9, 1, 4), PartPose.offsetAndRotation(0, -9, -4.6f, 0.2f, 0, 0));   // eyeshade
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 24).addBox(-4, 0, -3, 8, 12, 6), PartPose.ZERO);
        body.addOrReplaceChild("coat", CubeListBuilder.create()
                .texOffs(28, 24).addBox(-4, 0, -3, 8, 19, 6, new CubeDeformation(0.45f))      // coat, open in front or not
                .texOffs(56, 24).addBox(-4, 0, -3, 8, 17, 6, new CubeDeformation(0.8f))       // apron over it
                .texOffs(84, 24).addBox(1.2f, 3, -4.1f, 2, 3, 1)                              // badge
                .texOffs(96, 24).addBox(-4, 0.5f, 3.6f, 8, 11, 4), PartPose.ZERO);            // backpack
        arm(root, "right_arm", 0, false);
        arm(root, "left_arm", 32, true);
        root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(64, 50).addBox(-2, 0, -2, 4, 12, 4), PartPose.offset(-2, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(80, 50).addBox(-2, 0, -2, 4, 12, 4), PartPose.offset(2, 12, 0));
        return LayerDefinition.create(mesh, 128, 128);
    }

    private static void arm(PartDefinition root, String name, int u, boolean left) {
        float x = left ? -1 : -3;
        root.addOrReplaceChild(name, CubeListBuilder.create()
                .texOffs(u, 50).addBox(x, -2, -2, 4, 12, 4)
                .texOffs(u + 16, 50).addBox(x, -2, -2, 4, 12, 4, new CubeDeformation(0.3f)), PartPose.offset(left ? 5 : -5, 2, 0));
    }
}
