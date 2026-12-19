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
    SPECIALIST_INTERNE("Specialist Interne Geneeskunde", 5, 4500, ChatFormatting.BLUE, () -> ModItems.RIZIV_NUMBER),
    SPECIALIST_HEELKUNDE("Specialist Heelkunde", 5, 4500, ChatFormatting.RED, () -> ModItems.RIZIV_NUMBER),
    HUISARTS("Huisarts", 5, 4500, ChatFormatting.DARK_GREEN, () -> ModItems.RIZIV_NUMBER);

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
    public boolean consumesKey() { return this != CO_ASSISTENT; }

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
            case ASO -> List.of(SPECIALIST_INTERNE, SPECIALIST_HEELKUNDE);
            case HAIO -> List.of(HUISARTS);
            // ANIOS is the "working doctor" side class: strong early, and can still apply for a training position later.
            case ANIOS -> List.of(ASO, HAIO);
            default -> List.of();
        };
    }

    /** Name of the player's base, which grows with the career. */
    public String baseName() {
        return switch (this) {
            case HAIO, HUISARTS -> "GP practice";
            case ASO, ANIOS -> "clinic";
            case SPECIALIST_INTERNE, SPECIALIST_HEELKUNDE -> "hospital";
            default -> "first-aid post";
        };
    }
}
