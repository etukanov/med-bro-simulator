package nl.hospimc.client.map;

import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.storage.LevelResource;
import nl.hospimc.HospiMC;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

/**
 * Remembers every chunk the client has had loaded, also after quitting, so both maps can show it. Kept per world and per
 * dimension: a singleplayer world has it in its own folder (hospimc-map), so it is copied and deleted together with the
 * world; a server's is in hospimc-map in the game folder, under the id the server sends ({@link nl.hospimc.map.MapWorld}).
 * Everything runs on the client thread except reading and writing files, which one background thread does in order.
 */
final class MapMemory {
    private static final String FOLDER = "hospimc-map";
    /** How long to wait for a server's id before going by its address (a server without the mod never sends one). */
    private static final int ID_WAIT = 100;
    private static final int SAVE_EVERY = 600, KEEP_FULL = 200, KEEP_SMALL = 1200;
    /** Time for new chunks per tick, and how many known ones to look at again for changes. */
    private static final long NEW_CHUNK_NANOS = 2_000_000;
    private static final int RESCAN_FAR = 2;

    private static final int[] COLORS = new int[256];

    private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "HospiMC map files");
        t.setDaemon(true);
        return t;
    });
    private static final Queue<Runnable> LOADED = new ConcurrentLinkedQueue<>();

    private static ClientLevel level;
    private static UUID worldId;
    private static int waited;
    private static long ticks;
    /** Goes up whenever a map drawn from this would look different. */
    private static int version;

    /** The open dimension; null while we don't know yet which world this is. */
    private static Path dir;
    private static final Map<Long, MapRegion> REGIONS = new HashMap<>();
    /** Regions with a file or anything in memory; the rest is unexplored. */
    private static final Set<Long> KNOWN = new HashSet<>();
    /** Loaded chunks: the ones that still have to be read, and the ones to check again in turn. */
    private static final LongLinkedOpenHashSet FRESH = new LongLinkedOpenHashSet(), SEEN = new LongLinkedOpenHashSet();
    private static final byte[] SCAN = new byte[256];

    private MapMemory() {}

    static int version() { return version; }

    // ---- what happens in the game

    static void joined() {
        close();
        worldId = null;
        waited = 0;
    }

    static void worldId(UUID id) {
        worldId = id;
        // if we had already settled for the address, tick() moves over to the right folder
    }

    static void chunkLoaded(ClientLevel in, LevelChunk chunk) {
        enter(in);
        FRESH.add(key(chunk.getPos().x(), chunk.getPos().z()));
    }

    static void stopping() {
        close();
        IO.shutdown();
        try {
            if (!IO.awaitTermination(10, TimeUnit.SECONDS)) HospiMC.LOGGER.warn("The map could not be saved in time");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    static void tick(Minecraft mc) {
        ticks++;
        enter(mc.level);
        if (level == null || mc.player == null) return;
        Path want = folder(mc);
        if (want != null && !want.equals(dir)) {
            close();
            open(want);
        }
        if (dir == null) return;
        drain();

        int playerY = mc.player.getBlockY(), pcx = mc.player.getBlockX() >> 4, pcz = mc.player.getBlockZ() >> 4;
        long stop = System.nanoTime() + NEW_CHUNK_NANOS;
        for (int n = FRESH.size(); n > 0 && System.nanoTime() < stop; n--) {
            long k = FRESH.removeFirstLong();
            if (!scan(k, playerY)) FRESH.add(k);
        }
        // right around the player changes show at once, further away within seconds
        if (ticks % 5 == 0) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) scan(key(pcx + dx, pcz + dz), playerY);
        for (int n = Math.min(RESCAN_FAR, SEEN.size()); n > 0; n--) scan(SEEN.removeFirstLong(), playerY);

        if (ticks % SAVE_EVERY == 0) for (MapRegion r : REGIONS.values()) save(r);
        if (ticks % 20 == 0) forgetUnused();
    }

    private static void enter(ClientLevel now) {
        if (now == level) return;
        close();
        FRESH.clear();
        SEEN.clear();
        level = now;
    }

    /** Reads one chunk into the map. False when it has to wait for its region's file. */
    private static boolean scan(long k, int playerY) {
        int cx = keyX(k), cz = keyZ(k);
        LevelChunk chunk = Terrain.chunk(level, cx, cz);
        if (chunk == null) return true;
        MapRegion r = region(cx >> 5, cz >> 5);
        if (r.full == null) {
            askFull(r);
            return false;
        }
        boolean north = Terrain.scan(level, chunk, playerY, SCAN);
        if (r.put(cx, cz, SCAN, north)) version++;
        SEEN.addAndMoveToLast(k);
        return true;
    }

    // ---- for the maps

    /**
     * Colors (ARGB, 0 = unexplored) of a cols × rows grid. Cell (0,0) is world (x0, z0), which must be multiples of zoom;
     * each cell is zoom blocks. What still has to come from disk is 0 now and raises {@link #version} when it's there.
     */
    static int[] sample(int x0, int z0, int zoom, int cols, int rows) {
        int[] out = new int[cols * rows];
        if (dir == null) return out;
        drain();
        if (COLORS[4] == 0) for (int i = 4; i < 256; i++) COLORS[i] = 0xFF000000 | MapColor.getColorFromPackedId(i);
        int size = MapRegion.SIZE;
        for (int r0 = 0; r0 < rows; ) {
            int rz = Math.floorDiv(z0 + r0 * zoom, size), r1 = Math.min(rows, ((rz + 1) * size - z0 + zoom - 1) / zoom);
            for (int c0 = 0; c0 < cols; ) {
                int rx = Math.floorDiv(x0 + c0 * zoom, size), c1 = Math.min(cols, ((rx + 1) * size - x0 + zoom - 1) / zoom);
                MapRegion r = look(rx, rz, zoom);
                if (r != null) {
                    boolean full = zoom < MapRegion.STEP && r.full != null;
                    byte[] src = full ? r.full : r.small;
                    int step = full ? 1 : MapRegion.STEP, width = size / step;
                    if (src != null) for (int row = r0; row < r1; row++) {
                        int line = (z0 + row * zoom - rz * size) / step * width, bx = x0 - rx * size, o = row * cols;
                        for (int c = c0; c < c1; c++) out[o + c] = COLORS[src[line + (bx + c * zoom) / step] & 0xFF];
                    }
                }
                c0 = c1;
            }
            r0 = r1;
        }
        return out;
    }

    /** Keeps what a map on screen shows in memory while it doesn't need to be drawn anew. */
    static void touch(int x0, int z0, int zoom, int cols, int rows) {
        if (dir == null) return;
        int size = MapRegion.SIZE;
        for (int rz = Math.floorDiv(z0, size); rz <= Math.floorDiv(z0 + rows * zoom, size); rz++)
            for (int rx = Math.floorDiv(x0, size); rx <= Math.floorDiv(x0 + cols * zoom, size); rx++) look(rx, rz, zoom);
    }

    private static MapRegion look(int rx, int rz, int zoom) {
        if (!KNOWN.contains(key(rx, rz))) return null;
        MapRegion r = region(rx, rz);
        if (zoom < MapRegion.STEP) askFull(r);
        else askSmall(r);
        return r;
    }

    // ---- regions and files

    private static MapRegion region(int rx, int rz) {
        long k = key(rx, rz);
        KNOWN.add(k);
        MapRegion r = REGIONS.computeIfAbsent(k, q -> new MapRegion(rx, rz));
        r.used = ticks;
        return r;
    }

    private static void askFull(MapRegion r) {
        if (r.full != null || r.fullAsked) return;
        r.fullAsked = true;
        load(r, true);
    }

    private static void askSmall(MapRegion r) {
        if (r.small != null || r.smallAsked || r.fullAsked) return;
        r.smallAsked = true;
        load(r, false);
    }

    private static void load(MapRegion r, boolean full) {
        Path from = dir, file = dir.resolve(MapRegion.fileName(r.x, r.z));
        IO.execute(() -> {
            byte[][] data = null;
            try {
                if (Files.exists(file)) data = MapRegion.read(file, full);
            } catch (IOException e) {
                HospiMC.LOGGER.warn("Can't read {}, this part of the map starts over", file, e);
            }
            byte[][] got = data;
            LOADED.add(() -> {
                if (!from.equals(dir) || REGIONS.get(key(r.x, r.z)) != r) return;
                if (r.small == null) r.small = got == null ? new byte[MapRegion.SMALL * MapRegion.SMALL] : got[0];
                if (full && r.full == null) r.full = got == null ? new byte[MapRegion.SIZE * MapRegion.SIZE] : got[1];
                if (got != null) version++;
            });
        });
    }

    private static void drain() {
        for (Runnable r; (r = LOADED.poll()) != null; ) r.run();
    }

    private static void save(MapRegion r) {
        if (!r.dirty) return;
        r.dirty = false;
        Path file = dir.resolve(MapRegion.fileName(r.x, r.z));
        byte[] full = r.full.clone(), small = r.small.clone();
        IO.execute(() -> {
            try {
                MapRegion.write(file, full, small);
            } catch (IOException e) {
                HospiMC.LOGGER.warn("Can't save {}", file, e);
            }
        });
    }

    private static void forgetUnused() {
        for (Iterator<MapRegion> it = REGIONS.values().iterator(); it.hasNext(); ) {
            MapRegion r = it.next();
            if (r.full != null && ticks - r.used > KEEP_FULL) {
                save(r);
                r.full = null;
                r.fullAsked = false;
            }
            if (ticks - r.used > KEEP_SMALL) it.remove();
        }
    }

    private static void open(Path folder) {
        dir = folder;
        // chunks that came in before we knew where to keep them
        FRESH.addAll(SEEN);
        SEEN.clear();
        IO.execute(() -> {
            Set<Long> found = new HashSet<>();
            if (Files.isDirectory(folder)) {
                try (Stream<Path> files = Files.list(folder)) {
                    files.forEach(f -> {
                        String[] p = f.getFileName().toString().split("\\.");
                        if (p.length != 3 || !p[2].equals("hmap")) return;
                        try {
                            found.add(key(Integer.parseInt(p[0]), Integer.parseInt(p[1])));
                        } catch (NumberFormatException ignored) {
                            // not one of ours
                        }
                    });
                } catch (IOException e) {
                    HospiMC.LOGGER.warn("Can't read the map in {}", folder, e);
                }
            }
            LOADED.add(() -> {
                if (!folder.equals(dir)) return;
                KNOWN.addAll(found);
                version++;
            });
        });
    }

    static void close() {
        if (dir == null) return;
        for (MapRegion r : REGIONS.values()) save(r);
        REGIONS.clear();
        KNOWN.clear();
        dir = null;
        version++;
    }

    /** Where this dimension's map is kept, or null while waiting for the server to say which world it is. */
    private static Path folder(Minecraft mc) {
        Path world;
        if (mc.getSingleplayerServer() != null) {
            world = mc.getSingleplayerServer().getWorldPath(LevelResource.ROOT).normalize().resolve(FOLDER);
        } else {
            String name;
            if (worldId != null) name = worldId.toString();
            else if (waited++ < ID_WAIT) return null;
            else {
                ServerData server = mc.getCurrentServer();
                name = "address_" + (server == null ? "unknown" : server.ip.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9.-]", "_"));
            }
            world = FabricLoader.getInstance().getGameDir().resolve(FOLDER).resolve(name);
        }
        // the server picks the dimension's name, so it must not be able to point outside our folder
        return world.resolve(level.dimension().identifier().toString().replaceAll("[:/]", "~"));
    }

    private static long key(int x, int z) { return (long) x << 32 | z & 0xFFFFFFFFL; }

    private static int keyX(long k) { return (int) (k >> 32); }

    private static int keyZ(long k) { return (int) k; }
}
