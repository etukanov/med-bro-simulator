package nl.hospimc.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import nl.hospimc.registry.ModBlocks;
import nl.hospimc.world.Claims;

import java.util.UUID;

/** Holds the reception desk's shared storage (36 slots), visible to every member of the hospital. */
public class DeskBlockEntity extends BlockEntity {
    public static final int SIZE = 36;
    public final SimpleContainer storage = new SimpleContainer(SIZE) {
        @Override
        public void setChanged() {
            super.setChanged();
            DeskBlockEntity.this.setChanged();
        }
    };

    /** Name from a renamed desk item, used when the praktijk is opened on this (still unbound) desk. */
    public String pendingName;
    /** Where the receptionist stands: away from whoever placed the desk. Null for desks from before this was remembered. */
    public Direction behind;

    public DeskBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.DESK_ENTITY, pos, state);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        storage.getItems().clear();
        ContainerHelper.loadAllItems(in, storage.getItems());
        pendingName = in.getStringOr("pending_name", "");
        if (pendingName.isEmpty()) pendingName = null;
        behind = Direction.byName(in.getStringOr("behind", ""));
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        ContainerHelper.saveAllItems(out, storage.getItems());
        if (pendingName != null) out.putString("pending_name", pendingName);
        if (behind != null) out.putString("behind", behind.getName());
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null) Containers.dropContents(level, pos, storage);
        super.preRemoveSideEffects(pos, state);
    }

    /** The desk of a hospital owner, if its chunk is loaded. */
    public static DeskBlockEntity of(MinecraftServer server, UUID owner) {
        if (server == null || owner == null) return null;
        GlobalPos core = Claims.coreOf(owner);
        if (core == null) return null;
        ServerLevel level = server.getLevel(core.dimension());
        if (level == null || !level.isLoaded(core.pos())) return null;
        return level.getBlockEntity(core.pos()) instanceof DeskBlockEntity d ? d : null;
    }
}
