package nl.hospimc.world;

import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import nl.hospimc.block.SpoedbordBlockEntity;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;

/**
 * IT-storing: the Spoedbord shows nonsense. The calls are still there, but you only find out which one you took when you have taken it.
 * That pays {@link #BONUS} percent more. No Code Zwart among them, and nothing your rank or hospital can't take.
 */
public final class EventItOutage extends RandomEvents.Event {
    public static final int BONUS = 50;
    /** A board that hasn't been heard of for this many ticks is gone. */
    private static final int BOARD_GONE = 100;

    private static final String[] LEVELS = {"404", "NULL", "???", "0xDEAD", "NaN", "BETA", "CTRL+Z"};
    private static final String[] ERRORS = {"NullPatientException", "Patient not found", "Have you tried turning it off", "Update 3 of 412", "Printer on fire (PC LOAD LETTER)",
            "Your password expired in 1999", "Fax connected", "undefined is not a doctor", "Please insert floppy 2", "Windows XP is starting", "Ticket #48151 closed: works here", "Call 404"};
    private static final String[] PLACES = {"C:\\Spoed\\old\\old2", "Somewhere", "-3 m NaN", "Room undefined", "The cloud", "Helpdesk: ext. 9999", "127.0.0.1"};
    private static final int[] COLORS = {0x5555FF, 0xAA00AA, 0x00AAAA, 0xFFAA00, 0x555555};

    /** Hospital -> when one of its boards was last seen working. */
    private static final Map<UUID, Long> BOARDS = new HashMap<>();

    EventItOutage(Collection<UUID> hospitals) { super(RandomEvents.Kind.IT_STORING, hospitals); }

    /** Is the board of this hospital down? */
    public static boolean at(UUID hospital) { return RandomEvents.current() instanceof EventItOutage e && e.hospitals.contains(hospital); }

    /** Every Spoedbord in a loaded chunk reports itself twice a second. */
    static void sawBoard(UUID hospital) { BOARDS.put(hospital, RandomEvents.overworld().getGameTime()); }

    static void clearBoards() { BOARDS.clear(); }

    static String blocker(UUID h) {
        Long seen = BOARDS.get(h);
        if (seen == null || RandomEvents.overworld().getGameTime() - seen > BOARD_GONE) return "There's no Spoedbord there to break down.";
        for (ServerPlayer p : RandomEvents.atHome(h)) if (!possible(p, h).isEmpty()) return null;
        return "Nobody there can take a call from the board now.";
    }

    /** The calls this player could end up with, in the order of the board. */
    private static List<Calls.Offer> possible(ServerPlayer p, UUID h) {
        return Calls.offers(h).stream().filter(o -> o.dungeon() == null && Calls.takeBlocker(p, o) == null).toList();
    }

    /** The same calls in no particular order, for the buttons. */
    public static List<Calls.Offer> shuffled(ServerPlayer p, UUID h) {
        List<Calls.Offer> list = new ArrayList<>(possible(p, h));
        Collections.shuffle(list, new Random(p.getRandom().nextLong()));
        return list;
    }

    /** An error message for a button. */
    public static String error(RandomSource r) { return ERRORS[r.nextInt(ERRORS.length)]; }

    /** Somebody clicked on a mystery call. True if they are on their way. */
    public static boolean take(ServerPlayer p, UUID h, Calls.Offer o) {
        if (!(RandomEvents.current() instanceof EventItOutage e) || !e.hospitals.contains(h) || !Calls.offers(h).contains(o)) return false;
        if (!Calls.take(p, o, BONUS)) return false;
        e.tell(p.getPlainTextName() + " took a call without reading it, like a real doctor. It pays " + BONUS + "% more. The screen works again.", ChatFormatting.GREEN);
        RandomEvents.finish(e, List.of(p));
        return true;
    }

    /** What the big screen shows. Changes every two seconds. */
    static SpoedbordBlockEntity.Screen screen(UUID hospital) {
        Random r = new Random(hospital.getLeastSignificantBits() ^ RandomEvents.current().level.getGameTime() / 40 * 7919);
        List<SpoedbordBlockEntity.Call> calls = new ArrayList<>();
        for (int i = 0; i < 4; i++) calls.add(new SpoedbordBlockEntity.Call(LEVELS[r.nextInt(LEVELS.length)], COLORS[r.nextInt(COLORS.length)], ERRORS[r.nextInt(ERRORS.length)], PLACES[r.nextInt(PLACES.length)]));
        return new SpoedbordBlockEntity.Screen("Hosp1tal_n@me", Optional.empty(), calls);
    }

    @Override boolean begin() { return true; }

    @Override
    List<String> intro() {
        return List.of("The Spoedbord is down and shows nonsense. IT is on it. (IT is on holiday.)",
                "The calls are real, you just can't see which is which. Take one blind and it pays " + BONUS + "% more.");
    }

    @Override String subtitle() { return "Have you tried turning it off?"; }

    @Override String objective() { return "take a mystery call, +" + BONUS + "%"; }

    @Override void second() {}

    @Override void timeUp() { tell("The Spoedbord works again. Somebody plugged it back in.", ChatFormatting.GRAY); }
}
