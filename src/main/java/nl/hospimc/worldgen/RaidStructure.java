package nl.hospimc.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import nl.hospimc.Config;
import nl.hospimc.HospiMC;

import java.util.Optional;
import java.util.Set;

/**
 * The four Code Zwart buildings that came after the {@link BouwwerfStructure}: a ferry at sea, a head office over the lava, a car park
 * under the grass and a university on top of it. Each is one drawing from tools/, and only differs in where it is put.
 */
public class RaidStructure extends Structure {
    /** Layers of the template below y 0 of the drawing: -Y0 in the scripts. */
    public static final int FERRY_GROUND = 5, MUTUALITEIT_GROUND = 14, PARKING_GROUND = 27, UHASSELT_GROUND = 4;
    /** Where the supply crate stands, in the drawing. */
    public static final BlockPos FERRY_CRATE = new BlockPos(56, 14, 24), MUTUALITEIT_CRATE = new BlockPos(36, 16, 16), PARKING_CRATE = new BlockPos(45, -25, 7), UHASSELT_CRATE = new BlockPos(78, 11, 5);
    public static final ResourceKey<Structure> FERRY = key("ms_norovirus"), MUTUALITEIT = key("mutualiteit"), PARKING = key("hospital_parking"), UHASSELT = key("uhasselt");
    public static final Set<Identifier> IDS = Set.of(FERRY.identifier(), MUTUALITEIT.identifier(), PARKING.identifier(), UHASSELT.identifier());

    private enum Place implements StringRepresentable {
        /** On open water, deep enough for the keel. */
        SEA(FERRY, FERRY_GROUND, FERRY_CRATE),
        /** Somewhere above the lava, in the cave it brings along. */
        NETHER(MUTUALITEIT, MUTUALITEIT_GROUND, MUTUALITEIT_CRATE),
        /** Under land that is more or less flat. */
        LAND(PARKING, PARKING_GROUND, PARKING_CRATE),
        /** On such land. */
        CAMPUS(UHASSELT, UHASSELT_GROUND, UHASSELT_CRATE);

        static final Codec<Place> CODEC = StringRepresentable.fromEnum(Place::values);
        final Identifier template;
        final int ground;
        final BlockPos crate;

        Place(ResourceKey<Structure> key, int ground, BlockPos crate) {
            this.template = key.identifier();
            this.ground = ground;
            this.crate = crate.above(ground);
        }

        @Override
        public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    public static final MapCodec<RaidStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(settingsCodec(i), Place.CODEC.fieldOf("place").forGetter(s -> s.place)).apply(i, RaidStructure::new));
    public static final StructureType<RaidStructure> TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, HospiMC.id("raid"), () -> CODEC);

    private static final int MAX_SLOPE = 8, KEEL = 7;
    /** The square in front of De Mutualiteit: this high, and up to so much higher. */
    private static final int NETHER_Y = 42, NETHER_SPREAD = 10;
    /** The pillars under it, in the drawing. */
    private static final int[][] PILLARS = {{26, 26}, {14, 16}, {38, 16}, {14, 37}, {38, 37}};

    private final Place place;

    private RaidStructure(StructureSettings settings, Place place) {
        super(settings);
        this.place = place;
    }

    private static ResourceKey<Structure> key(String name) { return ResourceKey.create(Registries.STRUCTURE, HospiMC.id(name)); }

    public static void init() {}

    @Override
    public StructureType<?> type() { return TYPE; }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        int x = ctx.chunkPos().getBlockX(8), z = ctx.chunkPos().getBlockZ(8);
        if (place != Place.NETHER && !ctx.couldValidBiomeExistInTerrainColumn(x, z)) return Optional.empty();
        Rotation rotation = Rotation.getRandom(ctx.random());
        StructurePoolElement element = StructurePoolElement.single(place.template.toString(), LiquidSettings.IGNORE_WATERLOGGING).apply(StructureTemplatePool.Projection.RIGID);
        BoundingBox size = element.getBoundingBox(ctx.structureTemplateManager(), BlockPos.ZERO, rotation);
        BlockPos corner = new BlockPos(x - size.getCenter().getX(), 0, z - size.getCenter().getZ());
        BoundingBox at = size.moved(corner.getX(), 0, corner.getZ());
        int ground = switch (place) {
            case NETHER -> NETHER_Y + ctx.random().nextInt(NETHER_SPREAD);
            case SEA -> sea(ctx, at);
            case LAND, CAMPUS -> land(ctx, at);
        };
        if (ground == Integer.MIN_VALUE) return Optional.empty();
        BlockPos pos = corner.atY(ground - place.ground);
        return Optional.of(new GenerationStub(new BlockPos(x, ground, z), builder -> builder.addPiece(new PoolElementStructurePiece(ctx.structureTemplateManager(), element, pos,
                place.ground + 1, rotation, element.getBoundingBox(ctx.structureTemplateManager(), pos, rotation), LiquidSettings.IGNORE_WATERLOGGING))));
    }

    private static int height(GenerationContext ctx, BoundingBox at, int i, int j, Heightmap.Types type) {
        return ctx.chunkGenerator().getFirstFreeHeight(at.minX() + (at.getXSpan() - 1) * i / 4, at.minZ() + (at.getZSpan() - 1) * j / 4, type, ctx.heightAccessor(), ctx.randomState());
    }

    /** The y of the water's surface, or MIN_VALUE where it would run aground. */
    private static int sea(GenerationContext ctx, BoundingBox at) {
        int sea = ctx.chunkGenerator().getSeaLevel();
        for (int i = 0; i <= 4; i++) for (int j = 0; j <= 4; j++) if (height(ctx, at, i, j, Heightmap.Types.OCEAN_FLOOR_WG) > sea - KEEL) return Integer.MIN_VALUE;
        return sea - 1;
    }

    /** The y of the grass, or MIN_VALUE where it is too steep or wet. */
    private static int land(GenerationContext ctx, BoundingBox at) {
        int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE, sum = 0, n = 0;
        for (int i = 0; i <= 4; i++) for (int j = 0; j <= 4; j++) {
            int top = height(ctx, at, i, j, Heightmap.Types.WORLD_SURFACE_WG);
            if (top <= ctx.chunkGenerator().getSeaLevel()) return Integer.MIN_VALUE;
            min = Math.min(min, top);
            max = Math.max(max, top);
            sum += top;
            n++;
        }
        return max - min > MAX_SLOPE ? Integer.MIN_VALUE : sum / n - 1;
    }

    @Override
    public void afterPlace(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox chunk, ChunkPos chunkPos, PiecesContainer pieces) {
        if (pieces.pieces().isEmpty() || !(pieces.pieces().getFirst() instanceof PoolElementStructurePiece piece)) return;
        if (place == Place.NETHER) for (int[] pillar : PILLARS) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            BlockPos top = at(new BlockPos(pillar[0] + dx, 0, pillar[1] + dz), piece);
            if (!chunk.isInside(top)) continue;
            BlockPos.MutableBlockPos p = top.mutable();
            for (p.move(0, -1, 0); p.getY() > level.getMinY() + 5 && !level.getBlockState(p).isSolid(); p.move(0, -1, 0)) level.setBlock(p, Blocks.POLISHED_BASALT.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        BlockPos crate = at(place.crate, piece);
        if (chunk.isInside(crate) && random.nextFloat() < Config.get().structureCrateMultiplier) level.setBlock(crate, BouwwerfStructure.crate(random), Block.UPDATE_CLIENTS);
    }

    /** A place in the template, in the world. */
    private static BlockPos at(BlockPos local, PoolElementStructurePiece piece) {
        return StructureTemplate.transform(local, Mirror.NONE, piece.getRotation(), BlockPos.ZERO).offset(piece.getPosition());
    }
}
