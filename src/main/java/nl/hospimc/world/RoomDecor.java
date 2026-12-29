package nl.hospimc.world;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import nl.hospimc.registry.ModItems;

import java.util.Locale;

/** What the furniture for the rooms has to say: magazines, the microscope, the organ scale and so on. */
public final class RoomDecor {
    private static final int SMELL = 10, LIVER = 1500;

    private static final String[] HEADLINES = {
            "\"Swine flu: experts advise calm, buy masks themselves.\"",
            "\"New internet money launched. Nobody wants it.\"",
            "\"Will Facebook replace the waiting room?\"",
            "\"Phones without buttons: a fad, says man with buttons.\"",
            "\"Ten tips for the financial crisis.\" Tips 3 to 10 are torn out.",
            "\"Your horoscope: you will meet a doctor. Not today.\"",
            "\"Is coffee healthy?\" Someone wrote \"YES\" in the margin.",
            "\"This summer: low-rise jeans, forever.\"",
            "The crossword is filled in. With only the word \"WAITING\".",
            "\"Shorter waiting times by 2010, minister promises.\"",
            "\"Lose 5 kilos in a week!\" The photo shows a norovirus.",
            "\"Win a trip to Benidorm!\" Closing date: 14 March 2009."};
    private static final String[] FINDINGS = {
            "Two cells. They're not on speaking terms.",
            "It moves! No, that's your eyelash.",
            "Gram-positive. Everyone else here is negative.",
            "Crumbs. Someone had lunch on this slide.",
            "Mitochondria: still the powerhouse of the cell.",
            "A very small patient, waiting for a very small doctor.",
            "Nothing. Magnified 400 times, it's a lot of nothing.",
            "Bacteria. They have seen you too.",
            "The lens cap is on. The report is already signed.",
            "A white blood cell with a tiny hospital badge.",
            "Looks malignant. It's a raisin.",
            "Artefact. Or a new species. Artefact, says the budget."};
    private static final String[] OVERHEARD = {
            "\"It only itches when I sit.\"",
            "\"I fell on it, doctor. It was standing there.\"",
            "\"No, I don't smoke. Only when I breathe out.\"",
            "\"How many glasses? Per day or per hour?\"",
            "\"Does it need to be that long?\" \"It's a thermometer.\"",
            "\"My neighbour has the same, and he's dead.\"",
            "\"I googled it, and I'm pregnant.\" \"Sir...\"",
            "\"It has been like this since the war.\""};
    private static final String[] BONES = {
            "206 bones. You counted 205. Check your pockets.",
            "He passed anatomy. Barely, by the skin of his teeth.",
            "Last student who used the lift instead of the stairs.",
            "He's been waiting for his exam results.",
            "Humerus. No, it really isn't."};
    private static final String[] FILMS = {
            "The light is off. So is the radiologist.",
            "Chest. Nothing broken, except the budget.",
            "Hand. The ring is still on it. The husband isn't.",
            "Skull. There's something in there after all.",
            "Foot. Broken, by the end of a sofa.",
            "Spine. It's a question mark, literally.",
            "Belly, with a key. He drove here. That's the problem."};
    private static final String[][] BLOTS = {
            {"a butterfly", "your supervisor, arms wide, holding your thesis"},
            {"two people dancing", "two consultants fighting over one parking spot"},
            {"a friendly bat", "the night shift you swapped, and forgot"},
            {"a plant in a pot", "a bedpan. It's always a bedpan"}};

    private RoomDecor() {}

    /** Holding the button clicks every 4 ticks. */
    public static boolean tooSoon(ServerPlayer p) { return Places.tooSoon(p, 8); }

    public static void say(ServerPlayer p, String line) { p.sendOverlayMessage(Component.literal(line).withStyle(ChatFormatting.AQUA)); }

    private static void any(ServerPlayer p, String icon, String[] lines) { say(p, icon + " " + lines[p.getRandom().nextInt(lines.length)]); }

    public static void magazines(ServerPlayer p, BlockPos pos, BlockHitResult hit) {
        if (tooSoon(p)) return;
        p.level().playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.8f, 1.1f);
        any(p, "📰 2009:", HEADLINES);
    }

    public static void microscope(ServerPlayer p, BlockPos pos, BlockHitResult hit) {
        if (tooSoon(p)) return;
        p.level().playSound(null, pos, SoundEvents.SPYGLASS_USE, SoundSource.BLOCKS, 0.8f, 1.3f);
        any(p, "🔬", FINDINGS);
    }

    /** Somebody closed the curtain. */
    public static void overheard(ServerPlayer p) { any(p, "Behind the curtain:", OVERHEARD); }

    public static void bone(ServerPlayer p) { any(p, "💀", BONES); }

    public static void film(ServerPlayer p, int film) { say(p, "🩻 " + FILMS[film]); }

    public static void inkblot(ServerPlayer p, int blot) {
        String[] b = BLOTS[blot - 1];
        say(p, "You see " + b[0] + ". What you really see: " + b[1] + ".");
    }

    /** The time on the clock, from the overworld: also in the Nether, where nobody goes home on time either. */
    public static void clock(ServerPlayer p, BlockPos pos, BlockHitResult hit) {
        if (tooSoon(p)) return;
        int minutes = minutes(p.level().getOverworldClockTime()), hour = minutes / 60;
        String line = hour < 6 ? "Night shift. Don't say the Q word." : hour < 8 ? "Handover. Nobody is listening." : hour < 12 ? "Ward round. You're late."
                : hour < 13 ? "Lunch break, in theory." : hour < 17 ? "Your shift is almost over. It isn't." : hour < 18 ? "Your shift ended five minutes ago. Sit down." : "Overtime. Unpaid, of course.";
        say(p, String.format(Locale.ROOT, "🕐 %02d:%02d. %s", hour, minutes % 60, line));
    }

    /** Minutes since midnight. The day of the game starts at six in the morning. */
    public static int minutes(long clockTicks) { return (int) (Math.floorMod(clockTicks + 6000, 24_000L) * 60 / 1000); }

    public static void weigh(ServerPlayer p, BlockPos pos, ItemStack stack) {
        if (tooSoon(p)) return;
        p.level().playSound(null, pos, SoundEvents.ARMOR_EQUIP_CHAIN.value(), SoundSource.BLOCKS, 0.7f, 1.2f);
        if (stack.isEmpty()) {
            say(p, "⚖ Your hand: 400 g. Please keep it attached.");
            return;
        }
        long grams = (long) grams(stack) * stack.getCount();
        say(p, String.format(Locale.ROOT, "⚖ %s%s: %,d g of liver. %s", stack.getCount() > 1 ? stack.getCount() + "x " : "", stack.getHoverName().getString(), grams,
                grams < LIVER / 10 ? "Barely a biopsy." : grams < LIVER * 0.8 ? "Half a liver, at best." : grams < LIVER * 1.3 ? "One healthy liver." : String.format(Locale.ROOT, "That's %,.1f livers.", grams / (double) LIVER)));
    }

    /** One of these, in grams. The same item always weighs the same. */
    static int grams(ItemStack stack) {
        if (stack.is(ModItems.DE_BORON)) return 4200;
        if (stack.is(Items.FEATHER) || stack.is(Items.PAPER)) return 5;
        if (stack.is(Items.ANVIL) || stack.is(Items.NETHERITE_BLOCK)) return 90_000;
        int hash = Math.floorMod(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().hashCode(), 1000);
        return stack.getMaxStackSize() == 1 ? 600 + hash * 3 : 20 + hash / 2;
    }

    /** The microwave is done, and everybody near it knows. */
    public static void ding(ServerLevel level, BlockPos pos, boolean fish, String cook) {
        level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 1f, 1.6f);
        level.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 5, 0.2, 0.1, 0.2, 0.01);
        String line = fish ? "Ding! " + cook + " heated fish. Nobody will ever forget this." : "Ding! The whole room smells of fish. There was no fish in it.";
        for (ServerPlayer p : level.players()) if (p.blockPosition().distSqr(pos) < SMELL * SMELL) say(p, "🐟 " + line);
    }
}
