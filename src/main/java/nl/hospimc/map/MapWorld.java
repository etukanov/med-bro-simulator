package nl.hospimc.map;

import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import nl.hospimc.HospiMC;

import java.util.UUID;

/**
 * Which world this is, sent once when a player joins. The client keeps the land it has explored per world, and a server's
 * address says too little: it can change, and a fresh world can start behind the same one.
 */
public record MapWorld(UUID id) implements CustomPacketPayload {
    public static final Type<MapWorld> TYPE = new Type<>(HospiMC.id("map_world"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MapWorld> CODEC =
            StreamCodec.of((b, m) -> UUIDUtil.STREAM_CODEC.encode(b, m.id), b -> new MapWorld(UUIDUtil.STREAM_CODEC.decode(b)));

    @Override
    public Type<MapWorld> type() { return TYPE; }
}
