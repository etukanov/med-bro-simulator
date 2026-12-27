package nl.hospimc;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

/** Server settings, stored in config/hospimc.json. Edit and restart the server to apply. */
public class Config {
    /** How often structures hold a supply crate, times the normal chance. 0 turns them off, 2 doubles them. */
    public double structureCrateMultiplier = 1;

    /** How many crates an operator's /medbro admin drop scatters. */
    public int supplyDropCount = 3;
    /** Crates land between these distances (in blocks) from world spawn. */
    public int supplyDropMinRadius = 150;
    public int supplyDropMaxRadius = 1200;
    /** Coordinates in the announcement are rounded to this many blocks, so players must search. */
    public int supplyDropAnnounceFuzz = 40;

    /** Base claim radius of a hospital reception desk; grows by claimRadiusPerTier for each career tier. */
    public int claimBaseRadius = 12;
    public int claimRadiusPerTier = 4;
    /** An annex (Bouwvergunning, UZ only) reaches this many blocks around its permit: 32 = 65×65. */
    public int annexRadius = 32;
    /** How many annexes one hospital can have. 0 turns them off. */
    public int annexMax = 8;
    /** If true, other players cannot break, place or open things inside your base, and explosions and fire destroy no blocks there. */
    public boolean protectBases = true;

    /** If true, players in creative mode may use every instrument without the qualification (handy for admins). */
    public boolean creativeIgnoresQualification = false;
    /** If true, operators may break any hospital's reception desk; otherwise only its owner can. */
    public boolean operatorsCanBreakDesks = true;

    /** Turns player-vs-player damage on or off for the whole server. */
    public boolean pvpEnabled = true;
    /** Extra max health (in half hearts) per career tier. */
    public double healthPerTier = 2.0;
    /** Extra melee damage per career tier. */
    public double damagePerTier = 0.5;
    /**
     * The health and damage bonus above only grows up to this tier. Default 1: reaching a higher rank gives no
     * stat buffs, you get stronger through gear, armor sets and sub-specialties (Eldar, 2026-12-21).
     */
    public int rankStatMaxTier = 1;

    /** No longer used: instruments are crafted. Kept so old config files still load. */
    public int reissueCooldownMinutes = 10;

    /** Every in-game night, delirious patients attack occupied bases. */
    public boolean nightShiftEnabled = true;
    /** Chance (0-100) that a night is a wachtdienst for one random player. 0 turns it off. */
    public double wachtdienstChancePercent = 20;
    /** A new world's first nights never have a wachtdienst, so everyone can settle in. */
    public int wachtdienstFreeNights = 7;
    /** Seconds between chances for a villager near each player to fall ill. 0 turns patients off. */
    public int patientIntervalSeconds = 90;

    /** Chance (0-100) per in-game day that a hospital finds a Rampenplan (a siege of its own hospital) on its Spoedbord. 0 turns it off. */
    public double rampenplanChancePercent = 20;
    /** In-game days without a Rampenplan after a hospital has had one. */
    public int rampenplanRestDays = 3;

    /** Burnout: every call adds to a meter (0-100); from 45 up you get slower and hit softer. Set to false to turn it off. */
    public boolean burnoutEnabled = true;
    /** How much burnout one call adds. */
    public int burnoutPerCall = 25;
    /** How much burnout goes away per minute while you're not on a call or wachtdienst. Sleeping clears all of it. */
    public double burnoutRecoveryPerMinute = 4;

    /** No phantoms: the wachtdienst keeps people awake, so they would spawn far too often. */
    public boolean disablePhantoms = true;

    /** Real minutes of daylight (sunrise to sunset). Vanilla is 10; longer days leave time for a call. */
    public double dayLengthMinutes = 15;
    /** Real minutes of night (sunset to sunrise, including dusk and dawn). Vanilla is 10. */
    public double nightLengthMinutes = 10;

    /**
     * Vanilla potions are replaced by medication: brewing stands are closed, potions in loot become medication,
     * a potion you try to use is relabelled as medication, and witches throw medication. Set to false to allow potions.
     */
    public boolean disableVanillaPotions = true;

    /**
     * The Christmas event (Santa hats, a man stuck in a chimney): "auto" = from 24 December to 6 January by the server's calendar,
     * "on" = always, "off" = never.
     */
    public String kerstwacht = "auto";

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Config instance = new Config();

    public static Config get() { return instance; }

    public static void load() {
        Path path = FabricLoader.getInstance().getConfigDir().resolve("hospimc.json");
        try {
            if (Files.exists(path)) {
                try (Reader r = Files.newBufferedReader(path)) {
                    Config c = GSON.fromJson(r, Config.class);
                    if (c != null) instance = c;
                }
            }
            try (Writer w = Files.newBufferedWriter(path)) { GSON.toJson(instance, w); }
        } catch (Exception e) {
            HospiMC.LOGGER.error("Could not read or write {}, using defaults", path, e);
        }
    }
}
