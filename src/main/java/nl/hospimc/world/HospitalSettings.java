package nl.hospimc.world;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringUtil;
import nl.hospimc.HospiMC;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * House rules of one hospital: the Settings tab of the hospital menu. Everyone who works there can read them, only the
 * Hoofdgeneesheer changes them. Only what differs from the default is saved, so every switch must be off by default.
 */
public final class HospitalSettings {
    /** An on/off house rule. on and off say what it means, in a message to the whole hospital. */
    public enum Switch {
        HIT_COLLEAGUES("Hitting colleagues", "Colleagues can hit each other now. HR has left the building.", "Colleagues can't hit each other any more."),
        ARCHIVE_MANAGERS("Archiefkast", "The Archiefkast is now for managers and the Hoofdgeneesheer only.", "Everyone can use the Archiefkast again."),
        CALLS_MANAGERS("Taking calls", "Only managers and the Hoofdgeneesheer can take calls now.", "Everyone can take calls again."),
        INTRUDER_ALERT("Intruder alert", "Intruder alert is on: you get a message when an outsider walks in.", "Intruder alert is off."),
        RADIOLOGY_GLOW_ONLY("Visitor effects", "Your rooms no longer slow and weaken visitors. They still glow.", "Your rooms slow visitors (Waiting Room II) and weaken them (Radiology Dept. III) again."),
        VISITING_HOURS("Visiting hours", "It's visiting hours: guards leave outsiders alone, unless they get violent.", "Visiting hours are over: guards send outsiders away again."),
        NO_SPREEKUUR("Spreekuur", "No more Spreekuur: patients stay home.", "The Spreekuur is back. Open the doors in the Spreekuur tab, if you feel like it."),
        QUIET_STAFF("Staff noises", "Your staff works in silence now. No more humming.", "Your staff hums and mumbles again. Hrmm.");

        public final String displayName, on, off;

        Switch(String displayName, String on, String off) {
            this.displayName = displayName;
            this.on = on;
            this.off = off;
        }
    }

    /** As long as an anvil lets you type. */
    public static final int WELCOME_MAX = 50;
    private static final String WELCOME = "welcome";
    public static final int NAME_MAX = 32;
    private static final String RECEPTIONIST_NAME = "receptionist_name", RECEPTIONIST_LOOK = "receptionist_look";

    /** Hospital id → setting → value: a Switch name → "on", or "welcome", "receptionist_name" → the text, "receptionist_look" → a Look name. */
    private static final Codec<Map<UUID, Map<String, String>>> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.unboundedMap(Codec.STRING, Codec.STRING));
    public static final AttachmentType<Map<UUID, Map<String, String>>> DATA = AttachmentRegistry.create(
            HospiMC.id("hospital_settings"), b -> b.persistent(CODEC).initializer(Map::of));

    private static MinecraftServer server;

    private HospitalSettings() {}

    /** Makes sure the attachment type is registered. */
    public static void init() {}

    public static void setServer(MinecraftServer s) { server = s; }

    private static Map<UUID, Map<String, String>> all() {
        return server == null ? Map.of() : server.overworld().getAttachedOrElse(DATA, Map.of());
    }

    private static void put(UUID hospital, String key, String value) {
        Map<String, String> mine = new HashMap<>(all().getOrDefault(hospital, Map.of()));
        if (value == null) mine.remove(key);
        else mine.put(key, value);
        Map<UUID, Map<String, String>> m = new HashMap<>(all());
        if (mine.isEmpty()) m.remove(hospital);
        else m.put(hospital, Map.copyOf(mine));
        server.overworld().setAttached(DATA, Map.copyOf(m));
    }

    public static boolean on(UUID hospital, Switch s) {
        return hospital != null && all().getOrDefault(hospital, Map.of()).containsKey(s.name());
    }

    /** What visitors read when they walk in, or "" for nothing. */
    public static String welcome(UUID hospital) {
        return hospital == null ? "" : all().getOrDefault(hospital, Map.of()).getOrDefault(WELCOME, "");
    }

    /** Text as it will be saved: no color codes or control characters, and not too long. */
    public static String clean(String text) { return clean(text, WELCOME_MAX); }

    public static String clean(String text, int max) {
        String s = StringUtil.filterText(text == null ? "" : text).strip();
        return s.length() <= max ? s : s.substring(0, max).strip();
    }

    /** The receptionist's chosen name, or "" to let them use their own. */
    public static String receptionistName(UUID hospital) {
        return hospital == null ? "" : all().getOrDefault(hospital, Map.of()).getOrDefault(RECEPTIONIST_NAME, "");
    }

    /** The receptionist's chosen look, or null. */
    public static Receptionist.Look receptionistLook(UUID hospital) {
        return hospital == null ? null : Receptionist.Look.byName(all().getOrDefault(hospital, Map.of()).getOrDefault(RECEPTIONIST_LOOK, ""));
    }

    static void keepReceptionistLook(UUID hospital, Receptionist.Look look) { put(hospital, RECEPTIONIST_LOOK, look.name()); }

    /** Why p may not change the settings, or null if they may. */
    public static String blocker(ServerPlayer p, UUID hospital) {
        return Claims.ownerBlocker(p, hospital, "change the hospital settings");
    }

    /** Flips a switch and tells everyone who works there. Returns false (and says why) if p may not. */
    public static boolean flip(ServerPlayer p, UUID hospital, Switch s) {
        if (refused(p, hospital)) return false;
        boolean now = !on(hospital, s);
        put(hospital, s.name(), now ? "on" : null);
        if (s == Switch.QUIET_STAFF) StaffNoise.refresh();
        tellMembers(hospital, Component.literal("⚙ " + (now ? s.on : s.off)).withStyle(ChatFormatting.AQUA));
        return true;
    }

    /** Sets the welcome message; empty turns it off. */
    public static boolean setWelcome(ServerPlayer p, UUID hospital, String text) {
        if (refused(p, hospital)) return false;
        String s = clean(text);
        put(hospital, WELCOME, s.isEmpty() ? null : s);
        p.sendSystemMessage(Component.literal(s.isEmpty() ? "⚙ Visitors don't get a welcome message any more." : "⚙ Visitors now read: “" + s + "”").withStyle(ChatFormatting.AQUA));
        return true;
    }

    /** Names the receptionist; empty lets them use their own name again. */
    public static boolean setReceptionistName(ServerPlayer p, UUID hospital, String text) {
        if (refused(p, hospital)) return false;
        String s = clean(text, NAME_MAX);
        put(hospital, RECEPTIONIST_NAME, s.isEmpty() ? null : s);
        Receptionist.refresh(server, hospital);
        String now = Receptionist.nameNow(server, hospital);
        tellMembers(hospital, Component.literal("⚙ " + (now.isEmpty() ? "The receptionist uses their own name again." : "Say hello to " + now + " at the desk.")).withStyle(ChatFormatting.AQUA));
        return true;
    }

    public static boolean setReceptionistLook(ServerPlayer p, UUID hospital, Receptionist.Look look) {
        if (refused(p, hospital)) return false;
        put(hospital, RECEPTIONIST_LOOK, look.name());
        Receptionist.refresh(server, hospital);
        p.sendOverlayMessage(Component.literal("💁 New look: " + look.displayName).withStyle(ChatFormatting.AQUA));
        return true;
    }

    private static boolean refused(ServerPlayer p, UUID hospital) {
        String why = hospital == null || !Claims.exists(hospital) ? "That hospital is gone." : blocker(p, hospital);
        if (why != null) p.sendOverlayMessage(Component.literal(why).withStyle(ChatFormatting.RED));
        return why != null;
    }

    static void tellMembers(UUID hospital, Component msg) {
        for (ServerPlayer m : server.getPlayerList().getPlayers()) if (Claims.isMember(m, hospital)) m.sendSystemMessage(msg);
    }

    /** May this player use the hospital's Archiefkast? */
    public static boolean mayUseArchive(ServerPlayer p, UUID hospital) {
        return Claims.isMember(p, hospital) && (!on(hospital, Switch.ARCHIVE_MANAGERS) || Claims.manages(hospital, p.getUUID()));
    }

    /** Two colleagues whose hospital doesn't let them hurt each other. */
    public static boolean protectedColleagues(ServerPlayer a, ServerPlayer b) {
        return Claims.colleagues(a.getUUID(), b.getUUID()) && !on(Claims.hospitalOf(a), Switch.HIT_COLLEAGUES);
    }

    /** The hospital is gone for good. */
    static void forget(UUID hospital) {
        Map<UUID, Map<String, String>> m = new HashMap<>(all());
        if (m.remove(hospital) != null) server.overworld().setAttached(DATA, Map.copyOf(m));
    }
}
