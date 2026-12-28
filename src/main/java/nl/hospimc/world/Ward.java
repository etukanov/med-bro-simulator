package nl.hospimc.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import nl.hospimc.HospiMC;
import nl.hospimc.career.Career;
import nl.hospimc.career.Wallet;
import nl.hospimc.helper.PatientEntity;
import nl.hospimc.item.Medication;
import nl.hospimc.registry.ModItems;
import nl.hospimc.ui.Dossier;
import nl.hospimc.world.Rooms.Room;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * The Ward: some rare patients of the {@link Spreekuur} stay the night. The next in-game day a doctor does a round: look how they
 * feel, and give them what they need. Nobody has to: whoever wasn't seen goes home a day later, and all you miss is the bonus.
 */
public final class Ward {
    public static final int EUROS = 30, XP = 20;
    private static final int STEP = 20, REACH = 10;

    /** What somebody in a hospital bed can need, and how they say so. item null: only your time. */
    public enum Care {
        DRIP("A new Baxter", () -> Medication.PERFUSIE.item(), "The bag has been empty since three o'clock.", "The drip stopped dripping. Is that bad?", "It says 'beep' every time I drink water.", "I'm thirsty, but in my arm."),
        PAINKILLER("A Dafalgan", () -> Medication.DAFALGAN.item(), "It hurts when I laugh. And when I don't.", "The night nurse said: 'Ask the doctor.' So: ow.", "On a scale of one to ten? A Tuesday.", "It only hurts when I move, breathe or watch TV."),
        COFFEE("A coffee", () -> ModItems.COFFEE, "They woke me at six to ask if I slept well.", "I got a cup of hot water. Brown hot water.", "My neighbour snores. In two languages.", "I haven't opened my eyes since breakfast."),
        TALK("Five minutes of your time", null, "Nobody has told me anything since yesterday.", "Is it serious? You all look so serious.", "The TV only has one channel. It's the weather.", "My family thinks I'm in Tenerife.");

        public final String displayName;
        private final Supplier<Item> item;
        private final String[] lines;

        Care(String displayName, Supplier<Item> item, String... lines) {
            this.displayName = displayName;
            this.item = item;
            this.lines = lines;
        }

        public Item item() { return item == null ? null : item.get(); }
    }

    /** Somebody who stays: since which day, and in which bed (its head end). */
    public record Stay(UUID id, String name, String look, String diagnosis, long day, BlockPos bed) {
        static final Codec<Stay> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.STRING_CODEC.fieldOf("id").forGetter(Stay::id), Codec.STRING.fieldOf("name").forGetter(Stay::name), Codec.STRING.fieldOf("look").forGetter(Stay::look),
                Codec.STRING.fieldOf("diagnosis").forGetter(Stay::diagnosis), Codec.LONG.fieldOf("day").forGetter(Stay::day), BlockPos.CODEC.fieldOf("bed").forGetter(Stay::bed)).apply(i, Stay::new));

        private Care care() { return Care.values()[(int) (id.getLeastSignificantBits() & 3)]; }

        /** How they feel. It fits exactly one kind of care. */
        public String line() { return care().lines[(int) (id.getMostSignificantBits() & 3)]; }

        /** The round is on the day after they came in. */
        public boolean ready() { return DayLength.dayNumber(server.overworld()) > day; }

        private Stay in(BlockPos other) { return new Stay(id, name, look, diagnosis, day, other); }
    }

    private static final AttachmentType<Map<UUID, List<Stay>>> DATA = AttachmentRegistry.create(HospiMC.id("ward"),
            b -> b.persistent(Codec.unboundedMap(UUIDUtil.STRING_CODEC, Stay.CODEC.listOf())).initializer(Map::of));

    private static final Map<UUID, PatientEntity> ENTITIES = new HashMap<>();
    private static MinecraftServer server;

    private Ward() {}

    /** Makes sure the attachment type is registered. */
    public static void init() {}

    public static void setServer(MinecraftServer s) { server = s; }

    public static void clear() { ENTITIES.clear(); }

    private static Map<UUID, List<Stay>> all() { return server == null ? Map.of() : server.overworld().getAttachedOrElse(DATA, Map.of()); }

    public static List<Stay> of(UUID hospital) { return all().getOrDefault(hospital, List.of()); }

    private static void save(UUID hospital, List<Stay> stays) {
        Map<UUID, List<Stay>> m = new HashMap<>(all());
        if (stays.isEmpty()) m.remove(hospital);
        else m.put(hospital, List.copyOf(stays));
        server.overworld().setAttached(DATA, Map.copyOf(m));
    }

    static Set<BlockPos> bedsInUse(UUID hospital) { return of(hospital).stream().map(Stay::bed).collect(Collectors.toSet()); }

    /** A treated patient stays the night, if there is a bed. */
    static boolean admit(UUID hospital, Spreekuur.Visit v, PatientEntity e) {
        ServerLevel level = (ServerLevel) e.level();
        BlockPos bed = of(hospital).size() < Beds.max(hospital, Room.WARD) ? Beds.find(level, hospital, Room.WARD) : null;
        if (bed == null) return false;
        Stay s = new Stay(UUID.randomUUID(), v.name, v.look, v.cause.diagnosis(), DayLength.dayNumber(server.overworld()), bed);
        List<Stay> stays = new ArrayList<>(of(hospital));
        stays.add(s);
        save(hospital, stays);
        ENTITIES.put(s.id, e);
        e.admit(hospital, s.id, s.look, s.name);
        e.walkTo(Beds.besides(level, bed));
        return true;
    }

    public static void tick(MinecraftServer s) {
        if (s.getTickCount() % STEP != 0) return;
        for (var hospital : List.copyOf(all().keySet())) {
            GlobalPos desk = Claims.coreOf(hospital);
            ServerLevel level = desk == null ? null : s.getLevel(desk.dimension());
            for (Stay stay : of(hospital)) {
                if (!Spreekuur.enabled(hospital) || DayLength.dayNumber(s.overworld()) > stay.day + 1) discharge(hospital, stay);
                else if (level != null) care(hospital, level, stay);
            }
        }
    }

    /** Puts them in their bed, or in another one if theirs is gone. */
    private static void care(UUID hospital, ServerLevel level, Stay s) {
        if (!level.isPositionEntityTicking(s.bed)) return;
        PatientEntity e = ENTITIES.get(s.id);
        boolean here = e != null && e.isAlive();
        if (here && e.isSleeping()) return;
        if (!Beds.usable(level, s.bed)) {
            BlockPos other = Beds.find(level, hospital, Room.WARD);
            if (other == null) return;   // they wait next to it
            Stay moved = s.in(other);
            save(hospital, of(hospital).stream().map(x -> x.id.equals(s.id) ? moved : x).toList());
            if (here) e.walkTo(Beds.besides(level, other));
            return;
        }
        if (here) {
            if (e.arrived()) Beds.lie(e, s.bed);
            return;
        }
        e = Spreekuur.PATIENT.create(level, EntitySpawnReason.EVENT);   // the world was closed, or nobody was near
        if (e == null) return;
        e.admit(hospital, s.id, s.look, s.name);
        Beds.lie(e, s.bed);
        level.addFreshEntity(e);
        ENTITIES.put(s.id, e);
    }

    private static void discharge(UUID hospital, Stay s) {
        save(hospital, of(hospital).stream().filter(x -> !x.id.equals(s.id)).toList());
        PatientEntity e = ENTITIES.remove(s.id);
        if (e != null && e.isAlive()) e.leave(Spreekuur.exit(e));
        Dossier.refreshSpreekuur(server, hospital);
    }

    /** The hospital is gone for good. */
    static void forget(UUID hospital) {
        for (Stay s : of(hospital)) {
            PatientEntity e = ENTITIES.remove(s.id);
            if (e != null) e.discard();
        }
        if (!of(hospital).isEmpty()) save(hospital, List.of());
    }

    // ── the round ──

    public static Stay stay(UUID hospital, UUID id) {
        for (Stay s : of(hospital)) if (s.id.equals(id)) return s;
        return null;
    }

    /** Why this player can't see that patient now, or null. */
    public static String fileBlocker(ServerPlayer p, UUID hospital, UUID id) {
        String why = Spreekuur.doctorBlocker(p, hospital);
        if (why != null) return why;
        PatientEntity e = ENTITIES.get(id);
        if (stay(hospital, id) == null) return "That patient went home.";
        return e == null || e.level() != p.level() || e.distanceToSqr(p) > REACH * REACH ? "Go to your patient first." : null;
    }

    public static String careBlocker(ServerPlayer p, Care c) {
        return c.item() != null && Career.countItem(p, c.item()) == 0 ? "You need " + new ItemStack(c.item()).getHoverName().getString() + " with you." : null;
    }

    /** One try: right means a bonus, and either way they go home. */
    public static void give(ServerPlayer p, UUID hospital, UUID id, int choice) {
        if (choice < 0 || choice >= Care.values().length) return;
        Care c = Care.values()[choice];
        String why = fileBlocker(p, hospital, id);
        Stay s = why == null ? stay(hospital, id) : null;
        if (s != null) why = s.ready() ? careBlocker(p, c) : "Let them sleep. Do your round tomorrow.";
        if (why != null) {
            p.sendOverlayMessage(Component.literal(why).withStyle(ChatFormatting.RED));
            return;
        }
        if (c.item() != null) Career.removeItem(p, c.item(), 1);
        boolean right = c == s.care();
        p.level().playSound(null, s.bed, right ? SoundEvents.VILLAGER_YES : SoundEvents.VILLAGER_NO, SoundSource.NEUTRAL, 1f, 1f);
        if (right) {
            int extra = Wallet.supplement(p, EUROS);
            Wallet.add(p, EUROS + extra);
            MobRewards.pay(p, XP);
            Advancements.grant(p, "ward_round");
            p.sendSystemMessage(Component.literal("✔ " + s.name + " can go home. +" + Wallet.format(EUROS) + Wallet.supplementText(extra) + ", +" + XP + " XP.").withStyle(ChatFormatting.GREEN));
        } else p.sendSystemMessage(Component.literal("✖ That's not what " + s.name + " needed. They go home to get it there.").withStyle(ChatFormatting.GOLD));
        discharge(hospital, s);
    }
}
