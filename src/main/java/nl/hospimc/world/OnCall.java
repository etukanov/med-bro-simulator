package nl.hospimc.world;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import nl.hospimc.Config;
import nl.hospimc.career.Career;
import nl.hospimc.registry.ModItems;

import java.util.List;
import java.util.UUID;

/**
 * Wachtdienst (on call): now and then (not in a world's first nights) one random player is on call until dawn. Patients (themed
 * hostile mobs) keep turning up around them and every monster nearby comes for them. Each kill pays XP;
 * making it to dawn without dying pays a bonus. Unlike the night shift, it follows one player wherever they go.
 * While on duty the doctor gets a red "WACHTDIENST" boss bar that counts down to dawn, and a DECT that keeps
 * beeping above their head (note particles), so everyone around can see who drew the short straw.
 */
public final class OnCall {
    public static final String TAG = "hospimc_oncall";
    private static final int WAVE_EVERY = 20 * 20;
    private static final int MAX_AROUND = 10;
    private static final int KILL_XP = 10, MAX_PAID_KILLS = 25;
    private static final List<EntityType<? extends Mob>> TYPES = List.of(
            EntityTypes.ZOMBIE, EntityTypes.ZOMBIE, EntityTypes.SKELETON, EntityTypes.SPIDER, EntityTypes.HUSK);

    private static UUID doctor;
    private static Boolean wasDark;
    private static int kills;
    private static boolean died;
    private static ServerBossEvent bar;

    private OnCall() {}

    public static void init() {
        // No sleep for the doctor on call. They count as awake, so with the default sleep rule (everyone
        // must sleep) the night can't be skipped either: the rest of the server has to stay up with them.
        net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents.ALLOW_SLEEPING.register((player, pos) ->
                player.getUUID().equals(doctor)
                        ? new net.minecraft.world.entity.player.Player.BedSleepingProblem(Component.literal("📞 You have wachtdienst. No sleep tonight!"))
                        : null);
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (doctor == null) return;
            if (entity instanceof ServerPlayer p && p.getUUID().equals(doctor)) {
                died = true;
                return;
            }
            if (!(entity instanceof Monster) || !(source.getEntity() instanceof ServerPlayer killer) || !killer.getUUID().equals(doctor)) return;
            if (++kills > MAX_PAID_KILLS) return;
            UUID h = Claims.hospitalOf(killer);
            boolean ed = Rooms.active(h, Rooms.Room.EMERGENCY);
            int xp = ed ? KILL_XP * 3 / 2 : KILL_XP;
            Career.set(killer, Career.get(killer).addXp(xp));
            killer.sendOverlayMessage(Component.literal("📞 Patient treated: +" + xp + " XP" + (ed ? " (ED bonus)" : "") + "  [" + Math.min(kills, MAX_PAID_KILLS) + "/" + MAX_PAID_KILLS + "]")
                    .withStyle(ChatFormatting.GREEN));
        });
    }

    public static boolean isOnCall(ServerPlayer p) { return p.getUUID().equals(doctor); }

    public static void tick(MinecraftServer s) {
        if (s.getTickCount() % 20 != 0) return;
        ServerLevel level = s.overworld();
        boolean dark = level.isDarkOutside();
        if (wasDark == null) wasDark = dark;
        if (dark && !wasDark && strikes(level)) start(s, null);
        if (!dark && wasDark) end(s);
        wasDark = dark;
        if (doctor == null) return;

        ServerPlayer p = s.getPlayerList().getPlayer(doctor);
        if (p == null) { end(s); return; }
        remind(s, p);
        if (!(p.level() instanceof ServerLevel pl) || pl != level || p.isSpectator() || p.isCreative()) return;

        UUID h = Claims.hospitalOf(p);
        if (Rooms.working(h, Rooms.Room.EMERGENCY) >= 2) p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 40, 0, true, false, true));

        // Every monster within 32 blocks comes for the doctor on call.
        List<Monster> near = level.getEntitiesOfClass(Monster.class, p.getBoundingBox().inflate(32), Monster::isAlive);
        for (Monster m : near) if (m.getTarget() == null) m.setTarget(p);

        // A new wave of patients every 20 seconds, unless plenty are already around.
        if (s.getTickCount() % WAVE_EVERY == 0 && near.size() < MAX_AROUND) {
            int n = 1 + level.getRandom().nextInt(3);
            for (int i = 0; i < n; i++) spawnPatient(level, p);
            p.playSound(SoundEvents.NOTE_BLOCK_PLING.value(), 0.8f, 2f);
            p.sendOverlayMessage(Component.literal("📞 BEEP! " + n + " new patient" + (n > 1 ? "s are" : " is") + " looking for you.").withStyle(ChatFormatting.RED));
        }
    }

    /** Whether tonight becomes a wachtdienst: never in the world's first nights, after that by chance. */
    static boolean strikes(ServerLevel level) {
        Config c = Config.get();
        return DayLength.dayNumber(level) >= c.wachtdienstFreeNights
                && level.getRandom().nextDouble() * 100 < c.wachtdienstChancePercent;
    }

    private static void spawnPatient(ServerLevel level, ServerPlayer p) {
        var r = level.getRandom();
        for (int tries = 0; tries < 8; tries++) {
            double a = r.nextDouble() * Math.PI * 2;
            int d = 14 + r.nextInt(12);
            int x = p.getBlockX() + (int) (Math.cos(a) * d), z = p.getBlockZ() + (int) (Math.sin(a) * d);
            if (!level.isLoaded(new BlockPos(x, p.getBlockY(), z))) continue;
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
            if (Math.abs(top.getY() - p.getBlockY()) > 10 || !level.getBlockState(top).isAir()
                    || !level.getBlockState(top.below()).getFluidState().isEmpty()) continue;
            Mob mob = TYPES.get(r.nextInt(TYPES.size())).create(level, EntitySpawnReason.EVENT);
            if (mob == null) return;
            mob.snapTo(top.getX() + 0.5, top.getY(), top.getZ() + 0.5);
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(top), EntitySpawnReason.EVENT, null);
            level.addFreshEntity(mob);   // gets its hospital theme (and maybe a rare variant) here
            mob.addTag(TAG);
            mob.setTarget(p);
            return;
        }
    }

    /** The ongoing on-duty reminder: a countdown boss bar for the doctor and a ringing DECT over their head. */
    private static void remind(MinecraftServer s, ServerPlayer p) {
        if (bar == null) bar = new ServerBossEvent(UUID.randomUUID(), Component.empty(),
                BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_20);
        long left = DayLength.ticksUntilDawn(s.overworld());
        int min = (int) Math.ceil(left / 1200.0);
        String eta = left == 0 ? "dawn any moment now..." : "±" + min + " min until dawn";
        bar.setName(Component.literal("📞 WACHTDIENST: no sleep, extra monsters — " + eta)
                .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        bar.setProgress(Math.max(0.02f, Math.min(1f, left / (float) DayLength.nightTicks())));
        if (!bar.getPlayers().contains(p)) {
            bar.removeAllPlayers();
            bar.addPlayer(p);
        }
        // The DECT never stops: a little note pops out above their head every second, visible to everyone.
        if (p.level() instanceof ServerLevel pl && !p.isSpectator())
            pl.sendParticles(ParticleTypes.NOTE, p.getX(), p.getY() + p.getBbHeight() + 0.6, p.getZ(), 1, 0.2, 0.1, 0.2, 1.0);
        // And every 30 seconds the DECT rings in their face, in case they "forgot".
        if (s.getTickCount() % (20 * 30) == 0) {
            p.playSound(SoundEvents.NOTE_BLOCK_BIT.value(), 0.6f, 1.8f);
            p.sendOverlayMessage(Component.literal(PAGES.get(p.getRandom().nextInt(PAGES.size()))).withStyle(ChatFormatting.GOLD));
        }
    }

    private static final List<String> PAGES = List.of(
            "📞 Reminder: you have wachtdienst. Bed is not an option.",
            "📞 Nurse: \"Dokter, kamer 12 vraagt naar u.\"",
            "📞 Nurse: \"Sorry to wake you... oh wait, you weren't allowed to sleep.\"",
            "📞 Nurse: \"Patient wants a second opinion. Yours.\"",
            "📞 Nurse: \"Paracetamol for bed 4? Just confirming. Again.\"",
            "📞 Still on wachtdienst. Coffee is a food group now.");

    /** Puts someone on call (random online player if p is null). */
    public static void start(MinecraftServer s, ServerPlayer p) {
        end(s);
        List<ServerPlayer> players = s.getPlayerList().getPlayers().stream().filter(x -> !x.isSpectator()).toList();
        if (p == null) {
            if (players.isEmpty()) return;
            p = players.get(s.overworld().getRandom().nextInt(players.size()));
        }
        doctor = p.getUUID();
        kills = 0;
        died = false;
        p.playSound(SoundEvents.NOTE_BLOCK_BELL.value(), 1f, 1.5f);
        p.sendSystemMessage(Component.literal("📞 You have WACHTDIENST tonight: no sleep, and patients and monsters will come looking for you until dawn. Survive and treat them!")
                .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        s.getPlayerList().broadcastSystemMessage(Component.literal("📞 " + p.getPlainTextName() + " has wachtdienst tonight (look for the ringing DECT). Stay close to help, or keep your distance...")
                .withStyle(ChatFormatting.GOLD), false);
    }

    public static void end(MinecraftServer s) {
        if (doctor == null) return;
        ServerPlayer p = s.getPlayerList().getPlayer(doctor);
        if (p != null) {
            if (!died) {
                Advancements.grant(p, "wachtdienst");
                Career.set(p, Career.get(p).addXp(75));
                Career.give(p, new ItemStack(ModItems.COFFEE, 2));
                Career.give(p, new ItemStack(ModItems.PATIENT_FILE));
                p.sendSystemMessage(Component.literal("☀ You survived your wachtdienst (" + kills + " patients treated). Bonus: +75 XP, 2 coffees and a Patient File.")
                        .withStyle(ChatFormatting.GREEN));
            } else {
                p.sendSystemMessage(Component.literal("☀ Your wachtdienst is over (" + kills + " patients treated). You died during the night, so no survival bonus.")
                        .withStyle(ChatFormatting.GRAY));
            }
        }
        doctor = null;
        hideBar();
    }

    private static void hideBar() {
        if (bar != null) bar.removeAllPlayers();
    }

    public static void clear() {
        hideBar();
        bar = null;
        doctor = null;
        wasDark = null;
    }
}
