package nl.hospimc.map;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import nl.hospimc.HospiMC;
import nl.hospimc.world.Calls;
import nl.hospimc.world.Claims;
import nl.hospimc.world.Hospital;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Server side of the minimap. Once a second it works out what each player has discovered and sends it when it changed.
 * <ul>
 *   <li>Your own hospital is always known. Other hospitals become known once you walk within {@link #HOSPITAL_SIGHT}
 *       blocks of their claim, and stay known (saved on the player, kept on death).</li>
 *   <li>Your hospital's running call is known as soon as dispatch gives the address. Another hospital's call becomes known
 *       when you come within {@link #CALL_SIGHT} blocks of its zone, until that call ends.</li>
 *   <li>Online colleagues of your hospital in the same dimension show as dots.</li>
 * </ul>
 * Players without the mod on their client simply get nothing.
 */
public final class MapSync {
    public static final int HOSPITAL_SIGHT = 48, CALL_SIGHT = 64;

    private static final Codec<List<UUID>> UUIDS = Codec.list(UUIDUtil.STRING_CODEC);
    /** Hospitals (by owner) this player has discovered. */
    public static final AttachmentType<List<UUID>> KNOWN_HOSPITALS = AttachmentRegistry.create(
            HospiMC.id("map_known_hospitals"), b -> b.persistent(UUIDS).copyOnDeath().initializer(List::of));

    /** Made up once per world; clients keep their explored map under it. */
    private static final AttachmentType<UUID> WORLD_ID = AttachmentRegistry.create(
            HospiMC.id("map_world_id"), b -> b.persistent(UUIDUtil.STRING_CODEC).initializer(UUID::randomUUID));

    /** Who found which running call. Key: hospital + zone, so a new call of the same hospital starts undiscovered. */
    private static final Map<String, Set<UUID>> FOUND_CALLS = new HashMap<>();
    private static final Map<UUID, MapMarkers> LAST_SENT = new HashMap<>();

    private MapSync() {}

    public static void init() {
        PayloadTypeRegistry.clientboundPlay().register(MapMarkers.TYPE, MapMarkers.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(MapWorld.TYPE, MapWorld.CODEC);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            if (ServerPlayNetworking.canSend(handler.player, MapWorld.TYPE)) sender.sendPacket(new MapWorld(server.overworld().getAttachedOrCreate(WORLD_ID)));
        });
    }

    public static void clear() {
        FOUND_CALLS.clear();
        LAST_SENT.clear();
    }

    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % 20 != 7) return;
        List<Calls.MapCall> calls = Calls.mapCalls();
        // forget calls that ended
        Set<String> live = new HashSet<>();
        for (Calls.MapCall c : calls) live.add(callKey(c));
        FOUND_CALLS.keySet().retainAll(live);
        LAST_SENT.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);

        Map<UUID, GlobalPos> cores = Claims.cores();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!ServerPlayNetworking.canSend(p, MapMarkers.TYPE)) continue;
            discover(p, cores, calls);
            MapMarkers m = markersFor(p, server, cores, calls);
            if (!m.equals(LAST_SENT.get(p.getUUID()))) {
                LAST_SENT.put(p.getUUID(), m);
                ServerPlayNetworking.send(p, m);
            }
        }
    }

    private static String callKey(Calls.MapCall c) {
        return c.hospital() + "@" + c.dim().identifier() + ":" + c.zone().getX() + "," + c.zone().getZ();
    }

    private static boolean near(ServerPlayer p, GlobalPos pos, int range) {
        if (!p.level().dimension().equals(pos.dimension())) return false;
        double dx = p.getX() - pos.pos().getX() - 0.5, dz = p.getZ() - pos.pos().getZ() - 0.5;
        return dx * dx + dz * dz <= (double) range * range;
    }

    /** Marks hospitals and calls near p as found, and tells p the first time. */
    private static void discover(ServerPlayer p, Map<UUID, GlobalPos> cores, List<Calls.MapCall> calls) {
        UUID mine = Claims.hospitalOf(p);
        List<UUID> known = p.getAttachedOrElse(KNOWN_HOSPITALS, List.of());
        List<UUID> added = null;
        for (Map.Entry<UUID, GlobalPos> e : cores.entrySet()) {
            UUID owner = e.getKey();
            if (owner.equals(mine) || known.contains(owner)) continue;
            if (!near(p, e.getValue(), Claims.radius(owner) + HOSPITAL_SIGHT) && !owner.equals(Claims.ownerAt(p.level(), p.blockPosition()))) continue;
            if (added == null) added = new ArrayList<>(known);
            added.add(owner);
            p.sendSystemMessage(Component.literal("🗺 Added to your map: " + Hospital.name(owner) + ". The competition.").withStyle(ChatFormatting.GRAY));
        }
        if (added != null) p.setAttached(KNOWN_HOSPITALS, List.copyOf(added));

        for (Calls.MapCall c : calls) {
            if (c.hospital().equals(mine)) continue;
            Set<UUID> found = FOUND_CALLS.computeIfAbsent(callKey(c), k -> new HashSet<>());
            if (found.contains(p.getUUID())) continue;
            if (!near(p, GlobalPos.of(c.dim(), c.zone()), c.radius() + CALL_SIGHT)) continue;
            found.add(p.getUUID());
            p.sendSystemMessage(Component.literal("🗺 You spotted " + Hospital.name(c.hospital()) + "'s call (" + c.label()
                    + "). It's on your map now. Their loot drops just as well as yours...").withStyle(ChatFormatting.GOLD));
        }
    }

    private static MapMarkers markersFor(ServerPlayer p, MinecraftServer server, Map<UUID, GlobalPos> cores, List<Calls.MapCall> calls) {
        List<MapMarkers.Marker> out = new ArrayList<>();
        UUID mine = Claims.hospitalOf(p);
        List<UUID> known = p.getAttachedOrElse(KNOWN_HOSPITALS, List.of());
        for (Map.Entry<UUID, GlobalPos> e : cores.entrySet()) {
            UUID owner = e.getKey();
            boolean own = owner.equals(mine);
            if (!own && !known.contains(owner)) continue;
            BlockPos pos = e.getValue().pos();
            out.add(new MapMarkers.Marker(own ? MapMarkers.Kind.OWN_HOSPITAL : MapMarkers.Kind.OTHER_HOSPITAL,
                    e.getValue().dimension().identifier().toString(), pos.getX(), pos.getZ(), Claims.radius(owner),
                    own ? 0x55FF55 : 0xFF5555, Hospital.name(owner) + (own ? " (yours)" : ""), List.copyOf(Claims.areas(owner))));
        }
        for (Calls.MapCall c : calls) {
            boolean own = c.hospital().equals(mine);
            if (!own) {
                Set<UUID> found = FOUND_CALLS.get(callKey(c));
                if (found == null || !found.contains(p.getUUID())) continue;
            }
            String stage = switch (c.stage()) {
                case TRAVEL -> "on the way";
                case FIGHT -> "treating patients";
                case BOSS -> "mini-boss!";
                case EXTRACT -> "going home";
            };
            String label = own ? "Your " + c.label() + " (" + stage + ")" : Hospital.name(c.hospital()) + ": " + c.label() + " (" + stage + ")";
            out.add(new MapMarkers.Marker(own ? MapMarkers.Kind.OWN_CALL : MapMarkers.Kind.OTHER_CALL, c.dim().identifier().toString(),
                    c.zone().getX(), c.zone().getZ(), c.radius(), c.color(), label));
        }
        if (mine != null) {
            for (ServerPlayer o : server.getPlayerList().getPlayers()) {
                if (o == p || o.isSpectator() || o.level() != p.level() || !Claims.isMember(o, mine)) continue;
                out.add(new MapMarkers.Marker(MapMarkers.Kind.COLLEAGUE, o.level().dimension().identifier().toString(),
                        o.getBlockX(), o.getBlockZ(), 0, 0x55FFFF, o.getPlainTextName()));
            }
        }
        return new MapMarkers(List.copyOf(out));
    }
}
