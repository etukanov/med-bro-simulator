package nl.hospimc.world;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Registry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import nl.hospimc.Config;
import nl.hospimc.HospiMC;
import nl.hospimc.block.BenchSeat;
import nl.hospimc.block.RoomBlock;
import nl.hospimc.career.Career;
import nl.hospimc.career.Wallet;
import nl.hospimc.helper.AngryPatient;
import nl.hospimc.helper.PatientEntity;
import nl.hospimc.registry.ModItems;
import nl.hospimc.ui.Dossier;
import nl.hospimc.world.PatientCases.Case;
import nl.hospimc.world.PatientCases.Cause;
import nl.hospimc.world.PatientCases.Kind;
import nl.hospimc.world.Rooms.Room;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Spreekuur: patients walk into your hospital and you find out what they have. Completely optional (Eldar, 2026-12-28): nobody comes
 * until a colleague opens the doors in the Spreekuur tab, nothing else in the mod needs it, and only players inside the hospital hear of it.
 *
 * <p>Who comes on a day is fixed by the hospital and the date, so closing and opening the doors doesn't bring easier patients. Which of them
 * have been treated is saved; everything else runs in memory.
 */
public final class Spreekuur {
    private static final ResourceKey<EntityType<?>> KEY = ResourceKey.create(Registries.ENTITY_TYPE, HospiMC.id("patient"));
    public static final EntityType<PatientEntity> PATIENT = Registry.register(BuiltInRegistries.ENTITY_TYPE, KEY,
            EntityType.Builder.<PatientEntity>of(PatientEntity::new, MobCategory.MISC).sized(0.6f, 1.95f).eyeHeight(1.7f).ridingOffset(StaffLook.SIT).clientTrackingRange(10).noSave().noSummon().noLootTable().build(KEY));

    private static final ResourceKey<EntityType<?>> ANGRY_KEY = ResourceKey.create(Registries.ENTITY_TYPE, HospiMC.id("angry_patient"));
    public static final EntityType<AngryPatient> ANGRY = Registry.register(BuiltInRegistries.ENTITY_TYPE, ANGRY_KEY,
            EntityType.Builder.<AngryPatient>of(AngryPatient::new, MobCategory.MONSTER).sized(0.6f, 1.95f).eyeHeight(1.7f).ridingOffset(StaffLook.SIT).clientTrackingRange(10).noSave().noSummon().noLootTable().build(ANGRY_KEY));

    /** Hospital → the day (shifted up by {@link #MASK_BITS}) and one bit for every patient of that day who is done. */
    private static final Codec<Map<UUID, Long>> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.LONG);
    private static final AttachmentType<Map<UUID, Long>> DONE = AttachmentRegistry.create(HospiMC.id("spreekuur_done"), b -> b.persistent(CODEC).initializer(Map::of));
    private static final int MASK_BITS = 8;

    /** Career rank a doctor needs: Stagiair. */
    public static final int RANK_TIER = 2;
    public static final int PATIENCE = 5;
    private static final int QUESTION_COST = 1, LISTEN_COST = 1, TEST_COST = 2;
    /** Patients per in-game day, by hospital tier. */
    private static final int[] PER_DAY = {3, 4, 5, 6, 7};
    /** How many percent of the patients is simple, and how many needs one test, by hospital tier. The rest is rare. */
    private static final int[] SIMPLE = {100, 60, 45, 35, 28}, ONE_TEST = {0, 40, 40, 40, 43};

    /** In percent: patients who are too ill for the waiting room, wrong diagnoses that end in a fight, and rare patients who stay on the Ward. */
    private static final int URGENT = 50, ANGRY_CHANCE = 25, STAYS = 50;

    /** Ticks. */
    private static final int STEP = 5, BETWEEN = 800, RETRY = 40, NOBODY_HOME = 1200, TEST_TICKS = 60;
    /** How long waiting takes to cost 1 patience, on a bed in the Emergency Department and on a seat. */
    private static final int URGENT_TICKS = 900, SEATED_TICKS = 3600;
    /** From how far you can talk to a patient, and how far from the desk they show up. */
    private static final int REACH = 10, SPAWN_MIN = 10, SPAWN_MAX = 24, SPAWN_DY = 8;
    /** Tries to find a place outside from where they can walk in, before any place outside will do. */
    private static final int SPAWN_TRIES = 6, SPAWN_PATIENCE = 8;

    private static final String[] LOOKS = {"patient_senior", "patient_student", "patient_tourist", "patient_office", "patient_farmer", "patient_gymbro"};
    private static final String[][] NAMES = {{"Oma Jeanne", "Nonkel Luc", "Madame Godelieve", "Meneer Achiel"}, {"Jordy", "Femke", "Lowie", "Yasmina"},
            {"Dirk from Benidorm", "Kelly from Tenerife", "Günther", "Sandra"}, {"Meneer Peeters", "Mevrouw Janssens", "Wim from IT", "An from HR"},
            {"Boer Jef", "Boer Staf", "Maria of the cows", "Gustaaf"}, {"Kevin", "Brent", "Sven", "Big Tom"}};
    private static final String[] GOOD = {"Only waited three hours. Personal record!", "The doctor looked at me AND at the screen.", "Parking cost more than the visit. Worth it.",
            "Finally somebody who didn't say \"it's a virus\".", "Coffee was cold, doctor was hot.", "Would get ill again.", "My cousin said it was something else. Sorry, cousin.",
            "The chair in the waiting room fixed my back too."};
    private static final String[] BAD = {"Google said something else. Google was right.", "I came in with one problem and left with two.", "The plant in the waiting room had better advice.",
            "Asked for a second opinion. The doctor gave the same one twice.", "One star, for the coffee machine.", "My vet is better. And cheaper."};

    /** One patient of the day. Lives on while they are away (doors closed, nobody near), so their patience doesn't come back. */
    public static final class Visit {
        public final UUID id = UUID.randomUUID();
        public final Case problem;
        public final Cause cause;
        /** The diagnoses to choose from, in the order of the file. */
        public final List<Cause> choices;
        public final String name, look;
        private final int index;
        private final boolean[] asked = new boolean[PatientCases.QUESTIONS];
        private final Set<Room> tested = new HashSet<>();
        private final Set<Cause> ruledOut = new HashSet<>();
        private boolean listened;
        private int patience = PATIENCE;
        private PatientEntity entity;
        /** Goes to a bed in the Emergency Department if one is free, and loses patience faster there. */
        private final boolean urgent;
        private int lying, sitting;
        private BlockPos seat, bed, stand;
        /** The room they are being examined in now, and for how much longer once they're there. */
        private Room testing;
        private int testLeft;

        private Visit(int index, Case problem, Cause cause, String name, String look, boolean urgent, Random random) {
            this.index = index;
            this.problem = problem;
            this.cause = cause;
            this.name = name;
            this.look = look;
            this.urgent = urgent;
            List<Cause> c = new ArrayList<>(problem.causes());
            Collections.shuffle(c, random);
            choices = List.copyOf(c);
        }

        public int patience() { return patience; }

        public boolean asked(int question) { return asked[question]; }

        public boolean listened() { return listened; }

        public boolean tested(Room room) { return tested.contains(room); }

        public Room testing() { return testing; }

        /** In a bed in the Emergency Department, or on the way to one. */
        public boolean inSpoed() { return bed != null; }

        public boolean ruledOut(Cause c) { return ruledOut.contains(c); }

        private boolean here() { return entity != null && entity.isAlive() && !entity.isLeaving(); }
    }

    /** The Spreekuur of one hospital, on one day. */
    private static final class Session {
        final long day;
        final Map<Integer, Visit> visits = new TreeMap<>();
        boolean open;
        long next, lastInside;
        int failed;

        Session(long day) { this.day = day; }
    }

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();
    private static MinecraftServer server;

    private Spreekuur() {}

    public static void init() {
        FabricDefaultAttributeRegistry.register(PATIENT, PatientEntity.attributes());
        FabricDefaultAttributeRegistry.register(ANGRY, AngryPatient.attributes());
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((s, resources, ok) -> PatientCases.load(s));
    }

    public static void setServer(MinecraftServer s) {
        server = s;
        if (s != null) PatientCases.load(s);
    }

    public static void clear() { SESSIONS.clear(); }

    // ── the doors ──

    /** False if the server or the owner doesn't want it: then there is no tab either. */
    public static boolean enabled(UUID hospital) {
        return Config.get().spreekuurEnabled && !HospitalSettings.on(hospital, HospitalSettings.Switch.NO_SPREEKUUR);
    }

    public static boolean isOpen(UUID hospital) {
        Session s = SESSIONS.get(hospital);
        return s != null && s.open;
    }

    public static int perDay(UUID hospital) { return PER_DAY[Hospital.tier(hospital).ordinal()]; }

    /** How many patients are done today. */
    public static int doneToday(UUID hospital) { return Integer.bitCount(doneMask(hospital)); }

    /** Everyone who is in the hospital now, in the order they came. */
    public static List<Visit> present(UUID hospital) {
        Session s = SESSIONS.get(hospital);
        return s == null ? List.of() : s.visits.values().stream().filter(Visit::here).toList();
    }

    /** Why this player can't open the doors now, or null if they can. */
    public static String openBlocker(ServerPlayer p, UUID hospital) {
        if (hospital == null || !Claims.isMember(p, hospital)) return "You don't work here.";
        if (Career.rank(p).tier < RANK_TIER) return "You must be at least a Stagiair to see patients.";
        String why = closedBecause(hospital);
        if (why != null) return why;
        if (PatientCases.all().isEmpty()) return "There are no patients. The case files are missing.";
        return doneToday(hospital) >= perDay(hospital) ? "That was everyone for today. New patients come tomorrow." : null;
    }

    /** Why the hospital can't have its Spreekuur now, or null. */
    private static String closedBecause(UUID hospital) {
        if (!enabled(hospital)) return "The Spreekuur is switched off.";
        GlobalPos desk = Claims.coreOf(hospital);
        if (desk == null) return "Your hospital has no Reception Desk.";
        if (Rooms.working(hospital, Room.WAITING_ROOM) == 0) return "You need a working Waiting Room.";
        if (Rampenplan.isRunning(hospital)) return "There's a Rampenplan going on. You have enough patients.";
        if (!DayLength.isDaytime(server.overworld().getOverworldClockTime())) return "Patients only come by day.";
        return null;
    }

    public static boolean open(ServerPlayer p, UUID hospital) {
        String why = isOpen(hospital) ? "The doors are open already." : openBlocker(p, hospital);
        if (why != null) {
            p.sendOverlayMessage(Component.literal(why).withStyle(ChatFormatting.RED));
            return false;
        }
        Session s = session(hospital);
        long now = server.overworld().getGameTime();
        s.open = true;
        s.next = s.lastInside = now;
        s.failed = 0;
        tell(hospital, Component.literal("🚪 " + p.getPlainTextName() + " opened the doors. The Spreekuur has started.").withStyle(ChatFormatting.GREEN));
        return true;
    }

    /** Everyone goes home, without a complaint. why: told to whoever is inside. */
    public static void close(UUID hospital, String why) {
        Session s = SESSIONS.get(hospital);
        if (s == null || !s.open) return;
        s.open = false;
        for (Visit v : s.visits.values()) goHome(v);
        tell(hospital, Component.literal("🚪 " + why).withStyle(ChatFormatting.YELLOW));
        Dossier.refreshSpreekuur(server, hospital);
    }

    /** The hospital is gone for good. */
    static void forget(UUID hospital) {
        Session s = SESSIONS.remove(hospital);
        if (s != null) for (Visit v : s.visits.values()) if (v.entity != null) v.entity.discard();
        Map<UUID, Long> m = new HashMap<>(all());
        if (m.remove(hospital) != null) server.overworld().setAttached(DONE, Map.copyOf(m));
    }

    private static Session session(UUID hospital) {
        long day = DayLength.dayNumber(server.overworld());
        Session s = SESSIONS.get(hospital);
        if (s == null || s.day != day) SESSIONS.put(hospital, s = new Session(day));
        return s;
    }

    private static Map<UUID, Long> all() { return server == null ? Map.of() : server.overworld().getAttachedOrElse(DONE, Map.of()); }

    private static int doneMask(UUID hospital) {
        long saved = all().getOrDefault(hospital, 0L);
        return saved >> MASK_BITS == DayLength.dayNumber(server.overworld()) ? (int) (saved & (1 << MASK_BITS) - 1) : 0;
    }

    private static void setDone(UUID hospital, Visit v) {
        Map<UUID, Long> m = new HashMap<>(all());
        m.put(hospital, DayLength.dayNumber(server.overworld()) << MASK_BITS | doneMask(hospital) | 1 << v.index);
        server.overworld().setAttached(DONE, Map.copyOf(m));
    }

    /** Only for players who are in the hospital: the others didn't ask for this. */
    private static void tell(UUID hospital, Component msg) {
        for (ServerPlayer p : inside(hospital)) p.sendSystemMessage(msg);
    }

    private static List<ServerPlayer> inside(UUID hospital) {
        return server.getPlayerList().getPlayers().stream().filter(p -> Claims.isMember(p, hospital) && hospital.equals(Claims.ownerAt(p.level(), p.blockPosition()))).toList();
    }

    /** For the entrance doors: is a patient of this hospital walking in this area? */
    public static boolean patientIn(Level level, UUID hospital, AABB area) {
        return hospital != null && !level.getEntitiesOfClass(PatientEntity.class, area, e -> hospital.equals(e.hospital()) && !e.isPassenger() && !e.isSleeping()).isEmpty();
    }

    // ── who comes today ──

    /** The patient with this number today. The same number gives the same patient, as long as the same rooms work. */
    private static Visit create(UUID hospital, long day, int index) {
        List<Case> cases = new ArrayList<>(PatientCases.all());
        Collections.shuffle(cases, new Random(hospital.getLeastSignificantBits() ^ day * 31));
        Random random = new Random(hospital.getMostSignificantBits() ^ day * 31 + index * 7919L);
        for (int i = 0; i < 4; i++) random.nextInt();   // neighbouring seeds start out alike
        int tier = Hospital.tier(hospital).ordinal(), roll = random.nextInt(100);
        Kind kind = roll < SIMPLE[tier] ? Kind.SIMPLE : roll < SIMPLE[tier] + ONE_TEST[tier] ? Kind.TEST : Kind.RARE;
        for (int k = kind.ordinal(); k >= 0; k--) for (int i = 0; i < cases.size(); i++) {
            Case c = cases.get((index + i) % cases.size());
            Kind want = Kind.values()[k];
            List<Cause> fits = c.causes().stream().filter(x -> x.kind() == want && solvable(hospital, x)).toList();
            if (fits.isEmpty()) continue;
            int who = random.nextInt(LOOKS.length);
            return new Visit(index, c, fits.get(random.nextInt(fits.size())), NAMES[who][random.nextInt(NAMES[who].length)], LOOKS[who],
                    want != Kind.SIMPLE && Rooms.working(hospital, Room.EMERGENCY) > 0 && random.nextInt(100) < URGENT, random);
        }
        return null;
    }

    private static boolean solvable(UUID hospital, Cause c) {
        return c.needs().stream().allMatch(r -> Rooms.working(hospital, r) > 0) && (!c.operation() || Rooms.working(hospital, Room.OPERATING_ROOM) > 0);
    }

    // ── every few ticks ──

    public static void tick(MinecraftServer s) {
        if (s.getTickCount() % STEP != 0) return;
        for (UUID hospital : List.copyOf(SESSIONS.keySet())) {
            Session session = SESSIONS.get(hospital);
            if (session.open) step(hospital, session);
        }
    }

    private static void step(UUID hospital, Session s) {
        String why = closedBecause(hospital);
        if (why == null && s.day != DayLength.dayNumber(server.overworld())) why = "A new day.";
        if (why != null) {
            close(hospital, "The Spreekuur is over: " + why.substring(0, 1).toLowerCase(java.util.Locale.ROOT) + why.substring(1));
            return;
        }
        GlobalPos desk = Claims.coreOf(hospital);
        ServerLevel level = server.getLevel(desk.dimension());
        long now = server.overworld().getGameTime();
        if (!inside(hospital).isEmpty()) s.lastInside = now;
        int done = doneMask(hospital), left = 0;
        for (int i = 0; i < perDay(hospital); i++) if ((done >> i & 1) == 0) left++;
        if (left == 0) {
            close(hospital, "That was everyone for today. The waiting room is empty, take a picture.");
            return;
        }
        for (Visit v : s.visits.values()) if (v.here()) care(hospital, level, s, v);
        if (now >= s.next && now - s.lastInside < NOBODY_HOME && level != null && level.isPositionEntityTicking(desk.pos())) {
            boolean came = arrive(hospital, level, desk.pos(), s, done);
            s.next = now + (came ? BETWEEN : RETRY);
        }
    }

    /** The next patient walks in, if there is a seat or a bed. */
    private static boolean arrive(UUID hospital, ServerLevel level, BlockPos desk, Session s, int done) {
        int index = 0;
        while (index < perDay(hospital) && ((done >> index & 1) != 0 || s.visits.containsKey(index) && s.visits.get(index).here())) index++;
        if (index == perDay(hospital)) return false;
        Visit v = s.visits.get(index);
        if (v == null) v = create(hospital, s.day, index);
        if (v == null) return false;
        PatientEntity e = PATIENT.create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
        if (e == null || !findPlace(hospital, level, s, v)) return false;
        BlockPos from = findSpawn(level, desk, e, v.stand, s.failed >= SPAWN_PATIENCE);
        if (from == null) {
            s.failed++;
            v.seat = v.bed = v.stand = null;
            return false;
        }
        s.failed = 0;
        s.visits.put(index, v);
        e.snapTo(from.getX() + 0.5, from.getY(), from.getZ() + 0.5, level.getRandom().nextFloat() * 360, 0);
        e.admit(hospital, v.id, v.look, v.name);
        e.showPatience(v.patience);
        level.addFreshEntity(e);
        v.entity = e;
        v.testing = null;
        e.walkTo(v.stand);
        for (ServerPlayer p : inside(hospital)) p.sendOverlayMessage(Component.literal("🤒 " + v.name + (v.bed != null ? " is on the way to the Spoed. Hurry." : " is on the way in.")).withStyle(ChatFormatting.YELLOW));
        Dossier.refreshSpreekuur(server, hospital);
        return true;
    }

    /** Somewhere outside, with a way in. anywhere: give up on the way in, they'll take the lift. */
    static BlockPos findSpawn(ServerLevel level, BlockPos desk, PatientEntity e, BlockPos goal, boolean anywhere) {
        BlockPos fallback = null;
        for (int i = 0; i < SPAWN_TRIES; i++) {
            double angle = level.getRandom().nextDouble() * Math.PI * 2, far = SPAWN_MIN + level.getRandom().nextDouble() * (SPAWN_MAX - SPAWN_MIN);
            int x = desk.getX() + (int) (Math.cos(angle) * far), z = desk.getZ() + (int) (Math.sin(angle) * far);
            if (!level.isPositionEntityTicking(new BlockPos(x, desk.getY(), z))) continue;
            BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
            int dy = Math.abs(at.getY() - desk.getY());
            if (dy > SPAWN_DY || !Doctors.canStand(level, at) || level.getNearestPlayer(x, at.getY(), z, 5, false) != null) continue;
            e.snapTo(x + 0.5, at.getY(), z + 0.5);
            e.setOnGround(true);   // or it won't look for a path
            if (e.canReach(goal)) return at;
            if (fallback == null || dy < Math.abs(fallback.getY() - desk.getY())) fallback = at;
        }
        return !anywhere ? null : fallback != null ? fallback : goal;
    }

    /** The beds of the Emergency Department that patients are in or walk to. */
    static Set<BlockPos> bedsInUse(UUID hospital) {
        Set<BlockPos> out = new HashSet<>();
        for (Visit v : present(hospital)) if (v.bed != null) out.add(v.bed);
        return out;
    }

    /** A bed in the Emergency Department for who can't wait, or else a seat in the Waiting Room. */
    private static boolean findPlace(UUID hospital, ServerLevel level, Session s, Visit v) {
        v.seat = v.bed = v.stand = null;
        if (v.urgent && bedsInUse(hospital).size() < Beds.max(hospital, Room.EMERGENCY)) v.bed = Beds.find(level, hospital, Room.EMERGENCY);
        if (v.bed == null) return findSeat(hospital, level, s, v);
        v.stand = Beds.besides(level, v.bed);
        return true;
    }

    /** Picks a free seat near the Waiting Room's block. */
    private static boolean findSeat(UUID hospital, ServerLevel level, Session s, Visit v) {
        BlockPos room = Rooms.blockOf(hospital, Room.WAITING_ROOM, level);
        if (room == null) return false;
        Set<BlockPos> reserved = new HashSet<>();
        for (Visit o : s.visits.values()) if (o != v && o.here() && o.seat != null) reserved.add(o.seat);
        List<BlockPos> seats = new ArrayList<>();
        int r = RoomBlock.RANGE;
        for (BlockPos pos : BlockPos.betweenClosed(room.offset(-r, -r, -r), room.offset(r, r, r)))
            if (standBefore(level, pos) != null && !reserved.contains(pos) && !BenchSeat.taken(level, pos) && hospital.equals(Claims.ownerAt(level, pos))) seats.add(pos.immutable());
        if (seats.isEmpty()) return false;
        seats.sort(java.util.Comparator.comparingDouble(p -> p.distSqr(room)));
        v.seat = seats.get(0);
        v.stand = standBefore(level, v.seat);
        return true;
    }

    /** The floor in front of a free seat, or null if this isn't a place to sit. A staircase isn't: people would trip over them. */
    private static BlockPos standBefore(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        Direction front = BenchSeat.front(state);
        if (front == null || !Doctors.open(level, pos.above())) return null;
        BlockPos before = pos.relative(front);
        if (!Doctors.canStand(level, before)) return null;
        if (state.getBlock() instanceof StairBlock && (level.getBlockState(before.below()).getBlock() instanceof StairBlock
                || level.getBlockState(pos.relative(front.getOpposite()).above()).getBlock() instanceof StairBlock)) return null;
        return before;
    }

    /** Looks after somebody who is in the hospital: sitting or lying down, and going to another room and back. */
    private static void care(UUID hospital, ServerLevel level, Session s, Visit v) {
        PatientEntity e = v.entity;
        if (v.testing != null) {
            if (Rooms.working(hospital, v.testing) == 0) {
                v.testing = null;   // the room is gone: back to the waiting room, and the patience they lost stays lost
                sitAgain(hospital, level, s, v);
            } else if (e.arrived() && (v.testLeft -= STEP) <= 0) {
                finishTest(hospital, v);
                sitAgain(hospital, level, s, v);
            }
            return;
        }
        if (e.isPassenger()) {
            // with every doctor away on a call, they read the magazines
            if (!inside(hospital).isEmpty() && (v.sitting += STEP) % SEATED_TICKS == 0) spend(hospital, v, 1);
            return;
        }
        if (e.isSleeping()) {
            if ((v.lying += STEP) % URGENT_TICKS == 0) spend(hospital, v, 1);
        } else if (v.bed != null) {
            if (!Beds.usable(level, v.bed)) sitAgain(hospital, level, s, v);
            else if (e.arrived()) Beds.lie(e, v.bed);
        } else if (v.seat == null || standBefore(level, v.seat) == null) {
            if (server.getTickCount() % 40 == 0) sitAgain(hospital, level, s, v);
        } else if (e.arrived() && !BenchSeat.sit(e, v.seat, BenchSeat.front(level.getBlockState(v.seat)))) sitAgain(hospital, level, s, v);
    }

    private static void sitAgain(UUID hospital, ServerLevel level, Session s, Visit v) {
        if (findPlace(hospital, level, s, v)) v.entity.walkTo(v.stand);
    }

    private static void goHome(Visit v) {
        if (v.here()) v.entity.leave(exit(v.entity));
        v.seat = v.bed = v.stand = null;
        v.testing = null;
    }

    /** A place outside to walk to, or null. */
    static BlockPos exit(PatientEntity e) {
        ServerLevel level = (ServerLevel) e.level();
        GlobalPos desk = Claims.coreOf(e.hospital());
        if (desk == null || desk.dimension() != level.dimension()) return null;
        for (int i = 0; i < SPAWN_TRIES; i++) {
            double angle = level.getRandom().nextDouble() * Math.PI * 2;
            BlockPos at = new BlockPos(desk.pos().getX() + (int) (Math.cos(angle) * SPAWN_MAX), 0, desk.pos().getZ() + (int) (Math.sin(angle) * SPAWN_MAX));
            if (!level.isPositionEntityTicking(new BlockPos(at.getX(), desk.pos().getY(), at.getZ()))) continue;
            at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at);
            if (Math.abs(at.getY() - desk.pos().getY()) <= SPAWN_DY && Doctors.canStand(level, at)) return at;
        }
        return null;
    }

    // ── the patient's file ──

    /** The patient with this id, if they are here. */
    public static Visit visit(UUID hospital, UUID id) {
        for (Visit v : present(hospital)) if (v.id.equals(id)) return v;
        return null;
    }

    /** Right-clicked a patient. */
    public static void openFile(ServerPlayer p, UUID hospital, UUID id) {
        String why = Ward.stay(hospital, id) != null ? Ward.fileBlocker(p, hospital, id) : fileBlocker(p, hospital, id);
        if (why != null) p.sendOverlayMessage(Component.literal(why).withStyle(ChatFormatting.RED));
        else Dossier.openPatient(p, hospital, id);
    }

    /** Why this player can't treat anybody in this hospital, or null. */
    static String doctorBlocker(ServerPlayer p, UUID hospital) {
        if (!Claims.isMember(p, hospital)) return "That's not your patient. You don't work here.";
        return Career.rank(p).tier < RANK_TIER ? "You must be at least a Stagiair to see patients." : null;
    }

    /** Why this player can't treat that patient now, or null. */
    public static String fileBlocker(ServerPlayer p, UUID hospital, UUID id) {
        String why = doctorBlocker(p, hospital);
        if (why != null) return why;
        Visit v = visit(hospital, id);
        if (v == null) return "That patient has left.";
        return v.entity.level() != p.level() || v.entity.distanceToSqr(p) > REACH * REACH ? "Go to your patient first." : null;
    }

    public static String testBlocker(UUID hospital, Visit v, Room room) {
        return !PatientCases.TESTS.containsKey(room) || Rooms.working(hospital, room) == 0 ? "The " + room.displayName + " isn't working." : v.tested(room) ? "Already done." : null;
    }

    public static int testCost(UUID hospital, Room room) { return Rooms.working(hospital, room) >= 2 ? TEST_COST - 1 : TEST_COST; }

    public static void ask(ServerPlayer p, UUID hospital, UUID id, int question) {
        Visit v = checked(p, hospital, id);
        if (v == null || question < 0 || question >= PatientCases.QUESTIONS || v.asked[question] || busy(p, v)) return;
        v.asked[question] = true;
        spend(hospital, v, QUESTION_COST);
    }

    public static void listen(ServerPlayer p, UUID hospital, UUID id) {
        Visit v = checked(p, hospital, id);
        if (v == null || v.listened || busy(p, v)) return;
        if (Career.countItem(p, ModItems.STETHOSCOPE) == 0) {
            p.sendOverlayMessage(Component.literal("You need a Stethoscope with you.").withStyle(ChatFormatting.RED));
            return;
        }
        v.listened = true;
        p.level().playSound(null, v.entity.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 0.6f, 1.2f);
        spend(hospital, v, LISTEN_COST);
    }

    /** They walk to the room, get examined, and walk back. */
    public static void test(ServerPlayer p, UUID hospital, UUID id, Room room) {
        Visit v = checked(p, hospital, id);
        if (v == null || busy(p, v)) return;
        String why = testBlocker(hospital, v, room);
        ServerLevel level = p.level();
        BlockPos block = why == null ? Rooms.blockOf(hospital, room, level) : null, stand = block == null ? null : Doctors.standNear(level, block);
        if (why == null && stand == null) why = "Nobody can reach the " + room.displayName + ".";
        if (why != null) {
            p.sendOverlayMessage(Component.literal(why).withStyle(ChatFormatting.RED));
            return;
        }
        int cost = testCost(hospital, room);
        if (v.patience > cost) {
            v.testing = room;
            v.testLeft = TEST_TICKS;
            v.seat = v.bed = null;
            v.entity.walkTo(stand);
        }
        spend(hospital, v, cost);
    }

    private static void finishTest(UUID hospital, Visit v) {
        Room room = v.testing;
        v.testing = null;
        v.tested.add(room);
        if (Rooms.working(hospital, room) >= 3) for (Cause c : v.choices) if (c != v.cause && !v.ruledOut.contains(c)) {
            v.ruledOut.add(c);
            break;
        }
        for (ServerPlayer p : inside(hospital)) p.sendOverlayMessage(Component.literal("📋 The " + room.displayName + " results of " + v.name + " are in.").withStyle(ChatFormatting.AQUA));
        Dossier.refreshSpreekuur(server, hospital);
    }

    private static boolean busy(ServerPlayer p, Visit v) {
        if (v.testing != null) p.sendOverlayMessage(Component.literal(v.name + " is off to the " + v.testing.displayName + ".").withStyle(ChatFormatting.RED));
        return v.testing != null;
    }

    private static Visit checked(ServerPlayer p, UUID hospital, UUID id) {
        String why = fileBlocker(p, hospital, id);
        if (why == null) return visit(hospital, id);
        p.sendOverlayMessage(Component.literal(why).withStyle(ChatFormatting.RED));
        return null;
    }

    /** Uses up patience. At 0 they walk out, and nobody gets paid. */
    private static void spend(UUID hospital, Visit v, int cost) {
        v.patience = Math.max(0, v.patience - cost);
        if (v.entity != null) v.entity.showPatience(v.patience);
        if (v.patience == 0) {
            setDone(hospital, v);
            tell(hospital, Component.literal("🚶 " + v.name + " lost patience and left. \"I'll ask the internet.\"").withStyle(ChatFormatting.GOLD));
            goHome(v);
        }
        Dossier.refreshSpreekuur(server, hospital);
    }

    /** Why the doctor can't give this treatment now, or null. It says nothing about whether it's the right one. */
    public static String treatBlocker(ServerPlayer p, UUID hospital, Cause c) {
        if (c.operation() && Rooms.working(hospital, Room.OPERATING_ROOM) == 0) return "You need a working Operating Room for that.";
        if (c.item() != null && Career.countItem(p, c.item()) == 0) return "You need " + c.treatment() + " with you.";
        return null;
    }

    /** The doctor has decided: choice is the number of the diagnosis in the file. The first colleague to treat a patient gets paid. */
    public static void treat(ServerPlayer p, UUID hospital, UUID id, int choice) {
        Visit v = checked(p, hospital, id);
        if (v == null || choice < 0 || choice >= v.choices.size() || busy(p, v)) return;
        Cause c = v.choices.get(choice);
        String why = treatBlocker(p, hospital, c);
        if (why != null) {
            p.sendOverlayMessage(Component.literal(why).withStyle(ChatFormatting.RED));
            return;
        }
        if (c.item() != null) Career.removeItem(p, c.item(), 1);
        setDone(hospital, v);
        if (c == v.cause) cured(p, hospital, v);
        else {
            String line = BAD[p.getRandom().nextInt(BAD.length)];
            p.level().playSound(null, v.entity.blockPosition(), SoundEvents.VILLAGER_NO, SoundSource.NEUTRAL, 1f, 1f);
            p.sendSystemMessage(Component.literal("✖ It wasn't " + c.diagnosis() + ". It was: " + v.cause.diagnosis() + ".").withStyle(ChatFormatting.RED));
            tell(hospital, Component.literal("⭐ " + v.name + ": \"" + line + "\"").withStyle(ChatFormatting.GOLD));
            if (p.getRandom().nextInt(100) < ANGRY_CHANCE && AngryPatient.replace(v.entity, p, v.name, Hospital.tier(hospital).ordinal()))
                tell(hospital, Component.literal("💢 " + v.name + " wants to speak to the manager. That's you.").withStyle(ChatFormatting.RED));
            goHome(v);
        }
        Dossier.refreshSpreekuur(server, hospital);
    }

    private static void cured(ServerPlayer p, UUID hospital, Visit v) {
        Kind kind = v.cause.kind();
        int extra = Wallet.supplement(p, kind.euros);
        Wallet.add(p, kind.euros + extra);
        MobRewards.pay(p, kind.xp);
        p.level().playSound(null, v.entity.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 1f, 1f);
        p.sendSystemMessage(Component.literal("✔ " + v.cause.diagnosis() + ", well spotted. +" + Wallet.format(kind.euros) + Wallet.supplementText(extra) + ", +" + kind.xp + " XP.").withStyle(ChatFormatting.GREEN));
        tell(hospital, Component.literal("⭐⭐⭐⭐⭐ " + v.name + ": \"" + GOOD[p.getRandom().nextInt(GOOD.length)] + "\"").withStyle(ChatFormatting.GOLD));
        Advancements.grant(p, "spreekuur");
        if (kind == Kind.RARE && p.getRandom().nextInt(100) < STAYS && Ward.admit(hospital, v, v.entity)) {
            v.entity = null;   // the Ward looks after them now
            v.seat = v.bed = v.stand = null;
            tell(hospital, Component.literal("🛏 " + v.name + " stays the night on the Ward. Do your round tomorrow, if you like.").withStyle(ChatFormatting.AQUA));
            return;
        }
        BlockPos table = v.cause.operation() ? Rooms.blockOf(hospital, Room.OPERATING_ROOM, p.level()) : null;
        BlockPos stand = table == null ? null : Doctors.standNear(p.level(), table);
        if (stand == null) goHome(v);
        else v.entity.leave(stand);   // off to the operating table
    }
}
