package nl.hospimc.item;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.component.Consumables;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/**
 * Medication: HospiMC's replacement for vanilla potions. Each one carries potion effects (as a POTION_CONTENTS
 * component), so it works exactly like a potion, but it's a pill box, an infusion or a puffer with a joke on it.
 * Taken ones are swallowed or drunk; thrown ones work like splash potions (the nasty ones, which witches throw).
 *
 * The first effect decides which medication a vanilla potion turns into (see {@link #forPotion}).
 */
public enum Medication {
    // ── Taken (pills, syrups, infusions) ──
    DAFALGAN("dafalgan", Kind.PILL, 0xE04848, "For headaches, back pain and heartbreak.",
            MobEffects.REGENERATION, 900, 0),
    PERFUSIE("perfusie", Kind.DRINK, 0xD8F0FF, "NaCl 0.9%. Physiological. Dissolves all your problems.",
            MobEffects.INSTANT_HEALTH, 1, 1),
    RILATINE("rilatine", Kind.PILL, 0xF0C030, "Exam-week essential. Do not share with your roommates.",
            MobEffects.SPEED, 3600, 1),
    TESTOSTERON("testosteron", Kind.PILL, 0x8040C0, "From a gym bro. Strictly \"medical\" use.",
            MobEffects.STRENGTH, 3600, 0),
    IMODIUM("imodium", Kind.PILL, 0x40A060, "Keeps everything inside. Including the flames.",
            MobEffects.FIRE_RESISTANCE, 3600, 0),
    VENTOLIN("ventolin", Kind.DRINK, 0x4080E0, "Two puffs and you breathe underwater.",
            MobEffects.WATER_BREATHING, 3600, 0),
    OOGDRUPPELS("oogdruppels", Kind.DRINK, 0x60D0D0, "For the night shift, when the hallway lights are broken again.",
            MobEffects.NIGHT_VISION, 3600, 0),
    PLACEBO("placebo", Kind.PILL, 0xF0F0F0, "Doesn't work. But you can't see that either.",
            MobEffects.INVISIBILITY, 3600, 0),
    CAFEINE("cafeine", Kind.PILL, 0x704020, "You bounce off the walls. Literally.",
            MobEffects.JUMP_BOOST, 3600, 1),
    VALIUM("valium", Kind.PILL, 0xA0C0F0, "Everything slows down a bit. Falling too.",
            MobEffects.SLOW_FALLING, 1800, 0),
    // ── Thrown (the nasty ones) ──
    XANAX("xanax", Kind.THROWN, 0x8090A0, "Calm down. CALM. DOWN.",
            MobEffects.SLOWNESS, 600, 1),
    STATINES("statines", Kind.THROWN, 0xC0A060, "Side effect: muscle pain. A lot of muscle pain.",
            MobEffects.WEAKNESS, 1200, 0),
    VERVALLEN_DAFALGAN("vervallen_dafalgan", Kind.THROWN, 0x608030, "Expired in 2019. Still works, just differently.",
            MobEffects.POISON, 600, 0),
    LAVEMENT("lavement", Kind.THROWN, 0x904020, "Urgent. Really urgent.",
            MobEffects.INSTANT_DAMAGE, 1, 0),
    // ── What vanilla potions without a match turn into ──
    HUISMIDDELTJE("huismiddeltje", Kind.DRINK, 0x80A040, "Grandma's recipe. Nobody knows what's in it.", null, 0, 0),
    BEDPAN("volle_bedpan", Kind.THROWN, 0xC0B040, "Contents unknown. Better not to ask.", null, 0, 0);

    public enum Kind { PILL, DRINK, THROWN }

    public final String id;
    public final Kind kind;
    public final int color;
    public final String joke;
    private final Holder<MobEffect> effect;
    private final int duration;
    private final int amplifier;
    private Item item;

    Medication(String id, Kind kind, int color, String joke, Holder<MobEffect> effect, int duration, int amplifier) {
        this.id = id;
        this.kind = kind;
        this.color = color;
        this.joke = joke;
        this.effect = effect;
        this.duration = duration;
        this.amplifier = amplifier;
    }

    public Item item() { return item; }

    public boolean thrown() { return kind == Kind.THROWN; }

    public PotionContents contents() {
        List<MobEffectInstance> fx = effect == null ? List.of() : List.of(new MobEffectInstance(effect, duration, amplifier));
        return new PotionContents(Optional.empty(), Optional.of(color), fx, Optional.empty());
    }

    public ItemStack stack(int count) { return new ItemStack(item, count); }

    /** Registers every medication item through ModItems' register function (so they land in the creative tab). */
    public static List<Item> registerAll(Registrar r) {
        List<Item> out = new ArrayList<>();
        for (Medication m : values()) {
            Item.Properties props = new Item.Properties()
                    .stacksTo(m.thrown() ? 8 : 16)
                    .rarity(m.effect == null ? Rarity.COMMON : Rarity.UNCOMMON)
                    .component(DataComponents.POTION_CONTENTS, m.contents());
            Function<Item.Properties, Item> factory;
            if (m.thrown()) {
                factory = p -> new ThrownMedicationItem(p, m.joke);
            } else {
                props.component(DataComponents.CONSUMABLE, (m.kind == Kind.PILL ? Consumables.defaultFood() : Consumables.defaultDrink())
                        .consumeSeconds(m.kind == Kind.PILL ? 0.8f : 1.6f).build());
                factory = p -> new MedicationItem(p, m.joke);
            }
            m.item = r.register(m.id, factory, props);
            out.add(m.item);
        }
        return out;
    }

    @FunctionalInterface
    public interface Registrar { Item register(String name, Function<Item.Properties, Item> factory, Item.Properties props); }

    public static Medication of(Item item) {
        for (Medication m : values()) if (m.item == item) return m;
        return null;
    }

    /** The medication a vanilla potion with these contents becomes: matched on its first effect. */
    public static Medication forPotion(PotionContents pc, boolean thrown) {
        Iterator<MobEffectInstance> it = pc.getAllEffects().iterator();
        if (it.hasNext()) {
            Holder<MobEffect> first = it.next().getEffect();
            for (Medication m : values()) if (m.effect != null && (m.effect == first || m.effect.unwrapKey().map(first::is).orElse(false))) return m;
        }
        return thrown ? BEDPAN : HUISMIDDELTJE;
    }
}
