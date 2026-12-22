package nl.hospimc.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import nl.hospimc.HospiMC;

/** Burnout from too many calls in a row: per level 4% slower and 5% less melee damage. Given and taken away by nl.hospimc.world.Burnout. */
public class BurnoutEffect extends MobEffect {
    public BurnoutEffect() {
        super(MobEffectCategory.HARMFUL, 0x6B4E71);
        addAttributeModifier(Attributes.MOVEMENT_SPEED, HospiMC.id("burnout_speed"), -0.04, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        addAttributeModifier(Attributes.ATTACK_DAMAGE, HospiMC.id("burnout_damage"), -0.05, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }
}
