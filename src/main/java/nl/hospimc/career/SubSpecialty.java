package nl.hospimc.career;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import nl.hospimc.HospiMC;
import nl.hospimc.registry.ModItems;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Sub-specialty perks. When you reach Chirurg (Specialist Heelkunde), Internist (Specialist Interne Geneeskunde)
 * or Huisarts you claim ONE sub-specialty from that class's list, at your Study Desk; the endgame ranks of the same
 * branch (Staflid, Praktijkhouder and up) get a second slot (Rank.subSpecialtySlots). Choices are remembered per
 * branch: if you retrain to another tier-5 class you can claim one for that class too, and your old ones come back
 * if you ever switch back. Saved as branch id → comma-separated sub-specialty ids.
 */
public enum SubSpecialty {
    // ── Chirurg ──
    ALGEMENE_HEELKUNDE(Rank.SPECIALIST_HEELKUNDE, "Algemene heelkunde", "Als je alleen een scalpel hebt…",
            "+15% melee damage. Every problem is a surgical problem.", () -> ModItems.SCALPEL),
    NKO(Rank.SPECIALIST_HEELKUNDE, "NKO", "WAT ZEGT U? IK HOOR U NIET!",
            "Monsters within 20 blocks glow: you hear them coming (ironic, for an ear doctor).", () -> ModItems.STETHOSCOPE),
    OFTALMOLOGIE(Rank.SPECIALIST_HEELKUNDE, "Oftalmologie", "Leest u de onderste regel eens voor?",
            "Permanent night vision. Is it better like this… or like this?", () -> Items.SPYGLASS),
    ORTHOPEDIE(Rank.SPECIALIST_HEELKUNDE, "Orthopedie", "Hamer, beitel, klaar.",
            "Your hits knock back harder and you take 40% less knockback. Basically a carpenter.", () -> ModItems.BONE_SAW),
    // ── Internist ──
    CARDIOLOGIE(Rank.SPECIALIST_INTERNE, "Cardiologie", "Een hart van goud (en een reserve).",
            "+2 hearts of max health. You brought a spare.", () -> ModItems.DEFIBRILLATOR),
    GASTRO_ENTEROLOGIE(Rank.SPECIALIST_INTERNE, "Gastro-enterologie", "Scopie van boven of van onder?",
            "Every meal gives Regeneration II for 5 seconds, and you are immune to Hunger and Nausea. You have seen worse, from both ends.", () -> ModItems.PILL_STRIP),
    NEFROLOGIE(Rank.SPECIALIST_INTERNE, "Nefrologie", "Het filter van de dienst.",
            "Immune to Wither. Your kidneys filter it out (eGFR: excellent).", () -> ModItems.BLOOD_SAMPLE),
    PNEUMOLOGIE(Rank.SPECIALIST_INTERNE, "Pneumologie", "Diep inademen… en weer uit.",
            "Permanent water breathing. Spirometry: off the charts.", () -> ModItems.OXYGEN_TANK),
    // ── Anesthesist ──
    INTENSIEVE_ZORG(Rank.SPECIALIST_ANESTHESIE, "Intensieve zorg", "Alles onder controle. Behalve de monitor.",
            "Below 4 hearts you get Regeneration II for 5 seconds (once a minute). The alarms are just background music.", () -> ModItems.ICU_MONITOR),
    PIJNKLINIEK(Rank.SPECIALIST_ANESTHESIE, "Pijnkliniek", "Op een schaal van 1 tot 10?",
            "+3 armor. Pain is just a number, and you decide the number.", () -> ModItems.PILL_STRIP),
    KINDERANESTHESIE(Rank.SPECIALIST_ANESTHESIE, "Kinderanesthesie", "Tel maar tot tien… één… twee…",
            "Monsters within 5 blocks get sleepy (Slowness). Nobody makes it to three.", () -> ModItems.SYRINGE),
    LOCOREGIONALE_ANESTHESIE(Rank.SPECIALIST_ANESTHESIE, "Locoregionale anesthesie", "Niet bewegen. Oei. Nog een keer.",
            "+0.5 block melee reach. It's not the needle, it's how long the needle is.", () -> Items.END_ROD),
    // ── Radioloog ──
    INTERVENTIONELE_RADIOLOGIE(Rank.SPECIALIST_RADIOLOGIE, "Interventionele radiologie", "Even een klein prikje in de lies.",
            "+15% attack speed. In and out through the groin before they notice.", () -> ModItems.SUTURE_NEEDLE),
    NEURORADIOLOGIE(Rank.SPECIALIST_RADIOLOGIE, "Neuroradiologie", "Ik zie iets… maar het is waarschijnlijk niets.",
            "Other players within 24 blocks glow. Incidentaloma everywhere.", () -> ModItems.MRI_MAGNET),
    ECHOGRAFIE(Rank.SPECIALIST_RADIOLOGIE, "Echografie", "Even koud gelletje, sorry.",
            "Immune to Slowness and Mining Fatigue: with this much gel, everything slides.", () -> Items.SLIME_BALL),
    NUCLEAIRE_GENEESKUNDE(Rank.SPECIALIST_RADIOLOGIE, "Nucleaire geneeskunde", "Vandaag even geen baby's knuffelen.",
            "Whoever hits you up close glows and gets Slowness II for 3 seconds (every 6 seconds). Half-life: longer than theirs.", () -> Items.GLOWSTONE_DUST),
    // ── Huisarts ──
    SPORTGENEESKUNDE(Rank.HUISARTS, "Sportgeneeskunde", "Even rekken voor we beginnen.",
            "+15% movement speed. You actually do the exercises you prescribe.", () -> ModItems.HOSPITAL_CLOGS),
    TROPISCHE_GENEESKUNDE(Rank.HUISARTS, "Tropische geneeskunde", "Malariapil niet vergeten!",
            "Immune to Poison and permanent fire resistance. You've been to hotter places.", () -> Items.CACTUS),
    STAGEMEESTER(Rank.HUISARTS, "Stagemeester", "Doe jij het maar eens.",
            "+20% XP when studying. The stagiair does the work, you sign the logbook.", () -> Items.WRITABLE_BOOK),
    HUISBEZOEK(Rank.HUISARTS, "Huisbezoek", "De koffie staat al klaar, dokter.",
            "Heal half a heart every 8 seconds. Every patient offers you a coffee and a koekje.", () -> ModItems.COFFEE);

    public final Rank rank;
    public final String displayName;
    public final String motto;
    public final String effect;
    private final Supplier<Item> icon;

    SubSpecialty(Rank rank, String displayName, String motto, String effect, Supplier<Item> icon) {
        this.rank = rank;
        this.displayName = displayName;
        this.motto = motto;
        this.effect = effect;
        this.icon = icon;
    }

    public String id() { return name().toLowerCase(Locale.ROOT); }

    public Item icon() { return icon.get(); }

    /** The effect in a few words, for the buffs list on the HUD. */
    public String hudText() {
        return switch (this) {
            case ALGEMENE_HEELKUNDE -> "+15% melee damage";
            case NKO -> "Monsters nearby glow";
            case OFTALMOLOGIE -> "Night vision";
            case ORTHOPEDIE -> "More knockback, take less";
            case CARDIOLOGIE -> "+2 hearts";
            case GASTRO_ENTEROLOGIE -> "Meals heal, no hunger/nausea";
            case NEFROLOGIE -> "Immune to Wither";
            case PNEUMOLOGIE -> "Water breathing";
            case INTENSIEVE_ZORG -> "Heals below 4 hearts";
            case PIJNKLINIEK -> "+3 armor";
            case KINDERANESTHESIE -> "Slows monsters nearby";
            case LOCOREGIONALE_ANESTHESIE -> "+0.5 block reach";
            case INTERVENTIONELE_RADIOLOGIE -> "+15% attack speed";
            case NEURORADIOLOGIE -> "Players nearby glow";
            case ECHOGRAFIE -> "Immune to Slowness/Fatigue";
            case NUCLEAIRE_GENEESKUNDE -> "Attackers glow and slow down";
            case SPORTGENEESKUNDE -> "+15% speed";
            case TROPISCHE_GENEESKUNDE -> "No poison, no fire damage";
            case STAGEMEESTER -> "+20% study XP";
            case HUISBEZOEK -> "Slowly heals you";
        };
    }

    public static SubSpecialty byId(String id) {
        for (SubSpecialty s : values()) if (s.id().equalsIgnoreCase(id)) return s;
        return null;
    }

    /** The classes that get to pick a sub-specialty, in the order the menu shows them. */
    public static final List<Rank> CLASSES = List.of(Rank.SPECIALIST_HEELKUNDE, Rank.SPECIALIST_ANESTHESIE, Rank.SPECIALIST_INTERNE, Rank.SPECIALIST_RADIOLOGIE, Rank.HUISARTS);

    /** Short, everyday name of a class with sub-specialties. */
    public static String shortName(Rank r) {
        return switch (r) {
            case SPECIALIST_HEELKUNDE -> "Chirurg";
            case SPECIALIST_INTERNE -> "Internist";
            case SPECIALIST_ANESTHESIE -> "Anesthesist";
            case SPECIALIST_RADIOLOGIE -> "Radioloog";
            case HUISARTS -> "Huisarts";
            default -> r.displayName;
        };
    }

    public static List<SubSpecialty> of(Rank r) {
        List<SubSpecialty> out = new ArrayList<>();
        for (SubSpecialty s : values()) if (s.rank == r) out.add(s);
        return out;
    }

    // ── data: class id → sub-specialty id ──

    public static final AttachmentType<Map<String, String>> DATA = AttachmentRegistry.create(
            HospiMC.id("subspecialty"),
            b -> b.persistent(Codec.unboundedMap(Codec.STRING, Codec.STRING)).copyOnDeath().initializer(Map::of));

    /** Also makes sure the attachment type is registered. */
    public static void init() {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, taken, blocked) -> {
            if (blocked || taken <= 0 || !(victim instanceof ServerPlayer p) || !has(p, NUCLEAIRE_GENEESKUNDE)) return;
            // X-ray beams and other instant ranged hits also count as direct attacks, so check the distance as well.
            if (!(source.getEntity() instanceof LivingEntity atk) || atk == p || source.getDirectEntity() != atk
                    || atk.distanceToSqr(p) > RADIATION_RANGE * RADIATION_RANGE) return;
            int t = p.level().getServer().getTickCount();
            if (t < RADIATION_COOLDOWN.getOrDefault(p.getUUID(), 0)) return;
            RADIATION_COOLDOWN.put(p.getUUID(), t + 120);
            atk.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1), p);
            atk.addEffect(new MobEffectInstance(MobEffects.GLOWING, 60, 0), p);
        });
    }

    /** The sub-specialties the player claimed for a class (tier-5 branch), in the order they were claimed. */
    public static List<SubSpecialty> chosen(ServerPlayer p, Rank branch) {
        Map<String, String> m = p.getAttached(DATA);
        List<SubSpecialty> out = new ArrayList<>();
        if (m == null) return out;
        for (String id : m.getOrDefault(branch.id(), "").split(",")) {
            SubSpecialty s = byId(id.trim());
            if (s != null && !out.contains(s)) out.add(s);
        }
        return out;
    }

    /** The sub-specialties that work right now: those of the player's branch, up to their rank's number of slots. */
    public static List<SubSpecialty> active(ServerPlayer p) {
        Rank r = Career.rank(p);
        List<SubSpecialty> list = chosen(p, r.branch());
        int slots = r.subSpecialtySlots();
        return list.size() > slots ? list.subList(0, slots) : list;
    }

    public static boolean has(ServerPlayer p, SubSpecialty s) {
        return active(p).contains(s);
    }

    /** Why the player can't claim this sub-specialty, or null if they can. */
    public static String blocker(ServerPlayer p, SubSpecialty s) {
        Rank r = Career.rank(p);
        if (r.branch() != s.rank) return "Only for " + shortName(s.rank) + "s. You are " + r.displayName + ".";
        List<SubSpecialty> c = chosen(p, s.rank);
        if (c.contains(s)) return "You already have it.";
        int slots = r.subSpecialtySlots();
        if (c.size() >= slots) {
            return slots <= 1 ? "You already chose " + c.get(0).displayName + ". A second slot comes with your next rank (Staflid/Praktijkhouder)."
                    : "All " + slots + " slots are taken. No fellowship hopping.";
        }
        return null;
    }

    public static boolean claim(ServerPlayer p, SubSpecialty s) {
        String why = blocker(p, s);
        if (why != null) {
            p.sendOverlayMessage(Component.literal(why).withStyle(ChatFormatting.RED));
            return false;
        }
        Map<String, String> m = new HashMap<>(p.getAttachedOrElse(DATA, Map.of()));
        List<String> ids = new ArrayList<>();
        for (SubSpecialty c : chosen(p, s.rank)) ids.add(c.id());
        ids.add(s.id());
        m.put(s.rank.id(), String.join(",", ids));
        p.setAttached(DATA, m);
        apply(p);
        p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1f, 1.3f);
        p.level().sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX(), p.getY() + 1.2, p.getZ(), 20, 0.5, 0.5, 0.5, 0);
        p.level().getServer().getPlayerList().broadcastSystemMessage(
                Component.literal("🩺 ").append(p.getName().copy().withStyle(ChatFormatting.BOLD))
                        .append(Component.literal(" picked the sub-specialty ").withStyle(ChatFormatting.GRAY))
                        .append(Component.literal(s.displayName).withStyle(s.rank.color))
                        .append(Component.literal(". \"" + s.motto + "\"").withStyle(ChatFormatting.ITALIC, ChatFormatting.DARK_GRAY)), false);
        return true;
    }

    /** Admin: forget every sub-specialty the player claimed. */
    public static void reset(ServerPlayer p) {
        p.removeAttached(DATA);
        apply(p);
    }

    // ── effects ──

    private static final Identifier DAMAGE = HospiMC.id("sub_damage");
    private static final Identifier HEALTH = HospiMC.id("sub_health");
    private static final Identifier SPEED = HospiMC.id("sub_speed");
    private static final Identifier KNOCKBACK = HospiMC.id("sub_knockback");
    private static final Identifier KB_RESIST = HospiMC.id("sub_kb_resist");
    private static final Identifier ARMOR = HospiMC.id("sub_armor");
    private static final Identifier ATTACK_SPEED = HospiMC.id("sub_attack_speed");
    private static final Identifier REACH = HospiMC.id("sub_reach");
    /** "Up close" for Nucleaire geneeskunde, in blocks. */
    private static final double RADIATION_RANGE = 5;
    private static final Map<java.util.UUID, Integer> ICU_COOLDOWN = new HashMap<>();
    private static final Map<java.util.UUID, Integer> RADIATION_COOLDOWN = new HashMap<>();

    /** Server stopped: forget everything that belonged to that world. */
    public static void clear() {
        ICU_COOLDOWN.clear();
        RADIATION_COOLDOWN.clear();
    }

    /** Puts the attribute bonuses of the active sub-specialty on (and takes the others off). */
    public static void apply(ServerPlayer p) {
        List<SubSpecialty> s = active(p);
        attr(p, Attributes.ATTACK_DAMAGE, DAMAGE, s.contains(ALGEMENE_HEELKUNDE) ? 0.15 : 0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        attr(p, Attributes.MAX_HEALTH, HEALTH, s.contains(CARDIOLOGIE) ? 4 : 0, AttributeModifier.Operation.ADD_VALUE);
        attr(p, Attributes.MOVEMENT_SPEED, SPEED, s.contains(SPORTGENEESKUNDE) ? 0.15 : 0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        attr(p, Attributes.ATTACK_KNOCKBACK, KNOCKBACK, s.contains(ORTHOPEDIE) ? 1 : 0, AttributeModifier.Operation.ADD_VALUE);
        attr(p, Attributes.KNOCKBACK_RESISTANCE, KB_RESIST, s.contains(ORTHOPEDIE) ? 0.4 : 0, AttributeModifier.Operation.ADD_VALUE);
        attr(p, Attributes.ARMOR, ARMOR, s.contains(PIJNKLINIEK) ? 3 : 0, AttributeModifier.Operation.ADD_VALUE);
        attr(p, Attributes.ATTACK_SPEED, ATTACK_SPEED, s.contains(INTERVENTIONELE_RADIOLOGIE) ? 0.15 : 0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        attr(p, Attributes.ENTITY_INTERACTION_RANGE, REACH, s.contains(LOCOREGIONALE_ANESTHESIE) ? 0.5 : 0, AttributeModifier.Operation.ADD_VALUE);
        if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
    }

    private static void attr(ServerPlayer p, Holder<Attribute> a, Identifier id, double amount, AttributeModifier.Operation op) {
        AttributeInstance inst = p.getAttribute(a);
        if (inst == null) return;
        if (amount == 0) inst.removeModifier(id);
        else inst.addOrReplacePermanentModifier(new AttributeModifier(id, amount, op));
    }

    /** Finished eating or drinking something with food value (Gastro-enterologie heals from it). */
    public static void onMeal(ServerPlayer p) {
        if (has(p, GASTRO_ENTEROLOGIE)) p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1, true, true, true));
    }

    /** Extra study XP in percent (Stagemeester). */
    public static int studyBonus(ServerPlayer p) {
        return has(p, STAGEMEESTER) ? 20 : 0;
    }

    public static void tick(MinecraftServer server) {
        int t = server.getTickCount();
        if (t % 20 != 7) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.isSpectator() || !p.isAlive()) continue;
            if (t % 200 == 7) apply(p); // keeps the bonuses right after class switches, deaths and relogs
            for (SubSpecialty s : active(p)) switch (s) {
                case OFTALMOLOGIE -> buff(p, MobEffects.NIGHT_VISION, 400);
                case PNEUMOLOGIE -> buff(p, MobEffects.WATER_BREATHING, 100);
                case TROPISCHE_GENEESKUNDE -> {
                    buff(p, MobEffects.FIRE_RESISTANCE, 100);
                    p.removeEffect(MobEffects.POISON);
                }
                case GASTRO_ENTEROLOGIE -> {
                    p.removeEffect(MobEffects.HUNGER);
                    p.removeEffect(MobEffects.NAUSEA);
                }
                case NEFROLOGIE -> p.removeEffect(MobEffects.WITHER);
                case NKO -> {
                    if (t % 40 == 7) for (Monster m : p.level().getEntitiesOfClass(Monster.class, p.getBoundingBox().inflate(20)))
                        m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 60, 0, true, false));
                }
                case INTENSIEVE_ZORG -> {
                    if (p.getHealth() < 8f && t >= ICU_COOLDOWN.getOrDefault(p.getUUID(), 0)) {
                        p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1, true, true, true));
                        ICU_COOLDOWN.put(p.getUUID(), t + 1200);
                    }
                }
                case KINDERANESTHESIE -> {
                    if (t % 40 == 7) for (Monster m : p.level().getEntitiesOfClass(Monster.class, p.getBoundingBox().inflate(5)))
                        m.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, 0, true, true));
                }
                case NEURORADIOLOGIE -> {
                    if (t % 40 == 7) for (ServerPlayer o : p.level().getEntitiesOfClass(ServerPlayer.class, p.getBoundingBox().inflate(24), o -> o != p))
                        o.addEffect(new MobEffectInstance(MobEffects.GLOWING, 60, 0, true, false));
                }
                case ECHOGRAFIE -> {
                    p.removeEffect(MobEffects.SLOWNESS);
                    p.removeEffect(MobEffects.MINING_FATIGUE);
                }
                case HUISBEZOEK -> {
                    if (t % 160 == 7 && p.getHealth() < p.getMaxHealth()) p.heal(1f);
                }
                default -> { }
            }
        }
    }

    private static void buff(ServerPlayer p, Holder<MobEffect> e, int ticks) {
        p.addEffect(new MobEffectInstance(e, ticks, 0, true, false, true));
    }
}
