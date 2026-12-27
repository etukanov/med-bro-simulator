package nl.hospimc.world;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import nl.hospimc.HospiMC;
import nl.hospimc.command.HospitalCommand;
import nl.hospimc.registry.ModItems;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The ambulance back to your hospital, loot and all. It comes in two ways.
 *
 * <p>The free ride home, once your call is cleared ({@link Calls#cleared}): from any dimension, for everyone on the call separately,
 * and for 3 more minutes ({@link Calls#RIDE_TICKS}) once a colleague is home and the call is finished, with {@code /call home} or the button in the chat. You may walk around while you wait, so there's time to pick up the loot.
 *
 * <p>"Voorschrift liggend vervoer", a prescription for non-urgent patient transport, at any other time:
 * - not usable while the call still has to be done (no way out of a fight);
 * - overworld only (no escaping the Nether or the End);
 * - you have to stand still while you wait;
 * - a cooldown of 10 minutes (one in-game day on default settings), which survives relogging and death.
 * The prescription is used up only when the ambulance actually arrives.
 *
 * <p>Either way it takes 10 seconds, and taking damage sends the ambulance away.
 */
public final class Ambulance {
    public static final int CHANNEL_TICKS = 200;
    public static final long COOLDOWN_TICKS = 12_000;
    private static final double MAX_MOVE = 1.5;

    /** Game time of the last ride, per player. */
    public static final AttachmentType<Long> LAST_RIDE = AttachmentRegistry.create(
            HospiMC.id("ambulance_last_ride"), b -> b.persistent(Codec.LONG).copyOnDeath());

    private record Wait(long start, double x, double y, double z, float health, boolean free) {}

    private static final Map<UUID, Wait> WAITING = new HashMap<>();

    private Ambulance() {}

    public static void clear() { WAITING.clear(); }

    public static boolean isWaiting(ServerPlayer p) { return WAITING.containsKey(p.getUUID()); }

    /** Why p can't call the ambulance right now, or null. */
    private static String blocker(ServerPlayer p, boolean free) {
        UUID hospital = Claims.hospitalOf(p);
        if (hospital == null) return "You don't work at a hospital. The ambulance doesn't know where to take you.";
        GlobalPos core = Claims.coreOf(hospital);
        if (core == null) return "Your hospital has no reception desk to drive to.";
        if (free ? !Calls.cleared(p) : Calls.onCall(p)) return Calls.onCall(p) ? "Finish the call first. The ride home is free after that."
                : "The free ride home is for calls you just cleared, and it only waits " + (Calls.RIDE_TICKS / 1200) + " minutes once a colleague is home.";
        if (!free && p.level().dimension() != Level.OVERWORLD) return "No ambulance service in this dimension. Not even the RIZIV covers this.";
        if (Calls.isHome(p, hospital)) return "You're already at your hospital.";
        if (free) return Exams.inExam(p) ? "Finish your exam first." : null;
        long left = cooldownLeft(p);
        if (left > 0) return "The mutualiteit only covers one ride per " + (COOLDOWN_TICKS / 1200) + " minutes. Next ride in " + timeText(left) + ".";
        return null;
    }

    public static long cooldownLeft(ServerPlayer p) {
        Long last = p.getAttached(LAST_RIDE);
        if (last == null) return 0;
        return Math.max(0, last + COOLDOWN_TICKS - p.level().getGameTime());
    }

    /** Right-click with the prescription. After a cleared call that's the free ride too, and the prescription stays in your pocket. */
    public static void start(ServerPlayer p) { start(p, Calls.cleared(p)); }

    /** /call home: the free ride after a cleared call. */
    public static void rideHome(ServerPlayer p) { start(p, true); }

    /** The button in the chat that calls the free ride. */
    static Component homeButton() {
        return HospitalCommand.button("[Ride home]", "/call home", ChatFormatting.GREEN, "Free, with all your loot");
    }

    private static void start(ServerPlayer p, boolean free) {
        if (isWaiting(p)) {
            WAITING.remove(p.getUUID());
            p.sendSystemMessage(Component.literal("You cancel the ambulance. The dispatcher sighs.").withStyle(ChatFormatting.GRAY));
            return;
        }
        String why = blocker(p, free);
        if (why != null) {
            p.sendSystemMessage(Component.literal(why).withStyle(ChatFormatting.RED));
            return;
        }
        WAITING.put(p.getUUID(), new Wait(p.level().getGameTime(), p.getX(), p.getY(), p.getZ(), p.getHealth(), free));
        String lying = free ? nl.hospimc.helper.Students.lyingAt(p) : null;
        if (lying != null) p.sendSystemMessage(Component.literal("💫 Your Stagiair is still lying at " + lying + ". They miss the ride, bag and all.").withStyle(ChatFormatting.YELLOW));
        p.sendSystemMessage(Component.literal(free ? "🚑 Your ride home is here in " + (CHANNEL_TICKS / 20) + " seconds. Grab the loot meanwhile, and don't get hit."
                : "You call for patient transport. Stand still and don't get hit for " + (CHANNEL_TICKS / 20) + " seconds.").withStyle(ChatFormatting.AQUA));
        p.level().playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 1f, 1.4f);
    }

    public static void tick(MinecraftServer server) {
        Iterator<Map.Entry<UUID, Wait>> it = WAITING.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Wait> e = it.next();
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            Wait w = e.getValue();
            if (p == null || !p.isAlive()) { it.remove(); continue; }
            String broke = null;
            if (w.free() && !Calls.cleared(p)) broke = Calls.isHome(p, Claims.hospitalOf(p)) ? "You're home already. The ambulance turns around." : "There's no call to pick you up from any more.";
            else if (p.getHealth() < w.health() || p.hurtTime > 0) broke = "You took damage. The ambulance turns around.";
            else if (!w.free() && p.distanceToSqr(w.x(), w.y(), w.z()) > MAX_MOVE * MAX_MOVE) broke = "You walked off. The ambulance can't find you.";
            else if (!w.free() && Calls.onCall(p)) broke = "You're on a call now. The ambulance turns around.";
            if (broke != null) {
                it.remove();
                Component msg = Component.literal(broke + " ").withStyle(ChatFormatting.RED);
                p.sendSystemMessage(w.free() && Calls.cleared(p) ? msg.copy().append(homeButton()) : msg);
                continue;
            }
            long elapsed = p.level().getGameTime() - w.start();
            ServerLevel level = (ServerLevel) p.level();
            if (elapsed % 10 == 0) {
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX(), p.getY() + 1, p.getZ(), 6, 0.5, 0.8, 0.5, 0);
                if (elapsed % 20 == 0) {
                    long secs = (CHANNEL_TICKS - elapsed) / 20;
                    p.sendOverlayMessage(Component.literal((w.free() ? "🚑 Your ride home is here in " : "🚑 Patient transport arriving in ") + secs + "s... (wee-woo)").withStyle(ChatFormatting.AQUA));
                    level.playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 0.6f, elapsed % 40 == 0 ? 1.6f : 1.2f);
                }
            }
            if (elapsed >= CHANNEL_TICKS) {
                arrive(server, p, w.free());   // still waiting until then: a free ride that was called in time counts
                it.remove();
            }
        }
    }

    private static void arrive(MinecraftServer server, ServerPlayer p, boolean free) {
        String why = blocker(p, free);
        if (why != null) { p.sendSystemMessage(Component.literal(why).withStyle(ChatFormatting.RED)); return; }
        ItemStack slip = free ? ItemStack.EMPTY : findSlip(p);
        if (!free && slip.isEmpty()) { p.sendSystemMessage(Component.literal("You lost your prescription. No prescription, no ride.").withStyle(ChatFormatting.RED)); return; }
        UUID hospital = Claims.hospitalOf(p);
        GlobalPos core = Claims.coreOf(hospital);
        ServerLevel level = server.getLevel(core.dimension());
        if (level == null) return;
        BlockPos spot = besideDesk(level, core.pos());
        if (spot == null) spot = Spawning.surfaceNear(level, core.pos(), 2, 4);
        double x = spot != null ? spot.getX() + 0.5 : core.pos().getX() + 0.5;
        double y = spot != null ? spot.getY() : core.pos().getY() + 1;
        double z = spot != null ? spot.getZ() + 0.5 : core.pos().getZ() + 1.5;
        if (!free) {
            slip.shrink(1);
            p.setAttached(LAST_RIDE, p.level().getGameTime());
        }
        p.closeContainer();
        p.stopRiding();
        p.teleportTo(level, x, y, z, Set.of(), p.getYRot(), p.getXRot(), true);
        p.resetFallDistance();
        level.playSound(null, BlockPos.containing(x, y, z), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 1f, 0.8f);
        p.sendSystemMessage(Component.literal("The ambulance drops you off at " + Claims.baseName(hospital)
                + (free ? ". \"All this loot? I didn't see anything.\"" : ". The driver asks for your mutualiteit klevertje.")).withStyle(ChatFormatting.GREEN));
    }

    /** Somewhere to stand near the desk and on the same floor, so you don't get out on the roof. Null if it's all full. */
    private static BlockPos besideDesk(ServerLevel level, BlockPos desk) {
        for (int r = 2; r <= 4; r++) for (int dy : new int[]{0, 1, -1}) for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
            if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
            BlockPos at = desk.offset(dx, dy, dz);
            if (MugRide.free(level, at) && MugRide.free(level, at.above()) && level.getBlockState(at.below()).isFaceSturdy(level, at.below(), Direction.UP)) return at;
        }
        return null;
    }

    private static ItemStack findSlip(ServerPlayer p) {
        for (var hand : net.minecraft.world.InteractionHand.values()) {
            ItemStack s = p.getItemInHand(hand);
            if (s.is(ModItems.AMBULANCE_PRESCRIPTION)) return s;
        }
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(ModItems.AMBULANCE_PRESCRIPTION)) return s;
        }
        return ItemStack.EMPTY;
    }

    public static String timeText(long ticks) {
        long s = (ticks + 19) / 20;
        return s >= 60 ? (s / 60) + "m " + (s % 60) + "s" : s + "s";
    }
}
