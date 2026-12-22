package nl.hospimc.client.hud;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import nl.hospimc.HospiMC;
import nl.hospimc.hud.HudState;

/** Client side of the HUD panels: the active buffs list and the call tracker. */
public class HudClient implements ClientModInitializer {
    static volatile HudState state = HudState.EMPTY;

    @Override
    public void onInitializeClient() {
        HudConfig.load();
        HudElementRegistry.addLast(HospiMC.id("hud_panels"), new HudPanels());
        // The buffs list shows the same effects with names and timers, so vanilla's icons would only be in the way.
        HudElementRegistry.replaceElement(VanillaHudElements.MOB_EFFECTS, vanilla -> g -> {
            if (!hidesVanillaEffects()) vanilla.extractRenderState(g);
        });
        ClientPlayNetworking.registerGlobalReceiver(HudState.TYPE, (payload, ctx) -> state = payload);
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> sendReplaces());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> state = HudState.EMPTY);
    }

    /** True while the buffs list takes the place of vanilla's effect icons in the top right corner. */
    public static boolean hidesVanillaEffects() { return HudConfig.BUFFS.on; }

    static void sendReplaces() {
        if (ClientPlayNetworking.canSend(HudState.Replaces.TYPE)) ClientPlayNetworking.send(new HudState.Replaces(HudConfig.CALL.on));
    }
}
