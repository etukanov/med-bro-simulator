package nl.hospimc.client.staff;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.Identifier;
import nl.hospimc.HospiMC;
import nl.hospimc.helper.AngryPatient;

/** Draws a patient who got angry: the same clothes as before, see {@link PatientRenderer}. */
public class AngryPatientRenderer extends HumanoidMobRenderer<AngryPatient, StaffRenderState, StaffModel> {
    public AngryPatientRenderer(EntityRendererProvider.Context context) {
        super(context, new StaffModel(context.bakeLayer(StaffModel.LAYER)), 0.5f);
    }

    @Override
    public StaffRenderState createRenderState() { return new StaffRenderState(); }

    @Override
    public void extractRenderState(AngryPatient e, StaffRenderState state, float partialTick) {
        super.extractRenderState(e, state, partialTick);
        state.look = e.look();
    }

    @Override
    public Identifier getTextureLocation(StaffRenderState state) { return HospiMC.id("textures/entity/staff/" + state.look + ".png"); }
}
