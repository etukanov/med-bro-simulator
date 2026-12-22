package nl.hospimc.client.boss;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import nl.hospimc.HospiMC;
import nl.hospimc.world.BossLook;

import java.util.EnumMap;
import java.util.Map;

/**
 * Draws the mobs that have a {@link BossLook}, whatever kind of mob they are; the dispatcher mixin sends them here.
 * There is one renderer per look, because each look has its own model.
 */
public class BossRenderer extends HumanoidMobRenderer<Mob, BossRenderState, BossModel> {
    /** Made again on every resource reload, together with the vanilla renderers. */
    private static final Map<BossLook, BossRenderer> RENDERERS = new EnumMap<>(BossLook.class);

    private final BossModel.Shape shape;
    private final Identifier texture;

    private BossRenderer(EntityRendererProvider.Context context, BossLook look, BossModel.Shape shape) {
        super(context, new BossModel(context.bakeLayer(layer(look)), shape.pole()), 0.5f * shape.scale());
        this.shape = shape;
        this.texture = HospiMC.id("textures/entity/boss/" + look.id() + ".png");
    }

    static ModelLayerLocation layer(BossLook look) { return new ModelLayerLocation(HospiMC.id("boss/" + look.id()), "main"); }

    public static void registerLayers() {
        for (BossLook look : BossLook.values()) ModelLayerRegistry.registerModelLayer(layer(look), () -> BossModel.shape(look).bake());
    }

    public static void create(EntityRendererProvider.Context context) {
        for (BossLook look : BossLook.values()) RENDERERS.put(look, new BossRenderer(context, look, BossModel.shape(look)));
    }

    /** The renderer for this boss, or null if it isn't one with a look of its own. */
    public static BossRenderer forEntity(Entity e) {
        BossLook look = e instanceof Mob ? BossLook.of(e) : null;
        return look == null ? null : RENDERERS.get(look);
    }

    public static BossRenderer forState(Object state) { return state instanceof BossRenderState s ? RENDERERS.get(s.look) : null; }

    @Override
    public BossRenderState createRenderState() { return new BossRenderState(); }

    @Override
    public void extractRenderState(Mob boss, BossRenderState state, float partialTick) {
        super.extractRenderState(boss, state, partialTick);
        BossLook look = BossLook.of(boss);
        if (look != null) state.look = look;
        state.cast = BossLook.cast(boss);
        state.castTicks = Math.max(0, boss.level().getGameTime() - BossLook.castStart(boss) + partialTick);
        if (shape.hidesItem()) {   // it holds something of its own
            state.rightHandItemState.clear();
            state.leftHandItemState.clear();
        }
    }

    @Override
    protected void setupRotations(BossRenderState state, PoseStack pose, float bodyRot, float scale) {
        super.setupRotations(state, pose, bodyRot, scale);
        if (state.cast == BossLook.Cast.FALLEN) {   // flat on its face
            float down = Math.clamp(state.castTicks / 5f, 0f, 1f);
            pose.translate(0, 0.25f * down, 0);
            pose.rotate(Axis.XP.rotationDegrees(-85 * down));
        }
    }

    @Override
    protected void scale(BossRenderState state, PoseStack pose) { pose.scale(shape.scale(), shape.scale(), shape.scale()); }

    @Override
    public Identifier getTextureLocation(BossRenderState state) { return texture; }
}
