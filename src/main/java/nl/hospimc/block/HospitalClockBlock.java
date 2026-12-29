package nl.hospimc.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import nl.hospimc.registry.ModBlocks;
import nl.hospimc.world.RoomDecor;

/** A wall clock with the real time of the game. The hands are drawn by client/ClockRenderer. */
public class HospitalClockBlock extends PlaceBlock implements EntityBlock {
    public HospitalClockBlock(Properties props) { super(props, box(1, 1, 14, 15, 15, 16), RoomDecor::clock); }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Entity(pos, state); }

    /** Nothing to remember; it is only there so the hands get drawn. */
    public static class Entity extends BlockEntity {
        public Entity(BlockPos pos, BlockState state) { super(ModBlocks.HOSPITAL_CLOCK_ENTITY, pos, state); }
    }
}
