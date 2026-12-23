package nl.hospimc.client.staff;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.Identifier;
import nl.hospimc.HospiMC;
import nl.hospimc.world.GuardEntity;

/** Draws a Bewakingsagent with the same model as the hospital staff; the look is in tools/staff_looks.py. */
public class GuardRenderer extends HumanoidMobRenderer<GuardEntity, StaffRenderState, StaffModel> {
    static final String LOOK = "bewakingsagent";

    public GuardRenderer(EntityRendererProvider.Context context) {
        super(context, new StaffModel(context.bakeLayer(StaffModel.LAYER)), 0.5f);
    }

    @Override
    public StaffRenderState createRenderState() { return new StaffRenderState(); }

    @Override
    public void extractRenderState(GuardEntity e, StaffRenderState state, float partialTick) {
        super.extractRenderState(e, state, partialTick);
        state.look = LOOK;
    }

    @Override
    public Identifier getTextureLocation(StaffRenderState state) { return HospiMC.id("textures/entity/staff/" + state.look + ".png"); }
}
