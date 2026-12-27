package nl.hospimc.worldgen;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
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
import nl.hospimc.HospiMC;
import nl.hospimc.Config;
import nl.hospimc.registry.ModBlocks;

import java.util.Optional;

/**
 * Jessa Ziekenhuis bouwwerf, the structure of the Longziekten call: one building of 63 by 49 blocks, drawn by tools/jessa_bouwwerf.py.
 * It is a structure type of its own because a jigsaw can't have a basement here: the land would be levelled to the basement's floor.
 */
public class BouwwerfStructure extends Structure {
    public static final Identifier ID = HospiMC.id("jessa_bouwwerf");
    public static final ResourceKey<Structure> KEY = ResourceKey.create(Registries.STRUCTURE, ID);
    public static final MapCodec<BouwwerfStructure> CODEC = simpleCodec(BouwwerfStructure::new);
    public static final StructureType<BouwwerfStructure> TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, ID, () -> CODEC);

    /** Layers of the template below the grass, see Y0 in tools/jessa_bouwwerf.py. */
    public static final int GROUND = 8;
    /** The roof terrace on the west wing: where the supply crate stands. */
    public static final BlockPos CRATE = new BlockPos(18, GROUND + 16, 14);
    /** The corners of the basement, walls included. */
    private static final BlockPos BASEMENT_FROM = new BlockPos(14, 0, 4), BASEMENT_TO = new BlockPos(48, GROUND, 25);
    /** It isn't built on land that is steeper than this over the whole site. */
    private static final int MAX_SLOPE = 14;
    private static final int RARE_PCT = 55, LEGENDARY_PCT = 5;   // the rest is Common

    public BouwwerfStructure(StructureSettings settings) { super(settings); }

    public static void init() {}

    @Override
    public StructureType<?> type() { return TYPE; }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        int x = ctx.chunkPos().getBlockX(8), z = ctx.chunkPos().getBlockZ(8);
        if (!ctx.couldValidBiomeExistInTerrainColumn(x, z)) return Optional.empty();
        Rotation rotation = Rotation.getRandom(ctx.random());
        StructurePoolElement element = StructurePoolElement.single(ID.toString(), LiquidSettings.IGNORE_WATERLOGGING).apply(StructureTemplatePool.Projection.RIGID);
        BoundingBox size = element.getBoundingBox(ctx.structureTemplateManager(), BlockPos.ZERO, rotation);
        BlockPos corner = new BlockPos(x - size.getCenter().getX(), 0, z - size.getCenter().getZ());
        BoundingBox at = size.moved(corner.getX(), 0, corner.getZ());

        int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE, sum = 0, n = 0;
        for (int i = 0; i <= 4; i++) for (int j = 0; j <= 4; j++) {
            int px = at.minX() + (at.getXSpan() - 1) * i / 4, pz = at.minZ() + (at.getZSpan() - 1) * j / 4;
            int top = ctx.chunkGenerator().getFirstFreeHeight(px, pz, Heightmap.Types.WORLD_SURFACE_WG, ctx.heightAccessor(), ctx.randomState());
            if (top <= ctx.chunkGenerator().getSeaLevel()) return Optional.empty();   // a lake or the sea
            min = Math.min(min, top);
            max = Math.max(max, top);
            if (max - min > MAX_SLOPE) return Optional.empty();
            sum += top;
            n++;
        }
        BlockPos pos = corner.atY(sum / n - 1 - GROUND);
        return Optional.of(new GenerationStub(new BlockPos(x, sum / n, z), builder -> builder.addPiece(new PoolElementStructurePiece(ctx.structureTemplateManager(), element, pos,
                GROUND + 1, rotation, element.getBoundingBox(ctx.structureTemplateManager(), pos, rotation), LiquidSettings.IGNORE_WATERLOGGING))));
    }

    @Override
    public void afterPlace(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox chunk, ChunkPos chunkPos, PiecesContainer pieces) {
        if (pieces.pieces().isEmpty() || !(pieces.pieces().getFirst() instanceof PoolElementStructurePiece piece)) return;
        BoundingBox box = piece.getBoundingBox();
        // No floating lawn over a dip or a cave. Under the basement it starts below the floor, or the rooms would fill up too.
        BoundingBox basement = BoundingBox.fromCorners(at(BASEMENT_FROM, piece), at(BASEMENT_TO, piece));
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = Math.max(box.minX(), chunk.minX()); x <= Math.min(box.maxX(), chunk.maxX()); x++)
            for (int z = Math.max(box.minZ(), chunk.minZ()); z <= Math.min(box.maxZ(), chunk.maxZ()); z++)
                for (int y = basement.isInside(x, box.minY(), z) ? box.minY() : box.minY() + GROUND - 4; y > box.minY() - 8; y--) {
                    BlockPos.MutableBlockPos at = p.set(x, y, z);
                    if (level.getBlockState(at).isSolid()) break;
                    level.setBlock(at, Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
        BlockPos crate = at(CRATE, piece);
        if (chunk.isInside(crate) && random.nextFloat() < Config.get().structureCrateMultiplier) {
            level.setBlock(crate, crate(random), Block.UPDATE_CLIENTS);
        }
    }

    /** What kind of supply crate a Code Zwart building gets. */
    public static BlockState crate(RandomSource random) {
        int roll = random.nextInt(100);
        return (roll < LEGENDARY_PCT ? ModBlocks.LEGENDARY_SUPPLY_CRATE : roll < LEGENDARY_PCT + RARE_PCT ? ModBlocks.RARE_SUPPLY_CRATE : ModBlocks.SUPPLY_CRATE).defaultBlockState();
    }

    /** A place in the template, in the world. */
    private static BlockPos at(BlockPos local, PoolElementStructurePiece piece) {
        return StructureTemplate.transform(local, Mirror.NONE, piece.getRotation(), BlockPos.ZERO).offset(piece.getPosition());
    }
}
