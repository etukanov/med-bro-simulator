package nl.hospimc.world;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionCheck;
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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;
import nl.hospimc.Config;
import nl.hospimc.HospiMC;
import nl.hospimc.block.EntranceDoorBlock;
import nl.hospimc.block.HospitalDoorBlock;
import nl.hospimc.block.SpoedbordBlockEntity;
import nl.hospimc.career.Career;
import nl.hospimc.career.Wallet;
import nl.hospimc.registry.ModItems;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Rampenplan: the patients come to you. On some in-game days a hospital finds it on its Spoedbord, and decides for itself whether to
 * start it, so nobody is raided while offline. Waves of patients, each from one side, storm the hospital and walk to the reception
 * desk. Doors hold them for a while, guards and colleagues fight them. Reception loses patience for every patient at the desk: when
 * it is gone, the siege is lost. After the last wave comes the minister; beat him and he signs a subsidy for the kas.
 * Losing costs nothing but the reward.
 *
 * <p>Runs in memory: a server restart cancels a siege, and then the hospital may start it again the same day.
 */
public final class Rampenplan {
    public static final String TAG = "hospimc_ramp";
    private static final String OF_TAG = "hospimc_rampof_";
    private static final int COLOR = 0xD02A2A;

    /** Seconds. */
    private static final int PREPARE = 30, BREATHER = 15, TIME_LIMIT = 20 * 60, NOBODY_HOME = 60, SIGN_SECONDS = 5;
    /** Blocks outside the border where a colleague still counts as defending. */
    private static final int GROUNDS = 16;
    private static final int PATIENCE = 100, AT_DESK = 4, MAX_LOSS = 3, BOSS_LOSS = 2, RECOVERY = 2;
    /** Every colleague after the first brings this many percent more patients, like on a call. */
    private static final int EXTRA_PATIENTS_PCT = Calls.EXTRA_PATIENTS_PCT;
    /** What a door can take: one point per second for every patient at it, at most three at once. */
    private static final int DOOR_STRENGTH = 12, DOOR_OPEN_TICKS = 160;
    /** Seconds without getting anywhere before a patient finds another way in, so nobody can wall themselves in. */
    private static final int LOST_SECONDS = 25;
    /** Patients fight whoever is this close; the rest of the time they are on their way to the desk. */
    private static final int SIGHT = 12;
    /** A patient who fights somebody this close has no time to complain at the desk. */
    private static final int BUSY = 4;
    /** A defender has to have been there this many seconds for their share. */
    private static final int MIN_SECONDS = 60;

    /** How hard it gets depends on the hospital. */
    private record Strength(int waves, int patients, double health, double damage, int armor, int bossHealth, int bossDamage, int bossArmor, int subsidy, int reports) {}

    private static final Map<Hospital.Tier, Strength> LEVELS = Map.of(
            Hospital.Tier.PRAKTIJK, new Strength(3, 6, 2.3, 1.5, 5, 390, 9, 10, 400, 2),
            Hospital.Tier.KLINIEK, new Strength(3, 8, 2.6, 1.7, 6, 525, 10, 11, 800, 3),
            Hospital.Tier.REGIONAAL, new Strength(4, 8, 2.8, 1.9, 8, 680, 12, 12, 1600, 4),
            Hospital.Tier.ZIEKENHUISNETWERK, new Strength(4, 9, 3.2, 2.1, 10, 900, 14, 14, 3000, 5),
            Hospital.Tier.UZ, new Strength(5, 10, 3.8, 2.4, 12, 1150, 15, 16, 5000, 6));

    /** Who turns up. The first wave is always Monday morning, the others are drawn. */
    private enum Wave {
        MONDAY("Monday Morning", "Everyone waited until after the weekend.", 0, () -> List.of(EntityTypes.ZOMBIE, EntityTypes.ZOMBIE, EntityTypes.HUSK)),
        SCHOOL_TRIP("The School Trip", "Thirty toddlers, one nosebleed, zero teachers.", 0, () -> List.of(EntityTypes.ZOMBIE)),
        SKI_BUS("The Ski Bus", "Broken legs. All of them. They kept the poles.", 0, () -> List.of(EntityTypes.SKELETON, EntityTypes.STRAY, EntityTypes.ZOMBIE)),
        FESTIVAL("The Festival Shuttle", "Dehydrated, sunburnt and not telling you what they took.", 0, () -> List.of(EntityTypes.HUSK, EntityTypes.HUSK, EntityTypes.SPIDER)),
        GOOGLED("Everyone Who Googled It", "They brought printouts. And a second opinion.", 1, () -> List.of(EntityTypes.ZOMBIE_VILLAGER, EntityTypes.BOGGED, EntityTypes.CAVE_SPIDER)),
        COMPLAINTS("The Complaints Department", "They'd like to speak to whoever is in charge. With an axe.", 2, () -> List.of(EntityTypes.VINDICATOR, EntityTypes.PILLAGER, EntityTypes.ZOMBIE));

        final String title, text;
        final int minTier;
        final Supplier<List<EntityType<? extends Mob>>> pool;

        Wave(String title, String text, int minTier, Supplier<List<EntityType<? extends Mob>>> pool) {
            this.title = title;
            this.text = text;
            this.minTier = minTier;
            this.pool = pool;
        }
    }

    private static final String BOSS = "Frank Vandenbroucke", BOSS_TITLE = "Minister of Health",
            BOSS_QUOTE = " \"This hospital is far too popular. We need to talk about your budget.\"";

    private enum Stage { BREAK, WAVE, BOSS, SIGNING }

    /** What we know about one patient. */
    private static final class Patient {
        BlockPos last;
        int stuck;
    }

    private static final class Siege {
        final UUID hospital;
        final Strength level;
        final List<Wave> waves = new ArrayList<>();
        final Map<UUID, Patient> patients = new HashMap<>();
        /** Colleague → seconds spent defending. */
        final Map<UUID, Integer> defenders = new HashMap<>();
        final Map<BlockPos, Integer> doors = new HashMap<>();
        final ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(), Component.empty(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS);
        Stage stage = Stage.BREAK;
        int seconds, pause = PREPARE, wave = -1, toCome, size, patience = PATIENCE, nobody;
        double side;
        long endsAt;
        UUID boss;
        final Patient bossState = new Patient();
        float bossHealth = 1;
        boolean halfway;
        ServerBossEvent bossBar;

        Siege(UUID hospital, Strength level) {
            this.hospital = hospital;
            this.level = level;
        }

        int left() { return toCome + patients.size(); }

        Wave current() { return waves.get(Math.min(wave, waves.size() - 1)); }
    }

    /** Hospital → the in-game day of its last siege. */
    private static final AttachmentType<Map<UUID, Long>> LAST = AttachmentRegistry.create(HospiMC.id("hospital_rampenplan"),
            b -> b.persistent(Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.LONG)).initializer(Map::of));
    private static final Map<UUID, Siege> SIEGES = new HashMap<>();
    /** Put on the board by an operator, whatever the day says. */
    private static final Set<UUID> FORCED = new HashSet<>();
    /** The day we last told a hospital that there is one. */
    private static final Map<UUID, Long> TOLD = new HashMap<>();
    private static MinecraftServer server;

    private Rampenplan() {}

    public static void setServer(MinecraftServer s) { server = s; }

    public static void clear() {
        for (Siege s : SIEGES.values()) hideBars(s);
        SIEGES.clear();
        FORCED.clear();
        TOLD.clear();
    }

    public static void init() {
        // A stray arrow would have the patients fight each other instead of storming the hospital.
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> !victim.entityTags().contains(TAG)
                || source.getEntity() == null || !source.getEntity().entityTags().contains(TAG));
        // The minister isn't somebody you kill: at the end he gives in and signs the budget.
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
            if (!(entity instanceof Mob m) || !(entity.level() instanceof ServerLevel level) || !entity.entityTags().contains(TAG)) return true;
            Siege s = SIEGES.get(hospitalOf(entity));
            if (s == null || !entity.getUUID().equals(s.boss)) return true;
            if (s.stage == Stage.BOSS) giveIn(level, s, m);
            m.setHealth(1);
            return false;
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (!(entity.level() instanceof ServerLevel level) || !entity.entityTags().contains(TAG)) return;
            Siege s = SIEGES.get(hospitalOf(entity));
            if (s == null) return;
            boolean byPlayer = source.getEntity() instanceof ServerPlayer;
            if (s.patients.remove(entity.getUUID()) != null && byPlayer) patientLoot(level, entity);
        });
        CommandRegistrationCallback.EVENT.register((d, ctx, sel) -> d.register(Commands.literal("call").then(Commands.literal("admin")
                .requires(Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER)))
                .then(Commands.literal("rampenplan").executes(c -> {
                    UUID h = Claims.hospitalOf(c.getSource().getPlayerOrException());
                    if (h == null) {
                        c.getSource().sendFailure(Component.literal("You need a hospital first."));
                        return 0;
                    }
                    adminOffer(h);
                    c.getSource().sendSuccess(() -> Component.literal("There's a Rampenplan on your Spoedbord now."), false);
                    return 1;
                })))));
    }

    /** The hospital is gone for good. */
    static void forget(UUID hospital) {
        Siege s = SIEGES.get(hospital);
        if (s != null) end(s);
        FORCED.remove(hospital);
        TOLD.remove(hospital);
        Map<UUID, Long> m = new HashMap<>(last());
        if (m.remove(hospital) != null) server.overworld().setAttached(LAST, Map.copyOf(m));
    }

    // ───────────────────────────── when it is on the board ─────────────────────────────

    private static Map<UUID, Long> last() { return server.overworld().getAttachedOrElse(LAST, Map.of()); }

    /** Is there one on this hospital's Spoedbord today? The day decides, so logging in again or a restart changes nothing. */
    public static boolean isOffered(UUID hospital) {
        if (server == null || hospital == null || SIEGES.containsKey(hospital)) return false;
        if (FORCED.contains(hospital)) return true;
        Config c = Config.get();
        long today = DayLength.dayNumber(server.overworld());
        Long last = last().get(hospital);
        if (last != null && today - last <= Math.max(0, c.rampenplanRestDays)) return false;
        long seed = server.overworld().getSeed() ^ hospital.getMostSignificantBits() ^ Long.rotateLeft(hospital.getLeastSignificantBits(), 17) ^ today * 0x9E3779B97F4A7C15L;
        return new SplittableRandom(seed).nextDouble() * 100 < c.rampenplanChancePercent;
    }

    public static boolean isRunning(UUID hospital) { return SIEGES.containsKey(hospital); }

    /** Does this mob belong to a siege that is still going on? (see Leftovers) */
    static boolean isRunning(Mob m) {
        Siege s = SIEGES.get(hospitalOf(m));
        return s != null && (s.patients.containsKey(m.getUUID()) || m.getUUID().equals(s.boss));
    }

    /** True while p is at home defending. */
    public static boolean isDefending(ServerPlayer p) {
        UUID h = Claims.hospitalOf(p);
        return h != null && SIEGES.containsKey(h) && onGrounds(p, h);
    }

    private static UUID hospitalOf(Entity e) {
        for (String t : e.entityTags()) if (t.startsWith(OF_TAG)) return UUID.fromString(t.substring(OF_TAG.length()));
        return null;
    }

    /** Why p can't start it now, or null. */
    public static String blocker(ServerPlayer p) {
        UUID h = Claims.hospitalOf(p);
        GlobalPos core = h == null ? null : Claims.coreOf(h);
        if (core == null) return "You need a hospital with a Reception Desk first.";
        if (SIEGES.containsKey(h)) return "It has already started. Look out of the window.";
        if (!isOffered(h)) return "Not today.";
        if (!core.dimension().equals(Level.OVERWORLD)) return "The buses only drive in the overworld.";
        if (!h.equals(Claims.ownerAt(p.level(), p.blockPosition()))) return "You can only start this inside your own hospital.";
        if (HospitalSettings.on(h, HospitalSettings.Switch.CALLS_MANAGERS) && !Claims.manages(h, p.getUUID()))
            return "Only a Ziekenhuismanager or the Hoofdgeneesheer can start this here (hospital settings).";
        if (Calls.hasCall(h)) return "Your hospital is on a call. Finish it first.";
        return null;
    }

    public static boolean start(ServerPlayer p) {
        String why = blocker(p);
        if (why != null) {
            p.sendOverlayMessage(Component.literal(why).withStyle(ChatFormatting.RED));
            return false;
        }
        begin(Claims.hospitalOf(p), p.getPlainTextName());
        return true;
    }

    /** Why an operator can't start one at this hospital right now, or null. They skip the day's chance and the hospital's own rules. */
    public static String adminBlocker(UUID h) {
        GlobalPos core = Claims.coreOf(h);
        if (core == null) return "This hospital has no Reception Desk right now.";
        if (!core.dimension().equals(Level.OVERWORLD)) return "The buses only drive in the overworld.";
        if (SIEGES.containsKey(h)) return "It has already started.";
        if (Calls.hasCall(h)) return "This hospital is on a call.";
        if (colleagues(h).stream().noneMatch(p -> onGrounds(p, h))) return "Nobody is home to defend it.";
        return null;
    }

    /** Operator: starts one right now. False if it can't (see {@link #adminBlocker}). */
    public static boolean adminStart(UUID h) {
        if (adminBlocker(h) != null) return false;
        begin(h, "Somebody at the ministry");
        return true;
    }

    /** Operator: puts one on this hospital's Spoedbord, whatever the day says. They start it themselves. */
    public static void adminOffer(UUID h) { FORCED.add(h); }

    /** Operator: calls it off. It doesn't count, so the hospital can have another one soon. */
    public static boolean adminStop(UUID h) {
        Siege s = SIEGES.get(h);
        if (s == null) return false;
        for (ServerPlayer p : colleagues(h)) p.sendSystemMessage(Component.literal("📡 False alarm: the ministry called the Rampenplan off. The patients went home.").withStyle(ChatFormatting.GOLD));
        end(s);
        return true;
    }

    private static void begin(UUID h, String who) {
        var random = server.overworld().getRandom();
        Hospital.Tier tier = Hospital.tier(h);
        Siege s = new Siege(h, LEVELS.get(tier));
        List<Wave> rest = new ArrayList<>(List.of(Wave.values()));
        rest.remove(Wave.MONDAY);
        rest.removeIf(w -> w.minTier > tier.ordinal());
        Collections.shuffle(rest, new java.util.Random(random.nextLong()));
        s.waves.add(Wave.MONDAY);
        s.waves.addAll(rest.subList(0, s.level.waves - 1));
        s.side = random.nextDouble() * 360;
        s.endsAt = server.overworld().getGameTime() + 20L * TIME_LIMIT;
        SIEGES.put(h, s);
        FORCED.remove(h);
        ServerLevel level = server.overworld();
        BlockPos desk = Claims.coreOf(h).pos();
        level.playSound(null, desk, SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 8f, 0.9f);
        for (ServerPlayer m : colleagues(h)) {
            title(m, Component.literal("RAMPENPLAN").withStyle(ChatFormatting.RED, ChatFormatting.BOLD), Component.literal("Everybody is coming. Everybody.").withStyle(ChatFormatting.GRAY));
            m.sendSystemMessage(Component.literal("━━━ 🚨 RAMPENPLAN ━━━").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
            m.sendSystemMessage(Component.literal(who + " opened the doors to everyone. " + s.level.waves + " waves are coming for your reception desk, then the Minister of Health himself."
                    + " Keep them away from it: it has only so much patience.").withStyle(ChatFormatting.GRAY));
            m.sendSystemMessage(Component.literal("First wave in " + PREPARE + " seconds, " + from(s) + ". Close the doors!").withStyle(ChatFormatting.AQUA));
        }
        server.getPlayerList().broadcastSystemMessage(Component.literal("📡 Police scanner: " + Hospital.name(h) + " has declared a Rampenplan. Avoid the area. Or don't.").withStyle(ChatFormatting.GOLD), false);
        HospiMC.LOGGER.info("{} started a Rampenplan at {}", who, desk);
    }

    /** Gives up. */
    public static void giveUp(ServerPlayer p) {
        Siege s = SIEGES.get(Claims.hospitalOf(p));
        if (s != null) lose(s, p.getPlainTextName() + " put up a sign: \"Closed for lunch\". The patients went home.");
    }

    // ───────────────────────────── every second ─────────────────────────────

    public static void tick(MinecraftServer srv) {
        if (srv.getTickCount() % 20 != 0) return;
        if (srv.getTickCount() % 200 == 0) announce();
        for (Siege s : List.copyOf(SIEGES.values())) tick(srv.overworld(), s);
    }

    /** Tells whoever is online, once a day, that it is on the board. */
    private static void announce() {
        long today = DayLength.dayNumber(server.overworld());
        for (UUID h : Claims.cores().keySet()) {
            if (TOLD.getOrDefault(h, -1L) == today || colleagues(h).isEmpty() || !isOffered(h)) continue;
            TOLD.put(h, today);
            HospitalSettings.tellMembers(h, Component.literal("🚨 The government is worried about " + Hospital.name(h) + ": there's a Rampenplan on your Spoedbord today. Start it if you dare.").withStyle(ChatFormatting.GOLD));
        }
    }

    private static void tick(ServerLevel level, Siege s) {
        GlobalPos core = Claims.coreOf(s.hospital);
        if (core == null || !core.dimension().equals(level.dimension())) {
            lose(s, "There's no Reception Desk any more, so nobody knew where to queue.");
            return;
        }
        BlockPos desk = core.pos();
        if (s.stage == Stage.SIGNING) {
            sign(level, s, desk);
            return;
        }
        s.seconds++;
        List<ServerPlayer> defending = colleagues(s.hospital).stream().filter(p -> onGrounds(p, s.hospital)).toList();
        for (ServerPlayer p : defending) if (s.defenders.merge(p.getUUID(), 1, Integer::sum) == 10) Burnout.onCallStarted(p);
        s.nobody = defending.isEmpty() ? s.nobody + 1 : 0;
        if (s.nobody >= NOBODY_HOME) {
            lose(s, "Nobody was left to defend the hospital. The patients treated each other.");
            return;
        }
        if (level.getGameTime() > s.endsAt) {
            lose(s, "It took so long that the patients got better by themselves.");
            return;
        }
        s.doors.keySet().removeIf(pos -> !(level.getBlockState(pos).getBlock() instanceof DoorBlock));

        int loss = s.stage == Stage.BREAK ? 0 : (patients(level, s, desk) + 1) / 2;   // one point for every two patients at the desk
        switch (s.stage) {
            case BREAK -> {
                s.patience = Math.min(PATIENCE, s.patience + RECOVERY);
                if (--s.pause <= 0) nextWave(level, s, defending.size());
                else if (s.pause <= 5) for (ServerPlayer p : defending) p.playSound(SoundEvents.NOTE_BLOCK_PLING.value(), 0.7f, 1f);
            }
            case WAVE -> {
                if (!defending.isEmpty()) send(level, s, desk, defending.size());
                if (s.left() == 0) {
                    s.stage = Stage.BREAK;
                    s.pause = BREATHER;
                    s.side = level.getRandom().nextDouble() * 360;
                    boolean last = s.wave + 1 >= s.waves.size();
                    for (ServerPlayer p : colleagues(s.hospital)) p.sendSystemMessage(Component.literal("✔ " + s.current().title + " is treated. "
                            + (last ? "A black car is arriving " : "Next wave in " + BREATHER + " seconds, ") + from(s) + ".").withStyle(ChatFormatting.GREEN));
                }
            }
            case BOSS -> loss += boss(level, s, desk, defending);
        }
        if (loss > 0) {
            int before = s.patience;
            s.patience -= Math.min(MAX_LOSS, loss);
            level.playSound(null, desk, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 2f, 0.7f);
            level.sendParticles(ParticleTypes.ANGRY_VILLAGER, desk.getX() + 0.5, desk.getY() + 1.4, desk.getZ() + 0.5, 2, 0.5, 0.2, 0.5, 0);
            for (int warn : new int[]{50, 25}) if (before > warn && s.patience <= warn)
                for (ServerPlayer p : colleagues(s.hospital)) p.sendSystemMessage(Component.literal("🏥 Reception: " + (warn == 50 ? "\"There's a queue here. It isn't a queue any more.\"" : "\"I'm putting my coat on. HELP!\"")
                        + " (" + Math.max(0, s.patience) + "% patience left)").withStyle(ChatFormatting.RED));
            if (s.patience <= 0) {
                lose(s, "Reception ran out of patience and went home. So did the coffee machine.");
                return;
            }
        }
        if (SIEGES.get(s.hospital) == s) bars(level, s, desk);
    }

    private static void nextWave(ServerLevel level, Siege s, int team) {
        s.wave++;
        boolean boss = s.wave >= s.waves.size();
        s.stage = boss ? Stage.BOSS : Stage.WAVE;
        // Half as many patients come along with the minister.
        int patients = boss ? s.level.patients / 2 : s.level.patients + s.wave;
        s.size = s.toCome = Math.max(1, Math.round(patients * (100 + EXTRA_PATIENTS_PCT * Math.max(0, team - 1)) / 100f));
        GlobalPos core = Claims.coreOf(s.hospital);
        level.playSound(null, core.pos(), SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 6f, boss ? 0.7f : 1.1f);
        for (ServerPlayer p : colleagues(s.hospital)) {
            title(p, Component.literal(boss ? "THE MINISTER" : "WAVE " + (s.wave + 1)).withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                    Component.literal(boss ? BOSS : s.current().title).withStyle(ChatFormatting.GRAY));
            p.sendSystemMessage(Component.literal("🚨 " + (boss ? BOSS + ", " + BOSS_TITLE + ", arrives " : s.current().title + ": " + s.size + " patients ") + from(s) + "!").withStyle(ChatFormatting.RED)
                    .append(Component.literal(boss ? BOSS_QUOTE : " " + s.current().text).withStyle(ChatFormatting.GRAY)));
        }
    }

    // ───────────────────────────── the patients ─────────────────────────────

    private static void send(ServerLevel level, Siege s, BlockPos desk, int team) {
        int room = 10 + 3 * team - s.patients.size();
        for (int i = Math.min(4, Math.min(room, s.toCome)); i > 0; i--) {
            List<EntityType<? extends Mob>> pool = s.current().pool.get();
            Mob m = arrive(level, s, desk, pool.get(level.getRandom().nextInt(pool.size())));
            if (m == null) return;   // try again in a second
            s.toCome--;
            s.patients.put(m.getUUID(), new Patient());
            if (m instanceof Zombie z) z.setBaby(s.stage == Stage.WAVE && s.current() == Wave.SCHOOL_TRIP);
            scale(m, Attributes.MAX_HEALTH, s.level.health);
            scale(m, Attributes.ATTACK_DAMAGE, s.level.damage);
            add(m, Attributes.ARMOR, s.level.armor);
            add(m, Attributes.ARMOR_TOUGHNESS, s.level.armor / 3.0);
            set(m, Attributes.FOLLOW_RANGE, SIGHT + 4);
            m.setHealth(m.getMaxHealth());
            join(level, s, m);
        }
    }

    /** Makes a mob outside the border, on the side this wave comes from; not in the world yet. Null if there is no room right now. */
    private static Mob arrive(ServerLevel level, Siege s, BlockPos desk, EntityType<? extends Mob> type) {
        BlockPos pos = spot(level, s, desk);
        Mob m = pos == null ? null : type.create(level, EntitySpawnReason.EVENT);
        if (m == null) return null;
        m.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        m.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.EVENT, null);
        return m;
    }

    private static void join(ServerLevel level, Siege s, Mob m) {
        m.setPersistenceRequired();
        m.setCanPickUpLoot(false);
        m.getNavigation().setCanOpenDoors(true);   // their way leads through the doors, see door()
        m.setPathfindingMalus(PathType.DOOR_IRON_CLOSED, 0);
        m.setPathfindingMalus(PathType.DOOR_WOOD_CLOSED, 0);
        ThemedMobs.addEventPatient(level, m);   // gets its hospital name here
        m.addTag(TAG);
        m.addTag(OF_TAG + s.hospital);
        if (Rooms.working(s.hospital, Rooms.Room.RADIOLOGY) >= 2) glow(m, 20 * TIME_LIMIT);
    }

    /** Just outside the border on the side of this wave; closer when that isn't loaded, and through the back door when there is no surface at all. */
    private static BlockPos spot(ServerLevel level, Siege s, BlockPos desk) {
        RandomSource r = level.getRandom();
        int radius = Claims.radius(s.hospital);
        for (int i = 0; i < 24; i++) {
            double a = Math.toRadians(s.side + (r.nextDouble() - 0.5) * (i < 16 ? 60 : 360));
            double dx = Math.sin(a), dz = -Math.cos(a), toBorder = radius / Math.max(Math.abs(dx), Math.abs(dz));   // the border is a square
            double d = toBorder + 3 + r.nextInt(8);
            BlockPos at = BlockPos.containing(desk.getX() + dx * d, desk.getY(), desk.getZ() + dz * d);
            for (; s.hospital.equals(Claims.ownerAt(level, at)) && d < toBorder + 100; d += 8)   // an annex on this side: from behind it
                at = BlockPos.containing(desk.getX() + dx * (d + 8), desk.getY(), desk.getZ() + dz * (d + 8));
            if (s.hospital.equals(Claims.ownerAt(level, at))) continue;
            if (!level.isPositionEntityTicking(at)) continue;
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at);
            if (Math.abs(top.getY() - desk.getY()) > 24 || !level.getBlockState(top.below()).getFluidState().isEmpty()) continue;
            if (level.getBlockState(top).isAir() && level.getBlockState(top.above()).isAir()) return top;
        }
        return inside(level, desk, 6, 12);
    }

    /** Somewhere to stand near the desk. */
    private static BlockPos inside(ServerLevel level, BlockPos desk, int min, int max) {
        BlockPos pos = Calls.spotNear(level, desk, min, max);
        return pos != null ? pos : Guards.spotNear(level, desk);
    }

    /** Moves everyone along. Returns how many patients are bothering reception. */
    private static int patients(ServerLevel level, Siege s, BlockPos desk) {
        int atDesk = 0;
        Map<BlockPos, Integer> knocking = new HashMap<>();
        for (UUID id : List.copyOf(s.patients.keySet())) {
            Entity e = level.getEntity(id);
            if (!(e instanceof Mob m) || !m.isAlive()) {   // unloaded, cured or fell out of the world: somebody else takes their number
                s.patients.remove(id);
                s.toCome++;
                continue;
            }
            if (march(level, s, m, s.patients.get(id), desk, knocking)) atDesk++;
            if (s.toCome == 0 && s.patients.size() <= 3) glow(m, 60);
        }
        knocking.forEach((door, n) -> knock(level, s, door, n));
        return atDesk;
    }

    /** One second of one patient (or the boss): fight whoever is near, else on to the desk. True if they are at the desk with nobody keeping them busy. */
    private static boolean march(ServerLevel level, Siege s, Mob m, Patient state, BlockPos desk, Map<BlockPos, Integer> knocking) {
        boolean there = Math.max(Math.abs(m.getX() - desk.getX() - 0.5), Math.abs(m.getZ() - desk.getZ() - 0.5)) <= AT_DESK && Math.abs(m.getY() - desk.getY()) <= 3;
        LivingEntity target = m.getTarget();
        if (target == null || !target.isAlive() || m.distanceTo(target) > SIGHT || !m.hasLineOfSight(target)) {
            target = level.getEntitiesOfClass(LivingEntity.class, m.getBoundingBox().inflate(SIGHT, 5, SIGHT), x -> x.isAlive()
                            && (x instanceof ServerPlayer p ? !p.isCreative() && !p.isSpectator() : x instanceof GuardEntity) && m.distanceTo(x) <= SIGHT && m.hasLineOfSight(x))
                    .stream().min(java.util.Comparator.comparingDouble(m::distanceToSqr)).orElse(null);
            m.setTarget(target);
        }
        BlockPos now = m.blockPosition();
        boolean moved = state.last == null || state.last.distSqr(now) >= 2;
        if (moved) state.last = now;
        if (there || moved || target != null && m.distanceTo(target) < 4) state.stuck = 0;
        else state.stuck++;
        if (target == null && !there) {
            m.getNavigation().setRequiredPathLength(96);
            if (m.getNavigation().isDone() || !desk.closerThan(m.getNavigation().getTargetPos(), 3)) m.getNavigation().moveTo(desk.getX() + 0.5, desk.getY(), desk.getZ() + 0.5, 1.1);
        }
        BlockPos door = door(level, m);
        if (door != null) {
            knocking.merge(door, 1, Integer::sum);
            state.stuck = Math.min(state.stuck, LOST_SECONDS / 2);
        }
        if (state.stuck >= LOST_SECONDS) {
            state.stuck = 0;
            BlockPos in = inside(level, desk, 4, 8);
            if (in != null) {
                m.getNavigation().stop();
                m.teleportTo(in.getX() + 0.5, in.getY(), in.getZ() + 0.5);
                level.playSound(null, in, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.HOSTILE, 1.5f, 0.6f);
                level.sendParticles(ParticleTypes.POOF, in.getX() + 0.5, in.getY() + 1, in.getZ() + 0.5, 12, 0.3, 0.6, 0.3, 0.02);
                for (ServerPlayer p : colleagues(s.hospital)) p.sendOverlayMessage(Component.literal("🧺 A patient found the laundry chute!").withStyle(ChatFormatting.YELLOW));
            }
        }
        return there && (target == null || m.distanceTo(target) > BUSY);
    }

    /** The closed door on this patient's way that they are standing at (its lower block), or null. */
    private static BlockPos door(ServerLevel level, Mob m) {
        Path path = m.getNavigation().getPath();
        if (path == null || path.isDone()) return null;
        for (int i = path.getNextNodeIndex(); i < Math.min(path.getNodeCount(), path.getNextNodeIndex() + 2); i++) {
            BlockPos pos = path.getNodePos(i);
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof DoorBlock) || state.getValue(DoorBlock.OPEN) || pos.distToCenterSqr(m.position()) > 2.5 * 2.5) continue;
            return state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER ? pos : pos.below();
        }
        return null;
    }

    private static void knock(ServerLevel level, Siege s, BlockPos door, int patients) {
        if (s.doors.merge(door, Math.min(3, patients), Integer::sum) < DOOR_STRENGTH) {
            level.playSound(null, door, SoundEvents.ZOMBIE_ATTACK_IRON_DOOR, SoundSource.HOSTILE, 1f, 0.9f + level.getRandom().nextFloat() * 0.2f);
            return;
        }
        s.doors.remove(door);
        if (level.getBlockState(door).getBlock() instanceof EntranceDoorBlock) EntranceDoorBlock.hold(level, door, DOOR_OPEN_TICKS);
        else HospitalDoorBlock.staffDoor(level, door, true);
        level.playSound(null, door, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.HOSTILE, 1.5f, 0.7f);
        for (ServerPlayer p : colleagues(s.hospital)) p.sendOverlayMessage(Component.literal("🚪 They got a door open!").withStyle(ChatFormatting.RED));
    }

    // ───────────────────────────── the minister ─────────────────────────────

    /** Returns how much patience the boss costs this second. */
    private static int boss(ServerLevel level, Siege s, BlockPos desk, List<ServerPlayer> defending) {
        if (!defending.isEmpty()) send(level, s, desk, defending.size());
        if (s.boss == null || !(level.getEntity(s.boss) instanceof Mob m)) {   // not there yet, or unloaded
            if (!defending.isEmpty()) spawnBoss(level, s, desk, defending.size());
            return 0;
        }
        if (!m.isAlive()) return 0;
        s.bossHealth = m.getHealth() / m.getMaxHealth();
        s.bossBar.setProgress(Math.clamp(s.bossHealth, 0f, 1f));
        if (!s.halfway && s.bossHealth < 0.5f) {
            s.halfway = true;
            level.playSound(null, m.blockPosition(), SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 4f, 1.3f);
            say(s, "\"The consultation round is over. From now on we do this by royal decree.\"");
        }
        if (BossMoves.isBusy(m)) return 0;
        Map<BlockPos, Integer> knocking = new HashMap<>();
        boolean there = march(level, s, m, s.bossState, desk, knocking);
        knocking.forEach((door, n) -> knock(level, s, door, 3));   // a minister knocks harder
        return there ? BOSS_LOSS : 0;
    }

    private static void spawnBoss(ServerLevel level, Siege s, BlockPos desk, int team) {
        Mob m = arrive(level, s, desk, EntityTypes.VINDICATOR);
        if (m == null) return;
        set(m, Attributes.MAX_HEALTH, s.level.bossHealth * (1 + 0.25 * (team - 1)));
        set(m, Attributes.ATTACK_DAMAGE, s.level.bossDamage);
        set(m, Attributes.ARMOR, s.level.bossArmor);
        set(m, Attributes.ARMOR_TOUGHNESS, s.level.bossArmor / 2.0);
        set(m, Attributes.KNOCKBACK_RESISTANCE, 0.6);
        set(m, Attributes.FOLLOW_RANGE, 24);
        m.setHealth(Math.max(1, m.getMaxHealth() * s.bossHealth));
        m.setCustomName(Component.literal(BOSS).withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        m.setCustomNameVisible(true);
        m.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.SURGICAL_SCISSORS));
        for (EquipmentSlot slot : EquipmentSlot.values()) m.setDropChance(slot, 0f);
        s.boss = m.getUUID();
        join(level, s, m);
        m.addTag(Calls.BOSS_TAG);
        glow(m, 20 * TIME_LIMIT);
        BossMoves.start(m, BOSS);
        if (s.bossBar == null) s.bossBar = new ServerBossEvent(UUID.randomUUID(), Component.literal(BOSS + ", " + BOSS_TITLE).withStyle(ChatFormatting.RED), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);
    }

    private static void say(Siege s, String line) {
        for (ServerPlayer p : colleagues(s.hospital)) p.sendSystemMessage(Component.literal(BOSS + ": ").withStyle(ChatFormatting.RED).append(Component.literal(line).withStyle(ChatFormatting.GRAY)));
    }

    /** Beaten: he stops fighting, his patients go home, and the paperwork begins. */
    private static void giveIn(ServerLevel level, Siege s, Mob m) {
        s.stage = Stage.SIGNING;
        s.pause = SIGN_SECONDS;
        BossMoves.stop(m);
        m.setNoAi(true);
        m.setTarget(null);
        BossLook.setCast(m, BossLook.Cast.POINT);
        s.bossBar.setProgress(0);
        for (UUID id : s.patients.keySet()) if (level.getEntity(id) instanceof Mob patient) {
            level.sendParticles(ParticleTypes.POOF, patient.getX(), patient.getY() + 1, patient.getZ(), 8, 0.3, 0.6, 0.3, 0.02);
            patient.discard();
        }
        s.patients.clear();
        s.toCome = 0;
        say(s, "\"Enough! Fine. FINE. Who has a pen?\"");
        bossLoot(level, s, m);
    }

    private static void sign(ServerLevel level, Siege s, BlockPos desk) {
        if (level.getEntity(s.boss) instanceof Mob m) {
            level.playSound(null, m.blockPosition(), SoundEvents.BOOK_PAGE_TURN.value(), SoundSource.HOSTILE, 2f, 0.8f + s.pause * 0.1f);
            level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, Items.PAPER), m.getX(), m.getY() + 1.4, m.getZ(), 12, 0.4, 0.3, 0.4, 0.08);
        }
        if (--s.pause == 1) say(s, "\"Signed. Don't tell the other hospitals.\"");
        if (s.pause <= 0) win(level, s);
        else bars(level, s, desk);
    }

    // ───────────────────────────── loot and the end ─────────────────────────────

    private static void pop(ServerLevel level, Entity at, Item item, int count) {
        if (count > 0) Block.popResource(level, at.blockPosition(), new ItemStack(item, count));
    }

    /** Less than on a call: nobody has to carry it home. The mod's normal monster drops come on top. */
    private static void patientLoot(ServerLevel level, LivingEntity e) {
        RandomSource r = level.getRandom();
        if (r.nextFloat() < 0.15f) pop(level, e, ModItems.ERELOONNOTA, 1);
        if (r.nextFloat() < 0.08f) pop(level, e, ModItems.CASUSVERSLAG, 1);
    }

    private static void bossLoot(ServerLevel level, Siege s, LivingEntity e) {
        RandomSource r = level.getRandom();
        int tier = Math.min(4, Hospital.tier(s.hospital).ordinal());
        pop(level, e, ModItems.ERELOONNOTA, 4 + 3 * tier);
        pop(level, e, ModItems.PATIENT_FILE, 2 + tier);
        pop(level, e, nl.hospimc.gear.Gear.rollTrinket(r, tier), 1);
        if (r.nextFloat() < 0.5f) pop(level, e, nl.hospimc.gear.Gear.rollOddArmor(r, Math.min(3, tier)), 1);
        if (tier >= 2 && r.nextFloat() < 0.35f) pop(level, e, ModItems.TRAINING_POSITION, 1);
        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, e.getX(), e.getY() + 1, e.getZ(), 60, 0.6, 1, 0.6, 0.3);
    }

    private static void win(ServerLevel level, Siege s) {
        Kas.earn(s.hospital, s.level.subsidy);
        for (ServerPlayer p : colleagues(s.hospital)) {
            title(p, Component.literal("SURVIVED!").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD), Component.literal(Wallet.format(s.level.subsidy) + " for the hospital kas").withStyle(ChatFormatting.GOLD));
            p.sendSystemMessage(Component.literal("🏆 " + BOSS + " signed the budget and went back to Brussels. Your hospital gets a subsidy of " + Wallet.format(s.level.subsidy)
                    + " in the kas (now " + Wallet.format(Kas.balance(s.hospital)) + ").").withStyle(ChatFormatting.GREEN));
            if (s.defenders.getOrDefault(p.getUUID(), 0) < MIN_SECONDS) continue;
            Career.give(p, new ItemStack(ModItems.CASUSVERSLAG, s.level.reports));
            p.sendSystemMessage(Component.literal("📋 For defending: " + s.level.reports + " Casusverslagen. Study them at the Study Desk.").withStyle(ChatFormatting.GRAY));
            Advancements.grant(p, "rampenplan");
            p.playSound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
        }
        server.getPlayerList().broadcastSystemMessage(Component.literal("📡 Police scanner: " + Hospital.name(s.hospital) + " survived its Rampenplan.").withStyle(ChatFormatting.GOLD), false);
        finish(s);
    }

    private static void lose(Siege s, String why) {
        for (ServerPlayer p : colleagues(s.hospital)) {
            title(p, Component.literal("FAILED").withStyle(ChatFormatting.RED, ChatFormatting.BOLD), Component.literal("No subsidy this time").withStyle(ChatFormatting.GRAY));
            p.sendSystemMessage(Component.literal("✖ " + why + " No subsidy, but nothing is lost either.").withStyle(ChatFormatting.RED));
        }
        finish(s);
    }

    /** Over, won or lost: the board stays empty for some days. */
    private static void finish(Siege s) {
        end(s);
        Map<UUID, Long> m = new HashMap<>(last());
        m.put(s.hospital, DayLength.dayNumber(server.overworld()));
        server.overworld().setAttached(LAST, Map.copyOf(m));
    }

    private static void end(Siege s) {
        SIEGES.remove(s.hospital);
        hideBars(s);
        List<Entity> leaving = new ArrayList<>();
        for (Entity e : server.overworld().getAllEntities()) if (e instanceof Mob m && m.isAlive() && e.entityTags().contains(OF_TAG + s.hospital)) leaving.add(e);
        for (Entity e : leaving) {
            server.overworld().sendParticles(ParticleTypes.POOF, e.getX(), e.getY() + 1, e.getZ(), 8, 0.3, 0.6, 0.3, 0.02);
            e.discard();
        }
    }

    // ───────────────────────────── what everyone sees ─────────────────────────────

    private static void bars(ServerLevel level, Siege s, BlockPos desk) {
        String what = switch (s.stage) {
            case BREAK -> (s.wave + 1 >= s.waves.size() ? "The minister arrives" : "Wave " + (s.wave + 2) + " of " + s.waves.size()) + " in " + s.pause + " s, " + from(s);
            case WAVE -> "Wave " + (s.wave + 1) + " of " + s.waves.size() + ": " + s.left() + (s.left() == 1 ? " patient left" : " patients left");
            case BOSS -> "Convince the minister!";
            case SIGNING -> "The minister is signing";
        };
        s.bar.setName(Component.literal("🚨 " + what + " | Reception's patience: " + s.patience + "%").withStyle(s.patience <= 25 ? ChatFormatting.RED : ChatFormatting.GOLD));
        s.bar.setProgress(Math.clamp(s.patience / (float) PATIENCE, 0f, 1f));
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            boolean sees = Claims.isMember(p, s.hospital) || p.level() == level && p.blockPosition().closerThan(desk, Claims.radius(s.hospital) + 32);
            show(s.bar, p, sees);
            if (s.bossBar != null) show(s.bossBar, p, sees);
        }
    }

    private static void show(ServerBossEvent bar, ServerPlayer p, boolean sees) {
        if (sees && !bar.getPlayers().contains(p)) bar.addPlayer(p);
        else if (!sees && bar.getPlayers().contains(p)) bar.removePlayer(p);
    }

    private static void hideBars(Siege s) {
        s.bar.removeAllPlayers();
        if (s.bossBar != null) s.bossBar.removeAllPlayers();
    }

    /** What the Spoedbord's screen shows while it can be started. */
    static SpoedbordBlockEntity.Call screenCall() { return new SpoedbordBlockEntity.Call("ALARM", COLOR, "Rampenplan", "Right here"); }

    /** What the screen shows during the siege, or null. */
    static SpoedbordBlockEntity.Running screenRunning(UUID hospital) {
        Siege s = SIEGES.get(hospital);
        if (s == null) return null;
        String what = switch (s.stage) {
            case BREAK -> s.wave + 1 >= s.waves.size() ? "The minister is coming" : "Wave " + (s.wave + 2) + " is coming";
            case WAVE -> "Wave " + (s.wave + 1) + "/" + s.waves.size() + ": " + s.left() + " left";
            case BOSS -> BOSS;
            case SIGNING -> "Signing the budget";
        };
        List<String> team = new ArrayList<>();
        for (ServerPlayer p : colleagues(hospital)) if (onGrounds(p, hospital)) team.add(p.getPlainTextName());
        return new SpoedbordBlockEntity.Running(screenCall(), what, Math.max(0, s.patience) / 5, PATIENCE / 5, s.endsAt, String.join(", ", team));
    }

    /** One line for the Spoedbord menu, or null when there is no siege. */
    public static String statusLine(UUID hospital) {
        SpoedbordBlockEntity.Running r = screenRunning(hospital);
        return r == null ? null : r.objective() + ", reception's patience " + SIEGES.get(hospital).patience + "%";
    }

    public static int waves(UUID hospital) { return LEVELS.get(Hospital.tier(hospital)).waves; }

    public static int subsidy(UUID hospital) { return LEVELS.get(Hospital.tier(hospital)).subsidy; }

    public static int reports(UUID hospital) { return LEVELS.get(Hospital.tier(hospital)).reports; }

    // ───────────────────────────── small things ─────────────────────────────

    /** "from the north-east" */
    private static String from(Siege s) {
        double a = Math.toRadians(s.side);
        String c = Calls.compass(Math.sin(a), -Math.cos(a));
        return "from the " + c.replace("N", "north-").replace("S", "south-").replace("E", "east").replace("W", "west").replaceAll("-$", "");
    }

    private static List<ServerPlayer> colleagues(UUID hospital) {
        return server.getPlayerList().getPlayers().stream().filter(p -> Claims.isMember(p, hospital)).toList();
    }

    private static boolean onGrounds(ServerPlayer p, UUID hospital) { return p.isAlive() && !p.isSpectator() && Guards.inside(hospital, p, GROUNDS); }

    private static void glow(Mob m, int ticks) { m.addEffect(new MobEffectInstance(MobEffects.GLOWING, ticks, 0, false, false)); }

    private static void scale(Mob m, Holder<Attribute> attr, double factor) {
        AttributeInstance a = m.getAttribute(attr);
        if (a != null) a.setBaseValue(a.getBaseValue() * factor);
    }

    private static void add(Mob m, Holder<Attribute> attr, double extra) {
        AttributeInstance a = m.getAttribute(attr);
        if (a != null) a.setBaseValue(a.getBaseValue() + extra);
    }

    private static void set(Mob m, Holder<Attribute> attr, double value) {
        AttributeInstance a = m.getAttribute(attr);
        if (a != null) a.setBaseValue(value);
    }

    private static void title(ServerPlayer p, Component title, Component sub) {
        p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
        p.connection.send(new ClientboundSetTitleTextPacket(title));
    }
}
