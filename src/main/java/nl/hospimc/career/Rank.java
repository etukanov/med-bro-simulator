package nl.hospimc.career;

import net.minecraft.ChatFormatting;
import net.minecraft.world.item.Item;
import nl.hospimc.registry.ModItems;

import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * The career ladder (Belgian training path; class names stay Dutch).
 * Tier sets the stat bonus; xpRequired is lifetime XP studied at a Study Desk;
 * keyItem (if any) is consumed when you are promoted.
 */
public enum Rank {
    ASPIRANT("Geneeskunde-aspirant", 0, 0, ChatFormatting.GRAY, null),
    STUDENT("Geneeskunde student", 1, 100, ChatFormatting.WHITE, null),
    STAGIAIR("Stagiair", 2, 350, ChatFormatting.YELLOW, null),
    CO_ASSISTENT("Co-assistent", 3, 900, ChatFormatting.GOLD, () -> ModItems.WHITE_COAT),
    ASO("ASO", 4, 2000, ChatFormatting.AQUA, () -> ModItems.TRAINING_POSITION),
    HAIO("HAIO", 4, 2000, ChatFormatting.GREEN, () -> ModItems.TRAINING_POSITION),
    ANIOS("ANIOS", 4, 1500, ChatFormatting.LIGHT_PURPLE, null),
    // ---- Final classes (tier 5). The ids stay specialist_interne / specialist_heelkunde for old saves.
    /** Internist: sustain and life-steal, drains health and buffs. */
    SPECIALIST_INTERNE("Internist", 5, 4500, ChatFormatting.BLUE, () -> ModItems.RIZIV_NUMBER),
    /** Chirurg: melee DPS, big crits and stacking bleeding. */
    SPECIALIST_HEELKUNDE("Chirurg", 5, 4500, ChatFormatting.RED, () -> ModItems.RIZIV_NUMBER),
    /** Huisarts: versatile all-rounder, switches between melee and ranged. */
    HUISARTS("Huisarts", 5, 4500, ChatFormatting.DARK_GREEN, () -> ModItems.RIZIV_NUMBER),
    /** Anesthesist: frontline bruiser and crowd control, heavy hits slow and weaken. */
    SPECIALIST_ANESTHESIE("Anesthesist", 5, 4500, ChatFormatting.DARK_PURPLE, () -> ModItems.RIZIV_NUMBER),
    /** Radioloog: ranged DPS, sees enemies through walls, shots pierce through enemies. */
    SPECIALIST_RADIOLOGIE("Radioloog", 5, 4500, ChatFormatting.DARK_AQUA, () -> ModItems.RIZIV_NUMBER),

    // ---- Endgame (tier 6-8). Each one remembers its branch (see branch()), so your class instruments,
    // armor set and ultimates keep working. Perks stack: you keep the perks of every rank below you.
    // Tier 6: second sub-specialty slot and +5% ereloonsupplement.
    STAFLID_INTERNE("Staflid Interne", 6, 9000, ChatFormatting.BLUE, null),
    STAFLID_HEELKUNDE("Staflid Heelkunde", 6, 9000, ChatFormatting.RED, null),
    STAFLID_ANESTHESIE("Staflid Anesthesie", 6, 9000, ChatFormatting.DARK_PURPLE, null),
    STAFLID_RADIOLOGIE("Staflid Radiologie", 6, 9000, ChatFormatting.DARK_AQUA, null),
    PRAKTIJKHOUDER("Praktijkhouder", 6, 9000, ChatFormatting.DARK_GREEN, null),
    // Tier 7: a bonus for your whole hospital (Diensthoofd: +10% study XP; Kringvoorzitter: +10% euros on trade-ins).
    DIENSTHOOFD_INTERNE("Diensthoofd Interne", 7, 16000, ChatFormatting.DARK_BLUE, null),
    DIENSTHOOFD_HEELKUNDE("Diensthoofd Heelkunde", 7, 16000, ChatFormatting.DARK_RED, null),
    DIENSTHOOFD_ANESTHESIE("Diensthoofd Anesthesie", 7, 16000, ChatFormatting.DARK_PURPLE, null),
    DIENSTHOOFD_RADIOLOGIE("Diensthoofd Radiologie", 7, 16000, ChatFormatting.DARK_AQUA, null),
    KRINGVOORZITTER("Kringvoorzitter", 7, 16000, ChatFormatting.DARK_GREEN, null),
    // Tier 8: the same final rank for everyone ("Professor"); the variant only remembers your field.
    // You must own a De Boron (it is not handed in: a professor never parts with their copy).
    PROFESSOR_INTERNE("Professor", 8, 30000, ChatFormatting.GOLD, () -> ModItems.DE_BORON),
    PROFESSOR_HEELKUNDE("Professor", 8, 30000, ChatFormatting.GOLD, () -> ModItems.DE_BORON),
    PROFESSOR_HUISARTS("Professor", 8, 30000, ChatFormatting.GOLD, () -> ModItems.DE_BORON),
    PROFESSOR_ANESTHESIE("Professor", 8, 30000, ChatFormatting.GOLD, () -> ModItems.DE_BORON),
    PROFESSOR_RADIOLOGIE("Professor", 8, 30000, ChatFormatting.GOLD, () -> ModItems.DE_BORON);

    public final String displayName;
    public final int tier;
    public final int xpRequired;
    public final ChatFormatting color;
    private final Supplier<Item> keyItem;

    Rank(String displayName, int tier, int xpRequired, ChatFormatting color, Supplier<Item> keyItem) {
        this.displayName = displayName;
        this.tier = tier;
        this.xpRequired = xpRequired;
        this.color = color;
        this.keyItem = keyItem;
    }

    public Item keyItem() { return keyItem == null ? null : keyItem.get(); }

    /** The White Coat is a garment you keep wearing; the other key items are handed in when you pass. */
    public boolean consumesKey() { return this != CO_ASSISTENT && !isProfessor(); }

    /**
     * The class this rank counts as for instruments, armor sets and other class locks: an endgame rank
     * counts as the tier-5 class it grew out of (a Professor who came from Heelkunde still swings a Bone Saw).
     * Every rank up to tier 5 is its own branch.
     */
    public Rank branch() {
        return switch (this) {
            case STAFLID_INTERNE, DIENSTHOOFD_INTERNE, PROFESSOR_INTERNE -> SPECIALIST_INTERNE;
            case STAFLID_HEELKUNDE, DIENSTHOOFD_HEELKUNDE, PROFESSOR_HEELKUNDE -> SPECIALIST_HEELKUNDE;
            case PRAKTIJKHOUDER, KRINGVOORZITTER, PROFESSOR_HUISARTS -> HUISARTS;
            case STAFLID_ANESTHESIE, DIENSTHOOFD_ANESTHESIE, PROFESSOR_ANESTHESIE -> SPECIALIST_ANESTHESIE;
            case STAFLID_RADIOLOGIE, DIENSTHOOFD_RADIOLOGIE, PROFESSOR_RADIOLOGIE -> SPECIALIST_RADIOLOGIE;
            default -> this;
        };
    }

    /** True for the tier 6-8 ranks after Specialist / Huisarts. */
    public boolean isEndgame() { return tier >= 6; }

    public boolean isProfessor() { return tier >= 8; }

    /** True for the four specialist classes (Internist, Chirurg, Anesthesist, Radioloog) and their endgame ranks. */
    public boolean isSpecialist() {
        Rank b = branch();
        return b == SPECIALIST_INTERNE || b == SPECIALIST_HEELKUNDE || b == SPECIALIST_ANESTHESIE || b == SPECIALIST_RADIOLOGIE;
    }

    /** The tier-7 specialist rank (any Diensthoofd). */
    public boolean isDiensthoofd() { return tier == 7 && isSpecialist(); }

    /** The four specialist classes of tier 5, in display order. */
    public static List<Rank> specialists() {
        return List.of(SPECIALIST_HEELKUNDE, SPECIALIST_ANESTHESIE, SPECIALIST_INTERNE, SPECIALIST_RADIOLOGIE);
    }

    /** True for the huisarts line (HAIO, Huisarts and its endgame ranks). */
    public boolean isHuisartsLine() { return this == HAIO || branch() == HUISARTS; }

    /**
     * How many sub-specialty perks this rank may hold: one from Specialist / Huisarts, two from
     * Staflid / Praktijkhouder up. For the sub-specialty perk grid.
     */
    public int subSpecialtySlots() { return tier >= 6 ? 2 : tier == 5 ? 1 : 0; }

    /** Name shown in chat and on the HUD. Professors all show "Professor"; this adds their field. */
    public String fullName() {
        if (!isProfessor()) return displayName;
        return switch (branch()) {
            case SPECIALIST_INTERNE -> "Professor (Interne)";
            case SPECIALIST_HEELKUNDE -> "Professor (Heelkunde)";
            case SPECIALIST_ANESTHESIE -> "Professor (Anesthesie)";
            case SPECIALIST_RADIOLOGIE -> "Professor (Radiologie)";
            default -> "Professor (Huisartsgeneeskunde)";
        };
    }

    public String id() { return name().toLowerCase(Locale.ROOT); }

    public static Rank byId(String id) {
        for (Rank r : values()) if (r.id().equalsIgnoreCase(id)) return r;
        return null;
    }

    /** Ranks you can be promoted to from this one. */
    public List<Rank> next() {
        return switch (this) {
            case ASPIRANT -> List.of(STUDENT);
            case STUDENT -> List.of(STAGIAIR);
            case STAGIAIR -> List.of(CO_ASSISTENT);
            case CO_ASSISTENT -> List.of(ASO, HAIO, ANIOS);
            case ASO -> specialists();
            case HAIO -> List.of(HUISARTS);
            // ANIOS is the "working doctor" side class: strong early, and can still apply for a training position later.
            case ANIOS -> List.of(ASO, HAIO);
            case SPECIALIST_INTERNE -> List.of(STAFLID_INTERNE);
            case SPECIALIST_HEELKUNDE -> List.of(STAFLID_HEELKUNDE);
            case HUISARTS -> List.of(PRAKTIJKHOUDER);
            case SPECIALIST_ANESTHESIE -> List.of(STAFLID_ANESTHESIE);
            case SPECIALIST_RADIOLOGIE -> List.of(STAFLID_RADIOLOGIE);
            case STAFLID_ANESTHESIE -> List.of(DIENSTHOOFD_ANESTHESIE);
            case STAFLID_RADIOLOGIE -> List.of(DIENSTHOOFD_RADIOLOGIE);
            case DIENSTHOOFD_ANESTHESIE -> List.of(PROFESSOR_ANESTHESIE);
            case DIENSTHOOFD_RADIOLOGIE -> List.of(PROFESSOR_RADIOLOGIE);
            case STAFLID_INTERNE -> List.of(DIENSTHOOFD_INTERNE);
            case STAFLID_HEELKUNDE -> List.of(DIENSTHOOFD_HEELKUNDE);
            case PRAKTIJKHOUDER -> List.of(KRINGVOORZITTER);
            case DIENSTHOOFD_INTERNE -> List.of(PROFESSOR_INTERNE);
            case DIENSTHOOFD_HEELKUNDE -> List.of(PROFESSOR_HEELKUNDE);
            case KRINGVOORZITTER -> List.of(PROFESSOR_HUISARTS);
            default -> List.of();
        };
    }

    /** Name of the player's base, which grows with the career. */
    public String baseName() {
        return switch (branch()) {
            case HAIO, HUISARTS -> "GP practice";
            case ASO, ANIOS -> "clinic";
            case SPECIALIST_INTERNE, SPECIALIST_HEELKUNDE, SPECIALIST_ANESTHESIE, SPECIALIST_RADIOLOGIE -> "hospital";
            default -> "first-aid post";
        };
    }
}
