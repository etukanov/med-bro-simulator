package nl.hospimc.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import nl.hospimc.HospiMC;
import nl.hospimc.gear.Gear;

/** Client side of gear: the backpack key (default B) and the drop lock on Legendary gear. */
public class GearClient implements ClientModInitializer {
    public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(HospiMC.id("gear"));
    public static KeyMapping BACKPACK_KEY;

    @Override
    public void onInitializeClient() {
        BACKPACK_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.hospimc.open_backpack", InputConstants.KEY_B, CATEGORY));
        DropGuard.init();
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (BACKPACK_KEY.consumeClick()) {
                if (mc.player != null && mc.gui.screen() == null && ClientPlayNetworking.canSend(Gear.OpenBackpack.TYPE)) {
                    ClientPlayNetworking.send(new Gear.OpenBackpack());
                }
            }
        });
    }
}
