package nl.hospimc.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The size of the last hit: within the hurt cooldown only what a new hit does on top of it counts. */
@Mixin(LivingEntity.class)
public interface LivingEntityAccessor {
    @Accessor("lastHurt")
    float hospimc$lastHurt();

    @Accessor("lastHurt")
    void hospimc$setLastHurt(float amount);
}
