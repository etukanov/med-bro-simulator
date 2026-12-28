package nl.hospimc.client.staff;

import net.minecraft.ChatFormatting;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import nl.hospimc.HospiMC;
import nl.hospimc.helper.PatientEntity;
import nl.hospimc.world.Spreekuur;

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
        // the line vanilla has under a player's name for a scoreboard
        if (state.nameTag != null && e.patience() >= 0) state.scoreText = hearts(e.patience());
    }

    private static Component hearts(int left) {
        return Component.literal("♥".repeat(left)).withStyle(ChatFormatting.RED)
                .append(Component.literal("♡".repeat(Math.max(0, Spreekuur.PATIENCE - left))).withStyle(ChatFormatting.GRAY));
    }

    @Override
    public Identifier getTextureLocation(StaffRenderState state) { return HospiMC.id("textures/entity/staff/" + state.look + ".png"); }
}
