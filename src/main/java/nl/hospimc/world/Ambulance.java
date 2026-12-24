package nl.hospimc.world;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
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
import nl.hospimc.registry.ModItems;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * "Voorschrift liggend vervoer": a prescription for non-urgent patient transport that takes you back
 * to your hospital. Built so it can't skip the extraction risk of calls:
 * - not usable on a call (you extract on foot), nor with unfiled call loot in your pockets;
 * - overworld only (no escaping the Nether or the End);
 * - a 10 second wait for the ambulance that breaks when you move or take damage;
 * - a cooldown of 10 minutes (one in-game day on default settings), which survives relogging and death.
 * The prescription is used up only when the ambulance actually arrives.
 */
public final class Ambulance {
    public static final int CHANNEL_TICKS = 200;
    public static final long COOLDOWN_TICKS = 12_000;
    private static final double MAX_MOVE = 1.5;

    /** Game time of the last ride, per player. */
    public static final AttachmentType<Long> LAST_RIDE = AttachmentRegistry.create(
            HospiMC.id("ambulance_last_ride"), b -> b.persistent(Codec.LONG).copyOnDeath());

    private record Wait(long start, double x, double y, double z, float health) {}

    private static final Map<UUID, Wait> WAITING = new HashMap<>();

    private Ambulance() {}

    public static void clear() { WAITING.clear(); }

    public static boolean isWaiting(ServerPlayer p) { return WAITING.containsKey(p.getUUID()); }

    /** Why p can't call the ambulance right now, or null. */
    public static String blocker(ServerPlayer p) {
        UUID hospital = Claims.hospitalOf(p);
        if (hospital == null) return "You don't work at a hospital. The ambulance doesn't know where to take you.";
        GlobalPos core = Claims.coreOf(hospital);
        if (core == null) return "Your hospital has no reception desk to drive to.";
        if (Calls.onCall(p)) return "You're on a call! Extract on foot, like a real hunter.";
        if (p.level().dimension() != Level.OVERWORLD) return "No ambulance service in this dimension. Not even the RIZIV covers this.";
        if (Calls.isHome(p, hospital)) return "You're already at your hospital.";
        if (nl.hospimc.career.Career.countItem(p, ModItems.ERELOONNOTA) > 0 || nl.hospimc.career.Career.countItem(p, ModItems.CASUSVERSLAG) > 0)
            return "Patient transport doesn't carry paperwork. Bring your ereloonnota's and casusverslagen home yourself.";
        if (nl.hospimc.helper.Students.countItem(p, ModItems.ERELOONNOTA) > 0 || nl.hospimc.helper.Students.countItem(p, ModItems.CASUSVERSLAG) > 0)
            return "Nice try. Your Stagiair's bag is full of paperwork, and the ambulance doesn't carry that either.";
        long left = cooldownLeft(p);
        if (left > 0) return "The mutualiteit only covers one ride per " + (COOLDOWN_TICKS / 1200) + " minutes. Next ride in " + timeText(left) + ".";
        return null;
    }

    public static long cooldownLeft(ServerPlayer p) {
        Long last = p.getAttached(LAST_RIDE);
        if (last == null) return 0;
        return Math.max(0, last + COOLDOWN_TICKS - p.level().getGameTime());
    }

    /** Right-click with the prescription. */
    public static void start(ServerPlayer p) {
        if (isWaiting(p)) {
            WAITING.remove(p.getUUID());
            p.sendSystemMessage(Component.literal("You cancel the ambulance. The dispatcher sighs.").withStyle(ChatFormatting.GRAY));
            return;
        }
        String why = blocker(p);
        if (why != null) {
            p.sendSystemMessage(Component.literal(why).withStyle(ChatFormatting.RED));
            return;
        }
        WAITING.put(p.getUUID(), new Wait(p.level().getGameTime(), p.getX(), p.getY(), p.getZ(), p.getHealth()));
        p.sendSystemMessage(Component.literal("You call for patient transport. Stand still and don't get hit for " + (CHANNEL_TICKS / 20) + " seconds.").withStyle(ChatFormatting.AQUA));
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
            if (p.getHealth() < w.health() || p.hurtTime > 0) broke = "You took damage. The ambulance turns around.";
            else if (p.distanceToSqr(w.x(), w.y(), w.z()) > MAX_MOVE * MAX_MOVE) broke = "You walked off. The ambulance can't find you.";
            else if (Calls.onCall(p)) broke = "You're on a call now. The ambulance turns around.";
            if (broke != null) {
                it.remove();
                p.sendSystemMessage(Component.literal(broke).withStyle(ChatFormatting.RED));
                continue;
            }
            long elapsed = p.level().getGameTime() - w.start();
            ServerLevel level = (ServerLevel) p.level();
            if (elapsed % 10 == 0) {
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX(), p.getY() + 1, p.getZ(), 6, 0.5, 0.8, 0.5, 0);
                if (elapsed % 20 == 0) {
                    long secs = (CHANNEL_TICKS - elapsed) / 20;
                    p.sendOverlayMessage(Component.literal("🚑 Patient transport arriving in " + secs + "s... (wee-woo)").withStyle(ChatFormatting.AQUA));
                    level.playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 0.6f, elapsed % 40 == 0 ? 1.6f : 1.2f);
                }
            }
            if (elapsed >= CHANNEL_TICKS) {
                it.remove();
                arrive(server, p);
            }
        }
    }

    private static void arrive(MinecraftServer server, ServerPlayer p) {
        String why = blocker(p);
        if (why != null) { p.sendSystemMessage(Component.literal(why).withStyle(ChatFormatting.RED)); return; }
        ItemStack slip = findSlip(p);
        if (slip.isEmpty()) { p.sendSystemMessage(Component.literal("You lost your prescription. No prescription, no ride.").withStyle(ChatFormatting.RED)); return; }
        UUID hospital = Claims.hospitalOf(p);
        GlobalPos core = Claims.coreOf(hospital);
        ServerLevel level = server.getLevel(core.dimension());
        if (level == null) return;
        BlockPos spot = Spawning.surfaceNear(level, core.pos(), 2, 4);
        double x = spot != null ? spot.getX() + 0.5 : core.pos().getX() + 0.5;
        double y = spot != null ? spot.getY() : core.pos().getY() + 1;
        double z = spot != null ? spot.getZ() + 0.5 : core.pos().getZ() + 1.5;
        slip.shrink(1);
        p.setAttached(LAST_RIDE, p.level().getGameTime());
        p.teleportTo(level, x, y, z, Set.of(), p.getYRot(), p.getXRot(), true);
        level.playSound(null, BlockPos.containing(x, y, z), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 1f, 0.8f);
        p.sendSystemMessage(Component.literal("The ambulance drops you off at " + Claims.baseName(hospital) + ". The driver asks for your mutualiteit klevertje.").withStyle(ChatFormatting.GREEN));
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
