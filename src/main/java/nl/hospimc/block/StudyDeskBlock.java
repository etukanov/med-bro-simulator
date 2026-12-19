package nl.hospimc.block;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import nl.hospimc.menu.StudyMenu;

/** Personal study desk: turn XP items into career XP and take your exams. */
public class StudyDeskBlock extends Block {
    public StudyDeskBlock(Properties props) {
        super(props);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer p) {
            p.openMenu(new SimpleMenuProvider((id, inv, pl) -> new StudyMenu(id, inv, p, pos), Component.literal("Study Desk")));
        }
        return InteractionResult.SUCCESS;
    }
}
