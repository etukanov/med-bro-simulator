package nl.hospimc.client.boss;

import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import nl.hospimc.world.BossLook;

public class BossRenderState extends HumanoidRenderState {
    public BossLook look = BossLook.HYPOCHONDRIAC;
    public BossLook.Cast cast = BossLook.Cast.NONE;
    /** How long it has been in that pose. */
    public float castTicks;
}
