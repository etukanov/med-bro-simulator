package nl.hospimc.map;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import nl.hospimc.HospiMC;

import java.util.ArrayList;
import java.util.List;

/**
 * What the server tells a player's minimap: the hospitals and calls that player has discovered, plus their own team.
 * The server decides what is discovered; the client only draws it. Sent again whenever the list changes.
 */
public record MapMarkers(List<Marker> markers) implements CustomPacketPayload {
    public static final Type<MapMarkers> TYPE = new Type<>(HospiMC.id("map_markers"));

    /** What a marker is. The client picks the icon from this. */
    public enum Kind {
        /** Your own hospital (or the one you work at). */
        OWN_HOSPITAL,
        /** Somebody else's hospital that you have walked past. */
        OTHER_HOSPITAL,
        /** Your hospital's running call: the address dispatch gave you. */
        OWN_CALL,
        /** Another hospital's call that you stumbled upon. Free loot, or a fight. */
        OTHER_CALL,
        /** A colleague of your hospital, online in the same dimension. */
        COLLEAGUE
    }

    /**
     * One thing on the map. dim is the dimension id ("minecraft:overworld"), radius the zone or claim size in blocks (0 = a dot),
     * color an RGB color for the icon, label the hover / list text.
     */
    public record Marker(Kind kind, String dim, int x, int z, int radius, int color, String label) {}

    @Override
    public Type<MapMarkers> type() { return TYPE; }

    public static final StreamCodec<RegistryFriendlyByteBuf, MapMarkers> CODEC = StreamCodec.of(MapMarkers::write, MapMarkers::read);

    private static void write(RegistryFriendlyByteBuf b, MapMarkers m) {
        b.writeVarInt(m.markers.size());
        for (Marker k : m.markers) {
            b.writeVarInt(k.kind.ordinal());
            b.writeUtf(k.dim);
            b.writeVarInt(k.x);
            b.writeVarInt(k.z);
            b.writeVarInt(k.radius);
            b.writeInt(k.color);
            b.writeUtf(k.label);
        }
    }

    private static MapMarkers read(RegistryFriendlyByteBuf b) {
        int n = b.readVarInt();
        List<Marker> list = new ArrayList<>(n);
        Kind[] kinds = Kind.values();
        for (int i = 0; i < n; i++) {
            int kind = b.readVarInt();
            list.add(new Marker(kinds[Math.min(kind, kinds.length - 1)], b.readUtf(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readInt(), b.readUtf()));
        }
        return new MapMarkers(List.copyOf(list));
    }
}
