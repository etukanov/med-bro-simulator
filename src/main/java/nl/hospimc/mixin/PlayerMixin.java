package nl.hospimc.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ItemStackWithSlot;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import nl.hospimc.gear.Gear;
import nl.hospimc.gear.GearHolder;
import nl.hospimc.item.ClassKit;
import nl.hospimc.world.Bijscholing;
import nl.hospimc.world.SiteLock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Gives every player the trinket + backpack slots, saves them with the player, and drops them on death. Also the sweep course of the Lecture Hall. */
@Mixin(Player.class)
public abstract class PlayerMixin implements GearHolder {
    /** Mod weapons aren't in the #swords tag, so only the Lecture Hall's sweep course makes them sweep. */
    @ModifyExpressionValue(method = "isSweepAttack", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;is(Lnet/minecraft/tags/TagKey;)Z"))
    private boolean hospimc$sweeps(boolean sword) {
        Player self = (Player) (Object) this;
        return sword || Bijscholing.sweepShare(self.level(), self.getMainHandItem()) > 0;
    }

    @Inject(method = "doSweepAttack", at = @At("HEAD"), cancellable = true)
    private void hospimc$weakerSweep(Entity target, float baseDamage, DamageSource source, float charge, CallbackInfo ci) {
        Player self = (Player) (Object) this;
        float share = Bijscholing.sweepShare(self.level(), self.getMainHandItem());
        if (share <= 0) return;
        if (self instanceof ServerPlayer p) ClassKit.sweep(p.level(), p, target, baseDamage * share);
        ci.cancel();
    }

    /** What buckets ask before they pour or scoop. */
    @Inject(method = "mayUseItemAt", at = @At("HEAD"), cancellable = true)
    private void hospimc$sealed(BlockPos pos, Direction side, ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof ServerPlayer p && SiteLock.stopsBuilding(p, pos, side, stack)) cir.setReturnValue(false);
    }

    @Unique
    private static final String HOSPIMC_GEAR_KEY = "HospiMCGear";

    @Unique
    private SimpleContainer hospimc$gear;

    /** Lazy: the inventory menu asks for it from inside Player's constructor, before field initialisers would run. */
    @Override
    public SimpleContainer hospimc$gear() {
        if (hospimc$gear == null) hospimc$gear = Gear.create();
        return hospimc$gear;
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void hospimc$saveGear(ValueOutput output, CallbackInfo ci) {
        ValueOutput.TypedOutputList<ItemStackWithSlot> list = output.list(HOSPIMC_GEAR_KEY, ItemStackWithSlot.CODEC);
        SimpleContainer g = hospimc$gear();
        for (int i = 0; i < g.getContainerSize(); i++) {
            ItemStack s = g.getItem(i);
            if (!s.isEmpty()) list.add(new ItemStackWithSlot(i, s));
        }
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void hospimc$loadGear(ValueInput input, CallbackInfo ci) {
        SimpleContainer g = hospimc$gear();
        g.clearContent();
        for (ItemStackWithSlot s : input.listOrEmpty(HOSPIMC_GEAR_KEY, ItemStackWithSlot.CODEC)) {
            if (s.isValidInContainer(g.getContainerSize())) g.setItem(s.slot(), s.stack());
        }
    }

    @Inject(method = "dropEquipment", at = @At("TAIL"))
    private void hospimc$dropGear(ServerLevel level, CallbackInfo ci) {
        Gear.dropOnDeath((Player) (Object) this, level);
    }
}
