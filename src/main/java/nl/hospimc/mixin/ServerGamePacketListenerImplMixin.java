package nl.hospimc.mixin;

import net.minecraft.network.chat.ChatType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import nl.hospimc.career.Career;
import nl.hospimc.gear.Gear;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * Creative inventory: creative mode sends inventory edits slot by slot and the server only accepts slots 1-45 (vanilla's last one is the
 * off-hand). Our trinket and backpack slots come right after (46-48), so the limit moves up by Gear.SIZE.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerImplMixin {
    @Shadow public ServerPlayer player;

    @ModifyConstant(method = "handleSetCreativeModeSlot", constant = @Constant(intValue = 45))
    private int hospimc$acceptGearSlots(int last) {
        return last + Gear.SIZE;
    }

    /**
     * Chat shows the class in front of the name: "&lt;[Chirurg] Dr. Eldar&gt; hello". Only the chat line changes, so there is
     * no scoreboard team behind it (teams would make everyone of one class allies).
     */
    @ModifyArg(method = "broadcastChatMessage", index = 2, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/players/PlayerList;broadcastChatMessage(Lnet/minecraft/network/chat/PlayerChatMessage;Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/network/chat/ChatType$Bound;)V"))
    private ChatType.Bound hospimc$classPrefix(ChatType.Bound bound) {
        return new ChatType.Bound(bound.chatType(), Career.chatName(player, bound.name()), bound.targetName());
    }
}
