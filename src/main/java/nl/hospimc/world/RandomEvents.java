package nl.hospimc.world;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.Level;
import nl.hospimc.Config;
import nl.hospimc.HospiMC;
import nl.hospimc.helper.PatientEntity;
import nl.hospimc.helper.VisitorEntity;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Surprise events (Eldar, 2026-12-28): every few in-game days something odd happens at a hospital where somebody is home. Rare on purpose,
 * one at a time on the whole server, never the same one twice in a row, and never during a call, a Rampenplan or the night.
 * Nothing breaks and nothing is lost: ignore one and it passes by itself.
 *
 * <p>Only when the next one is due is saved. The event itself runs in memory, and its people are never saved with the world.
 */
public final class RandomEvents {
    public enum Kind {
        ACCREDITATIE("Accreditatie", "📋", ChatFormatting.AQUA, 5), IT_STORING("IT-storing", "💾", ChatFormatting.GREEN, 5),
        CORPUS_ALIENUM("Corpus alienum", "🔦", ChatFormatting.YELLOW, 6), FARMA_REP("Farma-rep", "💼", ChatFormatting.LIGHT_PURPLE, 5),
        STAKING("Staking", "📢", ChatFormatting.RED, 5), LOST_MINISTER("Lost minister", "🧭", ChatFormatting.GOLD, 10);

        public final String displayName, icon;
        public final ChatFormatting color;
        public final int minutes;

        Kind(String displayName, String icon, ChatFormatting color, int minutes) {
            this.displayName = displayName;
            this.icon = icon;
            this.color = color;
            this.minutes = minutes;
        }

        /** For the command and the advancement. */
        public String id() { return name().toLowerCase(Locale.ROOT); }
    }

    private static final ResourceKey<EntityType<?>> KEY = ResourceKey.create(Registries.ENTITY_TYPE, HospiMC.id("visitor"));
    public static final EntityType<VisitorEntity> VISITOR = Registry.register(BuiltInRegistries.ENTITY_TYPE, KEY,
            EntityType.Builder.<VisitorEntity>of(VisitorEntity::new, MobCategory.MISC).sized(0.6f, 1.95f).eyeHeight(1.7f).ridingOffset(StaffLook.SIT).clientTrackingRange(10).noSave().noSummon().noLootTable().build(KEY));

    /** When the next event is due (overworld clock) and what the last one was. */
    private record Plan(long next, Optional<String> last) {
        static final Codec<Plan> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.LONG.fieldOf("next").forGetter(Plan::next),
                Codec.STRING.optionalFieldOf("last").forGetter(Plan::last)).apply(i, Plan::new));
    }

    private static final AttachmentType<Plan> PLAN = AttachmentRegistry.create(HospiMC.id("random_events"), b -> b.persistent(Plan.CODEC));

    private static final int DAY = 24_000, HALF_DAY = 12_000;
    /** The gap is the average, up to this much shorter or longer. */
    private static final double SPREAD = 0.25;
    /** Once one is due, the chance per second that it starts is 1 in this: nobody can set a clock by it. */
    private static final int HESITATE = 120;
    /** How far outside the border still counts as being at the hospital. */
    static final int GROUNDS = 12;

    private static MinecraftServer server;
    private static Event running;

    private RandomEvents() {}

    public static void init() { FabricDefaultAttributeRegistry.register(VISITOR, PatientEntity.attributes()); }

    public static void setServer(MinecraftServer s) { server = s; }

    public static void clear() {
        if (running != null) running.bar.removeAllPlayers();
        running = null;
        EventItOutage.clearBoards();
    }

    // ───────────────────────────── one event ─────────────────────────────

    abstract static class Event {
        final Kind kind;
        final ServerLevel level = server.overworld();
        /** Where it happens. One hospital, except for the lost minister. */
        final Set<UUID> hospitals = new LinkedHashSet<>();
        final List<VisitorEntity> people = new ArrayList<>();
        final long endsAt;
        private final ServerBossEvent bar;

        Event(Kind kind, Collection<UUID> hospitals) {
            this.kind = kind;
            this.hospitals.addAll(hospitals);
            endsAt = level.getGameTime() + 1200L * kind.minutes;
            bar = new ServerBossEvent(UUID.randomUUID(), Component.empty(), BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.PROGRESS);
        }

        final UUID hospital() { return hospitals.iterator().next(); }

        final BlockPos desk() { return Claims.coreOf(hospital()).pos(); }

        /** Sets the scene. False if it can't happen here after all; nobody has been told anything then. */
        abstract boolean begin();

        /** Two or three lines for the chat: what is going on and what they can do. */
        abstract List<String> intro();

        /** A few words for on the screen. */
        abstract String subtitle();

        /** What the bar at the top says now. */
        abstract String objective();

        /** Once a second. */
        abstract void second();

        /** Nobody finished it in time. */
        abstract void timeUp();

        void click(ServerPlayer p, VisitorEntity who) {}

        /** Everyone goes home, whatever the reason it ended. */
        void cleanUp() { for (VisitorEntity v : people) if (v.isAlive()) v.sendHome(level); }

        final void tell(String text, ChatFormatting color) {
            for (ServerPlayer p : online(hospitals)) p.sendSystemMessage(Component.literal(kind.icon + " " + text).withStyle(color));
        }

        /** Somebody who walks in from outside to this spot. */
        final VisitorEntity arrive(String look, Component name, BlockPos goal) {
            VisitorEntity v = person(look, name);
            BlockPos from = v == null ? null : Spreekuur.findSpawn(level, desk(), v, goal, true);
            if (from == null) return null;
            place(v, from);
            v.walkTo(goal);
            return v;
        }

        final VisitorEntity person(String look, Component name) {
            VisitorEntity v = VISITOR.create(level, EntitySpawnReason.EVENT);
            if (v != null) v.visit(hospital(), look, name);
            return v;
        }

        final void place(VisitorEntity v, BlockPos at) {
            v.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.getRandom().nextFloat() * 360, 0);
            level.addFreshEntity(v);
            people.add(v);
        }

        private void showBar() {
            long left = Math.max(0, endsAt - level.getGameTime()) / 20;
            bar.setName(Component.literal(kind.icon + " " + kind.displayName + ": " + objective() + " (" + left / 60 + ":" + (left % 60 < 10 ? "0" : "") + left % 60 + ")").withStyle(kind.color));
            bar.setProgress(Math.clamp(left / (60f * kind.minutes), 0f, 1f));
            List<ServerPlayer> see = online(hospitals);
            for (ServerPlayer p : List.copyOf(bar.getPlayers())) if (!see.contains(p)) bar.removePlayer(p);
            for (ServerPlayer p : see) if (!bar.getPlayers().contains(p)) bar.addPlayer(p);
        }
    }

    /** They did it: the event is over. */
    static void finish(Event e, Collection<ServerPlayer> winners) {
        congratulate(e, winners);
        end(e);
    }

    static void congratulate(Event e, Collection<ServerPlayer> winners) {
        for (ServerPlayer p : winners) {
            Advancements.grant(p, "surprise_events", e.kind.id());
            p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.7f, 1.2f);
        }
    }

    static void end(Event e) {
        if (running != e) return;
        running = null;
        e.bar.removeAllPlayers();
        e.cleanUp();
    }

    static ServerLevel overworld() { return server.overworld(); }

    static Event current() { return running; }

    // ───────────────────────────── when and where ─────────────────────────────

    public static void tick(MinecraftServer s) {
        if (s.getTickCount() % 20 != 0) return;
        if (running != null) step(running);
        else if (Config.get().randomEventsEnabled && Config.get().randomEventDays > 0) maybeStart();
    }

    private static void step(Event e) {
        for (UUID h : List.copyOf(e.hospitals)) if (busy(h) != null) {
            if (Claims.coreOf(h) != null && e.hospitals.size() == 1) e.tell("Something more important came up. The " + e.kind.displayName + " is off.", ChatFormatting.GRAY);
            if (e.hospitals.size() == 1) {
                end(e);
                return;
            }
            e.hospitals.remove(h);
        }
        if (e.level.getGameTime() >= e.endsAt || !byDay()) {
            e.timeUp();
            end(e);
            return;
        }
        e.second();
        if (running == e) e.showBar();
    }

    private static void maybeStart() {
        ServerLevel level = server.overworld();
        long now = level.getOverworldClockTime();
        Plan plan = level.getAttached(PLAN);
        if (plan == null || plan.next - now > gap(1 + SPREAD)) {   // a new world, a shorter gap in the settings, or a clock that was set back
            plan(plan == null ? Optional.empty() : plan.last);
            return;
        }
        if (now < plan.next || level.getRandom().nextInt(HESITATE) != 0) return;
        List<Kind> kinds = new ArrayList<>(List.of(Kind.values()));
        Optional<String> last = plan.last;
        kinds.removeIf(k -> last.isPresent() && last.get().equals(k.name()) || !daylightFor(k));
        Collections.shuffle(kinds, new Random(level.getRandom().nextLong()));
        for (Kind k : kinds) if (start(k, null) == null) return;
    }

    private static long gap(double times) { return (long) (Config.get().randomEventDays * DAY * times); }

    private static void plan(Optional<String> last) {
        ServerLevel level = server.overworld();
        level.setAttached(PLAN, new Plan(level.getOverworldClockTime() + gap(1 - SPREAD + 2 * SPREAD * level.getRandom().nextDouble()), last));
    }

    private static boolean byDay() { return DayLength.isDaytime(server.overworld().getOverworldClockTime()) && !NightShift.isActive(); }

    /** Is there enough of the day left? With very short days, half a day is enough. */
    private static boolean daylightFor(Kind k) {
        if (!byDay()) return false;
        double rate = DayLength.rate(Config.get().dayLengthMinutes);
        long left = HALF_DAY - Math.floorMod(server.overworld().getOverworldClockTime(), (long) DAY);
        return left / rate >= Math.min(1200 * k.minutes, HALF_DAY / rate / 2);
    }

    /** Why nothing else can go on at this hospital, or null. */
    private static String busy(UUID h) {
        GlobalPos core = Claims.coreOf(h);
        if (core == null) return "This hospital has no Reception Desk.";
        if (!core.dimension().equals(Level.OVERWORLD)) return "Events only come to hospitals in the overworld.";
        if (Calls.hasCall(h)) return "This hospital is on a call.";
        return Rampenplan.isRunning(h) ? "There's a Rampenplan going on." : null;
    }

    /** Why this can't start at this hospital now, or null. */
    private static String blocker(Kind kind, UUID h) {
        String why = busy(h);
        if (why != null) return why;
        if (atHome(h).isEmpty()) return "Nobody is home there.";
        if (online(Set.of(h)).stream().anyMatch(Exams::inExam)) return "Somebody there is taking an exam.";
        return switch (kind) {
            case ACCREDITATIE -> EventAccreditation.blocker(h);
            case IT_STORING -> EventItOutage.blocker(h);
            case STAKING -> EventStrike.blocker(h);
            default -> null;
        };
    }

    /**
     * Starts an event now, also outside its time. hospital: where, or null for any hospital where it can happen.
     * Returns null when it started, or the reason why not.
     */
    public static String start(Kind kind, UUID hospital) {
        if (server == null) return "There is no server.";
        if (running != null) return "One at a time: " + running.kind.displayName + " is still going on.";
        if (!byDay()) return "Events only happen by day.";
        List<UUID> places = new ArrayList<>();
        String why = "Nobody is home at any hospital.";
        for (UUID h : hospital == null || kind == Kind.LOST_MINISTER ? Claims.cores().keySet() : Set.of(hospital)) {
            String no = blocker(kind, h);
            if (no == null) places.add(h);
            else if (h.equals(hospital)) return no;
            else if (!no.startsWith("Nobody")) why = no;
        }
        if (places.isEmpty()) return why;
        Collections.shuffle(places, new Random(server.overworld().getRandom().nextLong()));
        List<UUID> where = kind == Kind.LOST_MINISTER ? places : places.subList(0, 1);
        Event e = switch (kind) {
            case ACCREDITATIE -> new EventAccreditation(where);
            case IT_STORING -> new EventItOutage(where);
            case CORPUS_ALIENUM -> new EventCorpusAlienum(where);
            case FARMA_REP -> new EventPharmaRep(where);
            case STAKING -> new EventStrike(where);
            case LOST_MINISTER -> new EventLostMinister(where);
        };
        if (!e.begin()) {
            for (VisitorEntity v : e.people) v.discard();
            return "There's no room for it there right now.";
        }
        running = e;
        plan(Optional.of(kind.name()));
        List<String> intro = e.intro();
        for (ServerPlayer p : online(e.hospitals)) {
            Calls.title(p, Component.literal(kind.displayName).withStyle(kind.color), Component.literal(e.subtitle()).withStyle(ChatFormatting.GRAY));
            p.sendSystemMessage(Component.literal("━━━ " + kind.icon + " " + kind.displayName + " ━━━").withStyle(kind.color, ChatFormatting.BOLD));
            for (String line : intro) p.sendSystemMessage(Component.literal(line).withStyle(ChatFormatting.GRAY));
            p.playSound(SoundEvents.NOTE_BLOCK_CHIME.value(), 1f, 1f);
        }
        e.showBar();
        HospiMC.LOGGER.info("Surprise event {} at {}", kind, e.hospitals);
        return null;
    }

    /** Calls the running event off. False if there is none. */
    public static boolean stop() {
        Event e = running;
        if (e == null) return false;
        e.tell("The " + e.kind.displayName + " was called off. Nobody knows by whom.", ChatFormatting.GRAY);
        end(e);
        return true;
    }

    /** What is going on now, or null. */
    public static Kind running() { return running == null ? null : running.kind; }

    /** The hospital is gone for good. */
    static void forget(UUID hospital) {
        if (running == null || !running.hospitals.contains(hospital)) return;
        if (running.hospitals.size() == 1) end(running);
        else running.hospitals.remove(hospital);
    }

    // ───────────────────────────── for the events ─────────────────────────────

    /** Right-clicked somebody who came for an event. */
    public static void clicked(ServerPlayer p, VisitorEntity who) {
        if (running != null && running.people.contains(who)) running.click(p, who);
    }

    /** A place outside to walk to, or null. */
    public static BlockPos wayOut(VisitorEntity v) { return Spreekuur.exit(v); }

    static List<ServerPlayer> online(Collection<UUID> hospitals) {
        return server.getPlayerList().getPlayers().stream().filter(p -> hospitals.stream().anyMatch(h -> Claims.isMember(p, h))).toList();
    }

    /** The colleagues who are at the hospital now. */
    static List<ServerPlayer> atHome(UUID h) {
        return online(Set.of(h)).stream().filter(p -> p.isAlive() && !p.isSpectator() && Guards.inside(h, p, GROUNDS)).toList();
    }

    static void say(ServerPlayer p, VisitorEntity who, String text) {
        p.sendOverlayMessage(Component.literal(who.getName().getString() + ": \"" + text + "\"").withStyle(ChatFormatting.WHITE));
    }

    static void refuse(ServerPlayer p, String why) { p.sendOverlayMessage(Component.literal(why).withStyle(ChatFormatting.RED)); }

    static <T> T pick(T[] from) { return from[server.overworld().getRandom().nextInt(from.length)]; }

    // ───────────────────────────── /medbro admin event ─────────────────────────────

    public static LiteralArgumentBuilder<CommandSourceStack> adminNode() {
        var node = Commands.literal("event").executes(c -> {
            Kind now = running();
            c.getSource().sendSuccess(() -> Component.literal("Surprise events are " + (Config.get().randomEventsEnabled ? "on, about every " + Config.get().randomEventDays + " in-game days" : "off")
                    + ". Now: " + (now == null ? "nothing." : now.displayName + ".")), false);
            return 1;
        });
        for (Kind k : Kind.values()) node.then(Commands.literal(k.id()).executes(c -> {
            ServerPlayer p = c.getSource().getPlayer();
            String why = start(k, p == null ? null : Claims.hospitalOf(p));
            if (why != null) c.getSource().sendFailure(Component.literal(why));
            else c.getSource().sendSuccess(() -> Component.literal(k.displayName + " has started."), true);
            return why == null ? 1 : 0;
        }));
        return node.then(Commands.literal("stop").executes(c -> {
            if (stop()) return 1;
            c.getSource().sendFailure(Component.literal("There is no event going on."));
            return 0;
        })).then(Commands.literal("on").executes(c -> set(c.getSource(), "randomEventsEnabled", true))).then(Commands.literal("off").executes(c -> set(c.getSource(), "randomEventsEnabled", false)))
                .then(Commands.literal("days").then(Commands.argument("days", IntegerArgument.integer(1, 100))
                        .executes(c -> set(c.getSource(), "randomEventDays", (double) IntegerArgument.getInteger(c, "days")))));
    }

    private static int set(CommandSourceStack source, String key, Object value) {
        boolean saved = Config.set(key, value);
        source.sendSuccess(() -> Component.literal("Surprise events: " + (Config.get().randomEventsEnabled ? "on, about every " + Config.get().randomEventDays + " in-game days." : "off.")), true);
        if (!saved) source.sendFailure(Component.literal("This couldn't be saved in config/hospimc.json, so it only lasts until the server restarts."));
        return 1;
    }
}
