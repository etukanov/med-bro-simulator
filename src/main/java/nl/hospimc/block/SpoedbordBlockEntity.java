package nl.hospimc.block;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import nl.hospimc.registry.ModBlocks;
import nl.hospimc.world.Calls;
import nl.hospimc.world.Claims;

import java.util.List;
import java.util.Optional;

/** What the Spoedbord shows. The server works it out twice a second and sends it to everyone near when it changed; it is never saved. */
public class SpoedbordBlockEntity extends BlockEntity {
    /** One call: its triage level and colour, what it's called and where it is. */
    public record Call(String level, int color, String name, String place) {
        static final Codec<Call> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("level").forGetter(Call::level), Codec.INT.fieldOf("color").forGetter(Call::color),
                Codec.STRING.fieldOf("name").forGetter(Call::name), Codec.STRING.fieldOf("place").forGetter(Call::place)).apply(i, Call::new));
    }

    /** The running call. goal 0 = nothing to count; endsAt is in game time, 0 = no time limit yet. */
    public record Running(Call call, String objective, int done, int goal, long endsAt, String team) {
        static final Codec<Running> CODEC = RecordCodecBuilder.create(i -> i.group(
                Call.CODEC.fieldOf("call").forGetter(Running::call), Codec.STRING.fieldOf("objective").forGetter(Running::objective),
                Codec.INT.fieldOf("done").forGetter(Running::done), Codec.INT.fieldOf("goal").forGetter(Running::goal),
                Codec.LONG.fieldOf("ends_at").forGetter(Running::endsAt), Codec.STRING.fieldOf("team").forGetter(Running::team)).apply(i, Running::new));
    }

    /** hospital is empty outside a hospital. waiting is empty until somebody opens the board and today's calls are rolled. */
    public record Screen(String hospital, Optional<Running> running, List<Call> waiting) {
        public static final Screen NO_SIGNAL = new Screen("", Optional.empty(), List.of());
        static final Codec<Screen> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("hospital").forGetter(Screen::hospital), Running.CODEC.optionalFieldOf("running").forGetter(Screen::running),
                Call.CODEC.listOf().fieldOf("waiting").forGetter(Screen::waiting)).apply(i, Screen::new));
    }

    private static final String KEY = "screen";
    private Screen screen = Screen.NO_SIGNAL;

    public SpoedbordBlockEntity(BlockPos pos, BlockState state) { super(ModBlocks.SPOEDBORD_ENTITY, pos, state); }

    public Screen screen() { return screen; }

    static void tick(Level level, BlockPos pos, BlockState state, SpoedbordBlockEntity be) {
        if ((level.getGameTime() + pos.hashCode()) % 10 != 0) return;
        Screen now = Calls.screen(Claims.ownerAt(level, pos));
        if (now.equals(be.screen)) return;
        be.screen = now;
        level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.store(KEY, Screen.CODEC, level instanceof ServerLevel ? Calls.screen(Claims.ownerAt(level, worldPosition)) : screen);
        return tag;
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        in.read(KEY, Screen.CODEC).ifPresent(s -> screen = s);
    }
}
