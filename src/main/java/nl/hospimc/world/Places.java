package nl.hospimc.world;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import nl.hospimc.block.PlaceBlock;
import nl.hospimc.worldgen.PlaceStructure;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Finds the buildings of {@link Place} that players are near, and passes on what happens there. */
public final class Places {
    /** A building without anybody around for this long goes back to rest. */
    private static final int FORGET = 20 * 15;
    private static final double NEAR = 24;

    private record Key(ResourceKey<Level> dimension, BlockPos corner) {}

    private static final class Live {
        final Place place;
        long seen;

        Live(Place place) { this.place = place; }
    }

    private static final Map<Key, Live> LIVE = new HashMap<>();
    /** Holding right-click clicks every four ticks: when a player last used something that makes noise. */
    private static final Map<UUID, Long> USED = new HashMap<>();

    private Places() {}

    public static void init() {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, taken, blocked) -> {
            if (blocked || taken <= 0 || !(victim instanceof ServerPlayer p) || source.getEntity() == null) return;
            for (Live l : LIVE.values()) if (l.place.boss != null && l.place.boss == source.getEntity()) l.place.bossHit(p);
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> LIVE.values().forEach(l -> l.place.rest()));   // before the world is saved
    }

    public static void clear() {
        LIVE.clear();
        USED.clear();
        Rusthuis.clear();
    }

    public static void tick(MinecraftServer server) {
        long now = server.getTickCount();
        if (now % 10 == 3) for (ServerPlayer p : server.getPlayerList().getPlayers()) if (!p.isSpectator()) find(p.level(), p.blockPosition());
        if (LIVE.isEmpty()) return;
        for (var e : List.copyOf(LIVE.entrySet())) {
            Place place = e.getValue().place;
            AABB around = AABB.of(place.box).inflate(NEAR);
            List<ServerPlayer> players = place.level.players().stream().filter(p -> p.isAlive() && !p.isSpectator() && around.contains(p.position())).toList();
            if (!players.isEmpty()) e.getValue().seen = now;
            else if (now - e.getValue().seen > FORGET) {
                place.rest();
                LIVE.remove(e.getKey());
                continue;
            }
            if (now % 20 == 0) place.sweep();
            place.tick(players, now);
        }
    }

    /** The building around pos, or null. */
    static Place find(ServerLevel level, BlockPos pos) {
        for (PlaceStructure.Place kind : PlaceStructure.Place.values()) {
            if (level.dimension() != (kind == PlaceStructure.Place.WACHTZAAL ? Level.END : Level.OVERWORLD)) continue;
            Structure s = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(kind.key());
            if (s == null) continue;
            StructureStart start = level.structureManager().getStructureAt(pos, s);
            if (start == null || start.getPieces().isEmpty() || !(start.getPieces().getFirst() instanceof PoolElementStructurePiece piece)) continue;
            return LIVE.computeIfAbsent(new Key(level.dimension(), new BlockPos(piece.getBoundingBox().minX(), piece.getBoundingBox().minY(), piece.getBoundingBox().minZ())), k -> {
                Live l = new Live(switch (kind) {
                    case STUDENTENKOT -> new Kot(level, piece);
                    case RUSTHUIS -> new Rusthuis(level, piece);
                    case WACHTZAAL -> new Wachtzaal(level, piece);
                });
                l.seen = level.getServer().getTickCount();
                return l;
            }).place;
        }
        return null;
    }

    /** The rusthuis this boss calls the numbers in, or null. */
    static Rusthuis bingoOf(Mob boss) {
        for (Live l : LIVE.values()) if (l.place.boss == boss && l.place instanceof Rusthuis r) return r;
        return null;
    }

    /** p clicked a block that may mean something here. False: it doesn't. */
    public static boolean use(ServerPlayer p, BlockPos pos, Block block, BlockHitResult hit) {
        Place place = find(p.level(), pos);
        return place != null && place.use(p, pos, block, hit);
    }

    public static void hit(ServerPlayer p, BlockPos pos, Block block) {
        Place place = find(p.level(), pos);
        if (place != null) place.hit(p, pos, block);
    }

    /** True if p used something noisy less than this many ticks ago. */
    static boolean tooSoon(ServerPlayer p, int ticks) {
        long now = p.level().getGameTime();
        Long last = USED.get(p.getUUID());
        if (last != null && now - last < ticks && now >= last) return true;
        USED.put(p.getUUID(), now);
        return false;
    }

    /** A block that only has something to say. */
    public static PlaceBlock.Otherwise says(String line) {
        return (p, pos, hit) -> p.sendOverlayMessage(Component.literal(line).withStyle(ChatFormatting.GRAY));
    }
}
