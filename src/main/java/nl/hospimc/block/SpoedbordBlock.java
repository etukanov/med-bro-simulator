package nl.hospimc.block;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import nl.hospimc.menu.SpoedbordMenu;

/** The Spoedbord: the emergency board in your hospital where you take calls (raids). See {@link nl.hospimc.world.Calls}. */
public class SpoedbordBlock extends Block {
    public SpoedbordBlock(Properties props) {
        super(props);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer p) open(p, pos);
        return InteractionResult.SUCCESS;
    }

    /** Opens the board's menu, and calls the Spoedarts over if the hospital has a working Emergency Department. */
    public static void open(ServerPlayer p, BlockPos pos) {
        java.util.UUID h = nl.hospimc.world.Claims.ownerAt(p.level(), pos);
        if (h != null && h.equals(nl.hospimc.world.Claims.hospitalOf(p))) nl.hospimc.world.Doctors.atBoard(p.level(), pos, h, p);
        p.openMenu(new SimpleMenuProvider((id, inv, pl) -> new SpoedbordMenu(id, inv, p, pos), Component.literal("Spoedbord")));
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos, boolean moved) {
        // The Spoedarts goes home when the board is gone.
        for (var m : level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new net.minecraft.world.phys.AABB(pos).inflate(6),
                m -> pos.equals(nl.hospimc.world.Doctors.anchorOf(m)))) m.discard();
        super.affectNeighborsAfterRemoval(state, level, pos, moved);
    }
}
