package nl.hospimc.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import nl.hospimc.Config;
import nl.hospimc.block.BouwhekBlock;
import nl.hospimc.worldgen.BouwwerfStructure;
import nl.hospimc.worldgen.RaidStructure;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

/**
 * One of our own buildings during its Code Zwart call: which step the team is at, and everything in it that moves along with that.
 * Where things are comes from the building's own template. {@link Calls} runs the call and asks the building what's next;
 * {@link SiteLock} keeps everybody else out.
 */
abstract class Site {
    /** The buildings. closed: the part nobody gets into without the call; doorstep: where they end up instead. Both in the coordinates of the drawing in tools/. */
    enum Kind {
        BOUWWERF("Jessa Ziekenhuis bouwwerf", BouwwerfStructure.KEY, Level.OVERWORLD, BouwwerfStructure.GROUND, new BoundingBox(2, -8, 4, 60, 34, 30), new BlockPos(31, 1, 38), BouwwerfStructure.CRATE.below(BouwwerfStructure.GROUND), Bouwwerf::new),
        FERRY("MS Norovirus", RaidStructure.FERRY, Level.OVERWORLD, RaidStructure.FERRY_GROUND, new BoundingBox(1, -5, 11, 88, 27, 29), new BlockPos(46, 1, 34), RaidStructure.FERRY_CRATE, Ferry::new),
        MUTUALITEIT("De Mutualiteit", RaidStructure.MUTUALITEIT, Level.NETHER, RaidStructure.MUTUALITEIT_GROUND, new BoundingBox(13, 0, 13, 39, 24, 34), new BlockPos(26, 1, 44), RaidStructure.MUTUALITEIT_CRATE, Mutualiteit::new),
        PARKING("The hospital car park", RaidStructure.PARKING, Level.OVERWORLD, RaidStructure.PARKING_GROUND, new BoundingBox(0, -27, 4, 47, -1, 39), new BlockPos(5, 1, 1), RaidStructure.PARKING_CRATE, Parking::new),
        UHASSELT("UHasselt", RaidStructure.UHASSELT, Level.OVERWORLD, RaidStructure.UHASSELT_GROUND, new BoundingBox(3, 0, 3, 80, 16, 45), new BlockPos(13, 1, 49), RaidStructure.UHASSELT_CRATE, UHasselt::new);

        final String displayName;
        final ResourceKey<Structure> structure;
        final ResourceKey<Level> dimension;
        final int ground;
        final BoundingBox closed;
        final BlockPos doorstep, crate;
        private final BiFunction<ServerLevel, PoolElementStructurePiece, Site> make;

        Kind(String displayName, ResourceKey<Structure> structure, ResourceKey<Level> dimension, int ground, BoundingBox closed, BlockPos doorstep, BlockPos crate,
             BiFunction<ServerLevel, PoolElementStructurePiece, Site> make) {
            this.displayName = displayName;
            this.structure = structure;
            this.dimension = dimension;
            this.ground = ground;
            this.closed = closed;
            this.doorstep = doorstep;
            this.crate = crate;
            this.make = make;
        }
    }

    /** One step of the raid. counts: it is about treating patients, so there is something to count. */
    interface Step {
        String objective();
        default boolean counts() { return false; }
    }

    /** What a building may ask of the call it belongs to. */
    interface Raid {
        List<ServerPlayer> team();
        int kills();
        int killsNeeded();
        /** Lets patients come, up to the number the call allows at once. */
        void waves(List<ServerPlayer> inZone);
        void patient(ServerPlayer target, BlockPos at);
        /** Patients around p, a bit out of reach. */
        void ambush(ServerPlayer p, int count);
        void next(Step step, String line);
        void boss(ServerPlayer near);
        /** Somebody who comes to help the boss. */
        void friend(net.minecraft.world.entity.EntityType<? extends Mob> type, String name, BlockPos at, double health, net.minecraft.world.item.Item held, Mob boss);
        void say(String line, net.minecraft.ChatFormatting color);
    }

    static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    final Kind kind;
    final ServerLevel level;
    final BoundingBox box;
    private final PoolElementStructurePiece piece;
    private final Map<Block, List<StructureBlockInfo>> blocks = new HashMap<>();
    Step step;

    Site(Kind kind, ServerLevel level, PoolElementStructurePiece piece) {
        this.kind = kind;
        this.level = level;
        this.piece = piece;
        this.box = piece.getBoundingBox();
    }

    // ── finding one ──

    private static Structure structure(ServerLevel level, Kind k) { return level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(k.structure); }

    /** The building whose start lies in the chunk of pos, or null. */
    static Site startingAt(ServerLevel level, BlockPos pos, Kind k) {
        Structure s = structure(level, k);
        return s == null ? null : of(level, level.getChunk(pos).getStartForStructure(s), k);
    }

    /** The building around pos, or null. */
    static Site around(ServerLevel level, BlockPos pos) {
        for (Kind k : Kind.values()) {
            if (k.dimension != level.dimension()) continue;
            Structure s = structure(level, k);
            Site site = s == null ? null : of(level, level.structureManager().getStructureAt(pos, s), k);
            if (site != null) return site;
        }
        return null;
    }

    private static Site of(ServerLevel level, StructureStart start, Kind k) {
        return start != null && !start.getPieces().isEmpty() && start.getPieces().getFirst() instanceof PoolElementStructurePiece p ? k.make.apply(level, p) : null;
    }

    boolean sameAs(Site o) { return o != null && o.kind == kind && o.level == level && o.box.equals(box); }

    /** Middle of the call's zone, with the smoke: above the building, or in front of it where there's a roof over everything. */
    BlockPos zone() {
        BlockPos c = box.getCenter();
        if (level.dimensionType().hasCeiling()) return new BlockPos(c.getX(), at(kind.doorstep).getY(), c.getZ());
        level.getChunk(c.getX() >> 4, c.getZ() >> 4);
        return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c);
    }

    /** A place in the drawing (ground = y 0), in the world. */
    BlockPos at(int x, int y, int z) {
        return StructureTemplate.transform(new BlockPos(x, y + kind.ground, z), Mirror.NONE, piece.getRotation(), BlockPos.ZERO).offset(piece.getPosition());
    }

    BlockPos at(BlockPos p) { return at(p.getX(), p.getY(), p.getZ()); }

    /** The part that is closed without the call. */
    BoundingBox closed() {
        BoundingBox c = kind.closed;
        return BoundingBox.fromCorners(at(c.minX(), c.minY(), c.minZ()), at(c.maxX(), c.maxY(), c.maxZ()));
    }

    /** Height in the drawing. */
    int height(int y) { return y - box.minY() - kind.ground; }

    int floor(int y) { return box.minY() + kind.ground + y; }

    // ── its blocks ──

    /** Every place in the building where this kind of block belongs, with the state it was built in. */
    List<StructureBlockInfo> all(Block block) {
        return blocks.computeIfAbsent(block, b -> level.getStructureTemplateManager().getOrEmpty(kind.structure.identifier())
                .filterBlocks(piece.getPosition(), new StructurePlaceSettings().setRotation(piece.getRotation()), b));
    }

    void put(BlockPos pos, BlockState state) { if (level.getBlockState(pos) != state) level.setBlock(pos, state, QUIET); }

    /**
     * As good as new, whatever the last visitors broke, took or built: every block of the drawing goes back, the barrels are full again and
     * there is a new crate. What players kept in there drops on the floor.
     */
    void rebuild() {
        RandomSource r = level.getRandom();
        for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++)
            for (BlockEntity e : List.copyOf(level.getChunk(x, z).getBlockEntities().values()))
                if (box.isInside(e.getBlockPos()) && e instanceof Container c && !(e instanceof RandomizableContainer full && full.getLootTable() != null)) {
                    Containers.dropContents(level, e.getBlockPos(), c);
                    c.clearContent();
                }
        level.getStructureTemplateManager().getOrEmpty(kind.structure.identifier()).placeInWorld(level, piece.getPosition(), piece.getPosition(), new StructurePlaceSettings()
                .setRotation(piece.getRotation()).setIgnoreEntities(true).setKnownShape(true).setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING), r, QUIET);
        if (r.nextFloat() < Config.get().structureCrateMultiplier) put(at(kind.crate), BouwwerfStructure.crate(r));
    }

    /** Puts back whatever was broken: the raid needs these. */
    void keep(Block... kinds) { for (Block b : kinds) for (StructureBlockInfo i : all(b)) if (!level.getBlockState(i.pos()).is(b)) put(i.pos(), i.state()); }

    /** Opens or shuts every gate of this kind that was drawn open (the others always stay shut). */
    void gates(Block kind, boolean open) {
        for (StructureBlockInfo i : all(kind)) if (i.state().getValue(BouwhekBlock.OPEN)) put(i.pos(), i.state().setValue(BouwhekBlock.OPEN, open));
    }

    // ── the raid ──

    /** Ready for a new team, right after {@link #rebuild}: the doors shut that the raid opens, and the things that differ every time. */
    abstract void reset();

    /** What the team reads when it gets there. */
    abstract String arrival();

    /** Once a second while somebody is in the zone. */
    abstract void tick(Raid raid, List<ServerPlayer> inZone, long now);

    /** p, who is on the call, clicked one of the building's own blocks. Returns why nothing happens, or null. */
    abstract String use(Raid raid, ServerPlayer p, BlockPos pos, Block block);

    /** All doors open: the call is over. */
    abstract void open();

    /** On to the last step before the boss, for operators. */
    abstract void skip(long now);

    /** Where the boss comes from. Null: near the team. */
    BlockPos bossSpot() { return null; }

    /** The boss is at half health. */
    abstract void halfHealth(Raid raid, Mob boss);

    String objective() { return step.objective(); }

    /** Where the MUG and the helicopter can land in the building itself, or null. */
    BlockPos landing() { return null; }

    /** Where the next patient comes from. Null: not now. */
    BlockPos patientSpot(ServerPlayer target, RandomSource r) { return inside(target.blockPosition(), 8, 16); }

    /** A free spot around center that is in the building, and dry. */
    BlockPos inside(BlockPos center, int min, int max) {
        BoundingBox in = closed();
        for (int i = 0; i < 6; i++) {
            BlockPos p = Calls.spotNear(level, center, min, max);
            if (p != null && in.isInside(p) && !level.getFluidState(p).is(FluidTags.WATER)) return p;
        }
        return null;
    }

    static <T> List<T> shuffled(List<T> list, RandomSource r) {
        List<T> out = new ArrayList<>(list);
        for (int i = out.size() - 1; i > 0; i--) java.util.Collections.swap(out, i, r.nextInt(i + 1));
        return out;
    }
}
