package nl.hospimc.client.map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.world.entity.player.PlayerSkin;
import nl.hospimc.map.MapMarkers;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The other players on the map. Colleagues of your hospital always show, wherever they are in this dimension. With
 * player heads on, everybody else near you shows too, except when they sneak or are invisible, so you can still ambush someone.
 */
final class MapPlayers {
    static final int COLLEAGUE = 0xFF55FFFF, STRANGER = 0xFFFF5555;

    /** skin is null when heads are turned off: draw the plain dot. */
    record Entry(double x, double z, String name, PlayerSkin skin, boolean colleague) {
        MapMarkers.Marker marker(String dim) {
            return new MapMarkers.Marker(MapMarkers.Kind.COLLEAGUE, dim, (int) Math.floor(x), (int) Math.floor(z), 0, 0x55FFFF, name);
        }
    }

    private MapPlayers() {}

    static List<Entry> list(Minecraft mc, String dim) {
        List<Entry> out = new ArrayList<>();
        Map<String, AbstractClientPlayer> near = new HashMap<>();
        for (AbstractClientPlayer o : mc.level.players()) if (o != mc.player) near.put(o.getPlainTextName(), o);
        for (MapMarkers.Marker m : MapState.markers) {
            if (m.kind() != MapMarkers.Kind.COLLEAGUE || !m.dim().equals(dim)) continue;
            // the server sends positions once a second; when they're close, the client knows better
            AbstractClientPlayer o = near.remove(m.label());
            out.add(new Entry(o != null ? o.getX() : m.x() + 0.5, o != null ? o.getZ() : m.z() + 0.5, m.label(),
                    MapState.playerHeads ? skin(mc, o, m.label()) : null, true));
        }
        if (MapState.playerHeads) {
            for (AbstractClientPlayer o : near.values()) {
                if (o.isSpectator() || o.isInvisible() || o.isCrouching() || !o.isAlive()) continue;
                out.add(new Entry(o.getX(), o.getZ(), o.getPlainTextName(), o.getSkin(), false));
            }
        }
        return out;
    }

    private static PlayerSkin skin(Minecraft mc, AbstractClientPlayer near, String name) {
        if (near != null) return near.getSkin();
        PlayerInfo info = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(name);
        return info != null ? info.getSkin() : DefaultPlayerSkin.getDefaultSkin();
    }
}
