package nl.hospimc.world;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** One of our own buildings in the world: where everything from its drawing in tools/ ended up. */
abstract class Building {
    static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    final ServerLevel level;
    final BoundingBox box;
    final PoolElementStructurePiece piece;
    private final Identifier template;
    /** Layers of the drawing below the ground. */
    private final int ground;
    private final Map<Block, List<StructureBlockInfo>> blocks = new HashMap<>();

    Building(ServerLevel level, PoolElementStructurePiece piece, Identifier template, int ground) {
        this.level = level;
        this.piece = piece;
        this.box = piece.getBoundingBox();
        this.template = template;
        this.ground = ground;
    }

    /** A place in the drawing (ground = y 0), in the world. */
    BlockPos at(int x, int y, int z) {
        return StructureTemplate.transform(new BlockPos(x, y + ground, z), Mirror.NONE, piece.getRotation(), BlockPos.ZERO).offset(piece.getPosition());
    }

    BlockPos at(BlockPos p) { return at(p.getX(), p.getY(), p.getZ()); }

    /** Height in the drawing. */
    int height(int y) { return y - box.minY() - ground; }

    int floor(int y) { return box.minY() + ground + y; }

    /** Every place in the building where this kind of block belongs, with the state it was built in. */
    List<StructureBlockInfo> all(Block block) {
        return blocks.computeIfAbsent(block, b -> level.getStructureTemplateManager().getOrEmpty(template)
                .filterBlocks(piece.getPosition(), new StructurePlaceSettings().setRotation(piece.getRotation()), b));
    }

    void put(BlockPos pos, BlockState state) { if (level.getBlockState(pos) != state) level.setBlock(pos, state, QUIET); }
}
