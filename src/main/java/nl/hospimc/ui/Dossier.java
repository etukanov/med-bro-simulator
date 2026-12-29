package nl.hospimc.ui;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import nl.hospimc.block.DeskBlockEntity;
import nl.hospimc.career.Career;
import nl.hospimc.career.CareerData;
import nl.hospimc.career.Rank;
import nl.hospimc.career.SubSpecialty;
import nl.hospimc.menu.RenameMenu;
import nl.hospimc.menu.StorageMenu;
import nl.hospimc.menu.StudyMenu;
import nl.hospimc.registry.ModBlocks;
import nl.hospimc.registry.ModItems;
import nl.hospimc.world.Annexes;
import nl.hospimc.world.Claims;
import nl.hospimc.world.Guards;
import nl.hospimc.world.Receptionist;
import nl.hospimc.world.Hospital;
import nl.hospimc.world.HospitalSettings;
import nl.hospimc.world.Kas;
import nl.hospimc.world.Role;
import nl.hospimc.world.Rooms;
import nl.hospimc.world.PatientCases;
import nl.hospimc.world.Rooms.Room;
import nl.hospimc.world.Spreekuur;
import nl.hospimc.world.Ward;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The mod's two menus, both drawn by PanelScreen:
 * "Het Dossier" (the med-bro menu: key Y, or a Study Desk) with the class tree and sub-specialty tabs, and the
 * hospital menu (key U, or the Reception Desk / Receptionist) with the hospital upgrades, members and settings tabs.
 * Anyone can look anywhere, but things are only unlocked at the right desk: exams, class switches and sub-specialties at your Study Desk, hospital upgrades
 * at your Reception Desk. Operators have a third menu, see AdminMenu. The server builds every page; the client (PanelScreen) only draws it.
 */
public final class Dossier {
    private Dossier() {}

    /** Where the menu was opened from: that decides what may be unlocked. */
    public enum Source { POCKET, STUDY_DESK, RECEPTION_DESK }

    private record Session(Source source, BlockPos pos, UUID hospital, String tab) {
        Session withTab(String t) { return new Session(source, pos, hospital, t); }
    }

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();

    // colors (ARGB)
    static final int GREEN = 0xFF5BD55B, RED = 0xFFE04848, YELLOW = 0xFFFFE066, GOLD = 0xFFFFB531, WHITE = 0xFFF2F2F2,
            GRAY = 0xFFA0A0A0, AQUA = 0xFF6FD6F0;

    public static void init() {
        PayloadTypeRegistry.clientboundPlay().register(PanelData.TYPE, PanelData.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(PanelData.Action.TYPE, PanelData.Action.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(PanelData.Action.TYPE, (payload, ctx) -> handle(ctx.player(), payload.action()));
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> {
            SESSIONS.remove(h.player.getUUID());
            LAST_MEDBRO.remove(h.player.getUUID());
            LAST_HOSPITAL.remove(h.player.getUUID());
            PENDING.remove(h.player.getUUID());
        });
        // A singleplayer game can open another world without restarting: forget everything about this one.
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            SESSIONS.clear();
            LAST_MEDBRO.clear();
            LAST_HOSPITAL.clear();
            PENDING.clear();
        });
    }

    // ───────────────────────────── "are you sure?" ─────────────────────────────

    /** What "Yes" does, per player: only the last question counts. Runs on the server, so it checks everything again. */
    private static final Map<UUID, Pending> PENDING = new HashMap<>();

    private record Pending(int token, Runnable action) {}

    private static int nextToken;

    /**
     * Shows the small "You sure you want to…?" pop-up on top of whatever menu is open. yes runs when they confirm;
     * it must check its own requirements, because things may have changed in the meantime. closeAfter closes the menu on Yes
     * (for things that happen in the world, like a boss fight). If the player's game can't show the pop-up, yes runs right away.
     */
    public static void ask(ServerPlayer p, Item icon, String question, List<Component> details, String yesLabel, boolean closeAfter, Runnable yes) {
        if (!ServerPlayNetworking.canSend(p, PanelData.TYPE)) {
            yes.run();
            return;
        }
        int token = ++nextToken;
        PENDING.put(p.getUUID(), new Pending(token, yes));
        PanelData.Tile body = new PanelData.Tile(0, 0, stack(icon), t(question), Component.empty(), Component.empty(), YELLOW, false, false, "", details);
        ServerPlayNetworking.send(p, new PanelData(PanelData.CONFIRM, t("Are you sure?"), Component.empty(), Component.empty(), 1, 50, List.of(), List.of(body), List.of(),
                List.of(new PanelData.Button("#back", t("✖ No"), true, List.of()),
                        new PanelData.Button((closeAfter ? "!" : "") + "yes:" + token, t("✔ " + yesLabel), true, List.of())), false));
    }

    /** Can this player's game show the pop-up of {@link #ask}? */
    public static boolean canAsk(ServerPlayer p) { return ServerPlayNetworking.canSend(p, PanelData.TYPE); }

    /** Closes whatever menu p has open and forgets which page it was on, because what it showed is gone. */
    public static void close(ServerPlayer p) {
        SESSIONS.remove(p.getUUID());
        PENDING.remove(p.getUUID());
        p.closeContainer();
    }

    /** The PhD button: enrolling, submitting and defending each get their own question. */
    public static void askPhd(ServerPlayer p, java.util.function.BooleanSupplier stillThere) {
        nl.hospimc.career.Phd.Step step = nl.hospimc.career.Phd.nextStep(p);
        String why = nl.hospimc.career.Phd.blocker(p, step);
        if (why != null) {
            p.sendSystemMessage(t("✖ " + why, ChatFormatting.RED));
            return;
        }
        Runnable yes = () -> {
            if (stillThere.getAsBoolean() && nl.hospimc.career.Phd.nextStep(p) == step) nl.hospimc.career.Phd.deskAction(p);
        };
        switch (step) {
            case ENROLL -> ask(p, ModItems.TEXTBOOK, "You sure you want to start a PhD?", List.of(
                    t("You need " + nl.hospimc.career.Phd.PAPERS_NEEDED + " papers (" + nl.hospimc.career.Phd.costText() + " each) and a public defense."),
                    t("Until you finish you get a PhD salary: trade-ins pay " + nl.hospimc.career.Phd.SALARY_CUT_PCT + "% less. You can't quit.", ChatFormatting.RED),
                    t("Reward: \"Dr.\", +2 hearts, +5% study XP. Required for Professor.", ChatFormatting.GREEN)), "Yes, goodbye weekends", true, yes);
            case PAPER -> ask(p, ModItems.PATIENT_FILE, "You sure you want to submit this paper?", List.of(
                    t("Costs " + nl.hospimc.career.Phd.costText() + " when it gets accepted."),
                    t("Reviewer 2 may want to fight you about it, so bring a weapon.", ChatFormatting.RED)), "Submit", true, yes);
            case DEFEND -> ask(p, Items.WRITABLE_BOOK, "You sure you want to defend your PhD now?", List.of(
                    t("A jury of three attacks you, all at once.", ChatFormatting.RED),
                    t("Fail and you can try again, but if you die you still drop what you carry.")), "Bring it on", true, yes);
            default -> { }
        }
    }

    /** Taking the exam for a rank: a boss fight right here. */
    public static void askExam(ServerPlayer p, Rank target, java.util.function.BooleanSupplier stillThere) {
        String why = Career.promotionBlocker(p, target);
        if (why != null) {
            p.sendSystemMessage(t("✖ " + why, ChatFormatting.RED));
            return;
        }
        List<Component> lines = new ArrayList<>();
        lines.add(t("This is a boss fight. You get " + nl.hospimc.world.Exams.timeLimitMinutes(target) + " minutes.", ChatFormatting.RED));
        Item key = target.keyItem();
        if (key != null && target.consumesKey()) lines.add(t("Uses 1× " + stack(key).getHoverName().getString() + " if you pass."));
        lines.add(t("Fail and you can try again, but if you die you still drop what you carry."));
        if (target.tier == 4 || target.tier == 5) lines.add(t("Another class of this tier? Switching later costs " + Career.switchCostText(target) + ".", ChatFormatting.GRAY));
        ask(p, rankIcon(target), "You sure you want to take the exam for " + target.fullName() + "?", lines, "Start the exam", true,
                () -> { if (stillThere.getAsBoolean()) Career.promote(p, target, false); });
    }

    /** Retraining to another class of the same tier. */
    public static void askSwitch(ServerPlayer p, Rank target, java.util.function.BooleanSupplier stillThere) {
        String why = Career.switchBlocker(p, target);
        if (why != null) {
            p.sendSystemMessage(t("✖ " + why, ChatFormatting.RED));
            return;
        }
        ask(p, rankIcon(target), "You sure you want to switch to " + target.fullName() + "?", List.of(
                t("Costs " + Career.switchCostText(target) + "."),
                t("You can't use the weapons and armor of your old class any more.", ChatFormatting.RED),
                t("Switching back costs the same again.", ChatFormatting.GRAY)), "Switch", true,
                () -> { if (stillThere.getAsBoolean()) Career.switchClass(p, target); });
    }

    /** Trading a claimed sub-specialty for another one. done runs after a Yes that worked. */
    private static void askSwap(ServerPlayer p, SubSpecialty old, SubSpecialty next, java.util.function.BooleanSupplier stillThere, Runnable done) {
        String why = SubSpecialty.swapBlocker(p, old, next);
        if (why != null) {
            p.sendOverlayMessage(t("✖ " + why, ChatFormatting.RED));
            return;
        }
        String price = nl.hospimc.career.Wallet.format(SubSpecialty.SWITCH_PRICE);
        ask(p, next.icon(), "You sure you want to switch " + old.displayName + " for " + next.displayName + "?", List.of(
                t("Costs " + price + " from your own wallet."),
                t("You lose: " + old.hudText(), ChatFormatting.RED),
                t("You get: " + next.hudText(), ChatFormatting.GREEN),
                t("Switching back costs " + price + " again.", ChatFormatting.GRAY)), "Switch", false, () -> {
            if (!stillThere.getAsBoolean()) p.sendOverlayMessage(t("📚 Go to your Study Desk to do that.", ChatFormatting.RED));
            else if (SubSpecialty.swap(p, old, next)) done.run();
        });
    }

    /** Opens (or refreshes) the menu for a player. Returns false if their game can't show it (old mod version). */
    public static boolean open(ServerPlayer p, Source source, BlockPos pos, UUID hospital, String tab) {
        if (!ServerPlayNetworking.canSend(p, PanelData.TYPE)) return false;
        Session s = new Session(source, pos, hospital, tab);
        SESSIONS.put(p.getUUID(), s);
        send(p, s);
        return true;
    }

    /** Tabs of the med-bro menu (Het Dossier); every other tab belongs to the hospital menu. */
    private static boolean medbroTab(String tab) { return tab.equals("tree") || tab.equals("perks") || tab.startsWith(SWAP); }

    /** The sub-specialty tab while the player picks a replacement: "swap:" + the id of the one they give up. */
    private static final String SWAP = "swap:";

    private static SubSpecialty swapping(Session s) { return s.tab.startsWith(SWAP) ? SubSpecialty.byId(s.tab.substring(SWAP.length())) : null; }

    /** Last tab of each menu, so the keys reopen where you were. */
    private static final Map<UUID, String> LAST_MEDBRO = new HashMap<>(), LAST_HOSPITAL = new HashMap<>();

    /** Opens the hospital menu from anywhere (U key, /medbro hospital). False if the game can't show it. */
    public static boolean openHospital(ServerPlayer p) {
        return open(p, Source.POCKET, null, Claims.hospitalOf(p), LAST_HOSPITAL.getOrDefault(p.getUUID(), "hospital"));
    }

    /** Opens the med-bro menu (Het Dossier) from anywhere (Y key, /medbro menu). */
    public static boolean openMedbro(ServerPlayer p) {
        return open(p, Source.POCKET, null, Claims.hospitalOf(p), LAST_MEDBRO.getOrDefault(p.getUUID(), "tree"));
    }

    /**
     * A fresh, unbound Reception Desk was right-clicked: ask "Do you want to open your own praktijk?".
     * Returns false if the player's game can't show the menu.
     */
    public static boolean askFound(ServerPlayer p, BlockPos pos) {
        return open(p, Source.RECEPTION_DESK, pos, null, "found");
    }

    private static PanelData foundPage(ServerPlayer p, Session s) {
        String why = s.pos == null ? "No desk." : nl.hospimc.block.HospitalCoreBlock.foundBlocker(p, (ServerLevel) p.level(), s.pos);
        UUID mine = Claims.hospitalOf(p);
        boolean reopen = why == null && mine != null;
        List<Component> tip = List.of(t("The desk gets bound to you: only you can break and move it."),
                t("Invite colleagues in the Members tab of the hospital menu (U).", ChatFormatting.GRAY));
        PanelData.Tile tile = new PanelData.Tile(0, 0, stack(ModItems.RECEPTION_DESK),
                t(reopen ? "Reopen " + Hospital.name(mine) + " here?" : "Do you want to open your own praktijk?"),
                why != null ? t(why) : reopen ? t("Your hospital has no desk right now. This one will do: tier and rooms come along.")
                        : t("Start with one plaster and a coffee machine that's broken. The rest is up to you, dokter."),
                why == null ? t("Unbound desk") : t("✖ Can't open here"), why == null ? YELLOW : RED, why == null, false, "", tip);
        List<PanelData.Button> buttons = List.of(
                new PanelData.Button("#close", t("✖ No"), true, List.of(t("Maybe later."))),
                new PanelData.Button("found", t(reopen ? "✔ Yes, reopen it" : "✔ Yes, open my praktijk"), why == null,
                        why == null ? List.of(t("▶ Bind this desk to you", ChatFormatting.YELLOW)) : List.of(t("✖ " + why, ChatFormatting.RED))));
        return new PanelData("found", t("🛎 Reception Desk"), t("This reception desk doesn't belong to anyone yet."),
                t("Opening a praktijk claims the area around the desk."), 1, 58, List.of(), List.of(tile), List.of(), buttons, false);
    }

    private static void send(ServerPlayer p, Session s) {
        if (s.tab.equals("found")) {
            ServerPlayNetworking.send(p, foundPage(p, s));
            return;
        }
        if (AdminMenu.isTab(s.tab)) {
            if (AdminMenu.allowed(p)) ServerPlayNetworking.send(p, AdminMenu.page(p, s.tab));
            else AdminMenu.deny(p);
            return;
        }
        (medbroTab(s.tab) ? LAST_MEDBRO : LAST_HOSPITAL).put(p.getUUID(), s.tab.equals("invites") || s.tab.startsWith("member:") ? "members" : s.tab.equals("receptionist") ? "settings" : s.tab.equals("guards") ? "hospital" : s.tab.startsWith(PATIENT) ? "spreekuur" : s.tab.startsWith(SWAP) ? "perks" : s.tab);
        PanelData data = switch (s.tab) {
            case "perks" -> perksPage(p, s);
            case "hospital" -> hospitalPage(p, s);
            case "members" -> membersPage(p, s);
            case "invites" -> invitesPage(p, s);
            case "settings" -> settingsPage(p, s);
            case "kas" -> kasPage(p, s);
            case "receptionist" -> receptionistPage(p, s);
            case "guards" -> guardsPage(p, s);
            case "spreekuur" -> spreekuurPage(p, s);
            default -> s.tab.startsWith(PATIENT) ? patientPage(p, s) : s.tab.startsWith("member:") ? memberPage(p, s) : s.tab.startsWith(SWAP) ? perksPage(p, s) : treePage(p, s);
        };
        ServerPlayNetworking.send(p, data);
    }

    // ───────────────────────────── actions ─────────────────────────────

    private static void handle(ServerPlayer p, String raw) {
        String action = raw.startsWith("!") ? raw.substring(1) : raw;
        if (action.startsWith("yes:")) {
            Pending todo = PENDING.get(p.getUUID());
            if (todo == null || !action.equals("yes:" + todo.token)) return;
            PENDING.remove(p.getUUID());
            if (p.isAlive()) todo.action.run();
            return;
        }
        Session s = SESSIONS.get(p.getUUID());
        if (action.equals("open") || action.equals("openhospital") || s == null) {
            // "open" = the med-bro menu key, "openhospital" = the hospital menu key.
            boolean hospital = action.equals("openhospital");
            String tab = (hospital ? LAST_HOSPITAL : LAST_MEDBRO).getOrDefault(p.getUUID(), hospital ? "hospital" : "tree");
            open(p, Source.POCKET, null, Claims.hospitalOf(p), tab);
            return;
        }
        int colon = action.indexOf(':');
        String verb = colon < 0 ? action : action.substring(0, colon);
        String arg = colon < 0 ? "" : action.substring(colon + 1);
        // The admin menu: operator rights are checked here on every click, so losing them (or a hacked game) gets nowhere.
        if (AdminMenu.isTab(s.tab) || AdminMenu.isTab(action) || verb.equals("tab") && AdminMenu.isTab(arg)) {
            if (!AdminMenu.allowed(p)) AdminMenu.deny(p);
            else if (!verb.equals("tab")) AdminMenu.act(p, s.tab, action);
            else if (AdminMenu.isTab(arg) || medbroTab(arg)) show(p, arg);
            return;
        }
        switch (verb) {
            case "tab" -> {
                // Tabs only switch within the same menu.
                if (s.tab.equals("found") || medbroTab(arg) != medbroTab(s.tab)) return;
                Session n = s.withTab(arg);
                SESSIONS.put(p.getUUID(), n);
                send(p, n);
                return;
            }
            case "exam", "switch", "claim", "swap", "study", "phd" -> {
                if (!atStudyDesk(p, s)) {
                    p.sendOverlayMessage(Component.literal("📚 Go to your Study Desk to do that.").withStyle(ChatFormatting.RED));
                    break;
                }
                Rank r = Rank.byId(arg);
                switch (verb) {
                    case "exam" -> { if (r != null) askExam(p, r, () -> atStudyDesk(p, s)); return; }
                    case "switch" -> { if (r != null) askSwitch(p, r, () -> atStudyDesk(p, s)); return; }
                    case "phd" -> { askPhd(p, () -> atStudyDesk(p, s)); return; }
                    case "study" -> {
                        BlockPos pos = s.pos;
                        p.openMenu(new SimpleMenuProvider((id, inv, pl) -> new StudyMenu(id, inv, p, pos), Component.literal("Study Desk")));
                        return;
                    }
                    case "swap" -> {
                        SubSpecialty old = SubSpecialty.byId(arg);
                        if (old == null) break;
                        String why = SubSpecialty.swapBlocker(p, old);
                        if (why != null) { p.sendOverlayMessage(t("✖ " + why, ChatFormatting.RED)); break; }
                        Session n = s.withTab(SWAP + old.id());
                        SESSIONS.put(p.getUUID(), n);
                        send(p, n);
                        return;
                    }
                    default -> {
                        SubSpecialty sub = SubSpecialty.byId(arg), old = swapping(s);
                        if (sub == null) break;
                        if (old == null) { SubSpecialty.claim(p, sub); break; }
                        askSwap(p, old, sub, () -> atStudyDesk(p, s), () -> {
                            if (SESSIONS.get(p.getUUID()) != s) return;
                            Session n = s.withTab("perks");
                            SESSIONS.put(p.getUUID(), n);
                            send(p, n);
                        });
                        return;
                    }
                }
            }
            case "found" -> {
                if (s.pos == null || s.source != Source.RECEPTION_DESK || !near(p, s.pos, ModBlocks.RECEPTION_DESK)) {
                    p.sendOverlayMessage(Component.literal("🛎 Stand at the desk to do that.").withStyle(ChatFormatting.RED));
                    return;
                }
                if (nl.hospimc.block.HospitalCoreBlock.found(p, (ServerLevel) p.level(), s.pos)) open(p, Source.RECEPTION_DESK, s.pos, Claims.ownedBy(p.getUUID()), "hospital");
                else send(p, s);
                return;
            }
            case "border" -> {
                if (s.hospital == null) break;
                nl.hospimc.world.Border.show(p, s.hospital);
                return;
            }
            case "room", "tier", "storage", "rename", "hireguard", "fireguard", "annex" -> {
                DeskBlockEntity desk = atReceptionDesk(p, s);
                if (desk == null) {
                    p.sendOverlayMessage(Component.literal("🏥 Go to your Reception Desk to do that.").withStyle(ChatFormatting.RED));
                    break;
                }
                UUID owner = s.hospital;
                switch (verb) {
                    case "storage" -> {
                        p.openMenu(new SimpleMenuProvider((id, inv, pl) -> new StorageMenu(id, inv, desk, owner),
                                Component.literal("📦 " + Hospital.name(owner) + ": storage")));
                        return;
                    }
                    case "rename" -> {
                        String why = Hospital.renameBlocker(p, owner);
                        if (why != null) { p.sendOverlayMessage(t(why, ChatFormatting.RED)); break; }
                        BlockPos pos = s.pos;
                        p.openMenu(new SimpleMenuProvider((id, inv, pl) -> new RenameMenu(id, inv, p, owner, pos),
                                Component.literal("Rename " + Hospital.name(owner))));
                        return;
                    }
                    case "hireguard" -> {
                        String why = Guards.hireBlocker(p, owner);
                        if (why != null) { p.sendOverlayMessage(t(why, ChatFormatting.RED)); break; }
                        int slot = Guards.of(owner).size();
                        ask(p, ModItems.PENLAMPJE, "You sure you want to hire a Bewakingsagent?", List.of(
                                t("Costs " + nl.hospimc.career.Wallet.format(Guards.price(slot)) + ", once."),
                                t(Kas.sourceText(p, owner, Guards.price(slot)), ChatFormatting.RED),
                                t("Fights monsters and intruders inside your border. Back the next day after dying.", ChatFormatting.GREEN)), "Hire", false,
                                () -> atDeskAgain(p, s, d -> { if (Guards.of(owner).size() == slot) Guards.hire(p, owner); }));
                        return;
                    }
                    case "annex" -> {
                        if (Annexes.missing(p, owner, desk.storage)) {
                            Rooms.deliver(owner, new ItemStack(ModItems.BOUWVERGUNNING));
                            p.sendOverlayMessage(Component.literal("A copy of your Bouwvergunning is in the storage.").withStyle(ChatFormatting.GREEN));
                            break;
                        }
                        String why = Annexes.buyBlocker(p, owner);
                        if (why != null) { p.sendOverlayMessage(t(why, ChatFormatting.RED)); break; }
                        int had = Annexes.bought(owner);
                        ask(p, ModItems.BOUWVERGUNNING, "You sure you want to buy a Bouwvergunning?", List.of(
                                t("Costs " + nl.hospimc.career.Wallet.format(Annexes.price(had)) + "."),
                                t(Kas.sourceText(p, owner, Annexes.price(had)), ChatFormatting.RED),
                                t("Place it at your border for an annex of " + Annexes.size() + " blocks.", ChatFormatting.GREEN)), "Buy", false,
                                () -> atDeskAgain(p, s, d -> { if (Annexes.bought(owner) == had) Annexes.buy(p, owner); }));
                        return;
                    }
                    case "fireguard" -> {
                        String why = Guards.fireBlocker(p, owner);
                        if (why != null) { p.sendOverlayMessage(t(why, ChatFormatting.RED)); break; }
                        ask(p, ModItems.PENLAMPJE, "You sure you want to fire Bewakingsagent " + arg + "?", List.of(
                                t("You get nothing back, and a new one costs the full price again.", ChatFormatting.RED)), "Fire them", false,
                                () -> atDeskAgain(p, s, d -> Guards.fire(p, owner, arg)));
                        return;
                    }
                    case "tier" -> {
                        Hospital.Tier next = Hospital.tier(owner).next();
                        String why = Hospital.upgradeBlocker(p, owner, desk.storage);
                        if (why != null) { p.sendOverlayMessage(t(why, ChatFormatting.RED)); break; }
                        ask(p, Items.NETHER_STAR, "You sure you want to grow into a " + next.prefix + "?", List.of(
                                t("Costs " + next.costText() + "."),
                                t(Kas.sourceText(p, owner, next.euros), ChatFormatting.RED),
                                t("+" + (next.extraRadius - Hospital.tier(owner).extraRadius) + " base radius" + (next.calls > 1 ? ", " + next.calls + " calls at the same time" : "") + (next.dailyCalls > Hospital.tier(owner).dailyCalls ? ", " + next.dailyCalls + " new calls a day" : "")
                                        + (next == Hospital.Tier.UZ ? ", and a second Code Zwart call a day." : "."), ChatFormatting.GREEN)), "Upgrade", false,
                                () -> atDeskAgain(p, s, d -> { if (Hospital.tier(owner).next() == next) Hospital.upgrade(p, owner, d.storage); }));
                        return;
                    }
                    default -> {
                        Room r = roomById(arg);
                        if (r == null) break;
                        if (Rooms.active(owner, r) && Rooms.level(owner, r) >= Rooms.MAX_LEVEL) break;
                        if (Rooms.active(owner, r) || !Rooms.has(owner, r)) {
                            String why = Rooms.blocker(p, owner, r, desk.storage);
                            if (why != null) { p.sendOverlayMessage(t(why, ChatFormatting.RED)); break; }
                            int lvl = Rooms.level(owner, r) + 1;
                            ask(p, roomIcon(r), lvl == 1 ? "You sure you want to build the " + r.displayName + "?"
                                    : "You sure you want to expand the " + r.displayName + " to level " + Rooms.roman(lvl) + "?", List.of(
                                    t("Costs " + r.costText(lvl) + "."),
                                    t(Kas.sourceText(p, owner, r.euros(lvl)), ChatFormatting.RED),
                                    t(r.perk(lvl), ChatFormatting.GREEN)), lvl == 1 ? "Build" : "Expand", false,
                                    () -> atDeskAgain(p, s, d -> { if (Rooms.level(owner, r) + 1 == lvl) Rooms.build(p, owner, r, d.storage); }));
                            return;
                        } else {
                            if (Rooms.count(desk.storage, r.block().asItem()) == 0 && Career.countItem(p, r.block().asItem()) == 0) {
                                Rooms.deliver(owner, new ItemStack(r.block()));
                                p.sendOverlayMessage(Component.literal("A new room block is in the storage.").withStyle(ChatFormatting.GREEN));
                            } else p.sendOverlayMessage(t("You already have its room block, or it's in the storage. Place it in your base.", ChatFormatting.YELLOW));
                        }
                    }
                }
            }
            // The invite list and the hospital's staff can be managed from anywhere, just like with /medbro hospital.
            case "invite" -> {
                ServerPlayer target = player(p, arg);
                if (target == null) p.sendOverlayMessage(t("That player just went offline.", ChatFormatting.RED));
                else nl.hospimc.command.HospitalCommand.invite(p, target);
            }
            case "kick" -> {
                UUID who = uuid(arg);
                if (who == null) break;
                String name = Claims.playerName(who);
                String why = nl.hospimc.command.HospitalCommand.kickBlocker(p, who, name);
                if (why != null) { p.sendOverlayMessage(t(why, ChatFormatting.RED)); break; }
                ask(p, ModItems.NAME_BADGE, "You sure you want to fire " + name + "?", List.of(
                        t(name + " can't enter the storage or build in your hospital any more.", ChatFormatting.RED),
                        t("You can invite them again later. Awkwardly.")), "Fire them", false, () -> {
                    nl.hospimc.command.HospitalCommand.kick(p, who, name);
                    refresh(p, s);
                });
                return;
            }
            case "role" -> {
                boolean manager = arg.startsWith(Role.ZIEKENHUISMANAGER.name() + ":");
                UUID who = uuid(arg.substring(arg.indexOf(':') + 1));
                if (who == null || Claims.role(s.hospital, who) == null) break;
                String why = Claims.ownerBlocker(p, s.hospital, "hand out roles");
                if (why != null) { p.sendOverlayMessage(t(why, ChatFormatting.RED)); break; }
                String name = Claims.playerName(who);
                ask(p, roleIcon(manager ? Role.ZIEKENHUISMANAGER : Role.ARTS), "You sure you want to make " + name + (manager ? " Ziekenhuismanager?" : " Arts again?"), manager ? List.of(
                        t("They can buy upgrades with the items in the desk storage, invite people, and fire Artsen.", ChatFormatting.RED),
                        t("You can take the role back at any time.")) : List.of(
                        t("They can't buy upgrades, invite or fire any more.", ChatFormatting.RED),
                        t("They keep access to the rooms and the storage.")), manager ? "Hand over the tie" : "Yes, demote", false, () -> {
                    nl.hospimc.command.HospitalCommand.setManager(p, who, name, manager);
                    refresh(p, s);
                });
                return;
            }
            case "setting" -> {
                for (HospitalSettings.Switch sw : HospitalSettings.Switch.values()) if (sw.name().equals(arg)) HospitalSettings.flip(p, s.hospital, sw);
            }
            case "opendoors" -> {
                if (atReceptionDesk(p, s) == null) p.sendOverlayMessage(t("🏥 Go to your Reception Desk to do that.", ChatFormatting.RED));
                else Spreekuur.open(p, s.hospital);
            }
            case "closedoors" -> {
                if (s.hospital != null && Claims.isMember(p, s.hospital)) Spreekuur.close(s.hospital, p.getPlainTextName() + " closed the doors. Everyone goes home.");
            }
            case "ask", "listen", "test", "diagnose", "care" -> {
                UUID patient = patientOf(s);
                if (patient == null) break;
                switch (verb) {
                    case "ask" -> Spreekuur.ask(p, s.hospital, patient, number(arg));
                    case "listen" -> Spreekuur.listen(p, s.hospital, patient);
                    case "test" -> { Room r = roomById(arg); if (r != null) Spreekuur.test(p, s.hospital, patient, r); }
                    case "care" -> { askCare(p, s, patient, number(arg)); return; }
                    default -> { askTreatment(p, s, patient, number(arg)); return; }
                }
            }
            case "pay" -> {
                int euros;
                try { euros = arg.equals("all") ? nl.hospimc.career.Wallet.balance(p) : Integer.parseInt(arg); } catch (NumberFormatException e) { break; }
                String why = Kas.depositBlocker(p, s.hospital, euros);
                if (why != null) { p.sendOverlayMessage(t(why, ChatFormatting.RED)); break; }
                ask(p, Items.GOLD_INGOT, "You sure you want to put " + nl.hospimc.career.Wallet.format(euros) + " in the kas?", List.of(
                        t("It belongs to the hospital from then on. Nobody can take it out, you included.", ChatFormatting.RED),
                        t("It pays for hospital tiers, rooms, room levels and guards.", ChatFormatting.GREEN)), "Pay in", false, () -> {
                    Kas.deposit(p, s.hospital, euros);
                    refresh(p, s);
                });
                return;
            }
            case "welcome" -> {
                String why = s.hospital == null ? "You don't work in a hospital." : HospitalSettings.blocker(p, s.hospital);
                if (why != null) { p.sendOverlayMessage(t(why, ChatFormatting.RED)); break; }
                p.openMenu(new SimpleMenuProvider((id, inv, pl) -> new nl.hospimc.menu.WelcomeMenu(id, inv, s.hospital), Component.literal("Welcome message")));
                return;
            }
            case "receptionlook" -> {
                Receptionist.Look look = Receptionist.Look.byName(arg);
                if (look != null) HospitalSettings.setReceptionistLook(p, s.hospital, look);
            }
            case "receptionname" -> {
                String why = s.hospital == null ? "You don't work in a hospital." : HospitalSettings.blocker(p, s.hospital);
                if (why != null) { p.sendOverlayMessage(t(why, ChatFormatting.RED)); break; }
                String now = Receptionist.nameNow(p.level().getServer(), s.hospital);
                p.openMenu(new SimpleMenuProvider((id, inv, pl) -> new nl.hospimc.menu.ReceptionistNameMenu(id, inv, s.hospital, now), Component.literal("Receptionist's name")));
                return;
            }
            case "handover" -> {
                UUID who = uuid(arg);
                if (who != null) nl.hospimc.command.HospitalCommand.askHandOver(p, who, Claims.playerName(who), () -> refresh(p, s));
                return;
            }
            case "leave" -> {
                if (s.hospital == null || p.getUUID().equals(Claims.ownerOf(s.hospital)) || !Claims.isMember(p, s.hospital)) break;
                ask(p, ModItems.NAME_BADGE, "You sure you want to leave " + Hospital.name(s.hospital) + "?", List.of(
                        t("You lose access to the hospital, its storage and its upgrades.", ChatFormatting.RED),
                        t("You need a new invite to come back, and you start as Arts again.")), "Hand in my badge", true,
                        () -> nl.hospimc.command.HospitalCommand.leave(p));
                return;
            }
            default -> { }
        }
        refresh(p, s);
    }

    /** Turns to another page of the menu that is open; does nothing if none is. */
    static void show(ServerPlayer p, String tab) {
        Session s = SESSIONS.get(p.getUUID());
        if (s == null) return;
        Session n = s.withTab(tab);
        SESSIONS.put(p.getUUID(), n);
        send(p, n);
    }

    /** Sends the page again, if the player is still on it. */
    private static void refresh(ServerPlayer p, Session s) {
        if (SESSIONS.get(p.getUUID()) == s) send(p, s);
    }

    /** After a "Yes": runs todo if the player is still at the Reception Desk, then refreshes the page. */
    private static void atDeskAgain(ServerPlayer p, Session s, java.util.function.Consumer<DeskBlockEntity> todo) {
        DeskBlockEntity desk = atReceptionDesk(p, s);
        if (desk == null) p.sendOverlayMessage(t("🏥 Go to your Reception Desk to do that.", ChatFormatting.RED));
        else todo.accept(desk);
        refresh(p, s);
    }

    private static int number(String s) {
        try { return Integer.parseInt(s); } catch (NumberFormatException e) { return -1; }
    }

    static UUID uuid(String s) {
        try { return UUID.fromString(s); } catch (IllegalArgumentException e) { return null; }
    }

    private static ServerPlayer player(ServerPlayer p, String id) {
        UUID u = uuid(id);
        return u == null ? null : p.level().getServer().getPlayerList().getPlayer(u);
    }

    private static boolean near(ServerPlayer p, BlockPos pos, Block block) {
        return pos != null && p.level().getBlockState(pos).is(block)
                && p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64;
    }

    private static boolean atStudyDesk(ServerPlayer p, Session s) {
        return s.source == Source.STUDY_DESK && near(p, s.pos, ModBlocks.STUDY_DESK);
    }

    private static DeskBlockEntity atReceptionDesk(ServerPlayer p, Session s) {
        if (s.source != Source.RECEPTION_DESK || s.hospital == null || !near(p, s.pos, ModBlocks.RECEPTION_DESK) || !Claims.isMember(p, s.hospital)) return null;
        return p.level().getBlockEntity(s.pos) instanceof DeskBlockEntity d ? d : null;
    }

    private static Room roomById(String id) {
        for (Room r : Room.values()) if (r.name().equalsIgnoreCase(id)) return r;
        return null;
    }

    // ───────────────────────────── shared bits ─────────────────────────────

    private static List<PanelData.Tab> tabs(Session s) {
        if (medbroTab(s.tab)) return List.of(
                new PanelData.Tab("tab:tree", Component.literal("🌳 Class tree"), s.tab.equals("tree")),
                new PanelData.Tab("tab:perks", Component.literal("🩺 Sub-specialty"), !s.tab.equals("tree")));
        List<PanelData.Tab> tabs = new ArrayList<>(List.of(
                new PanelData.Tab("tab:hospital", Component.literal("🏥 Hospital"), s.tab.equals("hospital") || s.tab.equals("guards")),
                new PanelData.Tab("tab:members", Component.literal("👥 Members"), s.tab.startsWith("member") || s.tab.equals("invites")),
                new PanelData.Tab("tab:kas", Component.literal("💶 Kas"), s.tab.equals("kas")),
                new PanelData.Tab("tab:settings", Component.literal("⚙ Settings"), s.tab.equals("settings") || s.tab.equals("receptionist"))));
        if (s.hospital != null && Spreekuur.enabled(s.hospital)) tabs.add(3, new PanelData.Tab("tab:spreekuur", Component.literal("🤒 Spreekuur"), s.tab.equals("spreekuur") || s.tab.startsWith(PATIENT)));
        return tabs;
    }

    private static Component title() {
        return Component.literal("Het Dossier");
    }

    private static Component hospitalTitle(UUID owner) {
        return Component.literal(owner == null ? "🏥 Hospital" : "🏥 " + Hospital.name(owner));
    }

    static net.minecraft.network.chat.MutableComponent t(String s) { return Component.literal(s); }

    static net.minecraft.network.chat.MutableComponent t(String s, ChatFormatting c) { return Component.literal(s).withStyle(c); }

    static ItemStack stack(Item item) { return new ItemStack(item); }

    // ───────────────────────────── class tree ─────────────────────────────

    /**
     * Lays the ranks out as a top-down tree, built from Rank.values() and next() so new ranks show up by themselves:
     * one row per tier, and within a tier each rank sits under the rank it comes from. A rank that splits up sits above
     * the middle of the ranks it leads to, so the lines of two classes never run into each other (ASO above the
     * specialists, HAIO straight above Huisarts).
     */
    private static Map<Rank, int[]> treeLayout() {
        Map<Rank, int[]> pos = new HashMap<>();
        int maxTier = 0;
        for (Rank r : Rank.values()) maxTier = Math.max(maxTier, r.tier);
        int width = 1;
        for (int t = 0; t <= maxTier; t++) {
            int n = 0;
            for (Rank r : Rank.values()) if (r.tier == t) n++;
            width = Math.max(width, n);
        }
        for (int t = 0; t <= maxTier; t++) {
            List<Rank> row = new ArrayList<>();
            for (Rank r : Rank.values()) if (r.tier == t) row.add(r);
            Map<Rank, Integer> want = new HashMap<>();
            for (Rank r : row) {
                int w = width / 2;
                for (Rank from : Rank.values())
                    if (from.tier < t && from.next().contains(r) && pos.containsKey(from)) { w = pos.get(from)[0]; break; }
                want.put(r, w);
            }
            row.sort((x, y) -> want.get(x) != want.get(y).intValue() ? Integer.compare(want.get(x), want.get(y)) : Integer.compare(x.ordinal(), y.ordinal()));
            int start = row.size() == 1 ? want.get(row.get(0)) : Math.max(0, (width - row.size()) / 2);
            for (int i = 0; i < row.size(); i++) pos.put(row.get(i), new int[]{start + i, t});
        }
        // Bottom-up: move the ranks of every narrower row above what they lead to; ranks that lead nowhere lower take what is left.
        for (int t = maxTier - 1; t >= 0; t--) {
            Map<Rank, Double> want = new HashMap<>();
            List<Rank> row = new ArrayList<>();
            for (Rank r : Rank.values()) {
                if (r.tier != t) continue;
                row.add(r);
                r.next().stream().filter(n -> n.tier > r.tier).mapToInt(n -> pos.get(n)[0]).average().ifPresent(w -> want.put(r, w));
            }
            if (row.size() == width) continue;
            row.sort(java.util.Comparator.comparing((Rank r) -> !want.containsKey(r)));
            java.util.Set<Integer> taken = new java.util.HashSet<>();
            for (Rank r : row) {
                double w = want.getOrDefault(r, width / 2.0 - 0.5);
                int best = -1;
                for (int c = 0; c < width; c++)
                    if (!taken.contains(c) && (best < 0 || Math.abs(c - w) < Math.abs(best - w))) best = c;
                taken.add(best);
                pos.get(r)[0] = best;
            }
        }
        return pos;
    }

    private static String shortName(Rank r) {
        if (r.isProfessor()) return r.fullName();
        return switch (r) {
            case ASPIRANT -> "Aspirant";
            case STUDENT -> "Student";
            case SPECIALIST_INTERNE, SPECIALIST_HEELKUNDE, SPECIALIST_ANESTHESIE, SPECIALIST_RADIOLOGIE -> SubSpecialty.shortName(r);
            default -> r.displayName;
        };
    }

    static Item rankIcon(Rank r) {
        if (r.isProfessor()) return ModItems.DE_BORON;
        return switch (r) {
            case ASPIRANT -> ModItems.EXAM_PENCIL;
            case STUDENT -> ModItems.REFLEX_HAMMER;
            case STAGIAIR -> ModItems.STETHOSCOPE;
            case CO_ASSISTENT -> ModItems.WHITE_COAT;
            case ASO -> ModItems.SUTURE_NEEDLE;
            case HAIO -> ModItems.BLOOD_PRESSURE_CUFF;
            case ANIOS -> ModItems.PAGER;
            case SPECIALIST_INTERNE -> ModItems.DEFIBRILLATOR;
            case SPECIALIST_HEELKUNDE -> ModItems.SCALPEL;
            case SPECIALIST_ANESTHESIE -> ModItems.OXYGEN_TANK;
            case SPECIALIST_RADIOLOGIE -> ModItems.MRI_MAGNET;
            case HUISARTS -> ModItems.DOCTORS_BAG;
            default -> {
                List<Item> inst = Career.instrumentsFor(r.branch());
                yield inst.isEmpty() ? Items.BOOK : inst.get(inst.size() - 1);
            }
        };
    }

    /** True if the current rank can be reached from r (so r is most likely behind the player). */
    private static boolean passed(Rank cur, Rank r) {
        if (r.tier >= cur.tier || r == Rank.ANIOS) return false;
        List<Rank> todo = new ArrayList<>(r.next());
        while (!todo.isEmpty()) {
            Rank n = todo.remove(todo.size() - 1);
            if (n == cur) return true;
            if (n.tier < cur.tier) todo.addAll(n.next());
        }
        return false;
    }

    private static PanelData treePage(ServerPlayer p, Session s) {
        CareerData d = Career.get(p);
        Rank cur = d.rank();
        boolean desk = atStudyDesk(p, s);
        Map<Rank, int[]> layout = treeLayout();
        List<Rank> order = List.of(Rank.values());
        List<PanelData.Tile> tiles = new ArrayList<>();
        List<Rank> switchable = Career.switchTargets(cur);
        int cols = 1;
        for (int[] xy : layout.values()) cols = Math.max(cols, xy[0] + 1);
        for (Rank r : order) {
            int[] pos = layout.get(r);
            List<Component> tip = new ArrayList<>();
            tip.add(t(r.fullName(), r.color));
            tip.add(t("Tier " + r.tier + (r.xpRequired > 0 ? " · needs " + r.xpRequired + " XP" : ""), ChatFormatting.GRAY));
            Item key = r.keyItem();
            if (key != null) tip.add(t((r.consumesKey() ? "Uses 1× " : "Own a ") + stack(key).getHoverName().getString(), ChatFormatting.GRAY));
            StringBuilder inst = new StringBuilder();
            for (Item it : Career.instrumentsFor(r)) inst.append(inst.isEmpty() ? "" : ", ").append(stack(it).getHoverName().getString());
            if (!inst.isEmpty()) tip.add(t("Instruments: " + inst, ChatFormatting.DARK_AQUA));
            for (String perk : Career.perksOf(r)) tip.add(t("⭐ " + perk, ChatFormatting.YELLOW));
            if (!r.next().isEmpty()) {
                StringBuilder nx = new StringBuilder();
                for (Rank n : r.next()) nx.append(nx.isEmpty() ? "" : ", ").append(n.fullName());
                tip.add(t("Leads to: " + nx, ChatFormatting.DARK_AQUA));
            }
            if (r.subSpecialtySlots() > 0) tip.add(t("1 sub-specialty" + (r.subSpecialtySlots() > 1 ? " + 1 Fellowship" : "") + (r.subSpecialtySlots() > 2 ? " + 1 Leerstoel" : "") + " (🩺 tab)", ChatFormatting.LIGHT_PURPLE));
            tip.add(Component.empty());

            Component status;
            int color;
            boolean hl = false, dim = false;
            String action = "";
            if (r == cur) {
                status = t("★ You are here");
                color = GOLD;
                hl = true;
                tip.add(t("You are here. Hi, " + p.getPlainTextName() + "!", ChatFormatting.GOLD));
            } else if (passed(cur, r)) {
                status = t("✔ Passed");
                color = GREEN;
                tip.add(t("✔ Been there, survived that.", ChatFormatting.GREEN));
            } else if (cur.next().contains(r)) {
                String why = Career.promotionBlocker(p, r);
                if (why == null && desk) {
                    status = t("▶ Take the exam!");
                    color = YELLOW;
                    action = "exam:" + r.id();
                    tip.add(t("▶ Click to take the exam (a boss fight).", ChatFormatting.YELLOW));
                } else {
                    status = t(why == null ? "Ready: go to your desk" : "Next step");
                    color = why == null ? YELLOW : AQUA;
                    tip.add(why == null ? t("Ready! Take the exam at your Study Desk.", ChatFormatting.YELLOW) : t("✖ " + why, ChatFormatting.RED));
                }
            } else if (switchable.contains(r)) {
                String why = Career.switchBlocker(p, r);
                status = t("🔄 Switch");
                color = why == null ? YELLOW : GRAY;
                tip.add(t("Retrain without an exam: " + Career.switchCostText(r) + ".", ChatFormatting.GOLD));
                if (why != null) tip.add(t("✖ " + why, ChatFormatting.RED));
                else if (desk) {
                    action = "switch:" + r.id();
                    tip.add(t("▶ Click to switch", ChatFormatting.YELLOW));
                } else tip.add(t("Switch at your Study Desk.", ChatFormatting.YELLOW));
            } else {
                status = t("✖ Locked");
                color = RED;
                dim = true;
            }
            Component desc = t("Tier " + r.tier + (r.xpRequired > 0 ? " · " + r.xpRequired + " XP" : ""));
            tiles.add(new PanelData.Tile(pos[0], pos[1], stack(rankIcon(r)), t(shortName(r)), desc, status, color, hl, dim, action, tip));
        }
        // Your own path goes last, so it is drawn on top of the other lines.
        List<PanelData.Link> links = new ArrayList<>(), path = new ArrayList<>();
        for (Rank r : order) {
            for (Rank n : r.next()) {
                if (n.tier <= r.tier) continue; // ANIOS → ASO/HAIO is in the tooltip
                boolean done = (passed(cur, r) || r == cur) && (passed(cur, n) || n == cur);
                (done ? path : links).add(new PanelData.Link(r.ordinal(), n.ordinal(), done ? GREEN : 0xFF8A7A66));
            }
        }
        links.addAll(path);
        List<PanelData.Button> buttons = new ArrayList<>();
        List<Component> phdTip = new ArrayList<>();
        for (String l : nl.hospimc.career.Phd.statusLines(p)) phdTip.add(t(l));
        boolean phdClick = desk && !nl.hospimc.career.Phd.isDoctor(p) && nl.hospimc.career.Phd.mayEnroll(cur);
        if (!desk) phdTip.add(t("Work on your PhD at your Study Desk.", ChatFormatting.YELLOW));
        buttons.add(new PanelData.Button("phd", t(nl.hospimc.career.Phd.isDoctor(p) ? "🎓 Dr. ✔" : "🎓 PhD"), phdClick, phdTip));
        if (desk) buttons.add(new PanelData.Button("!study", t("📚 Study"), true,
                List.of(t("Put XP items on the desk to study them."), t("Also: exams and class switches.", ChatFormatting.GRAY))));
        List<SubSpecialty> subs = SubSpecialty.active(p);
        StringBuilder subText = new StringBuilder();
        for (SubSpecialty sub : subs) subText.append(subText.isEmpty() ? "" : ", ").append(sub.displayName);
        Component hint = t("Class: ").append(t(cur.fullName(), cur.color))
                .append(t("  ·  XP " + d.xp() + "  ·  " + d.kills() + " kills, " + d.deaths() + " deaths"))
                .append(subs.isEmpty() ? Component.empty() : t("  ·  " + subText, ChatFormatting.LIGHT_PURPLE));
        Component footer = desk ? t("Study Desk: click a yellow class to take its exam. Scroll for the endgame.")
                : t("Just looking? Exams, switches and the PhD happen at your Study Desk.");
        if (AdminMenu.allowed(p)) buttons.add(AdminMenu.button());
        return new PanelData("tree", title(), hint, footer, cols, 40, tabs(s), tiles, links, buttons, false);
    }

    // ───────────────────────────── sub-specialties ─────────────────────────────

    /** What the pick in this place (0, 1, 2) is called; the first has no name of its own. */
    private static String slotName(int place, String first) { return place <= 0 ? first : place == 1 ? "Fellowship" : "Leerstoel"; }

    private static PanelData perksPage(ServerPlayer p, Session s) {
        Rank cur = Career.rank(p);
        Rank branch = cur.branch();
        int slots = cur.subSpecialtySlots();
        boolean desk = atStudyDesk(p, s);
        String price = nl.hospimc.career.Wallet.format(SubSpecialty.SWITCH_PRICE);
        SubSpecialty old = swapping(s); // set while picking a replacement for this one
        if (old != null && (!desk || SubSpecialty.swapBlocker(p, old) != null)) old = null;
        List<PanelData.Tile> tiles = new ArrayList<>();
        boolean anyPickable = false;
        for (int col = 0; col < SubSpecialty.CLASSES.size(); col++) {
            Rank r = SubSpecialty.CLASSES.get(col);
            List<SubSpecialty> chosen = SubSpecialty.chosen(p, r);
            boolean mine = r == branch && slots > 0;
            Component hStatus;
            int hColor;
            if (mine) {
                hStatus = t(chosen.size() + "/" + slots + " claimed");
                hColor = chosen.size() >= slots ? GREEN : YELLOW;
            } else if (!chosen.isEmpty()) {
                hStatus = t("✔ " + chosen.size() + " (asleep)");
                hColor = GREEN;
            } else {
                hStatus = t(cur.tier < 5 ? "Not yet" : "Other class");
                hColor = GRAY;
            }
            List<Component> hTip = new ArrayList<>();
            hTip.add(t(r.displayName, r.color));
            hTip.add(t(mine ? "This is your class: 1 sub-specialty" + (slots > 2 ? ", 1 Fellowship and 1 Leerstoel." : slots > 1 ? " and 1 Fellowship." : ".") : "Become a " + SubSpecialty.shortName(r) + " to choose from this list.", ChatFormatting.GRAY));
            hTip.add(t("From " + (r == Rank.HUISARTS ? "Praktijkhouder" : "Staflid") + " you can start a Fellowship: a second one.", ChatFormatting.DARK_AQUA));
            hTip.add(t("A Professor gets a Leerstoel: a third one.", ChatFormatting.DARK_AQUA));
            tiles.add(new PanelData.Tile(col, 0, stack(rankIcon(r)), t(SubSpecialty.shortName(r)),
                    t("Your slots grow with your rank.", ChatFormatting.GRAY), hStatus, hColor, mine, !mine, "", hTip));
            List<SubSpecialty> list = SubSpecialty.of(r);
            for (int i = 0; i < list.size(); i++) {
                SubSpecialty sub = list.get(i);
                List<Component> tip = new ArrayList<>();
                tip.add(t(sub.displayName, ChatFormatting.LIGHT_PURPLE));
                tip.add(t("\"" + sub.motto + "\"", ChatFormatting.ITALIC));
                tip.add(t(sub.effect, ChatFormatting.GRAY));
                tip.add(Component.empty());
                Component status;
                int color;
                boolean hl = false, dim = false;
                String action = "";
                String why = old != null ? SubSpecialty.swapBlocker(p, old, sub) : SubSpecialty.blocker(p, sub);
                if (chosen.contains(sub)) {
                    boolean on = SubSpecialty.has(p, sub);
                    status = t(sub == old ? "🔄 Switching…" : "✔ " + slotName(chosen.indexOf(sub), "Claimed") + (on ? "" : " (asleep)"));
                    color = sub == old ? YELLOW : GREEN;
                    hl = on;
                    tip.add(t(on ? "Active." : "Works again when you are a " + SubSpecialty.shortName(r) + ".", ChatFormatting.GREEN));
                    if (on && old == null) {
                        String no = SubSpecialty.swapBlocker(p, sub);
                        if (!desk) tip.add(t("Switch it for another one at your Study Desk (" + price + ").", ChatFormatting.GRAY));
                        else if (no != null) tip.add(t("✖ Switching costs " + price + ". " + no, ChatFormatting.RED));
                        else {
                            action = "swap:" + sub.id();
                            tip.add(t("▶ Click to switch it for another one (" + price + ").", ChatFormatting.YELLOW));
                        }
                    }
                } else if (why == null) {
                    status = t(old != null ? "Switch to this?" : chosen.isEmpty() ? "Unclaimed" : slotName(chosen.size(), "") + "?");
                    color = WHITE;
                    if (desk) {
                        action = "pick:" + sub.id();
                        anyPickable = true;
                        tip.add(t(old != null ? "▶ Click to select, then Confirm. Replaces " + old.displayName + "." : chosen.isEmpty() ? "▶ Click to select, then Confirm. Switching later costs " + price + "." : chosen.size() == 1 ? "▶ Click to start a Fellowship, then Confirm. More work, same pay!" : "▶ Click to take the Leerstoel, then Confirm. It's a chair, but on paper.", ChatFormatting.YELLOW));
                    } else tip.add(t("Claim it at your Study Desk.", ChatFormatting.YELLOW));
                } else {
                    status = t("✖ Locked");
                    color = RED;
                    dim = true;
                    tip.add(t("✖ " + why, ChatFormatting.RED));
                }
                tiles.add(new PanelData.Tile(col, i + 1, stack(sub.icon()), t(sub.displayName), t(sub.effect), status, color, hl, dim, action, tip));
            }
        }
        List<PanelData.Button> buttons = new ArrayList<>();
        List<SubSpecialty> active = SubSpecialty.active(p);
        if (old != null) buttons.add(new PanelData.Button("tab:perks", t("✖ Cancel"), true, List.of(t("Keep " + old.displayName + "."))));
        else if (desk) for (SubSpecialty sub : active) {
            String no = SubSpecialty.swapBlocker(p, sub);
            buttons.add(new PanelData.Button("swap:" + sub.id(), t(active.size() == 1 ? "🔄 Switch" : (slots > 2 ? "🔄 " : "🔄 Switch ") + slotName(active.indexOf(sub), "1st")), no == null, List.of(
                    t("Trade " + sub.displayName + " for another one."), t("Costs " + price + ".", ChatFormatting.GOLD),
                    no == null ? t("▶ Click, then pick the new one.", ChatFormatting.YELLOW) : t("✖ " + no, ChatFormatting.RED))));
        }
        if (old == null && AdminMenu.allowed(p)) buttons.add(AdminMenu.button());
        Component hint = old != null ? t("Switching " + old.displayName + " for another one (" + price + "). Nothing is paid until you say yes.")
                : t("Pick 1 sub-specialty for your class. Staflid/Praktijkhouder: a 2nd (Fellowship). Professor: a 3rd (Leerstoel).");
        Component footer = old != null ? t("Click the new sub-specialty, then Confirm Selection.")
                : desk && !anyPickable && !active.isEmpty() ? t("Changed your mind? Switching costs " + price + ".")
                : desk ? t("Click a sub-specialty to select it, then Confirm Selection.")
                : t("Become a specialist or huisarts, then claim at your Study Desk.");
        return new PanelData("perks", title(), hint, footer, SubSpecialty.CLASSES.size(), 58, tabs(s), tiles, List.of(), buttons, anyPickable);
    }

    // ───────────────────────────── hospital ─────────────────────────────

    private static Item roomIcon(Room r) {
        return switch (r) {
            case PHARMACY -> ModItems.PILL_STRIP;
            case WAITING_ROOM -> ModItems.TICKET_MACHINE;
            case CAFETERIA -> ModItems.COFFEE;
            case LAB -> Items.BREWING_STAND;
            case ICU -> Items.BED.red();
            case OPERATING_ROOM -> ModItems.SCALPEL;
            case EMERGENCY -> Items.BELL;
            case RADIOLOGY -> Items.IRON_BLOCK;
            case LECTURE_HALL -> ModItems.LECTURE_PODIUM;
            case HELIPAD -> Items.END_ROD;
            case FACTURATIE -> Items.GOLD_INGOT;
            case PATHOLOGY -> Items.BONE_BLOCK;
            case PAAZ -> ModItems.PAAZ_COUCH;
            case WARD -> ModItems.NURSES_STATION;
        };
    }

    private static PanelData hospitalPage(ServerPlayer p, Session s) {
        UUID owner = s.hospital;
        if (owner == null) {
            PanelData.Tile none = new PanelData.Tile(0, 0, stack(ModItems.RECEPTION_DESK), t("No hospital yet"),
                    t("Open your own praktijk at a Reception Desk, or get invited to one. Any rank can do both."),
                    t("Not founded"), GRAY, false, false, "", List.of(t("Your own: craft a Reception Desk, place it and right-click it."),
                            t("Someone else's: let its owner invite you.", ChatFormatting.GRAY)));
            return new PanelData("hospital", hospitalTitle(null), t("You don't work anywhere yet. Unemployed doctor? Rare."),
                    t("Members of a hospital can see its upgrades here."), 1, 50, tabs(s), List.of(none), List.of(), List.of(), false);
        }
        DeskBlockEntity atDesk = atReceptionDesk(p, s);
        DeskBlockEntity deskBe = atDesk != null ? atDesk : DeskBlockEntity.of(p.level().getServer(), owner);
        Container storage = deskBe == null ? null : deskBe.storage;
        boolean desk = atDesk != null;
        // An Arts sees what the hospital can afford, but buying takes a Ziekenhuismanager.
        boolean manages = Claims.manages(owner, p.getUUID()), buy = desk && manages;
        ServerPlayer payer = manages ? p : null;
        String where = manages ? "at your Reception Desk." : "Your Ziekenhuismanager or Hoofdgeneesheer can do this.";
        Hospital.Tier tier = Hospital.tier(owner);
        Hospital.Tier[] tiers = Hospital.Tier.values();
        List<PanelData.Tile> tiles = new ArrayList<>();
        int[] rowOf = new int[tiers.length];
        for (Hospital.Tier tt : tiers) {
            List<Component> tip = new ArrayList<>();
            tip.add(t(tt.prefix, ChatFormatting.LIGHT_PURPLE));
            tip.add(t((tt.euros > 0 ? nl.hospimc.career.Wallet.format(tt.euros) + " · " : "") + "+" + tt.extraRadius + " base radius", ChatFormatting.GRAY));
            tip.add(t(tt.calls + (tt.calls == 1 ? " call at a time" : " calls at the same time, each with its own team"), ChatFormatting.GRAY));
            tip.add(t(tt.dailyCalls + " new calls on the Spoedbord every day, plus Code Zwart", ChatFormatting.GRAY));
            if (tt == Hospital.Tier.UZ) tip.add(t("A second Code Zwart call on the Spoedbord every day", ChatFormatting.GRAY));
            if (tt.minRankTier > 0) tip.add(t("Needs a member of rank tier " + tt.minRankTier + (tt == Hospital.Tier.UZ ? " (Professor)" : " (Diensthoofd / Kringvoorzitter)"),
                    Hospital.topMemberTier(owner, p) >= tt.minRankTier ? ChatFormatting.GREEN : ChatFormatting.RED));
            for (Room rr : Room.values()) {
                int need = tt.roomLevelNeeded(rr.minTier);
                if (!rr.optional() && need > 0 && tt.ordinal() > tier.ordinal()) tip.add(t("Needs " + rr.displayName + " level " + Rooms.roman(need), Rooms.level(owner, rr) >= need ? ChatFormatting.GREEN : ChatFormatting.RED));
            }
            if (tt.ordinal() > 0) tip.add(t("Cost: " + tt.costText(), ChatFormatting.GRAY));
            tip.add(Component.empty());
            Component status;
            int color;
            boolean hl = false, dim = false;
            String action = "";
            if (tt == tier) {
                status = t("★ Current");
                color = GOLD;
                hl = true;
            } else if (tt.ordinal() < tier.ordinal()) {
                status = t("✔ Done");
                color = GREEN;
            } else if (tt == tier.next()) {
                String why = storage == null ? "The Reception Desk isn't loaded." : Hospital.upgradeBlocker(payer, owner, storage);
                if (why == null && buy) {
                    status = t("▶ Upgrade");
                    color = YELLOW;
                    action = "tier";
                    tip.add(t("▶ Click to upgrade", ChatFormatting.YELLOW));
                } else {
                    status = t(why == null ? "Ready" : "Next");
                    color = why == null ? YELLOW : AQUA;
                    tip.add(why == null ? t(manages ? "Ready! Upgrade " + where : "Ready! " + where, ChatFormatting.YELLOW) : t("✖ " + why, ChatFormatting.RED));
                }
            } else {
                status = t("✖ Locked");
                color = RED;
                dim = true;
            }
            tiles.add(new PanelData.Tile(tt.ordinal(), 0, stack(tt.ordinal() == 0 ? ModItems.RECEPTION_DESK : Items.NETHER_STAR),
                    t("⬆ " + tt.prefix), Component.empty(), status, color, hl, dim, action, tip));
            rowOf[tt.ordinal()] = 1;
        }
        for (Room r : Room.values()) {
            boolean built = Rooms.has(owner, r), active = Rooms.active(owner, r);
            int lvl = Rooms.level(owner, r);
            boolean maxed = lvl >= Rooms.MAX_LEVEL;
            String why = (built && !active) || maxed || storage == null ? null : Rooms.blocker(payer, owner, r, storage);
            List<Component> tip = new ArrayList<>();
            tip.add(t(r.displayName + (lvl > 0 ? " · level " + Rooms.roman(lvl) : ""), ChatFormatting.AQUA));
            for (int l = 1; l <= Rooms.MAX_LEVEL; l++)
                tip.add(t((l <= lvl ? "✔ " : "○ ") + Rooms.roman(l) + ": " + r.perk(l), l <= lvl ? ChatFormatting.GREEN : ChatFormatting.GRAY));
            if (r.parent != null && lvl == 0) tip.add(t("Requires: " + r.parent.displayName, Rooms.has(owner, r.parent) ? ChatFormatting.GREEN : ChatFormatting.RED));
            if (!maxed) {
                int need = r.tierFor(lvl + 1);
                tip.add(t((lvl == 0 ? "Hospital tier: " : "Level " + Rooms.roman(lvl + 1) + " needs: ") + tiers[need].prefix, tier.ordinal() >= need ? ChatFormatting.GREEN : ChatFormatting.RED));
                if (lvl + 1 == Rooms.MAX_LEVEL) tip.add(t("Level III needs a huisarts or specialist in the hospital", Hospital.topMemberTier(owner, p) >= Rooms.LEVEL3_RANK_TIER ? ChatFormatting.GREEN : ChatFormatting.RED));
                tip.add(t((lvl == 0 ? "Cost: " : "Level " + Rooms.roman(lvl + 1) + " cost: ") + r.costText(lvl + 1), ChatFormatting.GRAY));
            }
            StringBuilder needs = new StringBuilder("It needs nearby: ");
            for (int i = 0; i < r.needs().size(); i++) needs.append(i > 0 ? ", " : "").append(r.needs().get(i).count()).append("× ").append(r.needs().get(i).label());
            tip.add(t(needs.toString(), ChatFormatting.DARK_AQUA));
            tip.add(Component.empty());
            Component status;
            int color;
            boolean hl = false, dim = false;
            String action = "";
            if (active && maxed) {
                status = t("★ Level III");
                color = GOLD;
                hl = true;
            } else if (active) {
                hl = true;
                if (why == null && storage != null) {
                    status = t(buy ? "▶ Level " + Rooms.roman(lvl + 1) : "✔ " + Rooms.roman(lvl) + " · can expand");
                    color = YELLOW;
                    if (buy) action = "room:" + r.name();
                    tip.add(buy ? t("▶ Click to expand to level " + Rooms.roman(lvl + 1) + " (euros from the kas first, then your wallet; items from the desk storage)", ChatFormatting.YELLOW)
                            : t(manages ? "Expand it " + where : where, ChatFormatting.YELLOW));
                } else {
                    status = t("✔ Level " + Rooms.roman(lvl));
                    color = GREEN;
                    tip.add(t("Next level: " + (why == null ? "the Reception Desk isn't loaded." : why), ChatFormatting.RED));
                }
            } else if (built) {
                status = t("○ " + Rooms.roman(lvl) + " · not placed");
                color = GOLD;
                tip.add(t("Bought, but its room block isn't placed and working yet.", ChatFormatting.GOLD));
                if (desk) {
                    action = "room:" + r.name();
                    tip.add(t("▶ Click for a new room block if you lost it.", ChatFormatting.YELLOW));
                }
            } else if (why == null && storage != null) {
                status = t(buy ? "▶ Buy" : "Affordable");
                color = YELLOW;
                if (buy) action = "room:" + r.name();
                tip.add(buy ? t("▶ Click to buy (euros from the kas first, then your wallet; items from the desk storage)", ChatFormatting.YELLOW) : t(manages ? "Buy it " + where : where, ChatFormatting.YELLOW));
            } else {
                status = t("✖ Locked");
                color = RED;
                dim = tier.ordinal() < r.minTier || (r.parent != null && !Rooms.has(owner, r.parent));
                tip.add(t("✖ " + (why == null ? "The Reception Desk isn't loaded." : why), ChatFormatting.RED));
            }
            tiles.add(new PanelData.Tile(r.minTier, rowOf[r.minTier]++, stack(roomIcon(r)), t(r.displayName + (lvl > 0 ? " " + Rooms.roman(lvl) : "")),
                    t(r.perk(Math.max(1, lvl))), status, color, hl, dim, action, tip));
        }
        if (Annexes.max() > 0) {
            int uz = Hospital.Tier.UZ.ordinal();
            tiles.add(annexTile(p, owner, storage, buy, manages ? "Buy it " + where : where, uz, rowOf[uz]++));
        }
        List<PanelData.Button> buttons = new ArrayList<>();
        buttons.add(new PanelData.Button("!storage", t("📦 Storage"), desk, List.of(t("The shared desk storage. Upgrades are paid from it."),
                t("Only hospital-upgrade items fit. The rest goes in an Archiefkast.", ChatFormatting.GRAY),
                desk ? t("▶ Open", ChatFormatting.YELLOW) : t("Open it at the Reception Desk.", ChatFormatting.RED))));
        buttons.add(new PanelData.Button("!border", t("📏 Border"), true, List.of(t("Shows the base border with particles for 30 seconds."))));
        buttons.add(new PanelData.Button("tab:guards", t("🔦 Guards"), true, List.of(t("Bewakingsagenten who fight monsters and intruders inside your border."),
                t("▶ Open", ChatFormatting.YELLOW))));
        String renWhy = Hospital.renameBlocker(p, owner);
        buttons.add(new PanelData.Button("!rename", t("✏ Rename"), desk && renWhy == null,
                List.of(t("Costs " + nl.hospimc.career.Wallet.format(Hospital.RENAME_COST) + " from your wallet."), renWhy != null ? t("✖ " + renWhy, ChatFormatting.RED)
                        : desk ? t("▶ Click to rename", ChatFormatting.YELLOW) : t("Rename at the Reception Desk.", ChatFormatting.YELLOW))));
        Component hint = t("🏥 " + Hospital.name(owner), ChatFormatting.AQUA)
                .append(t("  ·  base " + Claims.sizeText(owner)));
        Component footer = !manages ? t("Arts can't buy upgrades. Ask a manager.")
                : desk ? t("Euros: kas " + nl.hospimc.career.Wallet.format(Kas.balance(owner)) + ", then your wallet " + nl.hospimc.career.Wallet.format(nl.hospimc.career.Wallet.balance(p)) + ". Items: desk storage.")
                : t("Just looking? Buy upgrades at your Reception Desk.");
        return new PanelData("hospital", hospitalTitle(owner), hint, footer, tiers.length, 50, tabs(s), tiles, List.of(), buttons, false);
    }

    /** The building permits of a UZ, below the last tier. */
    private static PanelData.Tile annexTile(ServerPlayer p, UUID owner, Container storage, boolean buy, String where, int col, int row) {
        int bought = Annexes.bought(owner), placed = Annexes.posts(owner).size();
        boolean unlocked = Hospital.tier(owner) == Hospital.Tier.UZ, missing = Annexes.missing(p, owner, storage), full = bought >= Annexes.max();
        String why = Annexes.buyBlocker(Claims.manages(owner, p.getUUID()) ? p : null, owner);
        List<Component> tip = new ArrayList<>(List.of(t("Bouwvergunning", ChatFormatting.AQUA),
                t("A block for a UZ that is out of space.", ChatFormatting.GRAY),
                t("The " + Annexes.size() + " blocks around it join your hospital.", ChatFormatting.GRAY),
                t("That area must border your hospital or another annex.", ChatFormatting.GRAY),
                t("Bought " + bought + "/" + Annexes.max() + ", placed " + placed, ChatFormatting.DARK_AQUA)));
        if (!full) tip.add(t("Cost: " + nl.hospimc.career.Wallet.format(Annexes.price(bought)), ChatFormatting.GRAY));
        tip.add(Component.empty());
        Component status;
        int color;
        String action = "";
        if (missing && buy) {
            status = t("○ " + (bought - placed) + " not placed");
            color = GOLD;
            action = "annex";
            tip.add(t("▶ Click for a new block if you lost it.", ChatFormatting.YELLOW));
        } else if (full) {
            status = t("★ " + bought + "/" + Annexes.max());
            color = GOLD;
        } else if (why == null) {
            status = t(buy ? "▶ Buy" : "Affordable");
            color = YELLOW;
            if (buy) action = "annex";
            tip.add(t(buy ? "▶ Click to buy (euros from the kas first, then your wallet)" : where, ChatFormatting.YELLOW));
        } else {
            status = t(unlocked && bought > 0 ? "✔ " + bought + "/" + Annexes.max() : "✖ Locked");
            color = unlocked && bought > 0 ? GREEN : RED;
            tip.add(t("✖ " + why, ChatFormatting.RED));
        }
        return new PanelData.Tile(col, row, stack(ModItems.BOUWVERGUNNING), t("Bouwvergunning"), t("An annex of " + Annexes.size() + " blocks"),
                status, color, bought > 0, !unlocked, action, tip);
    }

    // ───────────────────────────── members ─────────────────────────────

    private static PanelData membersPage(ServerPlayer p, Session s) {
        UUID owner = s.hospital;
        if (owner == null) {
            PanelData.Tile none = new PanelData.Tile(0, 0, stack(ModItems.RECEPTION_DESK), t("No colleagues"),
                    t("You don't work in a hospital yet, so nobody steals your coffee either."), t("Alone"), GRAY, false, false, "", List.of());
            return new PanelData("members", hospitalTitle(null), t("No hospital, no colleagues."), t("Get invited by an owner, or open your own praktijk at a Reception Desk. Any rank can."),
                    1, 50, tabs(s), List.of(none), List.of(), List.of(), false);
        }
        net.minecraft.server.MinecraftServer server = p.level().getServer();
        List<UUID> all = Claims.everyone(owner);
        List<PanelData.Tile> tiles = new ArrayList<>();
        int cols = Math.min(3, Math.max(1, all.size()));
        int online = 0;
        Role mine = Claims.role(owner, p.getUUID());
        boolean manages = mine != null && mine.manages();
        for (int i = 0; i < all.size(); i++) {
            UUID id = all.get(i);
            String name = Claims.playerName(id);
            Role role = Claims.role(owner, id);
            ServerPlayer m = server.getPlayerList().getPlayer(id);
            if (m != null) { Claims.rememberRank(m); online++; }
            Rank rank = rankOf(m, name);
            List<Component> tip = new ArrayList<>();
            tip.add(t(name, ChatFormatting.AQUA));
            tip.add(t("Role: " + role.displayName, ChatFormatting.GOLD));
            for (String line : role.can) tip.add(t(line, ChatFormatting.GRAY));
            tip.add(t("Rank: " + (rank == null ? "unknown (not seen online yet)" : rank.displayName + " · tier " + rank.tier), ChatFormatting.GRAY));
            String desc = rank == null ? "rank unknown" : rank.displayName;
            boolean onCall = m != null && nl.hospimc.world.Calls.onCall(m);
            if (m != null) {
                List<SubSpecialty> subs = SubSpecialty.active(m);
                if (!subs.isEmpty()) {
                    String sub = String.join(", ", subs.stream().map(x -> x.displayName).toList());
                    tip.add(t("Sub-specialty: " + sub, ChatFormatting.LIGHT_PURPLE));
                    desc += " · " + sub;
                }
                if (onCall) tip.add(t("🚑 Out on a call", ChatFormatting.RED));
                if (nl.hospimc.world.OnCall.isOnCall(m)) tip.add(t("📟 Has wachtdienst tonight", ChatFormatting.YELLOW));
            }
            Component status = m == null ? t("○ Offline") : onCall ? t("🚑 On a call") : t("● Online");
            int color = m == null ? GRAY : onCall ? RED : GREEN;
            String action = "";
            if (manages && mine.mayFire(role)) {
                action = "tab:member:" + id;
                tip.add(Component.empty());
                tip.add(t(mine == Role.HOOFDGENEESHEER ? "▶ Click to change their role, fire them or hand over the hospital" : "▶ Click to fire them", ChatFormatting.YELLOW));
            }
            tiles.add(new PanelData.Tile(i % cols, i / cols, stack(roleIcon(role)), t((role == Role.HOOFDGENEESHEER ? "★ " : "") + name), t(role.displayName + " · " + desc),
                    status, color, id.equals(p.getUUID()), m == null, action, tip));
        }
        Component hint = t("👥 " + Hospital.name(owner), ChatFormatting.AQUA)
                .append(t("  ·  " + all.size() + " member" + (all.size() == 1 ? "" : "s") + ", " + online + " online"));
        Component footer = t(mine == Role.HOOFDGENEESHEER ? "Click a member to change their role, fire them, or hand the hospital over."
                : manages ? "You are Ziekenhuismanager: invite people, or click an Arts to fire them."
                : "Inviting and firing is for the Ziekenhuismanager and the Hoofdgeneesheer.");
        List<PanelData.Button> buttons = new ArrayList<>();
        if (manages) buttons.add(new PanelData.Button("tab:invites", t("📨 Invite player"), true, List.of(t("Pick an online player to work here."),
                t("Same as /medbro hospital invite <player>.", ChatFormatting.GRAY))));
        if (mine != Role.HOOFDGENEESHEER) buttons.add(new PanelData.Button("leave", t("🚪 Leave hospital"), mine != null, List.of(t("Quit this hospital."))));
        return new PanelData("members", hospitalTitle(owner), hint, footer, cols, 50, tabs(s), tiles, List.of(), buttons, false);
    }

    /** The rank of an online player, or the last one we saw for this name. Null if unknown. */
    public static Rank rankOf(ServerPlayer online, String name) {
        if (online != null) return Career.rank(online);
        String id = Claims.knownRank(name);
        try { return id == null ? null : Rank.valueOf(id); } catch (IllegalArgumentException e) { return null; }
    }

    private static Item roleIcon(Role r) {
        return switch (r) {
            case HOOFDGENEESHEER -> ModItems.RECEPTION_DESK;
            case ZIEKENHUISMANAGER -> Items.WRITABLE_BOOK;
            case ARTS -> ModItems.STETHOSCOPE;
        };
    }

    /** One colleague (tab "member:<id>"): the owner picks their role here; the owner and managers can fire them. */
    private static PanelData memberPage(ServerPlayer p, Session s) {
        UUID owner = s.hospital, who = uuid(s.tab.substring("member:".length()));
        Role mine = Claims.role(owner, p.getUUID()), theirs = Claims.role(owner, who);
        if (mine == null || theirs == null || !mine.mayFire(theirs)) return membersPage(p, s.withTab("members"));
        String name = Claims.playerName(who);
        boolean boss = mine == Role.HOOFDGENEESHEER;
        List<PanelData.Tile> tiles = new ArrayList<>();
        for (Role r : List.of(Role.ARTS, Role.ZIEKENHUISMANAGER)) {
            boolean now = r == theirs;
            List<Component> tip = new ArrayList<>();
            tip.add(t(r.displayName, ChatFormatting.GOLD));
            for (String line : r.can) tip.add(t(line, ChatFormatting.GRAY));
            tip.add(Component.empty());
            tip.add(now ? t("★ " + name + "'s role now", ChatFormatting.GREEN) : boss ? t("▶ Click to make " + name + " " + r.displayName, ChatFormatting.YELLOW)
                    : t("✖ Only the Hoofdgeneesheer (" + Claims.ownerName(owner) + ") can hand out roles.", ChatFormatting.RED));
            tiles.add(new PanelData.Tile(tiles.size(), 0, stack(roleIcon(r)), t(r.displayName), t(r == Role.ARTS ? "Takes calls, uses everything" : "Buys upgrades, invites"),
                    now ? t("★ Current") : boss ? t("▶ Choose") : t("✖ Locked"), now ? GOLD : boss ? YELLOW : RED, now, !now && !boss,
                    now || !boss ? "" : "role:" + r.name() + ":" + who, tip));
        }
        Rank rank = rankOf(p.level().getServer().getPlayerList().getPlayer(who), name);
        List<PanelData.Button> buttons = new ArrayList<>();
        buttons.add(new PanelData.Button("tab:members", t("← Back"), true, List.of()));
        if (boss) buttons.add(new PanelData.Button("handover:" + who, t("🔑 Hand over"), true, List.of(t("Make " + name + " the new Hoofdgeneesheer.", ChatFormatting.GOLD),
                t("You stay on as Ziekenhuismanager.", ChatFormatting.GRAY))));
        buttons.add(new PanelData.Button("kick:" + who, t("👋 Fire"), true, List.of(t("Remove " + name + " from the hospital.", ChatFormatting.RED))));
        return new PanelData("member", hospitalTitle(owner), t("🪪 " + name, ChatFormatting.AQUA).append(t("  ·  " + theirs.displayName + (rank == null ? "" : "  ·  " + rank.displayName))),
                t(boss ? "A role is about running the hospital. It doesn't change their rank or class." : "As Ziekenhuismanager you can fire Artsen."), 2, 50, tabs(s), tiles, List.of(), buttons, false);
    }

    // ───────────────────────────── kas ─────────────────────────────

    private static final int[] PAY_IN = {50, 250, 1000, 5000};

    /** The hospital kas: what is in it, and buttons to pay in. Works from anywhere, like the wallet itself. */
    private static PanelData kasPage(ServerPlayer p, Session s) {
        UUID owner = s.hospital;
        if (owner == null) {
            PanelData.Tile none = new PanelData.Tile(0, 0, stack(ModItems.RECEPTION_DESK), t("No kas"),
                    t("You don't work in a hospital yet. Your money is all yours, enjoy it."), t("Freelance"), GRAY, false, false, "", List.of());
            return new PanelData("kas", hospitalTitle(null), t("No hospital, no kas."), t("Get invited by an owner, or open your own praktijk at a Reception Desk. Any rank can."),
                    1, 50, tabs(s), List.of(none), List.of(), List.of(), false);
        }
        int wallet = nl.hospimc.career.Wallet.balance(p);
        List<PanelData.Tile> tiles = new ArrayList<>();
        for (int i = 0; i <= PAY_IN.length; i++) {
            boolean all = i == PAY_IN.length;
            int euros = all ? wallet : PAY_IN[i];
            String why = Kas.depositBlocker(p, owner, euros);
            tiles.add(new PanelData.Tile(tiles.size() % 3, tiles.size() / 3, stack(all ? Items.GOLD_BLOCK : i < 2 ? Items.GOLD_NUGGET : Items.GOLD_INGOT),
                    t(all ? "Everything" : nl.hospimc.career.Wallet.format(euros)), t(all ? "Your whole wallet: " + nl.hospimc.career.Wallet.format(wallet) : "From your wallet to the kas"),
                    why == null ? t("▶ Pay in") : t("✖ Not enough"), why == null ? YELLOW : GRAY, false, why != null, why == null ? "pay:" + (all ? "all" : euros) : "",
                    List.of(why == null ? t("▶ Click to put " + nl.hospimc.career.Wallet.format(euros) + " in the kas", ChatFormatting.YELLOW) : t("✖ " + why, ChatFormatting.RED),
                            t("Another amount: /medbro hospital pay <euros>", ChatFormatting.GRAY))));
        }
        return new PanelData("kas", hospitalTitle(owner), t("💶 In the kas: " + nl.hospimc.career.Wallet.format(Kas.balance(owner)) + "  ·  your wallet: " + nl.hospimc.career.Wallet.format(wallet)),
                t("Pays for tiers, rooms and guards, before anyone's own wallet. Everyone can pay in, nobody can take it out."), 3, 50, tabs(s), tiles, List.of(), List.of(), false);
    }

    // ───────────────────────────── settings ─────────────────────────────

    /** The house rules: everyone who works here can read them, only the Hoofdgeneesheer changes them. */
    private static PanelData settingsPage(ServerPlayer p, Session s) {
        UUID owner = s.hospital;
        if (owner == null) {
            PanelData.Tile none = new PanelData.Tile(0, 0, stack(ModItems.RECEPTION_DESK), t("No house rules"),
                    t("You don't work in a hospital yet, so you make your own rules. Enjoy it."), t("Freelance"), GRAY, false, false, "", List.of());
            return new PanelData("settings", hospitalTitle(null), t("No hospital, no settings."), t("Get invited by an owner, or open your own praktijk at a Reception Desk. Any rank can."),
                    1, 50, tabs(s), List.of(none), List.of(), List.of(), false);
        }
        String why = HospitalSettings.blocker(p, owner);
        List<PanelData.Tile> tiles = new ArrayList<>();
        switchTile(tiles, owner, why, HospitalSettings.Switch.HIT_COLLEAGUES, Items.IRON_SWORD, "Can colleagues hurt each other?", "● Allowed", "○ Not allowed",
                "Allowed: normal hits and arrows hurt colleagues.", "Weapon abilities and thrown items never do.");
        switchTile(tiles, owner, why, HospitalSettings.Switch.ARCHIVE_MANAGERS, ModItems.ARCHIEFKAST, "Who can open and move it?", "● Managers only", "○ Everyone",
                "Managers only: Artsen can't open or break it.", "The desk storage stays open to everyone.");
        switchTile(tiles, owner, why, HospitalSettings.Switch.CALLS_MANAGERS, ModItems.PAGER, "Who can start a call?", "● Managers only", "○ Everyone",
                "Managers only: Artsen can't start one at the Spoedbord.", "They can always come along.");
        switchTile(tiles, owner, why, HospitalSettings.Switch.INTRUDER_ALERT, Items.BELL, "Message when an outsider walks in", "● On", "○ Off",
                "On: everyone who works here gets a message, at most once a minute per visitor.", "A working Radiology Dept. always warns you, also when this is off.");
        switchTile(tiles, owner, why, HospitalSettings.Switch.RADIOLOGY_GLOW_ONLY, ModBlocks.MRI_SCANNER.asItem(), "What do your rooms do to visitors?", "● Glow only", "○ Slow and weaken",
                "Slow and weaken: Waiting Room II gives visitors", "Slowness, Radiology Dept. III Slowness and Weakness.", "Radiology's glow and warning stay either way.");
        switchTile(tiles, owner, why, HospitalSettings.Switch.VISITING_HOURS, ModItems.PENLAMPJE, "What do your guards do to outsiders?", "● Leave them alone", "○ Send them away",
                "Send them away: a warning, 10 seconds, then the flashlight.", "Leave them alone: only monsters, and outsiders who get violent.");
        if (nl.hospimc.Config.get().spreekuurEnabled) switchTile(tiles, owner, why, HospitalSettings.Switch.NO_SPREEKUUR, ModItems.STETHOSCOPE, "Can colleagues open the doors for patients?", "● Never", "○ When they like",
                "When they like: patients only come after somebody opens the doors.", "Never: no Spreekuur here, and no tab for it.");
        switchTile(tiles, owner, why, HospitalSettings.Switch.QUIET_STAFF, Items.NOTE_BLOCK, "Do your department NPCs make noise?", "● Quiet", "○ Humming",
                "Quiet: department NPCs and the receptionist", "don't make villager noises. They still talk in text.", "Patients, guards and monsters stay as loud as ever.");
        String welcome = HospitalSettings.welcome(owner);
        List<Component> tip = new ArrayList<>(List.of(t("Welcome message", ChatFormatting.AQUA), t("Visitors get this in chat when they walk in.", ChatFormatting.GRAY)));
        if (!welcome.isEmpty()) tip.add(t("“" + welcome + "”", ChatFormatting.WHITE));
        tip.add(Component.empty());
        tip.add(why == null ? t("▶ Click to change the text", ChatFormatting.YELLOW) : t("✖ " + why, ChatFormatting.RED));
        tiles.add(new PanelData.Tile(tiles.size() % 4, tiles.size() / 4, stack(Items.OAK_SIGN), t("Welcome message"),
                t(welcome.isEmpty() ? "Greet your visitors, or don't." : "“" + welcome + "”"), t(welcome.isEmpty() ? "○ None" : "● On"),
                welcome.isEmpty() ? GRAY : GREEN, !welcome.isEmpty(), false, why == null ? "!welcome" : "", tip));
        String name = Receptionist.nameNow(p.level().getServer(), owner);
        Receptionist.Look look = Receptionist.lookNow(p.level().getServer(), owner);
        tiles.add(new PanelData.Tile(tiles.size() % 4, tiles.size() / 4, portrait(look == null ? Receptionist.Look.CLASSIC : look), t("Receptionist"),
                t(name.isEmpty() ? "Who sits at the desk?" : name), t("▶ Name and look"), YELLOW, false, false, why == null ? "tab:receptionist" : "",
                List.of(t("Receptionist", ChatFormatting.AQUA), t("Pick a name and a look for whoever runs the desk.", ChatFormatting.GRAY), Component.empty(),
                        why == null ? t("▶ Click to choose", ChatFormatting.YELLOW) : t("✖ " + why, ChatFormatting.RED))));
        return new PanelData("settings", hospitalTitle(owner), t("⚙ House rules of " + Hospital.name(owner), ChatFormatting.AQUA),
                t(why == null ? "Click a setting to change it. Everyone who works here gets told." : why), 4, 66, tabs(s), tiles, List.of(), List.of(), false);
    }

    /** The receptionist's name and looks, behind their tile in the settings. */
    private static PanelData guardsPage(ServerPlayer p, Session s) {
        UUID owner = s.hospital;
        if (owner == null) return hospitalPage(p, s.withTab("hospital"));
        boolean desk = atReceptionDesk(p, s) != null;
        List<Guards.Guard> guards = Guards.of(owner);
        String hireWhy = Guards.hireBlocker(p, owner), fireWhy = Guards.fireBlocker(p, owner), away = "Go to your Reception Desk for this.";
        List<PanelData.Tile> tiles = new ArrayList<>();
        for (int i = 0; i < Guards.maxSlots(); i++) {
            String price = nl.hospimc.career.Wallet.format(Guards.price(i));
            if (i < guards.size()) {
                Guards.Guard g = guards.get(i);
                boolean on = Guards.working(g);
                String why = fireWhy != null ? fireWhy : desk ? null : away;
                tiles.add(new PanelData.Tile(i, 0, portrait("bewakingsagent"), t(g.name()), t(on ? "Walks around with a flashlight and an opinion." : "Lost a fight. Back tomorrow."),
                        t(on ? "● On duty" : "○ On sick leave"), on ? GREEN : GOLD, on, !on, why == null ? "fireguard:" + g.name() : "",
                        List.of(t(g.title(), ChatFormatting.AQUA), t("Fights monsters and intruders inside your border.", ChatFormatting.GRAY), Component.empty(),
                                why == null ? t("▶ Click to fire them (no refund)", ChatFormatting.YELLOW) : t("✖ " + why, ChatFormatting.RED))));
                continue;
            }
            boolean next = i == guards.size();
            String why = !next ? "Hire number " + i + " first." : hireWhy != null ? hireWhy : desk ? null : away;
            tiles.add(new PanelData.Tile(i, 0, stack(ModItems.PENLAMPJE), t("Guard " + (i + 1)), t(price + ", once. From a " + Guards.tierFor(i).prefix + "."),
                    t(why == null ? "▶ Hire" : next && hireWhy == null ? "Affordable" : "✖ Locked"), why == null || next && hireWhy == null ? YELLOW : RED, false, !next, why == null ? "hireguard" : "",
                    List.of(t("Bewakingsagent", ChatFormatting.AQUA), t("Costs " + price + ": the kas first, then your wallet.", ChatFormatting.GRAY),
                            t("Outsiders get a warning and " + Guards.GRACE_TICKS / 20 + " seconds to leave. Whoever hurts staff gets none.", ChatFormatting.GRAY),
                            t("Players with an open invite are left alone.", ChatFormatting.GRAY), Component.empty(),
                            why == null ? t("▶ Click to hire", ChatFormatting.YELLOW) : t("✖ " + why, ChatFormatting.RED))));
        }
        return new PanelData("guards", hospitalTitle(owner), t("🔦 Security", ChatFormatting.AQUA),
                t("Expecting friends? The owner can turn on Visiting hours in Settings."), 3, 66, tabs(s), tiles, List.of(),
                List.of(new PanelData.Button("tab:hospital", t("◀ Back"), true, List.of())), false);
    }

    private static PanelData receptionistPage(ServerPlayer p, Session s) {
        UUID owner = s.hospital;
        if (owner == null || HospitalSettings.blocker(p, owner) != null) return settingsPage(p, s.withTab("settings"));
        String name = Receptionist.nameNow(p.level().getServer(), owner);
        Receptionist.Look now = Receptionist.lookNow(p.level().getServer(), owner);
        List<PanelData.Tile> tiles = new ArrayList<>();
        tiles.add(new PanelData.Tile(0, 0, stack(Items.NAME_TAG), t("Name"), t(name.isEmpty() ? "Their own" : name), t("▶ Change"), YELLOW, false, false, "!receptionname",
                List.of(t("Name", ChatFormatting.AQUA), t("Up to " + HospitalSettings.NAME_MAX + " characters. Leave it empty and they use their own.", ChatFormatting.GRAY),
                        Component.empty(), t("▶ Click to type a name", ChatFormatting.YELLOW))));
        for (Receptionist.Look l : Receptionist.Look.values()) {
            boolean on = l == now;
            tiles.add(new PanelData.Tile(tiles.size() % 4, tiles.size() / 4, portrait(l), t(l.displayName), t(l.joke), t(on ? "● At the desk" : "○ Available"),
                    on ? GREEN : GRAY, on, false, on ? "" : "receptionlook:" + l.name(),
                    List.of(t(l.displayName, ChatFormatting.AQUA), t(l.joke, ChatFormatting.GRAY), Component.empty(),
                            on ? t("✔ At the desk now", ChatFormatting.GREEN) : t("▶ Click to pick this look", ChatFormatting.YELLOW))));
        }
        return new PanelData("receptionist", hospitalTitle(owner), t("💁 Who runs your desk?", ChatFormatting.AQUA),
                t("Changes right away. They keep the job, whatever you pick."), 4, 66, tabs(s), tiles, List.of(),
                List.of(new PanelData.Button("tab:settings", t("◀ Back"), true, List.of())), false);
    }

    // ───────────────────────────── the Spreekuur ─────────────────────────────

    /** The file of one patient: "patient:" + their id. */
    private static final String PATIENT = "patient:";

    private static UUID patientOf(Session s) { return s.tab.startsWith(PATIENT) && s.hospital != null ? uuid(s.tab.substring(PATIENT.length())) : null; }

    public static void openPatient(ServerPlayer p, UUID hospital, UUID patient) { open(p, Source.POCKET, null, hospital, PATIENT + patient); }

    /** Something changed at the Spreekuur of this hospital: everyone who is looking at it sees it right away. */
    public static void refreshSpreekuur(net.minecraft.server.MinecraftServer server, UUID hospital) {
        for (var e : Map.copyOf(SESSIONS).entrySet()) {
            Session s = e.getValue();
            if (!hospital.equals(s.hospital) || !s.tab.equals("spreekuur") && !s.tab.startsWith(PATIENT)) continue;
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            if (p != null) ServerPlayNetworking.send(p, (s.tab.equals("spreekuur") ? spreekuurPage(p, s) : patientPage(p, s)).asLive());
        }
    }

    private static PanelData spreekuurPage(ServerPlayer p, Session s) {
        UUID owner = s.hospital;
        if (owner == null || !Spreekuur.enabled(owner)) return hospitalPage(p, s.withTab("hospital"));
        boolean open = Spreekuur.isOpen(owner), desk = atReceptionDesk(p, s) != null;
        String why = Spreekuur.openBlocker(p, owner);
        int done = Spreekuur.doneToday(owner), max = Spreekuur.perDay(owner);
        List<PanelData.Tile> tiles = new ArrayList<>();
        tiles.add(new PanelData.Tile(0, 0, stack(ModItems.ENTRANCE_DOOR), t(open ? "Doors open" : "Doors closed"), t(open ? "Patients walk in one by one and sit in your Waiting Room." : "Nobody comes until you open them. Nobody minds, either."),
                t(open ? "● Open" : "○ Closed"), open ? GREEN : GRAY, open, false, "", List.of(t("Spreekuur", ChatFormatting.AQUA),
                t("Right-click a patient to open their file. Ask, listen, test, and pick a diagnosis.", ChatFormatting.GRAY),
                t("It costs nothing to leave this closed.", ChatFormatting.GRAY))));
        tiles.add(new PanelData.Tile(1, 0, stack(ModItems.PATIENT_FILE), t("Today"), t(done >= max ? "All done. New patients come tomorrow." : (max - done) + " more could come today."),
                t(done + " of " + max + " seen"), done >= max ? GREEN : YELLOW, false, false, "", List.of(t("Bigger hospitals get more patients, and stranger ones.", ChatFormatting.GRAY),
                t("Simple €" + PatientCases.Kind.SIMPLE.euros + ", with a test €" + PatientCases.Kind.TEST.euros + ", rare €" + PatientCases.Kind.RARE.euros + ", plus your ereloonsupplement.", ChatFormatting.GRAY))));
        for (Spreekuur.Visit v : Spreekuur.present(owner)) {
            int i = tiles.size();
            tiles.add(new PanelData.Tile(i % 4, i / 4, portrait(v.look), t(v.name), t("\"" + v.problem.complaint() + "\""), t(patience(v.patience()) + (v.inSpoed() ? "  Spoed!" : "")), v.patience() > 2 ? GREEN : v.patience() > 1 ? GOLD : RED,
                    false, false, "", List.of(t("Right-click them to open their file.", ChatFormatting.GRAY))));
        }
        for (Ward.Stay w : Ward.of(owner)) {
            int i = tiles.size();
            tiles.add(new PanelData.Tile(i % 4, i / 4, portrait(w.look()), t(w.name()), t(w.ready() ? "\"" + w.line() + "\"" : "Sleeping it off: " + w.diagnosis() + "."), t(w.ready() ? "🛏 Ready for your round" : "🛏 On the Ward"),
                    w.ready() ? YELLOW : AQUA, w.ready(), false, "", List.of(t(w.ready() ? "Right-click them, or their bed." : "Your round is tomorrow.", ChatFormatting.GRAY), t("No time? They go home by themselves.", ChatFormatting.GRAY))));
        }
        String cant = why != null ? why : desk ? null : "Go to your Reception Desk for this.";
        PanelData.Button button = open ? new PanelData.Button("closedoors", t("Close the doors"), true, List.of(t("Everyone goes home. Whoever wasn't treated can come back today.")))
                : new PanelData.Button("opendoors", t("Open the doors"), cant == null, List.of(cant == null ? t("▶ Let them in", ChatFormatting.YELLOW) : t("✖ " + cant, ChatFormatting.RED)));
        return new PanelData("spreekuur", hospitalTitle(owner), t("🤒 Spreekuur", ChatFormatting.AQUA).append(t("  ·  optional, only when you feel like it")),
                t(cant != null && !open ? cant : open ? "Right-click a patient to start." : "Ready when you are, dokter."), 4, 66, tabs(s), tiles, List.of(), List.of(button), false);
    }

    private static String patience(int left) { return "♥".repeat(left) + "♡".repeat(Math.max(0, Spreekuur.PATIENCE - left)); }

    private static PanelData patientPage(ServerPlayer p, Session s) {
        UUID owner = s.hospital, id = patientOf(s);
        Ward.Stay stay = id == null ? null : Ward.stay(owner, id);
        if (stay != null && Ward.fileBlocker(p, owner, id) == null) return roundPage(p, s, stay);
        String gone = id == null ? "That patient has left." : Spreekuur.fileBlocker(p, owner, id);
        if (gone != null) return new PanelData(s.tab, hospitalTitle(owner), t("🤒 Patient file", ChatFormatting.AQUA), t(gone), 1, 50, tabs(s),
                List.of(new PanelData.Tile(0, 0, stack(ModItems.PATIENT_FILE), t("Nobody here"), t(gone), t("Next, please"), GRAY, false, false, "", List.of())), List.of(), List.of(), false);
        Spreekuur.Visit v = Spreekuur.visit(owner, id);
        List<PanelData.Tile> tiles = new ArrayList<>();
        boolean away = v.testing() != null;
        for (int i = 0; i < PatientCases.QUESTIONS; i++) clue(tiles, i, 0, stack(Items.PAPER), v.problem.questions().get(i), v.asked(i) ? "\"" + v.cause.answers().get(i) + "\"" : null, "Ask", 1, away ? null : "ask:" + i, null);
        String noScope = Career.countItem(p, ModItems.STETHOSCOPE) == 0 ? "Bring a Stethoscope." : null;
        clue(tiles, 3, 0, stack(ModItems.STETHOSCOPE), "Listen", v.listened() ? v.cause.listen() : null, "Listen", 1, away ? null : "listen", noScope);
        int row = 1, x = 0;
        for (Room r : new Room[]{Room.LAB, Room.RADIOLOGY, Room.PAAZ}) {
            if (Rooms.working(owner, r) == 0) continue;
            String result = v.tested(r) ? v.cause.result(r) : v.testing() == r ? "On the way there, or on the way back." : null;
            clue(tiles, x++, row, stack(roomIcon(r)), r.displayName, result, "Send them", Spreekuur.testCost(owner, r), away ? null : "test:" + r.name(), null);
        }
        if (x > 0) row++;
        for (int i = 0; i < v.choices.size(); i++) {
            PatientCases.Cause c = v.choices.get(i);
            boolean out = v.ruledOut(c);
            String why = away ? v.name + " is being examined." : Spreekuur.treatBlocker(p, owner, c);
            tiles.add(new PanelData.Tile(i, row, c.item() != null ? stack(c.item()) : c.operation() ? stack(roomIcon(Room.OPERATING_ROOM)) : stack(Items.WRITABLE_BOOK), t(c.diagnosis()), t(c.treatment()),
                    t(out ? "✖ Ruled out" : why == null ? "▶ This is it" : away ? "✖ Not now" : c.item() != null ? "✖ Bring one" : "✖ No Operating Room"), out || why != null ? RED : GOLD, !out, out, out ? "" : "diagnose:" + i,
                    List.of(t(c.diagnosis(), ChatFormatting.AQUA), t("Treatment: " + c.treatment(), ChatFormatting.GRAY),
                            out ? t("The test says no.", ChatFormatting.RED) : why == null ? t("▶ Click if you are sure", ChatFormatting.YELLOW) : t("✖ " + why, ChatFormatting.RED))));
        }
        return new PanelData(s.tab, t("🤒 " + v.name), t("\"" + v.problem.complaint() + "\"", ChatFormatting.AQUA),
                t("Patience: " + patience(v.patience()) + (v.inSpoed() ? "  It's urgent, they lose it fast. At zero they walk out." : "  Questions, tests and waiting cost some. At zero they walk out.")), 4, 66, tabs(s), tiles, List.of(), List.of(), false);
    }

    /** Somebody on the Ward: how they feel, and what a doctor can do about it. */
    private static PanelData roundPage(ServerPlayer p, Session s, Ward.Stay stay) {
        List<PanelData.Tile> tiles = new ArrayList<>();
        for (Ward.Care c : Ward.Care.values()) {
            String why = stay.ready() ? Ward.careBlocker(p, c) : "Let them sleep. Do your round tomorrow.";
            tiles.add(new PanelData.Tile(c.ordinal(), 0, stack(c.item() != null ? c.item() : Items.CLOCK), t(c.displayName), Component.empty(), t(why == null ? "▶ Give it" : stay.ready() ? "✖ Bring one" : "✖ Tomorrow"),
                    why == null ? GOLD : RED, why == null, false, "care:" + c.ordinal(), List.of(t(c.displayName, ChatFormatting.AQUA), why == null ? t("▶ Click if you are sure", ChatFormatting.YELLOW) : t("✖ " + why, ChatFormatting.RED))));
        }
        return new PanelData(s.tab, t("🛏 " + stay.name()), t(stay.ready() ? "\"" + stay.line() + "\"" : "Zzz. " + stay.diagnosis() + ", treated. Staying the night.", ChatFormatting.AQUA),
                t(stay.ready() ? "What do they need? One try. No round means no bonus, nothing worse." : "Your round is tomorrow."), 4, 66, tabs(s), tiles, List.of(), List.of(), false);
    }

    private static void askCare(ServerPlayer p, Session s, UUID patient, int choice) {
        if (choice < 0 || choice >= Ward.Care.values().length) return;
        Ward.Care c = Ward.Care.values()[choice];
        String why = Ward.fileBlocker(p, s.hospital, patient);
        Ward.Stay stay = why == null ? Ward.stay(s.hospital, patient) : null;
        if (stay != null) why = stay.ready() ? Ward.careBlocker(p, c) : "Let them sleep. Do your round tomorrow.";
        if (why != null) {
            p.sendOverlayMessage(t("✖ " + why, ChatFormatting.RED));
            refresh(p, s);
            return;
        }
        ask(p, c.item() != null ? c.item() : Items.CLOCK, c.displayName + " for " + stay.name() + "?", List.of(t("\"" + stay.line() + "\"", ChatFormatting.AQUA),
                t(c.item() != null ? "Uses one. You only get one try." : "You only get one try.", ChatFormatting.RED)), "Give it", true, () -> Ward.give(p, s.hospital, patient, choice));
    }

    /** A question or test: result is null until it's done. */
    private static void clue(List<PanelData.Tile> tiles, int x, int y, ItemStack icon, String title, String result, String verb, int cost, String action, String why) {
        boolean done = result != null;
        String price = "-" + cost + " ♥";
        tiles.add(new PanelData.Tile(x, y, icon, t(title), t(done ? result : ""), t(done ? "✔" : why != null ? "✖ " + why : verb + "  " + price), done ? GREEN : why != null || action == null ? RED : YELLOW, done, false,
                done || why != null || action == null ? "" : action, List.of(t(title, ChatFormatting.AQUA), done ? t(result) : why != null ? t("✖ " + why, ChatFormatting.RED) : t("Costs " + cost + " patience.", ChatFormatting.GRAY))));
    }

    /** They picked a diagnosis. The pop-up shows the treatment, and never whether it's right. */
    private static void askTreatment(ServerPlayer p, Session s, UUID patient, int choice) {
        String why = Spreekuur.fileBlocker(p, s.hospital, patient);
        Spreekuur.Visit v = why == null ? Spreekuur.visit(s.hospital, patient) : null;
        if (v != null && (choice < 0 || choice >= v.choices.size())) return;
        if (v != null) why = v.testing() != null ? v.name + " is being examined." : Spreekuur.treatBlocker(p, s.hospital, v.choices.get(choice));
        if (why != null) {
            p.sendOverlayMessage(t("✖ " + why, ChatFormatting.RED));
            refresh(p, s);
            return;
        }
        PatientCases.Cause c = v.choices.get(choice);
        ask(p, c.item() != null ? c.item() : ModItems.PATIENT_FILE, "You sure " + v.name + " has: " + c.diagnosis() + "?", List.of(
                t("Treatment: " + c.treatment() + (c.item() != null ? " (uses one)" : ""), ChatFormatting.GREEN),
                t("You only get one try.", ChatFormatting.RED)), "Treat", true, () -> Spreekuur.treat(p, s.hospital, patient, choice));
    }

    /** Their face as an icon (painted by tools/staff_looks.py). */
    private static ItemStack portrait(Receptionist.Look look) { return portrait(look.texture); }

    private static ItemStack portrait(String look) {
        ItemStack icon = stack(Items.PAPER);
        icon.set(net.minecraft.core.component.DataComponents.ITEM_MODEL, nl.hospimc.HospiMC.id("portrait/" + look));
        return icon;
    }

    private static void switchTile(List<PanelData.Tile> tiles, UUID owner, String why, HospitalSettings.Switch sw, Item icon, String question, String on, String off, String... explain) {
        boolean now = HospitalSettings.on(owner, sw);
        List<Component> tip = new ArrayList<>();
        tip.add(t(sw.displayName, ChatFormatting.AQUA));
        for (String line : explain) tip.add(t(line, ChatFormatting.GRAY));
        tip.add(Component.empty());
        tip.add(why == null ? t("▶ Click to change to: " + (now ? off : on).substring(2), ChatFormatting.YELLOW) : t("✖ " + why, ChatFormatting.RED));
        tiles.add(new PanelData.Tile(tiles.size() % 4, tiles.size() / 4, stack(icon), t(sw.displayName), t(question), t(now ? on : off),
                now ? GREEN : GRAY, now, false, why == null ? "setting:" + sw.name() : "", tip));
    }

    /** The owner's and managers' list of online players to invite. */
    private static PanelData invitesPage(ServerPlayer p, Session s) {
        UUID owner = s.hospital;
        if (!Claims.manages(owner, p.getUUID())) return membersPage(p, s.withTab("members"));
        List<ServerPlayer> others = new ArrayList<>(p.level().getServer().getPlayerList().getPlayers());
        others.removeIf(o -> o == p || Claims.isMember(o, owner));
        others.sort(java.util.Comparator.comparing(ServerPlayer::getPlainTextName, String.CASE_INSENSITIVE_ORDER));
        List<PanelData.Tile> tiles = new ArrayList<>();
        int cols = Math.min(3, Math.max(1, others.size()));
        for (ServerPlayer o : others) {
            UUID theirs = Claims.hospitalOf(o);
            boolean invited = nl.hospimc.command.HospitalCommand.hasInvite(o.getUUID(), owner);
            Rank rank = Career.rank(o);
            Component status = theirs != null ? t("✖ Has a hospital") : invited ? t("✉ Invited") : t("▶ Invite");
            List<Component> tip = List.of(t(o.getPlainTextName(), ChatFormatting.AQUA), t(rank.displayName + " · tier " + rank.tier, ChatFormatting.GRAY),
                    theirs != null ? t("Works at " + Hospital.name(theirs) + ". They have to leave it first.", ChatFormatting.RED)
                            : invited ? t("Waiting for an answer. Click to send it again.", ChatFormatting.YELLOW)
                            : t("▶ Click to send an invite (valid for 5 minutes)", ChatFormatting.YELLOW));
            int i = tiles.size();
            tiles.add(new PanelData.Tile(i % cols, i / cols, stack(rankIcon(rank)), t(o.getPlainTextName()), t(rank.displayName), status,
                    theirs != null ? RED : invited ? GREEN : YELLOW, invited, theirs != null, theirs != null ? "" : "invite:" + o.getUUID(), tip));
        }
        if (tiles.isEmpty()) tiles.add(new PanelData.Tile(0, 0, stack(ModItems.PAGER), t("Nobody to invite"),
                t("Everyone online already works here, or you are all alone on this server."), t("Try again later"), GRAY, false, false, "", List.of()));
        return new PanelData("invites", hospitalTitle(owner), t("📨 Who do you want to invite to " + Hospital.name(owner) + "?"),
                t("They get an invite in chat and click [Accept]."), cols, 50, tabs(s), tiles, List.of(),
                List.of(new PanelData.Button("tab:members", t("← Back"), true, List.of())), false);
    }
}
