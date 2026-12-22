package nl.hospimc.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.level.Level;
import nl.hospimc.career.SubSpecialty;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tells the sub-specialties when a player finished a meal. */
@Mixin(FoodProperties.class)
public abstract class FoodPropertiesMixin {
    @Inject(method = "onConsume", at = @At("TAIL"))
    private void hospimc$meal(Level level, LivingEntity eater, ItemStack stack, Consumable consumable, CallbackInfo ci) {
        if (eater instanceof ServerPlayer p) SubSpecialty.onMeal(p);
    }
}
