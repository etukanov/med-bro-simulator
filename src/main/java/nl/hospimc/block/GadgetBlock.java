package nl.hospimc.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import nl.hospimc.world.RoomDecor;

/** Furniture with a plug: right-click switches it on and off, or lets it run for a while. */
public class GadgetBlock extends BigFurnitureBlock {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    /** What it does when somebody presses the button; on = it now runs. */
    @FunctionalInterface
    public interface Pressed { void press(ServerPlayer p, BlockPos pos, boolean on); }

    /** What it does when it's done. */
    @FunctionalInterface
    public interface Done { void done(ServerLevel level, BlockPos pos); }

    private final int time;
    private final Pressed pressed;
    private final Done done;

    /** One with a switch. It's on when you place it. */
    public GadgetBlock(Properties props, BigParts parts, Pressed pressed) { this(props, parts, 0, pressed, null); }

    /** One that runs for so many ticks after a click. A click while it runs also calls pressed, with on = false. */
    public GadgetBlock(Properties props, BigParts parts, int time, Pressed pressed, Done done) {
        super(props, parts, null);
        this.time = time;
        this.pressed = pressed;
        this.done = done;
        registerDefaultState(defaultBlockState().setValue(LIT, time == 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(LIT);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer p) || RoomDecor.tooSoon(p)) return InteractionResult.SUCCESS;
        BlockPos main = parts.main(state, pos);
        boolean on = !state.getValue(LIT);
        if (on || time == 0) parts.set(level, main, LIT, on);
        if (on && time > 0) level.scheduleTick(main, this, time);
        pressed.press(p, main, on);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (time == 0 || !state.getValue(LIT)) return;
        parts.set(level, pos, LIT, false);
        done.done(level, pos);
    }
}
