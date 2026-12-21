package nl.hospimc.world;

import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.Heightmap;
import nl.hospimc.HospiMC;
import nl.hospimc.career.Career;
import nl.hospimc.career.Wallet;
import nl.hospimc.registry.ModEffects;
import nl.hospimc.registry.ModItems;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Calls ("raids"): the extraction loop. The hospital is your guild base, every doctor is a hunter.
 *
 * <ol>
 *   <li>Take a call at the Spoedbord inside your own hospital. Each call has a triage colour (difficulty),
 *       a modifier ("Pediatric Ward Outbreak", "Strike Day", ...) and a mini-boss.</li>
 *   <li>Travel to the danger zone. Once you're there, patients pour in until you've treated enough of them;
 *       then the mini-boss shows up.</li>
 *   <li>Everything a call pays is physical loot: Ereloonnota's (unpaid invoices, worth euros), Casusverslagen
 *       (case reports, study them for XP), klevertjes and more. It drops where you kill things, so you have to
 *       carry it. If you die, it lies where you fell, for anyone to pick up.</li>
 *   <li>Bring it home. Ambulance chasers (and rival players: the server is told roughly where you are) try to
 *       take it off you on the way. Step into your own hospital's grounds to extract: your secretary files the
 *       invoices (euros straight into your wallet) and you get an extraction bonus.</li>
 * </ol>
 *
 * Calls live in memory: a server restart cancels running calls (the loot you carry stays in your inventory).
 */
public final class Calls {
    public static final String TAG = "hospimc_call";
    private static final String OF_TAG = "hospimc_callof_";
    public static final String BOSS_TAG = "hospimc_callboss";
    public static final String CHASER_TAG = "hospimc_chaser";
    public static final int ZONE_RADIUS = 40;
    private static final int FIGHT_TIME_LIMIT = 20 * 60 * 20;       // 20 minutes once the fight starts
    private static final int OFFLINE_LIMIT = 20 * 60 * 5;           // everybody gone for 5 minutes = call over
    private static final int OFFER_COUNT = 3;
    public static final int NOTA_EUROS = 15;

    // ───────────────────────────── triage, modifiers, bosses ─────────────────────────────

    /** Difficulty, as on an emergency department's triage board. */
    public enum Triage {
        GROEN("Groen", "Non-urgent", ChatFormatting.GREEN, BossEvent.BossBarColor.GREEN, 0, 150, 300, 8, 1.2, 1.2, 2, 2, 2, 1, 25, 10),
        GEEL("Geel", "Urgent", ChatFormatting.YELLOW, BossEvent.BossBarColor.YELLOW, 1, 250, 450, 12, 1.6, 1.5, 5, 3, 4, 2, 60, 25),
        ORANJE("Oranje", "Very urgent", ChatFormatting.GOLD, BossEvent.BossBarColor.RED, 3, 350, 600, 16, 2.4, 2.0, 8, 3, 7, 3, 120, 50),
        ROOD("Rood", "Life-threatening", ChatFormatting.RED, BossEvent.BossBarColor.PURPLE, 4, 500, 800, 20, 3.5, 2.6, 12, 4, 12, 5, 250, 100);

        public final String displayName, meaning;
        public final ChatFormatting color;
        public final BossEvent.BossBarColor bar;
        public final int minRankTier, minDist, maxDist, kills;
        public final double hpMult, dmgMult;
        /** Extra armor points on every call mob (a diamond chestplate is 8). */
        public final int armorBonus;
        public final int waveSize, bossNotas, bossReports, extractEuros, hospitalXp;

        Triage(String displayName, String meaning, ChatFormatting color, BossEvent.BossBarColor bar, int minRankTier, int minDist, int maxDist,
               int kills, double hpMult, double dmgMult, int armorBonus, int waveSize, int bossNotas, int bossReports, int extractEuros, int hospitalXp) {
            this.displayName = displayName;
            this.meaning = meaning;
            this.color = color;
            this.bar = bar;
            this.minRankTier = minRankTier;
            this.minDist = minDist;
            this.maxDist = maxDist;
            this.kills = kills;
            this.hpMult = hpMult;
            this.dmgMult = dmgMult;
            this.armorBonus = armorBonus;
            this.waveSize = waveSize;
            this.bossNotas = bossNotas;
            this.bossReports = bossReports;
            this.extractEuros = extractEuros;
            this.hospitalXp = hospitalXp;
        }

        public String label() { return "🚑 " + displayName.toUpperCase(java.util.Locale.ROOT) + " (" + meaning + ")"; }
    }

    /** What makes this particular call a bad day. rewardPct is added on top of every invoice and the extraction bonus. */
    public enum Modifier {
        NONE("Routine Call", "Nothing special. Which is suspicious.", 0),
        PEDIATRIC_OUTBREAK("Pediatric Ward Outbreak", "Every patient is a toddler on a sugar rush. They're fast and they bite.", 25),
        FLU_SEASON("Flu Season", "Patients cough on you: every hit can infect you. Bring a vaccine.", 25),
        STRIKE_DAY("Strike Day", "The nurses are on strike. You're weakened in the zone, but overtime pays double.", 50),
        FULL_MOON("Full Moon", "Every nurse knows it: full moon means twice the patients.", 40),
        POWER_OUTAGE("Power Outage", "The emergency generator is 'being looked at'. Darkness in the zone.", 30),
        EXAM_WEEK("Boron & Boulpaep Exam Week", "Patients drop textbooks. The mini-boss throws them.", 20),
        RIZIV_AUDIT("RIZIV Audit", "An inspector checks every invoice: worth more, but the mini-boss is extra tough.", 60),
        HYPOCHONDRIAC_CONVENTION("Hypochondriac Convention", "Swarms of patients with nothing wrong (and head lice). More of them, but weaker.", 20),
        LAWYERS_ON_SITE("Lawyers on Site", "Ambulance chasers everywhere on your way home. Great bonus, if you get there.", 75);

        public final String displayName, description;
        public final int rewardPct;

        Modifier(String displayName, String description, int rewardPct) {
            this.displayName = displayName;
            this.description = description;
            this.rewardPct = rewardPct;
        }
    }

    /** A call's mini-boss. power: 0 = none, 1 = summons interns at half health, 2 = throws de Boron, 3 = both. */
    public record Boss(Supplier<EntityType<? extends Mob>> type, String name, String quote, double hp, double damage, double armor,
                       Supplier<Item> held, int power) {}

    private static final Map<Triage, List<Boss>> BOSSES = Map.of(
            Triage.GROEN, List.of(
                    new Boss(() -> EntityTypes.ZOMBIE, "The Hypochondriac", "\"I googled my symptoms. It's definitely all of them.\"", 40, 3, 2, () -> Items.PAPER, 0),
                    new Boss(() -> EntityTypes.HUSK, "Drunk Student at the ER", "\"I'm fine. I'm FINE. Who are you?\"", 45, 3, 0, () -> Items.GLASS_BOTTLE, 0)),
            Triage.GEEL, List.of(
                    new Boss(() -> EntityTypes.VINDICATOR, "The Chief Resident", "\"You call that a discharge letter?\"", 90, 7, 6, () -> ModItems.CLIPBOARD, 1),
                    new Boss(() -> EntityTypes.ZOMBIE, "The Patient's Angry Mother", "\"I want to speak to the head of department.\"", 90, 6, 6, () -> Items.SHIELD, 1)),
            Triage.ORANJE, List.of(
                    new Boss(() -> EntityTypes.WITCH, "Head Nurse Godelieve", "\"Who left this IV pole in MY corridor?\"", 160, 9, 10, () -> ModItems.PILL_STRIP, 1),
                    new Boss(() -> EntityTypes.PILLAGER, "Big Pharma Rep", "\"Have you heard about our new statin? Free pens!\"", 150, 9, 10, () -> Items.CROSSBOW, 1)),
            Triage.ROOD, List.of(
                    new Boss(() -> EntityTypes.EVOKER, "The Medical Director", "\"We're cutting your budget. And your legs.\"", 260, 12, 14, () -> Items.TOTEM_OF_UNDYING, 1),
                    new Boss(() -> EntityTypes.WITHER_SKELETON, "Professor Boulpaep", "\"Chapter 37. Page 1,104. Know it by heart.\"", 280, 12, 14, () -> ModItems.DE_BORON, 3)));

    private static final Boss EXAM_WEEK_BOSS = new Boss(() -> EntityTypes.WITHER_SKELETON, "Professor Boron", "\"This will be on the exam.\"", 0, 0, 0, () -> ModItems.DE_BORON, 2);

    /** One call on the board. The exact zone is rolled when somebody takes it. */
    public record Offer(Triage triage, Modifier modifier, Boss boss, int bearing) {}

    public enum Stage { TRAVEL, FIGHT, BOSS, EXTRACT }

    /** A running call. One per hospital. */
    private static final class Active {
        final UUID hospital;
        final Offer offer;
        final BlockPos zone;
        final Set<UUID> party = new LinkedHashSet<>();
        final Set<UUID> extracted = new HashSet<>();
        final Map<UUID, ServerBossEvent> bars = new HashMap<>();
        Stage stage = Stage.TRAVEL;
        int kills;
        long fightStart;
        UUID boss;
        boolean bossEnraged;
        long offlineSince = -1;
        long nextChaser;
        ServerBossEvent bossBar;

        Active(UUID hospital, Offer offer, BlockPos zone) {
            this.hospital = hospital;
            this.offer = offer;
            this.zone = zone;
        }

        int killsNeeded() {
            return offer.modifier == Modifier.HYPOCHONDRIAC_CONVENTION ? offer.triage.kills * 3 / 2 : offer.triage.kills;
        }

        Boss bossSpec() {
            if (offer.modifier == Modifier.EXAM_WEEK && offer.boss.power < 2) {
                Boss b = offer.boss;
                return new Boss(b.type, b.name, b.quote, b.hp, b.damage, b.armor, b.held, b.power | 2);
            }
            return offer.boss;
        }
    }

    private static final Map<UUID, List<Offer>> OFFERS = new HashMap<>();
    private static final Map<UUID, Long> OFFER_DAY = new HashMap<>();
    private static final Map<UUID, Boolean> OFFER_ER = new HashMap<>();
    /** Without a Spoedarts (Emergency Department) you only get routine Groen and Geel calls. */
    public static final Triage MAX_BASIC = Triage.GEEL;
    private static final Map<UUID, Active> CALLS = new HashMap<>();
    private static MinecraftServer server;

    private Calls() {}

    public static void setServer(MinecraftServer s) { server = s; }

    public static void clear() {
        for (Active a : CALLS.values()) removeBars(a);
        CALLS.clear();
        OFFERS.clear();
        OFFER_DAY.clear();
        OFFER_ER.clear();
    }

    // ───────────────────────────── the board ─────────────────────────────

    /** The calls on the board for this hospital (a fresh set every Minecraft day, or when all are taken). */
    public static List<Offer> offers(UUID hospital) {
        long day = server == null ? 0 : server.overworld().getGameTime() / 24000L;
        boolean er = hasSpoedarts(hospital);
        List<Offer> list = OFFERS.get(hospital);
        if (list == null || list.isEmpty() || OFFER_DAY.getOrDefault(hospital, -1L) != day || OFFER_ER.getOrDefault(hospital, false) != er) {
            list = new ArrayList<>();
            RandomSource r = server.overworld().getRandom();
            int top = er ? topTriage(hospital) : Math.min(topTriage(hospital), MAX_BASIC.ordinal());
            for (int i = 0; i < OFFER_COUNT; i++) {
                // Mostly calls you can take; sometimes one tier above, as a "not yet" teaser.
                int t = Math.max(0, Math.min(Triage.values().length - 1, r.nextInt(top + 1) + (i == OFFER_COUNT - 1 && r.nextBoolean() ? 1 : 0)));
                if (!er) t = Math.min(t, MAX_BASIC.ordinal() + 1);   // the teaser shows what a Spoedarts would unlock
                Triage triage = Triage.values()[t];
                Modifier mod = !er || r.nextFloat() < 0.25f ? Modifier.NONE : Modifier.values()[1 + r.nextInt(Modifier.values().length - 1)];
                List<Boss> bosses = BOSSES.get(triage);
                list.add(new Offer(triage, mod, bosses.get(r.nextInt(bosses.size())), r.nextInt(8)));
            }
            OFFERS.put(hospital, list);
            OFFER_DAY.put(hospital, day);
            OFFER_ER.put(hospital, er);
        }
        return list;
    }

    public static void rerollOffers(UUID hospital) { OFFERS.remove(hospital); }

    /** The best triage any online member of this hospital may take. */
    private static int topTriage(UUID hospital) {
        int best = 0;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!Claims.isMember(p, hospital)) continue;
            for (Triage t : Triage.values()) if (Career.rank(p).tier >= t.minRankTier) best = Math.max(best, t.ordinal());
        }
        return best;
    }

    /** Calls with a modifier, or Oranje and Rood: they need a Spoedarts. */
    public static boolean isSpecialised(Offer o) {
        return o.modifier != Modifier.NONE || o.triage.ordinal() > MAX_BASIC.ordinal();
    }

    /** The Spoedarts comes with a working Emergency Department. */
    // TODO(room levels): once Rooms.level(owner, room) lands, the Spoedarts (and these calls) need Emergency level II,
    // and Oranje/Rood level III. Until then a working Emergency Department unlocks them.
    public static boolean hasSpoedarts(UUID hospital) {
        return hospital != null && Rooms.active(hospital, Rooms.Room.EMERGENCY);
    }

    /** True while p is on a call and not home yet. */
    public static boolean onCall(ServerPlayer p) {
        for (Active a : CALLS.values()) if (a.party.contains(p.getUUID()) && !a.extracted.contains(p.getUUID())) return true;
        return false;
    }

    public static boolean hasCall(UUID hospital) { return CALLS.containsKey(hospital); }

    /** Why p can't take this call right now, or null. */
    public static String takeBlocker(ServerPlayer p, Offer o) {
        UUID h = Claims.hospitalOf(p);
        if (h == null || Claims.coreOf(h) == null) return "You need a hospital first: place a Reception Desk.";
        if (!h.equals(Claims.ownerAt(p.level(), p.blockPosition()))) return "Calls are taken from a Spoedbord inside your own hospital.";
        if (!Claims.coreOf(h).dimension().equals(Level.OVERWORLD)) return "Ambulances only drive in the overworld.";
        if (CALLS.containsKey(h)) return "Your hospital is already on a call. Finish it (or /call abandon) first.";
        if (isSpecialised(o) && !hasSpoedarts(h)) return "Specialised call: only a Spoedarts hands these out. Build a working "
                + Rooms.Room.EMERGENCY.displayName + " first.";
        if (Career.rank(p).tier < o.triage.minRankTier) return "Too dangerous for a " + Career.rank(p).displayName + ". "
                + o.triage.displayName + " calls need a higher rank.";
        return null;
    }

    /** Takes a call: rolls the zone, signs up every hospital member within 16 blocks. */
    public static boolean take(ServerPlayer p, Offer o) {
        String why = takeBlocker(p, o);
        if (why != null) {
            p.sendOverlayMessage(Component.literal(why).withStyle(ChatFormatting.RED));
            return false;
        }
        UUID h = Claims.hospitalOf(p);
        ServerLevel level = server.overworld();
        BlockPos core = Claims.coreOf(h).pos();
        BlockPos zone = pickZone(level, core, o);
        if (zone == null) {
            p.sendOverlayMessage(Component.literal("Dispatch couldn't find the address (only ocean out there?). Try another call.").withStyle(ChatFormatting.RED));
            return false;
        }
        Active a = new Active(h, o, zone);
        a.party.add(p.getUUID());
        for (ServerPlayer m : level.getEntitiesOfClass(ServerPlayer.class, p.getBoundingBox().inflate(16), m -> Claims.isMember(m, h))) a.party.add(m.getUUID());
        CALLS.put(h, a);
        OFFERS.getOrDefault(h, new ArrayList<>()).remove(o);
        level.playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 1f, 0.8f);
        for (ServerPlayer m : partyOnline(a)) {
            m.sendSystemMessage(Component.literal("━━━ " + o.triage.label() + " ━━━").withStyle(o.triage.color, ChatFormatting.BOLD));
            m.sendSystemMessage(Component.literal("📟 " + o.modifier.displayName + ": " + o.modifier.description).withStyle(ChatFormatting.GRAY));
            m.sendSystemMessage(Component.literal("📍 Address: X " + zone.getX() + ", Z " + zone.getZ() + " (" + distanceText(m, zone) + "). Follow the smoke.")
                    .withStyle(ChatFormatting.AQUA));
            m.sendSystemMessage(Component.literal("Everything you earn out there is loot you must carry home. Die, and it's on the floor for whoever finds it.")
                    .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            title(m, Component.literal("🚑 " + o.triage.displayName.toUpperCase(java.util.Locale.ROOT) + " CALL").withStyle(o.triage.color),
                    Component.literal(o.modifier.displayName).withStyle(ChatFormatting.GRAY));
        }
        HospiMC.LOGGER.info("{} took a {} call ({}) at {}", p.getPlainTextName(), o.triage, o.modifier, zone);
        return true;
    }

    private static BlockPos pickZone(ServerLevel level, BlockPos core, Offer o) {
        RandomSource r = level.getRandom();
        for (int attempt = 0; attempt < 24; attempt++) {
            // First try the direction the board promised; if that's all ocean, any direction will do.
            double angle = (attempt < 10 ? o.bearing * 45 + r.nextInt(45) - 22 : r.nextInt(360)) * Math.PI / 180.0;
            int dist = o.triage.minDist + r.nextInt(Math.max(1, o.triage.maxDist - o.triage.minDist));
            int x = core.getX() + (int) Math.round(-Math.sin(angle) * dist);
            int z = core.getZ() + (int) Math.round(Math.cos(angle) * dist);
            if (Claims.ownerAt(level, new BlockPos(x, 0, z)) != null) continue;   // not in somebody's base
            level.getChunk(x >> 4, z >> 4);
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
            if (!level.getBlockState(top.below()).getFluidState().isEmpty() || top.getY() <= level.getMinY() + 1) continue;
            return top;
        }
        return null;
    }

    /** Gives up the call of p's hospital. */
    public static boolean abandon(ServerPlayer p) {
        UUID h = Claims.hospitalOf(p);
        Active a = h == null ? null : CALLS.get(h);
        if (a == null) return false;
        end(a, "📟 " + p.getPlainTextName() + " cancelled the call. Dispatch is not amused.", ChatFormatting.GRAY);
        return true;
    }

    // ───────────────────────────── events ─────────────────────────────

    public static void init() {
        CommandRegistrationCallback.EVENT.register((d, ctx, sel) -> registerCommand(d));

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (!(entity.level() instanceof ServerLevel level)) return;
            if (entity instanceof ServerPlayer p) { onPartyDeath(p); return; }
            UUID h = callOf(entity);
            if (h == null) return;
            Active a = CALLS.get(h);
            boolean byPlayer = source.getEntity() instanceof ServerPlayer;
            if (entity.entityTags().contains(BOSS_TAG)) {
                if (a != null && entity.getUUID().equals(a.boss)) onBossDeath(level, a, entity, byPlayer);
                return;
            }
            if (!byPlayer) return;
            if (entity.entityTags().contains(CHASER_TAG)) { chaserLoot(level, entity); return; }
            callMobLoot(level, entity, a == null ? Modifier.NONE : a.offer.modifier, (ServerPlayer) source.getEntity());
            if (a != null && a.stage == Stage.FIGHT) a.kills++;
        });

        // Flu season: the patients cough on you.
        ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, taken, blocked) -> {
            if (blocked || taken <= 0 || !(victim instanceof ServerPlayer p) || source.getEntity() == null) return;
            UUID h = callOf(source.getEntity());
            Active a = h == null ? null : CALLS.get(h);
            if (a != null && a.offer.modifier == Modifier.FLU_SEASON && p.getRandom().nextFloat() < 0.3f && !p.hasEffect(ModEffects.IMMUNITY))
                p.addEffect(new MobEffectInstance(ModEffects.INFECTION, 200, 0));
        });
    }

    private static UUID callOf(Entity e) {
        for (String t : e.entityTags()) if (t.startsWith(OF_TAG)) {
            try { return UUID.fromString(t.substring(OF_TAG.length())); } catch (IllegalArgumentException ex) { return null; }
        }
        return null;
    }

    private static void pop(ServerLevel level, Entity at, Item item, int count) {
        if (count > 0) Block.popResource(level, at.blockPosition(), new ItemStack(item, count));
    }

    private static void chance(ServerLevel level, Entity at, float chance, Item item, int min, int max) {
        RandomSource r = level.getRandom();
        if (r.nextFloat() < chance) pop(level, at, item, min + r.nextInt(max - min + 1));
    }

    /** A patient treated on a call: much better loot than a random mob in the wild. */
    private static void callMobLoot(ServerLevel level, LivingEntity e, Modifier mod, ServerPlayer killer) {
        float bonus = 1f + mod.rewardPct / 100f;
        float notaChance = 0.30f * bonus * (isHuisarts(killer) ? 1f + HUISBEZOEK_NOTA_PCT / 100f : 1f);
        chance(level, e, notaChance, ModItems.ERELOONNOTA, 1, notaChance > 1f ? 2 : 1);
        chance(level, e, 0.12f * bonus, ModItems.CASUSVERSLAG, 1, 1);
        chance(level, e, 0.35f, ModItems.KLEVERTJE, 1, 2);
        chance(level, e, 0.25f, ModItems.BANDAGE, 1, 2);
        chance(level, e, 0.10f, ModItems.ECTS, 1, 2);
        if (mod == Modifier.EXAM_WEEK) chance(level, e, 0.3f, ModItems.TEXTBOOK, 1, 1);
    }

    /** Ambulance chasers carry what they "found" on other doctors. */
    private static void chaserLoot(ServerLevel level, LivingEntity e) {
        chance(level, e, 0.5f, ModItems.ERELOONNOTA, 1, 2);
        chance(level, e, 0.15f, ModItems.CASUSVERSLAG, 1, 1);
    }

    private static void onBossDeath(ServerLevel level, Active a, LivingEntity boss, boolean byPlayer) {
        if (a.bossBar != null) a.bossBar.removeAllPlayers();
        a.bossBar = null;
        if (!byPlayer) {   // fell in lava, killed by a creeper...: still counts, but no tip
            level.getServer().getPlayerList().broadcastSystemMessage(Component.literal("💀 " + boss.getName().getString() + " met an unfortunate accident.").withStyle(ChatFormatting.GRAY), false);
        }
        Triage t = a.offer.triage;
        float bonus = 1f + a.offer.modifier.rewardPct / 100f;
        RandomSource r = level.getRandom();
        pop(level, boss, ModItems.ERELOONNOTA, Math.round(t.bossNotas * bonus));
        pop(level, boss, ModItems.CASUSVERSLAG, t.bossReports);
        pop(level, boss, ModItems.PATIENT_FILE, 1 + t.ordinal());
        if (t.ordinal() >= Triage.ORANJE.ordinal() && r.nextFloat() < 0.35f) pop(level, boss, ModItems.TRAINING_POSITION, 1);
        if (t == Triage.ROOD && r.nextFloat() < 0.20f) pop(level, boss, ModItems.RIZIV_NUMBER, 1);
        if (a.bossSpec().power >= 2) pop(level, boss, ModItems.DE_BORON, 2);
        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, boss.getX(), boss.getY() + 1, boss.getZ(), 40, 0.6, 1, 0.6, 0.3);

        a.stage = Stage.EXTRACT;
        a.nextChaser = level.getGameTime() + 20 * 25;
        for (ServerPlayer m : partyOnline(a)) {
            title(m, Component.literal("CALL CLEARED").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
                    Component.literal("Grab the loot and get home alive").withStyle(ChatFormatting.YELLOW));
            m.sendSystemMessage(Component.literal("✔ " + a.bossSpec().name + " is down. Pick up the loot and bring it to " + Hospital.name(a.hospital)
                    + ". Nothing counts until you're home.").withStyle(ChatFormatting.GREEN));
        }
        // Tell the whole server: rivals can come hunting.
        int fuzz = 64;
        int ax = Math.round(a.zone.getX() / (float) fuzz) * fuzz, az = Math.round(a.zone.getZ() / (float) fuzz) * fuzz;
        level.getServer().getPlayerList().broadcastSystemMessage(Component.literal("📡 Police scanner: a team from " + Hospital.name(a.hospital)
                + " just cleared a " + t.displayName + " call near X " + ax + ", Z " + az + " and is carrying the loot home...").withStyle(ChatFormatting.GOLD), false);
    }

    private static void onPartyDeath(ServerPlayer p) {
        for (Active a : List.copyOf(CALLS.values())) {
            if (!a.party.contains(p.getUUID()) || a.extracted.contains(p.getUUID())) continue;
            a.party.remove(p.getUUID());
            ServerBossEvent bar = a.bars.remove(p.getUUID());
            if (bar != null) bar.removeAllPlayers();
            p.sendSystemMessage(Component.literal("🚑 You were carried out on a stretcher. Whatever you carried is lying where you fell.").withStyle(ChatFormatting.RED));
            for (ServerPlayer m : partyOnline(a)) m.sendSystemMessage(Component.literal("☠ " + p.getPlainTextName() + " went down on the call! Their loot is up for grabs.").withStyle(ChatFormatting.RED));
            if (a.party.stream().noneMatch(id -> !a.extracted.contains(id))) {
                if (a.extracted.isEmpty()) end(a, "📟 Call failed: the whole team is in the ICU. The patients write a bad Google review.", ChatFormatting.RED);
                else end(a, null, null);
            }
        }
    }

    // ───────────────────────────── tick ─────────────────────────────

    public static void tick(MinecraftServer s) {
        if (CALLS.isEmpty() || s.getTickCount() % 20 != 0) return;
        ServerLevel level = s.overworld();
        for (Active a : List.copyOf(CALLS.values())) tickCall(level, a);
    }

    private static void tickCall(ServerLevel level, Active a) {
        long now = level.getGameTime();
        List<ServerPlayer> online = partyOnline(a);
        if (online.isEmpty()) {
            if (a.offlineSince < 0) a.offlineSince = now;
            else if (now - a.offlineSince > OFFLINE_LIMIT) end(a, null, null);
            return;
        }
        a.offlineSince = -1;

        // Hospital members who walk into the zone join the call.
        if (a.stage != Stage.EXTRACT) {
            for (ServerPlayer p : level.players()) {
                if (!a.party.contains(p.getUUID()) && Claims.isMember(p, a.hospital) && inZone(p, a)) {
                    a.party.add(p.getUUID());
                    p.sendSystemMessage(Component.literal("📟 You joined your hospital's call.").withStyle(ChatFormatting.AQUA));
                    online = partyOnline(a);
                }
            }
        }

        // Smoke signal over the address, so you can find it.
        if (a.stage != Stage.EXTRACT && level.isLoaded(a.zone)) {
            level.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, a.zone.getX() + 0.5, a.zone.getY() + 1, a.zone.getZ() + 0.5, 4, 0.3, 2, 0.3, 0.02);
        }

        List<ServerPlayer> inZone = online.stream().filter(p -> inZone(p, a)).toList();
        switch (a.stage) {
            case TRAVEL -> {
                if (!inZone.isEmpty()) {
                    a.stage = Stage.FIGHT;
                    a.fightStart = now;
                    for (ServerPlayer p : online) p.sendSystemMessage(Component.literal("🚨 You've arrived. Treat " + a.killsNeeded() + " patients!").withStyle(ChatFormatting.RED));
                }
            }
            case FIGHT -> {
                zoneEffects(a, inZone);
                if (a.kills >= a.killsNeeded()) spawnBoss(level, a, inZone.isEmpty() ? online.getFirst() : inZone.getFirst());
                else if (!inZone.isEmpty()) waves(level, a, inZone);
                if (now - a.fightStart > FIGHT_TIME_LIMIT) end(a, "📟 Call timed out. The patients went to the hospital across the street.", ChatFormatting.RED);
            }
            case BOSS -> {
                zoneEffects(a, inZone);
                tickBoss(level, a, online);
                if (now - a.fightStart > FIGHT_TIME_LIMIT) end(a, "📟 Call timed out. The mini-boss filed a complaint and left.", ChatFormatting.RED);
            }
            case EXTRACT -> {
                for (ServerPlayer p : online) {
                    if (a.extracted.contains(p.getUUID())) continue;
                    if (isHome(p, a.hospital)) extract(p, a);
                }
                chasers(level, a, online);
                if (a.party.stream().allMatch(a.extracted::contains)) end(a, null, null);
            }
        }
        if (CALLS.get(a.hospital) == a) updateBars(a);
    }

    private static boolean inZone(ServerPlayer p, Active a) {
        return p.level().dimension() == Level.OVERWORLD && !p.isSpectator()
                && p.distanceToSqr(a.zone.getX() + 0.5, a.zone.getY(), a.zone.getZ() + 0.5) < ZONE_RADIUS * ZONE_RADIUS;
    }

    public static boolean isHome(ServerPlayer p, UUID hospital) {
        return hospital != null && hospital.equals(Claims.ownerAt(p.level(), p.blockPosition()));
    }

    private static void zoneEffects(Active a, List<ServerPlayer> inZone) {
        for (ServerPlayer p : inZone) {
            switch (a.offer.modifier) {
                case STRIKE_DAY -> p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0, true, true));
                case POWER_OUTAGE -> p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0, true, false));
                default -> { }
            }
        }
    }

    private static List<EntityType<? extends Mob>> pool(Active a) {
        if (a.offer.modifier == Modifier.PEDIATRIC_OUTBREAK) return List.of(EntityTypes.ZOMBIE);
        List<EntityType<? extends Mob>> l = new ArrayList<>(List.of(EntityTypes.ZOMBIE, EntityTypes.ZOMBIE, EntityTypes.SKELETON, EntityTypes.HUSK));
        if (a.offer.modifier == Modifier.HYPOCHONDRIAC_CONVENTION) l.addAll(List.of(EntityTypes.SILVERFISH, EntityTypes.SILVERFISH));
        if (a.offer.triage.ordinal() >= 1) l.addAll(List.of(EntityTypes.SPIDER, EntityTypes.STRAY));
        if (a.offer.triage.ordinal() >= 2) l.addAll(List.of(EntityTypes.ZOMBIE_VILLAGER, EntityTypes.CAVE_SPIDER, EntityTypes.BOGGED));
        if (a.offer.triage.ordinal() >= 3) l.addAll(List.of(EntityTypes.VINDICATOR, EntityTypes.WITHER_SKELETON, EntityTypes.PILLAGER));
        return l;
    }

    private static void waves(ServerLevel level, Active a, List<ServerPlayer> inZone) {
        int every = a.offer.modifier == Modifier.FULL_MOON ? 3 : 6;
        if ((level.getGameTime() / 20) % every != 0) return;
        int cap = 5 + a.offer.triage.ordinal() * 2 + (a.offer.modifier == Modifier.FULL_MOON ? 4 : 0);
        int alive = level.getEntitiesOfClass(Mob.class, new net.minecraft.world.phys.AABB(a.zone).inflate(ZONE_RADIUS + 24),
                m -> m.isAlive() && m.entityTags().contains(OF_TAG + a.hospital)).size();
        if (alive >= cap) return;
        RandomSource r = level.getRandom();
        int n = Math.min(cap - alive, a.offer.triage.waveSize + (a.offer.modifier == Modifier.HYPOCHONDRIAC_CONVENTION ? 2 : 0));
        List<EntityType<? extends Mob>> pool = pool(a);
        for (int i = 0; i < n; i++) {
            ServerPlayer target = inZone.get(r.nextInt(inZone.size()));
            BlockPos pos = Spawning.surfaceNear(level, target.blockPosition(), 10, 20);
            if (pos == null) continue;
            Mob mob = pool.get(r.nextInt(pool.size())).create(level, EntitySpawnReason.EVENT);
            if (mob == null) continue;
            mob.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.EVENT, null);
            if (mob instanceof Zombie z) z.setBaby(a.offer.modifier == Modifier.PEDIATRIC_OUTBREAK);
            double hp = a.offer.triage.hpMult * (a.offer.modifier == Modifier.HYPOCHONDRIAC_CONVENTION ? 0.6 : 1.0);
            scale(mob, Attributes.MAX_HEALTH, hp);
            scale(mob, Attributes.ATTACK_DAMAGE, a.offer.triage.dmgMult);
            add(mob, Attributes.ARMOR, a.offer.triage.armorBonus);
            add(mob, Attributes.ARMOR_TOUGHNESS, a.offer.triage.armorBonus / 3.0);
            if (a.offer.triage.ordinal() >= 2) add(mob, Attributes.KNOCKBACK_RESISTANCE, 0.3);
            mob.setHealth(mob.getMaxHealth());
            level.addFreshEntity(mob);   // gets its hospital name here (ThemedMobs)
            mob.addTag(TAG);
            mob.addTag(OF_TAG + a.hospital);
            mob.setPersistenceRequired();
            mob.setTarget(target);
            xray(mob, a);
        }
        if (n > 0) for (ServerPlayer p : inZone) p.playSound(SoundEvents.NOTE_BLOCK_PLING.value(), 0.6f, 1.8f);
    }

    /** Radioloog perk: with a working Radiology department, call mobs and ambulance chasers show through walls. */
    private static void xray(Mob mob, Active a) {
        if (Rooms.active(a.hospital, Rooms.Room.RADIOLOGY)) mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, 20 * 60 * 5, 0, false, false));
    }

    private static void scale(Mob mob, Holder<Attribute> attr, double factor) {
        AttributeInstance a = mob.getAttribute(attr);
        if (a != null) a.setBaseValue(a.getBaseValue() * factor);
    }

    private static void add(Mob mob, Holder<Attribute> attr, double extra) {
        AttributeInstance a = mob.getAttribute(attr);
        if (a != null) a.setBaseValue(a.getBaseValue() + extra);
    }

    private static void set(Mob mob, Holder<Attribute> attr, double v) {
        AttributeInstance a = mob.getAttribute(attr);
        if (a != null) a.setBaseValue(v);
    }

    private static void spawnBoss(ServerLevel level, Active a, ServerPlayer near) {
        Boss spec = a.bossSpec();
        BlockPos pos = Spawning.surfaceNear(level, near.blockPosition(), 6, 12);
        if (pos == null) pos = near.blockPosition();
        double hp = spec.hp * (a.offer.modifier == Modifier.RIZIV_AUDIT ? 1.5 : 1.0) * (1 + 0.25 * Math.max(0, partyOnline(a).size() - 1));
        Mob boss = Spawning.spawn(level, spec.type.get(), pos, spec.name, hp, TAG);
        if (boss == null) return;
        if (boss instanceof Zombie z) z.setBaby(false);
        boss.addTag(BOSS_TAG);
        boss.addTag(OF_TAG + a.hospital);
        boss.setPersistenceRequired();
        boss.setCanPickUpLoot(false);
        set(boss, Attributes.ATTACK_DAMAGE, spec.damage);
        set(boss, Attributes.ARMOR, spec.armor);
        set(boss, Attributes.KNOCKBACK_RESISTANCE, 0.5);
        set(boss, Attributes.ARMOR_TOUGHNESS, 4 + 2 * a.offer.triage.ordinal());
        if (a.offer.triage.ordinal() >= 2) boss.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 20 * 60 * 30, 0, false, false));
        boss.setCustomName(Component.literal("☠ " + spec.name).withStyle(a.offer.triage.color, ChatFormatting.BOLD));
        if (spec.held != null) boss.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(spec.held.get()));
        boss.setDropChance(net.minecraft.world.entity.EquipmentSlot.MAINHAND, 0f);
        boss.addEffect(new MobEffectInstance(MobEffects.GLOWING, 20 * 60 * 30, 0, false, false));
        boss.setTarget(near);
        a.boss = boss.getUUID();
        a.stage = Stage.BOSS;
        a.bossBar = new ServerBossEvent(UUID.randomUUID(), Component.literal("☠ " + spec.name).withStyle(a.offer.triage.color),
                a.offer.triage.bar, BossEvent.BossBarOverlay.NOTCHED_10);
        level.playSound(null, pos, SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 4f, 1f);
        for (ServerPlayer p : partyOnline(a)) {
            title(p, Component.literal("☠ " + spec.name).withStyle(a.offer.triage.color, ChatFormatting.BOLD), Component.literal(spec.quote).withStyle(ChatFormatting.GRAY));
        }
    }

    private static void tickBoss(ServerLevel level, Active a, List<ServerPlayer> online) {
        Entity e = level.getEntity(a.boss);
        if (!(e instanceof Mob boss) || !boss.isAlive()) {
            // Unloaded or vanished without dying: respawn it next to the team.
            if (e == null && !online.isEmpty() && online.stream().anyMatch(p -> inZone(p, a))) {
                a.kills = a.killsNeeded();
                spawnBoss(level, a, online.stream().filter(p -> inZone(p, a)).findFirst().get());
            }
            return;
        }
        if (a.bossBar != null) {
            a.bossBar.setProgress(Math.max(0f, Math.min(1f, boss.getHealth() / boss.getMaxHealth())));
            for (ServerPlayer p : online) {
                boolean near = p.distanceToSqr(boss) < 64 * 64;
                if (near && !a.bossBar.getPlayers().contains(p)) a.bossBar.addPlayer(p);
                else if (!near && a.bossBar.getPlayers().contains(p)) a.bossBar.removePlayer(p);
            }
        }
        if (!(boss.getTarget() instanceof ServerPlayer)) {
            online.stream().filter(p -> !p.isSpectator() && !p.isCreative() && p.distanceToSqr(boss) < 32 * 32).findFirst().ifPresent(boss::setTarget);
        }
        Boss spec = a.bossSpec();
        // Power 1: calls in the interns at half health.
        if ((spec.power & 1) != 0 && !a.bossEnraged && boss.getHealth() < boss.getMaxHealth() / 2) {
            a.bossEnraged = true;
            boss.addEffect(new MobEffectInstance(MobEffects.SPEED, 20 * 60, 0));
            for (int i = 0; i < 2 + a.offer.triage.ordinal() / 2; i++) {
                BlockPos pos = Spawning.surfaceNear(level, boss.blockPosition(), 2, 5);
                if (pos == null) continue;
                Mob intern = Spawning.spawn(level, EntityTypes.ZOMBIE, pos, "Overworked Intern", 16 * a.offer.triage.hpMult, TAG);
                if (intern == null) continue;
                if (intern instanceof Zombie z) z.setBaby(false);
                intern.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(ModItems.WHITE_COAT));
                intern.addTag(OF_TAG + a.hospital);
                if (boss.getTarget() != null) intern.setTarget(boss.getTarget());
            }
            for (ServerPlayer p : online) if (p.distanceToSqr(boss) < 64 * 64)
                p.sendSystemMessage(Component.literal("☠ " + spec.name + ": \"INTERNS! Get over here!\"").withStyle(a.offer.triage.color));
        }
        // Power 2: throws de Boron every 3 seconds.
        if ((spec.power & 2) != 0 && level.getGameTime() / 20 % 3 == 0 && boss.getTarget() instanceof ServerPlayer t && boss.distanceToSqr(t) < 20 * 20 && boss.hasLineOfSight(t)) {
            Snowball book = new Snowball(level, boss, new ItemStack(ModItems.DE_BORON));
            book.addTag(nl.hospimc.item.DeBoronItem.TAG);
            double dx = t.getX() - boss.getX(), dz = t.getZ() - boss.getZ();
            double dy = t.getEyeY() - book.getY();
            book.shoot(dx, dy + Math.sqrt(dx * dx + dz * dz) * 0.15, dz, 1.3f, 4f);
            level.addFreshEntity(book);
            level.playSound(null, boss.blockPosition(), SoundEvents.SNOWBALL_THROW, SoundSource.HOSTILE, 1f, 0.5f);
        }
    }

    /** On the way home, ambulance chasers come for the loot. */
    private static void chasers(ServerLevel level, Active a, List<ServerPlayer> online) {
        long now = level.getGameTime();
        if (now < a.nextChaser) return;
        boolean lawyers = a.offer.modifier == Modifier.LAWYERS_ON_SITE;
        RandomSource r = level.getRandom();
        a.nextChaser = now + 20L * ((lawyers ? 25 : 45) + r.nextInt(20));
        String[] names = {"Ambulance Chaser", "Malpractice Lawyer", "Rival Hospital Intern", "Debt Collector", "Insurance Fraud Investigator"};
        for (ServerPlayer p : online) {
            if (a.extracted.contains(p.getUUID()) || isHome(p, a.hospital) || p.isCreative() || p.isSpectator() || p.level() != level) continue;
            int n = 1 + a.offer.triage.ordinal() / 2 + (lawyers ? 1 : 0);
            for (int i = 0; i < n; i++) {
                BlockPos pos = Spawning.surfaceNear(level, p.blockPosition(), 12, 20);
                if (pos == null) continue;
                EntityType<? extends Mob> type = a.offer.triage == Triage.ROOD && r.nextBoolean() ? EntityTypes.VINDICATOR : EntityTypes.PILLAGER;
                Mob m = Spawning.spawn(level, type, pos, names[r.nextInt(names.length)], 24 * a.offer.triage.hpMult, CHASER_TAG);
                if (m == null) continue;
                add(m, Attributes.ARMOR, a.offer.triage.armorBonus);
                m.addTag(TAG);
                m.addTag(OF_TAG + a.hospital);
                m.setTarget(p);
                xray(m, a);
            }
            p.sendOverlayMessage(Component.literal("⚖ Ambulance chasers smell your loot! Run home or fight.").withStyle(ChatFormatting.GOLD));
        }
    }

    /**
     * Huisbezoek bonus: the huisarts is used to house calls, and makes up for the smaller ereloonsupplement
     * (+15% against a specialist's +25%): +30% extraction bonus and +50% chance on Ereloonnota's from patients
     * they treat on a call.
     */
    public static final int HUISBEZOEK_EXTRACT_PCT = 30, HUISBEZOEK_NOTA_PCT = 50;

    // TODO(PR 4 endgame ranks): switch to the huisarts-line check (Praktijkhouder, Kringvoorzitter count too) once it is merged.
    public static boolean isHuisarts(ServerPlayer p) {
        return p != null && Career.rank(p) == nl.hospimc.career.Rank.HUISARTS;
    }

    /** Home safe: the loot counts now. */
    private static void extract(ServerPlayer p, Active a) {
        a.extracted.add(p.getUUID());
        int notas = cashNotas(p);
        int base = a.offer.triage.extractEuros * (100 + a.offer.modifier.rewardPct) / 100;
        boolean huisbezoek = isHuisarts(p);
        if (huisbezoek) base = base * (100 + HUISBEZOEK_EXTRACT_PCT) / 100;
        int extra = Wallet.supplement(p, base);
        Wallet.add(p, base + extra);
        Rooms.addHospitalXp(a.hospital, a.offer.triage.hospitalXp);
        boolean lab = Rooms.active(a.hospital, Rooms.Room.LAB);
        if (lab) Career.give(p, new ItemStack(ModItems.CASUSVERSLAG, 1 + a.offer.triage.ordinal() / 2));
        p.level().playSound(null, p.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1f, 1f);
        title(p, Component.literal("EXTRACTED").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
                Component.literal("+" + Wallet.format(base + extra) + " extraction bonus").withStyle(ChatFormatting.GOLD));
        p.sendSystemMessage(Component.literal("🏥 Home safe! Extraction bonus " + Wallet.format(base) + (extra > 0 ? " + " + Wallet.format(extra) + " ereloonsupplement" : "")
                + ", +" + a.offer.triage.hospitalXp + " hospital XP" + (notas > 0 ? ", and " + notas + " invoice" + (notas > 1 ? "s" : "") + " filed" : "")
                + ". Study your Casusverslagen at the Study Desk.").withStyle(ChatFormatting.GREEN));
        if (lab) p.sendSystemMessage(Component.literal("🧪 Klinisch bioloog: \"The lab results came back. Fascinating case!\" (+" + (1 + a.offer.triage.ordinal() / 2)
                + " Casusverslag)").withStyle(ChatFormatting.LIGHT_PURPLE));
        if (huisbezoek) p.sendSystemMessage(Component.literal("🏠 Huisbezoek bonus: +" + HUISBEZOEK_EXTRACT_PCT + "% included. House calls are what you do best.").withStyle(ChatFormatting.DARK_GREEN));
        ServerBossEvent bar = a.bars.remove(p.getUUID());
        if (bar != null) bar.removeAllPlayers();
    }

    /**
     * Turns every Ereloonnota in p's inventory into euros. Happens whenever you are inside your own hospital
     * (your secretary does the paperwork), whether or not it came from your own call. Returns how many were filed.
     */
    public static int cashNotas(ServerPlayer p) {
        int n = Career.countItem(p, ModItems.ERELOONNOTA);
        if (n <= 0) return 0;
        Career.removeItem(p, ModItems.ERELOONNOTA, n);
        int base = n * NOTA_EUROS;
        int extra = Wallet.supplement(p, base);
        Wallet.add(p, base + extra);
        p.sendSystemMessage(Component.literal("🧾 Your secretary filed " + n + " Ereloonnota" + (n > 1 ? "'s" : "") + ": +" + Wallet.format(base)
                + (extra > 0 ? " + " + Wallet.format(extra) + " ereloonsupplement" : "") + " (wallet: " + Wallet.format(Wallet.balance(p)) + ")").withStyle(ChatFormatting.GOLD));
        p.level().playSound(null, p.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8f, 1.4f);
        return n;
    }

    /** Every 2 seconds: anybody standing in their own hospital gets their invoices filed. */
    public static void tickHome(MinecraftServer s) {
        if (s.getTickCount() % 40 != 10) return;
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            if (p.isSpectator() || Career.countItem(p, ModItems.ERELOONNOTA) == 0) continue;
            UUID h = Claims.hospitalOf(p);
            if (isHome(p, h)) cashNotas(p);
        }
    }

    private static void end(Active a, String msg, ChatFormatting color) {
        CALLS.remove(a.hospital);
        removeBars(a);
        if (msg != null) for (ServerPlayer p : partyOnline(a)) p.sendSystemMessage(Component.literal(msg).withStyle(color));
        // Leftover patients go home; the boss storms off.
        ServerLevel level = server.overworld();
        for (Mob m : level.getEntitiesOfClass(Mob.class, new net.minecraft.world.phys.AABB(a.zone).inflate(ZONE_RADIUS + 64),
                m -> m.entityTags().contains(OF_TAG + a.hospital) && !m.entityTags().contains(CHASER_TAG))) m.discard();
    }

    private static void removeBars(Active a) {
        for (ServerBossEvent b : a.bars.values()) b.removeAllPlayers();
        a.bars.clear();
        if (a.bossBar != null) a.bossBar.removeAllPlayers();
        a.bossBar = null;
    }

    private static List<ServerPlayer> partyOnline(Active a) {
        List<ServerPlayer> l = new ArrayList<>();
        if (server == null) return l;
        for (UUID id : a.party) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null) l.add(p);
        }
        return l;
    }

    // ───────────────────────────── HUD ─────────────────────────────

    private static void updateBars(Active a) {
        for (ServerPlayer p : partyOnline(a)) {
            if (a.extracted.contains(p.getUUID())) continue;
            ServerBossEvent bar = a.bars.computeIfAbsent(p.getUUID(), id -> new ServerBossEvent(UUID.randomUUID(), Component.empty(),
                    a.offer.triage.bar, BossEvent.BossBarOverlay.PROGRESS));
            String text;
            float progress;
            switch (a.stage) {
                case TRAVEL -> {
                    text = "🚑 " + a.offer.triage.displayName + " call: " + a.offer.modifier.displayName + " — " + distanceText(p, a.zone);
                    progress = 1f;
                }
                case FIGHT -> {
                    text = "🚨 Patients treated: " + a.kills + "/" + a.killsNeeded() + (inZone(p, a) ? "" : " — get back to the zone! " + distanceText(p, a.zone));
                    progress = Math.min(1f, a.kills / (float) a.killsNeeded());
                }
                case BOSS -> {
                    text = "☠ Mini-boss: " + a.bossSpec().name + (inZone(p, a) ? "" : " — " + distanceText(p, a.zone));
                    progress = 1f;
                }
                default -> {
                    GlobalPos core = Claims.coreOf(a.hospital);
                    text = "🏥 Bring the loot home! " + (core == null ? "" : distanceText(p, core.pos()));
                    double total = core == null ? 1 : Math.max(1, Math.sqrt(a.zone.distSqr(core.pos())));
                    double left = core == null ? 0 : Math.sqrt(p.blockPosition().distSqr(core.pos()));
                    progress = (float) Math.max(0, Math.min(1, 1 - left / total));
                }
            }
            bar.setName(Component.literal(text).withStyle(a.offer.triage.color));
            bar.setProgress(progress);
            if (!bar.getPlayers().contains(p)) bar.addPlayer(p);
        }
    }

    /** "230 m NE". Minecraft's north is -Z. */
    public static String distanceText(ServerPlayer p, BlockPos to) {
        double dx = to.getX() + 0.5 - p.getX(), dz = to.getZ() + 0.5 - p.getZ();
        int d = (int) Math.round(Math.sqrt(dx * dx + dz * dz));
        if (d < 8) return "here";
        return d + " m " + compass(dx, dz);
    }

    public static String compass(double dx, double dz) {
        double deg = (Math.toDegrees(Math.atan2(dx, -dz)) + 360) % 360;
        String[] dirs = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
        return dirs[(int) Math.round(deg / 45) % 8];
    }

    public static String bearingText(int bearing) {
        String[] dirs = {"south", "south-west", "west", "north-west", "north", "north-east", "east", "south-east"};
        return dirs[Math.floorMod(bearing, 8)];
    }

    private static void title(ServerPlayer p, Component title, Component sub) {
        p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
        p.connection.send(new ClientboundSetTitleTextPacket(title));
    }

    // ───────────────────────────── status / command ─────────────────────────────

    /** One line about p's hospital's current call, or null. */
    public static String statusLine(ServerPlayer p) {
        UUID h = Claims.hospitalOf(p);
        Active a = h == null ? null : CALLS.get(h);
        if (a == null) return null;
        String where = switch (a.stage) {
            case TRAVEL -> "on the way, " + distanceText(p, a.zone);
            case FIGHT -> a.kills + "/" + a.killsNeeded() + " patients treated";
            case BOSS -> "fighting " + a.bossSpec().name;
            case EXTRACT -> a.extracted.contains(p.getUUID()) ? "you're home; waiting for the rest" : "bring the loot home";
        };
        return a.offer.triage.displayName + " call, " + a.offer.modifier.displayName + ": " + where;
    }

    private static void registerCommand(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("call")
                .executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    String s = statusLine(p);
                    p.sendSystemMessage(Component.literal(s == null ? "📟 No call running. Take one at a Spoedbord in your hospital." : "📟 " + s).withStyle(ChatFormatting.AQUA));
                    return 1;
                })
                .then(Commands.literal("abandon").executes(c -> {
                    if (!abandon(c.getSource().getPlayerOrException())) {
                        c.getSource().sendFailure(Component.literal("Your hospital isn't on a call."));
                        return 0;
                    }
                    return 1;
                }))
                .then(Commands.literal("admin")
                        .requires(Commands.hasPermission(new net.minecraft.server.permissions.PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER)))
                        .then(Commands.literal("reroll").executes(c -> {
                            UUID h = Claims.hospitalOf(c.getSource().getPlayerOrException());
                            if (h != null) rerollOffers(h);
                            c.getSource().sendSuccess(() -> Component.literal("New calls on the board."), false);
                            return 1;
                        }))
                        .then(hereCommand())
                        .then(Commands.literal("boss").executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            UUID h = Claims.hospitalOf(p);
                            Active a = h == null ? null : CALLS.get(h);
                            if (a == null || a.stage != Stage.FIGHT) { c.getSource().sendFailure(Component.literal("No call in the fight stage.")); return 0; }
                            a.kills = a.killsNeeded();
                            return 1;
                        }))));
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> hereCommand() {
        var here = Commands.literal("here");
        for (Triage t : Triage.values()) {
            here.then(Commands.literal(t.name().toLowerCase(java.util.Locale.ROOT)).executes(c -> testCall(c.getSource().getPlayerOrException(), t) ? 1 : 0));
        }
        return here;
    }

    /** Operator test: a call whose zone is 30 blocks away, so you can try it without the walk. */
    private static boolean testCall(ServerPlayer p, Triage t) {
        UUID h = Claims.hospitalOf(p);
        if (h == null) { p.sendSystemMessage(Component.literal("Place a Reception Desk first.").withStyle(ChatFormatting.RED)); return false; }
        Active old = CALLS.get(h);
        if (old != null) end(old, null, null);
        RandomSource r = p.getRandom();
        Modifier mod = Modifier.values()[r.nextInt(Modifier.values().length)];
        List<Boss> bosses = BOSSES.get(t);
        Offer o = new Offer(t, mod, bosses.get(r.nextInt(bosses.size())), 0);
        BlockPos zone = Spawning.surfaceNear(p.level(), p.blockPosition(), 30, 34);
        if (zone == null) zone = p.blockPosition();
        Active a = new Active(h, o, zone);
        a.party.add(p.getUUID());
        CALLS.put(h, a);
        p.sendSystemMessage(Component.literal("Test call: " + t.displayName + ", " + mod.displayName + ", boss " + o.boss.name + " at " + zone.toShortString()).withStyle(ChatFormatting.AQUA));
        return true;
    }
}
