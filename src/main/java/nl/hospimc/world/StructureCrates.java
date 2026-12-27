package nl.hospimc.world;

import com.mojang.serialization.Codec;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import nl.hospimc.Config;
import nl.hospimc.HospiMC;
import nl.hospimc.item.GearTier;
import nl.hospimc.registry.ModBlocks;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Supply crates in structures: at most one per structure, on top of the medical loot in its normal chests.
 * Whether a structure has a crate, which one and which rooms are tried follows from the world seed. The crate is placed
 * when the chunk with that room is generated, so only newly explored land gets them.
 */
public final class StructureCrates {
    /** Chance (0-100) of a crate, and the weights for a Common, Rare and Legendary one. */
    public record Odds(int chance, int common, int rare, int legendary) {}

    private static final Odds EASY = new Odds(25, 90, 10, 0);
    private static final Odds MEDIUM = new Odds(60, 40, 55, 5);
    private static final Odds HARD = new Odds(100, 0, 75, 25);
    private static final Odds NONE = new Odds(0, 1, 0, 0);

    /** Smaller pockets than this many walkable blocks are probably walled in, so no crate goes there. */
    private static final int MIN_ROOM = 6;

    /** Spots tried per structure, so one bad spot doesn't cost the structure its crate. */
    private static final int TRIES = 5;

    /** Structures (by seed) in this dimension that already got their crate. */
    private static final AttachmentType<Set<Long>> PLACED = AttachmentRegistry.create(HospiMC.id("structure_crates"),
            b -> b.persistent(Codec.LONG.listOf().xmap(Set::copyOf, List::copyOf)));

    private record Fresh(ServerLevel level, LevelChunk chunk) {}
    private static final Queue<Fresh> QUEUE = new ConcurrentLinkedQueue<>();

    private StructureCrates() {}

    public static void init() {
        // Looking up a structure can load its starting chunk, which isn't safe inside the event itself, so wait for the end of the tick.
        ServerChunkEvents.CHUNK_GENERATE.register((level, chunk) -> {
            if (!chunk.getAllReferences().isEmpty()) QUEUE.add(new Fresh(level, chunk));
        });
    }

    public static void clear() { QUEUE.clear(); }

    public static void tick() {
        for (Fresh f; (f = QUEUE.poll()) != null; ) fill(f.level, f.chunk);
    }

    /** The harder the structure, the better the crate. Also covers structures from other mods (as easy ones). */
    public static Odds odds(Identifier structure) {
        if (structure.equals(nl.hospimc.worldgen.BouwwerfStructure.ID) || nl.hospimc.worldgen.RaidStructure.IDS.contains(structure)
                || nl.hospimc.worldgen.PlaceStructure.IDS.contains(structure)) return NONE;   // put their own
        String s = structure.getPath();
        if (structure.getNamespace().equals(HospiMC.MOD_ID)) return s.equals("quarantainekamp") || s.equals("pesthuis") ? MEDIUM : EASY;   // tools/small_structures.py
        if (!structure.getNamespace().equals("minecraft")) return EASY;
        return switch (s) {
            case "ancient_city", "end_city", "bastion_remnant", "mansion", "trial_chambers", "stronghold", "monument" -> HARD;
            case "desert_pyramid", "jungle_pyramid", "pillager_outpost", "fortress" -> MEDIUM;
            case "buried_treasure", "nether_fossil", "trail_ruins" -> NONE;   // solid ground, nowhere to stand a crate
            default -> EASY;
        };
    }

    private static void fill(ServerLevel level, LevelChunk chunk) {
        var registry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        chunk.getAllReferences().forEach((structure, starts) -> {
            Identifier id = registry.getKey(structure);
            if (id == null || odds(id).chance == 0) return;
            level.structureManager().fillStartsForStructure(structure, starts, start -> place(level, chunk, id, start));
        });
    }

    private static void place(ServerLevel level, LevelChunk chunk, Identifier id, StructureStart start) {
        if (start.getPieces().isEmpty()) return;
        Odds odds = odds(id);
        long seed = level.getSeed() ^ start.getChunkPos().pack() * 0x9E3779B97F4A7C15L ^ (long) id.hashCode() << 32;
        Set<Long> placed = level.getAttachedOrElse(PLACED, Set.of());
        if (placed.contains(seed)) return;
        RandomSource r = RandomSource.create(seed);
        if (r.nextFloat() * 100 >= odds.chance * Config.get().structureCrateMultiplier) return;
        GearTier tier = pickTier(odds, r);

        // Random spots in the floor plan (bigger rooms get more chances). The first one that works out gets the crate.
        List<StructurePiece> pieces = start.getPieces();
        long area = 0;
        for (StructurePiece p : pieces) area += area(p.getBoundingBox());
        ChunkPos here = chunk.getPos();
        for (int i = 0; i < TRIES; i++) {
            BoundingBox box = pickRoom(pieces, area, r);
            int x = box.minX() + r.nextInt(box.getXSpan()), z = box.minZ() + r.nextInt(box.getZSpan());
            if (x >> 4 != here.x() || z >> 4 != here.z()) continue;
            BlockPos spot = findSpot(chunk, box, RandomSource.create(seed + i));
            if (spot == null || Claims.ownerAt(level, spot) != null) continue;
            level.setBlock(spot, crate(tier).defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            Set<Long> now = new HashSet<>(placed);
            now.add(seed);
            level.setAttached(PLACED, Set.copyOf(now));
            return;
        }
    }

    private static BoundingBox pickRoom(List<StructurePiece> pieces, long area, RandomSource r) {
        long pick = (long) (r.nextDouble() * area);
        for (StructurePiece p : pieces) {
            BoundingBox box = p.getBoundingBox();
            if ((pick -= area(box)) < 0) return box;
        }
        return pieces.getLast().getBoundingBox();
    }

    private static long area(BoundingBox b) { return (long) b.getXSpan() * b.getZSpan(); }

    private static GearTier pickTier(Odds o, RandomSource r) {
        int roll = r.nextInt(o.common + o.rare + o.legendary);
        return roll < o.common ? GearTier.COMMON : roll < o.common + o.rare ? GearTier.RARE : GearTier.LEGENDARY;
    }

    public static Block crate(GearTier tier) {
        return switch (tier) {
            case LEGENDARY -> ModBlocks.LEGENDARY_SUPPLY_CRATE;
            case RARE, EPIC -> ModBlocks.RARE_SUPPLY_CRATE;
            default -> ModBlocks.SUPPLY_CRATE;
        };
    }

    /** Best floor spot of this room inside the chunk: next to a loot chest, else under a roof, else in the open, else under water. */
    private static BlockPos findSpot(LevelChunk chunk, BoundingBox box, RandomSource r) {
        LongSet dry = new LongOpenHashSet(), wet = new LongOpenHashSet();
        ChunkPos c = chunk.getPos();
        int x0 = Math.max(box.minX(), c.getMinBlockX()), x1 = Math.min(box.maxX(), c.getMaxBlockX());
        int z0 = Math.max(box.minZ(), c.getMinBlockZ()), z1 = Math.min(box.maxZ(), c.getMaxBlockZ());
        int y0 = Math.max(box.minY(), chunk.getMinY() + 1), y1 = Math.min(box.maxY(), chunk.getMaxY() - 1);
        for (BlockPos p : BlockPos.betweenClosed(x0, y0, z0, x1, y1, z1)) {
            BlockState at = chunk.getBlockState(p), above = chunk.getBlockState(p.above());
            if (!free(at) || !free(above)) continue;
            BlockState floor = chunk.getBlockState(p.below());
            if (floor.is(BlockTags.LEAVES) || !floor.isFaceSturdy(chunk, p.below(), Direction.UP)) continue;
            (at.getFluidState().isEmpty() ? dry : wet).add(p.asLong());
        }
        BlockPos spot = best(chunk, box, dry, r);
        return spot != null ? spot : best(chunk, box, wet, r);
    }

    private static boolean free(BlockState s) {
        return s.canBeReplaced() && (s.getFluidState().isEmpty() || s.getFluidState().is(FluidTags.WATER));
    }

    private static BlockPos best(LevelChunk chunk, BoundingBox box, LongSet floor, RandomSource r) {
        List<BlockPos> best = new ArrayList<>();
        int bestScore = 0;
        for (long l : bigRooms(floor)) {
            BlockPos p = BlockPos.of(l);
            int score = score(chunk, box, p);
            if (score == 0 || score < bestScore) continue;
            if (score > bestScore) best.clear();
            bestScore = score;
            best.add(p);
        }
        return best.isEmpty() ? null : best.get(r.nextInt(best.size()));
    }

    /** 3 next to a loot chest, 2 under a roof, 1 in the open, 0 in front of a door. */
    private static int score(LevelChunk chunk, BoundingBox box, BlockPos p) {
        boolean chest = false;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos q = p.relative(d);
            if (q.getX() >> 4 != chunk.getPos().x() || q.getZ() >> 4 != chunk.getPos().z()) continue;
            if (chunk.getBlockState(q).getBlock() instanceof DoorBlock) return 0;
            if (chunk.getBlockEntity(q) instanceof RandomizableContainerBlockEntity) chest = true;
        }
        if (chest) return 3;
        for (int y = p.getY() + 2; y <= Math.min(box.maxY() + 1, chunk.getMaxY()); y++) {
            BlockState s = chunk.getBlockState(p.atY(y));
            if (!s.canBeReplaced() && !s.is(BlockTags.LEAVES)) return 2;
        }
        return 1;
    }

    /** Only the floor blocks that belong to a connected area of at least MIN_ROOM blocks (steps of one block up or down count). */
    private static LongSet bigRooms(LongSet floor) {
        LongSet out = new LongOpenHashSet(), seen = new LongOpenHashSet();
        for (long l : floor) {
            if (!seen.add(l)) continue;
            LongSet room = new LongOpenHashSet();
            ArrayDeque<BlockPos> todo = new ArrayDeque<>();
            todo.add(BlockPos.of(l));
            while (!todo.isEmpty()) {
                BlockPos p = todo.poll();
                room.add(p.asLong());
                for (Direction d : Direction.Plane.HORIZONTAL)
                    for (int dy = -1; dy <= 1; dy++) {
                        BlockPos q = p.relative(d).above(dy);
                        if (floor.contains(q.asLong()) && seen.add(q.asLong())) todo.add(q);
                    }
            }
            if (room.size() >= MIN_ROOM) out.addAll(room);
        }
        return out;
    }
}
