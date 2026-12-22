package nl.hospimc.mixin.client;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import nl.hospimc.client.DropGuard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The drop key in the game: Legendary gear asks for a second press. */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @WrapWithCondition(method = "handleKeybinds", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;dropItem(Lnet/minecraft/client/player/LocalPlayer;Z)V"))
    private boolean hospimc$confirmDrop(MultiPlayerGameMode gameMode, LocalPlayer player, boolean all) {
        return DropGuard.allowInGame(player.getInventory().getSelectedItem(), player.getInventory().getSelectedSlot());
    }
}
