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
import net.minecraft.world.phys.shapes.VoxelShape;
import nl.hospimc.menu.StudyMenu;

/** Personal study desk: opens Het Dossier, where you take exams, claim your sub-specialty and study XP items. */
public class StudyDeskBlock extends FurnitureBlock {
    public StudyDeskBlock(Properties props, VoxelShape shape) {
        super(props, shape);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer p) {
            // Het Dossier (class tree, exams, sub-specialties); old clients without the menu get the study chest directly.
            if (!nl.hospimc.ui.Dossier.open(p, nl.hospimc.ui.Dossier.Source.STUDY_DESK, pos, nl.hospimc.world.Claims.hospitalOf(p), "tree"))
                p.openMenu(new SimpleMenuProvider((id, inv, pl) -> new StudyMenu(id, inv, p, pos), Component.literal("Study Desk")));
        }
        return InteractionResult.SUCCESS;
    }
}
