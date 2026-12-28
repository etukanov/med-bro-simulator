package nl.hospimc.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import nl.hospimc.HospiMC;
import nl.hospimc.ui.PanelData;

/** Client side: the med-bro menu key (default Y), the hospital menu key (default U), and drawing a menu page when the server sends one. */
public class HospiMCClient implements ClientModInitializer {
    public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(HospiMC.id("main"));
    public static KeyMapping MENU_KEY, HOSPITAL_KEY;

    // Always InputConstants.KEY_*: 26.4 numbers keys like SDL, so GLFW codes land on the wrong key. The ids changed with
    // that fix, because options.txt had saved the wrong keys under the old ids.
    @Override
    public void onInitializeClient() {
        MENU_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.hospimc.open_menu", InputConstants.KEY_Y, CATEGORY));
        HOSPITAL_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.hospimc.open_hospital", InputConstants.KEY_U, CATEGORY));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (MENU_KEY.consumeClick()) send(mc, "open");
            while (HOSPITAL_KEY.consumeClick()) send(mc, "openhospital");
        });
        ClientPlayNetworking.registerGlobalReceiver(PanelData.TYPE, (data, ctx) -> {
            Minecraft mc = ctx.client();
            PanelScreen open = mc.gui.screen() instanceof PanelScreen screen ? screen : null;
            if (data.live()) {
                if (open != null) open.update(data);
            } else if (open != null) open.accept(data);
            else mc.gui.setScreen(new PanelScreen(data));
        });
    }

    private static void send(Minecraft mc, String action) {
        if (mc.player != null && mc.gui.screen() == null && ClientPlayNetworking.canSend(PanelData.Action.TYPE))
            ClientPlayNetworking.send(new PanelData.Action(action));
    }
}
