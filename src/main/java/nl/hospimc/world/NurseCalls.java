package nl.hospimc.world;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * The night nurse, who phones the doctor on wachtdienst above their hotbar and mentions the new patients in the
 * same breath. That spot holds one message, so her line is held for a few seconds and other wachtdienst messages
 * wait for it. No joke comes back before all the others have been used.
 */
final class NurseCalls {
    /** How long a call stays readable; the game itself fades a message after about 3 seconds. */
    private static final int HOLD = 20 * 5;

    private static final String HELLO = "Hi dokter, it's the night nurse!";

    /** Keep these short (about 33 characters): the text above the hotbar never wraps, it runs off the screen. */
    static final List<String> LINES = List.of(
            // The classics
            "Dokter, kamer 12 vraagt naar u.",
            "Dokter, it's kamer 12 again.",
            "Kamer 12 says you were rude.",
            "Sorry to wake you. Oh wait.",
            "Paracetamol for bed 4? Again?",
            "He wants a second opinion. Yours.",
            // Reasons to call at 3 a.m.
            "Bed 7 can't sleep. I woke him up.",
            "I woke bed 7 for his sleeping pill.",
            "Bed 9 has a sore toe. Since May.",
            "Bed 3 is asleep. Is that normal?",
            "BP is 120/80. I don't trust it.",
            "The lab says haemolysed. Again.",
            "Not urgent, I saw you were online.",
            "Can you sign this? It's from May.",
            "Fever of 37.2! Family is coming.",
            "Bed 2 pulled out bed 3's IV.",
            "Bed 6 hasn't pooped in two days.",
            "Bed 6 pooped. Come and look.",
            "It was beeping. I unplugged it.",
            "Wrong number. Now you're awake.",
            "Never mind, it solved itself.",
            // Patients
            "He googled it. He printed it out.",
            "Two beers a day. Size unknown.",
            "Pain is 11/10. He's eating chips.",
            "He takes 'a small white pill'.",
            "He wants a real doctor. Not you.",
            "He 'fell on it'. Bring gloves.",
            "He wants to go home. Me too.",
            "He's green and he bites. Yours.",
            "It's a skeleton. Ortho said no.",
            "The patient is hissing. Hurry.",
            "Eight legs. Do we bill per leg?",
            // Colleagues
            "Surgery says internal. So, you.",
            "Ortho found a heart. What is it?",
            "Cardio was sleeping so nicely.",
            "Radio says 'correlate clinically'.",
            "Anesthesie is on coffee break.",
            "The stagiair wants to try. Run.",
            "It's all in the handover. It isn't.",
            // Hospital life
            "The printer is out of paper.",
            "The computer is updating. 1 of 347.",
            "I ate your yoghurt. It was good.",
            "There was pizza. Was.",
            "Coffee machine died. Started CPR.",
            "Quiet night, hè? Oops. I said it.",
            "Full moon. I just feel it.",
            "It's in Boron. Chapter 1 to 62.",
            "Security is towing your car.",
            "The mutualiteit wants klevertjes.",
            // About you
            "Still alive? It's for the planning.",
            "You sound tired. Go sleep. Haha.",
            "You're on tomorrow too. My idea.",
            "Your overtime is now a hobby.",
            "I'm going home now. Good luck!");

    private static final List<String> deck = new ArrayList<>();
    private static String last = "";
    private static boolean greeted;
    private static Component held, waiting;
    private static int heldUntil;

    private NurseCalls() {}

    /** A new wachtdienst: nothing left over from the previous one, and she introduces herself first. */
    static void begin() {
        greeted = false;
        held = waiting = null;
    }

    /** She phones: a joke, plus how many patients just turned up (if any). */
    static void ring(int now, ServerPlayer p, int patients) {
        String line = greeted ? draw(p.getRandom()) : HELLO;
        greeted = true;
        var text = Component.literal("📞 \"" + line + "\"").withStyle(ChatFormatting.GOLD);
        if (patients > 0) text.append(Component.literal(" (" + patients + " new patient" + (patients > 1 ? "s are" : " is") + " looking for you)")
                .withStyle(ChatFormatting.RED));
        p.playSound(SoundEvents.NOTE_BLOCK_BIT.value(), 0.6f, 1.8f);
        if (patients > 0) p.playSound(SoundEvents.NOTE_BLOCK_PLING.value(), 0.8f, 2f);
        held = text;
        heldUntil = now + HOLD;
        p.sendOverlayMessage(text);
    }

    /** Another wachtdienst message for the same spot: right away, or once the nurse has finished talking. */
    static void say(ServerPlayer p, Component text) {
        if (held == null) p.sendOverlayMessage(text);
        else waiting = text;
    }

    /** Called every second: repeats the current call so it doesn't fade, then lets a waiting message through. */
    static void tick(int now, ServerPlayer p) {
        if (held == null) return;
        // The last repeat still shows for the game's own 3 seconds, unless another message is waiting.
        if (now < heldUntil) {
            p.sendOverlayMessage(held);
            return;
        }
        held = null;
        if (waiting != null) p.sendOverlayMessage(waiting);
        waiting = null;
    }

    /** The next line from a shuffled deck, which is reshuffled once it runs out (never the same line twice in a row). */
    private static String draw(RandomSource r) {
        if (deck.isEmpty()) {
            deck.addAll(LINES);
            Collections.shuffle(deck, new Random(r.nextLong()));
            if (deck.getLast().equals(last)) Collections.swap(deck, 0, deck.size() - 1);
        }
        return last = deck.removeLast();
    }
}
