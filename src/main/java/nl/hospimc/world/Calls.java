package nl.hospimc.world;

import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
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
import net.minecraft.util.Mth;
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
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.Heightmap;
import nl.hospimc.Config;
import nl.hospimc.HospiMC;
import nl.hospimc.block.SpoedbordBlockEntity;
import nl.hospimc.career.Career;
import nl.hospimc.career.Wallet;
import nl.hospimc.helper.Helpers;
import nl.hospimc.helper.Students;
import nl.hospimc.registry.ModEffects;
import nl.hospimc.registry.ModBlocks;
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
 *   <li>Treating patients and beating the mini-boss give Career XP on the spot. Everything else a call pays is physical loot:
 *       Ereloonnota's (unpaid invoices, worth euros), Casusverslagen
 *       (case reports, study them for XP), klevertjes and more. Patients drop it where you kill them, the mini-boss
 *       leaves a chest ({@link LootChest}). You have to carry it. If you die, it lies where you fell, for anyone to pick up.</li>
 *   <li>Bring it home: walk, or take the free ride ({@link Ambulance}). Rival players may try to take it
 *       off you: the server is told roughly where you are. Step into your own hospital's grounds: your secretary files the
 *       invoices (euros straight into your wallet).</li>
 *   <li>The first one home finishes the call for the whole team: everyone gets their extraction bonus at once and the hospital
 *       can take the next call. Whoever is still out keeps the free ride for {@link #RIDE_TICKS}.</li>
 * </ol>
 *
 * A bigger hospital runs more calls at the same time ({@link Hospital.Tier#calls}), each with its own team: a doctor is on one call at a time.
 * Calls live in memory: a server restart cancels running calls (the loot you carry stays in your inventory).
 */
public final class Calls {
    public static final String TAG = "hospimc_call";
    /** Called in by a mini-boss over and over: worth no loot and no XP, and gone when the mini-boss is down. */
    static final String BACKUP_TAG = "hospimc_callbackup";
    /** On the mini-boss of a Rood call or Code Zwart: its signature attack gives Poison or Wither, see {@link BossMoves}. */
    static final String VENOM_TAG = "hospimc_venom";
    /** On a mini-boss that hits through part of your armor. */
    private static final String PIERCE_TAG = "hospimc_pierce";
    /** How much of your armor such a mini-boss ignores. */
    private static final int PIERCE_PCT = 30;
    private static final String OF_TAG = "hospimc_callof_";
    public static final String BOSS_TAG = "hospimc_callboss";
    public static final String CHASER_TAG = "hospimc_chaser";
    public static final int ZONE_RADIUS = 40, DUNGEON_RADIUS = 64;
    private static final int FIGHT_TIME_LIMIT = 20 * 60 * 20;       // 20 minutes once the fight starts
    private static final int OFFLINE_LIMIT = 20 * 60 * 5;           // everybody gone for 5 minutes = call over
    /** Every colleague in the zone after the first brings this many percent more patients (the patients themselves stay the same). */
    public static final int EXTRA_PATIENTS_PCT = 30;
    /** A Code Zwart is made for a team, or for one doctor with a few helpers: with fewer colleagues it is as hard as for this many. */
    public static final int ZWART_CREW = 3;
    private static final int AWAY_LIMIT = 20 * 60;                  // out of the zone for a minute = your share of the patients goes
    private static final int ZONE_GAP = 48;                         // blocks between the zones of two running calls, so patients don't mix
    public static final int NOTA_EUROS = 15;

    // ───────────────────────────── triage, modifiers, bosses ─────────────────────────────

    /** Difficulty, as on an emergency department's triage board. */
    public enum Triage {
        GROEN("Groen", "Non-urgent", ChatFormatting.GREEN, BossEvent.BossBarColor.GREEN, 0, 150, 400, 8, 1.6, 1.2, 2, 2, 2, 1, 25, 2, 25),
        GEEL("Geel", "Urgent", ChatFormatting.YELLOW, BossEvent.BossBarColor.YELLOW, 1, 250, 550, 12, 2.2, 1.5, 5, 3, 4, 2, 60, 4, 50),
        ORANJE("Oranje", "Very urgent", ChatFormatting.GOLD, BossEvent.BossBarColor.RED, 3, 350, 600, 16, 3.2, 2.0, 8, 3, 7, 3, 120, 6, 75),
        ROOD("Rood", "Life-threatening", ChatFormatting.RED, BossEvent.BossBarColor.PURPLE, 4, 500, 800, 20, 4.7, 2.6, 12, 4, 12, 5, 250, 8, 100),
        /** Only for structure ("dungeon") calls: see {@link Dungeon}. Tuned to hurt even in full Legendary gear. */
        ZWART("Code Zwart", "Disaster plan", ChatFormatting.DARK_PURPLE, BossEvent.BossBarColor.PURPLE, 5, 0, 0, 24, 6.0, 4.0, 16, 4, 20, 8, 600, 10, 150);

        public final String displayName, meaning;
        public final ChatFormatting color;
        public final BossEvent.BossBarColor bar;
        public final int minRankTier, minDist, maxDist, kills;
        public final double hpMult, dmgMult;
        /** Extra armor points on every call mob (a diamond chestplate is 8). */
        public final int armorBonus;
        public final int waveSize, bossNotas, bossReports, extractEuros;
        /** Career XP: for every patient you treat yourself, and for everyone on the team when the mini-boss is down. */
        public final int patientXp, clearXp;

        Triage(String displayName, String meaning, ChatFormatting color, BossEvent.BossBarColor bar, int minRankTier, int minDist, int maxDist,
               int kills, double hpMult, double dmgMult, int armorBonus, int waveSize, int bossNotas, int bossReports, int extractEuros,
               int patientXp, int clearXp) {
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
            this.patientXp = patientXp;
            this.clearXp = clearXp;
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
        LAWYERS_ON_SITE("Lawyers on Site", "Ambulance chasers join the mini-boss, and leave when it's down. Great bonus.", 75),
        // Each belongs to one colour, with its own patients and boss: see SpecialCall. Never picked at random for another call.
        ANATOMY_NIGHT("Anatomy Night", "The teaching material got out. Some of it gets up again after you treated it.", 40),
        DIVING_CLUB("Diving Club Party", "They rented the decompression chamber for a party. You jump high and fall slowly.", 40),
        PHARMA_CONGRESS("Pharma Congress", "Free lunch, free crossbows, and a free sample every 20 seconds. Read the side effects.", 45),
        PRIVATE_CLINIC("Private Clinic", "Rich patients, rich invoices. All of them are insured, so they take a lot more treatment.", 80),
        BURNS_UNIT("Burns Unit Overflow", "The burns unit is full, so they're outside. Still burning, and it's contagious.", 65),
        CLOSED_WARD("Closed Ward Open Day", "Somebody left the door of the closed ward open. Don't run: they hear everything.", 60),
        KROT("House Call in a Krot", "Germaine, 97, doesn't answer the door. The neighbours say she died in 1987. The mutualiteit still pays for the visit.", 45),
        SPRINGKASTEEL("Fall on the Springkasteel", "A kid fell off the bouncy castle. The other twenty are still on it, full of cola.", 25),
        /** Only during the {@link Kerstwacht}, never picked at random. */
        CHIMNEY("Man Stuck in a Chimney", "He went in head first with a sack and a BMI of 41. The fire brigade says it's medical.", 50);

        private static final List<Modifier> RANDOM = java.util.Arrays.stream(values()).filter(m -> m != NONE && m.ordinal() < ANATOMY_NIGHT.ordinal()).toList();

        public final String displayName, description;
        public final int rewardPct;

        Modifier(String displayName, String description, int rewardPct) {
            this.displayName = displayName;
            this.description = description;
            this.rewardPct = rewardPct;
        }
    }

    /**
     * Structure calls ("dungeons"): endgame calls into one of our own buildings, each with its own steps ({@link Site}), patients, mini-boss and theme.
     * Always Code Zwart. They need Emergency Department level III and a huisarts/specialist on the team. Without the call the building is locked ({@link SiteLock}).
     */
    public enum Dungeon {
        LONGZIEKTEN("Longziekten", Site.Kind.BOUWWERF, "The lung department, on a building site that was nearly finished in 1953. Take a number.", 80,
                () -> List.of(EntityTypes.ZOMBIE, EntityTypes.HUSK, EntityTypes.SKELETON, EntityTypes.STRAY, EntityTypes.ZOMBIE_VILLAGER),
                new Boss(() -> EntityTypes.HUSK, "Number 743", "\"Number 743! That's ME! Do you know how long I've been sitting here?\"", 1580, 28, 14, () -> Items.PAPER, 0)),
        INFECTIEZIEKTEN("Infectieziekten", Site.Kind.FERRY, "The Oostende-Dover ferry, in quarantine since the seafood buffet. Wash your hands.", 80,
                () -> List.of(EntityTypes.ZOMBIE, EntityTypes.ZOMBIE_VILLAGER, EntityTypes.HUSK, EntityTypes.SKELETON, EntityTypes.VINDICATOR),
                new Boss(() -> EntityTypes.VINDICATOR, "The Ship's Cook", "\"Nobody ever got sick from MY mussels.\"", 1580, 24, 14, () -> Items.IRON_SHOVEL, 0)
                        .carrying(() -> Items.GOLDEN_CARROT, 8, 12).carrying(() -> Items.GOLDEN_APPLE, 2, 3).carrying(() -> Items.DIAMOND, 1, 2)),
        VERZEKERINGSGENEESKUNDE("Verzekeringsgeneeskunde", Site.Kind.MUTUALITEIT, "The head office of the health insurance. Of course it's down there. Bring your papers.", 100,
                () -> List.of(EntityTypes.WITHER_SKELETON, EntityTypes.SKELETON, EntityTypes.HUSK, EntityTypes.PIGLIN_BRUTE),
                new Boss(() -> EntityTypes.WITHER_SKELETON, "The Clerk of Loket 4", "\"I'm on my break.\"", 1580, 20, 16, () -> Items.PAPER, 0)
                        .carrying(() -> Items.NETHERITE_SCRAP, 1, 1).carrying(() -> Items.GOLD_INGOT, 4, 8).carrying(() -> Items.EXPERIENCE_BOTTLE, 8, 12)),
        GERIATRIE("Geriatrie", Site.Kind.PARKING, "Three visitors went looking for their car in the hospital car park. In 2009.", 80,
                () -> List.of(EntityTypes.ZOMBIE, EntityTypes.HUSK, EntityTypes.ZOMBIE_VILLAGER, EntityTypes.SKELETON, EntityTypes.CAVE_SPIDER),
                new Boss(() -> EntityTypes.HUSK, "The Barrier", "\"PLEASE. INSERT. TICKET.\"", 1580, 28, 18, null, 0)
                        .carrying(() -> Items.GOLD_INGOT, 5, 8).carrying(() -> Items.IRON_INGOT, 8, 12).carrying(() -> Items.DIAMOND, 2, 3)),
        STUDENTENGENEESKUNDE("Studentengeneeskunde", Site.Kind.UHASSELT, "The whole campus is sick. It has nothing to do with the exams, they say. Bring a pen.", 80,
                () -> List.of(EntityTypes.ZOMBIE, EntityTypes.HUSK, EntityTypes.ZOMBIE_VILLAGER, EntityTypes.SKELETON, EntityTypes.STRAY),
                new Boss(() -> EntityTypes.HUSK, "De Giscorrectie", "\"Wrong. Minus one. Next.\"", 1580, 26, 14, null, 0)
                        .carrying(() -> Items.EXPERIENCE_BOTTLE, 10, 14).carrying(() -> Items.LAPIS_LAZULI, 12, 20).carrying(() -> Items.DIAMOND, 1, 2));

        public final String displayName, where, description;
        public final net.minecraft.resources.ResourceKey<net.minecraft.world.level.levelgen.structure.Structure> structure;
        public final net.minecraft.resources.ResourceKey<Level> dimension;
        public final int rewardPct;
        final Site.Kind kind;
        final Supplier<List<EntityType<? extends Mob>>> pool;
        public final Boss boss;

        Dungeon(String displayName, Site.Kind kind, String description, int rewardPct, Supplier<List<EntityType<? extends Mob>>> pool, Boss boss) {
            this.displayName = displayName;
            this.where = kind.displayName;
            this.structure = kind.structure;
            this.dimension = kind.dimension;
            this.kind = kind;
            this.description = description;
            this.rewardPct = rewardPct;
            this.pool = pool;
            this.boss = boss;
        }

        static Dungeon of(Site.Kind kind) {
            for (Dungeon d : values()) if (d.kind == kind) return d;
            throw new IllegalArgumentException(kind.name());
        }

        public String dimensionName() { return dimension == Level.NETHER ? "the Nether" : "the overworld"; }
    }

    /** Vanilla valuables a boss always leaves behind, on top of the call's own loot. */
    public record Valuables(Supplier<Item> item, int min, int max) {}

    /**
     * A call's mini-boss. power: 0 = none, 1 = summons interns at half health, 2 = throws de Boron, 3 = both.
     * valuables: only for the bosses who would really have money lying around, empty for everybody else.
     */
    public record Boss(Supplier<EntityType<? extends Mob>> type, String name, String quote, double hp, double damage, double armor,
                       Supplier<Item> held, int power, List<Valuables> valuables) {
        public Boss(Supplier<EntityType<? extends Mob>> type, String name, String quote, double hp, double damage, double armor,
                    Supplier<Item> held, int power) {
            this(type, name, quote, hp, damage, armor, held, power, List.of());
        }

        Boss carrying(Supplier<Item> item, int min, int max) {
            List<Valuables> all = new ArrayList<>(valuables);
            all.add(new Valuables(item, min, max));
            return new Boss(type, name, quote, hp, damage, armor, held, power, List.copyOf(all));
        }
    }

    private static final Map<Triage, List<Boss>> BOSSES = Map.of(
            Triage.GROEN, List.of(
                    new Boss(() -> EntityTypes.ZOMBIE, "The Hypochondriac", "\"I googled my symptoms. It's definitely all of them.\"", 70, 3.5, 2, () -> Items.PAPER, 0),
                    new Boss(() -> EntityTypes.HUSK, "Drunk Student at the ER", "\"I'm fine. I'm FINE. Who are you?\"", 80, 3.5, 0, () -> Items.GLASS_BOTTLE, 0)),
            Triage.GEEL, List.of(
                    new Boss(() -> EntityTypes.VINDICATOR, "The Chief Resident", "\"You call that a discharge letter?\"", 120, 7, 6, () -> Items.WRITABLE_BOOK, 1),
                    new Boss(() -> EntityTypes.ZOMBIE, "The Patient's Angry Mother", "\"I want to speak to the head of department.\"", 155, 7, 6, () -> Items.SHIELD, 1)
                            .carrying(() -> Items.GOLD_INGOT, 3, 5).carrying(() -> Items.IRON_INGOT, 4, 6).carrying(() -> Items.GOLDEN_CARROT, 2, 4)),
            Triage.ORANJE, List.of(
                    new Boss(() -> EntityTypes.WITCH, "Head Nurse Godelieve", "\"Who left this IV pole in MY corridor?\"", 280, 10.5, 10, () -> ModItems.PILL_STRIP, 1),
                    new Boss(() -> EntityTypes.PILLAGER, "Big Pharma Rep", "\"Have you heard about our new statin? Free pens!\"", 260, 10.5, 10, () -> Items.CROSSBOW, 1)
                            .carrying(() -> Items.EXPERIENCE_BOTTLE, 5, 8).carrying(() -> Items.LAPIS_LAZULI, 4, 8).carrying(() -> Items.GOLDEN_APPLE, 1, 1)),
            Triage.ROOD, List.of(
                    new Boss(() -> EntityTypes.EVOKER, "The Medical Director", "\"We're cutting your budget. And your legs.\"", 455, 14, 14, () -> Items.TOTEM_OF_UNDYING, 1)
                            .carrying(() -> Items.DIAMOND, 2, 3).carrying(() -> Items.GOLD_INGOT, 4, 6).carrying(() -> Items.EXPERIENCE_BOTTLE, 4, 6),
                    new Boss(() -> EntityTypes.WITHER_SKELETON, "Professor Boulpaep", "\"Chapter 37. Page 1,104. Know it by heart.\"", 490, 14, 14, () -> ModItems.DE_BORON, 3)));

    /** Takes over from the call's own boss during Exam Week, just as tough (Professor Boulpaep stays: also a book thrower). */
    private static Boss examWeekBoss(Boss own) {
        // The wither skeleton's poison would be too much for the first calls.
        Supplier<EntityType<? extends Mob>> type = own.damage < 9 ? () -> EntityTypes.HUSK : () -> EntityTypes.WITHER_SKELETON;
        return new Boss(type, "Professor Boron", "\"This will be on the exam.\"", own.hp, own.damage, own.armor, () -> ModItems.DE_BORON, own.power | 2);
    }

    /** One call on the board. The exact zone is rolled when somebody takes it. */
    public record Offer(Triage triage, Modifier modifier, Boss boss, int bearing, Dungeon dungeon, int bonus) {
        Offer(Triage triage, Modifier modifier, Boss boss, int bearing, Dungeon dungeon) { this(triage, modifier, boss, bearing, dungeon, 0); }

        Offer(Triage triage, Modifier modifier, Boss boss, int bearing) { this(triage, modifier, boss, bearing, null); }

        /** Who really turns up: during Exam Week that is a professor. */
        public Boss actualBoss() { return modifier == Modifier.EXAM_WEEK && boss.power < 2 ? examWeekBoss(boss) : boss; }

        public String title() { return dungeon == null ? triage.label() : "☠ " + dungeon.displayName.toUpperCase(java.util.Locale.ROOT) + " (Code Zwart)"; }

        public String twist() { return dungeon == null ? modifier.displayName : dungeon.displayName + " (" + dungeon.where + ")"; }

        /** On top of the modifier's own percentage: the building's, and the danger money for a call taken blind. */
        int extraPct() { return bonus + (dungeon == null ? 0 : dungeon.rewardPct); }

        public int rewardPct() { return modifier.rewardPct + extraPct(); }

        /** How many people it is made for, with this many colleagues there: a Code Zwart always expects at least {@link #ZWART_CREW}. */
        int crew(int colleagues) { return Math.max(dungeon == null ? 1 : ZWART_CREW, colleagues); }

        /** How many patients this many colleagues have to treat. */
        public int patients(int colleagues) {
            int solo = modifier == Modifier.HYPOCHONDRIAC_CONVENTION ? triage.kills * 3 / 2 : triage.kills;
            return Math.round(solo * (100 + EXTRA_PATIENTS_PCT * (crew(colleagues) - 1)) / 100f);
        }
    }

    public enum Stage { TRAVEL, FIGHT, BOSS, EXTRACT }

    /** A running call. */
    private static final class Active implements Site.Raid {
        final UUID id = UUID.randomUUID(), hospital;
        final Offer offer;
        final BlockPos zone;
        final net.minecraft.resources.ResourceKey<Level> dim;
        final Set<UUID> party = new LinkedHashSet<>();
        /** Who has shown up in the zone: the call counted towards their burnout. */
        final Set<UUID> showedUp = new HashSet<>();
        final Map<UUID, ServerBossEvent> bars = new HashMap<>();
        /** The team that sets the number of patients: when each colleague was last in the zone (game time). */
        final Map<UUID, Long> lastInZone = new HashMap<>();
        /** Colleagues from another call who were told in the zone how to join this one. */
        final Set<UUID> invited = new HashSet<>();
        Stage stage = Stage.TRAVEL;
        int kills;
        long fightStart;
        UUID boss;
        boolean bossEnraged;
        /** When the mini-boss calls in the next ones; 0 before the first time. */
        long nextBackup;
        boolean backupSaid;
        /** What the patients were last told about the size of the team. */
        int understaffed;
        /** The most pairs of hands there were at once, helpers included. */
        int mostHands;
        long offlineSince = -1;
        /** Only for Lawyers on Site. */
        long nextChaser;
        ServerBossEvent bossBar;
        /** Patients who don't get to the team: in another room, or somewhere they can't get away from. */
        Map<UUID, Behind> leftBehind = Map.of();
        /** Who is locked in with the boss, and where in the room they last stood; and the boss itself. */
        final Map<UUID, net.minecraft.world.phys.Vec3> inRoom = new HashMap<>();
        net.minecraft.world.phys.Vec3 bossInRoom;
        /** Only on the Christmas call, until he's out. */
        Chimney chimney;
        /** What was put up at the address; null for a Code Zwart, or if there was no room. */
        CallBuilding building;
        boolean builtUp;
        /** The building of a Code Zwart call; null for every other call. */
        Site site;

        Active(UUID hospital, Offer offer, BlockPos zone, net.minecraft.resources.ResourceKey<Level> dim) {
            this.hospital = hospital;
            this.offer = offer;
            this.zone = zone;
            this.dim = dim;
        }

        /** On every patient, mini-boss and chaser of this call. */
        String tag() { return OF_TAG + id; }

        int radius() { return offer.dungeon == null ? ZONE_RADIUS : DUNGEON_RADIUS; }

        int timeLimit() { return offer.dungeon == null ? FIGHT_TIME_LIMIT : FIGHT_TIME_LIMIT * 3 / 2; }

        @Override
        public int killsNeeded() {
            return offer.patients(teamSize());
        }

        /** The colleagues who are really there. */
        int teamSize() { return Math.max(1, lastInZone.size()); }

        /** How many pairs of hands this Code Zwart is short of: only who never came counts, not who went down or left since. */
        int missingHands() { return offer.dungeon == null ? 0 : Math.max(0, ZWART_CREW - mostHands); }

        /** Remembers the most colleagues and helpers this call had together, from the moment it was taken. */
        void countHands() { mostHands = Math.max(mostHands, teamSize() + Helpers.standing(id)); }

        /** Colleagues count from the moment they are in the zone until they have been gone for {@link #AWAY_LIMIT}. */
        void updateTeam(List<ServerPlayer> inZone, long now) {
            for (ServerPlayer p : inZone) if (Claims.isMember(p, hospital)) lastInZone.put(p.getUUID(), now);
            lastInZone.values().removeIf(seen -> now - seen > AWAY_LIMIT);
        }

        Boss bossSpec() {
            if (offer.dungeon != null) return offer.dungeon.boss;
            return offer.actualBoss();
        }

        // ── what the building may ask of its call ──

        @Override
        public List<ServerPlayer> team() { return partyOnline(this); }

        @Override
        public int kills() { return kills; }

        @Override
        public void waves(List<ServerPlayer> inZone, double share) {
            if (kills >= killsNeeded()) return;
            Calls.waves(site.level, this, inZone, kills < killsNeeded() * share ? waveCap(this) : TRICKLE);
        }

        @Override
        public void patient(ServerPlayer target, BlockPos at) { Calls.patient(site.level, this, target, at); }

        @Override
        public void ambush(ServerPlayer p, int count) {
            for (int i = 0; i < count; i++) {
                BlockPos at = site.inside(p.blockPosition(), 3, 9);
                if (at != null) patient(p, at);
            }
        }

        @Override
        public void next(Site.Step step, String line) {
            site.step = step;
            say(line, ChatFormatting.AQUA);
            for (ServerPlayer p : team()) if (inZone(p, this)) title(p, Component.empty(), Component.literal(site.objective()).withStyle(ChatFormatting.YELLOW));
        }

        @Override
        public void boss(ServerPlayer near) { spawnBoss(site.level, this, near); }

        @Override
        public void friend(EntityType<? extends Mob> type, String name, BlockPos at, double health, Item held, Mob boss) {
            Calls.friend(site.level, this, type, name, at, health, held, boss);
        }

        @Override
        public void say(String line, ChatFormatting color) { Calls.say(team(), line, color); }
    }

    private static final Map<UUID, List<Offer>> OFFERS = new HashMap<>();
    private static final Map<UUID, Long> OFFER_DAY = new HashMap<>();
    private static final Map<UUID, Integer> OFFER_LEVEL = new HashMap<>();
    /** Calls the screen rolled that nobody has opened yet: the rank tier of the highest colleague online at the time. */
    private static final Map<UUID, Integer> OFFER_UNSEEN = new HashMap<>();
    /** Without a Spoedarts (Emergency Department) you only get routine Groen and Geel calls. */
    public static final Triage MAX_BASIC = Triage.GEEL;
    /** With a Spoedarts (Emergency Department level II) also Oranje; Rood and Code Zwart need level III. */
    public static final Triage MAX_SPOEDARTS = Triage.ORANJE;
    /** Every running call by its own id, the oldest first. */
    private static final Map<UUID, Active> CALLS = new java.util.LinkedHashMap<>();
    /** How long the free ride home waits for whoever is still out when the call is finished. */
    public static final int RIDE_TICKS = 20 * 60 * 3;
    private static final int RIDE_REMINDER = 20 * 60;

    /** Somebody whose call was finished by a colleague while they were still out there (or offline). */
    private static final class Straggler {
        final UUID hospital;
        final long rideUntil;
        /** The call whose extraction bonus they still get, because they were offline when it finished; null once paid. */
        Active owed;
        boolean reminded, rideGone;
        long offlineSince = -1;

        Straggler(UUID hospital, long rideUntil) {
            this.hospital = hospital;
            this.rideUntil = rideUntil;
        }
    }

    /** Until they are home, die, or go on another call. */
    private static final Map<UUID, Straggler> STRAGGLERS = new HashMap<>();
    private static MinecraftServer server;

    private Calls() {}

    public static void setServer(MinecraftServer s) { server = s; }

    public static void clear() {
        for (Active a : CALLS.values()) removeBars(a);
        Chimney.clear();
        CallBuilding.clear();
        LootChest.clear();
        CALLS.clear();
        STRAGGLERS.clear();
        OFFERS.clear();
        OFFER_DAY.clear();
        OFFER_LEVEL.clear();
        OFFER_UNSEEN.clear();
    }

    // ───────────────────────────── the board ─────────────────────────────

    /**
     * The calls on the board for this hospital (a fresh set every Minecraft day, or when all are taken). Whoever opens the board
     * first settles them for the day: what's on it depends on the ranks that are online then.
     */
    public static List<Offer> offers(UUID hospital) {
        Integer unseen = OFFER_UNSEEN.remove(hospital);
        if (unseen != null && unseen != topRankTier(hospital)) OFFERS.remove(hospital);   // rolled for somebody who has left
        return roll(hospital);
    }

    /**
     * The same calls for the screen, which rolls them without anybody opening the board. Until somebody does, a higher rank coming
     * online gets a set that fits; a lower one doesn't, so that logging in and out can't be used to pick calls.
     * Empty while everybody of the hospital is offline.
     */
    private static List<Offer> offersOnScreen(UUID hospital) {
        boolean online = false;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) online |= Claims.isMember(p, hospital);
        boolean current = offersCurrent(hospital);
        if (!online) return current ? OFFERS.get(hospital) : List.of();
        int top = topRankTier(hospital);
        if (!current || OFFER_UNSEEN.getOrDefault(hospital, top) < top) {
            OFFERS.remove(hospital);
            OFFER_UNSEEN.put(hospital, top);
        }
        return roll(hospital);
    }

    private static List<Offer> roll(UUID hospital) {
        boolean er = hasSpoedarts(hospital), trauma = hasTraumaCenter(hospital);
        int count = Hospital.tier(hospital).dailyCalls;
        List<Offer> list = OFFERS.get(hospital);
        if (!offersCurrent(hospital)) {
            list = new ArrayList<>();
            RandomSource r = server.overworld().getRandom();
            int max = (trauma ? Triage.ROOD : er ? MAX_SPOEDARTS : MAX_BASIC).ordinal(), top = Math.min(topTriage(hospital), max);
            // Every call in its own direction, away from where the last ones were.
            GlobalPos desk = Claims.coreOf(hospital);
            List<Integer> bearings = CallPlaces.directions(desk == null ? BlockPos.ZERO : desk.pos(), CallPlaces.last(server, hospital), r);
            for (int i = 0; i < count; i++) {
                // Mostly calls you can take; sometimes one tier above, as a "not yet" teaser.
                int t = Math.max(0, Math.min(Triage.ROOD.ordinal(), r.nextInt(top + 1) + (i == count - 1 && r.nextBoolean() ? 1 : 0)));
                t = Math.min(t, max + 1);   // the teaser shows what the next Emergency level would unlock
                Triage triage = Triage.values()[t];
                Modifier mod = !er || r.nextFloat() < 0.25f ? Modifier.NONE : Modifier.RANDOM.get(r.nextInt(Modifier.RANDOM.size()));
                if (triage.ordinal() >= Triage.ORANJE.ordinal() ? er && r.nextFloat() < SpecialCall.CHANCE : r.nextFloat() < SpecialCall.CHANCE_BASIC) {
                    list.add(SpecialCall.random(triage, bearings.get(i), r));
                    continue;
                }
                List<Boss> bosses = BOSSES.get(triage);
                list.add(new Offer(triage, mod, bosses.get(r.nextInt(bosses.size())), bearings.get(i)));
            }
            // Takes the place of the last one, in the hardest colour somebody here can take.
            if (Kerstwacht.isActive() && r.nextFloat() < Kerstwacht.CALL_CHANCE) list.set(count - 1, Kerstwacht.offer(Triage.values()[top], bearings.get(count - 1)));
            // One a day for every hospital, however often the board is refilled.
            if (trauma && topRankTier(hospital) >= DUNGEON_RANK_TIER && !CallPlaces.hadZwart(server, hospital, today())) {
                Dungeon d = Dungeon.values()[r.nextInt(Dungeon.values().length)];
                list.add(new Offer(Triage.ZWART, Modifier.NONE, d.boss, 0, d));
            }
            OFFERS.put(hospital, list);
            OFFER_DAY.put(hospital, today());
            OFFER_LEVEL.put(hospital, boardLevel(hospital));
        }
        return list;
    }

    private static long today() { return server == null ? 0 : DayLength.dayNumber(server.overworld()); }

    /** Anything that changes what the board may show. */
    private static int boardLevel(UUID hospital) {
        return 10 * Hospital.tier(hospital).dailyCalls + (hasTraumaCenter(hospital) ? 3 : hasSpoedarts(hospital) ? 2 : 0);
    }

    /** True if the calls on the board are still today's, and there is one left. */
    private static boolean offersCurrent(UUID hospital) {
        List<Offer> list = OFFERS.get(hospital);
        return list != null && !list.isEmpty() && OFFER_DAY.getOrDefault(hospital, -1L) == today() && OFFER_LEVEL.getOrDefault(hospital, -1) == boardLevel(hospital);
    }

    public static void rerollOffers(UUID hospital) { OFFERS.remove(hospital); }

    /** How often a hospital can swap its waiting calls for new ones, per Minecraft day. 0 = never. */
    public static int refreshesPerDay() { return Math.max(0, Config.get().callRefreshesPerDay); }

    public static int refreshesLeft(UUID hospital) { return Math.max(0, refreshesPerDay() - CallPlaces.refreshes(server, hospital, today())); }

    /** Why p can't ask for other calls right now, or null. */
    public static String refreshBlocker(ServerPlayer p) {
        String why = boardBlocker(p);
        if (why != null) return why;
        UUID h = Claims.hospitalOf(p);
        if (EventItOutage.at(h)) return "The system is down. Nobody can refresh anything.";
        return refreshesLeft(h) > 0 ? null : "Dispatch stopped picking up. Try again tomorrow.";
    }

    /** Swaps the waiting calls of p's hospital for a full new set. Today's Code Zwart stays: there's only one. False if that can't be done. */
    public static boolean refresh(ServerPlayer p) {
        if (refreshBlocker(p) != null) return false;
        UUID h = Claims.hospitalOf(p);
        Offer zwart = offers(h).stream().filter(o -> o.dungeon != null).findFirst().orElse(null);
        OFFERS.remove(h);
        List<Offer> fresh = roll(h);
        if (zwart != null) {
            fresh.removeIf(o -> o.dungeon != null);
            fresh.add(zwart);
        }
        CallPlaces.rememberRefresh(server, h, today());
        int left = refreshesLeft(h);
        HospitalSettings.tellMembers(h, Component.literal("📟 " + p.getPlainTextName() + " told dispatch those calls were \"not really our specialty\". There are new ones on the Spoedbord ("
                + (left == 0 ? "that was the last time today" : left + " more " + (left == 1 ? "time" : "times") + " today") + ").").withStyle(ChatFormatting.AQUA));
        HospiMC.LOGGER.info("{} asked for new calls, {} left today", p.getPlainTextName(), left);
        return true;
    }

    /** Structure calls need a huisarts or specialist (rank tier 5) on the team. */
    public static final int DUNGEON_RANK_TIER = 5;

    private static int topRankTier(UUID hospital) {
        int best = 0;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (Claims.isMember(p, hospital)) best = Math.max(best, Career.rank(p).tier);
        return best;
    }

    /** The best triage any online member of this hospital may take. */
    private static int topTriage(UUID hospital) {
        int best = 0;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!Claims.isMember(p, hospital)) continue;
            for (Triage t : Triage.values()) if (t != Triage.ZWART && Career.rank(p).tier >= t.minRankTier) best = Math.max(best, t.ordinal());
        }
        return best;
    }

    /** Calls with a modifier, or Oranje and Rood: they need a Spoedarts. The Christmas call doesn't: nobody else picked up the phone. Nor does the
     * springkasteel: the parents called everybody. */
    public static boolean isSpecialised(Offer o) {
        return o.dungeon != null || o.modifier != Modifier.NONE && o.modifier != Modifier.CHIMNEY && o.modifier != Modifier.SPRINGKASTEEL || o.triage.ordinal() > MAX_BASIC.ordinal();
    }

    /** The Spoedarts moves in at Emergency Department level II: calls with modifiers, and Oranje. */
    public static boolean hasSpoedarts(UUID hospital) {
        return hospital != null && Rooms.working(hospital, Rooms.Room.EMERGENCY) >= 2;
    }

    /** Emergency Department level III: Rood and Code Zwart calls. */
    public static boolean hasTraumaCenter(UUID hospital) {
        return hospital != null && Rooms.working(hospital, Rooms.Room.EMERGENCY) >= 3;
    }

    /** Rood and structure calls: they need Emergency Department level III. */
    public static boolean needsLevel3(Offer o) {
        return o.dungeon != null || o.triage.ordinal() > MAX_SPOEDARTS.ordinal();
    }

    /** True while p is on a call that isn't finished yet. */
    public static boolean onCall(ServerPlayer p) { return callOf(p) != null; }

    /** The call p is on, or null. */
    private static Active callOf(ServerPlayer p) {
        for (Active a : CALLS.values()) if (a.party.contains(p.getUUID())) return a;
        return null;
    }

    /** This hospital's running calls, the oldest first. */
    private static List<Active> callsOf(UUID hospital) { return CALLS.values().stream().filter(a -> a.hospital.equals(hospital)).toList(); }

    /** True if p is on a call, but not on this one. */
    static boolean onOtherCall(ServerPlayer p, UUID call) {
        Active a = callOf(p);
        return a != null && !a.id.equals(call);
    }

    /** True while p may still be carrying loot from a call: it's running, or a colleague finished it and p isn't home yet. */
    public static boolean isOut(ServerPlayer p) { return onCall(p) || STRAGGLERS.containsKey(p.getUUID()); }

    /**
     * True if the ambulance picks p up for free: the mini-boss of their call is down, or a colleague finished it less than
     * {@link #RIDE_TICKS} ago. A ride that was called in time still comes.
     */
    public static boolean cleared(ServerPlayer p) {
        if (onCall(p)) {
            Active a = callOf(p);
            return a.stage == Stage.EXTRACT && a.hospital.equals(Claims.hospitalOf(p));
        }
        Straggler s = STRAGGLERS.get(p.getUUID());
        return s != null && s.hospital.equals(Claims.hospitalOf(p))
                && rideLeft(s) + (Ambulance.isWaiting(p) ? Ambulance.CHANNEL_TICKS : 0) >= 0;
    }

    private static long rideLeft(Straggler s) { return s.rideUntil - server.overworld().getGameTime(); }

    /** True while this hospital is on any call. */
    public static boolean hasCall(UUID hospital) { return !callsOf(hospital).isEmpty(); }

    /** True if this hospital can send out another team next to the ones that are out already. */
    public static boolean hasFreeTeam(UUID hospital) { return callsOf(hospital).size() < Hospital.tier(hospital).calls; }

    /** A running call as the minimap sees it: where the zone is, how big, and who is on it. */
    public record MapCall(UUID id, UUID hospital, String label, BlockPos zone, net.minecraft.resources.ResourceKey<Level> dim, int radius,
                          int color, Stage stage, Set<UUID> party, boolean zwart) {}

    /** Where the helicopter can land on the building of this call, or null. */
    static BlockPos landing(UUID call) {
        Active a = CALLS.get(call);
        return a == null || a.site == null ? null : a.site.landing();
    }

    /** Every running call, for the minimap. */
    public static List<MapCall> mapCalls() {
        return CALLS.values().stream().map(Calls::toMap).toList();
    }

    /** This running call, or null if it is over. */
    static MapCall mapCall(UUID call) {
        Active a = CALLS.get(call);
        return a == null ? null : toMap(a);
    }

    /** The call a ride takes p to: their own, else the last one of their colleagues that is still on its way, else the last one. Null if there is none. */
    public static MapCall rideCall(ServerPlayer p) {
        Active to = callOf(p);
        if (to == null) for (Active a : callsOf(Claims.hospitalOf(p))) if (to == null || a.stage == Stage.TRAVEL || to.stage != Stage.TRAVEL) to = a;
        return to == null ? null : toMap(to);
    }

    /** The calls of p's colleagues that p can still join from the Spoedbord. */
    public static List<MapCall> joinable(ServerPlayer p) {
        return callsOf(Claims.hospitalOf(p)).stream().filter(a -> a.stage != Stage.EXTRACT && !a.party.contains(p.getUUID())).map(Calls::toMap).toList();
    }

    /** What the team of this call is doing, for p. */
    public static String describe(ServerPlayer p, MapCall call) {
        Active a = CALLS.get(call.id);
        return a == null ? "Just finished" : describe(p, a);
    }

    public static String teamNames(MapCall call) {
        Active a = CALLS.get(call.id);
        String names = a == null ? "" : teamNames(a);
        return names.isEmpty() ? "nobody online" : names;
    }

    /** Why p can't leave the call they are on for another one, or null. Null too when they aren't on one. */
    public static String leaveBlocker(ServerPlayer p) {
        Active mine = callOf(p);
        if (mine == null) return null;
        if (mine.stage == Stage.EXTRACT) return "Your own call is cleared. Bring that loot home first.";
        return partyOnline(mine).size() > 1 ? null : "You're on a call yourself, and there's nobody to take over. Finish it (or /call abandon) first.";
    }

    /** p goes along on this call of their colleagues, and leaves the one they were on. False if that can't be done. */
    public static boolean join(ServerPlayer p, UUID call) {
        Active a = CALLS.get(call);
        String why = a == null || a.stage == Stage.EXTRACT || !Claims.isMember(p, a.hospital) ? "That call is over." : a.party.contains(p.getUUID()) ? "You're on that call already." : leaveBlocker(p);
        if (why != null) {
            p.sendOverlayMessage(Component.literal(why).withStyle(ChatFormatting.RED));
            return false;
        }
        signUp(a, p);
        startHelpers(a);
        p.sendSystemMessage(Component.literal("📟 You joined your colleagues' call: " + describe(p, a) + ".").withStyle(ChatFormatting.AQUA));
        return true;
    }

    /** p is on this call from now on, and not on another one any more. A helper who was out with them comes along. */
    private static void signUp(Active a, ServerPlayer p) {
        Active old = callOf(p);
        if (old == a) return;
        if (old != null) {
            old.party.remove(p.getUUID());
            ServerBossEvent bar = old.bars.remove(p.getUUID());
            if (bar != null) bar.removeAllPlayers();
            if (old.bossBar != null) old.bossBar.removePlayer(p);
            for (ServerPlayer m : partyOnline(old)) m.sendSystemMessage(Component.literal("📟 " + p.getPlainTextName() + " left for another call. You've got this.").withStyle(ChatFormatting.GRAY));
            Helpers.move(p.getUUID(), a.id, a.offer.triage.ordinal());
        }
        a.party.add(p.getUUID());
    }

    private static MapCall toMap(Active a) {
        net.minecraft.network.chat.TextColor rgb = net.minecraft.network.chat.TextColor.fromLegacyFormat(a.offer.triage.color);
        String label = a.offer.dungeon != null ? a.offer.dungeon.displayName + " (Code Zwart)" : a.offer.triage.displayName + " call: " + a.offer.modifier.displayName;
        return new MapCall(a.id, a.hospital, label, a.zone, a.dim, a.radius(), rgb == null ? 0xFFFFFF : rgb.getValue(), a.stage, Set.copyOf(a.party), a.offer.triage == Triage.ZWART);
    }

    /** These colleagues ride along to the call: they are on it from now on, and so are the helpers they booked. */
    static void board(UUID call, List<ServerPlayer> riders) {
        Active a = CALLS.get(call);
        if (a == null) return;
        for (ServerPlayer p : riders) if (a.party.add(p.getUUID())) p.sendSystemMessage(Component.literal("📟 You joined your hospital's call.").withStyle(ChatFormatting.AQUA));
        startHelpers(a);
    }

    /** Why p has no say over the calls of their hospital from where they are, or null. */
    private static String boardBlocker(ServerPlayer p) {
        UUID h = Claims.hospitalOf(p);
        if (h == null || Claims.coreOf(h) == null) return "You need a hospital first. Get invited to one, or open your own praktijk at a Reception Desk.";
        if (!h.equals(Claims.ownerAt(p.level(), p.blockPosition()))) return "Calls are taken from a Spoedbord inside your own hospital.";
        if (!Claims.coreOf(h).dimension().equals(Level.OVERWORLD)) return "Ambulances only drive in the overworld.";
        if (HospitalSettings.on(h, HospitalSettings.Switch.CALLS_MANAGERS) && !Claims.manages(h, p.getUUID()))
            return "Only a Ziekenhuismanager or the Hoofdgeneesheer takes calls here (hospital settings). You can still come along.";
        return null;
    }

    /** Why p can't take this call right now, or null. */
    public static String takeBlocker(ServerPlayer p, Offer o) {
        String why = boardBlocker(p);
        if (why != null) return why;
        UUID h = Claims.hospitalOf(p);
        String busy = leaveBlocker(p);
        if (busy != null) return busy;
        int most = Hospital.tier(h).calls;
        if (!hasFreeTeam(h)) return most == 1 ? "Your hospital is already on a call. Finish it (or /call abandon) first. From " + Hospital.Tier.REGIONAAL.prefix + " on you can run more at once."
                : "Your hospital already runs " + most + " calls at once" + (Hospital.tier(h).next() == null ? "." : ", the most for a " + Hospital.tier(h).prefix + ".");
        if (Rampenplan.isRunning(h)) return "Your own hospital is under siege. The patients come to you today.";
        if (o.dungeon != null && Career.rank(p).tier < DUNGEON_RANK_TIER) return "Code Zwart: only a huisarts or specialist can lead a structure call.";
        if (o.dungeon != null && CallPlaces.hadZwart(server, h, today())) return "One Code Zwart a day is enough, says the Spoedarts. The next one comes tomorrow.";
        if (isSpecialised(o) && !hasSpoedarts(h)) return "Specialised call: only a Spoedarts hands these out. Expand the "
                + Rooms.Room.EMERGENCY.displayName + " to level II (and keep it working).";
        if (needsLevel3(o) && !hasTraumaCenter(h)) return (o.dungeon != null ? "Code Zwart" : o.triage.displayName) + ": the Spoedarts won't send you without a trauma centre. Expand the "
                + Rooms.Room.EMERGENCY.displayName + " to level III.";
        if (Career.rank(p).tier < o.triage.minRankTier) return "Too dangerous for a " + Career.rank(p).displayName + ". "
                + o.triage.displayName + " calls need a higher rank.";
        return null;
    }

    /** What p should know before taking o, or null: they'd go to a Code Zwart with less than a team. */
    public static String aloneWarning(ServerPlayer p, Offer o) {
        UUID h = Claims.hospitalOf(p);
        if (o.dungeon == null || h == null) return null;
        long colleagues = p.level().players().stream().filter(m -> Claims.isMember(m, h) && m.distanceToSqr(p) <= 16 * 16 && (m == p || callOf(m) == null)).count();
        return colleagues > 1 || Helpers.booked(p) >= ZWART_CREW - 1 ? null : Helpers.booked(p) == 0 ? "You're going ALONE" : "You're going with ONE helper";
    }

    /** Takes a call: rolls the zone, signs up every hospital member within 16 blocks who isn't on another call. */
    public static boolean take(ServerPlayer p, Offer o) { return take(p, o, 0); }

    /** bonus: percent on top of what this call pays. */
    static boolean take(ServerPlayer p, Offer listed, int bonus) {
        Offer o = bonus == 0 ? listed : new Offer(listed.triage, listed.modifier, listed.boss, listed.bearing, listed.dungeon, bonus);
        String why = takeBlocker(p, o);
        if (why != null) {
            p.sendOverlayMessage(Component.literal(why).withStyle(ChatFormatting.RED));
            return false;
        }
        UUID h = Claims.hospitalOf(p);
        ServerLevel level = server.overworld();
        BlockPos core = Claims.coreOf(h).pos();
        BlockPos zone = o.dungeon == null ? pickZone(level, h, core, o) : findDungeon(core, o.dungeon);
        if (zone == null) {
            boolean taken = o.dungeon != null && nearestStructure(core, o.dungeon) != null;
            p.sendOverlayMessage(Component.literal(o.dungeon == null ? "Dispatch couldn't find a free address (only ocean out there?). Try another call."
                    : taken ? "Another team is already on a call at the " + o.dungeon.where + ", and there's no other one nearby. Try again later."
                    : "Dispatch couldn't find a " + o.dungeon.where + " anywhere near. Try another call.").withStyle(ChatFormatting.RED));
            return false;
        }
        Active a = new Active(h, o, zone, o.dungeon == null ? Level.OVERWORLD : o.dungeon.dimension);
        if (o.dungeon != null) a.site = Site.around(server.getLevel(o.dungeon.dimension), zone);
        signUp(a, p);
        List<ServerPlayer> busy = new ArrayList<>();
        for (ServerPlayer m : level.getEntitiesOfClass(ServerPlayer.class, p.getBoundingBox().inflate(16), m -> m != p && Claims.isMember(m, h))) {
            if (callOf(m) == null) a.party.add(m.getUUID());
            else busy.add(m);
        }
        CALLS.put(a.id, a);
        if (o.dungeon == null) CallPlaces.remember(server, h, zone);
        else CallPlaces.rememberZwart(server, h, today());
        startHelpers(a);
        OFFERS.getOrDefault(h, new ArrayList<>()).remove(listed);
        level.playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 1f, 0.8f);
        for (ServerPlayer m : partyOnline(a)) {
            m.sendSystemMessage(Component.literal("━━━ " + o.title() + " ━━━").withStyle(o.triage.color, ChatFormatting.BOLD));
            m.sendSystemMessage(Component.literal("📟 " + o.twist() + ": " + (o.dungeon == null ? o.modifier.description : o.dungeon.description)).withStyle(ChatFormatting.GRAY));
            m.sendSystemMessage(Component.literal("📍 Address: X " + zone.getX() + (a.dim == Level.NETHER ? ", Y " + zone.getY() : "") + ", Z " + zone.getZ()
                    + (a.dim == Level.OVERWORLD ? " (" + distanceText(m, zone) + "). Follow the smoke." : " in " + o.dungeon.dimensionName() + ". Follow the smoke once you're there."))
                    .withStyle(ChatFormatting.AQUA));
            m.sendSystemMessage(Component.literal("Everything you earn out there is loot that only counts at home. Die, and it's on the floor for whoever finds it.")
                    .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            m.sendSystemMessage(Component.literal((a.dim == Level.OVERWORLD ? "🚑 Not in the mood to walk?" : "🚑 No portal?") + " Call the MUG at the Spoedbord ("
                    + Wallet.format(MugRide.price(m, toMap(a), MugRide.Ride.MUG)) + " for the whole team).").withStyle(ChatFormatting.AQUA));
            title(m, Component.literal(o.dungeon == null ? "🚑 " + o.triage.displayName.toUpperCase(java.util.Locale.ROOT) + " CALL" : "☠ CODE ZWART").withStyle(o.triage.color),
                    Component.literal(o.twist()).withStyle(ChatFormatting.GRAY));
        }
        for (ServerPlayer m : busy) m.sendSystemMessage(Component.literal("📟 " + p.getPlainTextName() + " took another call: " + o.triage.displayName + ", " + o.twist()
                + ". You're on your own call. Rather go along? Click theirs on the Spoedbord.").withStyle(ChatFormatting.AQUA));
        HospiMC.LOGGER.info("{} took a {} call ({}) at {}", p.getPlainTextName(), o.triage, o.modifier, zone);
        return true;
    }

    /** The helpers the team booked come along, unless there are too many real colleagues. */
    private static void startHelpers(Active a) {
        Helpers.start(a.hospital, a.id, a.party, a.offer.triage.ordinal());
        Students.start(a.party, a.offer.triage.ordinal());
        if (a.party.size() > Helpers.MAX_TEAM) Helpers.team(a.id, a.party.size());   // two nearby: who knows if the other one comes along
    }

    /** True if this mob is a patient, mini-boss or chaser of this hospital's call. */
    public static boolean belongsTo(Entity e, UUID hospital) { 
        UUID id = callIdOf(e);
        Active a = id == null ? null : CALLS.get(id);
        return a != null && a.hospital.equals(hospital);
    }

    /** True if a zone at pos would overlap (or nearly touch) the zone of a call that is already running. */
    private static boolean overlapsCall(net.minecraft.resources.ResourceKey<Level> dim, BlockPos pos, int radius) {
        for (Active a : CALLS.values()) {
            double dx = a.zone.getX() - pos.getX(), dz = a.zone.getZ() - pos.getZ(), apart = a.radius() + radius + ZONE_GAP;
            if (a.dim == dim && dx * dx + dz * dz < apart * apart) return true;
        }
        return false;
    }

    /** Where the search for a structure starts (Nether: your hospital / 8). */
    private static BlockPos searchStart(BlockPos core, Dungeon d) {
        return d.dimension == Level.NETHER ? new BlockPos(core.getX() / 8, 64, core.getZ() / 8) : core;
    }

    private static BlockPos nearestStructure(BlockPos core, Dungeon d) {
        ServerLevel level = server.getLevel(d.dimension);
        return level == null ? null : structureNear(level, searchStart(core, d), d);
    }

    private static BlockPos structureNear(ServerLevel level, BlockPos from, Dungeon d) {
        var holder = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).get(d.structure);
        return holder.isEmpty() ? null : level.findNearestMapStructure(net.minecraft.core.HolderSet.direct(holder.get()), from, 100, false);
    }

    /**
     * The nearest structure of this dungeon's kind where nobody else is on a call. The game only finds the nearest one,
     * so when that one is taken we search again from points around it, ever further away. Null if there is none nearby.
     */
    private static BlockPos findDungeon(BlockPos core, Dungeon d) {
        ServerLevel level = server.getLevel(d.dimension);
        BlockPos nearest = nearestStructure(core, d);
        if (nearest == null) return null;
        BlockPos found = overlapsCall(d.dimension, nearest, DUNGEON_RADIUS) ? null : nearest;
        for (int ring : new int[]{600, 1500, 3000}) {
            if (found != null) break;
            for (int i = 0; i < 8; i++) {
                double angle = i * Math.PI / 4;
                BlockPos other = structureNear(level, nearest.offset((int) (Math.cos(angle) * ring), 0, (int) (Math.sin(angle) * ring)), d);
                if (other == null || overlapsCall(d.dimension, other, DUNGEON_RADIUS)) continue;
                if (found == null || other.distSqr(nearest) < found.distSqr(nearest)) found = other;
            }
        }
        if (found == null) return null;
        // The call is about the whole building, so aim for the middle of it.
        Site site = Site.startingAt(level, found, d.kind);
        return site == null ? null : site.zone();
    }

    /** Somewhere on dry land, preferably where this hospital hasn't been lately. Null if it's all ocean, or taken. */
    private static BlockPos pickZone(ServerLevel level, UUID hospital, BlockPos core, Offer o) {
        for (BlockPos p : CallPlaces.candidates(core, o.bearing, o.triage.minDist, o.triage.maxDist, CallPlaces.last(server, hospital), level.getRandom())) {
            if (Claims.ownerAt(level, p) != null) continue;   // not in somebody's base
            if (overlapsCall(Level.OVERWORLD, p, ZONE_RADIUS)) continue;   // nor on another call
            level.getChunk(p.getX() >> 4, p.getZ() >> 4);
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p);
            if (!level.getBlockState(top.below()).getFluidState().isEmpty() || top.getY() <= level.getMinY() + 1) continue;
            return top;
        }
        return null;
    }

    /** The call p has a say in: their own, or the only one of their hospital. */
    private static Active ownCall(ServerPlayer p) {
        Active a = callOf(p);
        if (a != null || STRAGGLERS.containsKey(p.getUUID())) return a;   // still on their way home from the last one: not theirs to cancel
        List<Active> all = callsOf(Claims.hospitalOf(p));
        return all.size() == 1 ? all.getFirst() : null;
    }

    /** True if p can call off a running call. */
    public static boolean canAbandon(ServerPlayer p) { return ownCall(p) != null; }

    /** Gives up the call p is on, or else the only one of their hospital. */
    public static boolean abandon(ServerPlayer p) {
        Active a = ownCall(p);
        if (a == null) return false;
        end(a, "📟 " + p.getPlainTextName() + " cancelled the call. Dispatch is not amused.", ChatFormatting.GRAY);
        return true;
    }

    /** The hospital is gone for good: its call is over and its board is empty. */
    static void forget(UUID hospital) {
        for (Active a : callsOf(hospital)) end(a, "📟 Call cancelled: your hospital doesn't exist any more.", ChatFormatting.GRAY);
        OFFERS.remove(hospital);
        OFFER_DAY.remove(hospital);
        OFFER_LEVEL.remove(hospital);
        OFFER_UNSEEN.remove(hospital);
        CallPlaces.forget(server, hospital);
    }

    // ───────────────────────────── events ─────────────────────────────

    public static void init() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> { if (entity instanceof AbstractCubeMob cube) toughenSplit(cube); });
        CallPlaces.init();
        CallBuilding.init();
        CommandRegistrationCallback.EVENT.register((d, ctx, sel) -> registerCommand(d));

        ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> !fromOutside(victim, source));
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (!(entity.level() instanceof ServerLevel level)) return;
            if (entity instanceof ServerPlayer p) { onPartyDeath(p); return; }
            UUID id = callIdOf(entity);
            if (id == null) return;
            Active a = CALLS.get(id);
            ServerPlayer killer = Helpers.killer(source, entity);   // a helper's kills are their employer's
            boolean byPlayer = killer != null;
            Helpers.patientDied(entity);
            Students.patientDied(entity);
            if (entity.entityTags().contains(BOSS_TAG)) {
                if (a != null && entity.getUUID().equals(a.boss)) onBossDeath(level, a, entity, byPlayer);
                return;
            }
            if (!byPlayer || entity.entityTags().contains(BACKUP_TAG)) return;
            if (entity.entityTags().contains(CHASER_TAG)) { MobRewards.pay(killer, MobRewards.XP); chaserLoot(level, entity); return; }
            callMobLoot(level, entity, a == null ? Modifier.NONE : a.offer.modifier, killer,
                    a == null ? 0 : a.offer.extraPct(), a == null ? 0 : a.offer.triage.ordinal());
            MobRewards.pay(killer, a == null ? MobRewards.XP : a.offer.triage.patientXp);
            if (a != null && a.stage == Stage.FIGHT) {
                a.kills++;
                SpecialCall special = SpecialCall.of(a.offer.modifier);
                if (special != null && special.getsUp(entity)) SpecialCall.gotUp(patient(level, a, killer, entity.blockPosition()));
            }
        });

        // Flu season: the patients cough on you. On some special calls they do worse.
        ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, taken, blocked) -> {
            if (blocked || taken <= 0 || !(victim instanceof ServerPlayer p) || source.getEntity() == null) return;
            UUID id = callIdOf(source.getEntity());
            Active a = id == null ? null : CALLS.get(id);
            SpecialCall special = a == null ? null : SpecialCall.of(a.offer.modifier);
            if (special != null) special.hurt(p);
            if (a != null && a.offer.modifier == Modifier.FLU_SEASON && p.getRandom().nextFloat() < 0.3f && !p.hasEffect(ModEffects.IMMUNITY))
                p.addEffect(new MobEffectInstance(ModEffects.INFECTION, 200, 0));
        });
    }

    /** The id of the call this mob belongs to, also when that is over; null for anything else. */
    private static UUID callIdOf(Entity e) {
        for (String t : e.entityTags()) if (t.startsWith(OF_TAG)) {
            try { return UUID.fromString(t.substring(OF_TAG.length())); } catch (IllegalArgumentException ex) { return null; }
        }
        return null;
    }

    /** True if this mob belongs to a call that is still going on (see Leftovers). */
    static boolean isRunning(Mob mob) {
        UUID id = callIdOf(mob);
        Active a = id == null ? null : CALLS.get(id);
        if (a == null || a.stage == Stage.EXTRACT && leavesWithBoss(mob)) return false;
        return !mob.entityTags().contains(BOSS_TAG) || mob.getUUID().equals(a.boss);
    }

    private static void pop(ServerLevel level, Entity at, Item item, int count) {
        if (count > 0) Block.popResource(level, at.blockPosition(), new ItemStack(item, count));
    }

    private static void chance(ServerLevel level, Entity at, float chance, Item item, int min, int max) {
        RandomSource r = level.getRandom();
        if (r.nextFloat() < chance) pop(level, at, item, min + r.nextInt(max - min + 1));
    }

    /** A patient treated on a call: much better loot than a random mob in the wild. */
    private static void callMobLoot(ServerLevel level, LivingEntity e, Modifier mod, ServerPlayer killer, int extraPct, int triageLevel) {
        float bonus = 1f + (mod.rewardPct + extraPct) / 100f + nl.hospimc.gear.Gear.callLootBonus(killer);
        // A rare trinket a patient "forgot" (better ones on harder calls).
        if (level.getRandom().nextFloat() < 0.02f * bonus) pop(level, e, nl.hospimc.gear.Gear.rollTrinket(level.getRandom(), Math.min(3, triageLevel)), 1);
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

    /** Chance that a boss who throws the Boron & Boulpaep also drops it. Very rare on purpose, and never on the easy calls. */
    static float boronChance(Triage t) {
        return switch (t) {
            case GROEN, GEEL -> 0f;
            case ORANJE -> 0.05f;
            case ROOD, ZWART -> 0.10f;
        };
    }

    private static void put(List<ItemStack> loot, Item item, int count) {
        if (count > 0) loot.add(new ItemStack(item, count));
    }

    /** The mini-boss is down: everything it leaves behind goes in one chest (see {@link LootChest}). */
    private static void onBossDeath(ServerLevel level, Active a, LivingEntity boss, boolean byPlayer) {
        if (a.bossBar != null) a.bossBar.removeAllPlayers();
        a.bossBar = null;
        if (!byPlayer) {   // fell in lava, killed by a creeper...: still counts, but no tip
            level.getServer().getPlayerList().broadcastSystemMessage(Component.literal("💀 " + boss.getName().getString() + " met an unfortunate accident.").withStyle(ChatFormatting.GRAY), false);
        }
        Triage t = a.offer.triage;
        float bonus = 1f + a.offer.rewardPct() / 100f;
        RandomSource r = level.getRandom();
        List<ItemStack> loot = new ArrayList<>();
        put(loot, ModItems.ERELOONNOTA, Math.round(t.bossNotas * bonus));
        put(loot, ModItems.CASUSVERSLAG, t.bossReports);
        put(loot, ModItems.PATIENT_FILE, 1 + t.ordinal());
        if (t.ordinal() >= Triage.ORANJE.ordinal() && t != Triage.ZWART && r.nextFloat() < 0.35f) put(loot, ModItems.TRAINING_POSITION, 1);
        if (t == Triage.ROOD && r.nextFloat() < 0.20f) put(loot, ModItems.RIZIV_NUMBER, 1);
        if (a.bossSpec().power >= 2 && r.nextFloat() < boronChance(t)) put(loot, ModItems.DE_BORON, 1);
        for (Valuables v : a.bossSpec().valuables) put(loot, v.item.get(), v.min + r.nextInt(v.max - v.min + 1));
        // Trinkets and backpacks: the boss always has something in its pockets on the harder calls.
        float[] trinketChance = {0.5f, 0.7f, 0.9f, 1f, 1f};
        if (r.nextFloat() < trinketChance[Math.min(4, t.ordinal())]) put(loot, nl.hospimc.gear.Gear.rollTrinket(r, t.ordinal()), 1);
        if (r.nextFloat() < trinketChance[Math.min(4, t.ordinal())] / 2) put(loot, nl.hospimc.gear.Gear.rollOddArmor(r, t.ordinal()), 1);
        if (t == Triage.ZWART) put(loot, nl.hospimc.gear.Gear.rollTrinket(r, 4), 1);
        if (t.ordinal() >= Triage.GEEL.ordinal() && r.nextFloat() < 0.15f) put(loot, ModItems.ORGAANKOELBOX, 1);
        if ((t == Triage.ROOD && r.nextFloat() < 0.10f) || (t == Triage.ZWART && r.nextFloat() < 0.30f)) put(loot, ModItems.MUG_RUGZAK, 1);
        if (a.offer.modifier == Modifier.CHIMNEY) Kerstwacht.loot(loot, r);
        if (a.offer.dungeon != null) {
            // The best loot in the game: ultimate weapons (each still only usable by its own class) and key items.
            if (r.nextFloat() < 0.15f) put(loot, ModItems.ULTIMATES.get(r.nextInt(ModItems.ULTIMATES.size())), 1);
            if (r.nextFloat() < 0.40f) put(loot, ModItems.RIZIV_NUMBER, 1);
            put(loot, ModItems.TRAINING_POSITION, 1);
            put(loot, ModItems.ADRENALINE, 2 + r.nextInt(3));
        }
        BlockPos chest = LootChest.leave(level, boss, loot);
        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, boss.getX(), boss.getY() + 1, boss.getZ(), 40, 0.6, 1, 0.6, 0.3);

        for (ServerPlayer m : partyOnline(a)) if (inZone(m, a)) Advancements.bossDown(m, a.bossSpec().name);
        // Everyone who was there in the last minute, so a step outside the zone at the wrong moment costs nothing.
        for (ServerPlayer m : partyOnline(a)) if (a.lastInZone.containsKey(m.getUUID())) {
            Career.set(m, Career.get(m).addXp(t.clearXp));
            m.sendSystemMessage(Component.literal("🎓 Call cleared: +" + t.clearXp + " Career XP").withStyle(ChatFormatting.GREEN));
        }

        a.stage = Stage.EXTRACT;
        if (a.site != null) {
            a.site.open();
            if (SiteLock.unlock(a.site, a.hospital)) a.say("🔓 " + a.site.kind.displayName + " is open to your hospital from now on. This one, that is.", ChatFormatting.GREEN);
        }
        mobsOf(level, a, Calls::leavesWithBoss).forEach(Mob::discard);
        for (ServerPlayer m : partyOnline(a)) {
            if (inZone(m, a)) title(m, Component.literal(a.offer.dungeon != null ? "CODE ZWART CLEARED" : "CALL CLEARED").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
                    Component.literal((chest == null ? "Grab the loot" : "Empty the loot chest") + ", your ride home is free").withStyle(ChatFormatting.YELLOW));
            m.sendSystemMessage(Component.literal("✔ " + a.bossSpec().name + " is down. " + (chest == null ? "Pick up the loot" : "Empty the chest at " + chest.getX() + ", " + chest.getY() + ", " + chest.getZ()) + " and bring the loot to " + Hospital.name(a.hospital)
                    + ". Nothing counts until you're home.").withStyle(ChatFormatting.GREEN));
            m.sendSystemMessage(Component.literal("🚑 The ambulance takes you home for free, loot and all. Ready? ").withStyle(ChatFormatting.AQUA)
                    .append(Ambulance.homeButton()).append(Component.literal(" or /call home").withStyle(ChatFormatting.GRAY)));
        }
        // Tell the whole server: rivals can come hunting.
        int fuzz = 64;
        int ax = Math.round(a.zone.getX() / (float) fuzz) * fuzz, az = Math.round(a.zone.getZ() / (float) fuzz) * fuzz;
        level.getServer().getPlayerList().broadcastSystemMessage(Component.literal("📡 Police scanner: a team from " + Hospital.name(a.hospital)
                + " just cleared a " + (a.offer.dungeon != null ? a.offer.dungeon.displayName + " call (Code Zwart!)" : t.displayName + " call") + " near X " + ax + ", Z " + az + " and is packing up the loot...").withStyle(ChatFormatting.GOLD), false);
    }

    private static final String STRETCHER = "🚑 You were carried out on a stretcher. Whatever you carried is lying where you fell.";

    private static void onPartyDeath(ServerPlayer p) {
        if (STRAGGLERS.remove(p.getUUID()) != null)
            p.sendSystemMessage(Component.literal(STRETCHER).withStyle(ChatFormatting.RED));
        for (Active a : List.copyOf(CALLS.values())) {
            if (!a.party.remove(p.getUUID())) continue;
            Helpers.finish(p.getUUID(), "\"They're gone. Who signs my timesheet now?\"");
            ServerBossEvent bar = a.bars.remove(p.getUUID());
            if (bar != null) bar.removeAllPlayers();
            p.sendSystemMessage(Component.literal(STRETCHER).withStyle(ChatFormatting.RED));
            for (ServerPlayer m : partyOnline(a)) m.sendSystemMessage(Component.literal("☠ " + p.getPlainTextName() + " went down on the call! Their loot is up for grabs.").withStyle(ChatFormatting.RED));
            if (a.party.isEmpty()) end(a, "📟 Call failed: the whole team is in the ICU. The patients write a bad Google review.", ChatFormatting.RED);
        }
    }

    // ───────────────────────────── tick ─────────────────────────────

    public static void tick(MinecraftServer s) {
        Chimney.tickStray();
        CallBuilding.tick(s);
        LootChest.tick(s);
        if (s.getTickCount() % 5 == 0) for (Active a : List.copyOf(CALLS.values())) lockRoom(a);
        if (s.getTickCount() % 20 != 0) return;
        tickStragglers();
        for (Active a : List.copyOf(CALLS.values())) {
            ServerLevel level = s.getLevel(a.dim);
            if (level != null) tickCall(level, a);
        }
    }

    private static void tickCall(ServerLevel level, Active a) {
        long now = level.getGameTime();

        // Hospital members who walk into the zone join the call, also while everybody on it is offline. Not if they are on another one: they may just be passing by.
        List<UUID> joined = new ArrayList<>();
        if (a.stage != Stage.EXTRACT) {
            for (ServerPlayer p : level.players()) {
                if (!a.party.contains(p.getUUID()) && Claims.isMember(p, a.hospital) && inZone(p, a)) {
                    if (onCall(p)) {
                        if (leaveBlocker(p) == null && a.invited.add(p.getUUID())) p.sendSystemMessage(Component.literal("📟 This is your colleagues' call. Staying to help? ").withStyle(ChatFormatting.AQUA).append(joinButton()));
                        continue;
                    }
                    a.party.add(p.getUUID());
                    joined.add(p.getUUID());
                    p.sendSystemMessage(Component.literal("📟 You joined your hospital's call.").withStyle(ChatFormatting.AQUA));
                }
            }
        }
        List<ServerPlayer> online = partyOnline(a);
        if (online.isEmpty()) {
            if (a.offlineSince < 0) a.offlineSince = now;
            else if (now - a.offlineSince > OFFLINE_LIMIT) end(a, null, null);
            return;
        }
        a.offlineSince = -1;

        // Smoke signal over the address, so you can find it.
        if (a.stage != Stage.EXTRACT && level.isLoaded(a.zone)) {
            BlockPos smoke = a.building == null ? a.zone : a.building.top();
            level.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, smoke.getX() + 0.5, smoke.getY() + 1, smoke.getZ() + 0.5, 4, 0.3, 2, 0.3, 0.02);
        }

        List<ServerPlayer> inZone = online.stream().filter(p -> inZone(p, a)).toList();
        if (!a.builtUp && a.stage == Stage.TRAVEL) {
            if (a.offer.dungeon != null) a.builtUp = true;
            else if (!inZone.isEmpty() || CallBuilding.isReady(level, a.zone)) {
                a.builtUp = true;
                a.building = CallBuilding.putUp(level, a.zone, CallBuilding.Kind.of(a.offer.modifier, level.getRandom()));
            }
        }
        if (a.offer.modifier == Modifier.CHIMNEY && a.builtUp && (a.stage == Stage.TRAVEL || a.stage == Stage.FIGHT) && level.isPositionEntityTicking(a.zone)) {
            if (a.chimney == null) a.chimney = new Chimney(level, a.building == null ? a.zone : a.building.chimney());
            a.chimney.tick(inZone);
        }
        if (a.stage != Stage.EXTRACT) for (ServerPlayer p : inZone) if (a.showedUp.add(p.getUUID())) Burnout.onCallStarted(p);
        int before = a.killsNeeded();
        a.updateTeam(inZone, now);
        if (a.stage != Stage.EXTRACT) {
            Helpers.start(a.hospital, a.id, joined, a.offer.triage.ordinal());
            Students.start(joined, a.offer.triage.ordinal());
            a.countHands();   // before anyone is sent home because a colleague walked in
            Helpers.team(a.id, a.teamSize());
        }
        if (a.stage == Stage.FIGHT && a.killsNeeded() != before) {
            for (ServerPlayer p : online) p.sendOverlayMessage(Component.literal("👥 Team of " + a.teamSize() + ": " + a.killsNeeded() + " patients to treat").withStyle(ChatFormatting.AQUA));
        }
        switch (a.stage) {
            case TRAVEL -> {
                if (!inZone.isEmpty()) {
                    a.stage = Stage.FIGHT;
                    a.fightStart = now;
                    if (a.site != null) {
                        a.site.rebuild();
                        a.site.reset();
                        say(online, "🚨 You've arrived. " + a.site.arrival(), ChatFormatting.RED);
                    } else for (ServerPlayer p : online) p.sendSystemMessage(Component.literal("🚨 You've arrived. Treat " + a.killsNeeded() + " patients!").withStyle(ChatFormatting.RED));
                }
            }
            case FIGHT -> {
                zoneEffects(a, inZone);
                understaffed(level, a, inZone);
                if (!inZone.isEmpty()) {   // the mini-boss waits for somebody to come back too
                    if (a.site != null) {
                        gather(level, a, inZone);
                        a.site.tick(a, inZone, now);
                    }
                    else if (a.kills >= a.killsNeeded()) spawnBoss(level, a, inZone.getFirst());
                    else {
                        SpecialCall special = SpecialCall.of(a.offer.modifier);
                        ServerPlayer noisy = special == null ? null : special.tick(inZone, now / 20, a.building);
                        if (noisy != null) patientNear(level, a, noisy);
                        waves(level, a, inZone, waveCap(a));
                    }
                }
                if (now - a.fightStart > a.timeLimit()) end(a, "📟 Call timed out. The patients went to the hospital across the street.", ChatFormatting.RED);
            }
            case BOSS -> {
                zoneEffects(a, inZone);
                understaffed(level, a, inZone);
                tickBoss(level, a, online);
                if (a.offer.modifier == Modifier.LAWYERS_ON_SITE) chasers(level, a, inZone);
                if (now - a.fightStart > a.timeLimit()) end(a, "📟 Call timed out. The mini-boss filed a complaint and left.", ChatFormatting.RED);
            }
            case EXTRACT -> {
                ServerPlayer first = firstHome(a, online);
                if (first != null) finish(a, first, online);
            }
        }
        if (CALLS.containsKey(a.id)) updateBars(a);
    }

    /** Within the zone's radius, horizontally (structures are tall, ancient cities deep), in the zone's dimension. */
    private static boolean inZone(ServerPlayer p, Active a) {
        if (p.level().dimension() != a.dim || p.isSpectator() || !p.isAlive()) return false;
        double dx = p.getX() - a.zone.getX() - 0.5, dz = p.getZ() - a.zone.getZ() - 0.5;
        return dx * dx + dz * dz < a.radius() * a.radius();
    }

    public static boolean isHome(ServerPlayer p, UUID hospital) {
        return hospital != null && hospital.equals(Claims.ownerAt(p.level(), p.blockPosition()));
    }

    private static final net.minecraft.resources.Identifier UNDERSTAFFED = HospiMC.id("understaffed");
    /** For every pair of hands missing on a Code Zwart: how much harder and faster everybody there is. */
    public static final int UNDERSTAFFED_DAMAGE_PCT = 5, UNDERSTAFFED_SPEED_PCT = 5;

    /** A Code Zwart with too few people: the patients and the mini-boss notice. */
    private static void understaffed(ServerLevel level, Active a, List<ServerPlayer> inZone) {
        if (a.offer.dungeon == null || inZone.isEmpty()) return;
        int missing = a.missingHands();
        for (Mob m : level.getEntitiesOfClass(Mob.class, new net.minecraft.world.phys.AABB(a.zone).inflate(a.radius() + 24, 256, a.radius() + 24), m -> m.entityTags().contains(a.tag()))) {
            understaffed(m, Attributes.ATTACK_DAMAGE, missing * UNDERSTAFFED_DAMAGE_PCT / 100.0);
            understaffed(m, Attributes.MOVEMENT_SPEED, missing * UNDERSTAFFED_SPEED_PCT / 100.0);
        }
        if (missing == a.understaffed) return;
        say(inZone, missing == 0 ? "👥 Fully staffed. The patients calm down a little." : "⚠ Understaffed: " + missing + (missing == 1 ? " pair" : " pairs") + " of hands short. Everybody here hits "
                + missing * UNDERSTAFFED_DAMAGE_PCT + "% harder and walks " + missing * UNDERSTAFFED_SPEED_PCT + "% faster.", missing == 0 ? ChatFormatting.GREEN : ChatFormatting.RED);
        a.understaffed = missing;
    }

    private static void understaffed(Mob m, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> what, double more) {
        var value = m.getAttribute(what);
        if (value == null) return;
        if (more == 0) value.removeModifier(UNDERSTAFFED);
        else value.addOrUpdateTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(UNDERSTAFFED, more, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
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
        if (a.offer.dungeon != null) return a.offer.dungeon.pool.get();
        SpecialCall special = SpecialCall.of(a.offer.modifier);
        if (special != null) return special.pool.get();
        if (a.offer.modifier == Modifier.PEDIATRIC_OUTBREAK) return List.of(EntityTypes.ZOMBIE);
        List<EntityType<? extends Mob>> l = new ArrayList<>(List.of(EntityTypes.ZOMBIE, EntityTypes.ZOMBIE, EntityTypes.SKELETON, EntityTypes.HUSK));
        if (a.offer.modifier == Modifier.HYPOCHONDRIAC_CONVENTION) l.addAll(List.of(EntityTypes.SILVERFISH, EntityTypes.SILVERFISH));
        if (a.offer.triage.ordinal() >= 1) l.addAll(List.of(EntityTypes.SPIDER, EntityTypes.STRAY));
        if (a.offer.triage.ordinal() >= 2) l.addAll(List.of(EntityTypes.ZOMBIE_VILLAGER, EntityTypes.CAVE_SPIDER, EntityTypes.BOGGED));
        if (a.offer.triage.ordinal() >= 3) l.addAll(List.of(EntityTypes.VINDICATOR, EntityTypes.WITHER_SKELETON, EntityTypes.PILLAGER));
        return l;
    }

    /** How many patients can be around at once. */
    private static int waveCap(Active a) { return 5 + a.offer.triage.ordinal() * 2 + (a.offer.modifier == Modifier.FULL_MOON ? 4 : 0); }

    /** The same, once the team has treated its share for this step of a Code Zwart: the rest waits for the next rooms, but it never gets quiet. */
    private static final int TRICKLE = 6;

    private static void waves(ServerLevel level, Active a, List<ServerPlayer> inZone, int cap) {
        int every = a.offer.modifier == Modifier.FULL_MOON ? 3 : 6;
        if ((level.getGameTime() / 20) % every != 0) return;
        int alive = level.getEntitiesOfClass(Mob.class, new net.minecraft.world.phys.AABB(a.zone).inflate(a.radius() + 24, 256, a.radius() + 24),
                m -> m.isAlive() && m.entityTags().contains(a.tag())).size();
        if (alive >= cap) return;
        RandomSource r = level.getRandom();
        int n = Math.min(cap - alive, a.offer.triage.waveSize + (a.offer.modifier == Modifier.HYPOCHONDRIAC_CONVENTION ? 2 : 0));
        for (int i = 0; i < n; i++) {
            patientNear(level, a, inZone.get(r.nextInt(inZone.size())));
        }
        if (n > 0) for (ServerPlayer p : inZone) p.playSound(SoundEvents.NOTE_BLOCK_PLING.value(), 0.6f, 1.8f);
    }

    /** A patient who doesn't get to the team: for how many seconds already, and where they were at the start. */
    private record Behind(int seconds, net.minecraft.world.phys.Vec3 since) {}

    /** Further than this from everybody, or on another floor, is another room. */
    private static final int ROOM = 18, FLOOR = 4, REACH = 4;
    /** Seconds before a patient follows: from another room, and from around the corner or a spot they don't move from (they may just be on their way). */
    private static final int FOLLOW_FAR = 3, FOLLOW_NEAR = 12;
    /** How many come after the team in one second, so a new room fills up but not all at once. */
    private static final int FOLLOW_AT_ONCE = 4;

    /**
     * On a Code Zwart the patients move along with the team: whoever is left behind in another room, or stuck there, turns up in the room the team is in,
     * just as healthy or wounded as they were. Otherwise they fill up the number of patients that can be around while the next rooms stay empty.
     */
    private static void gather(ServerLevel level, Active a, List<ServerPlayer> inZone) {
        List<ServerPlayer> inside = inZone.stream().filter(p -> a.site.closed().isInside(p.blockPosition())).toList();
        Map<UUID, Behind> behind = new HashMap<>();
        List<Mob> follow = new ArrayList<>();
        if (!inside.isEmpty()) for (Mob m : mobsOf(level, a, m -> !m.entityTags().contains(BOSS_TAG))) {
            boolean fighting = m.getLastHurtByMob() != null && m.tickCount - m.getLastHurtByMobTimestamp() < 100;   // also through a wall, by a Radioloog
            if (fighting || Helpers.near(m, a.id)) continue;
            Behind was = a.leftBehind.getOrDefault(m.getUUID(), new Behind(0, m.position()));
            boolean seen = inZone.stream().anyMatch(p -> p.distanceToSqr(m) < 48 * 48 && p.hasLineOfSight(m));
            // In sight, but on a roof or behind a railing: nobody gets to them and they get to nobody.
            if (seen && (m.position().distanceToSqr(was.since) > 2 || inZone.stream().anyMatch(p -> p.distanceToSqr(m) < REACH * REACH))) continue;
            boolean near = seen || inZone.stream().anyMatch(p -> p.distanceToSqr(m) < ROOM * ROOM && Math.abs(p.getY() - m.getY()) < FLOOR);
            behind.put(m.getUUID(), new Behind(was.seconds + 1, was.since));
            if (was.seconds + 1 >= (near ? FOLLOW_NEAR : FOLLOW_FAR)) follow.add(m);
        }
        a.leftBehind = behind;
        for (Mob m : follow.subList(0, Math.min(FOLLOW_AT_ONCE, follow.size()))) {
            ServerPlayer to = inside.stream().min(java.util.Comparator.comparingInt(p -> mobsOf(level, a, o -> o.distanceToSqr(p) < ROOM * ROOM).size())).orElseThrow();
            BlockPos at = a.site.sameRoom(to, headroom(m.getType()));
            if (at == null) continue;
            m.stopRiding();
            m.getNavigation().stop();
            m.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            m.setTarget(to);
            level.sendParticles(ParticleTypes.CLOUD, m.getX(), m.getY() + 0.8, m.getZ(), 8, 0.3, 0.5, 0.3, 0.02);
        }
    }

    private static void patientNear(ServerLevel level, Active a, ServerPlayer target) {
        BlockPos pos = a.site != null ? a.site.patientSpot(target, level.getRandom()) : a.building != null ? a.building.patientSpot(target) : Spawning.surfaceNear(level, target.blockPosition(), 10, 20);
        if (pos != null) patient(level, a, target, pos);
    }

    /** One patient of this call, as tough as its triage colour says. */
    private static Mob patient(ServerLevel level, Active a, ServerPlayer target, BlockPos pos) {
        List<EntityType<? extends Mob>> pool = pool(a), fitting = pool.stream().filter(t -> hasHeadroom(level, pos, headroom(t))
                && (a.building == null || level.noCollision(t.getSpawnAABB(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5)))).toList();   // a spider next to a wall sticks in it
        if (!fitting.isEmpty()) pool = fitting;
        Mob mob = pool.get(level.getRandom().nextInt(pool.size())).create(level, EntitySpawnReason.EVENT);
        if (mob == null) return null;
        mob.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.EVENT, null);
        SpecialCall special = SpecialCall.of(a.offer.modifier);
        if (mob instanceof Zombie z) z.setBaby(a.offer.modifier == Modifier.PEDIATRIC_OUTBREAK || special != null && special.isToddler(level.getRandom()));
        toughen(mob, a);
        if (a.site != null) {
            set(mob, Attributes.FOLLOW_RANGE, 48);   // the building is bigger than they can normally see
            fitDoors(mob);
        }
        mob.setHealth(mob.getMaxHealth());
        ThemedMobs.addEventPatient(level, mob);   // gets its hospital name here
        mob.addTag(TAG);
        mob.addTag(a.tag());
        mob.setPersistenceRequired();
        mob.setTarget(target);
        if (special != null) special.prepare(mob);
        xray(mob, a);
        return mob;
    }

    /** The doors in our buildings are 2 blocks high: whoever is taller by nature (wither skeletons) is made to fit, or they'd be stuck in the first room. */
    private static void fitDoors(Mob mob) {
        double height = mob.getType().getHeight();
        if (height > 2) scale(mob, Attributes.SCALE, 1.99 / height);
    }

    /**
     * Monsters with an axe on a Code Zwart: the axe's own damage (8 for a vindicator, 6 for a piglin brute) comes on top of what the colour multiplies,
     * so with the normal number they hit as hard as the mini-boss. With this one a vindicator does 18 and a brute 20.
     */
    private static final double ZWART_AXE_DAMAGE = 2.0;

    /**
     * Two Code Zwart buildings are full of monsters that already hit very hard (axes, brutes, wither skeletons), so those get a fifth less on top.
     * The other three have nobody like that, so everybody there hits a quarter harder.
     */
    private static double patientDamage(Active a) {
        boolean brutes = a.offer.dungeon == Dungeon.INFECTIEZIEKTEN || a.offer.dungeon == Dungeon.VERZEKERINGSGENEESKUNDE;
        return a.offer.triage.dmgMult * (a.offer.dungeon == null ? 1 : brutes ? 0.8 : 1.25);
    }

    /** The health, damage and armor of this call's colour, on top of what the monster has of its own. */
    private static void toughen(Mob mob, Active a) {
        double hp = a.offer.triage.hpMult * (a.offer.modifier == Modifier.HYPOCHONDRIAC_CONVENTION ? 0.6 : 1.0);
        scale(mob, Attributes.MAX_HEALTH, hp);
        boolean axe = mob.getType() == EntityTypes.VINDICATOR || mob.getType() == EntityTypes.PIGLIN_BRUTE;
        scale(mob, Attributes.ATTACK_DAMAGE, axe && a.offer.triage == Triage.ZWART ? ZWART_AXE_DAMAGE : patientDamage(a));
        add(mob, Attributes.ARMOR, a.offer.triage.armorBonus);
        add(mob, Attributes.ARMOR_TOUGHNESS, a.offer.triage.armorBonus / 3.0);
        if (a.offer.triage.ordinal() >= 2) add(mob, Attributes.KNOCKBACK_RESISTANCE, 0.3);
    }

    /** A magma cube that splits makes new small ones: still patients of the call, but with the plain health of their size. */
    private static void toughenSplit(AbstractCubeMob cube) {
        AttributeInstance hp = cube.getAttribute(Attributes.MAX_HEALTH);
        if (!cube.entityTags().contains(TAG) || hp == null || hp.getBaseValue() > cube.getSize() * cube.getSize()) return;   // not ours, or already done
        for (Active a : CALLS.values()) if (cube.entityTags().contains(a.tag())) {
            toughen(cube, a);
            cube.setHealth(cube.getMaxHealth());
            return;
        }
    }

    /** Somebody who comes to help the mini-boss of a Code Zwart. */
    private static Mob friend(ServerLevel level, Active a, EntityType<? extends Mob> type, String name, BlockPos at, double health, Item held, Mob boss) {
        Mob m = Spawning.spawn(level, type, at, name, health * a.offer.triage.hpMult, TAG);
        if (m == null) return null;
        if (m instanceof Zombie z) z.setBaby(false);
        if (held != null) m.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(held));
        scale(m, Attributes.ATTACK_DAMAGE, patientDamage(a));
        fitDoors(m);
        m.addTag(a.tag());
        m.setPersistenceRequired();
        if (boss.getTarget() != null) m.setTarget(boss.getTarget());
        return m;
    }

    private static final int BACKUP_FIRST = 20 * 5, BACKUP_EVERY = 20 * 15, BACKUP_HEALTH = 10;
    /** How many of them can be around at once, for every colleague there. */
    private static final int BACKUP_MAX = 2;

    /** The Barrier lets in a car now and then: for every colleague there, somebody gets out next to it. */
    private static void backup(ServerLevel level, Active a, Mob boss, List<ServerPlayer> online) {
        if (a.offer.dungeon != Dungeon.GERIATRIE) return;
        long now = level.getGameTime();
        boolean first = a.nextBackup == 0;
        if (first) a.nextBackup = now + BACKUP_FIRST;
        if (now < a.nextBackup) return;
        a.nextBackup = now + BACKUP_EVERY;
        int there = (int) online.stream().filter(p -> inZone(p, a) && p.distanceToSqr(boss) < 48 * 48).count();
        int n = Math.min(there, there * BACKUP_MAX - mobsOf(level, a, m -> m.entityTags().contains(BACKUP_TAG)).size());
        boolean came = false;
        for (int i = 0; i < n; i++) {
            BlockPos at = a.site == null ? spotNear(level, boss.blockPosition(), 2, 5) : a.site.inside(boss.blockPosition(), 2, 5);
            if (at == null) continue;
            Mob m = switch (level.getRandom().nextInt(3)) {
                case 0 -> friend(level, a, EntityTypes.ZOMBIE, "Traffic Warden", at, BACKUP_HEALTH, Items.PAPER, boss);
                case 1 -> friend(level, a, EntityTypes.HUSK, "Wheel Clamper", at, BACKUP_HEALTH, Items.IRON_CHAIN, boss);
                default -> friend(level, a, EntityTypes.ZOMBIE_VILLAGER, "Double-Parked Visitor", at, BACKUP_HEALTH, null, boss);
            };
            if (m == null) continue;
            m.addTag(BACKUP_TAG);
            if (!(m instanceof net.minecraft.world.entity.monster.zombie.ZombieVillager)) {   // the staff wear a vest you can see from level -5
                ItemStack vest = new ItemStack(Items.LEATHER_CHESTPLATE);
                vest.set(net.minecraft.core.component.DataComponents.DYED_COLOR, new net.minecraft.world.item.component.DyedItemColor(0xFFE600));
                m.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, vest);
            }
            level.sendParticles(ParticleTypes.CLOUD, at.getX() + 0.5, at.getY() + 0.8, at.getZ() + 0.5, 12, 0.3, 0.5, 0.3, 0.02);
            came = true;
        }
        if (!came) return;
        level.playSound(null, boss.blockPosition(), SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(), SoundSource.HOSTILE, 3f, 1.6f);
        if (a.backupSaid) return;
        a.backupSaid = true;
        a.say("☠ The Barrier: \"NEXT. CAR. PLEASE.\" It keeps letting people in. They leave when it's down.", ChatFormatting.DARK_PURPLE);
    }

    /**
     * Hostile mobs don't hurt a mini-boss and it doesn't hurt them, and on a Code Zwart the patients leave each other alone too.
     * Otherwise a stray arrow is enough to make a mini-boss turn round and fight its own patients.
     */
    public static boolean sameSide(LivingEntity victim, net.minecraft.world.damagesource.DamageSource source) {
        if (!(victim instanceof net.minecraft.world.entity.monster.Enemy) || !(source.getEntity() instanceof Mob by) || !(by instanceof net.minecraft.world.entity.monster.Enemy) || by == victim) return false;
        if (isBoss(victim) || isBoss(by)) return true;
        if (!victim.entityTags().contains(TAG) || !by.entityTags().contains(TAG)) return false;
        UUID id = callIdOf(by);
        Active a = id == null ? null : CALLS.get(id);
        return a != null && a.offer.dungeon != null && victim.entityTags().contains(a.tag());
    }

    private static boolean isBoss(Entity e) { return e.entityTags().contains(BOSS_TAG) || e.entityTags().contains(Place.BOSS_TAG); }

    // ── our own buildings: steps instead of just waves ──

    private static void say(List<ServerPlayer> to, String line, ChatFormatting color) {
        for (ServerPlayer p : to) p.sendSystemMessage(Component.literal(line).withStyle(color));
    }

    /**
     * Somebody clicked one of the blocks a Code Zwart call is about. False if there is no such call here: then the block does
     * what it always does.
     */
    public static boolean useSite(ServerPlayer p, BlockPos pos, Block block) {
        Active a = null;
        for (Active c : CALLS.values()) if (c.site != null && c.dim == p.level().dimension() && c.site.box.isInside(pos) && c.stage != Stage.TRAVEL && c.stage != Stage.EXTRACT) a = c;
        if (a == null) return false;
        String no = !a.party.contains(p.getUUID()) ? Claims.isMember(p, a.hospital) ? "This is your colleagues' call. Join it first: /call join" : "This one is taken by " + Hospital.name(a.hospital) + ". Please wait outside."
                : a.stage != Stage.FIGHT ? "Not now. Look behind you." : a.site.use(a, p, pos, block);
        if (no != null) p.sendOverlayMessage(Component.literal(no).withStyle(ChatFormatting.GOLD));
        return true;
    }

    /** The doors in a building without a call stay open (the building itself is locked), also when the server stopped halfway one. */
    public static void openStairs(ServerLevel level, BlockPos pos) {
        Site site = Site.around(level, pos);
        if (site != null) site.open();
    }

    /** True if p's hospital is on a call at this very building. */
    static boolean mayEnter(ServerPlayer p, Site site) {
        for (Active a : CALLS.values()) if (site.sameAs(a.site) && (a.party.contains(p.getUUID()) || Claims.isMember(p, a.hospital))) return true;
        return false;
    }

    /** True while a team is busy at this building and its boss isn't down yet. */
    static boolean busyAt(Site site) {
        for (Active a : CALLS.values()) if ((a.stage == Stage.FIGHT || a.stage == Stage.BOSS) && site.sameAs(a.site)) return true;
        return false;
    }

    /** Radiologisch technoloog perk: with a working Radiology department, call mobs and ambulance chasers show through walls. */
    private static void xray(Mob mob, Active a) {
        if (Rooms.working(a.hospital, Rooms.Room.RADIOLOGY) >= 2) mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, 20 * 60 * 5, 0, false, false));
    }

    /**
     * A spawn spot near center at about the same height: on a solid floor or in water, with room above.
     * For structure calls (caves, Nether, underwater), where the surface is the wrong place.
     */
    public static BlockPos spotNear(ServerLevel level, BlockPos center, int min, int max) { return spotNear(level, center, min, max, 2); }

    /** The same, for a mob that needs this many free blocks above the floor. */
    static BlockPos spotNear(ServerLevel level, BlockPos center, int min, int max, int headroom) {
        RandomSource r = level.getRandom();
        for (int i = 0; i < 16; i++) {
            double ang = r.nextDouble() * Math.PI * 2;
            int d = min + r.nextInt(Math.max(1, max - min + 1));
            int x = center.getX() + (int) Math.round(Math.cos(ang) * d), z = center.getZ() + (int) Math.round(Math.sin(ang) * d);
            for (int dy = 4; dy >= -6; dy--) {
                BlockPos pos = new BlockPos(x, center.getY() + dy, z);
                if (!level.isLoaded(pos)) break;
                var at = level.getBlockState(pos);
                var above = level.getBlockState(pos.above());
                boolean free = (at.isAir() || at.getFluidState().is(net.minecraft.tags.FluidTags.WATER) && at.getCollisionShape(level, pos).isEmpty())
                        && (above.isAir() || above.getFluidState().is(net.minecraft.tags.FluidTags.WATER) && above.getCollisionShape(level, pos.above()).isEmpty());
                boolean floor = level.getBlockState(pos.below()).isSolidRender() || at.getFluidState().is(net.minecraft.tags.FluidTags.WATER);
                if (free && floor && at.getFluidState().is(net.minecraft.tags.FluidTags.LAVA) == false && hasHeadroom(level, pos, headroom)) return pos;
            }
        }
        return null;
    }

    /** How many blocks high a spot must be for this mob: 3 for a wither skeleton, which suffocates under a ceiling that a zombie fits under. */
    static int headroom(EntityType<?> type) { return Mth.ceil(type.getHeight()); }

    /** Whether nothing solid hangs lower than this many blocks above the floor. The first two are up to whoever picked the spot. */
    private static boolean hasHeadroom(ServerLevel level, BlockPos pos, int headroom) {
        for (int y = 2; y < headroom; y++)
            if (!level.getBlockState(pos.above(y)).getCollisionShape(level, pos.above(y)).isEmpty()) return false;
        return true;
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

    /** What every colleague after the first adds to the mini-boss's health. */
    private static final double HEALTH_PER_COLLEAGUE = 0.25;
    /** From this rank tier on you have a Legendary set and weapon: the Oranje and Rood mini-bosses take that into account. */
    private static final int SEASONED_TIER = 5;
    private static final double SEASONED_HEALTH = 1.5, SEASONED_DAMAGE = 1.25, SEASONED_HEALTH_PER_COLLEAGUE = 0.6;

    /** Whether this mini-boss is the tougher version. Lower ranks among themselves get the normal one. */
    private static boolean seasoned(Triage triage, List<ServerPlayer> there) {
        return (triage == Triage.ORANJE || triage == Triage.ROOD) && there.stream().anyMatch(p -> Career.rank(p).tier >= SEASONED_TIER);
    }

    private static void spawnBoss(ServerLevel level, Active a, ServerPlayer near) {
        Boss spec = a.bossSpec();
        int headroom = headroom(spec.type.get());
        BlockPos pos = a.site == null ? Spawning.surfaceNear(level, near.blockPosition(), 6, 12) : a.site.inside(near.blockPosition(), 5, 10, headroom);
        if (pos == null && a.site == null) pos = spotNear(level, near.blockPosition(), 2, 12, headroom);   // the player is underground
        BlockPos seat = a.site != null ? a.site.bossSpot() : a.building != null ? a.building.spot(near.position(), 4, headroom, spec.type.get().getWidth() > 1) : null;
        if (seat != null) pos = seat;
        if (pos == null) pos = near.blockPosition();
        if (a.site == null && !hasHeadroom(level, pos, headroom)) pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, pos);   // no room at all down there: he waits upstairs
        if (a.chimney != null) {   // that's where he has been all along
            if (a.building == null) pos = a.zone;   // otherwise he comes out of the fireplace downstairs
            a.chimney.burst();
            a.chimney = null;
        }
        List<ServerPlayer> there = partyOnline(a).stream().filter(p -> inZone(p, a) && Claims.isMember(p, a.hospital)).toList();
        int team = a.offer.crew(there.size());
        boolean seasoned = seasoned(a.offer.triage, there);
        double hp = spec.hp * (a.offer.modifier == Modifier.RIZIV_AUDIT ? 1.5 : 1.0) * (seasoned ? SEASONED_HEALTH : 1)
                * (1 + (seasoned ? SEASONED_HEALTH_PER_COLLEAGUE : HEALTH_PER_COLLEAGUE) * Math.max(0, team - 1));
        Mob boss = Spawning.spawn(level, spec.type.get(), pos, spec.name, hp, TAG);
        if (boss == null) return;
        if (boss instanceof Zombie z) z.setBaby(false);
        boss.addTag(BOSS_TAG);
        boss.addTag(a.tag());
        if (a.offer.triage.ordinal() >= Triage.ROOD.ordinal()) boss.addTag(VENOM_TAG);
        String pierce = pierceLine(a.offer.dungeon);
        if (pierce != null) {
            boss.addTag(PIERCE_TAG);
            a.say("☠ " + spec.name + ": " + pierce + " (ignores " + PIERCE_PCT + "% of your armor)", ChatFormatting.DARK_PURPLE);
        }
        boss.setPersistenceRequired();
        boss.setCanPickUpLoot(false);
        set(boss, Attributes.ATTACK_DAMAGE, spec.damage * (seasoned ? SEASONED_DAMAGE : 1));
        set(boss, Attributes.ARMOR, spec.armor);
        set(boss, Attributes.KNOCKBACK_RESISTANCE, 0.5);
        set(boss, Attributes.ARMOR_TOUGHNESS, 4 + 2 * a.offer.triage.ordinal());
        if (a.offer.triage.ordinal() >= 2) boss.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 20 * 60 * 30, 0, false, false));
        boss.setCustomName(Component.literal("☠ " + spec.name).withStyle(a.offer.triage.color, ChatFormatting.BOLD));
        if (spec.held != null) boss.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(spec.held.get()));
        boss.setDropChance(net.minecraft.world.entity.EquipmentSlot.MAINHAND, 0f);
        boss.addEffect(new MobEffectInstance(MobEffects.GLOWING, 20 * 60 * 30, 0, false, false));
        boss.setTarget(near);
        BossMoves.start(boss, spec.name);
        a.boss = boss.getUUID();
        a.stage = Stage.BOSS;
        a.nextChaser = Math.max(a.nextChaser, server.overworld().getGameTime() + 20 * 3);
        if (a.bossBar != null) a.bossBar.removeAllPlayers();   // the boss was respawned
        a.bossBar = new ServerBossEvent(UUID.randomUUID(), Component.literal("☠ " + spec.name).withStyle(a.offer.triage.color),
                a.offer.triage.bar, BossEvent.BossBarOverlay.NOTCHED_10);
        level.playSound(null, pos, SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 4f, 1f);
        for (ServerPlayer p : level.players()) if (inZone(p, a)) {   // rivals too: they'll want to know what that noise was
            title(p, Component.literal("☠ " + spec.name).withStyle(a.offer.triage.color, ChatFormatting.BOLD), Component.literal(spec.quote).withStyle(ChatFormatting.GRAY));
        }
    }

    /** What a mini-boss that hits through armor says about it; null for the others. These three have no patients with axes to do the damage for them. */
    private static String pierceLine(Dungeon d) {
        return switch (d) {
            case LONGZIEKTEN -> "\"Seventy years in a waiting room. I know where the gaps in your coat are.\"";
            case GERIATRIE -> "\"MAXIMUM HEIGHT: 2 METRES. ARMOR: NOT INCLUDED.\"";
            case STUDENTENGENEESKUNDE -> "\"Armor? That wasn't in the course material. Minus points.\"";
            case null, default -> null;
        };
    }

    /** What is left of armor against this hit. */
    public static float armorAgainst(net.minecraft.world.damagesource.DamageSource source, float armor) {
        return source.getEntity() instanceof Mob by && by.entityTags().contains(PIERCE_TAG) ? armor * (100 - PIERCE_PCT) / 100f : armor;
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
        if (!(boss.getTarget() instanceof ServerPlayer) && !Helpers.holds(boss)) {
            online.stream().filter(p -> !p.isSpectator() && !p.isCreative() && p.distanceToSqr(boss) < 32 * 32).findFirst().ifPresent(boss::setTarget);
        }
        if (a.site != null && a.site.bossSpot() != null && !BossMoves.isBusy(boss) && a.site.lost(boss)) bringBack(level, a, boss);
        backup(level, a, boss, online);
        Boss spec = a.bossSpec();
        if (a.site != null && !a.bossEnraged && boss.getHealth() < boss.getMaxHealth() / 2) {
            a.bossEnraged = true;
            a.site.halfHealth(a, boss);
        }
        // Power 1: calls in the interns at half health.
        if ((spec.power & 1) != 0 && !a.bossEnraged && boss.getHealth() < boss.getMaxHealth() / 2) {
            a.bossEnraged = true;
            boss.addEffect(new MobEffectInstance(MobEffects.SPEED, 20 * 60, 0));
            boolean elves = a.offer.modifier == Modifier.CHIMNEY;
            SpecialCall special = SpecialCall.of(a.offer.modifier);
            String family = special == null ? null : special.helperName();
            for (int i = 0; i < 2 + a.offer.triage.ordinal() / 2; i++) {
                BlockPos pos = a.building != null ? a.building.spot(boss.position(), 2, 2) : a.site == null ? Spawning.surfaceNear(level, boss.blockPosition(), 2, 5) : spotNear(level, boss.blockPosition(), 2, 5);
                if (pos == null) continue;
                Mob intern = Spawning.spawn(level, EntityTypes.ZOMBIE, pos, elves ? "Overworked Elf" : family != null ? family : "Overworked Intern", 16 * a.offer.triage.hpMult, TAG);
                if (intern == null) continue;
                if (intern instanceof Zombie z) z.setBaby(false);
                if (elves) scale(intern, Attributes.SCALE, 0.65);
                else if (family == null) intern.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(ModItems.WHITE_COAT));
                intern.addTag(a.tag());
                if (boss.getTarget() != null) intern.setTarget(boss.getTarget());
            }
            for (ServerPlayer p : online) if (p.distanceToSqr(boss) < 64 * 64)
                p.sendSystemMessage(Component.literal("☠ " + spec.name + ": " + (elves ? "\"ELVES! It's overtime!\"" : family != null ? special.helperCall() : "\"INTERNS! Get over here!\"")).withStyle(a.offer.triage.color));
        }
        // Power 2: throws de Boron every 3 seconds.
        if ((spec.power & 2) != 0 && !BossMoves.isBusy(boss) && level.getGameTime() / 20 % 3 == 0 && boss.getTarget() instanceof ServerPlayer t && boss.distanceToSqr(t) < 20 * 20 && boss.hasLineOfSight(t)) {
            Snowball book = new Snowball(level, boss, new ItemStack(ModItems.DE_BORON));
            book.addTag(nl.hospimc.item.DeBoronItem.TAG);
            double dx = t.getX() - boss.getX(), dz = t.getZ() - boss.getZ();
            double dy = t.getEyeY() - book.getY();
            book.shoot(dx, dy + Math.sqrt(dx * dx + dz * dz) * 0.15, dz, 1.3f, 4f);
            level.addFreshEntity(book);
            level.playSound(null, boss.blockPosition(), SoundEvents.SNOWBALL_THROW, SoundSource.HOSTILE, 1f, 0.5f);
        }
    }

    // ── the locked room of the boss ──

    /** Further away than this from where they were in the room, somebody was taken out of it by something else (an operator): let them go. */
    private static final int ROOM_LEASH = 64;

    /** Where the boss of this call has to stay, or null if it goes where it likes. */
    static Site roomOf(Mob boss) {
        UUID id = callIdOf(boss);
        Active a = id == null ? null : CALLS.get(id);
        return a == null || a.stage != Stage.BOSS || !boss.getUUID().equals(a.boss) ? null : a.site;
    }

    /**
     * Until the boss is down nobody of the team gets out of its room any more. Whoever is outside can walk in, and then stays too. Dying, logging out
     * and the end of the call get you out. The boss stays in there as well.
     */
    private static void lockRoom(Active a) {
        if (a.site == null || a.stage != Stage.BOSS) {
            a.inRoom.clear();
            a.bossInRoom = null;
            return;
        }
        ServerLevel level = a.site.level;
        List<ServerPlayer> online = partyOnline(a);
        a.inRoom.keySet().removeIf(id -> online.stream().noneMatch(p -> p.getUUID().equals(id)));
        for (ServerPlayer p : online) {
            if (!p.isAlive() || p.isCreative() || p.isSpectator() || p.level() != level) {
                a.inRoom.remove(p.getUUID());
                continue;
            }
            net.minecraft.world.phys.Vec3 last = a.inRoom.get(p.getUUID());
            if (a.site.inRoom(p.blockPosition())) {
                if (last == null) {
                    p.sendSystemMessage(Component.literal("🔒 The room locks behind you. Nobody leaves until " + a.bossSpec().name + " is down.").withStyle(ChatFormatting.RED));
                    level.playSound(null, p.blockPosition(), SoundEvents.IRON_DOOR_CLOSE, SoundSource.HOSTILE, 1.5f, 0.6f);
                }
                if (last == null || p.onGround() || p.isInWater()) a.inRoom.put(p.getUUID(), p.position());
            } else if (last != null) {
                if (last.distanceToSqr(p.position()) > ROOM_LEASH * ROOM_LEASH) {
                    a.inRoom.remove(p.getUUID());
                    continue;
                }
                p.stopRiding();
                p.teleportTo(level, last.x, last.y, last.z, Set.of(), p.getYRot(), p.getXRot(), true);
                p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                p.syncVelocity = true;
                p.resetFallDistance();
                level.playSound(null, p.blockPosition(), SoundEvents.CHEST_LOCKED, SoundSource.PLAYERS, 1f, 0.8f);
                p.sendOverlayMessage(Component.literal("🔒 Locked until " + a.bossSpec().name + " is down.").withStyle(ChatFormatting.RED));
            }
        }
        if (!(level.getEntity(a.boss) instanceof Mob boss) || !boss.isAlive()) return;
        if (a.site.inRoom(boss.blockPosition())) {
            if (boss.onGround()) a.bossInRoom = boss.position();
        } else if (a.bossInRoom != null && !BossMoves.isBusy(boss) && !a.site.lost(boss)) {   // lost: see tickBoss
            boss.stopRiding();
            boss.getNavigation().stop();
            boss.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            boss.teleportTo(a.bossInRoom.x, a.bossInRoom.y, a.bossInRoom.z);
            boss.resetFallDistance();
        }
    }

    /** Shooting the boss from outside its room does nothing. */
    private static boolean fromOutside(LivingEntity victim, net.minecraft.world.damagesource.DamageSource source) {
        if (!(victim instanceof Mob boss) || !boss.entityTags().contains(BOSS_TAG) || !(source.getEntity() instanceof ServerPlayer p) || p.isCreative()) return false;
        Site site = roomOf(boss);
        if (site == null || site.inRoom(p.blockPosition())) return false;
        p.sendOverlayMessage(Component.literal("🔒 You can't hurt it from out here. Go in: the door only locks behind you.").withStyle(ChatFormatting.RED));
        return true;
    }

    /** The mini-boss fell out of the building: back to where it came from, as healthy as it was. */
    private static void bringBack(ServerLevel level, Active a, Mob boss) {
        BlockPos to = a.site.bossSpot();
        boss.stopRiding();
        boss.getNavigation().stop();
        boss.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        boss.teleportTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5);
        boss.resetFallDistance();
        level.playSound(null, to, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.HOSTILE, 2f, 0.8f);
        a.say(a.site.backAgain(), ChatFormatting.DARK_PURPLE);
    }

    /** Lawyers on Site: ambulance chasers join the mini-boss, a new group once the last one is dealt with. They leave when it's down. */
    private static void chasers(ServerLevel level, Active a, List<ServerPlayer> inZone) {
        long now = server.overworld().getGameTime();
        if (now < a.nextChaser || inZone.isEmpty()) return;
        RandomSource r = level.getRandom();
        a.nextChaser = now + 20L * (25 + r.nextInt(20));
        if (!mobsOf(level, a, m -> m.entityTags().contains(CHASER_TAG)).isEmpty()) return;
        String[] names = {"Ambulance Chaser", "Malpractice Lawyer", "Rival Hospital Intern", "Debt Collector", "Insurance Fraud Investigator"};
        for (ServerPlayer p : inZone) {
            if (p.isCreative()) continue;
            int n = 2 + a.offer.triage.ordinal() / 2;
            for (int i = 0; i < n; i++) {
                BlockPos pos = level.dimension() == Level.OVERWORLD ? Spawning.surfaceNear(level, p.blockPosition(), 12, 20) : spotNear(level, p.blockPosition(), 10, 18);
                if (pos == null) continue;
                EntityType<? extends Mob> type = a.offer.triage.ordinal() >= Triage.ROOD.ordinal() && r.nextBoolean() ? EntityTypes.VINDICATOR : EntityTypes.PILLAGER;
                Mob m = Spawning.spawn(level, type, pos, names[r.nextInt(names.length)], 24 * a.offer.triage.hpMult, CHASER_TAG);
                if (m == null) continue;
                add(m, Attributes.ARMOR, a.offer.triage.armorBonus);
                m.addTag(TAG);
                m.addTag(a.tag());
                m.setTarget(p);
                xray(m, a);
            }
            p.sendOverlayMessage(Component.literal("⚖ The lawyers are here! They leave when the mini-boss is down.").withStyle(ChatFormatting.GOLD));
        }
    }

    /** Ambulance chasers, Pharma Reps and whoever the mini-boss called in don't follow anyone home: they leave when the mini-boss is down. */
    private static boolean leavesWithBoss(Mob m) {
        return m.entityTags().contains(CHASER_TAG) || m.entityTags().contains(BACKUP_TAG) || m.getType() == EntityTypes.PILLAGER;
    }

    /** The loaded mobs of this call, wherever they wandered off to. */
    private static List<Mob> mobsOf(ServerLevel level, Active a, java.util.function.Predicate<Mob> which) {
        List<Mob> l = new ArrayList<>();
        for (Entity e : level.getAllEntities()) if (e instanceof Mob m && m.isAlive() && m.entityTags().contains(a.tag()) && which.test(m)) l.add(m);
        return l;
    }

    /**
     * Huisbezoek bonus: the huisarts is used to house calls, and makes up for the smaller ereloonsupplement
     * (+15% against a specialist's +25%): +30% extraction bonus and +50% chance on Ereloonnota's from patients
     * they treat on a call.
     */
    public static final int HUISBEZOEK_EXTRACT_PCT = 30, HUISBEZOEK_NOTA_PCT = 50;

    /** Huisarts and the ranks that grew out of it (Praktijkhouder, Kringvoorzitter, Professor huisartsgeneeskunde); not the HAIO. */
    public static boolean isHuisarts(ServerPlayer p) {
        return p != null && Career.rank(p).branch() == nl.hospimc.career.Rank.HUISARTS;
    }

    /** The extraction bonus for p, before the ereloonsupplement. */
    private static int extractBase(ServerPlayer p, Active a) {
        int base = a.offer.triage.extractEuros * (100 + a.offer.rewardPct()) / 100;
        return isHuisarts(p) ? base * (100 + HUISBEZOEK_EXTRACT_PCT) / 100 : base;
    }

    /**
     * Who finishes the call: somebody in their own hospital who has been to the address. A colleague who never left only does
     * when nobody else is around to come home, or the call would be over the moment the mini-boss drops.
     */
    private static ServerPlayer firstHome(Active a, List<ServerPlayer> online) {
        boolean anyoneWent = online.stream().anyMatch(p -> a.showedUp.contains(p.getUUID()));
        for (ServerPlayer p : online) if (isHome(p, a.hospital) && (!anyoneWent || a.showedUp.contains(p.getUUID()))) return p;
        return null;
    }

    /** The first one is home, so the call is done for the whole team. Whoever is still out keeps the free ride for a while. */
    private static void finish(Active a, ServerPlayer first, List<ServerPlayer> online) {
        for (ServerPlayer p : online) if (isHome(p, a.hospital)) Helpers.finish(p.getUUID(), "\"You're home, I'm off. Same time tomorrow?\"");
        end(a, null, null);
        long until = server.overworld().getGameTime() + RIDE_TICKS;
        for (UUID id : a.party) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null && isHome(p, a.hospital)) { STRAGGLERS.remove(id); extract(p, a, first); continue; }
            Straggler s = new Straggler(a.hospital, until);
            STRAGGLERS.put(id, s);
            if (p == null) s.owed = a;
            else extract(p, a, first);
        }
    }

    /** Pays the offline ones when they are back, and keeps an eye on the free ride of everybody who isn't home yet. */
    private static void tickStragglers() {
        long now = server.overworld().getGameTime();
        for (Map.Entry<UUID, Straggler> e : List.copyOf(STRAGGLERS.entrySet())) {
            Straggler s = e.getValue();
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            if (p == null) {
                if (s.offlineSince < 0) s.offlineSince = now;
                else if (now - s.offlineSince > OFFLINE_LIMIT) STRAGGLERS.remove(e.getKey());
                continue;
            }
            s.offlineSince = -1;
            if (s.owed != null) {
                Active a = s.owed;
                s.owed = null;
                extract(p, a, null);
            }
            if (onCall(p) || !s.hospital.equals(Claims.hospitalOf(p)) || isHome(p, s.hospital)) {
                STRAGGLERS.remove(e.getKey());
                continue;
            }
            if (Ambulance.isWaiting(p)) continue;
            long left = rideLeft(s);
            if (left < 0 && !s.rideGone) {
                s.rideGone = true;
                p.sendSystemMessage(Component.literal("🚑 The free ride home couldn't wait any longer. You're walking.").withStyle(ChatFormatting.RED));
            } else if (left >= 0 && left <= RIDE_REMINDER && !s.reminded) {
                s.reminded = true;
                p.sendSystemMessage(Component.literal("🚑 Your free ride home leaves in " + Ambulance.timeText(left) + ". ").withStyle(ChatFormatting.YELLOW).append(Ambulance.homeButton()));
            }
        }
    }

    /** The call is finished: p gets their extraction bonus, wherever they are. Loot they still carry counts once they're home. */
    private static void extract(ServerPlayer p, Active a, ServerPlayer first) {
        boolean home = isHome(p, a.hospital);
        if (a.showedUp.contains(p.getUUID())) Advancements.callDone(p, a.offer, a.showedUp.size());
        if (home) Students.home(p);   // before the invoices are filed: some are in the student's bag
        int notas = home ? cashNotas(p) : 0;
        int base = extractBase(p, a);
        boolean huisbezoek = isHuisarts(p);
        int extra = Wallet.supplement(p, base);
        Wallet.add(p, base + extra);
        int labLevel = Rooms.working(a.hospital, Rooms.Room.LAB);
        boolean lab = labLevel >= 2;
        int labReports = (1 + a.offer.triage.ordinal() / 2) * (labLevel >= 3 ? 2 : 1);
        if (lab) Career.give(p, new ItemStack(ModItems.CASUSVERSLAG, labReports));
        p.level().playSound(null, p.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1f, 1f);
        if (a.showedUp.contains(p.getUUID())) title(p, Component.literal(home ? "EXTRACTED" : "CALL FINISHED").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
                Component.literal("+" + Wallet.format(base + extra) + " extraction bonus").withStyle(ChatFormatting.GOLD));
        p.sendSystemMessage(Component.literal((home ? "🏥 Home safe!" : "🏥 " + (first == null ? "Your team" : first.getPlainTextName())
                + " made it home, so the call is finished for everyone!") + " Extraction bonus " + Wallet.format(base) + Wallet.supplementText(extra)
                + (notas > 0 ? ", and " + notas + " invoice" + (notas > 1 ? "s" : "") + " filed" : "")
                + ". Study your Casusverslagen at the Study Desk.").withStyle(ChatFormatting.GREEN));
        if (lab) p.sendSystemMessage(Component.literal("🧪 Klinisch bioloog: \"The lab results came back. Fascinating case!\" (+" + labReports
                + " Casusverslag)").withStyle(ChatFormatting.LIGHT_PURPLE));
        if (huisbezoek) p.sendSystemMessage(Component.literal("🏠 Huisbezoek bonus: +" + HUISBEZOEK_EXTRACT_PCT + "% included. House calls are what you do best.").withStyle(ChatFormatting.DARK_GREEN));
        Straggler s = STRAGGLERS.get(p.getUUID());
        if (!home && s != null && rideLeft(s) > 0 && !Ambulance.isWaiting(p))
            p.sendSystemMessage(Component.literal("🚑 Your loot still has to get home. The free ride waits another " + Ambulance.timeText(rideLeft(s)) + ". ")
                    .withStyle(ChatFormatting.AQUA).append(Ambulance.homeButton()));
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
                + Wallet.supplementText(extra) + " (wallet: " + Wallet.format(Wallet.balance(p)) + ")").withStyle(ChatFormatting.GOLD));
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
        CALLS.remove(a.id);
        removeBars(a);
        if (a.chimney != null) a.chimney.remove();
        if (a.building != null) a.building.leave();
        Helpers.callEnded(a.id);
        if (a.site != null) {
            a.site.open();
            SiteLock.callOver(a.site, a.party, a.hospital);
        }
        if (msg != null) for (ServerPlayer p : partyOnline(a)) p.sendSystemMessage(Component.literal(msg).withStyle(color));
        // Leftover patients go home; the boss storms off.
        ServerLevel level = server.getLevel(a.dim);
        if (level == null) return;
        for (Mob m : level.getEntitiesOfClass(Mob.class, new net.minecraft.world.phys.AABB(a.zone).inflate(a.radius() + 64, 256, a.radius() + 64),
                m -> m.entityTags().contains(a.tag()))) m.discard();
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
            if (nl.hospimc.hud.HudSync.replacesCallBar(p)) {   // their own HUD has the call tracker
                ServerBossEvent old = a.bars.remove(p.getUUID());
                if (old != null) old.removeAllPlayers();
                continue;
            }
            ServerBossEvent bar = a.bars.computeIfAbsent(p.getUUID(), id -> new ServerBossEvent(UUID.randomUUID(), Component.empty(),
                    a.offer.triage.bar, BossEvent.BossBarOverlay.PROGRESS));
            String text;
            float progress;
            switch (a.stage) {
                case TRAVEL -> {
                    text = (a.offer.dungeon != null ? "☠ Code Zwart: " : "🚑 " + a.offer.triage.displayName + " call: ") + a.offer.twist() + " — " + zoneText(p, a);
                    progress = 1f;
                }
                case FIGHT -> {
                    text = a.site != null && !a.site.step.counts() ? "🚨 " + a.site.objective() + (inZone(p, a) ? "" : " — " + zoneText(p, a)) : "🚨 Patients treated: " + Math.min(a.kills, a.killsNeeded()) + "/" + a.killsNeeded() + (inZone(p, a) ? "" : " — get back to the zone! " + zoneText(p, a));
                    progress = Math.min(1f, a.kills / (float) a.killsNeeded());
                }
                case BOSS -> {
                    text = "☠ Mini-boss: " + a.bossSpec().name + (inZone(p, a) ? "" : " — " + zoneText(p, a));
                    progress = 1f;
                }
                default -> {
                    GlobalPos core = Claims.coreOf(a.hospital);
                    text = "🏥 Bring the loot home! Free ride: /call home " + (core == null ? "" : p.level().dimension() != core.dimension() ? "(back to the overworld first)" : distanceText(p, core.pos()));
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

    /**
     * The call p is on, for the call tracker on their HUD. Not on one: the call their colleagues are on, as long as p can still
     * join it by walking into the zone. Null when there is neither.
     */
    public static nl.hospimc.hud.HudState.Call hudCall(ServerPlayer p) {
        Active a = callOf(p);
        boolean joinable = a == null;
        if (joinable) {   // the nearest one
            a = callsOf(Claims.hospitalOf(p)).stream().filter(c -> c.stage != Stage.EXTRACT)
                    .min(java.util.Comparator.comparingDouble(c -> c.dim == p.level().dimension() ? c.zone.distSqr(p.blockPosition()) : Double.MAX_VALUE)).orElse(null);
            if (a == null) return null;
        }
        net.minecraft.network.chat.TextColor rgb = net.minecraft.network.chat.TextColor.fromLegacyFormat(a.offer.triage.color);
        String title = a.offer.dungeon != null ? "Code Zwart: " + a.offer.dungeon.displayName : a.offer.triage.displayName + ": " + a.offer.modifier.displayName;
        String dim = a.dim.identifier().toString(), arrived = "In the zone", objective;
        BlockPos to = a.zone;
        int radius = a.radius(), done = 0, goal = 0;
        switch (a.stage) {
            case TRAVEL -> objective = joinable ? "Colleagues on the way" : "Go to the address";
            case FIGHT -> {
                objective = a.site == null ? "Treat patients" : a.site.objective();
                goal = a.killsNeeded();
                done = Math.min(a.kills, goal);
                if (a.site != null && !a.site.step.counts()) goal = done = 0;
            }
            case BOSS -> objective = "Defeat " + a.bossSpec().name;
            default -> {
                objective = "Bring the loot home (free ride: /call home)";
                GlobalPos core = Claims.coreOf(a.hospital);
                dim = core == null ? "" : core.dimension().identifier().toString();
                if (core != null) to = core.pos();
                radius = 8;   // you're off the call the moment you step onto your own grounds
                arrived = "Home";
            }
        }
        long endsAt = a.stage == Stage.FIGHT || a.stage == Stage.BOSS ? a.fightStart + a.timeLimit() : 0;
        if (joinable) return new nl.hospimc.hud.HudState.Call(title, rgb == null ? 0xFFFFFF : rgb.getValue(), objective, done, goal, dim, to.getX(), to.getZ(), radius, arrived,
                endsAt, 0, 0, 0, 0, partyOnline(a).isEmpty() ? "nobody online" : teamNames(a));
        int invoices = Career.countItem(p, ModItems.ERELOONNOTA) + Students.countItem(p, ModItems.ERELOONNOTA), worth = invoices * NOTA_EUROS, bonus = extractBase(p, a);
        return new nl.hospimc.hud.HudState.Call(title, rgb == null ? 0xFFFFFF : rgb.getValue(), objective, done, goal, dim, to.getX(), to.getZ(), radius, arrived,
                endsAt, invoices, worth + Wallet.supplement(p, worth), Career.countItem(p, ModItems.CASUSVERSLAG) + Students.countItem(p, ModItems.CASUSVERSLAG), bonus + Wallet.supplement(p, bonus), "");
    }

    /** Who is on the call and online right now: "Eldar, Bart". */
    private static String teamNames(Active a) {
        return partyOnline(a).stream().map(ServerPlayer::getPlainTextName).collect(java.util.stream.Collectors.joining(", "));
    }

    /**
     * What a Spoedbord in this hospital shows: its running calls and the ones you can still take.
     */
    public static SpoedbordBlockEntity.Screen screen(UUID hospital) {
        if (hospital == null || server == null) return SpoedbordBlockEntity.Screen.NO_SIGNAL;
        EventItOutage.sawBoard(hospital);
        if (EventItOutage.at(hospital)) return EventItOutage.screen(hospital);
        List<SpoedbordBlockEntity.Call> waiting = new ArrayList<>();
        if (Rampenplan.isOffered(hospital)) waiting.add(Rampenplan.screenCall());
        for (Offer o : offersOnScreen(hospital)) waiting.add(screenCall(o, o.dungeon != null ? o.dungeon.where
                : o.triage.minDist + "-" + o.triage.maxDist + " m " + COMPASS[(o.bearing + 4) % 8]));
        List<SpoedbordBlockEntity.Running> running = new ArrayList<>();
        for (Active a : callsOf(hospital)) running.add(running(a));
        if (Rampenplan.isRunning(hospital)) running.add(Rampenplan.screenRunning(hospital));
        return new SpoedbordBlockEntity.Screen(Hospital.name(hospital), List.copyOf(running), List.copyOf(waiting));
    }

    private static SpoedbordBlockEntity.Call screenCall(Offer o, String place) {
        net.minecraft.network.chat.TextColor rgb = net.minecraft.network.chat.TextColor.fromLegacyFormat(o.triage.color);
        return new SpoedbordBlockEntity.Call(o.triage.name(), rgb == null ? 0xFFFFFF : rgb.getValue(),
                o.dungeon == null ? o.modifier.displayName : o.dungeon.displayName, place);
    }

    private static SpoedbordBlockEntity.Running running(Active a) {
        GlobalPos core = Claims.coreOf(a.hospital);
        String place = "In " + (a.offer.dungeon != null ? a.offer.dungeon.dimensionName() : "the overworld");
        if (core != null && core.dimension().equals(a.dim)) {
            double dx = a.zone.getX() - core.pos().getX(), dz = a.zone.getZ() - core.pos().getZ();
            place = Math.round(Math.sqrt(dx * dx + dz * dz)) + " m " + compass(dx, dz);
        }
        String objective;
        int done = 0, goal = 0;
        switch (a.stage) {
            case TRAVEL -> objective = "On the way";
            case FIGHT -> {
                goal = a.killsNeeded();
                done = Math.min(a.kills, goal);
                int left = goal - done;
                objective = a.site != null && !a.site.step.counts() ? a.site.objective() : left + (left == 1 ? " patient left" : " patients left");
            }
            case BOSS -> {
                objective = a.bossSpec().name;
                ServerLevel level = server.getLevel(a.dim);
                if (level != null && a.boss != null && level.getEntity(a.boss) instanceof LivingEntity boss) {
                    goal = 20;   // steps of 5%, so not every scratch is news
                    done = (int) Math.ceil(20 * boss.getHealth() / boss.getMaxHealth());
                }
            }
            default -> objective = "Bringing the loot home";
        }
        return new SpoedbordBlockEntity.Running(screenCall(a.offer, place), objective, done, goal,
                a.stage == Stage.FIGHT || a.stage == Stage.BOSS ? a.fightStart + a.timeLimit() : 0, teamNames(a));
    }

    private static String zoneText(ServerPlayer p, Active a) {
        if (p.level().dimension() != a.dim) return "in " + (a.offer.dungeon != null ? a.offer.dungeon.dimensionName() : "the overworld");
        return distanceText(p, a.zone);
    }

    /** "230 m NE". Minecraft's north is -Z. */
    public static String distanceText(ServerPlayer p, BlockPos to) {
        double dx = to.getX() + 0.5 - p.getX(), dz = to.getZ() + 0.5 - p.getZ();
        int d = (int) Math.round(Math.sqrt(dx * dx + dz * dz));
        if (d < 8) return "here";
        return d + " m " + compass(dx, dz);
    }

    private static final String[] COMPASS = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};

    public static String compass(double dx, double dz) {
        double deg = (Math.toDegrees(Math.atan2(dx, -dz)) + 360) % 360;
        return COMPASS[(int) Math.round(deg / 45) % 8];
    }

    public static String bearingText(int bearing) {
        String[] dirs = {"south", "south-west", "west", "north-west", "north", "north-east", "east", "south-east"};
        return dirs[Math.floorMod(bearing, 8)];
    }

    static void title(ServerPlayer p, Component title, Component sub) {
        p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
        p.connection.send(new ClientboundSetTitleTextPacket(title));
    }

    // ───────────────────────────── status / command ─────────────────────────────

    private static Component joinButton() {
        return Component.literal("[Join this call]").withStyle(s -> s.withColor(ChatFormatting.GREEN).withBold(true)
                .withClickEvent(new net.minecraft.network.chat.ClickEvent.RunCommand("/call join")));
    }

    /** One line about the call p is on, or else about their hospital's calls; null if there are none. */
    public static String statusLine(ServerPlayer p) {
        Active a = ownCall(p);
        Straggler s = onCall(p) ? null : STRAGGLERS.get(p.getUUID());
        if (s != null) return "The call is finished, but you're not home yet. " + (rideLeft(s) >= 0
                ? "The free ride (/call home) waits another " + Ambulance.timeText(rideLeft(s)) + "." : "The free ride is gone, so you're walking.");
        if (a != null) return describe(p, a);
        List<Active> all = callsOf(Claims.hospitalOf(p));
        return all.isEmpty() ? null : all.size() + " calls running. " + all.stream().map(c -> describe(p, c)).collect(java.util.stream.Collectors.joining("; "));
    }

    private static String describe(ServerPlayer p, Active a) {
        String where = switch (a.stage) {
            case TRAVEL -> "on the way, " + zoneText(p, a);
            case FIGHT -> (a.site == null ? "" : a.site.objective() + ", ") + Math.min(a.kills, a.killsNeeded()) + "/" + a.killsNeeded() + " patients treated";
            case BOSS -> "fighting " + a.bossSpec().name;
            case EXTRACT -> "bring the loot home (free ride: /call home)";
        };
        return (a.offer.dungeon != null ? "Code Zwart" : a.offer.triage.displayName + " call") + ", " + a.offer.twist() + ": " + where;
    }

    private static void registerCommand(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("call")
                .executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    String s = statusLine(p);
                    p.sendSystemMessage(Component.literal(s == null ? "📟 No call running. Take one at a Spoedbord in your hospital." : "📟 " + s).withStyle(ChatFormatting.AQUA));
                    return 1;
                })
                .then(Commands.literal("home").executes(c -> {
                    Ambulance.rideHome(c.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("join").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    for (Active a : callsOf(Claims.hospitalOf(p))) if (inZone(p, a)) return join(p, a.id) ? 1 : 0;
                    c.getSource().sendFailure(Component.literal("Stand in the zone of your colleagues' call first, or click it on the Spoedbord."));
                    return 0;
                }))
                .then(Commands.literal("abandon").executes(c -> {
                    if (!abandon(c.getSource().getPlayerOrException())) {
                        c.getSource().sendFailure(Component.literal(hasCall(Claims.hospitalOf(c.getSource().getPlayerOrException())) ? "You're not on one of those calls. That's up to their teams." : "Your hospital isn't on a call."));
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
                            Active a = ownCall(p);
                            if (a == null || a.stage != Stage.FIGHT) { c.getSource().sendFailure(Component.literal("No call in the fight stage.")); return 0; }
                            a.kills = a.killsNeeded();
                            if (a.site != null) a.site.skip(p.level().getGameTime());
                            return 1;
                        }))));
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> hereCommand() {
        var here = Commands.literal("here");
        for (Triage t : Triage.values()) {
            var colour = Commands.literal(t.name().toLowerCase(java.util.Locale.ROOT)).executes(c -> testCall(c.getSource().getPlayerOrException(), t, null) ? 1 : 0)
                    .then(Commands.literal("chimney").executes(c -> testCall(c.getSource().getPlayerOrException(), t, Kerstwacht.offer(t == Triage.ZWART ? Triage.ROOD : t, 0)) ? 1 : 0));
            if (t != Triage.ZWART) for (Modifier m : Modifier.values()) if (m == Modifier.NONE || Modifier.RANDOM.contains(m))
                colour.then(Commands.literal(m.name().toLowerCase(java.util.Locale.ROOT)).executes(c -> {
                    List<Boss> bosses = BOSSES.get(t);
                    return testCall(c.getSource().getPlayerOrException(), t, new Offer(t, m, bosses.get(c.getSource().getLevel().getRandom().nextInt(bosses.size())), 0)) ? 1 : 0;
                }));
            for (SpecialCall s : SpecialCall.values()) if (s.bosses.containsKey(t))
                colour.then(Commands.literal(s.name().toLowerCase(java.util.Locale.ROOT)).executes(c -> testCall(c.getSource().getPlayerOrException(), t, s.offer(t, 0)) ? 1 : 0));
            here.then(colour);
        }
        return here;
    }

    /** Operator test: a call whose zone is 30 blocks away, so you can try it without the walk. offer: this one, or null for a random one of colour t. */
    private static boolean testCall(ServerPlayer p, Triage t, Offer offer) {
        UUID h = Claims.hospitalOf(p);
        if (h == null) { p.sendSystemMessage(Component.literal("You need a hospital first: get invited to one, or open your own.").withStyle(ChatFormatting.RED)); return false; }
        Active old = callOf(p);
        if (old != null) end(old, null, null);
        RandomSource r = p.getRandom();
        Modifier mod = r.nextInt(Modifier.RANDOM.size() + 1) == 0 ? Modifier.NONE : Modifier.RANDOM.get(r.nextInt(Modifier.RANDOM.size()));
        Offer o;
        Site site = offer == null && t == Triage.ZWART ? Site.around(p.level(), p.blockPosition()) : null;
        if (offer == null && t == Triage.ZWART && site == null) {
            p.sendSystemMessage(Component.literal("Code Zwart only works at one of its own buildings. Stand at the door: /locate structure hospimc:").withStyle(ChatFormatting.RED)
                    .append(Component.literal(java.util.Arrays.stream(Dungeon.values()).map(d -> d.structure.identifier().getPath()).collect(java.util.stream.Collectors.joining(", "))).withStyle(ChatFormatting.GRAY)));
            return false;
        }
        if (offer != null) {
            o = offer;
        } else if (t == Triage.ZWART) {
            Dungeon d = Dungeon.of(site.kind);
            o = new Offer(t, Modifier.NONE, d.boss, 0, d);
        } else {
            List<Boss> bosses = BOSSES.get(t);
            o = new Offer(t, mod, bosses.get(r.nextInt(bosses.size())), 0);
        }
        BlockPos zone = site != null ? site.zone() : Spawning.surfaceNear(p.level(), p.blockPosition(), 30, 34);
        if (zone == null) zone = p.blockPosition();
        Active a = new Active(h, o, zone, p.level().dimension());
        a.site = site;
        a.party.add(p.getUUID());
        CALLS.put(a.id, a);
        startHelpers(a);
        p.sendSystemMessage(Component.literal("Test call: " + o.triage.displayName + ", " + o.twist() + ", boss " + o.actualBoss().name + " at " + zone.toShortString()).withStyle(ChatFormatting.AQUA));
        return true;
    }
}
