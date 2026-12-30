package nl.hospimc.world;

import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import nl.hospimc.HospiMC;
import nl.hospimc.career.Career;
import nl.hospimc.career.Phd;
import nl.hospimc.career.Rank;
import nl.hospimc.career.SubSpecialty;
import nl.hospimc.career.Wallet;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The mod's tab in the vanilla advancements screen. The advancements themselves (texts, icons, tree) are written by
 * tools/advancements.py; this class hands them out. What a player <i>is</i> (rank, hospital, wallet) is checked every
 * two seconds, so nobody misses one they reached while offline; what they <i>do</i> is granted where it happens.
 */
public final class Advancements {
    private static final int RICH = 10_000;

    /** The mini-bosses of the normal calls, by name, and their part of "all_bosses". */
    private static final Map<String, String> BOSSES = bosses(
            "The Hypochondriac", "hypochondriac", "Drunk Student at the ER", "drunk_student",
            "The Chief Resident", "chief_resident", "The Patient's Angry Mother", "angry_mother",
            "Head Nurse Godelieve", "godelieve", "Big Pharma Rep", "pharma_rep",
            "The Medical Director", "medical_director", "Professor Boulpaep", "boulpaep", "Professor Boron", "boron",
            "Skelet van de anatomieles", "anatomy_skeleton", "The Decompression Chamber", "decompression_chamber", "The Big Pharma CEO", "pharma_ceo",
            "The CEO of the Private Clinic", "clinic_ceo", "The Head of the Burns Unit", "burns_unit", "The Head Nurse of the Closed Ward", "closed_ward",
            "Het Feestvarken", "feestvarken", "Bomma Germaine", "bomma_germaine");

    private static Map<String, String> bosses(String... namesAndParts) {
        Map<String, String> m = new java.util.HashMap<>();
        for (int i = 0; i < namesAndParts.length; i += 2) m.put(namesAndParts[i], namesAndParts[i + 1]);
        return m;
    }

    private Advancements() {}

    public static void init() { ServerPlayerEvents.JOIN.register(p -> grant(p, "root")); }

    public static void grant(ServerPlayer p, String id) { grant(p, id, "done"); }

    /** Does nothing if they have it already, or if a datapack removed the advancement. */
    static void grant(ServerPlayer p, String id, String part) {
        AdvancementHolder a = p.level().getServer().getAdvancements().get(HospiMC.id(id));
        if (a != null) p.getAdvancements().award(a, part);
    }

    /** Admin: a career reset starts the tab over too. What still holds (their hospital) comes back by itself. */
    public static void reset(ServerPlayer p) {
        for (AdvancementHolder a : p.level().getServer().getAdvancements().getAllAdvancements()) {
            if (!a.id().getNamespace().equals(HospiMC.MOD_ID)) continue;
            AdvancementProgress progress = p.getAdvancements().getOrStartProgress(a);
            for (String part : List.copyOf(toList(progress.getCompletedCriteria()))) p.getAdvancements().revoke(a, part);
        }
        grant(p, "root");
    }

    private static List<String> toList(Iterable<String> parts) {
        List<String> l = new java.util.ArrayList<>();
        parts.forEach(l::add);
        return l;
    }

    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % 40 != 17) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            career(p);
            hospital(p);
        }
    }

    private static void career(ServerPlayer p) {
        Rank rank = Career.rank(p);
        String[] tiers = {null, "student", "stagiair", "co_assistent", "tier_4", "tier_5", "tier_6", "tier_7", "professor"};
        for (int t = 1; t <= Math.min(rank.tier, tiers.length - 1); t++) grant(p, tiers[t]);
        int perks = SubSpecialty.chosen(p, rank.branch()).size();
        if (perks >= 1) grant(p, "sub_specialty");
        if (perks >= 2) grant(p, "fellowship");
        if (Phd.isEnrolled(p) || Phd.isDoctor(p)) grant(p, "phd_started");
        if (Phd.isDoctor(p)) grant(p, "phd_done");
        if (Wallet.balance(p) >= RICH) grant(p, "rich");
        if (ArmorSets.wearsOwnClassSet(p)) grant(p, "class_set");
    }

    private static void hospital(ServerPlayer p) {
        UUID h = Claims.hospitalOf(p);
        if (h == null || !Claims.exists(h)) return;
        grant(p, "hired");
        if (Claims.ownsHospital(p.getUUID())) grant(p, "own_praktijk");
        String[] tiers = {null, "kliniek", "regionaal", "netwerk", "uz"};
        for (int t = 1; t <= Hospital.tier(h).ordinal(); t++) grant(p, tiers[t]);
        int best = 0;
        for (Rooms.Room r : Rooms.of(h)) best = Math.max(best, Rooms.level(h, r));
        if (best >= 2) grant(p, "room_2");
        if (best >= 3) grant(p, "room_3");
    }

    /** A call's mini-boss went down with p in the zone. */
    static void bossDown(ServerPlayer p, String boss) {
        grant(p, "first_boss");
        if (boss.equals(Kerstwacht.BOSS)) grant(p, "kerstman");
        String part = BOSSES.get(boss);
        if (part == null) return;   // De Kerstman, or a Code Zwart boss: those count when you get home
        grant(p, "all_bosses", part);
        if (part.equals("angry_mother") || part.equals("boulpaep")) grant(p, part);
    }

    /** p came home from a call they really went to, together with this many colleagues (themselves included). */
    static void callDone(ServerPlayer p, Calls.Offer call, int team) {
        grant(p, "first_call");
        if (team >= 3) grant(p, "team_call");
        switch (call.triage()) {
            case ORANJE -> grant(p, "oranje");
            case ROOD -> grant(p, "rood");
            case ZWART -> grant(p, "zwart");
            default -> { }
        }
        if (call.dungeon() != null) grant(p, switch (call.dungeon()) {
            case LONGZIEKTEN -> "bouwwerf";
            case INFECTIEZIEKTEN -> "ferry";
            case VERZEKERINGSGENEESKUNDE -> "mutualiteit";
            case GERIATRIE -> "parking";
            case STUDENTENGENEESKUNDE -> "uhasselt";
        });
        if (call.dungeon() != null) grant(p, "all_dungeons", call.dungeon().name().toLowerCase(java.util.Locale.ROOT));
    }
}
