package nl.hospimc.mixin;

import net.minecraft.server.network.ServerGamePacketListenerImpl;
import nl.hospimc.gear.Gear;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * Creative mode sends inventory edits slot by slot and the server only accepts slots 1-45 (vanilla's last one is the
 * off-hand). Our trinket and backpack slots come right after (46-48), so the limit moves up by Gear.SIZE.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerImplMixin {
    @ModifyConstant(method = "handleSetCreativeModeSlot", constant = @Constant(intValue = 45))
    private int hospimc$acceptGearSlots(int last) {
        return last + Gear.SIZE;
    }
}
