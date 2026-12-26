package nl.hospimc.worldgen;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.MinecraftServer;
import nl.hospimc.HospiMC;

/**
 * Terralith 3.0.0 ships 366 buildings saved in older Minecraft versions, and the game converts each one when it is first needed. When several
 * worldgen threads do that at the same time they can wait for each other forever: a new world then hangs at "Selecting global world spawn"
 * (Terralith issue 280, also without our mod). So load them all beforehand, on one thread. Its biomes are in tools/small_structures.py.
 */
public final class Terralith {
    private Terralith() {}

    public static void init() {
        ServerLifecycleEvents.SERVER_STARTING.register(Terralith::loadBuildings);
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, success) -> loadBuildings(server));   // /reload forgets them
    }

    private static void loadBuildings(MinecraftServer server) {
        var templates = server.getStructureTemplateManager();
        var ids = templates.listTemplates().filter(id -> id.getNamespace().equals("terralith")).toList();
        if (ids.isEmpty()) return;   // not installed, as a mod or as a datapack
        long start = System.nanoTime();
        ids.forEach(templates::get);
        HospiMC.LOGGER.info("Loaded {} Terralith buildings in {} ms", ids.size(), (System.nanoTime() - start) / 1_000_000);
    }
}
