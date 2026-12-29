package nl.hospimc.hud;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import nl.hospimc.career.SubSpecialty;
import nl.hospimc.gear.Gear;
import nl.hospimc.registry.ModItems;
import nl.hospimc.world.ArmorSets;
import nl.hospimc.world.Calls;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Server side of the HUD panels: twice a second it works out what each player's HUD should show and sends it when it changed. */
public final class HudSync {
    private static final Map<UUID, HudState> LAST_SENT = new HashMap<>();
    private static final Map<UUID, HudState.Replaces> REPLACES = new HashMap<>();

    private HudSync() {}

    public static void init() {
        PayloadTypeRegistry.clientboundPlay().register(HudState.TYPE, HudState.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(HudState.Replaces.TYPE, HudState.Replaces.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(HudState.Replaces.TYPE, (payload, ctx) -> REPLACES.put(ctx.player().getUUID(), payload));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            LAST_SENT.remove(handler.player.getUUID());
            REPLACES.remove(handler.player.getUUID());
        });
    }

    public static void clear() {
        LAST_SENT.clear();
        REPLACES.clear();
    }

    /** True when p's own HUD shows the call tracker, so the call's boss bar isn't needed. */
    public static boolean replacesCallBar(ServerPlayer p) {
        HudState.Replaces r = REPLACES.get(p.getUUID());
        return r != null && r.callBar();
    }

    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % 10 != 3) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!ServerPlayNetworking.canSend(p, HudState.TYPE)) continue;
            HudState s = new HudState(perks(p), Calls.hudCall(p));
            if (s.equals(LAST_SENT.getOrDefault(p.getUUID(), HudState.EMPTY))) continue;
            LAST_SENT.put(p.getUUID(), s);
            ServerPlayNetworking.send(p, s);
        }
    }

    private static List<HudState.Perk> perks(ServerPlayer p) {
        List<HudState.Perk> out = new ArrayList<>();
        ArmorSets.Worn set = ArmorSets.worn(p);
        if (set != null) out.add(new HudState.Perk(id(set.icon()), set.name(), set.bonus(), 0xF0C24B));
        for (SubSpecialty s : SubSpecialty.active(p)) {
            TextColor c = TextColor.fromLegacyFormat(s.rank.color);
            out.add(new HudState.Perk(id(s.icon()), s.displayName, s.hudText(), c == null ? 0xFFFFFF : c.getValue()));
        }
        int kills = Gear.streak(p);
        if (kills > 0) out.add(new HudState.Perk(id(ModItems.TROUWRING_UIT_DE_BUIK), "Trouwring", "+" + Math.round(100 * Gear.STREAK_DAMAGE * kills) + "% damage", 0xF0C24B));
        return List.copyOf(out);
    }

    private static String id(Item item) { return BuiltInRegistries.ITEM.getKey(item).toString(); }
}
