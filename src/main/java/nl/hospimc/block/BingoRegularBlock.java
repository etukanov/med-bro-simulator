package nl.hospimc.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import nl.hospimc.world.Places;

/** A skeleton in an armchair with a bingo card. In the rusthuis it gets up when somebody hits it, or has bingo. */
public class BingoRegularBlock extends WaitingPatientBlock {
    public BingoRegularBlock(Properties props, String... lines) { super(props, lines); }

    @Override
    protected void attack(BlockState state, Level level, BlockPos pos, Player player) {
        if (player instanceof ServerPlayer p) Places.hit(p, pos, this);
    }
}
