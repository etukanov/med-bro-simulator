package nl.hospimc.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ItemStackWithSlot;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import nl.hospimc.gear.Gear;
import nl.hospimc.gear.GearHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Gives every player the trinket + backpack slots, saves them with the player, and drops them on death. */
@Mixin(Player.class)
public abstract class PlayerMixin implements GearHolder {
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
