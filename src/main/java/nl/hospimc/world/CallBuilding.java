package nl.hospimc.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import nl.hospimc.HospiMC;
import nl.hospimc.world.Calls.Modifier;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * What stands at the address of every call but the Code Zwarts: drawn by tools/call_buildings.py, put up when the team gets close, and taken down again
 * once the call is over and nobody is around. The world gets back exactly what was there: that is saved, so also after a crash.
 * It only goes on natural ground, never where somebody has built. Until it's gone nobody can break or build there (see {@link SiteLock}).
 */
final class CallBuilding {
    enum Kind {
        KROT("krot", () -> Blocks.COBBLESTONE, Modifier.KROT), SPRINGKASTEEL("springkasteel", () -> Blocks.DIRT, Modifier.SPRINGKASTEEL),
        // Two for the call that comes most.
        RIJHUIS("rijhuis", () -> Blocks.STONE_BRICKS, Modifier.NONE), FRITUUR("frituur", () -> Blocks.SMOOTH_STONE, Modifier.NONE),
        KINDERDAGVERBLIJF("kinderdagverblijf", () -> Blocks.DIRT, Modifier.PEDIATRIC_OUTBREAK),
        VACCINATIECENTRUM("vaccinatiecentrum", () -> Blocks.SMOOTH_STONE, Modifier.FLU_SEASON),
        STAKERSPOST("stakerspost", () -> Blocks.STONE, Modifier.STRIKE_DAY),
        STERRENWACHT("sterrenwacht", () -> Blocks.STONE_BRICKS, Modifier.FULL_MOON),
        ELEKTRICITEITSCENTRALE("elektriciteitscentrale", () -> Blocks.STONE, Modifier.POWER_OUTAGE),
        BLOKBIB("blokbib", () -> Blocks.STONE_BRICKS, Modifier.EXAM_WEEK),
        RIZIVKANTOOR("rizivkantoor", () -> Blocks.STONE, Modifier.RIZIV_AUDIT),
        PAROCHIEZAAL("parochiezaal", () -> Blocks.STONE_BRICKS, Modifier.HYPOCHONDRIAC_CONVENTION),
        GERECHTSGEBOUW("gerechtsgebouw", () -> Blocks.POLISHED_ANDESITE, Modifier.LAWYERS_ON_SITE),
        SNIJZAAL("snijzaal", () -> Blocks.STONE_BRICKS, Modifier.ANATOMY_NIGHT),
        DUIKCLUB("duikclub", () -> Blocks.PRISMARINE_BRICKS, Modifier.DIVING_CLUB),
        CONGRESCENTRUM("congrescentrum", () -> Blocks.POLISHED_ANDESITE, Modifier.PHARMA_CONGRESS),
        PRIVEKLINIEK("privekliniek", () -> Blocks.SMOOTH_QUARTZ, Modifier.PRIVATE_CLINIC),
        BRANDWONDENCENTRUM("brandwondencentrum", () -> Blocks.BLACKSTONE, Modifier.BURNS_UNIT),
        GESLOTEN_AFDELING("gesloten_afdeling", () -> Blocks.STONE_BRICKS, Modifier.CLOSED_WARD),
        KERSTHUIS("kersthuis", () -> Blocks.COBBLESTONE, Modifier.CHIMNEY);

        final Modifier modifier;
        final Identifier template;
        /** Fills the gap under it on a slope. */
        final java.util.function.Supplier<Block> foundation;

        Kind(String file, java.util.function.Supplier<Block> foundation, Modifier modifier) {
            this.modifier = modifier;
            this.template = HospiMC.id("call/" + file);
            this.foundation = foundation;
        }

        /** What goes with this kind of call; one of them if there are more. */
        static Kind of(Modifier modifier, RandomSource r) {
            List<Kind> fit = Arrays.stream(values()).filter(k -> k.modifier == modifier).toList();
            return fit.get(r.nextInt(fit.size()));
        }
    }

    /** What was there before: the blocks at these places in the box (counted by x, then z, then y), each a number in the palette. */
    private record Before(BlockPos min, BlockPos max, List<BlockState> palette, List<Integer> places, List<Integer> states) {
        static final Codec<Before> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("min").forGetter(Before::min), BlockPos.CODEC.fieldOf("max").forGetter(Before::max),
                BlockState.CODEC.listOf().fieldOf("palette").forGetter(Before::palette),
                Codec.INT.listOf().fieldOf("places").forGetter(Before::places), Codec.INT.listOf().fieldOf("states").forGetter(Before::states)).apply(i, Before::new));

        BoundingBox box() { return BoundingBox.fromCorners(min, max); }
    }

    private static final AttachmentType<List<Before>> STANDING = AttachmentRegistry.create(HospiMC.id("call_buildings"),
            b -> b.persistent(Before.CODEC.listOf()).initializer(List::of));
    /** The ones with a call going on. Any other one is waiting to be taken down. */
    private static final Set<Before> LIVE = new HashSet<>();

    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    /** How far from the address it may stand, and between the places that are looked at. The zone is {@link Calls#ZONE_RADIUS}. */
    private static final int SEARCH = 24, STEP = 6;
    /** How uneven the ground may be, and how deep the foundation goes at most. */
    private static final int UNEVEN = 7, DEPTH = 7;
    /** It isn't taken down while somebody is this close. */
    private static final int GONE_AT = 24;
    /** In the drawing of the kersthuis: the lowest block of the part of the chimney that {@link Chimney} makes. */
    private static final BlockPos CHIMNEY = new BlockPos(9, 13, 3);
    /** Share of the patients who are inside, as long as the team is close to it. */
    private static final float INSIDE = 0.7f;

    private final ServerLevel level;
    private final Before before;
    private final BoundingBox box;
    /** Everywhere somebody can stand inside, and walk to. */
    private final List<BlockPos> spots = new ArrayList<>();
    private final BlockPos chimney;

    static void init() {}   // loads the class, so the attachment is known before a world is read

    static void clear() { LIVE.clear(); }

    private static List<Before> standing(ServerLevel level) { return level.getAttachedOrElse(STANDING, List.of()); }

    /** In or right next to one of them. */
    static boolean isAt(ServerLevel level, BlockPos pos) {
        for (Before b : standing(level)) if (b.box().inflatedBy(1).isInside(pos)) return true;
        return false;
    }

    /** Whether all the ground around this address is there to build on. */
    static boolean isReady(ServerLevel level, BlockPos zone) {
        return level.isPositionEntityTicking(zone) && level.hasChunksAt(zone.offset(-SEARCH - 12, 0, -SEARCH - 12), zone.offset(SEARCH + 12, 0, SEARCH + 12));
    }

    // ── putting it up ──

    /** Puts it on the best piece of ground around this address. Null if there is none: then the call goes on without it. */
    static CallBuilding putUp(ServerLevel level, BlockPos zone, Kind kind) {
        StructureTemplate drawing = level.getStructureTemplateManager().getOrEmpty(kind.template);
        Rotation turn = Rotation.getRandom(level.getRandom());
        var size = drawing.getSize(turn);
        record Ground(BlockPos corner, double score) {}
        List<Ground> places = new ArrayList<>();
        for (int dx = -SEARCH; dx <= SEARCH; dx += STEP) for (int dz = -SEARCH; dz <= SEARCH; dz += STEP) {
            if (dx * dx + dz * dz > SEARCH * SEARCH) continue;
            BlockPos corner = zone.offset(dx - size.getX() / 2, 0, dz - size.getZ() / 2);
            if (!level.hasChunksAt(corner, corner.offset(size.getX(), 0, size.getZ()))) continue;
            List<Integer> heights = new ArrayList<>();
            int trees = 0;
            for (int x = 0; x < size.getX() && heights != null; x += 2) for (int z = 0; z < size.getZ(); z += 2) {
                int y = ground(level, corner.getX() + x, corner.getZ() + z);
                if (y == Integer.MIN_VALUE) { heights = null; break; }
                heights.add(y);
                if (level.getBlockState(new BlockPos(corner.getX() + x, y + 1, corner.getZ() + z)).is(BlockTags.LOGS)) trees++;
            }
            if (heights == null) continue;
            heights.sort(null);
            int uneven = heights.getLast() - heights.getFirst();
            if (uneven <= UNEVEN) places.add(new Ground(corner.atY(heights.get(heights.size() / 2)), uneven * 4 + trees * 3 + Math.hypot(dx, dz) / 4));
        }
        places.sort(Comparator.comparingDouble(Ground::score));
        for (Ground g : places) {
            BoundingBox box = BoundingBox.fromCorners(g.corner, g.corner.offset(size.getX() - 1, size.getY() - 1, size.getZ() - 1));
            if (isFree(level, box)) return new CallBuilding(level, kind, drawing, turn, box);
        }
        HospiMC.LOGGER.info("No room for the {} near {}", kind, zone);
        return null;
    }

    /** The height of the natural ground under the plants and trees, or MIN_VALUE if there is something else here. */
    private static int ground(ServerLevel level, int x, int z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1, z);
        while (p.getY() > level.getMinY() && isPlant(level.getBlockState(p))) p.move(Direction.DOWN);
        return isGround(level.getBlockState(p)) ? p.getY() : Integer.MIN_VALUE;
    }

    private static boolean isPlant(BlockState s) {
        return s.isAir() || s.getFluidState().isEmpty() && (s.canBeReplaced() || s.is(BlockTags.LOGS) || s.is(BlockTags.LEAVES) || s.is(BlockTags.FLOWERS) || s.is(BlockTags.SAPLINGS)
                || s.is(BlockTags.REPLACEABLE_BY_TREES) || s.is(Blocks.SNOW) || s.is(Blocks.CACTUS) || s.is(Blocks.BAMBOO) || s.is(Blocks.BROWN_MUSHROOM) || s.is(Blocks.RED_MUSHROOM)
                || s.is(Blocks.BROWN_MUSHROOM_BLOCK) || s.is(Blocks.RED_MUSHROOM_BLOCK) || s.is(Blocks.MUSHROOM_STEM));
    }

    private static boolean isGround(BlockState s) {
        return s.is(BlockTags.SUBSTRATE_OVERWORLD) || s.is(BlockTags.DIRT) || s.is(BlockTags.GRASS_BLOCKS) || s.is(BlockTags.SAND) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.TERRACOTTA)
                || s.is(BlockTags.MUD) || s.is(BlockTags.SNOW) || s.is(Blocks.GRAVEL) || s.is(Blocks.SANDSTONE) || s.is(Blocks.RED_SANDSTONE) || s.is(Blocks.CLAY);
    }

    /** Only nature in the box, no hospital, nobody standing there, and no other building of a call. */
    private static boolean isFree(ServerLevel level, BoundingBox box) {
        if (!level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, AABB.of(box).inflate(2)).isEmpty()) return false;
        for (Before b : standing(level)) if (b.box().inflatedBy(4).intersects(box)) return false;
        for (BlockPos p : BlockPos.betweenClosed(box.minX() - 1, box.minY(), box.minZ() - 1, box.maxX() + 1, box.maxY(), box.maxZ() + 1)) {
            BlockState s = level.getBlockState(p);
            if (!isPlant(s) && !isGround(s) || p.getY() == box.minY() && Claims.ownerAt(level, p) != null) return false;
        }
        return true;
    }

    private CallBuilding(ServerLevel level, Kind kind, StructureTemplate drawing, Rotation turn, BoundingBox box) {
        this.level = level;
        this.box = box;
        BlockPos min = new BlockPos(box.minX(), box.minY() - DEPTH, box.minZ()), max = new BlockPos(box.maxX(), box.maxY(), box.maxZ());
        List<BlockState> old = new ArrayList<>();
        for (BlockPos p : inOrder(min, max)) old.add(level.getBlockState(p));

        BlockPos corner = drawing.getZeroPositionWithTransform(new BlockPos(box.minX(), box.minY(), box.minZ()), Mirror.NONE, turn);
        StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(turn).setKnownShape(true);
        drawing.placeInWorld(level, corner, corner, settings, level.getRandom(), QUIET);
        chimney = corner.offset(StructureTemplate.calculateRelativePosition(settings, CHIMNEY));
        BlockState foundation = kind.foundation.get().defaultBlockState();
        for (int x = box.minX(); x <= box.maxX(); x++) for (int z = box.minZ(); z <= box.maxZ(); z++) {
            if (!level.getBlockState(new BlockPos(x, box.minY(), z)).isSolidRender()) continue;
            for (int y = box.minY() - 1; y >= min.getY(); y--) {
                BlockPos p = new BlockPos(x, y, z);
                if (!isPlant(level.getBlockState(p))) break;
                level.setBlock(p, foundation, QUIET);
            }
        }

        List<BlockState> palette = new ArrayList<>();
        List<Integer> places = new ArrayList<>(), states = new ArrayList<>();
        int i = 0;
        for (BlockPos p : inOrder(min, max)) {
            BlockState was = old.get(i);
            // Grass turns to dirt under a floor.
            if (was != level.getBlockState(p) || was.is(BlockTags.GRASS_BLOCKS)) {
                if (!palette.contains(was)) palette.add(was);
                places.add(i);
                states.add(palette.indexOf(was));
            }
            i++;
        }
        before = new Before(min, max, List.copyOf(palette), List.copyOf(places), List.copyOf(states));
        LIVE.add(before);
        List<Before> all = new ArrayList<>(standing(level));
        all.add(before);
        level.setAttached(STANDING, List.copyOf(all));

        Set<BlockPos> reach = reachable();
        for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY() + 1, box.minZ(), box.maxX(), box.maxY() - 1, box.maxZ()))
            if (reach.contains(p) && level.getBlockState(p).isAir() && level.getBlockState(p.above()).isAir() && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)
                    && switch (kind) {
                        case SPRINGKASTEEL -> level.getBlockState(p.below()).is(Blocks.SLIME_BLOCK);
                        case STAKERSPOST -> p.getY() == box.minY() + 1;   // outdoors
                        default -> hasRoof(p);
                    }) spots.add(p.immutable());
    }

    /** Where you can walk to from the edge of the box, a block up or a few down at a time: not on top of a cupboard, or in a roof. */
    private Set<BlockPos> reachable() {
        Set<BlockPos> seen = new HashSet<>();
        java.util.ArrayDeque<BlockPos> todo = new java.util.ArrayDeque<>();
        int floor = box.minY() + 1;
        for (BlockPos p : BlockPos.betweenClosed(box.minX(), floor, box.minZ(), box.maxX(), floor, box.maxZ()))
            if ((p.getX() == box.minX() || p.getX() == box.maxX() || p.getZ() == box.minZ() || p.getZ() == box.maxZ()) && canStand(p)) todo.add(p.immutable());
        seen.addAll(todo);
        while (!todo.isEmpty()) {
            BlockPos p = todo.poll();
            for (Direction d : Direction.Plane.HORIZONTAL) for (int up = 1; up >= -3; up--) {
                BlockPos to = p.relative(d).above(up);
                if (!box.isInside(to) || seen.contains(to) || !canStand(to)) continue;
                boolean free = up <= 0 || isOpen(p.above(2));
                for (int y = to.getY() + 2; y <= p.getY() + 1; y++) free &= isOpen(to.atY(y));
                if (free) { seen.add(to); todo.add(to); }
            }
        }
        return seen;
    }

    private boolean isOpen(BlockPos p) { return level.getBlockState(p).getCollisionShape(level, p).isEmpty(); }

    private boolean canStand(BlockPos p) {
        if (!isOpen(p) || !isOpen(p.above())) return false;
        var under = level.getBlockState(p.below()).getCollisionShape(level, p.below());
        return !under.isEmpty() && under.max(Direction.Axis.Y) <= 1;   // a fence is too high
    }

    private static List<BlockPos> inOrder(BlockPos min, BlockPos max) {
        List<BlockPos> all = new ArrayList<>();
        for (int y = min.getY(); y <= max.getY(); y++) for (int z = min.getZ(); z <= max.getZ(); z++) for (int x = min.getX(); x <= max.getX(); x++) all.add(new BlockPos(x, y, z));
        return all;
    }

    private boolean hasRoof(BlockPos p) {
        for (int y = p.getY() + 2; y <= box.maxY(); y++) if (!level.getBlockState(p.atY(y)).isAir()) return true;
        return false;
    }

    // ── while the call is on ──

    boolean isInside(ServerPlayer p) { return p.level() == level && box.isInside(p.blockPosition()); }

    /** Where the man in the chimney is stuck. Only for the {@link Kind#KERSTHUIS}. */
    BlockPos chimney() { return chimney; }

    BlockPos top() { return new BlockPos(box.getCenter().getX(), box.maxY(), box.getCenter().getZ()); }

    /** The same, for somebody who is wider than a block: with nothing right next to it, if there is such a place. */
    BlockPos spot(Vec3 from, double min, int headroom, boolean wide) {
        if (!wide) return spot(from, min, headroom);
        List<BlockPos> fit = spots.stream().filter(p -> BlockPos.betweenClosedStream(p.offset(-1, 0, -1), p.offset(1, headroom - 1, 1)).allMatch(this::isOpen)
                && Vec3.atBottomCenterOf(p).distanceToSqr(from) >= min * min).toList();
        return fit.isEmpty() ? spot(from, min, headroom) : fit.get(level.getRandom().nextInt(fit.size()));
    }

    /** A random place inside, at least this far from here and with this many free blocks above the floor; as far away as it gets if there is none. */
    BlockPos spot(Vec3 from, double min, int headroom) {
        List<BlockPos> fit = spots.stream().filter(p -> {
            for (int y = 2; y < headroom; y++) if (!level.getBlockState(p.above(y)).isAir()) return false;
            return level.getBlockState(p).isAir();
        }).toList();
        List<BlockPos> far = fit.stream().filter(p -> Vec3.atBottomCenterOf(p).distanceToSqr(from) >= min * min).toList();
        if (!far.isEmpty()) return far.get(level.getRandom().nextInt(far.size()));
        return fit.stream().max(Comparator.comparingDouble(p -> Vec3.atBottomCenterOf(p).distanceToSqr(from))).orElse(null);
    }

    /** Where the next patient for this player turns up: mostly inside, otherwise somewhere outside but never on the roof. */
    BlockPos patientSpot(ServerPlayer target) {
        boolean close = box.inflatedBy(12).isInside(target.blockPosition());
        if (!close || level.getRandom().nextFloat() >= INSIDE) for (int i = 0; i < 6; i++) {
            BlockPos p = Spawning.surfaceNear(level, target.blockPosition(), 10, 20);
            if (p != null && !box.isInside(p.atY(box.minY()))) return p;
        }
        return spot(target.position(), 4, 2);
    }

    /** The call is over. It is taken down as soon as nobody is around. */
    void leave() { LIVE.remove(before); }

    // ── taking it down ──

    /** Every tick. */
    static void tick(MinecraftServer server) {
        if (server.getTickCount() % 20 != 0) return;
        for (ServerLevel level : server.getAllLevels()) for (Before b : standing(level)) {
            if (LIVE.contains(b)) continue;
            AABB near = AABB.of(b.box()).inflate(GONE_AT);
            if (level.players().stream().anyMatch(p -> near.contains(p.position()))) continue;
            takeDown(level, b);
            level.setAttached(STANDING, standing(level).stream().filter(o -> o != b).toList());
        }
    }

    private static void takeDown(ServerLevel level, Before b) {
        List<BlockPos> all = inOrder(b.min, b.max);
        for (int i = 0; i < b.places.size(); i++) {
            BlockPos p = all.get(b.places.get(i));
            if (level.getBlockEntity(p) instanceof Container c && !c.isEmpty()) continue;   // the mini-boss's chest, and somebody forgot half of it
            BlockState was = b.palette.get(b.states.get(i));
            if (level.getBlockState(p) != was) level.setBlock(p, was, QUIET);
        }
    }
}
