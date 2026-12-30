package nl.hospimc.ui;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.gamerules.GameRules;
import nl.hospimc.Config;
import nl.hospimc.HospiMC;
import nl.hospimc.career.Career;
import nl.hospimc.career.Rank;
import nl.hospimc.career.SubSpecialty;
import nl.hospimc.career.Wallet;
import nl.hospimc.command.ResetCommand;
import nl.hospimc.menu.NumberMenu;
import nl.hospimc.registry.ModItems;
import nl.hospimc.world.Burnout;
import nl.hospimc.world.Calls;
import nl.hospimc.world.Claims;
import nl.hospimc.world.Exams;
import nl.hospimc.world.Hospital;
import nl.hospimc.world.NightShift;
import nl.hospimc.world.OnCall;
import nl.hospimc.world.Pandemic;
import nl.hospimc.world.Rampenplan;
import nl.hospimc.world.RandomEvents;
import nl.hospimc.world.SupplyDrops;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.DoubleFunction;

import static nl.hospimc.ui.Dossier.AQUA;
import static nl.hospimc.ui.Dossier.GOLD;
import static nl.hospimc.ui.Dossier.GRAY;
import static nl.hospimc.ui.Dossier.GREEN;
import static nl.hospimc.ui.Dossier.RED;
import static nl.hospimc.ui.Dossier.YELLOW;
import static nl.hospimc.ui.Dossier.stack;
import static nl.hospimc.ui.Dossier.t;

/**
 * The admin menu (/medbro admin, or the Admin button in Het Dossier): what the operator commands and config/hospimc.json do,
 * without typing. Only for operators; in singleplayer that means a world with cheats. Dossier asks {@link #allowed} on every
 * click and for every page, and everything that happens later (a "Yes", a typed number) asks again. Every change is logged.
 *
 * <p>Pages are tabs of Dossier that start with "admin": "admin" (players), "admin:player:id", "admin:rank:id", "admin:events",
 * "admin:rampenplan", "admin:surprise", "admin:settings", "admin:group:NAME" and "admin:dial:what" (a number with + and - buttons).
 * A new setting needs one line in {@link Setting}.
 */
public final class AdminMenu {
    private AdminMenu() {}

    private static final String ROOT = "admin", PLAYER = "admin:player:", RANK = "admin:rank:", EVENTS = "admin:events", SIEGES = "admin:rampenplan", SURPRISES = "admin:surprise",
            SETTINGS = "admin:settings", GROUP = "admin:group:", DIAL = "admin:dial:";

    static boolean isTab(String tab) { return tab.equals(ROOT) || tab.startsWith(ROOT + ":"); }

    /** Operators, the same rule as for /medbro admin. */
    public static boolean allowed(ServerPlayer p) { return p.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER); }

    /** For someone without the rights (any more): closes the menu. */
    static void deny(ServerPlayer p) {
        Dossier.close(p);
        p.sendSystemMessage(t("🔒 The admin menu is for operators only.", ChatFormatting.RED));
    }

    /** Opens it. False if the player's game can't show menus. */
    public static boolean open(ServerPlayer p) {
        if (!allowed(p)) {
            deny(p);
            return true;
        }
        return openAt(p, ROOT);
    }

    private static boolean openAt(ServerPlayer p, String tab) { return Dossier.open(p, Dossier.Source.POCKET, null, Claims.hospitalOf(p), tab); }

    /** The way in from Het Dossier, only shown to operators. */
    static PanelData.Button button() {
        return new PanelData.Button("tab:" + ROOT, t("🔧 Admin"), true, List.of(t("Players, events and settings of this server."), t("Only operators see this button.", ChatFormatting.GRAY)));
    }

    private static void log(ServerPlayer op, String what) { HospiMC.LOGGER.info("[Admin menu] {}: {}", op.getPlainTextName(), what); }

    private static void say(ServerPlayer op, String error) { op.sendSystemMessage(t("✖ " + error, ChatFormatting.RED)); }

    /** "Are you sure?", then yes (if they are still an operator), then the page again. */
    private static void ask(ServerPlayer op, String tab, Item icon, String question, List<Component> details, String yesLabel, Runnable yes) {
        Dossier.ask(op, icon, question, details, yesLabel, false, () -> {
            if (!allowed(op)) {
                deny(op);
                return;
            }
            yes.run();
            Dossier.show(op, tab);
        });
    }

    // ───────────────────────────── clicks ─────────────────────────────

    /** A click on an admin page. The caller has checked that op is an operator. */
    static void act(ServerPlayer op, String tab, String action) {
        MinecraftServer server = op.level().getServer();
        String[] a = action.split(":", 3);
        String verb = a.length > 1 ? a[1] : "", arg = a.length > 2 ? a[2] : "";
        switch (verb) {
            case "setrank" -> {
                ServerPlayer target = target(op, tab, RANK);
                Rank r = Rank.byId(arg);
                if (target != null && r != null) askRank(op, target, r);
                else Dossier.show(op, ROOT);
                return;
            }
            case "reset", "closehospital", "forgetsubs" -> {
                ServerPlayer target = target(op, tab, PLAYER);
                if (target == null) {
                    Dossier.show(op, ROOT);
                    return;
                }
                String name = target.getPlainTextName();
                switch (verb) {
                    case "reset" -> ResetCommand.askPlayer(op.createCommandSourceStack(), target);
                    case "closehospital" -> ResetCommand.askHospital(op.createCommandSourceStack(), new NameAndId(target.getUUID(), name));
                    default -> ask(op, tab, Items.BOOK, "You sure you want to reset the sub-specialties of " + name + "?", List.of(
                            t("They can pick again for free at a Study Desk.")), "Forget them", () -> {
                        ServerPlayer now = server.getPlayerList().getPlayer(target.getUUID());
                        if (now == null) return;
                        SubSpecialty.reset(now);
                        log(op, "sub-specialties of " + name + " reset");
                    });
                }
                return;
            }
            case "event" -> {
                if (event(op, server, arg)) return;
            }
            case "siege" -> siege(op, Dossier.uuid(arg));
            case "surprise" -> surprise(op, arg);
            case "flip" -> {
                Setting s = Setting.byKey(arg);
                if (s != null) s.flip(op);
            }
            case "step", "default", "type" -> {
                Dial d = tab.startsWith(DIAL) ? dial(server, tab.substring(DIAL.length())) : null;
                if (d == null) {
                    say(op, "That player just went offline.");
                    Dossier.show(op, ROOT);
                    return;
                }
                if (verb.equals("type")) {
                    type(op, tab, d);
                    return;
                }
                Double to = verb.equals("step") ? parse(arg) : Double.valueOf(d.normal);
                if (to != null) d.change(op, verb.equals("step") ? d.now + to : to);
            }
            default -> { }
        }
        Dossier.show(op, tab);
    }

    /** The online player a page is about, or null. */
    private static ServerPlayer target(ServerPlayer op, String tab, String prefix) {
        UUID id = tab.startsWith(prefix) ? Dossier.uuid(tab.substring(prefix.length())) : null;
        return id == null ? null : op.level().getServer().getPlayerList().getPlayer(id);
    }

    private static void askRank(ServerPlayer op, ServerPlayer target, Rank r) {
        UUID id = target.getUUID();
        String name = target.getPlainTextName(), back = PLAYER + id;
        ask(op, back, Dossier.rankIcon(r), "You sure you want to make " + name + " " + r.fullName() + "?", List.of(
                t("Now: " + Career.rank(target).fullName() + "."),
                t("No exam. Everyone on the server gets to hear about it.", ChatFormatting.RED),
                t("XP and items stay as they are.", ChatFormatting.GREEN)), "Sign the diploma", () -> {
            ServerPlayer now = op.level().getServer().getPlayerList().getPlayer(id);
            if (now == null) say(op, name + " just left. Try again when they're online.");
            else if (Exams.inExam(now)) say(op, name + " is taking an exam. Wait until it's over.");
            else {
                Career.promote(now, r, true);
                Claims.rememberTier(now);
                log(op, "rank of " + name + " set to " + r.displayName);
            }
        });
    }

    /** Returns true if a question is on the screen now, so the page has to wait. */
    private static boolean event(ServerPlayer op, MinecraftServer server, String what) {
        switch (what) {
            case "nightshift_start" -> { if (!NightShift.isActive()) { NightShift.start(server); log(op, "night shift started"); } }
            case "nightshift_stop" -> { if (NightShift.isActive()) { NightShift.end(server); log(op, "night shift ended"); } }
            case "wachtdienst_start" -> {
                if (OnCall.doctor() != null) break;
                OnCall.start(server, null);
                if (OnCall.doctor() == null) say(op, "Nobody can have wachtdienst: everyone is a spectator.");
                else log(op, "wachtdienst started for " + Claims.playerName(OnCall.doctor()));
            }
            case "wachtdienst_stop" -> { if (OnCall.doctor() != null) { OnCall.end(server); log(op, "wachtdienst ended"); } }
            case "pandemic_start" -> {
                if (Pandemic.active()) break;
                ask(op, EVENTS, ModItems.VACCINE, "You sure you want to start a pandemic?", List.of(
                        t("One random player is infected right away, and it spreads.", ChatFormatting.RED),
                        t("It's meant as the finale. You can stop it here at any time.")), "Release it", () -> {
                    if (Pandemic.active()) return;
                    Pandemic.start(server);
                    log(op, "pandemic started");
                });
                return true;
            }
            case "pandemic_stop" -> { if (Pandemic.active()) { Pandemic.stop(server); log(op, "pandemic stopped"); } }
            case "calls" -> {
                for (UUID h : Claims.cores().keySet()) Calls.rerollOffers(h);
                log(op, "new calls on every Spoedbord");
                op.sendSystemMessage(t("📟 There are new calls on every Spoedbord.", ChatFormatting.GREEN));
            }
            case "drop" -> log(op, SupplyDrops.drop(server, Config.get().supplyDropCount) + " supply crates dropped");
            default -> { }
        }
        return false;
    }

    /** One hospital's Rampenplan: stop it, start it, or put it on their Spoedbord when nobody is home. */
    private static void siege(ServerPlayer op, UUID h) {
        if (h == null || Claims.coreOf(h) == null) return;
        String name = Hospital.name(h);
        if (Rampenplan.adminStop(h)) log(op, "Rampenplan at " + name + " stopped");
        else if (Rampenplan.adminStart(h)) log(op, "Rampenplan at " + name + " started");
        else if (!Calls.hasCall(h) && !Rampenplan.isOffered(h)) {
            Rampenplan.adminOffer(h);
            log(op, "Rampenplan put on the Spoedbord of " + name);
        } else say(op, Rampenplan.adminBlocker(h));
    }

    /** Starts a surprise event, at the operator's own hospital if it can happen there, else at any other. "stop" ends the one going on. */
    private static void surprise(ServerPlayer op, String what) {
        RandomEvents.Kind now = RandomEvents.running();
        if (what.equals("stop")) {
            if (RandomEvents.stop()) log(op, "surprise event " + now.displayName + " stopped");
            return;
        }
        for (RandomEvents.Kind k : RandomEvents.Kind.values()) if (k.id().equals(what)) {
            UUID own = Claims.hospitalOf(op);
            String why = RandomEvents.start(k, own);
            if (why != null && own != null && RandomEvents.start(k, null) == null) why = null;
            if (why != null) say(op, why);
            else log(op, "surprise event " + k.displayName + " started");
        }
    }

    // ───────────────────────────── pages ─────────────────────────────

    static PanelData page(ServerPlayer op, String tab) {
        MinecraftServer server = op.level().getServer();
        if (tab.equals(EVENTS)) return eventsPage();
        if (tab.equals(SIEGES)) return siegesPage();
        if (tab.equals(SURPRISES)) return surprisesPage();
        if (tab.equals(SETTINGS)) return settingsPage();
        if (tab.startsWith(GROUP)) for (Group g : Group.values()) if (g.name().equals(tab.substring(GROUP.length()))) return groupPage(g);
        if (tab.startsWith(DIAL)) {
            Dial d = dial(server, tab.substring(DIAL.length()));
            if (d != null) return dialPage(d);
        }
        ServerPlayer target = target(op, tab, PLAYER), ranked = target(op, tab, RANK);
        return target != null ? playerPage(target) : ranked != null ? rankPage(ranked) : playersPage(op, server);
    }

    private static PanelData make(String id, String selected, Component hint, String footer, int cols, int tileHeight, List<PanelData.Tile> tiles, String back) {
        List<PanelData.Tab> tabs = List.of(
                new PanelData.Tab("tab:" + ROOT, t("👥 Players"), selected.equals(ROOT)),
                new PanelData.Tab("tab:" + EVENTS, t("📅 Events"), selected.equals(EVENTS)),
                new PanelData.Tab("tab:" + SETTINGS, t("⚙ Settings"), selected.equals(SETTINGS)));
        return new PanelData(id, t("🔧 Admin menu"), hint, t(footer), cols, tileHeight, tabs, tiles, List.of(),
                List.of(new PanelData.Button("tab:" + back, t("← Back"), true, List.of())), false);
    }

    /** A tile you can click, at the next free spot. */
    private static void tile(List<PanelData.Tile> tiles, int cols, Item icon, String title, String desc, String status, int color, boolean on, String action, Component... tip) {
        int i = tiles.size();
        List<Component> lines = new ArrayList<>(List.of(t(title, ChatFormatting.AQUA)));
        lines.addAll(List.of(tip));
        tiles.add(new PanelData.Tile(i % cols, i / cols, stack(icon), t(title), t(desc), t(status), color, on, action.isEmpty(), action, lines));
    }

    private static Component info(String s) { return t(s, ChatFormatting.GRAY); }

    private static Component click(String s) { return t("▶ " + s, ChatFormatting.YELLOW); }

    private static PanelData playersPage(ServerPlayer op, MinecraftServer server) {
        List<ServerPlayer> players = new ArrayList<>(server.getPlayerList().getPlayers());
        players.sort(Comparator.comparing(ServerPlayer::getPlainTextName, String.CASE_INSENSITIVE_ORDER));
        List<PanelData.Tile> tiles = new ArrayList<>();
        for (ServerPlayer p : players) {
            Rank r = Career.rank(p);
            UUID h = Claims.hospitalOf(p);
            tile(tiles, 3, Dossier.rankIcon(r), p.getPlainTextName(), r.displayName + "\n" + Career.get(p).xp() + " XP · " + Wallet.format(Wallet.balance(p)),
                    p == op ? "▶ That's you" : "▶ Open", YELLOW, p == op, "tab:" + PLAYER + p.getUUID(),
                    info(r.fullName() + ", tier " + r.tier), info(h == null ? "No hospital" : "Works at " + Hospital.name(h)), info("Burnout: " + Burnout.statusText(p)), click("Click to change or reset"));
        }
        return make("admin", ROOT, t("👥 " + players.size() + (players.size() == 1 ? " player" : " players") + " online"),
                "Pick somebody. Only players who are online are listed.", 3, 50, tiles, "tree");
    }

    private static PanelData playerPage(ServerPlayer p) {
        String id = p.getUUID().toString(), name = p.getPlainTextName();
        Rank r = Career.rank(p);
        List<PanelData.Tile> tiles = new ArrayList<>();
        tile(tiles, 4, Dossier.rankIcon(r), "Rank", r.fullName(), "▶ Change", YELLOW, false, "tab:" + RANK + id, info("Any class, without an exam."), click("Click to pick one"));
        tile(tiles, 4, Items.EXPERIENCE_BOTTLE, "Career XP", Career.get(p).xp() + " XP", "▶ Change", YELLOW, false, "tab:" + DIAL + "xp:" + id, info("Decides which exams they can take."), click("Click to change"));
        tile(tiles, 4, Items.GOLD_INGOT, "Euros", Wallet.format(Wallet.balance(p)), "▶ Change", YELLOW, false, "tab:" + DIAL + "euros:" + id, info("What's in their own wallet, not the kas."), click("Click to change"));
        boolean burnout = Config.get().burnoutEnabled;
        tile(tiles, 4, ModItems.PAAZ_COUCH, "Burnout", Burnout.statusText(p), burnout ? "▶ Change" : "✖ Switched off", burnout ? YELLOW : GRAY, false, burnout ? "tab:" + DIAL + "burnout:" + id : "",
                info("From 45 up they get slower and hit softer."), burnout ? click("Click to change") : t("✖ Burnout is off in the settings.", ChatFormatting.RED));
        List<SubSpecialty> subs = SubSpecialty.active(p);
        String subText = String.join(", ", subs.stream().map(x -> x.displayName).toList());
        tile(tiles, 4, Items.BOOK, "Sub-specialty", subs.isEmpty() ? "None picked" : subText, subs.isEmpty() ? "○ Nothing to reset" : "▶ Reset", subs.isEmpty() ? GRAY : YELLOW, false,
                subs.isEmpty() ? "" : "admin:forgetsubs", info("They can pick again for free."));
        tile(tiles, 4, ModItems.EXAM_PENCIL, "Reset career", "Back to " + Rank.ASPIRANT.displayName + ", with nothing", "⚠ Reset", RED, false, "admin:reset",
                info("Rank, XP, euros, kills, deaths, PhD, sub-specialties, burnout and advancements."), info("Items and hospital stay."), t("▶ Asks first. Can't be undone.", ChatFormatting.RED));
        UUID owned = Claims.ownedBy(p.getUUID()), works = Claims.hospitalOf(p);
        tile(tiles, 4, ModItems.RECEPTION_DESK, "Close hospital", owned != null ? Hospital.name(owned) : works != null ? "Works at " + Hospital.name(works) + ", but doesn't own it" : "No hospital",
                owned != null ? "⚠ Close down" : "○ Nothing to close", owned != null ? RED : GRAY, false, owned != null ? "admin:closehospital" : "",
                info("Removes tier, name, rooms, members and kas. Blocks and storage stay."), owned != null ? t("▶ Asks first. Can't be undone.", ChatFormatting.RED) : info("Pick the owner to close a hospital."));
        return make("admin:player", ROOT, t("🪪 " + name + "  ·  " + r.fullName()), "Changes work right away and go into the server log.", 4, 58, tiles, ROOT);
    }

    /** Every class: the four before the first choice in one row, then one row per tier. */
    private static PanelData rankPage(ServerPlayer p) {
        Rank now = Career.rank(p);
        int[] used = new int[16];
        List<PanelData.Tile> tiles = new ArrayList<>();
        for (Rank r : Rank.values()) {
            boolean on = r == now;
            int row = Math.max(0, r.tier - 3);
            tiles.add(new PanelData.Tile(used[row]++, row, stack(Dossier.rankIcon(r)), t(r.displayName), Component.empty(), t(on ? "● Now" : "▶ Pick"), on ? GREEN : YELLOW, on, false,
                    on ? "" : "admin:setrank:" + r.id(), List.of(t(r.fullName(), ChatFormatting.AQUA), info("Tier " + r.tier), on ? info("What they are now.") : click("Click to make them this"))));
        }
        return make("admin:rank", ROOT, t("🎓 A new class for " + p.getPlainTextName()), "No exam needed. Scroll for the endgame.", 5, 44, tiles, PLAYER + p.getUUID());
    }

    private static PanelData eventsPage() {
        List<PanelData.Tile> tiles = new ArrayList<>();
        eventTile(tiles, Items.ZOMBIE_HEAD, "Night shift", NightShift.isActive(), "nightshift", "Patients walk to every hospital with somebody home", "Ends by itself at dawn.");
        UUID doctor = OnCall.doctor();
        eventTile(tiles, ModItems.PAGER, "Wachtdienst", doctor != null, "wachtdienst", doctor != null ? Claims.playerName(doctor) + " draws the short straw" : "For one random player", "Ends by itself at dawn.");
        eventTile(tiles, ModItems.VACCINE, "Pandemic", Pandemic.active(), "pandemic", "An infection that spreads until somebody makes the vaccine", "Goes on until you stop it.");
        long busy = Claims.cores().keySet().stream().filter(Rampenplan::isRunning).count();
        tile(tiles, 3, Items.BELL, "Rampenplan", "A siege of one hospital", busy > 0 ? "● " + busy + " going on" : "▶ Pick a hospital", busy > 0 ? GREEN : YELLOW, busy > 0, "tab:" + SIEGES,
                info("Start or stop it per hospital."), click("Click to pick a hospital"));
        RandomEvents.Kind surprise = RandomEvents.running();
        tile(tiles, 3, Items.FIREWORK_ROCKET, "Surprise events", "Strikes, inspectors, a lost minister", surprise != null ? "● " + surprise.displayName : "▶ Pick one", surprise != null ? GREEN : YELLOW, surprise != null, "tab:" + SURPRISES,
                info("One at a time on the whole server, by day only."), click("Click to start or stop one"));
        tile(tiles, 3, ModItems.SPOEDBORD, "New calls", "Fresh calls on every Spoedbord", "▶ Refresh", YELLOW, false, "admin:event:calls", info("Calls that are already running just go on."), click("Click to refresh"));
        tile(tiles, 3, ModItems.SUPPLY_CRATE, "Supply drop", Config.get().supplyDropCount + " crates around the world spawn", "▶ Drop", YELLOW, false, "admin:event:drop",
                info("Everyone sees roughly where they land."), info("The game may freeze for a moment."), click("Click to drop them"));
        return make("admin:events", EVENTS, t("📅 Start or stop what happens on this server"), "Green is going on now. Click to stop it.", 3, 58, tiles, "tree");
    }

    private static void eventTile(List<PanelData.Tile> tiles, Item icon, String title, boolean on, String id, String desc, String ends) {
        tile(tiles, 3, icon, title, desc, on ? "● Going on: stop" : "▶ Start", on ? GREEN : YELLOW, on, "admin:event:" + id + (on ? "_stop" : "_start"), info(ends), click(on ? "Click to stop it" : "Click to start it now"));
    }

    private static PanelData siegesPage() {
        List<PanelData.Tile> tiles = new ArrayList<>();
        List<UUID> hospitals = new ArrayList<>(Claims.cores().keySet());
        hospitals.sort(Comparator.comparing(Hospital::name, String.CASE_INSENSITIVE_ORDER));
        for (UUID h : hospitals) {
            boolean on = Rampenplan.isRunning(h), offered = Rampenplan.isOffered(h);
            String why = Rampenplan.adminBlocker(h);
            String owner = "Owner: " + Claims.ownerName(h), action = "admin:siege:" + h;
            if (on) tile(tiles, 3, Items.BELL, Hospital.name(h), owner, "● Going on: stop", GREEN, true, action, click("Click to call it off"), info("No subsidy, and it doesn't count."));
            else if (why == null) tile(tiles, 3, Items.BELL, Hospital.name(h), owner, "▶ Start now", YELLOW, false, action, info("Somebody is home. The first wave comes after 30 seconds."), click("Click to start"));
            else if (Calls.hasCall(h)) tile(tiles, 3, Items.BELL, Hospital.name(h), owner, "✖ On a call", RED, false, "", t("✖ " + why, ChatFormatting.RED));
            else if (offered) tile(tiles, 3, Items.BELL, Hospital.name(h), owner, "● On their Spoedbord", AQUA, false, "", info(why), info("They can start it themselves today."));
            else tile(tiles, 3, Items.BELL, Hospital.name(h), owner, "▶ Put on their Spoedbord", GOLD, false, action, info(why), click("Click to put it on their Spoedbord, so they can start it later"));
        }
        if (tiles.isEmpty()) tile(tiles, 1, ModItems.RECEPTION_DESK, "No hospitals", "Nobody has opened a praktijk yet.", "Nothing to besiege", GRAY, false, "");
        return make(SIEGES, EVENTS, t("🚨 Rampenplan: which hospital?"), "Starting it needs somebody at home. Otherwise it goes on their Spoedbord.", Math.min(3, Math.max(1, hospitals.size())), 50, tiles, EVENTS);
    }

    private static PanelData surprisesPage() {
        RandomEvents.Kind now = RandomEvents.running();
        List<PanelData.Tile> tiles = new ArrayList<>();
        for (RandomEvents.Kind k : RandomEvents.Kind.values()) {
            boolean on = k == now, free = now == null;
            tile(tiles, 3, surpriseIcon(k), k.displayName, surpriseText(k), on ? "● Going on: stop" : free ? "▶ Start" : "○ One at a time", on ? GREEN : free ? YELLOW : GRAY, on,
                    on ? "admin:surprise:stop" : free ? "admin:surprise:" + k.id() : "", info("Passes by itself after " + k.minutes + " minutes."),
                    on ? click("Click to stop it") : free ? click("Click to start it now") : info("First stop the " + now.displayName + "."));
        }
        return make(SURPRISES, EVENTS, t("🎉 Surprise events"), "It goes to your own hospital if it can, else to another with somebody home.", 3, 58, tiles, EVENTS);
    }

    private static Item surpriseIcon(RandomEvents.Kind k) {
        return switch (k) {
            case ACCREDITATIE -> Items.WRITABLE_BOOK;
            case IT_STORING -> Items.REDSTONE;
            case CORPUS_ALIENUM -> Items.LANTERN;
            case FARMA_REP -> ModItems.PILL_STRIP;
            case STAKING -> Items.CAMPFIRE;
            case LOST_MINISTER -> Items.COMPASS;
        };
    }

    private static String surpriseText(RandomEvents.Kind k) {
        return switch (k) {
            case ACCREDITATIE -> "Two inspectors walk around for five minutes";
            case IT_STORING -> "The Spoedbord shows nonsense, calls pay more";
            case CORPUS_ALIENUM -> "Somebody walks in with something stuck";
            case FARMA_REP -> "Five deals at the desk, one is a placebo";
            case STAKING -> "The staff stands outside and wants coffee";
            case LOST_MINISTER -> "Bring them in from the wild, before the rivals";
        };
    }

    private static PanelData settingsPage() {
        List<PanelData.Tile> tiles = new ArrayList<>();
        for (Group g : Group.values()) {
            List<String> names = Setting.in(g).stream().map(s -> s.title).toList();
            tile(tiles, 3, g.icon, g.title, g.desc, "▶ " + names.size() + " settings", YELLOW, false, "tab:" + GROUP + g.name(), info(String.join(", ", names)));
        }
        return make("admin:settings", SETTINGS, t("⚙ The settings of config/hospimc.json, without a restart"),
                "How big hospitals and annexes are is only in the file: changing that can cut off annexes.", 3, 58, tiles, "tree");
    }

    private static PanelData groupPage(Group g) {
        List<PanelData.Tile> tiles = new ArrayList<>();
        for (Setting s : Setting.in(g)) {
            Object v = Config.value(s.key);
            String text = s.text(v);
            List<Component> tip = new ArrayList<>(List.of(info(s.explain), info("Normally: " + s.text(Config.defaultValue(s.key)))));
            if (s.isNumber()) tile(tiles, 4, s.icon, s.title, s.explain, "▶ " + text, YELLOW, false, "tab:" + DIAL + "cfg:" + s.key, with(tip, click("Click to change")));
            else {
                boolean on = s.isOn(v) || s.isChoice() && !text.equals("Off");
                tile(tiles, 4, s.icon, s.title, s.explain, (on ? "● " : "○ ") + text, on ? GREEN : GRAY, on, "admin:flip:" + s.key, with(tip, click("Click to change to: " + s.text(s.next(v)))));
            }
        }
        return make(GROUP + g.name(), SETTINGS, t("⚙ " + g.title), "Changes work right away, and stay after a restart.", 4, 66, tiles, SETTINGS);
    }

    private static Component[] with(List<Component> tip, Component last) {
        tip.add(last);
        return tip.toArray(Component[]::new);
    }

    private static PanelData dialPage(Dial d) {
        List<PanelData.Tile> tiles = new ArrayList<>();
        for (double step : new double[]{-d.big, -d.small, d.small, d.big}) {
            double to = d.clamp(d.now + step);
            boolean moves = to != d.now;
            tile(tiles, 4, step < 0 ? Items.REDSTONE : Items.EMERALD, (step < 0 ? "− " : "+ ") + plain(Math.abs(step)), "", moves ? "→ " + d.format.apply(to) : step < 0 ? "Lowest" : "Highest",
                    moves ? step < 0 ? RED : GREEN : GRAY, false, moves ? "admin:step:" + plain(step) : "");
        }
        tile(tiles, 4, Items.WRITABLE_BOOK, "Type a number", "", "▶ Type", YELLOW, false, "!admin:type", info("From " + plain(d.min) + " to " + plain(d.max) + "."), click("Click to type"));
        boolean normal = d.now == d.normal;
        tile(tiles, 4, Items.CLOCK, d.settings ? "Back to normal" : "Back to zero", "", normal ? "● " + d.format.apply(d.normal) : "→ " + d.format.apply(d.normal), normal ? GREEN : YELLOW, normal, normal ? "" : "admin:default");
        return make(DIAL + d.title, d.settings ? SETTINGS : ROOT, t(d.title + ": ").append(t(d.format.apply(d.now), ChatFormatting.DARK_RED)), d.explain, 4, 50, tiles, d.back);
    }

    // ───────────────────────────── numbers ─────────────────────────────

    /** A number an operator can turn up and down: something of a player, or a setting. */
    private record Dial(String title, String explain, double now, double normal, double min, double max, double small, double big, boolean whole,
                        DoubleFunction<String> format, boolean settings, String back, java.util.function.ObjDoubleConsumer<ServerPlayer> set) {
        /** Values that are already past the maximum may stay there, but not go further. */
        double clamp(double v) {
            double c = Math.max(min, Math.min(Math.max(max, now), v));
            return whole ? Math.rint(c) : Math.round(c * 100) / 100.0;
        }

        void change(ServerPlayer op, double v) {
            double to = clamp(v);
            if (to == now) return;
            set.accept(op, to);
            log(op, title + ": " + format.apply(now) + " -> " + format.apply(to));
        }
    }

    private static final int MAX_XP = 1_000_000, MAX_EUROS = 10_000_000;

    /** "xp:id", "euros:id", "burnout:id" or "cfg:key". Null if there's no such player online, or no such number. */
    private static Dial dial(MinecraftServer server, String what) {
        int colon = what.indexOf(':');
        if (colon < 0) return null;
        String kind = what.substring(0, colon), of = what.substring(colon + 1);
        if (kind.equals("cfg")) {
            Setting s = Setting.byKey(of);
            if (s == null || !s.isNumber()) return null;
            return new Dial(s.title, s.explain, number(Config.value(of)), number(Config.defaultValue(of)), s.min, s.max, s.small, s.big, Config.value(of) instanceof Integer,
                    v -> s.text(v), true, GROUP + s.group.name(), (op, v) -> s.save(op, Config.value(of) instanceof Integer ? (Object) (int) v : (Object) v));
        }
        UUID id = Dossier.uuid(of);
        ServerPlayer p = id == null ? null : server.getPlayerList().getPlayer(id);
        if (p == null) return null;
        String name = p.getPlainTextName(), back = PLAYER + id;
        return switch (kind) {
            case "xp" -> new Dial("Career XP of " + name, "Less XP never takes their rank away.", Career.get(p).xp(), 0, 0, MAX_XP, 100, 1000, true,
                    v -> plain(v) + " XP", false, back, (op, v) -> Career.set(p, Career.get(p).addXp((int) v - Career.get(p).xp())));
            case "euros" -> new Dial("Euros of " + name, "The RIZIV will want to know where that came from.", Wallet.balance(p), 0, 0, MAX_EUROS, 100, 1000, true,
                    v -> Wallet.format((int) v), false, back, (op, v) -> Wallet.add(p, (int) v - Wallet.balance(p)));
            case "burnout" -> !Config.get().burnoutEnabled ? null : new Dial("Burnout of " + name, "45 = Burnout I, 70 = II, 90 = III.", Math.ceil(Burnout.get(p)), 0, 0, Burnout.MAX, 5, 25, true,
                    v -> plain(v) + "/" + Burnout.MAX, false, back, (op, v) -> Burnout.set(p, (float) v));
            default -> null;
        };
    }

    private static double number(Object v) { return ((Number) v).doubleValue(); }

    /** "15", "0.5": no needless zeros. */
    private static String plain(double v) { return new BigDecimal(Double.toString(v)).stripTrailingZeros().toPlainString(); }

    /** A typed number ("7,5" is fine too), or null. */
    private static Double parse(String s) {
        try {
            double v = Double.parseDouble(s.strip().replace(',', '.'));
            return Double.isFinite(v) ? v : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static void type(ServerPlayer op, String tab, Dial d) {
        MinecraftServer server = op.level().getServer();
        op.openMenu(new SimpleMenuProvider((id, inv, pl) -> new NumberMenu(id, inv, plain(d.now), text -> {
            Double v = parse(text);
            return v == null ? null : d.format.apply(d.clamp(v));
        }, (p, text) -> {
            if (!allowed(p)) {
                deny(p);
                return;
            }
            Dial now = dial(server, tab.substring(DIAL.length()));   // it may have changed while they were typing
            Double v = parse(text);
            if (now != null && v != null) now.change(p, v);
            openAt(p, tab);
        }), t(d.title)));
    }

    // ───────────────────────────── settings ─────────────────────────────

    private enum Group {
        PLAYERS("Players", "PvP, creative mode and the bonus per tier", Items.IRON_SWORD),
        NIGHTS("Days and nights", "How long they last, and what comes at night", Items.CLOCK),
        BURNOUT("Burnout", "How fast it builds up and fades", ModItems.PAAZ_COUCH),
        HOSPITALS("Hospitals", "Protection, annexes, patients and surprises", ModItems.RECEPTION_DESK),
        WORLD("World", "Crates, sick villagers, potions and Christmas", ModItems.SUPPLY_CRATE);

        final String title, desc;
        final Item icon;

        Group(String title, String desc, Item icon) {
            this.title = title;
            this.desc = desc;
            this.icon = icon;
        }
    }

    /** What the menu shows of {@link Config}, by field name. min, max and the two steps are for numbers; unit goes behind them. */
    private enum Setting {
        PVP(Group.PLAYERS, "pvpEnabled", "PvP", Items.IRON_SWORD, "Players can hurt each other"),
        CREATIVE(Group.PLAYERS, "creativeIgnoresQualification", "Creative doctors", ModItems.SCALPEL, "In creative mode every weapon works, whatever your class"),
        TIER_HEALTH(Group.PLAYERS, "healthPerTier", "Health per tier", Items.GOLDEN_APPLE, "Extra health for every tier that counts. 2 is one heart", 0, 20, 0.5, 2, ""),
        TIER_DAMAGE(Group.PLAYERS, "damagePerTier", "Damage per tier", Items.IRON_AXE, "Extra damage for every tier that counts", 0, 10, 0.5, 1, ""),
        TIER_MAX(Group.PLAYERS, "rankStatMaxTier", "Tiers that count", ModItems.WHITE_COAT, "Health and damage per tier stop growing here", 0, 8, 1, 2, ""),

        DAY(Group.NIGHTS, "dayLengthMinutes", "Daytime", Items.SUNFLOWER, "Real minutes from sunrise to sunset. 0 = like normal Minecraft (10)", 0, 240, 1, 5, " min"),
        NIGHT(Group.NIGHTS, "nightLengthMinutes", "Nighttime", Items.CLOCK, "Real minutes from sunset to sunrise. 0 = like normal Minecraft (10)", 0, 240, 1, 5, " min"),
        SHIFT(Group.NIGHTS, "nightShiftEnabled", "Night shift", Items.ZOMBIE_HEAD, "Patients attack hospitals every night"),
        SHIFT_LIGHT(Group.NIGHTS, "nightShiftRespectsLight", "Afraid of light", Items.TORCH, "Night shift patients only appear in the dark"),
        WACHTDIENST(Group.NIGHTS, "wachtdienstChancePercent", "Wachtdienst", ModItems.PAGER, "The chance every night. 0 = never", 0, 100, 5, 25, "%"),
        WACHTDIENST_FREE(Group.NIGHTS, "wachtdienstFreeNights", "Quiet start", ModItems.SLAAPMASKER, "A new world's first nights without wachtdienst", 0, 365, 1, 7, " nights"),
        PHANTOMS(Group.NIGHTS, "disablePhantoms", "No phantoms", Items.PHANTOM_MEMBRANE, "Phantoms never appear", AdminMenu::phantoms),

        BURNOUT(Group.BURNOUT, "burnoutEnabled", "Burnout", ModItems.PAAZ_COUCH, "Too many calls without rest make you slow"),
        BURNOUT_CALL(Group.BURNOUT, "burnoutPerCall", "Per call", ModItems.SPOEDBORD, "How much one call adds, out of 100", 0, 100, 5, 25, ""),
        BURNOUT_REST(Group.BURNOUT, "burnoutRecoveryPerMinute", "Rest", ModItems.COFFEE, "How much fades per minute between calls", 0, 100, 1, 5, " per min"),

        PROTECT(Group.HOSPITALS, "protectBases", "Protection", Items.IRON_DOOR, "Outsiders, explosions and fire can't break a hospital"),
        OP_DESKS(Group.HOSPITALS, "operatorsCanBreakDesks", "Operators and desks", ModItems.RECEPTION_DESK, "Operators can break anyone's Reception Desk"),
        ANNEXES(Group.HOSPITALS, "annexMax", "Annexes", ModItems.BOUWVERGUNNING, "How many a UZ can have. 0 = none", 0, 64, 1, 4, ""),
        RAMPENPLAN(Group.HOSPITALS, "rampenplanChancePercent", "Rampenplan", Items.BELL, "The chance per hospital every day. 0 = never", 0, 100, 5, 25, "%"),
        RAMPENPLAN_REST(Group.HOSPITALS, "rampenplanRestDays", "Days of rest", ModItems.COFFEE, "Days without a Rampenplan after one", 0, 100, 1, 5, " days"),
        REFRESHES(Group.HOSPITALS, "callRefreshesPerDay", "New calls", ModItems.SPOEDBORD, "How often a hospital can ask for other calls, per in-game day. 0 = never", 0, 20, 1, 5, " a day"),
        SPREEKUUR(Group.HOSPITALS, "spreekuurEnabled", "Spreekuur", ModItems.STETHOSCOPE, "Hospitals can open their doors for patients"),
        SURPRISES(Group.HOSPITALS, "randomEventsEnabled", "Surprise events", Items.FIREWORK_ROCKET, "Now and then something odd happens at a hospital"),
        SURPRISE_DAYS(Group.HOSPITALS, "randomEventDays", "Surprise every", Items.CLOCK, "In-game days between two surprise events, on average", 1, 100, 1, 5, " days"),

        CRATES(Group.WORLD, "structureCrateMultiplier", "Crates", ModItems.SUPPLY_CRATE, "How often structures nobody has visited yet hold a crate. 1 = normal", 0, 10, 0.25, 1, "×"),
        SICK(Group.WORLD, "patientIntervalSeconds", "Sick villagers", ModItems.PILL_STRIP, "Seconds between chances that a villager falls ill. 0 = never", 0, 3600, 10, 60, " s"),
        POTIONS(Group.WORLD, "disableVanillaPotions", "Potions", Items.BREWING_STAND, "Normal potions and brewing stands work. Off = medication replaces them"),
        CHRISTMAS(Group.WORLD, "kerstwacht", "Kerstwacht", ModItems.KERSTCADEAU, "The Christmas event. By the calendar = 24 December to 6 January"),
        DROP_COUNT(Group.WORLD, "supplyDropCount", "Supply drop", ModItems.RARE_SUPPLY_CRATE, "Crates in one supply drop", 1, 20, 1, 5, " crates"),
        DROP_MIN(Group.WORLD, "supplyDropMinRadius", "Drop: nearest", Items.COMPASS, "How close to the world spawn crates can land", 0, 10_000, 50, 500, " blocks"),
        DROP_MAX(Group.WORLD, "supplyDropMaxRadius", "Drop: furthest", Items.MAP, "How far from the world spawn crates can land", 1, 10_000, 50, 500, " blocks"),
        DROP_FUZZ(Group.WORLD, "supplyDropAnnounceFuzz", "Drop: hint", Items.SPYGLASS, "The chat rounds the place to this many blocks", 1, 1000, 10, 50, " blocks");

        /** The values of the only setting that is a word. */
        private static final List<String> CHOICES = List.of("auto", "on", "off");

        final Group group;
        final String key, title, explain, unit;
        final Item icon;
        final double min, max, small, big;
        /** What has to happen in the running world after a change, or null when the mod reads the setting every time. */
        final Consumer<MinecraftServer> apply;

        Setting(Group group, String key, String title, Item icon, String explain) { this(group, key, title, icon, explain, null); }

        Setting(Group group, String key, String title, Item icon, String explain, Consumer<MinecraftServer> apply) {
            this(group, key, title, icon, explain, 0, 0, 0, 0, "", apply);
        }

        Setting(Group group, String key, String title, Item icon, String explain, double min, double max, double small, double big, String unit) {
            this(group, key, title, icon, explain, min, max, small, big, unit, null);
        }

        Setting(Group group, String key, String title, Item icon, String explain, double min, double max, double small, double big, String unit, Consumer<MinecraftServer> apply) {
            this.group = group;
            this.key = key;
            this.title = title;
            this.icon = icon;
            this.explain = explain;
            this.min = min;
            this.max = max;
            this.small = small;
            this.big = big;
            this.unit = unit;
            // The bonus per tier sits on the players: hand it out again.
            this.apply = group == Group.PLAYERS && max > 0 ? s -> s.getPlayerList().getPlayers().forEach(Career::applyStats) : apply;
        }

        static Setting byKey(String key) {
            for (Setting s : values()) if (s.key.equals(key)) return s;
            return null;
        }

        static List<Setting> in(Group g) {
            List<Setting> out = new ArrayList<>();
            for (Setting s : values()) if (s.group == g) out.add(s);
            return out;
        }

        boolean isNumber() { return max > 0; }

        /** The setting says what is forbidden, the menu what is allowed: On here is false in the file. */
        private boolean inverted() { return this == POTIONS; }

        /** Whether a switch shows as on in the menu. */
        boolean isOn(Object v) { return v instanceof Boolean b && b != inverted(); }

        boolean isChoice() { return Config.value(key) instanceof String; }

        String text(Object v) {
            if (v instanceof Boolean) return isOn(v) ? "On" : "Off";
            if (v instanceof Number n) return plain(n.doubleValue()) + unit;
            return switch (word(v)) { case "on" -> "Always on"; case "off" -> "Off"; default -> "By the calendar"; };
        }

        private static String word(Object v) {
            String w = String.valueOf(v).toLowerCase(Locale.ROOT);
            return CHOICES.contains(w) ? w : CHOICES.getFirst();
        }

        /** What a click changes a switch to. */
        Object next(Object v) { return v instanceof Boolean b ? (Object) !b : CHOICES.get((CHOICES.indexOf(word(v)) + 1) % CHOICES.size()); }

        void flip(ServerPlayer op) {
            if (isNumber()) return;
            Object old = Config.value(key), to = next(old);
            save(op, to);
            log(op, title + ": " + text(old) + " -> " + text(to));
        }

        void save(ServerPlayer op, Object v) {
            if (!Config.set(key, v)) say(op, "This couldn't be saved in config/hospimc.json, so it only lasts until the server restarts.");
            if (apply != null) apply.accept(op.level().getServer());
        }
    }

    private static void phantoms(MinecraftServer server) { server.getGameRules().set(GameRules.SPAWN_PHANTOMS, !Config.get().disablePhantoms, server); }
}
