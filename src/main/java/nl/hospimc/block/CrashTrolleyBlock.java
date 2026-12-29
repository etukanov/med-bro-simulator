package nl.hospimc.block;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import nl.hospimc.world.Gadgets;

/** The red trolley of the Emergency Department. Nobody opens it quietly. Not the Crash Cart, which is a weapon. */
public class CrashTrolleyBlock extends StorageFurnitureBlock {
    public CrashTrolleyBlock(Properties props) { super(props, Shapes.or(box(1, 0, 1, 15, 14, 15.5), box(3, 14, 7, 12, 16, 13)), 2); }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer p && !p.isSecondaryUseActive()) Gadgets.clear(p, pos);
        return super.useWithoutItem(state, level, pos, player, hit);
    }

    @Override
    protected Component title() { return Component.literal("⚡ Crash Trolley"); }

    @Override
    protected SoundEvent sound(boolean open) { return open ? SoundEvents.BARREL_OPEN : SoundEvents.BARREL_CLOSE; }
}
