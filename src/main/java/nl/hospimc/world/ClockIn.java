package nl.hospimc.world;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import nl.hospimc.HospiMC;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The prikklok: the first time each in-game day a member walks into their own hospital, they clock in.
 * Clocking in is what wakes up the Helipad: once per in-game day, the first clock-in at a hospital with a
 * Helipad brings in a Common Supply Crate, sometimes a Rare one (into the desk storage). No one at work, no helicopter.
 */
public final class ClockIn {
    private static final Codec<Map<UUID, Long>> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.LONG);
    /** Player -> in-game day they last clocked in. */
    public static final AttachmentType<Map<UUID, Long>> PLAYERS = AttachmentRegistry.create(
            HospiMC.id("clock_in_players"), b -> b.persistent(CODEC).initializer(Map::of));
    /** Hospital owner -> in-game day the helicopter last came. */
    public static final AttachmentType<Map<UUID, Long>> HELIPAD = AttachmentRegistry.create(
            HospiMC.id("clock_in_helipad"), b -> b.persistent(CODEC).initializer(Map::of));

    private static final List<String> QUIPS = List.of(
            "Coffee machine located. Day can begin.",
            "Your locker still smells like yesterday's night shift.",
            "The nurses pretend not to notice you're late.",
            "Someone took your favourite stethoscope again.",
            "Badge works on the third try. As always.",
            "Overtime is not paid. Overtime is character building.");

    /** Chance that a delivered crate is a Rare one instead of a Common one. */
    private static final float RARE_CRATE_CHANCE = 0.10f;

    private ClockIn() {}

    public static void init() {}

    /** Every 2 seconds: anyone standing in their own hospital who hasn't clocked in today, clocks in. */
    public static void tick(MinecraftServer s) {
        if (s.getTickCount() % 40 != 0) return;
        ServerLevel ow = s.overworld();
        long day = DayLength.dayNumber(ow);
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            if (p.isSpectator()) continue;
            UUID owner = Claims.ownerAt(p.level(), p.blockPosition());
            if (owner == null || !Claims.isMember(p, owner)) continue;
            Map<UUID, Long> players = get(ow, PLAYERS);
            Long last = players.get(p.getUUID());
            if (last != null && last == day) continue;
            players = new HashMap<>(players);
            players.put(p.getUUID(), day);
            ow.setAttached(PLAYERS, Map.copyOf(players));
            clockIn(s, ow, p, owner, day);
        }
    }

    private static void clockIn(MinecraftServer s, ServerLevel ow, ServerPlayer p, UUID owner, long day) {
        p.playSound(SoundEvents.NOTE_BLOCK_CHIME.value(), 0.8f, 1.4f);
        p.sendSystemMessage(Component.literal("🕘 *beep* You clocked in at " + Claims.baseName(owner) + " (day " + (day + 1) + "). "
                + QUIPS.get(p.getRandom().nextInt(QUIPS.size()))).withStyle(ChatFormatting.AQUA));
        int heliLevel = Rooms.working(owner, Rooms.Room.HELIPAD);
        if (heliLevel == 0) return;
        Map<UUID, Long> heli = get(ow, HELIPAD);
        Long last = heli.get(owner);
        if (last != null && last == day) return;
        heli = new HashMap<>(heli);
        heli.put(owner, day);
        ow.setAttached(HELIPAD, Map.copyOf(heli));
        int rare = 0;
        for (int i = 0; i < (heliLevel >= 2 ? 2 : 1); i++) {
            boolean lucky = p.getRandom().nextFloat() < RARE_CRATE_CHANCE;
            if (lucky) rare++;
            Rooms.deliver(owner, new ItemStack(lucky ? nl.hospimc.registry.ModBlocks.RARE_SUPPLY_CRATE : nl.hospimc.registry.ModBlocks.SUPPLY_CRATE));
        }
        if (heliLevel >= 3) nl.hospimc.career.Career.give(p, new ItemStack(nl.hospimc.registry.ModItems.ADRENALINE, 1));
        p.playSound(SoundEvents.FIREWORK_ROCKET_LAUNCH, 1f, 0.6f);
        p.sendSystemMessage(Component.literal("🚁 The helicopter saw someone actually show up for work and dropped today's Supply Crate" + (heliLevel >= 2 ? "s" : "")
                + " in the desk storage." + (heliLevel >= 3 ? " The pilot also tossed you an adrenaline shot. \"For the commute.\"" : ""))
                .withStyle(ChatFormatting.GOLD));
        if (rare > 0) p.sendSystemMessage(Component.literal(rare == 1 ? "✨ " + (heliLevel >= 2 ? "One of them" : "It") + " is a Rare crate. The pilot grabbed the wrong pallet."
                : "✨ Both are Rare crates. Someone at the depot is getting fired.").withStyle(ChatFormatting.AQUA));
    }

    private static Map<UUID, Long> get(ServerLevel ow, AttachmentType<Map<UUID, Long>> type) {
        Map<UUID, Long> m = ow.getAttached(type);
        return m == null ? Map.of() : m;
    }
}
