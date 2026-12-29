package nl.hospimc.menu;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import nl.hospimc.career.Career;
import nl.hospimc.career.Wallet;
import nl.hospimc.gear.Gear;
import nl.hospimc.helper.HelperType;
import nl.hospimc.helper.Helpers;
import nl.hospimc.helper.Students;
import nl.hospimc.item.TrinketItem;
import nl.hospimc.registry.ModBlocks;
import nl.hospimc.registry.ModItems;
import nl.hospimc.world.Calls;
import nl.hospimc.world.Claims;
import nl.hospimc.world.EventItOutage;
import nl.hospimc.world.Hospital;
import nl.hospimc.world.MugRide;
import nl.hospimc.world.MugRide.Ride;
import nl.hospimc.world.Rampenplan;
import nl.hospimc.world.StaffNoise;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Spoedbord menu: how calls work, your running call (click to abandon); below that a row with today's calls, the helpers you can hire, the rides to a call and your colleagues' calls (click to join). */
public class SpoedbordMenu extends ButtonMenu {
    private static final int[] OFFER_COLS = {9, 10, 11, 12, 13, 14, 15, 16, 17};
    private static final int RAMPENPLAN = 4, REFRESH = 7;
    private static final int HELPER_INFO = 18;
    private static final int[] HELPER_COLS = {20, 22, 24, 26};
    private static final int RIDE = 27, MUG = 29, HELICOPTER = 33;
    private static final int[] JOIN_COLS = {30, 31, 32, 35};
    private final ServerPlayer viewer;
    /** The Code Zwart they clicked on without a team. */
    private Calls.Offer confirmAlone;
    /** During an IT-storing: the calls behind the nonsense, in the order of the buttons. */
    private List<Calls.Offer> blind;
    /** The calls behind the buttons, as shown: a colleague may have taken one or asked for new ones since. */
    private List<Calls.Offer> shown = List.of();
    /** The calls behind the join buttons, as shown. */
    private List<Calls.MapCall> joinable = List.of();
    private boolean confirmAbandon, confirmGiveUp, confirmRampenplan, confirmRefresh;
    /** The ride button that was just refused and why. It's shown on the button, because the menu covers messages above the hotbar. */
    private int refusedRide = -1;
    private String refusal;

    public SpoedbordMenu(int id, Inventory inv, ServerPlayer viewer, BlockPos pos) {
        super(MenuType.GENERIC_9x4, id, inv, new SimpleContainer(0), 4, 0, 4, pos, ModBlocks.SPOEDBORD);
        this.viewer = viewer;
        refreshIcons();
    }

    @Override
    protected void refreshIcons() {
        for (int i = 0; i < icons.getContainerSize(); i++) icons.setItem(i, icon(Items.STAINED_GLASS_PANE.gray(), Component.literal(" "), List.of(), false));
        List<Component> how = new ArrayList<>();
        how.add(line("1. Take a call. 2. Walk or ride to the smoke.", ChatFormatting.GRAY));
        how.add(line("3. Treat the patients, beat the mini-boss.", ChatFormatting.GRAY));
        how.add(line("4. Grab the loot. The ride home is free.", ChatFormatting.GRAY));
        how.add(Component.empty());
        how.add(line("Calls pay in loot: Ereloonnota's (" + Wallet.format(Calls.NOTA_EUROS) + " each),", ChatFormatting.GOLD));
        how.add(line("Casusverslagen (XP), klevertjes, key items...", ChatFormatting.GOLD));
        how.add(line("It only counts once you're back inside your", ChatFormatting.GOLD));
        how.add(line("hospital. Die, and it's on the floor for anyone.", ChatFormatting.RED));
        UUID own = Claims.hospitalOf(viewer);
        if (own != null) {
            int most = Hospital.tier(own).calls;
            how.add(Component.empty());
            how.add(line("Your " + Hospital.tier(own).prefix + " can run " + most + (most == 1 ? " call at a time." : " calls at the same time."), ChatFormatting.AQUA));
            how.add(line("It gets " + Hospital.tier(own).dailyCalls + " new calls a day, plus one Code Zwart.", ChatFormatting.AQUA));
        }
        icons.setItem(0, icon(Items.BELL, Component.literal("🚑 Spoedbord").withStyle(ChatFormatting.RED), how, false));

        UUID h = Claims.hospitalOf(viewer);
        if (h == null) {
            icons.setItem(4, icon(Items.BARRIER, Component.literal("No hospital").withStyle(ChatFormatting.RED),
                    List.of(line("Calls go out from your hospital. Get invited to one,", ChatFormatting.GRAY),
                            line("or open your own praktijk at a Reception Desk.", ChatFormatting.GRAY)), false));
            return;
        }
        boolean er = Calls.hasSpoedarts(h);
        List<Component> doc = new ArrayList<>();
        if (Calls.hasTraumaCenter(h)) {
            doc.add(line("On duty: all calls, with modifiers,", ChatFormatting.GREEN));
            doc.add(line("up to Oranje, Rood and Code Zwart (rank permitting).", ChatFormatting.GREEN));
        } else if (er) {
            doc.add(line("On duty: calls with modifiers, up to Oranje.", ChatFormatting.GREEN));
            doc.add(line("Expand the " + nl.hospimc.world.Rooms.Room.EMERGENCY.displayName + " to level III", ChatFormatting.GRAY));
            doc.add(line("for Rood and Code Zwart calls.", ChatFormatting.GRAY));
        } else {
            doc.add(line("Nobody on duty: only routine Groen and Geel calls.", ChatFormatting.GOLD));
            doc.add(line("Expand the " + nl.hospimc.world.Rooms.Room.EMERGENCY.displayName + " to level II", ChatFormatting.GRAY));
            doc.add(line("and a Spoedarts takes post here: modifiers and Oranje;", ChatFormatting.GRAY));
            doc.add(line("level III: Rood and Code Zwart.", ChatFormatting.GRAY));
        }
        icons.setItem(1, icon(er ? ModItems.STETHOSCOPE : Items.BARRIER, Component.literal(er ? "🩺 Spoedarts on duty" : "🩺 No Spoedarts")
                .withStyle(er ? ChatFormatting.GREEN : ChatFormatting.GRAY), doc, false));
        String status = Calls.statusLine(viewer);
        if (status != null) {
            List<Component> lore = new ArrayList<>();
            lore.add(line(status, ChatFormatting.AQUA));
            lore.add(Component.empty());
            if (Calls.canAbandon(viewer)) lore.add(confirmAbandon ? line(!Helpers.isWorking(viewer) ? "⚠ Click again to really abandon the call"
                    : "⚠ Click again to really abandon the call (helpers keep the euros)", ChatFormatting.RED) : line("Click: abandon the call", ChatFormatting.DARK_GRAY));
            icons.setItem(8, icon(Items.RECOVERY_COMPASS, Component.literal("📟 Running call").withStyle(ChatFormatting.AQUA), lore, true));
        }
        joinable = Calls.joinable(viewer);
        for (int i = 0; i < JOIN_COLS.length && i < joinable.size(); i++) icons.setItem(JOIN_COLS[i], joinIcon(joinable.get(i)));
        if (EventItOutage.at(h)) {
            if (blind == null) blind = EventItOutage.shuffled(viewer, h);
            for (int i = 0; i < OFFER_COLS.length && i < blind.size(); i++) icons.setItem(OFFER_COLS[i], blindIcon());
        } else {
            blind = null;
            shown = List.copyOf(Calls.offers(h));
            for (int i = 0; i < OFFER_COLS.length && i < shown.size(); i++) icons.setItem(OFFER_COLS[i], offerIcon(shown.get(i)));
        }
        if (Calls.refreshesPerDay() > 0) icons.setItem(REFRESH, refreshIcon(h));
        icons.setItem(RAMPENPLAN, rampenplanIcon(h));
        icons.setItem(HELPER_INFO, icon(Items.NAME_TAG, Component.literal("🤝 Hire a helper").withStyle(ChatFormatting.AQUA), List.of(
                line("Short on colleagues? Book one before you take a call.", ChatFormatting.GRAY),
                line("One per player, for one call. If they die, your euros are gone.", ChatFormatting.GRAY),
                line("They fight patients, never other players.", ChatFormatting.GRAY),
                Component.empty(),
                line("Only for teams of 1 or 2. If a third colleague shows up,", ChatFormatting.GOLD),
                line("helpers go home and you get your euros back.", ChatFormatting.GOLD),
                Component.empty(),
                line("Code Zwart on your own? Then bring up to " + Helpers.MAX_ZWART + ",", ChatFormatting.LIGHT_PURPLE),
                line("one of each. They bring better gear, too.", ChatFormatting.LIGHT_PURPLE)), false));
        for (HelperType t : HelperType.values()) icons.setItem(HELPER_COLS[t.ordinal()], helperIcon(t));
        icons.setItem(RIDE, bestRideIcon());
        icons.setItem(MUG, rideIcon(Ride.MUG));
        icons.setItem(HELICOPTER, rideIcon(Ride.HELICOPTER));
        if (refusedRide >= 0) icons.setItem(refusedRide, icon(Items.BARRIER, Component.literal("✖ " + refusal).withStyle(ChatFormatting.RED),
                List.of(line("Click to try again", ChatFormatting.DARK_GRAY)), false));
    }

    /** Swaps the waiting calls for new ones, a few times a day. */
    private ItemStack refreshIcon(UUID h) {
        String why = Calls.refreshBlocker(viewer);
        int left = Calls.refreshesLeft(h);
        List<Component> lore = new ArrayList<>();
        lore.add(line("Nothing you like? Call dispatch and complain.", ChatFormatting.GRAY));
        lore.add(line("All waiting calls are swapped for a full new set.", ChatFormatting.GRAY));
        lore.add(line("Running calls and today's Code Zwart stay.", ChatFormatting.GRAY));
        lore.add(line("Left today: " + left + " of " + Calls.refreshesPerDay() + ", for the whole hospital", ChatFormatting.GOLD));
        lore.add(Component.empty());
        lore.add(why != null ? line("✖ " + why, ChatFormatting.RED) : confirmRefresh ? line("⚠ Click again: these calls are gone for everyone", ChatFormatting.RED)
                : line("▶ Click to ask for other calls", ChatFormatting.YELLOW));
        return icon(ModItems.PAGER, Component.literal("🔄 Other calls, please").withStyle(why == null ? ChatFormatting.YELLOW : ChatFormatting.GRAY), lore, false);
    }

    /** A call colleagues are on. */
    private ItemStack joinIcon(Calls.MapCall c) {
        String why = Calls.leaveBlocker(viewer);
        List<Component> lore = new ArrayList<>();
        lore.add(line(Calls.describe(viewer, c), ChatFormatting.AQUA));
        lore.add(line("Team: " + Calls.teamNames(c), ChatFormatting.GRAY));
        lore.add(Component.empty());
        lore.add(why != null ? line("✖ " + why, ChatFormatting.RED)
                : line(Calls.onCall(viewer) ? "▶ Click to leave your own call and join this one" : "▶ Click to join them", ChatFormatting.YELLOW));
        return icon(Items.COMPASS, Component.literal("👥 Your colleagues' call").withStyle(why == null ? ChatFormatting.AQUA : ChatFormatting.GRAY), lore, why == null);
    }

    private ItemStack blindIcon() {
        return icon(Items.STRUCTURE_VOID, Component.literal("☎ " + EventItOutage.error(viewer.getRandom())).withStyle(ChatFormatting.GREEN), List.of(
                line("The system is down. This is a call, that's all we know.", ChatFormatting.GRAY),
                line("You find out what it is once you've taken it.", ChatFormatting.GRAY),
                line("Nothing above your rank, and no Code Zwart.", ChatFormatting.GRAY),
                line("+" + EventItOutage.BONUS + "% on invoices and the extraction bonus", ChatFormatting.GOLD),
                Component.empty(),
                line("▶ Click to take it blind (members within 16 blocks come along)", ChatFormatting.YELLOW)), true);
    }

    private ItemStack rampenplanIcon(UUID h) {
        List<Component> lore = new ArrayList<>();
        String running = Rampenplan.statusLine(h);
        if (running != null) {
            lore.add(line(running, ChatFormatting.AQUA));
            lore.add(Component.empty());
            lore.add(confirmRampenplan ? line("⚠ Click again to really give up", ChatFormatting.RED) : line("Click: give up", ChatFormatting.DARK_GRAY));
            return icon(Items.GOAT_HORN, Component.literal("🚨 Rampenplan").withStyle(ChatFormatting.RED), lore, true);
        }
        lore.add(line("This time the patients come to you:", ChatFormatting.GRAY));
        lore.add(line(Rampenplan.waves(h) + " waves, then the minister.", ChatFormatting.GRAY));
        lore.add(line("Keep them off the desk.", ChatFormatting.GRAY));
        if (!Rampenplan.isOffered(h)) {
            lore.add(Component.empty());
            lore.add(line("Not today. Some days it's on the board.", ChatFormatting.DARK_GRAY));
            return icon(Items.GOAT_HORN, Component.literal("Rampenplan").withStyle(ChatFormatting.GRAY), lore, false);
        }
        lore.add(line("Win: " + Wallet.format(Rampenplan.subsidy(h)) + " for the kas and", ChatFormatting.GOLD));
        lore.add(line(Rampenplan.reports(h) + " Casusverslagen per defender.", ChatFormatting.GOLD));
        lore.add(line("Lose: no reward, that's all.", ChatFormatting.GRAY));
        lore.add(line("Only today, and only once.", ChatFormatting.GRAY));
        lore.add(Component.empty());
        String why = Rampenplan.blocker(viewer);
        lore.add(why != null ? line("✖ " + why, ChatFormatting.RED) : confirmRampenplan ? line("⚠ Click again: they WILL come", ChatFormatting.RED)
                : line("▶ Click to start it", ChatFormatting.YELLOW));
        return icon(Items.GOAT_HORN, Component.literal("🚨 RAMPENPLAN").withStyle(why == null ? ChatFormatting.RED : ChatFormatting.GRAY), lore, why == null);
    }

    /** Calls whichever ride suits best, for who doesn't care which one. */
    private ItemStack bestRideIcon() {
        Ride r = MugRide.best(viewer);
        boolean called = MugRide.called(viewer, r);
        String why = called ? null : MugRide.blocker(viewer, r);
        return icon(Items.MAP, Component.literal("🚨 Ride to the call").withStyle(why == null ? ChatFormatting.AQUA : ChatFormatting.GRAY), List.of(
                line("Don't feel like walking? Take a call, then call a ride.", ChatFormatting.GRAY),
                line("It leaves after " + MugRide.WAIT_TICKS / 20 + " seconds with every colleague within " + MugRide.NEAR + " blocks,", ChatFormatting.GRAY),
                line("helpers too. Sneak or walk away to stay here.", ChatFormatting.GRAY),
                line("It stops just outside the zone.", ChatFormatting.GRAY),
                Component.empty(),
                line("Get hit while you wait and you miss it.", ChatFormatting.GOLD),
                line("The ride home is free, once the call is cleared.", ChatFormatting.GREEN),
                Component.empty(),
                called ? line("✔ On its way. Click to cancel (nothing paid yet)", ChatFormatting.GREEN)
                        : why != null ? line("✖ " + why, ChatFormatting.RED)
                        : line(r == Ride.HELICOPTER ? "▶ Click to call the helicopter (free)"
                        : "▶ Click to call the MUG (" + Wallet.format(MugRide.price(viewer, r)) + ")", ChatFormatting.YELLOW)), why == null);
    }

    private ItemStack rideIcon(Ride r) {
        boolean mug = r == Ride.MUG, called = MugRide.called(viewer, r);
        String why = called ? null : MugRide.blocker(viewer, r);
        List<Component> lore = new ArrayList<>();
        if (mug) {
            lore.add(line("Lights on, siren on, seatbelts optional.", ChatFormatting.GRAY));
            lore.add(line("Price: " + Wallet.format(MugRide.PRICE) + ", Code Zwart " + Wallet.format(MugRide.PRICE_ZWART), ChatFormatting.GOLD));
            lore.add(line("Once for the whole team, from the wallet of whoever calls it", ChatFormatting.GOLD));
            if (Gear.has(viewer, TrinketItem.Perk.PARKING_CARD)) lore.add(line("Half price: your Parkeerkaart Personeel", ChatFormatting.GREEN));
        } else {
            lore.add(line("The pilot was bored anyway.", ChatFormatting.GRAY));
            lore.add(line("Free, one flight per in-game day for your hospital", ChatFormatting.GOLD));
        }
        lore.add(Component.empty());
        lore.add(called ? line("✔ On its way. Click to cancel (nothing paid yet)", ChatFormatting.GREEN)
                : why == null ? line("▶ Click to call it" + (mug ? " (" + Wallet.format(MugRide.price(viewer, r)) + ")" : ""), ChatFormatting.YELLOW)
                : line("✖ " + why, ChatFormatting.RED));
        return icon(mug ? Items.MINECART : Items.END_ROD, Component.literal(mug ? "🚑 MUG" : "🚁 MUG helicopter")
                .withStyle(why == null ? ChatFormatting.YELLOW : ChatFormatting.GRAY), lore, why == null);
    }

    private ItemStack studentIcon() {
        HelperType t = HelperType.STAGIAIR;
        boolean out = Students.isOut(viewer), signed = Students.signed(viewer);
        String lying = Students.lyingAt(viewer), why = out || signed ? null : Students.blocker(viewer);
        List<Component> lore = new ArrayList<>();
        for (String s : t.description) lore.add(line(s, ChatFormatting.GRAY));
        lore.add(line("Price: free. Students don't get paid.", ChatFormatting.GOLD));
        lore.add(line("Comes on top of a helper, in any size of team.", ChatFormatting.GOLD));
        lore.add(Component.empty());
        if (lying != null) {
            lore.add(line("💫 Fainted at " + lying, ChatFormatting.YELLOW));
            lore.add(confirmGiveUp ? line("⚠ Click again: the faculty collects them, the bag is LOST", ChatFormatting.RED)
                    : line("Can't get there? Click to let the faculty collect them", ChatFormatting.DARK_GRAY));
        } else lore.add(out ? line("✔ Out with you right now", ChatFormatting.GREEN)
                : signed ? line("✔ Comes along on every call. Click to leave them home", ChatFormatting.GREEN)
                : why == null ? line("▶ Click to sign their internship papers", ChatFormatting.YELLOW) : line("✖ " + why, ChatFormatting.RED));
        if (signed && !out && Students.blocker(viewer) != null) lore.add(line("Not today: " + Students.blocker(viewer), ChatFormatting.GOLD));
        return icon(t.icon.get(), Component.literal(t.displayName).withStyle(why == null ? t.color : ChatFormatting.GRAY), lore, out || signed);
    }

    private ItemStack helperIcon(HelperType t) {
        if (t == HelperType.STAGIAIR) return studentIcon();
        int place = Helpers.bookedPlace(viewer, t);
        boolean booked = place >= 0, working = Helpers.isWorking(viewer, t);
        String why = booked || working ? null : Helpers.blocker(viewer, t);
        List<Component> lore = new ArrayList<>();
        for (String s : t.description) lore.add(line(s, ChatFormatting.GRAY));
        lore.add(line("Price: " + Wallet.format(t.euros) + ", from your own wallet", ChatFormatting.GOLD));
        lore.add(Component.empty());
        lore.add(working ? line("✔ On a call with you right now", ChatFormatting.GREEN)
                : booked ? line("✔ Booked for your next " + (place == 0 ? "call" : "Code Zwart") + ". Click to cancel (euros back)", ChatFormatting.GREEN)
                : why == null ? line("▶ Click to book for your next " + (Helpers.booked(viewer) == 0 ? "call" : "Code Zwart"), ChatFormatting.YELLOW) : line("✖ " + why, ChatFormatting.RED));
        return icon(t.icon.get(), Component.literal(t.displayName).withStyle(why == null ? t.color : ChatFormatting.GRAY), lore, booked || working);
    }

    private static Item iconFor(Calls.Triage t) {
        return switch (t) {
            case GROEN -> Items.SLIME_BALL;
            case GEEL -> Items.GLOWSTONE_DUST;
            case ORANJE -> Items.BLAZE_POWDER;
            case ROOD -> Items.REDSTONE;
            case ZWART -> Items.WITHER_SKELETON_SKULL;
        };
    }

    private ItemStack offerIcon(Calls.Offer o) {
        String why = Calls.takeBlocker(viewer, o);
        List<Component> lore = new ArrayList<>();
        if (o.dungeon() != null) {
            lore.add(line(o.dungeon().displayName + " (" + o.dungeon().where + ")", ChatFormatting.WHITE));
            lore.add(line(o.dungeon().description, ChatFormatting.GRAY));
            lore.add(line("Where: the nearest one in " + o.dungeon().dimensionName() + ". Locked for everybody without this call", ChatFormatting.AQUA));
            lore.add(line("Needs a huisarts or specialist to lead it", ChatFormatting.DARK_PURPLE));
            lore.add(line("Made for a team of " + Calls.ZWART_CREW + ", or one doctor with " + Helpers.MAX_ZWART + " helpers", ChatFormatting.LIGHT_PURPLE));
        } else {
            lore.add(line(o.modifier().displayName, ChatFormatting.WHITE));
            lore.add(line(o.modifier().description, ChatFormatting.GRAY));
            lore.add(line("Where: " + o.triage().minDist + "-" + o.triage().maxDist + " blocks " + Calls.bearingText(o.bearing()), ChatFormatting.AQUA));
        }
        if (o.rewardPct() > 0) lore.add(line("+" + o.rewardPct() + "% on invoices and the extraction bonus", ChatFormatting.GOLD));
        lore.add(Component.empty());
        lore.add(line("Patients to treat: " + o.patients(1) + ", then a mini-boss", ChatFormatting.GRAY));
        lore.add(line("Patients are " + Math.round(o.triage().hpMult * 100) + "% tough, hit " + Math.round(o.triage().dmgMult * 100) + "% as hard", ChatFormatting.GRAY));
        lore.add(line("Extraction bonus: " + Wallet.format(o.triage().extractEuros * (100 + o.rewardPct()) / 100), ChatFormatting.GOLD));
        if (Calls.isHuisarts(viewer)) lore.add(line("🏠 Huisbezoek bonus: +" + Calls.HUISBEZOEK_EXTRACT_PCT + "% extraction bonus, +"
                + Calls.HUISBEZOEK_NOTA_PCT + "% invoice drops", ChatFormatting.DARK_GREEN));
        if (nl.hospimc.world.Rooms.working(Claims.hospitalOf(viewer), nl.hospimc.world.Rooms.Room.RADIOLOGY) >= 2) {
            lore.add(line("Mini-boss (Radiologisch technoloog's scan): " + o.actualBoss().name(), ChatFormatting.LIGHT_PURPLE));
            lore.add(line("  " + o.boss().quote(), ChatFormatting.DARK_GRAY));
        } else {
            lore.add(line("Mini-boss: ??? (no Radiologisch technoloog to do the scan)", ChatFormatting.DARK_GRAY));
        }
        lore.add(line("Career XP: " + o.triage().patientXp + " per patient, " + o.triage().clearXp + " for the mini-boss", ChatFormatting.GREEN));
        lore.add(line("Mini-boss loot: ~" + o.triage().bossNotas + " Ereloonnota's, " + o.triage().bossReports + " Casusverslagen", ChatFormatting.GOLD));
        lore.add(Component.empty());
        String alone = why == null ? Calls.aloneWarning(viewer, o) : null;
        if (alone != null) lore.add(line("⚠ " + alone + ". That usually ends on a stretcher.", ChatFormatting.RED));
        lore.add(alone != null && o == confirmAlone ? line("⚠ Click again to go anyway", ChatFormatting.RED)
                : why == null ? line("▶ Click to take the call (" + (Calls.onCall(viewer) ? "you leave the one you're on)" : "free colleagues within 16 blocks come along)"), ChatFormatting.YELLOW) : line("✖ " + why, ChatFormatting.RED));
        if (o.dungeon() != null) lore.add(line("Loot: chance at an ultimate weapon and a RIZIV Number", ChatFormatting.LIGHT_PURPLE));
        return icon(iconFor(o.triage()), Component.literal(o.title()).withStyle(why == null ? o.triage().color : ChatFormatting.GRAY), lore, why == null);
    }

    @Override
    protected void onButton(int column, ServerPlayer player) {
        refusedRide = -1;
        Calls.Offer warned = confirmAlone;
        confirmAlone = null;
        if (column == 8 && Calls.canAbandon(player)) {
            if (confirmAbandon) {
                Calls.abandon(player);
                confirmAbandon = false;
            } else confirmAbandon = true;
            return;
        }
        confirmAbandon = false;
        if (column != RAMPENPLAN) confirmRampenplan = false;
        boolean sure = confirmRefresh;
        confirmRefresh = false;
        if (column == HELPER_COLS[HelperType.STAGIAIR.ordinal()] && Claims.hospitalOf(player) != null) {
            if (Students.lyingAt(player) == null) Students.toggle(player);
            else if (confirmGiveUp) Students.giveUp(player);
            confirmGiveUp = !confirmGiveUp && Students.lyingAt(player) != null;
            return;
        }
        confirmGiveUp = false;
        UUID h = Claims.hospitalOf(player);
        if (h == null) return;
        if (column == REFRESH) {
            if (Calls.refreshBlocker(player) != null) return;   // the button says why
            // Somebody else changed the board: let them see that first.
            if (!sure || !shown.equals(Calls.offers(h))) confirmRefresh = true;
            else if (Calls.refresh(player) && !StaffNoise.quiet(h)) player.level().playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 0.6f, 1.4f);
            return;
        }
        if (column == RAMPENPLAN && (Rampenplan.isRunning(h) || Rampenplan.blocker(player) == null)) {
            if (!confirmRampenplan) {
                confirmRampenplan = true;
                return;
            }
            confirmRampenplan = false;
            if (Rampenplan.isRunning(h)) Rampenplan.giveUp(player);
            else if (Rampenplan.start(player)) player.closeContainer();
            return;
        }
        for (HelperType t : HelperType.values()) if (HELPER_COLS[t.ordinal()] == column) {
            Helpers.toggle(player, t);
            return;
        }
        for (int i = 0; i < JOIN_COLS.length && i < joinable.size(); i++) if (JOIN_COLS[i] == column) {
            Calls.join(player, joinable.get(i).id());
            return;
        }
        if (column == RIDE || column == MUG || column == HELICOPTER) {
            Ride ride = column == RIDE ? MugRide.best(player) : column == MUG ? Ride.MUG : Ride.HELICOPTER;
            refusal = MugRide.toggle(player, ride, pos);
            if (refusal != null) {
                refusedRide = column;
                if (!StaffNoise.quiet(h)) player.level().playSound(null, player.blockPosition(), SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.6f, 1f);
            } else if (MugRide.called(player, ride)) player.closeContainer();
            return;
        }
        if (blind != null) {   // what they see is nonsense, also if the system came back a moment ago
            for (int i = 0; i < OFFER_COLS.length && i < blind.size(); i++) if (OFFER_COLS[i] == column && EventItOutage.at(h)) {
                EventItOutage.take(player, h, blind.get(i));
                break;
            }
            blind = null;
            return;
        }
        List<Calls.Offer> offers = shown;
        for (int i = 0; i < OFFER_COLS.length && i < offers.size(); i++) if (OFFER_COLS[i] == column) {
            if (!Calls.offers(h).contains(offers.get(i))) return;   // gone in the meantime; they get to see what's there now
            if (offers.get(i) != warned && Calls.takeBlocker(player, offers.get(i)) == null && Calls.aloneWarning(player, offers.get(i)) != null) {
                confirmAlone = offers.get(i);
                return;
            }
            // The menu stays open for a ride, unless this call can't be reached by one.
            if (Calls.take(player, offers.get(i)) && Calls.rideCall(player).dim() != player.level().dimension()) player.closeContainer();
            return;
        }
    }
}
