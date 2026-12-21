package nl.hospimc.client.map;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import nl.hospimc.HospiMC;
import nl.hospimc.map.MapMarkers;

import java.util.List;

/**
 * Client side of the map: the minimap HUD (key N cycles zoom / off), the big map (key M) and receiving markers.
 * Works on any server; without HospiMC on the server you just get terrain and no markers.
 */
public class MapClient implements ClientModInitializer {
    public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(HospiMC.id("map"));
    public static KeyMapping MAP_KEY, MINIMAP_KEY;

    @Override
    public void onInitializeClient() {
        MapState.load();
        MAP_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.hospimc.open_map", InputConstants.KEY_M, CATEGORY));
        MINIMAP_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.hospimc.minimap_zoom", InputConstants.KEY_N, CATEGORY));
        HudElementRegistry.addLast(HospiMC.id("minimap"), new MinimapHud());

        ClientPlayNetworking.registerGlobalReceiver(MapMarkers.TYPE, (payload, ctx) -> MapState.markers = payload.markers());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> MapState.markers = List.of());

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (MAP_KEY.consumeClick()) {
                if (mc.player != null && mc.gui.screen() == null) mc.gui.setScreen(new MapScreen());
            }
            while (MINIMAP_KEY.consumeClick()) {
                MapState.minimapZoomIndex = Math.floorMod(MapState.minimapZoomIndex + 1, MapState.MINIMAP_ZOOMS.length);
                MapState.save();
                MinimapHud.refresh(mc);
                if (mc.player != null) {
                    int z = MapState.minimapZoom();
                    mc.player.sendOverlayMessage(Component.literal(z == 0 ? "Minimap off (press again to turn it on)"
                            : "Minimap: 1 pixel = " + z + (z == 1 ? " block" : " blocks")).withStyle(ChatFormatting.GRAY));
                }
            }
            if (mc.level != null && mc.player != null && mc.level.getGameTime() % 5 == 0) MinimapHud.refresh(mc);
        });
    }
}
