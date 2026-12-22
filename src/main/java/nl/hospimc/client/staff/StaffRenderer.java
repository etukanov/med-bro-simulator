package nl.hospimc.client.staff;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.villager.Villager;
import nl.hospimc.HospiMC;
import nl.hospimc.world.StaffLook;

import java.util.HashMap;
import java.util.Map;

/** Draws the villagers that have a {@link StaffLook}; the dispatcher mixin sends them here instead of to the villager renderer. */
public class StaffRenderer extends HumanoidMobRenderer<Villager, StaffRenderState, StaffModel> {
    /** Made again on every resource reload, together with the vanilla renderers. */
    private static StaffRenderer instance;
    private static final Map<String, Identifier> TEXTURES = new HashMap<>();

    private StaffRenderer(EntityRendererProvider.Context context) {
        super(context, new StaffModel(context.bakeLayer(StaffModel.LAYER)), 0.5f);
    }

    public static void create(EntityRendererProvider.Context context) { instance = new StaffRenderer(context); }

    /** The staff renderer if this is a hospital NPC, else null. */
    public static StaffRenderer forEntity(Entity e) { return e instanceof Villager && e.hasAttached(StaffLook.LOOK) ? instance : null; }

    public static StaffRenderer forState(Object state) { return state instanceof StaffRenderState ? instance : null; }

    @Override
    public StaffRenderState createRenderState() { return new StaffRenderState(); }

    @Override
    public void extractRenderState(Villager v, StaffRenderState state, float partialTick) {
        super.extractRenderState(v, state, partialTick);
        state.look = v.getAttachedOrElse(StaffLook.LOOK, "receptionist");
    }

    @Override
    public Identifier getTextureLocation(StaffRenderState state) {
        return TEXTURES.computeIfAbsent(state.look, l -> HospiMC.id("textures/entity/staff/" + l + ".png"));
    }
}
