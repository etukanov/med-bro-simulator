package nl.hospimc.world;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import nl.hospimc.career.Career;
import nl.hospimc.career.Rank;
import nl.hospimc.item.ResourceItem;
import nl.hospimc.registry.ModEffects;
import nl.hospimc.registry.ModItems;

import java.util.List;
import java.util.Set;

/** Set bonuses and class locks for the armor ladder. */
public final class ArmorSets {
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private ArmorSets() {}

    private static List<Item> surgeon() { return List.of(ModItems.SURGEON_LOUPES, ModItems.SURGEON_GOWN, ModItems.SURGEON_TROUSERS, ModItems.SURGEON_SHOES); }
    private static List<Item> consultant() { return List.of(ModItems.CONSULTANT_GLASSES, ModItems.CONSULTANT_JACKET, ModItems.CONSULTANT_TROUSERS, ModItems.CONSULTANT_SHOES); }
    private static List<Item> huisarts() { return List.of(ModItems.HUISARTS_CAP, ModItems.HUISARTS_CARDIGAN, ModItems.HUISARTS_CORDUROYS, ModItems.HUISARTS_BOOTS); }
    private static List<Item> anesthesia() { return List.of(ModItems.ANESTHESIA_CAP, ModItems.ANESTHESIA_TOP, ModItems.ANESTHESIA_TROUSERS, ModItems.ANESTHESIA_CROCS); }
    private static List<Item> radiology() { return List.of(ModItems.LEAD_GLASSES, ModItems.LEAD_APRON, ModItems.LEAD_SKIRT, ModItems.DARKROOM_SLIPPERS); }
    private static List<Item> scrubs() { return List.of(ModItems.SCRUB_CAP, ModItems.SCRUB_TOP, ModItems.SCRUB_PANTS, ModItems.SCRUB_SHOES); }

    private static List<Item> overuren() { return List.of(ModItems.SLAAPMASKER, ModItems.DIENSTFLEECE, ModItems.PYJAMABROEK, ModItems.ANTISLIPSOKKEN); }
    private static final Set<Rank> TIER_4_UP = java.util.Arrays.stream(Rank.values()).filter(r -> r.tier >= 4).collect(java.util.stream.Collectors.toUnmodifiableSet());

    /** Which ranks may wear an item; null = anyone. */
    private static Set<Rank> allowed(Item item) {
        if (overuren().contains(item)) return TIER_4_UP;
        if (surgeon().contains(item)) return Set.of(Rank.SPECIALIST_HEELKUNDE);
        if (consultant().contains(item)) return Set.of(Rank.SPECIALIST_INTERNE);
        if (huisarts().contains(item)) return Set.of(Rank.HUISARTS);
        if (anesthesia().contains(item)) return Set.of(Rank.SPECIALIST_ANESTHESIE);
        if (radiology().contains(item)) return Set.of(Rank.SPECIALIST_RADIOLOGIE);
        return null;
    }

    private static boolean wearsAll(ServerPlayer p, List<Item> set) {
        for (int i = 0; i < 4; i++) if (!p.getItemBySlot(SLOTS[i]).is(set.get(i))) return false;
        return true;
    }

    /** Huisarts set: no fall damage. */
    public static boolean noFallDamage(ServerPlayer p) { return wearsAll(p, huisarts()); }
    /** Surgeon set: melee hits make the target bleed. */
    public static boolean surgeonSet(ServerPlayer p) { return wearsAll(p, surgeon()); }
    /** Huisarts set: +3 damage when hitting from behind. */
    public static boolean huisartsSet(ServerPlayer p) { return wearsAll(p, huisarts()); }

    /** A full tier 5 set (other classes can't wear one). */
    static boolean wearsOwnClassSet(ServerPlayer p) {
        for (ClassSet s : ClassSet.values()) if (wearsAll(p, s.items.get())) return true;
        return false;
    }

    /** Overuren set: weapon abilities recharge 25% faster, like the Reinforced Coat. */
    public static boolean overurenSet(ServerPlayer p) { return wearsAll(p, overuren()); }

    /** Lead apron set: beams +1 damage. */
    public static boolean radioloogSet(ServerPlayer p) { return wearsAll(p, radiology()); }

    /**
     * The Overuren set (tier 4) and the tier 5 sets, with the extra max health and Resistance that keep them about equal in a duel. The Chirurg, Radioloog
     * and Huisarts got the most health because their armor and damage alone lost every fight against the two tanky sets.
     */
    private enum ClassSet {
        OVERUREN("overuren_set_health", 4, false, ArmorSets::overuren),
        SURGEON("surgeon_set_health", 12, false, ArmorSets::surgeon),
        CONSULTANT("consultant_set_health", 6, true, ArmorSets::consultant),
        ANESTHESIA("anesthesia_set_health", 8, true, ArmorSets::anesthesia),
        RADIOLOGY("radiology_set_health", 12, true, ArmorSets::radiology),
        HUISARTS("huisarts_set_health", 16, true, ArmorSets::huisarts);

        final net.minecraft.resources.Identifier id;
        final double health;
        final boolean resistance;
        final java.util.function.Supplier<List<Item>> items;

        ClassSet(String id, double health, boolean resistance, java.util.function.Supplier<List<Item>> items) {
            this.id = nl.hospimc.HospiMC.id(id);
            this.health = health;
            this.resistance = resistance;
            this.items = items;
        }
    }

    /** Full Surgeon set: 40% less knockback, as much as the Internist gets from the armor itself. Adds up with Orthopedie to 80%. */
    private static final double SURGEON_KNOCKBACK_RESISTANCE = 0.4;
    private static final net.minecraft.resources.Identifier SURGEON_KNOCKBACK = nl.hospimc.HospiMC.id("surgeon_set_knockback");

    private static void surgeonKnockback(ServerPlayer p) {
        var kb = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE);
        if (kb == null) return;
        if (!wearsAll(p, surgeon())) kb.removeModifier(SURGEON_KNOCKBACK);
        else if (!kb.hasModifier(SURGEON_KNOCKBACK)) kb.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(SURGEON_KNOCKBACK,
                SURGEON_KNOCKBACK_RESISTANCE, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
    }

    /**
     * Puts the health and Resistance of the worn set on, and takes the others off. The modifier is saved with the player:
     * otherwise you would log back in with your extra hearts empty.
     */
    private static void setStats(ServerPlayer p) {
        var hp = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
        for (ClassSet set : ClassSet.values()) {
            boolean worn = wearsAll(p, set.items.get());
            if (worn && set.resistance) buff(p, MobEffects.RESISTANCE, 0);
            if (hp == null) continue;
            var cur = hp.getModifier(set.id);
            if (worn && (cur == null || cur.amount() != set.health)) {
                hp.addOrReplacePermanentModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(set.id, set.health,
                        net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
            } else if (!worn && cur != null) {
                hp.removeModifier(set.id);
                if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
            }
        }
    }

    /** The Covid suit keeps every infection out. */
    public static boolean wearsCovidSuit(net.minecraft.world.entity.LivingEntity e) { return e.getItemBySlot(EquipmentSlot.CHEST).is(ModItems.COVID_SUIT); }

    /** Badge + White Coat + Hospital Clogs: +10% study XP. */
    public static boolean wearsCoatSet(ServerPlayer p) {
        return p.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.NAME_BADGE) && p.getItemBySlot(EquipmentSlot.CHEST).is(ModItems.WHITE_COAT)
                && p.getItemBySlot(EquipmentSlot.FEET).is(ModItems.HOSPITAL_CLOGS);
    }

    /** The full set a player wears, for the HUD. bonus is a few words; the item tooltip has the whole story. */
    public record Worn(Item icon, String name, String bonus) {}

    /** The full set p wears right now, or null. */
    public static Worn worn(ServerPlayer p) {
        if (wearsAll(p, surgeon())) return new Worn(ModItems.SURGEON_GOWN, "Surgeon set", "+6 ♥, heal on bleeders");
        if (wearsAll(p, consultant())) return new Worn(ModItems.CONSULTANT_JACKET, "Medicine consultant set", "+3 ♥, no poison/bleed");
        if (wearsAll(p, huisarts())) return new Worn(ModItems.HUISARTS_CARDIGAN, "Huisarts set", "+8 ♥, Strength I");
        if (wearsAll(p, anesthesia())) return new Worn(ModItems.ANESTHESIA_TOP, "Anesthesia set", "+4 ♥, no slow/weakness");
        if (wearsAll(p, radiology())) return new Worn(ModItems.LEAD_APRON, "Lead apron set", "+6 ♥, X-ray +1 damage");
        if (wearsAll(p, overuren())) return new Worn(ModItems.DIENSTFLEECE, "Overuren set", "+2 ♥, faster recharge");
        if (wearsAll(p, scrubs())) return new Worn(ModItems.SCRUB_TOP, "Scrubs set", "XP items fly to you");
        if (wearsCoatSet(p)) return new Worn(ModItems.WHITE_COAT, "White Coat set", "+10% study XP");
        return null;
    }

    public static void tick(MinecraftServer s) {
        int t = s.getTickCount();
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            if (p.isSpectator()) continue;
            if (t % 10 == 0) enforceLocks(p);
            if (t % 5 == 0 && wearsAll(p, scrubs())) magnet(p);
            if (t % 40 != 0) continue;
            if (Career.countItem(p, ModItems.STUDENT_PASS) > 0) buff(p, MobEffects.SPEED, 0);
            if (wearsAll(p, surgeon())) {
                buff(p, MobEffects.STRENGTH, 0);
                buff(p, MobEffects.HASTE, 1);
            }
            setStats(p);
            surgeonKnockback(p);
            if (wearsAll(p, consultant())) {
                p.removeEffect(MobEffects.POISON);
                p.removeEffect(ModEffects.BLEEDING);
                p.removeEffect(ModEffects.INFECTION);
            }
            if (wearsCovidSuit(p)) p.removeEffect(ModEffects.INFECTION);
            if (wearsAll(p, huisarts())) {
                buff(p, MobEffects.SPEED, 1);
                buff(p, MobEffects.STRENGTH, 0);
                buff(p, MobEffects.JUMP_BOOST, 0);
            }
            if (wearsAll(p, anesthesia())) {
                p.removeEffect(MobEffects.SLOWNESS);
                p.removeEffect(MobEffects.WEAKNESS);
            }
            if (wearsAll(p, radiology())) {
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 300, 0, true, false, true));
                buff(p, MobEffects.SPEED, 0);
            }
        }
    }

    private static void buff(ServerPlayer p, net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> e, int amp) {
        p.addEffect(new MobEffectInstance(e, 60, amp, true, false, true));
    }

    private static void enforceLocks(ServerPlayer p) {
        Rank r = Career.rank(p);
        for (EquipmentSlot slot : SLOTS) {
            ItemStack worn = p.getItemBySlot(slot);
            if (worn.isEmpty()) continue;
            Set<Rank> ok = allowed(worn.getItem());
            if (ok == null || ok.contains(r) || ok.contains(r.branch())) continue;
            p.setItemSlot(slot, ItemStack.EMPTY);
            String name = worn.getHoverName().getString();   // giving it back empties the stack
            Career.give(p, worn);
            p.sendOverlayMessage(Component.literal("You're not qualified to wear the " + name + ".").withStyle(ChatFormatting.RED));
        }
    }

    private static void magnet(ServerPlayer p) {
        Vec3 me = p.position().add(0, 0.5, 0);
        for (ItemEntity e : p.level().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(6),
                ie -> ie.getItem().getItem() instanceof ResourceItem)) {
            Vec3 dir = me.subtract(e.position());
            e.setDeltaMovement(dir.normalize().scale(0.35));
        }
    }
}
