package nl.hospimc.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;
import nl.hospimc.world.Places;

/** Something to touch in the Studentenkot, the rusthuis or the Wachtzaal. In the right building it does what it is there for; anywhere else, whatever a hospital has of it. */
public class PlaceBlock extends FurnitureBlock {
    /** What it does outside its own building. */
    @FunctionalInterface
    public interface Otherwise { void use(ServerPlayer p, BlockPos pos, BlockHitResult hit); }

    private final Otherwise otherwise;

    public PlaceBlock(Properties props, VoxelShape shape, Otherwise otherwise) {
        super(props, shape);
        this.otherwise = otherwise;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer p && !Places.use(p, pos, this, hit)) otherwise.use(p, pos, hit);
        return InteractionResult.SUCCESS;
    }
}
