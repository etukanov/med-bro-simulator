package nl.hospimc.mixin;

import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import nl.hospimc.world.Calls;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Some Code Zwart mini-bosses hit through part of your armor. */
@Mixin(CombatRules.class)
abstract class CombatRulesMixin {
    @ModifyVariable(method = "getDamageAfterAbsorb", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private static float hospimc$pierceArmor(float armor, LivingEntity victim, float damage, DamageSource source) { return Calls.armorAgainst(source, armor); }
}
