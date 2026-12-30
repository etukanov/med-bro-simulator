package nl.hospimc.world;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Items;
import nl.hospimc.world.Calls.Boss;
import nl.hospimc.world.Calls.Modifier;
import nl.hospimc.world.Calls.Triage;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Oranje and Rood calls with a story of their own, and one for Groen and Geel: always the same colour, their own patients, twist and mini-boss, at a normal address.
 * The bosses are as tough as the others of their colour. Name, description and bonus are those of the {@link Modifier}.
 */
enum SpecialCall {
    ANATOMY_NIGHT(Modifier.ANATOMY_NIGHT, Triage.ORANJE, () -> List.of(EntityTypes.SKELETON, EntityTypes.SKELETON, EntityTypes.STRAY, EntityTypes.BOGGED),
            new Boss(() -> EntityTypes.WITHER_SKELETON, "Skelet van de anatomieles", "\"Who pulled my arm off THIS time?\"", 270, 10.5, 10, () -> Items.BONE, 1)),
    DIVING_CLUB(Modifier.DIVING_CLUB, Triage.ORANJE, () -> List.of(EntityTypes.DROWNED, EntityTypes.DROWNED, EntityTypes.ZOMBIE),
            new Boss(() -> EntityTypes.HUSK, "The Decompression Chamber", "\"Ascend slowly. Or don't. I'm not your mother.\"", 280, 10.5, 10, null, 1)),
    PHARMA_CONGRESS(Modifier.PHARMA_CONGRESS, Triage.ORANJE, () -> List.of(EntityTypes.PILLAGER, EntityTypes.PILLAGER, EntityTypes.VINDICATOR, EntityTypes.WITCH),
            new Boss(() -> EntityTypes.RAVAGER, "The Big Pharma CEO", "\"Our new drug cures nothing, but the side effects are amazing.\"", 270, 10.5, 10, null, 1)
                    .carrying(() -> Items.EXPERIENCE_BOTTLE, 5, 8).carrying(() -> Items.GOLD_INGOT, 3, 5).carrying(() -> Items.GOLDEN_APPLE, 1, 1)),
    PRIVATE_CLINIC(Modifier.PRIVATE_CLINIC, Triage.ROOD, () -> List.of(EntityTypes.VINDICATOR, EntityTypes.PILLAGER, EntityTypes.WITCH, EntityTypes.ZOMBIE_VILLAGER),
            new Boss(() -> EntityTypes.EVOKER, "The CEO of the Private Clinic", "\"Do you have a hospitalisation insurance? No? Then we're done here.\"", 455, 14, 14, () -> Items.EMERALD, 1)
                    .carrying(() -> Items.DIAMOND, 1, 3).carrying(() -> Items.GOLD_INGOT, 5, 8).carrying(() -> Items.GOLDEN_APPLE, 1, 1)),
    BURNS_UNIT(Modifier.BURNS_UNIT, Triage.ROOD, () -> List.of(EntityTypes.HUSK, EntityTypes.ZOMBIE, EntityTypes.MAGMA_CUBE, EntityTypes.WITHER_SKELETON),
            new Boss(() -> EntityTypes.WITHER_SKELETON, "The Head of the Burns Unit", "\"Second degree? I've seen worse. On myself.\"", 470, 14, 14, () -> Items.BLAZE_ROD, 1)
                    .carrying(() -> Items.BLAZE_ROD, 2, 4).carrying(() -> Items.GOLD_INGOT, 3, 5).carrying(() -> Items.MAGMA_CREAM, 2, 4)),
    CLOSED_WARD(Modifier.CLOSED_WARD, Triage.ROOD, () -> List.of(EntityTypes.ZOMBIE, EntityTypes.SKELETON, EntityTypes.STRAY, EntityTypes.CAVE_SPIDER),
            new Boss(() -> EntityTypes.HUSK, "The Head Nurse of the Closed Ward", "\"SHHHHH. Visiting hours are OVER.\"", 490, 14, 14, null, 1)),
    KROT(Modifier.KROT, Triage.ORANJE, () -> List.of(EntityTypes.ZOMBIE_VILLAGER, EntityTypes.SKELETON, EntityTypes.CAVE_SPIDER, EntityTypes.VINDICATOR),
            new Boss(() -> EntityTypes.HUSK, "Bomma Germaine", "\"I'm NOT going to the rusthuis. Not alive, and not now either.\"", 280, 10.5, 10, null, 1)
                    .carrying(() -> Items.IRON_INGOT, 4, 6).carrying(() -> Items.COOKIE, 8, 12)),
    /** The only one for beginners, and the only one in two colours. */
    SPRINGKASTEEL(Modifier.SPRINGKASTEEL, Map.of(
            Triage.GROEN, feestvarken(80, 3.5, 0, 0),
            Triage.GEEL, feestvarken(150, 7, 6, 1)), () -> List.of(EntityTypes.ZOMBIE, EntityTypes.HUSK));

    private static Boss feestvarken(double hp, double damage, double armor, int power) {
        return new Boss(() -> EntityTypes.HUSK, "Het Feestvarken", "\"It's MY party and I'll bite if I want to!\"", hp, damage, armor, null, power).carrying(() -> Items.CAKE, 1, 1);
    }

    /** Chance that an Oranje or Rood call on the board is one of these. */
    static final float CHANCE = 0.45f;
    /** The same for Groen and Geel, where there is only one to choose from. */
    static final float CHANCE_BASIC = 0.2f;
    private static final float BACK_ON_ITS_FEET = 0.25f, CATCH_FIRE = 0.4f;
    /** Seconds between two free samples, and between two patients who come and see who is making that noise. */
    private static final int SAMPLE_EVERY = 20, NOISE_EVERY = 8, LIGHTS_EVERY = 20, SHOES_EVERY = 12;
    private static final float TODDLERS = 0.6f;
    /** A skeleton only gets up once. */
    private static final String GOT_UP = "hospimc_got_up";
    private static final Map<String, Holder<MobEffect>> SIDE_EFFECTS = Map.of("a sudden urge to run", MobEffects.SPEED, "restless legs", MobEffects.JUMP_BOOST, "seeing in the dark", MobEffects.NIGHT_VISION,
            "heavy legs", MobEffects.SLOWNESS, "sweaty hands", MobEffects.MINING_FATIGUE, "the room is spinning", MobEffects.NAUSEA, "false confidence", MobEffects.STRENGTH);

    final Modifier modifier;
    /** The mini-boss for every colour this call comes in. */
    final Map<Triage, Boss> bosses;
    final Supplier<List<EntityType<? extends Mob>>> pool;

    SpecialCall(Modifier modifier, Triage triage, Supplier<List<EntityType<? extends Mob>>> pool, Boss boss) {
        this(modifier, Map.of(triage, boss), pool);
    }

    SpecialCall(Modifier modifier, Map<Triage, Boss> bosses, Supplier<List<EntityType<? extends Mob>>> pool) {
        this.modifier = modifier;
        this.bosses = bosses;
        this.pool = pool;
    }

    /** The special call this modifier belongs to, or null. */
    static SpecialCall of(Modifier modifier) {
        for (SpecialCall c : values()) if (c.modifier == modifier) return c;
        return null;
    }

    static Calls.Offer random(Triage triage, int bearing, RandomSource r) {
        List<SpecialCall> all = Arrays.stream(values()).filter(c -> c.bosses.containsKey(triage)).toList();
        return all.get(r.nextInt(all.size())).offer(triage, bearing);
    }

    /** triage: one of the colours in {@link #bosses}. */
    Calls.Offer offer(Triage triage, int bearing) { return new Calls.Offer(triage, modifier, bosses.get(triage), bearing); }

    /** What stands at the address, or null for most calls. */
    CallBuilding.Kind building() {
        return switch (this) {
            case KROT -> CallBuilding.Kind.KROT;
            case SPRINGKASTEEL -> CallBuilding.Kind.SPRINGKASTEEL;
            default -> null;
        };
    }

    // ── the twists ──

    /** Once a second, while there are still patients. building: null if there is none (or no room for it). Returns whom an extra patient goes for, or null. */
    ServerPlayer tick(List<ServerPlayer> inZone, long seconds, CallBuilding building) {
        switch (this) {
            case DIVING_CLUB -> {   // everything moves as if it is under water
                for (ServerPlayer p : inZone) {
                    p.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST, 60, 1, true, false));
                    p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 60, 0, true, false));
                }
            }
            case PHARMA_CONGRESS -> {
                if (seconds % SAMPLE_EVERY == 0) for (ServerPlayer p : inZone) {
                    List<String> names = List.copyOf(SIDE_EFFECTS.keySet());
                    String name = names.get(p.getRandom().nextInt(names.size()));
                    p.addEffect(new MobEffectInstance(SIDE_EFFECTS.get(name), 160, 0));
                    p.sendOverlayMessage(Component.literal("💊 Free sample! Side effects: " + name + ".").withStyle(ChatFormatting.LIGHT_PURPLE));
                    p.level().playSound(null, p.blockPosition(), SoundEvents.GENERIC_DRINK.value(), SoundSource.PLAYERS, 1f, 1.2f);
                }
            }
            case CLOSED_WARD -> {
                if (seconds % NOISE_EVERY == 0) for (ServerPlayer p : inZone) if (p.isSprinting()) {
                    p.sendOverlayMessage(Component.literal("🤫 No running in the corridor! Somebody heard you.").withStyle(ChatFormatting.DARK_AQUA));
                    return p;
                }
            }
            case KROT -> {
                if (seconds % LIGHTS_EVERY != 0) return null;
                ServerPlayer first = null;
                for (ServerPlayer p : inZone) if (building == null || building.isInside(p)) {
                    p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 80, 0, true, false));
                    p.sendOverlayMessage(Component.literal("👻 The lights go out. There are no lights. Somebody is behind you.").withStyle(ChatFormatting.DARK_AQUA));
                    p.level().playSound(null, p.blockPosition(), SoundEvents.WOODEN_DOOR_CLOSE, SoundSource.HOSTILE, 1.5f, 0.5f);
                    if (first == null) first = p;
                }
                return first;
            }
            case SPRINGKASTEEL -> {
                if (seconds % SHOES_EVERY == 0 && building != null) for (ServerPlayer p : inZone)
                    if (building.isInside(p) && !p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.FEET).isEmpty())
                        p.sendOverlayMessage(Component.literal("👟 A parent: \"SHOES OFF on the springkasteel!\"").withStyle(ChatFormatting.LIGHT_PURPLE));
            }
            default -> { }
        }
        return null;
    }

    /** A new patient, before it goes for somebody. */
    void prepare(Mob patient) {
        if (this == PRIVATE_CLINIC) patient.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 20 * 60 * 20, 2, false, false));   // insured
    }

    /** Whether this patient is a small one. */
    boolean isToddler(RandomSource r) { return this == SPRINGKASTEEL && r.nextFloat() < TODDLERS; }

    /** Who the mini-boss calls in at half health instead of the interns, and how; null for the others. */
    String helperName() { return this == KROT ? "Grandchild Waiting for the Inheritance" : this == SPRINGKASTEEL ? "Cousin on a Sugar High" : null; }

    String helperCall() { return this == KROT ? "\"CHILDREN! Somebody's at my silverware!\"" : "\"MAMAAA! They won't let me win!\""; }

    /** A patient or the boss hit p. */
    void hurt(ServerPlayer p) {
        if (this == BURNS_UNIT && p.getRandom().nextFloat() < CATCH_FIRE && !p.hasEffect(MobEffects.FIRE_RESISTANCE)) p.igniteForSeconds(3);
    }

    /** Whether this treated patient gets up again. */
    boolean getsUp(LivingEntity patient) { return this == ANATOMY_NIGHT && !patient.entityTags().contains(GOT_UP) && patient.getRandom().nextFloat() < BACK_ON_ITS_FEET; }

    static void gotUp(Mob patient) { patient.addTag(GOT_UP); }
}
