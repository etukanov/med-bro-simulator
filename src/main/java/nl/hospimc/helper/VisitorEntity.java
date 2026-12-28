package nl.hospimc.helper;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import nl.hospimc.world.RandomEvents;

import java.util.UUID;

/** Somebody who turns up for a surprise event ({@link RandomEvents}). Walks and opens doors like a patient, but isn't one. */
public class VisitorEntity extends PatientEntity {
    /** How close someone who follows a player stays, and from where they give up walking and take a taxi. */
    private static final int NEAR = 3, TAXI = 24;

    private int behind;

    public VisitorEntity(EntityType<? extends VisitorEntity> type, Level level) { super(type, level); }

    public void visit(UUID hospital, String look, Component name) {
        admit(hospital, UUID.randomUUID(), look, "");
        setCustomName(name);
    }

    /** Called every second while they follow this player. */
    public void follow(ServerPlayer p) {
        double far = distanceTo(p);
        if (far <= NEAR) {
            getNavigation().stop();
            behind = 0;
            return;
        }
        behind = far > TAXI || getNavigation().isDone() ? behind + 1 : 0;
        getNavigation().moveTo(p, 1.35);
        if (behind < 6 || !p.onGround() || p.level() != level()) return;
        behind = 0;
        BlockPos at = p.blockPosition();
        teleportTo(at.getX() + 0.5, p.getY(), at.getZ() + 0.5);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer p && hand == InteractionHand.MAIN_HAND && !isLeaving()) RandomEvents.clicked(p, this);
        return InteractionResult.SUCCESS;
    }

    /** Off they go. */
    public void sendHome(ServerLevel level) { leave(RandomEvents.wayOut(this)); }
}
