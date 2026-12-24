package nl.hospimc.world;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import nl.hospimc.HospiMC;
import nl.hospimc.career.Wallet;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The hospital kas: euros that belong to the hospital, saved by hospital id, so they stay when someone leaves or the
 * hospital changes hands. Everyone who works there can pay in; nobody can take euros out. Whoever may buy tiers, rooms,
 * room levels and guards spends the kas first and their own wallet for the rest.
 */
public final class Kas {
    private static final Codec<Map<UUID, Integer>> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.INT);
    public static final AttachmentType<Map<UUID, Integer>> DATA = AttachmentRegistry.create(
            HospiMC.id("hospital_kas"), b -> b.persistent(CODEC).initializer(Map::of));

    private static MinecraftServer server;

    private Kas() {}

    /** Makes sure the attachment type is registered. */
    public static void init() {}

    public static void setServer(MinecraftServer s) { server = s; }

    public static int balance(UUID hospital) {
        return server == null || hospital == null ? 0 : server.overworld().getAttachedOrElse(DATA, Map.of()).getOrDefault(hospital, 0);
    }

    private static void set(UUID hospital, int euros) {
        Map<UUID, Integer> m = new HashMap<>(server.overworld().getAttachedOrElse(DATA, Map.of()));
        if (euros <= 0) m.remove(hospital);
        else m.put(hospital, euros);
        server.overworld().setAttached(DATA, Map.copyOf(m));
    }

    /** Why p can't pay this in, or null. */
    public static String depositBlocker(ServerPlayer p, UUID hospital, int euros) {
        if (hospital == null || !Claims.isMember(p, hospital)) return "You don't work in this hospital.";
        if (euros <= 0) return "Your wallet is empty.";
        if (Wallet.balance(p) < euros) return "You only have " + Wallet.format(Wallet.balance(p)) + ".";
        if ((long) balance(hospital) + euros > Integer.MAX_VALUE) return "The kas is full. Go outside.";
        return null;
    }

    /** Moves euros from p's wallet to the kas for good, and tells everyone who works there. */
    public static boolean deposit(ServerPlayer p, UUID hospital, int euros) {
        String why = depositBlocker(p, hospital, euros);
        if (why != null) {
            p.sendOverlayMessage(Component.literal(why).withStyle(ChatFormatting.RED));
            return false;
        }
        if (!Wallet.spend(p, euros)) return false;
        set(hospital, balance(hospital) + euros);
        Advancements.grant(p, "kas");
        HospitalSettings.tellMembers(hospital, Component.literal("💶 " + p.getPlainTextName() + " put " + Wallet.format(euros) + " in the hospital kas (now "
                + Wallet.format(balance(hospital)) + ").").withStyle(ChatFormatting.GOLD));
        return true;
    }

    /** Euros the hospital earned as a whole. */
    static void earn(UUID hospital, int euros) { set(hospital, (int) Math.min(Integer.MAX_VALUE, (long) balance(hospital) + euros)); }

    /** What p can spend on a tier or a room: the kas plus their own wallet. */
    public static long available(ServerPlayer p, UUID hospital) { return (long) balance(hospital) + Wallet.balance(p); }

    /** Pays for a tier or a room: the kas first, p's wallet for the rest. Takes nothing if it isn't enough. */
    static boolean spend(ServerPlayer p, UUID hospital, int euros) {
        if (available(p, hospital) < euros) return false;
        int kas = Math.min(balance(hospital), euros);
        if (euros > kas && !Wallet.spend(p, euros - kas)) return false;
        if (kas > 0) set(hospital, balance(hospital) - kas);
        return true;
    }

    /** "you have €50, the kas €200", for a price that is too high. */
    static String shortText(ServerPlayer p, UUID hospital) {
        return "you have " + Wallet.format(Wallet.balance(p)) + ", the kas " + Wallet.format(balance(hospital));
    }

    /** Where the euros for this price come from, for the "are you sure?" pop-up. */
    public static String sourceText(ServerPlayer p, UUID hospital, int euros) {
        int kas = Math.min(balance(hospital), euros), own = euros - kas;
        String wallet = Wallet.format(own) + " from your own wallet (" + Wallet.format(Wallet.balance(p)) + ")";
        if (kas == 0) return wallet + ".";
        String from = Wallet.format(kas) + " from the hospital kas (" + Wallet.format(balance(hospital)) + ")";
        return own == 0 ? from + "." : from + " and " + wallet + ".";
    }

    /** The hospital is gone for good, and so is its money. */
    static void forget(UUID hospital) {
        if (balance(hospital) > 0) set(hospital, 0);
    }
}
