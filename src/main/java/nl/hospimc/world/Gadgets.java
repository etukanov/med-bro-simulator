package nl.hospimc.world;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.BlockHitResult;

import static nl.hospimc.world.RoomDecor.any;
import static nl.hospimc.world.RoomDecor.say;
import static nl.hospimc.world.RoomDecor.tooSoon;

/** What the newer furniture does and says: the TV, the CT scanner, the computer, the Crash Trolley and so on. */
public final class Gadgets {
    private static final int NEAR = 8;

    private static final String[][] CHANNELS = {
            {"The news: \"Waiting times are down.\" The reporter is number 214.", "The news: hospital finds missing pager. In a patient.", "The news: \"Doctors want more sleep.\" More at eleven. At night."},
            {"Football. 0-0. Three players down, one of them injured.", "Football. The team doctor has the most assists.", "Football. He's rolling on the grass. Diagnosis: 1-0 behind."},
            {"The weather: rain. Tomorrow: Belgium.", "The weather: rain in the west, drizzle in the east, puddles in the car park.", "The weather: sunny! Sorry, that was the archive."},
            {"Hospital soap. She's in a coma. He's her brother, and her surgeon.", "Hospital soap. He does CPR with bent arms. The whole ward groans.", "Hospital soap. Nobody has written a single letter in nine seasons."},
            {"No signal. Still the best thing on.", "No signal. The aerial is on the bill."}};
    private static final String[] SCANS = {
            "Everything is where it should be. Suspicious.", "A LEGO brick. From 1994, judging by the colour.", "Incidental finding: an incidental finding.", "The patient moved. The patient always moves.",
            "Clinical correlation advised. So: no idea.", "Constipation. Also in the queue outside.", "One brain, lightly used.", "A small shadow. It's the radiologist's thumb.", "Three kidneys. Somebody is missing one."};
    private static final String[] COMPUTER = {
            "Your password has expired. It was \"Welcome42\".", "Updating: 97%. It was 98% yesterday.", "The patient file is open on another computer. Nobody knows which.", "You have 1,204 unread mails. One of them is important.",
            "Have you tried turning the patient off and on again?", "Printer not found. It's right there.", "The password must contain a capital, a number and a rare disease."};
    private static final String[] JAMS = {
            "Paper jam in tray 2. There is no tray 2.", "Paper jam. You removed it. Paper jam.", "Out of cyan. You're printing in black.", "It printed your letter. In the other building.",
            "Page 1 of 340. You wanted a sticker.", "PC LOAD LETTER. Nobody has ever known.", "The jam is older than you. Respect it."};
    private static final String[] FISH = {
            "One fish. Nobody knows who feeds it.", "The rota says \"fish: see other rota\".", "The fish has been here longer than the director.", "He looks at you. He knows your waiting number.", "Bloop. That's the most anyone here has said to you today."};
    private static final String[] APRONS = {
            "Ten kilos of lead. Your back belongs to orthopaedics now.", "The purple one is always taken. This is not the purple one.", "Protects against X-rays, and against hugs.", "Size: one size fits nobody."};
    private static final String[] SINK = {
            "Forty seconds, says the poster. You did four.", "The water is either ice or lava.", "You sing \"Happy Birthday\" twice. It's nobody's birthday.", "The soap is empty. It has been since the inspection."};
    private static final String[] PLANT = {
            "You water it. It's plastic. It looks grateful.", "It's plastic, and still it's dying.", "Somebody has been watering this for eleven years.", "Low maintenance. Unlike the patients."};
    private static final String[][] MENU = {
            {"fish in white sauce", "fish that was in white sauce yesterday", "Friday fish, on a different day", "fish with a mystery side: more fish", "fish, but round", "beige fish", "vegetarian fish (it only ate plants)"},
            {"overcooked sprouts", "a potato with a history", "peas, counted", "mash, cut in slices", "a boiled something", "salt-free chips"},
            {"yoghurt, best before the war", "jelly that looks back", "an apple, for keeping you away", "rice pudding, load-bearing", "a biscuit in a safe"}};

    private Gadgets() {}

    private static void sound(ServerPlayer p, BlockPos pos, SoundEvent s, float volume, float pitch) { p.level().playSound(null, pos, s, SoundSource.BLOCKS, volume, pitch); }

    private static void everybodyNear(ServerLevel level, BlockPos pos, String line) { for (ServerPlayer p : level.players()) if (p.blockPosition().distSqr(pos) < NEAR * NEAR) say(p, line); }

    /** channel: 0 = off. */
    public static void channel(ServerPlayer p, int channel) {
        if (channel == 0) say(p, "📺 Off. The whole room looks up and notices the waiting time.");
        else any(p, "📺", CHANNELS[channel - 1]);
    }

    public static void computer(ServerPlayer p, BlockPos pos, boolean on) {
        sound(p, pos, on ? SoundEvents.NOTE_BLOCK_BIT.value() : SoundEvents.STONE_BUTTON_CLICK_OFF, 0.5f, on ? 1.2f : 0.8f);
        if (on) any(p, "🖥", COMPUTER);
        else say(p, "🖥 Shutting down. Installing update 1 of 58.");
    }

    public static void ventilator(ServerPlayer p, BlockPos pos, boolean on) {
        sound(p, pos, on ? SoundEvents.PLAYER_BREATH : SoundEvents.BEACON_DEACTIVATE, 0.8f, on ? 0.6f : 1.6f);
        say(p, on ? "🫁 Pssshhh... hhhhk. It breathes along with the patient. Or the other way round." : "🫁 Off. Please check first that nobody was using it.");
    }

    public static void lamp(ServerPlayer p, BlockPos pos, boolean on) {
        sound(p, pos, on ? SoundEvents.STONE_BUTTON_CLICK_ON : SoundEvents.STONE_BUTTON_CLICK_OFF, 0.7f, 1f);
        say(p, on ? "💡 Brighter than the surgeon." : "💡 Off. We'll do it by feel.");
    }

    public static void scan(ServerPlayer p, BlockPos pos, boolean on) {
        if (on) {
            sound(p, pos, SoundEvents.BEACON_ACTIVATE, 0.6f, 1.6f);
            say(p, "☢ \"Breathe in. Hold your breath...\"");
        } else say(p, "☢ \"...keep holding...\"");
    }

    public static void scanned(ServerLevel level, BlockPos pos) {
        level.playSound(null, pos, SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.BLOCKS, 0.7f, 1.4f);
        everybodyNear(level, pos, "☢ \"...and breathe out.\" " + SCANS[level.getRandom().nextInt(SCANS.length)]);
    }

    public static void spin(ServerPlayer p, BlockPos pos, boolean on) {
        if (on) {
            sound(p, pos, SoundEvents.MINECART_RIDING, 0.3f, 1.8f);
            say(p, "🌀 Spinning. Did you balance the tubes?");
        } else say(p, "🌀 Hands off, it's still spinning. The last one has a nickname now.");
    }

    /** One time in four nobody balanced the tubes. */
    public static void spun(ServerLevel level, BlockPos pos) {
        boolean rattles = level.getRandom().nextInt(4) == 0;
        if (rattles) {
            for (float pitch : new float[]{0.7f, 0.9f, 1.2f}) level.playSound(null, pos, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.25f, pitch);
            level.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 8, 0.2, 0.1, 0.2, 0.03);
        } else level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 0.6f, 1.5f);
        everybodyNear(level, pos, rattles ? "🌀 KLONK-KLONK-KLONK. Unbalanced. It moved ten centimetres to the left." : "🌀 Done. Plasma on top, cells at the bottom, label on your sleeve.");
    }

    /** Everybody near the Crash Trolley hears who opened it. */
    public static void clear(ServerPlayer p, BlockPos pos) {
        if (tooSoon(p)) return;
        sound(p, pos, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.25f, 1.9f);
        p.level().sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5, pos.getY() + 1.4, pos.getZ() + 0.5, 12, 0.25, 0.15, 0.25, 0.1);
        for (ServerPlayer o : p.level().players()) if (o.blockPosition().distSqr(pos) < NEAR * NEAR)
            o.sendOverlayMessage(Component.literal("⚡ " + p.getPlainTextName() + ": \"CLEAR!\"").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD));
    }

    public static void print(ServerPlayer p, BlockPos pos, BlockHitResult hit) {
        if (tooSoon(p)) return;
        sound(p, pos, SoundEvents.DISPENSER_FAIL, 0.6f, 0.7f);
        any(p, "🖨", JAMS);
    }

    public static void fish(ServerPlayer p, BlockPos pos, BlockHitResult hit) {
        if (tooSoon(p)) return;
        sound(p, pos, SoundEvents.FISH_SWIM, 0.8f, 1.2f);
        any(p, "🐠", FISH);
    }

    public static void apron(ServerPlayer p, BlockPos pos, BlockHitResult hit) {
        if (tooSoon(p)) return;
        sound(p, pos, SoundEvents.ARMOR_EQUIP_LEATHER.value(), 0.7f, 0.6f);
        any(p, "🦺", APRONS);
    }

    public static void wash(ServerPlayer p, BlockPos pos, BlockHitResult hit) {
        if (tooSoon(p)) return;
        sound(p, pos, SoundEvents.GENERIC_SPLASH, 0.3f, 1.5f);
        p.level().sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 10, 0.15, 0.05, 0.15, 0);
        any(p, "🧼", SINK);
    }

    public static void plant(ServerPlayer p, BlockPos pos, BlockHitResult hit) {
        if (tooSoon(p)) return;
        sound(p, pos, SoundEvents.DRY_GRASS, 0.8f, 1f);
        any(p, "🪴", PLANT);
    }

    /** The same menu all day long, for everybody. There is always fish. */
    public static String menu(long day) {
        return "🍽 Today: " + pick(MENU[0], day) + ", " + pick(MENU[1], day) + " and " + pick(MENU[2], day) + ".";
    }

    private static String pick(String[] from, long day) { return from[(int) Math.floorMod(day, (long) from.length)]; }

    public static void menu(ServerPlayer p, BlockPos pos, BlockHitResult hit) {
        if (tooSoon(p)) return;
        sound(p, pos, SoundEvents.DECORATED_POT_INSERT, 0.7f, 1.4f);
        say(p, menu(DayLength.dayNumber(p.level())));
    }
}
