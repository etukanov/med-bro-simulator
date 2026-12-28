package nl.hospimc.client.staff;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.Identifier;
import nl.hospimc.HospiMC;
import nl.hospimc.helper.PatientEntity;

/** Draws the patients of the Spreekuur and the people of the surprise events: the staff's model in their own clothes (tools/staff_looks.py). */
public class PatientRenderer extends HumanoidMobRenderer<PatientEntity, StaffRenderState, StaffModel> {
    public PatientRenderer(EntityRendererProvider.Context context) {
        super(context, new StaffModel(context.bakeLayer(StaffModel.LAYER)), 0.5f);
    }

    @Override
    public StaffRenderState createRenderState() { return new StaffRenderState(); }

    @Override
    public void extractRenderState(PatientEntity e, StaffRenderState state, float partialTick) {
        super.extractRenderState(e, state, partialTick);
        state.look = e.look();
    }

    @Override
    public Identifier getTextureLocation(StaffRenderState state) { return HospiMC.id("textures/entity/staff/" + state.look + ".png"); }
}
