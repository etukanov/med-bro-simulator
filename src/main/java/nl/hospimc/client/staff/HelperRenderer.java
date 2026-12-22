package nl.hospimc.client.staff;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.Identifier;
import nl.hospimc.HospiMC;
import nl.hospimc.helper.HelperEntity;

import java.util.Locale;

/** Draws hired helpers with the same model as the hospital staff; their looks are in tools/staff_looks.py too. */
public class HelperRenderer extends HumanoidMobRenderer<HelperEntity, StaffRenderState, StaffModel> {
    public HelperRenderer(EntityRendererProvider.Context context) {
        super(context, new StaffModel(context.bakeLayer(StaffModel.LAYER)), 0.5f);
    }

    @Override
    public StaffRenderState createRenderState() { return new StaffRenderState(); }

    @Override
    public void extractRenderState(HelperEntity e, StaffRenderState state, float partialTick) {
        super.extractRenderState(e, state, partialTick);
        state.look = e.helperType().name().toLowerCase(Locale.ROOT);
    }

    @Override
    public Identifier getTextureLocation(StaffRenderState state) { return HospiMC.id("textures/entity/staff/" + state.look + ".png"); }
}
