package nl.hospimc.client.map;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.network.chat.Component;
import nl.hospimc.HospiMC;
import nl.hospimc.client.settings.HudSettings;
import nl.hospimc.map.MapMarkers;
import nl.hospimc.map.MapWorld;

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

        HudSettings.register(new HudSettings.Section("Minimap", List.of(
                new HudSettings.Row("Zoom", "Blocks per pixel, or off (same as key N)",
                        () -> MapState.minimapZoom() == 0 ? "Off" : "1:" + MapState.minimapZoom(),
                        d -> { MapState.minimapZoomIndex = HudSettings.cycle(MapState.minimapZoomIndex, d, MapState.MINIMAP_ZOOMS.length); changed(); }),
                new HudSettings.Row("Size", "Shown smaller when the window is small",
                        () -> Integer.toString(MapState.minimapSize),
                        d -> { MapState.minimapSize = Math.max(MapState.MIN_SIZE, Math.min(MapState.MAX_SIZE, MapState.minimapSize + d * MapState.SIZE_STEP)); changed(); }),
                new HudSettings.Row("Corner", null,
                        () -> MapState.minimapRight ? "Top right" : "Top left",
                        d -> { MapState.minimapRight = !MapState.minimapRight; changed(); }),
                new HudSettings.Row("Shape", null,
                        () -> MapState.minimapRound ? "Round" : "Square",
                        d -> { MapState.minimapRound = !MapState.minimapRound; changed(); }),
                new HudSettings.Row("Player heads", "On: everyone near you. Off: dots for colleagues only",
                        () -> MapState.playerHeads ? "On" : "Off",
                        d -> { MapState.playerHeads = !MapState.playerHeads; changed(); }))));

        ClientPlayNetworking.registerGlobalReceiver(MapMarkers.TYPE, (payload, ctx) -> MapState.markers = payload.markers());
        ClientPlayNetworking.registerGlobalReceiver(MapWorld.TYPE, (payload, ctx) -> MapMemory.worldId(payload.id()));
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> MapMemory.joined());
        ClientChunkEvents.CHUNK_LOAD.register(MapMemory::chunkLoaded);
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> MapMemory.stopping());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> MapState.markers = List.of());

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (MAP_KEY.consumeClick()) {
                if (mc.player != null && mc.gui.screen() == null) mc.gui.setScreen(new MapScreen());
            }
            while (MINIMAP_KEY.consumeClick()) {
                MapState.minimapZoomIndex = Math.floorMod(MapState.minimapZoomIndex + 1, MapState.MINIMAP_ZOOMS.length);
                changed();
                if (mc.player != null) {
                    int z = MapState.minimapZoom();
                    mc.player.sendOverlayMessage(Component.literal(z == 0 ? "Minimap off (press again to turn it on)"
                            : "Minimap: 1 pixel = " + z + (z == 1 ? " block" : " blocks")).withStyle(ChatFormatting.GRAY));
                }
            }
            MapMemory.tick(mc);
            if (mc.level != null && mc.player != null && mc.level.getGameTime() % 5 == 0) MinimapHud.refresh(mc);
        });
    }

    private static void changed() {
        MapState.save();
        MinimapHud.refresh(Minecraft.getInstance());
    }

    /**
     * The part of the screen the minimap takes now, with its coordinates and the call line; empty when it is off.
     * For other HUD elements that want to stay out of its way; works before and after the minimap itself is drawn.
     */
    public static ScreenRectangle minimapBounds(int guiWidth, int guiHeight) {
        return MinimapHud.bounds(Minecraft.getInstance(), guiWidth, guiHeight);
    }

    /** What is already on the HUD for a panel to stay clear of: boss bars, vanilla's effect icons (if shown) and the minimap. */
    public static List<ScreenRectangle> hudObstacles(int guiWidth, int guiHeight) {
        List<ScreenRectangle> out = MinimapHud.obstacles(Minecraft.getInstance(), guiWidth, guiHeight);
        ScreenRectangle map = minimapBounds(guiWidth, guiHeight);
        if (map.width() > 0) out.add(map);
        return out;
    }
}
