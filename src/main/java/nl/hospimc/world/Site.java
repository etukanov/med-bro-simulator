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
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import nl.hospimc.Config;
import nl.hospimc.block.BouwhekBlock;
import nl.hospimc.worldgen.BouwwerfStructure;
import nl.hospimc.worldgen.RaidStructure;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;

/**
 * One of our own buildings during its Code Zwart call: which step the team is at, and everything in it that moves along with that.
 * Where things are comes from the building's own template. {@link Calls} runs the call and asks the building what's next;
 * {@link SiteLock} keeps everybody else out.
 */
abstract class Site extends Building {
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
        /** Lets patients come, up to the number the call allows at once. Nobody comes any more when all of them are treated. */
        default void waves(List<ServerPlayer> inZone) { waves(inZone, 1); }
        /** The same, but only a few at a time once this share (0 to 1) of all patients is treated: the others are waiting further on in the building. */
        void waves(List<ServerPlayer> inZone, double share);
        void patient(ServerPlayer target, BlockPos at);
        /** Patients around p, a bit out of reach. */
        void ambush(ServerPlayer p, int count);
        void next(Step step, String line);
        void boss(ServerPlayer near);
        /** Somebody who comes to help the boss. */
        void friend(net.minecraft.world.entity.EntityType<? extends Mob> type, String name, BlockPos at, double health, net.minecraft.world.item.Item held, Mob boss);
        void say(String line, net.minecraft.ChatFormatting color);
    }

    final Kind kind;
    Step step;

    Site(Kind kind, ServerLevel level, PoolElementStructurePiece piece) {
        super(level, piece, kind.structure.identifier(), kind.ground);
        this.kind = kind;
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

    /** The part that is closed without the call. */
    BoundingBox closed() {
        BoundingBox c = kind.closed;
        return BoundingBox.fromCorners(at(c.minX(), c.minY(), c.minZ()), at(c.maxX(), c.maxY(), c.maxZ()));
    }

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

    /** The room of the boss, as boxes in the coordinates of the drawing: x, y, z of one corner and of the other. It is locked while the boss is alive. */
    abstract int[][] bossRoom();

    private List<BoundingBox> room;

    /** The same, in the world. */
    List<BoundingBox> room() {
        if (room == null) room = java.util.Arrays.stream(bossRoom()).map(b -> BoundingBox.fromCorners(at(b[0], b[1], b[2]), at(b[3], b[4], b[5]))).toList();
        return room;
    }

    boolean inRoom(BlockPos pos) { return room().stream().anyMatch(b -> b.isInside(pos)); }

    /** Once a second while the boss is alive: true if it is somewhere it can't come back from by itself. It then returns to {@link #bossSpot}. */
    boolean lost(Mob boss) { return false; }

    /** What the team reads when that happens. */
    String backAgain() { return null; }

    /** The boss is at half health. */
    abstract void halfHealth(Raid raid, Mob boss);

    String objective() { return step.objective(); }

    /** Where the helicopter can land at the building itself (in the Nether the MUG too), or null. */
    BlockPos landing() { return null; }

    /** Where the next patient comes from. Null: not now. */
    BlockPos patientSpot(ServerPlayer target, RandomSource r) { return inside(target.blockPosition(), 8, 16); }

    /** A free spot in the building that target can see, not right next to them, for a mob this high. Null: not now. */
    BlockPos sameRoom(ServerPlayer target, int headroom) {
        for (int i = 0; i < 8; i++) {
            BlockPos p = i < 4 ? inside(target.blockPosition(), 7, 14, headroom) : inside(target.blockPosition(), 4, 8, headroom);
            if (p == null) continue;
            Vec3 head = new Vec3(p.getX() + 0.5, p.getY() + 1.5, p.getZ() + 0.5);
            if (level.clip(new ClipContext(target.getEyePosition(), head, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, target)).getType() == HitResult.Type.MISS) return p;
        }
        return null;
    }

    /** A free spot around center that is in the building, and dry. */
    BlockPos inside(BlockPos center, int min, int max) { return inside(center, min, max, 2); }

    /** The same, for a mob that needs this many free blocks above the floor. */
    BlockPos inside(BlockPos center, int min, int max, int headroom) {
        BoundingBox in = closed();
        for (int i = 0; i < 6; i++) {
            BlockPos p = Calls.spotNear(level, center, min, max, headroom);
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
