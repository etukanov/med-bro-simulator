package nl.hospimc.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.enchantment.EnchantedItemInUse;
import net.minecraft.world.item.enchantment.LevelBasedValue;
import net.minecraft.world.item.enchantment.effects.Ignite;
import net.minecraft.world.phys.Vec3;
import nl.hospimc.world.Exams;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fire Aspect: remembers who lit the fire, because the fire of the student may hurt their examiner and other fire may not. */
@Mixin(Ignite.class)
public abstract class IgniteMixin {
    @Shadow @Final private LevelBasedValue duration;

    @Inject(method = "apply", at = @At("TAIL"))
    private void hospimc$litBy(ServerLevel level, int enchantmentLevel, EnchantedItemInUse item, Entity entity, Vec3 at, CallbackInfo ci) {
        Exams.litBy(item.owner(), entity, duration.calculate(enchantmentLevel));
    }
}
