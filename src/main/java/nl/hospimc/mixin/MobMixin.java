package nl.hospimc.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import nl.hospimc.registry.ModItems;
import nl.hospimc.world.Calls;
import nl.hospimc.world.Rampenplan;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Patients and bosses of a call or a Rampenplan don't burn in daylight, so one by day is worth as much as one by night. */
@Mixin(Mob.class)
public abstract class MobMixin {
    @Inject(method = "isSunBurnTick", at = @At("HEAD"), cancellable = true)
    private void hospimc$sunproofPatients(CallbackInfoReturnable<Boolean> cir) {
        var tags = ((Mob) (Object) this).entityTags();
        if (tags.contains(Calls.TAG) || tags.contains(Rampenplan.TAG)) cir.setReturnValue(false);
    }

    /** A Santa hat gives no shade: at Christmas monsters burn as they always do. */
    @ModifyExpressionValue(method = "burnUndead", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Mob;getItemBySlot(Lnet/minecraft/world/entity/EquipmentSlot;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack hospimc$noShade(ItemStack hat) { return hat.is(ModItems.KERSTMUTS) ? ItemStack.EMPTY : hat; }
}
