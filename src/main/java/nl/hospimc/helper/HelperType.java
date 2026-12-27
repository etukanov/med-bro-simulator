package nl.hospimc.helper;

import net.minecraft.ChatFormatting;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import nl.hospimc.registry.ModItems;
import nl.hospimc.world.Hospital;

import java.util.List;
import java.util.function.Supplier;

/** Who you can take along from the Spoedbord. All of them are clearly weaker than a real colleague. */
public enum HelperType {
    CO_ASSISTENT("Co-assistent", ChatFormatting.WHITE, 40, 40, 4, 6.5, Hospital.Tier.PRAKTIJK, () -> ModItems.PATIENT_FILE, () -> Items.WRITABLE_BOOK,
            List.of("Follows you and hits patients with a paper file.", "Sometimes faints when a patient dies nearby."),
            List.of("\"Is this going to be on the exam?\"", "\"I've been here since six. Nobody knows my name.\"",
                    "\"Can you sign my internship booklet? Now is fine.\"", "\"I hit it with the file. Is that evidence-based?\"")),
    VERPLEEGKUNDIGE("Verpleegkundige", ChatFormatting.AQUA, 90, 30, 4, 0, Hospital.Tier.PRAKTIJK, () -> ModItems.BANDAGE, () -> Items.GOLDEN_APPLE,
            List.of("Stays behind you and heals you and your colleagues:", "1 heart every 5 seconds. Doesn't fight."),
            List.of("\"What does this say? Is this a 7 or a duck?\"", "\"I can't read this. I'll just give you a Dafalgan.\"",
                    "\"Your handwriting is a bigger emergency than this call.\"", "\"Hold still. No, still.\"")),
    AMBULANCIER("Ambulancier", ChatFormatting.GOLD, 150, 80, 12, 4, Hospital.Tier.REGIONAAL, () -> ModItems.ORGAANKOELBOX, () -> Items.SHIELD,
            List.of("A tank: patients nearby go for them instead of you.", "Even the mini-boss, now and then."),
            List.of("\"Over here, sir! Yes, you, with the arrows!\"", "\"I'm double-parked, so let's make this quick.\"",
                    "\"I've had worse on a Saturday night in Leuven.\"", "\"Blue lights are on. That means MOVE.\"")),
    /** Not hired but supervised, next to a helper: see {@link Students}. */
    STAGIAIR("Stagiair", ChatFormatting.GREEN, 0, 40, 4, 0, Hospital.Tier.PRAKTIJK, () -> ModItems.TEXTBOOK, () -> Items.CHEST,
            List.of("A student who carries 18 extra stacks for you.", "Doesn't fight, and sometimes faints when a", "patient dies nearby: right-click to pick them up."),
            List.of("\"Is all of this blood supposed to be on the outside?\"", "\"I'm fine. I had breakfast. I'm fine.\"",
                    "\"My textbook had drawings. This is not a drawing.\"", "\"I carry bags. They said I would learn medicine.\""));

    public final String displayName;
    public final ChatFormatting color;
    public final int euros;
    final double health, armor, damage;
    /** The hospital needs to be at least this big. */
    public final Hospital.Tier minTier;
    final Supplier<Item> held;
    /** On the Spoedbord. A vanilla item, because the mod's items add their own text to the tooltip. */
    public final Supplier<Item> icon;
    public final List<String> description;
    final List<String> lines;

    HelperType(String displayName, ChatFormatting color, int euros, double health, double armor, double damage, Hospital.Tier minTier,
               Supplier<Item> held, Supplier<Item> icon, List<String> description, List<String> lines) {
        this.displayName = displayName;
        this.color = color;
        this.euros = euros;
        this.health = health;
        this.armor = armor;
        this.damage = damage;
        this.minTier = minTier;
        this.held = held;
        this.icon = icon;
        this.description = description;
        this.lines = lines;
    }

    /** Harder calls have tougher patients, so helpers bring better gear: +25% health and damage per triage colour, and three times as much on a Code Zwart. */
    static double scale(int triage) { return isZwart(triage) ? 3 : 1 + 0.25 * triage; }

    static boolean isZwart(int triage) { return triage == nl.hospimc.world.Calls.Triage.ZWART.ordinal(); }
}
