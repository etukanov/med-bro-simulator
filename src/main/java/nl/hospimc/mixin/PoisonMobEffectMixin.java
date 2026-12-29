package nl.hospimc.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.effect.PoisonMobEffect;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import nl.hospimc.gear.Gear;
import nl.hospimc.item.TrinketItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Antigif ampoule: poison hurts half as much. Its damage is plain magic damage, so only here can you tell it's poison. */
@Mixin(PoisonMobEffect.class)
public abstract class PoisonMobEffectMixin {
    @ModifyArg(method = "applyEffectTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;hurtServer(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)Z"), index = 2)
    private float hospimc$weakerPoison(float amount, @Local(argsOnly = true) LivingEntity entity) {
        return entity instanceof Player p && Gear.has(p, TrinketItem.Perk.ANTIVENOM) ? amount * Gear.VENOM_DAMAGE : amount;
    }
}
