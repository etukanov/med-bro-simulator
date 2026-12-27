package nl.hospimc.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.QuartPos;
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
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import nl.hospimc.Config;
import nl.hospimc.HospiMC;
import nl.hospimc.registry.ModBlocks;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * The buildings you explore without a call: the Studentenkot, Rusthuis Avondrood and the Wachtzaal on its own island in the End.
 * Drawn by tools/explorable_places.py, played by world/Places. They stay away from every other building of the mod, and from villages.
 */
public class PlaceStructure extends Structure {
    public enum Place implements StringRepresentable {
        /** Four floors, and a landlord in the cellar. */
        STUDENTENKOT(6, new BlockPos(15, 13, 17)),
        RUSTHUIS(3, new BlockPos(47, 1, 34)),
        WACHTZAAL(16, null);

        static final Codec<Place> CODEC = StringRepresentable.fromEnum(Place::values);
        /** Layers of the template below y 0 of the drawing: -Y0 in the script. */
        public final int ground;
        /** The supply crate, in the drawing; null: the building gives one itself. */
        final BlockPos crate;

        Place(int ground, BlockPos crate) {
            this.ground = ground;
            this.crate = crate;
        }

        @Override
        public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }

        public Identifier id() { return HospiMC.id(getSerializedName()); }

        public ResourceKey<Structure> key() { return ResourceKey.create(Registries.STRUCTURE, id()); }
    }

    public static final Set<Identifier> IDS = Set.of(Place.STUDENTENKOT.id(), Place.RUSTHUIS.id(), Place.WACHTZAAL.id());
    public static final MapCodec<PlaceStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(settingsCodec(i), Place.CODEC.fieldOf("place").forGetter(s -> s.place)).apply(i, PlaceStructure::new));
    public static final StructureType<PlaceStructure> TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, HospiMC.id("place"), () -> CODEC);

    private static final int MAX_SLOPE = 9, RARE_PCT = 35;
    /** Chunks to keep free around a village, one of the ten small places and any other building of the mod. */
    private static final int VILLAGE = 8, SMALL = 4, BIG = 6;
    /** How high the island floats, and up to so much higher. */
    private static final int END_Y = 58, END_SPREAD = 14;

    private final Place place;

    private PlaceStructure(StructureSettings settings, Place place) {
        super(settings);
        this.place = place;
    }

    public static void init() {}

    @Override
    public StructureType<?> type() { return TYPE; }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        int x = ctx.chunkPos().getBlockX(8), z = ctx.chunkPos().getBlockZ(8);
        if (place != Place.WACHTZAAL && !ctx.couldValidBiomeExistInTerrainColumn(x, z) || taken(ctx)) return Optional.empty();
        Rotation rotation = Rotation.getRandom(ctx.random());
        StructurePoolElement element = StructurePoolElement.single(place.id().toString(), LiquidSettings.IGNORE_WATERLOGGING).apply(StructureTemplatePool.Projection.RIGID);
        BoundingBox size = element.getBoundingBox(ctx.structureTemplateManager(), BlockPos.ZERO, rotation);
        BlockPos corner = new BlockPos(x - size.getCenter().getX(), 0, z - size.getCenter().getZ());
        int ground = ground(ctx, size.moved(corner.getX(), 0, corner.getZ()));
        if (ground == Integer.MIN_VALUE) return Optional.empty();
        BlockPos pos = corner.atY(ground - place.ground);
        return Optional.of(new GenerationStub(new BlockPos(x, ground, z), builder -> builder.addPiece(new PoolElementStructurePiece(ctx.structureTemplateManager(), element, pos,
                place.ground + 1, rotation, element.getBoundingBox(ctx.structureTemplateManager(), pos, rotation), LiquidSettings.IGNORE_WATERLOGGING))));
    }

    /** Whether something else could stand here. A structure set can only stay away from one other set, and there are more of ours. */
    private boolean taken(GenerationContext ctx) {
        if (!(ctx.registryAccess() instanceof HolderLookup.Provider registries)) return false;
        ChunkPos here = ctx.chunkPos();
        for (Holder.Reference<StructureSet> set : registries.lookupOrThrow(Registries.STRUCTURE_SET).listElements().toList()) {
            Identifier id = set.key().identifier();
            boolean village = id.getPath().equals("villages");
            if (!village && !id.getNamespace().equals(HospiMC.MOD_ID) || set.value().structures().stream().anyMatch(s -> s.structure().value() == this)) continue;
            if (!(set.value().placement() instanceof RandomSpreadStructurePlacement spread)) continue;
            int away = village ? VILLAGE : id.getPath().equals("small") ? SMALL : BIG;
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                ChunkPos other = spread.getPotentialStructureChunk(ctx.seed(), here.x() + dx * spread.spacing(), here.z() + dz * spread.spacing());
                if (Math.max(Math.abs(other.x() - here.x()), Math.abs(other.z() - here.z())) > away) continue;
                // Around it too: a turned building looks for its land next to its chunk. And high up, because under a hill can be a cave biome
                for (int i = 0; i < 25; i++) for (int up : new int[]{8, 140}) {
                    Holder<Biome> biome = ctx.noiseBiomeResolver().getNoiseBiome(QuartPos.fromBlock(other.getBlockX(i % 5 * 12 - 16)), QuartPos.fromBlock(ctx.chunkGenerator().getSeaLevel() + up), QuartPos.fromBlock(other.getBlockZ(i / 5 * 12 - 16)));
                    if (set.value().structures().stream().anyMatch(s -> s.structure().value().biomes().contains(biome))) return true;
                }
            }
        }
        return false;
    }

    /** The y of the grass, or MIN_VALUE where the building doesn't fit. */
    private int ground(GenerationContext ctx, BoundingBox at) {
        int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE, sum = 0, n = 0;
        for (int i = 0; i <= 4; i++) for (int j = 0; j <= 4; j++) {
            int top = ctx.chunkGenerator().getFirstFreeHeight(at.minX() + (at.getXSpan() - 1) * i / 4, at.minZ() + (at.getZSpan() - 1) * j / 4,
                    Heightmap.Types.WORLD_SURFACE_WG, ctx.heightAccessor(), ctx.randomState());
            min = Math.min(min, top);
            max = Math.max(max, top);
            sum += top;
            n++;
        }
        if (place == Place.WACHTZAAL) return max > ctx.heightAccessor().getMinY() + 1 ? Integer.MIN_VALUE : END_Y + ctx.random().nextInt(END_SPREAD);   // only above the void
        return min <= ctx.chunkGenerator().getSeaLevel() || max - min > MAX_SLOPE ? Integer.MIN_VALUE : sum / n - 1;
    }

    @Override
    public void afterPlace(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox chunk, ChunkPos chunkPos, PiecesContainer pieces) {
        if (place == Place.WACHTZAAL || pieces.pieces().isEmpty() || !(pieces.pieces().getFirst() instanceof PoolElementStructurePiece piece)) return;
        // No floating lawn over a dip or a cave
        BoundingBox box = piece.getBoundingBox();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = Math.max(box.minX(), chunk.minX()); x <= Math.min(box.maxX(), chunk.maxX()); x++)
            for (int z = Math.max(box.minZ(), chunk.minZ()); z <= Math.min(box.maxZ(), chunk.maxZ()); z++)
                for (int y = box.minY() - 1; y > box.minY() - 9; y--) {
                    if (level.getBlockState(p.set(x, y, z)).isSolid()) break;
                    level.setBlock(p, Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
        BlockPos crate = StructureTemplate.transform(place.crate.above(place.ground), Mirror.NONE, piece.getRotation(), BlockPos.ZERO).offset(piece.getPosition());
        if (chunk.isInside(crate) && random.nextFloat() < Config.get().structureCrateMultiplier)
            level.setBlock(crate, (random.nextInt(100) < RARE_PCT ? ModBlocks.RARE_SUPPLY_CRATE : ModBlocks.SUPPLY_CRATE).defaultBlockState(), Block.UPDATE_CLIENTS);
    }
}
