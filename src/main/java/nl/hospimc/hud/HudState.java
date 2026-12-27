package nl.hospimc.hud;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import nl.hospimc.HospiMC;

import java.util.ArrayList;
import java.util.List;

/**
 * What the server tells a player's HUD: the passive perks that vanilla has no icon for (armor set bonus, sub-specialties)
 * and the call they are on, or could join. Potion effects are not in here, the client already knows those. Sent when something changed.
 *
 * @param call null when the player's hospital has no call they are on or can join
 */
public record HudState(List<Perk> perks, Call call) implements CustomPacketPayload {
    public static final Type<HudState> TYPE = new Type<>(HospiMC.id("hud_state"));
    public static final HudState EMPTY = new HudState(List.of(), null);

    /** A passive bonus. icon is an item id, color an RGB color for the name. */
    public record Perk(String icon, String name, String text, int color) {}

    /**
     * The running call.
     *
     * @param color      RGB color of the triage level
     * @param goal       kills needed when the objective is counted, else 0
     * @param dim        dimension id of the target; empty when there is nowhere to go
     * @param radius     within this many blocks of the target you have arrived
     * @param arrived    what to show instead of a distance once you're there
     * @param endsAt     game time at which the call times out, 0 when there is no limit right now
     * @param invoices   unfiled Ereloonnota's you carry, worth invoiceEuros
     * @param reports    Casusverslagen you carry
     * @param bonusEuros the extraction bonus waiting at home
     * @param team       empty when the player is on this call; otherwise it's a colleagues' call they can still join, and this says who is on it
     */
    public record Call(String title, int color, String objective, int done, int goal, String dim, int x, int z, int radius, String arrived,
                       long endsAt, int invoices, int invoiceEuros, int reports, int bonusEuros, String team) {
        /** True when only colleagues are on this call, and walking into the zone joins it. */
        public boolean joinable() { return !team.isEmpty(); }
    }

    /** Tells the server which boss bars this player's own HUD replaces, so it doesn't show the same thing twice. */
    public record Replaces(boolean callBar) implements CustomPacketPayload {
        public static final Type<Replaces> TYPE = new Type<>(HospiMC.id("hud_replaces"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Replaces> CODEC = StreamCodec.of(
                (b, r) -> b.writeBoolean(r.callBar), b -> new Replaces(b.readBoolean()));

        @Override
        public Type<Replaces> type() { return TYPE; }
    }

    @Override
    public Type<HudState> type() { return TYPE; }

    public static final StreamCodec<RegistryFriendlyByteBuf, HudState> CODEC = StreamCodec.of(HudState::write, HudState::read);

    private static void write(RegistryFriendlyByteBuf b, HudState s) {
        b.writeVarInt(s.perks.size());
        for (Perk p : s.perks) {
            b.writeUtf(p.icon);
            b.writeUtf(p.name);
            b.writeUtf(p.text);
            b.writeInt(p.color);
        }
        Call c = s.call;
        b.writeBoolean(c != null);
        if (c == null) return;
        b.writeUtf(c.title);
        b.writeInt(c.color);
        b.writeUtf(c.objective);
        b.writeVarInt(c.done);
        b.writeVarInt(c.goal);
        b.writeUtf(c.dim);
        b.writeInt(c.x);
        b.writeInt(c.z);
        b.writeVarInt(c.radius);
        b.writeUtf(c.arrived);
        b.writeLong(c.endsAt);
        b.writeVarInt(c.invoices);
        b.writeVarInt(c.invoiceEuros);
        b.writeVarInt(c.reports);
        b.writeVarInt(c.bonusEuros);
        b.writeUtf(c.team);
    }

    private static HudState read(RegistryFriendlyByteBuf b) {
        int n = b.readVarInt();
        List<Perk> perks = new ArrayList<>();
        for (int i = 0; i < n; i++) perks.add(new Perk(b.readUtf(), b.readUtf(), b.readUtf(), b.readInt()));
        Call c = !b.readBoolean() ? null : new Call(b.readUtf(), b.readInt(), b.readUtf(), b.readVarInt(), b.readVarInt(), b.readUtf(), b.readInt(), b.readInt(),
                b.readVarInt(), b.readUtf(), b.readLong(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readUtf());
        return new HudState(List.copyOf(perks), c);
    }
}
