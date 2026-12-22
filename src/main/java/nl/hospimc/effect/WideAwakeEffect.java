package nl.hospimc.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/** Hospital Coffee at work: weapon abilities recharge 20% faster while this lasts (see MedicalWeapon.startCooldown). */
public class WideAwakeEffect extends MobEffect {
    public WideAwakeEffect() {
        super(MobEffectCategory.BENEFICIAL, 0x8B5A2B);
    }
}
