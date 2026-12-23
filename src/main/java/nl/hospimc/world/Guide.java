package nl.hospimc.world;

import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import nl.hospimc.career.Career;
import nl.hospimc.career.CareerData;
import nl.hospimc.career.Phd;
import nl.hospimc.career.Rank;
import nl.hospimc.career.SubSpecialty;
import nl.hospimc.career.Wallet;
import nl.hospimc.registry.ModItems;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The guide book everyone gets on first join and with /medbro guide. Page 1 says what this player should do next and
 * page 2 what their hospital needs; both are written again each time the book is opened. After that come the
 * contents, a step-by-step walkthrough and a short part to look things up ({@link GuidePages}, from tools/guide_gen.py).
 */
public final class Guide {
    public static final String TITLE = "Med-bro Survival Guide";
    /** What the book was called up to 1.4.0; those copies turn into the guide when opened. */
    private static final String OLD_TITLE = "Med-bro Simulator Encyclopedia";
    private static final String AUTHOR = "Faculty of Medicine";
    private static final int HOSPITAL_PAGE = 2;
    private static final Pattern MARKUP = Pattern.compile("\\*\\*(.+?)\\*\\*|\\[\\[(\\d+)\\|(.+?)]]");

    private Guide() {}

    public static void init() {
        UseItemCallback.EVENT.register((player, level, hand) -> {
            ItemStack held = player.getItemInHand(hand);
            if (player instanceof ServerPlayer p && isGuide(held)) {
                held.set(DataComponents.WRITTEN_BOOK_CONTENT, content(p));
                p.containerMenu.broadcastChanges();   // the client must have the new pages before it opens the book
            }
            return InteractionResult.PASS;
        });
    }

    private static boolean isGuide(ItemStack s) {
        WrittenBookContent c = s.is(Items.WRITTEN_BOOK) ? s.get(DataComponents.WRITTEN_BOOK_CONTENT) : null;
        return c != null && c.author().equals(AUTHOR) && (c.title().raw().equals(TITLE) || c.title().raw().equals(OLD_TITLE));
    }

    public static ItemStack book(ServerPlayer p) {
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, content(p));
        return book;
    }

    public static void give(ServerPlayer p) {
        Career.give(p, book(p));
    }

    private static WrittenBookContent content(ServerPlayer p) {
        List<Filterable<Component>> pages = new ArrayList<>();
        pages.add(Filterable.passThrough(nextStep(p)));
        pages.add(Filterable.passThrough(hospital(p)));
        pages.add(Filterable.passThrough(contents("Step by step", GuidePages.STEPS)));
        pages.add(Filterable.passThrough(contents("Look it up", GuidePages.LOOK_IT_UP)));
        for (String[] t : GuidePages.PAGES) pages.add(Filterable.passThrough(withBackButton(text(title(t[0]), t[1]))));
        return new WrittenBookContent(Filterable.passThrough(TITLE), AUTHOR, 0, pages, true);
    }

    // ── the two pages about you ──

    /** Page 1: the next rank as a checklist, and the one thing to do now. */
    private static Component nextStep(ServerPlayer p) {
        CareerData d = Career.get(p);
        Rank rank = d.rank();
        MutableComponent page = title(shortName(rank));
        if (rank.next().isEmpty()) {
            text(page, "You made it, Professor. Nobody can fail you anymore.\n\n**Do this now**\nTurn your hospital into a UZ and fail some students yourself.\n");
            return links(page, HOSPITAL_PAGE, "Your hospital");
        }
        // the choices for one rank all ask for the same things, except ANIOS
        Rank goal = rank.next().getFirst();
        Item key = goal.keyItem();
        boolean xp = d.xp() >= goal.xpRequired, hasKey = key == null || Career.countItem(p, key) > 0;
        boolean phd = !goal.isProfessor() || Phd.isDoctor(p);
        text(page, "Next: **" + goalName(rank, goal) + "**\n");
        check(page, xp, xp ? goal.xpRequired + " XP" : d.xp() + " / " + goal.xpRequired + " XP");
        if (key != null) check(page, hasKey, itemName(key));
        if (goal.isProfessor()) check(page, phd, "PhD");
        check(page, false, "Pass the exam");

        boolean employed = Claims.hospitalOf(p) != null;
        String now;
        int chapter;
        if (rank.tier >= 5 && !employed) {
            now = "Open your own hospital. Finally.";
            chapter = GuidePages.OWN;
        } else if (SubSpecialty.chosen(p, rank.branch()).size() < rank.subSpecialtySlots()) {
            boolean fellowship = rank.subSpecialtySlots() > 1;
            now = fellowship ? "Start your Fellowship at your Study Desk." : "Pick a sub-specialty at your Study Desk.";
            chapter = fellowship ? GuidePages.END : GuidePages.CLASS;
        } else if (xp && hasKey && phd) {
            now = "Eat, then take the exam at your Study Desk.";
            chapter = GuidePages.EXAM;
        } else if (rank == Rank.CO_ASSISTENT && !hasKey && d.xp() >= Rank.ANIOS.xpRequired) {
            now = "Find a Training Position, or become ANIOS without one.";
            chapter = GuidePages.PATH;
        } else if (xp && !hasKey) {
            now = key == ModItems.WHITE_COAT ? "Craft a White Coat." : "Find a " + itemName(key) + ".";
            chapter = key == ModItems.WHITE_COAT ? GuidePages.GEAR : key == ModItems.TRAINING_POSITION ? GuidePages.PATH
                    : key == ModItems.RIZIV_NUMBER ? GuidePages.CLASS : GuidePages.END;
        } else if (xp) {
            now = "Finish your PhD. Beware of Reviewer 2.";
            chapter = GuidePages.END;
        } else if (rank == Rank.ASPIRANT) {
            now = "Open chests, kill monsters, get home and study the loot.";
            chapter = GuidePages.STUDY;
        } else if (!employed) {
            now = "Study more loot, and get hired by a hospital.";
            chapter = GuidePages.HIRED;
        } else {
            now = "Take calls, study the loot.";
            chapter = rank.tier >= 3 ? GuidePages.BIG : GuidePages.CALL;
        }
        text(page, "\n**Do this now**\n" + now + "\n");
        return links(page, chapter, "Show me how");
    }

    private static String goalName(Rank rank, Rank goal) {
        return switch (rank) {
            case CO_ASSISTENT, ANIOS -> "ASO or HAIO";
            case ASO -> "Specialist";
            default -> shortName(goal);
        };
    }

    /** One word where possible: a book line is short, and these pages have to fit. */
    private static String shortName(Rank r) {
        return switch (r) {
            case ASPIRANT -> "Aspirant";
            case STUDENT -> "Student";
            default -> r.isEndgame() ? r.displayName.split(" ")[0] : r.displayName;
        };
    }

    private static String itemName(Item item) {
        return item == ModItems.DE_BORON ? "Boron & Boulpaep" : new ItemStack(item).getHoverName().getString();
    }

    private static String shortName(Hospital.Tier t) {
        return switch (t) {
            case REGIONAAL -> "Regionaal";
            case ZIEKENHUISNETWERK -> "Netwerk";
            default -> t.prefix;
        };
    }

    /** Page 2: what the player's hospital needs to grow, or how to get one. */
    private static Component hospital(ServerPlayer p) {
        UUID h = Claims.hospitalOf(p);
        if (h == null) {
            boolean mayOpen = Career.rank(p).tier >= 5;
            MutableComponent page = text(title("Your hospital"), mayOpen
                    ? "You don't have one, and you're a real doctor now. Embarrassing.\n\n**Do this now**\nOpen your own, or join a friend's.\n"
                    : "You're unemployed.\n\n**Do this now**\nAsk a hospital owner for an invite. Any rank can join.\n");
            return links(page, mayOpen ? GuidePages.OWN : GuidePages.HIRED, "Show me how");
        }
        Hospital.Tier tier = Hospital.tier(h), next = tier.next();
        MutableComponent page = title("Your " + shortName(tier));
        if (next == null) {
            text(page, "The top. There is no \"UZ Plus\".\n\n**Do this now**\nTwo Code Zwart calls a day. Enjoy.\n");
            return links(page, GuidePages.BIG, "The big calls");
        }
        List<String> todo = new ArrayList<>();
        for (Rooms.Room r : Rooms.Room.values()) {
            if (r.minTier > tier.ordinal()) continue;
            int level = Math.max(1, next.roomLevelNeeded(r.minTier));
            if (!Rooms.active(h, r) || Rooms.level(h, r) < level) todo.add(r.displayName + (level > 1 ? " " + Rooms.roman(level) : ""));
        }
        long euros = Kas.available(p, h);
        text(page, "Next: **" + shortName(next) + "**\n");
        check(page, todo.isEmpty(), todo.isEmpty() ? "All rooms work" : todo.size() == 1 ? "1 room to do" : todo.size() + " rooms to do");
        check(page, euros >= next.euros, Wallet.format(next.euros));
        if (next.minRankTier > 0) check(page, Hospital.topMemberTier(h, p) >= next.minRankTier, next.minRankTier >= 8 ? "A Professor" : "A tier " + next.minRankTier + " doctor");
        String now = !todo.isEmpty() ? "Get this room working: " + todo.getFirst() + "."
                : euros < next.euros ? "Earn euros with calls, and fill the Kas together."
                : "Put the items in the desk storage and upgrade (U).";
        text(page, "\n**Do this now**\n" + now + "\n");
        return links(page, tier == Hospital.Tier.PRAKTIJK && !todo.isEmpty() ? GuidePages.OWN : GuidePages.GROW, "Show me how");
    }

    private static void check(MutableComponent page, boolean done, String what) {
        page.append(plain((done ? "✔ " : "☐ ") + what + "\n", done ? ChatFormatting.DARK_GREEN : ChatFormatting.BLACK));
    }

    private static Component links(MutableComponent page, int chapter, String label) {
        return page.append("\n").append(link("▶ " + label, chapter)).append("\n").append(link("▶ All steps", GuidePages.CONTENTS));
    }

    // ── building pages ──

    private static Component contents(String title, GuidePages.Entry[] entries) {
        MutableComponent page = title(title);
        for (int i = 0; i < entries.length; i++) page.append(i == 0 ? "" : "\n").append(link("▶ " + entries[i].label(), entries[i].page()));
        return page;
    }

    /** The first part has no style of its own, or every later part would inherit the bold. */
    private static MutableComponent title(String t) {
        return Component.empty().append(Component.literal(t + "\n\n").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
    }

    private static MutableComponent withBackButton(MutableComponent page) {
        return page.append("\n").append(link("◀ Contents", GuidePages.CONTENTS));
    }

    /** Adds text to a page: **bold** and [[page|label]] links. */
    private static MutableComponent text(MutableComponent page, String text) {
        Matcher m = MARKUP.matcher(text);
        int at = 0;
        while (m.find()) {
            page.append(plain(text.substring(at, m.start()), ChatFormatting.BLACK));
            page.append(m.group(1) != null ? Component.literal(m.group(1)).withStyle(ChatFormatting.BLACK, ChatFormatting.BOLD)
                    : link("▶ " + m.group(3), Integer.parseInt(m.group(2))));
            at = m.end();
        }
        return page.append(plain(text.substring(at), ChatFormatting.BLACK));
    }

    private static Component plain(String text, ChatFormatting color) { return Component.literal(text).withStyle(color); }

    private static Component link(String label, int page) {
        return Component.literal(label).withStyle(s -> s.withColor(ChatFormatting.DARK_BLUE)
                .withClickEvent(new ClickEvent.ChangePage(page))
                .withHoverEvent(new HoverEvent.ShowText(Component.literal("Go to page " + page))));
    }
}
