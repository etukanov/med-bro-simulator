package nl.hospimc.world;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import nl.hospimc.career.Career;
import nl.hospimc.career.Wallet;
import nl.hospimc.helper.VisitorEntity;
import nl.hospimc.registry.ModItems;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Accreditatie: two inspectors walk from room to room for five minutes. Monsters count only when an inspector can see them, so nobody fails
 * because of a cave under the building, and then there is still time to deal with them. Rooms are judged at the end.
 */
final class EventAccreditation extends RandomEvents.Event {
    /** Seconds: to get rid of a monster they saw, and how long they look at one room. */
    private static final int MERCY = 20, LOOK = 10, SIGHT = 20;
    /** On a monster that is in the report already. */
    private static final String NOTED = "hospimc_noted";
    private static final int KAS = 100, KAS_PER_TIER = 75;

    private static final String[] LINES = {"This extinguisher expired in 2011.", "Interesting. Very interesting.", "Do you have a protocol for that? And a protocol for the protocol?",
            "Who signed this? ...Is that a drawing?", "I'll need that in triplicate.", "That plant has more dust than leaves.", "In Leuven they have two of these.", "Are you all washing your hands? All of you?",
            "This door opens the wrong way. All doors do.", "And where is your quality coordinator? ...Who?", "The coffee is compliant. Barely.", "I'm not writing this down because it's good."};

    private final Map<VisitorEntity, Integer> looking = new HashMap<>();
    private final Map<VisitorEntity, List<Rooms.Room>> tour = new HashMap<>();
    /** Monsters they saw, and when their patience with it ends. */
    private final Map<Mob, Long> seen = new HashMap<>();
    private final List<String> remarks = new ArrayList<>();

    EventAccreditation(Collection<UUID> hospitals) { super(RandomEvents.Kind.ACCREDITATIE, hospitals); }

    static String blocker(UUID h) { return Rooms.of(h).size() < 2 ? "There's nothing to inspect: this hospital has fewer than two rooms." : null; }

    @Override
    boolean begin() {
        BlockPos first = stop(Rooms.of(hospital()).getFirst());
        BlockPos goal = first != null ? first : Doctors.standNear(level, desk());
        if (goal == null) return false;
        for (String name : List.of("Inspector Mertens", "Inspector De Clercq")) {
            VisitorEntity v = arrive("inspector", Component.literal("📋 " + name).withStyle(ChatFormatting.AQUA), goal);
            if (v == null) return false;
            tour.put(v, new ArrayList<>());
            looking.put(v, 0);
        }
        return true;
    }

    @Override
    List<String> intro() {
        List<String> lines = new ArrayList<>(List.of("Two inspectors are here for the accreditatie. They stay five minutes.",
                "Let them see no monsters, and have every room working when they leave. Pass, and the kas gets " + Wallet.format(reward()) + "."));
        List<String> broken = broken();
        if (!broken.isEmpty()) lines.add("Not working right now: " + String.join(", ", broken) + ". You didn't hear it from us.");
        return lines;
    }

    @Override String subtitle() { return "Act normal. Everybody, act normal."; }

    @Override
    String objective() {
        return !seen.isEmpty() ? "get that monster out!" : remarks.isEmpty() ? "no monsters, no broken rooms" : remarks.size() + (remarks.size() == 1 ? " remark so far" : " remarks so far");
    }

    private int reward() { return KAS + KAS_PER_TIER * Hospital.tier(hospital()).ordinal(); }

    private List<String> broken() { return Rooms.of(hospital()).stream().filter(r -> !Rooms.active(hospital(), r)).map(r -> r.displayName).toList(); }

    private BlockPos stop(Rooms.Room room) {
        BlockPos block = Rooms.blockOf(hospital(), room, level);
        return block == null || !level.isPositionEntityTicking(block) ? null : Doctors.standNear(level, block);
    }

    @Override
    void second() {
        for (VisitorEntity v : people) {
            if (!v.isAlive()) continue;
            if (v.arrived()) {
                int left = looking.merge(v, -1, Integer::sum);
                if (left < 0) next(v);
                else if (left == LOOK / 2) for (ServerPlayer p : level.players()) if (p.distanceTo(v) < 10) RandomEvents.say(p, v, RandomEvents.pick(LINES));
            }
            for (Mob m : level.getEntitiesOfClass(Mob.class, v.getBoundingBox().inflate(SIGHT), m -> m instanceof Enemy && m.isAlive() && Guards.inside(hospital(), m, 0)))
                if (!seen.containsKey(m) && !m.entityTags().contains(NOTED) && v.hasLineOfSight(m)) {
                    seen.put(m, level.getGameTime() + 20 * MERCY);
                    tell(v.getName().getString().substring(3) + " saw a monster (" + m.getName().getString() + "). You have " + MERCY + " seconds to make it a misunderstanding.", ChatFormatting.RED);
                }
        }
        seen.entrySet().removeIf(e -> {
            Mob m = e.getKey();
            if (!m.isAlive() || !Guards.inside(hospital(), m, 0)) return true;
            if (level.getGameTime() < e.getValue()) return false;
            m.addTag(NOTED);
            remarks.add("Vermin on the premises: " + m.getName().getString() + ". It did not have a visitor badge.");
            tell("Too late, the " + m.getName().getString() + " is in the report.", ChatFormatting.RED);
            return true;
        });
    }

    /** On to another room; every room once before they start over. */
    private void next(VisitorEntity v) {
        List<Rooms.Room> todo = tour.get(v);
        if (todo.isEmpty()) {
            todo.addAll(Rooms.of(hospital()));
            Collections.shuffle(todo, new Random(v.getRandom().nextLong()));
        }
        BlockPos to = stop(todo.removeFirst());
        if (to == null) return;
        looking.put(v, LOOK);
        v.walkTo(to);
    }

    @Override void click(ServerPlayer p, VisitorEntity who) { RandomEvents.say(p, who, RandomEvents.pick(LINES)); }

    @Override
    void timeUp() {
        for (Mob m : seen.keySet()) remarks.add("Vermin on the premises: " + m.getName().getString() + ". It waved us goodbye.");
        for (String room : broken()) remarks.add("The " + room + " exists mainly on paper. It does not work.");
        List<ServerPlayer> home = RandomEvents.atHome(hospital());
        if (remarks.isEmpty()) {
            Kas.earn(hospital(), reward());
            tell("Accredited! The inspectors found nothing, and they really tried. +" + Wallet.format(reward()) + " for the kas, and a Casusverslag for everybody who was there.", ChatFormatting.GREEN);
            for (ServerPlayer p : home) Career.give(p, new ItemStack(ModItems.CASUSVERSLAG));
            RandomEvents.finish(this, home);
            return;
        }
        tell("Not accredited: " + remarks.size() + (remarks.size() == 1 ? " remark" : " remarks") + ". You get nothing, except the report. Better luck next time.", ChatFormatting.RED);
        for (ServerPlayer p : home) Career.give(p, report());
    }

    /** A very long report. The real reasons are on page 7, like in every report. */
    private ItemStack report() {
        List<String> pages = new ArrayList<>(List.of("ACCREDITATION REPORT\n\n" + Hospital.name(hospital()) + "\n\nVersion 14 (final)\n(final2)\n(REALLY final)",
                "Table of contents\n\n1. Table of contents\n2. Purpose of this report\n3. Purpose of the purpose\n4. Methodology\n5. Definitions\n6. This page\n7. Findings",
                "2. Purpose\n\nThe purpose of this report is to report.\n\n3. Purpose of the purpose\n\nSee 2.",
                "4. Methodology\n\nTwo inspectors walked around for five minutes and looked worried.\n\nThe worry was scored on a scale from 7 to 10.",
                "5. Definitions\n\n\"Hospital\": see building.\n\"Building\": see hospital.\n\"Doctor\": person who is late.\n\"Coffee\": the only thing here that works.",
                "6. This page\n\nThis page was left blank intentionally, apart from this text, which was added after a complaint about the blank page."));
        StringBuilder found = new StringBuilder("7. Findings\n");
        for (int i = 0; i < remarks.size(); i++) {
            if (i > 0 && i % 2 == 0) {
                pages.add(found.toString());
                found = new StringBuilder("7. Findings (still going)\n");
            }
            found.append("\n- ").append(remarks.get(i)).append("\n");
        }
        pages.add(found.toString());
        pages.add("8. Advice\n\nFix the findings. Then write a report about it.\n\n9. Signatures\n\nInsp. Mertens\nInsp. De Clercq\n\n(sent by fax)");
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Accreditation Report"), "Two inspectors", 0,
                pages.stream().map(s -> Filterable.<Component>passThrough(Component.literal(s))).toList(), true));
        return book;
    }
}
