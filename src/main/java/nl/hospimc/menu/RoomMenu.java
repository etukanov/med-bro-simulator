package nl.hospimc.menu;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Items;
import nl.hospimc.block.DeskBlockEntity;
import nl.hospimc.block.RoomBlock;
import nl.hospimc.registry.ModItems;
import nl.hospimc.world.Burnout;
import nl.hospimc.world.Bijscholing;
import nl.hospimc.world.Claims;
import nl.hospimc.world.Hospital;
import nl.hospimc.world.Paaz;
import nl.hospimc.world.Pandemic;
import nl.hospimc.world.Rooms;
import nl.hospimc.world.Rooms.Room;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Room block menu: status and requirements, and (Lab) brew vaccines.
 * Shop rooms get extra rows: the Pharmacy two "Kopen" rows (consumables and medication), the Facturation department a "Terugbetaling" (trade-in)
 * row (its last button sells an old weapon, armor, a trinket or medication, which you choose by clicking it in your inventory) a "Kopen" row and a row of metals (iron, gold, diamonds). Everything is paid from your euro wallet.
 * The Lecture Hall has a row to pick your gear (or click it in your inventory) and a row of Bijscholing courses for it.
 */
public class RoomMenu extends ButtonMenu {
    private final ServerPlayer viewer;
    private final UUID owner;
    private final Room room;
    private int ticks;
    private boolean shiftClick;
    /** The item in the player's inventory that was clicked: courses go on it (Lecture Hall) or it is up for sale (Facturation). */
    private net.minecraft.world.item.ItemStack chosen = net.minecraft.world.item.ItemStack.EMPTY;

    public RoomMenu(int id, Inventory inv, ServerPlayer viewer, UUID owner, Room room, BlockPos pos, net.minecraft.world.level.block.Block block) {
        super(menuType(room), id, inv, new SimpleContainer(0), rows(room), 0, rows(room), pos, block);
        this.viewer = viewer;
        this.owner = owner;
        this.room = room;
        refreshIcons();
    }

    private static int rows(Room room) {
        return room == Room.FACTURATIE ? 4 : room == Room.PHARMACY || room == Room.LECTURE_HALL ? 3 : 1;
    }

    private static MenuType<?> menuType(Room room) {
        return switch (rows(room)) {
            case 4 -> MenuType.GENERIC_9x4;
            case 3 -> MenuType.GENERIC_9x3;
            case 2 -> MenuType.GENERIC_9x2;
            default -> MenuType.GENERIC_9x1;
        };
    }

    /** Facturation: the button that sells the chosen weapon, armor, trinket, backpack or medication, right after the trade-ins. */
    private static final int SELL = 17;
    /** Slot of the first trade-in (Facturation row 2) and of the first offer, after the row's label. */
    private static final int TRADE_IN_START = 10;
    /** Facturation: slot of the first metal (last row), after the row's label. */
    private static final int METAL_START = 28;
    private int offerStart() { return room == Room.FACTURATIE ? 19 : 10; }   // Pharmacy: offers fill rows 2 and 3

    private Container deskStorage() {
        DeskBlockEntity d = DeskBlockEntity.of(viewer.level().getServer(), owner);
        return d == null ? null : d.storage;
    }

    @Override
    protected void refreshIcons() {
        boolean built = Rooms.has(owner, room);
        boolean active = Rooms.active(owner, room);
        List<Component> lore = new ArrayList<>();
        lore.add(line(room.perk(Math.max(1, Rooms.level(owner, room))), ChatFormatting.GRAY));
        lore.add(Component.empty());
        if (!built) lore.add(line("✖ Not bought yet: buy it at the Reception Desk.", ChatFormatting.RED));
        lore.add(line("Needs within " + RoomBlock.RANGE + " blocks:", ChatFormatting.DARK_AQUA));
        int[] found = RoomBlock.countNeeds(viewer.level(), pos, room);
        List<Rooms.Need> needs = room.needs();
        for (int i = 0; i < needs.size(); i++) {
            Rooms.Need n = needs.get(i);
            boolean ok = found[i] >= n.count();
            lore.add(line((ok ? "✔ " : "✖ ") + n.count() + "× " + n.label() + " (" + Math.min(found[i], 99) + " found)", ok ? ChatFormatting.GREEN : ChatFormatting.RED));
        }
        lore.add(Component.empty());
        lore.add(active ? line("● Working", ChatFormatting.GREEN) : line("○ Not working (checked every 5 seconds)", ChatFormatting.GOLD));
        icons.setItem(0, icon(Items.BOOK, Component.literal(room.displayName).withStyle(active ? ChatFormatting.GREEN : ChatFormatting.GOLD), lore, active));
        for (int i = 1; i < 9 * rows(room); i++) icons.setItem(i, icon(Items.STAINED_GLASS_PANE.gray(), Component.literal(" "), List.of(), false));

        List<nl.hospimc.world.Shop.Offer> offers = offers();
        if (!offers.isEmpty()) {
            icons.setItem(8, walletIcon());
            List<Component> buyLore = new ArrayList<>();
            buyLore.add(line("Paid from your euro wallet.", ChatFormatting.GRAY));
            if (room == Room.FACTURATIE) buyLore.add(line(nl.hospimc.world.Shop.dailyLimit(owner) + " purchases per in-game day per hospital.", ChatFormatting.GRAY));
            icons.setItem(offerStart() - 1, icon(Items.EMERALD, Component.literal("🛒 Kopen →").withStyle(ChatFormatting.GREEN), buyLore, false));
            for (int i = 0; i < offers.size(); i++) icons.setItem(offerStart() + i, offerIcon(offers.get(i)));
        }
        if (room == Room.FACTURATIE) {
            List<Component> tl = new ArrayList<>();
            tl.add(line("Hand items in for euros. Klevertjes: no limit.", ChatFormatting.GRAY));
            tl.add(line("Ores, emeralds, rotten flesh and second-hand goods: " + nl.hospimc.career.Wallet.format(nl.hospimc.world.Shop.tradeLeft(viewer)) + " of "
                    + nl.hospimc.career.Wallet.format(nl.hospimc.world.Shop.TRADE_LIMIT) + " left for you today.", ChatFormatting.GRAY));
            tl.add(line("Click: hand in one batch. Shift-click: hand in all.", ChatFormatting.GRAY));
            int pct = nl.hospimc.career.Wallet.ereloonsupplementPct(nl.hospimc.career.Career.rank(viewer));
            tl.add(pct > 0 ? line("Your ereloonsupplement: +" + pct + "% on top", ChatFormatting.GOLD)
                    : line("Ereloonsupplement: only for huisartsen (+15%) and specialists (+25%)", ChatFormatting.DARK_GRAY));
            icons.setItem(TRADE_IN_START - 1, icon(ModItems.KLEVERTJE, Component.literal("💶 Terugbetaling →").withStyle(ChatFormatting.GOLD), tl, false));
            List<nl.hospimc.world.Shop.TradeIn> trades = nl.hospimc.world.Shop.TRADE_INS;
            for (int i = 0; i < trades.size(); i++) icons.setItem(TRADE_IN_START + i, tradeInIcon(trades.get(i)));
            icons.setItem(SELL, sellIcon());
            icons.setItem(METAL_START - 1, icon(Items.IRON_PICKAXE, Component.literal("⛏ Metals →").withStyle(ChatFormatting.AQUA), List.of(
                    line("For doctors who don't do night shifts underground.", ChatFormatting.DARK_GRAY),
                    line("Paid from your euro wallet, with a daily limit for each player.", ChatFormatting.GRAY),
                    line("Doesn't use up your hospital's purchases.", ChatFormatting.GRAY)), false));
            List<nl.hospimc.world.Shop.Metal> metals = nl.hospimc.world.Shop.METALS;
            for (int i = 0; i < metals.size(); i++) icons.setItem(METAL_START + i, metalIcon(metals.get(i)));
        }
        if (room == Room.LECTURE_HALL) lectureIcons();
        if (room == Room.LAB) {
            List<Component> vac = new ArrayList<>();
            vac.add(line("Takes from the desk storage: 3× Blood Sample, 2× Medical Textbook,", ChatFormatting.GRAY));
            vac.add(line("1× Adrenaline Shot, 4× ECTS Credit → 3 vaccines in the storage", ChatFormatting.GRAY));
            vac.add(line(Pandemic.active() ? "Click to brew" : "No pandemic right now", Pandemic.active() ? ChatFormatting.YELLOW : ChatFormatting.DARK_GRAY));
            icons.setItem(6, icon(ModItems.VACCINE, Component.literal("💉 Brew vaccine").withStyle(ChatFormatting.LIGHT_PURPLE), vac, false));
        }
        if (room == Room.PAAZ) paazIcons();
        if (room == Room.WAITING_ROOM) icons.setItem(TICKET, icon(ModItems.TICKET_MACHINE, Component.literal("🎫 Take a number").withStyle(ChatFormatting.AQUA), List.of(
                line("Even the staff has to wait.", ChatFormatting.GRAY), line("▶ Click, or sneak + right-click the machine with an empty hand", ChatFormatting.YELLOW)), false));
    }

    /** Waiting Room: the button that gives you a number. */
    private static final int TICKET = 4;

    /** PAAZ buttons: the couch, then the session (level II) or one button per diagnosis (level III). */
    private static final int COUCH = 2, SESSION = 4;

    private void paazIcons() {
        String why = Paaz.couchBlocker(viewer, owner, pos);
        icons.setItem(COUCH, icon(ModItems.PAAZ_COUCH, Component.literal("🛋 Lie down").withStyle(why == null ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GRAY), List.of(
                line("Five seconds of crying clears your burnout. Free.", ChatFormatting.GRAY),
                line("Your burnout: " + Burnout.statusText(viewer), ChatFormatting.GRAY),
                Component.empty(),
                why == null ? line("▶ Click to lie down", ChatFormatting.YELLOW) : line("✖ " + why, ChatFormatting.RED)), false));
        boolean choice = Rooms.working(owner, Room.PAAZ) >= 3;
        String no = Paaz.sessionBlocker(viewer, owner, choice);
        Component action = no == null ? line("▶ Click for a session (" + nl.hospimc.career.Wallet.format(Paaz.SESSION_EUROS) + ")", ChatFormatting.YELLOW) : line("✖ " + no, ChatFormatting.RED);
        ChatFormatting color = no == null ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GRAY;
        if (!choice) {
            List<Component> lore = new ArrayList<>();
            lore.add(line("One of these, picked by the Psychiater, for " + Paaz.MINUTES + " minutes:", ChatFormatting.GRAY));
            for (Paaz.Diagnosis d : Paaz.Diagnosis.values()) lore.add(line("• " + d.displayName + " (" + d.effect + ")", ChatFormatting.GRAY));
            lore.add(line("Level III lets you choose.", ChatFormatting.DARK_AQUA));
            lore.add(Component.empty());
            lore.add(action);
            icons.setItem(SESSION, icon(Items.WRITABLE_BOOK, Component.literal("📋 Session with the Psychiater").withStyle(color), lore, false));
            return;
        }
        for (Paaz.Diagnosis d : Paaz.Diagnosis.values())
            icons.setItem(SESSION + d.ordinal(), icon(d.icon(), Component.literal("📋 Second opinion: " + d.displayName).withStyle(color), List.of(
                    line(d.effect + " (" + Paaz.MINUTES + " minutes)", ChatFormatting.GRAY),
                    line(d.joke, ChatFormatting.DARK_GRAY),
                    Component.empty(), action), false));
    }

    private void paazButton(int column, ServerPlayer player) {
        if (column == COUCH) {
            if (Paaz.couchBlocker(player, owner, pos) == null) player.closeContainer();
            Paaz.lieDown(player, owner, pos);
            return;
        }
        int i = column - SESSION;
        boolean choice = Rooms.working(owner, Room.PAAZ) >= 3;
        if (i < 0 || i >= (choice ? Paaz.Diagnosis.values().length : 1)) return;
        Paaz.session(player, owner, choice ? Paaz.Diagnosis.values()[i] : null);
        refreshIcons();
    }

    // ── Lecture Hall: Bijscholing ──

    private static final int WORN_START = 10, COURSE_START = 19;
    private static final net.minecraft.world.entity.EquipmentSlot[] WORN = {net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST,
            net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET,
            net.minecraft.world.entity.EquipmentSlot.MAINHAND, net.minecraft.world.entity.EquipmentSlot.OFFHAND};

    /** The chosen item, or empty once it has left the player's inventory. */
    private net.minecraft.world.item.ItemStack chosen() {
        if (!chosen.isEmpty()) {
            Inventory inv = viewer.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i) == chosen) return chosen;
        }
        return chosen = net.minecraft.world.item.ItemStack.EMPTY;
    }

    private void lectureIcons() {
        icons.setItem(7, icon(Items.EXPERIENCE_BOTTLE, Component.literal("🎓 Accreditatie: " + viewer.experienceLevel + " XP levels").withStyle(ChatFormatting.GREEN),
                List.of(line("The green bar: normal Minecraft XP, but with a certificate.", ChatFormatting.GRAY)), false));
        icons.setItem(8, walletIcon());
        icons.setItem(WORN_START - 1, icon(Items.ARMOR_STAND, Component.literal("🩺 Your gear →").withStyle(ChatFormatting.AQUA), List.of(
                line("Click what you wear or hold,", ChatFormatting.GRAY), line("or click any mod gear in your inventory below.", ChatFormatting.GRAY)), false));
        net.minecraft.world.item.ItemStack chosen = chosen();
        for (int i = 0; i < WORN.length; i++) {
            net.minecraft.world.item.ItemStack worn = viewer.getItemBySlot(WORN[i]);
            if (Bijscholing.isGear(worn)) icons.setItem(WORN_START + i, worn.copy());
        }
        List<Component> how = new ArrayList<>();
        how.add(line("Each click adds one level to the chosen item.", ChatFormatting.GRAY));
        how.add(line("Damage included. The ethics committee was on holiday.", ChatFormatting.DARK_GRAY));
        if (Rooms.level(owner, room) < 2) how.add(line("✖ Needs a level II Lecture Hall.", ChatFormatting.RED));
        icons.setItem(COURSE_START - 1, icon(Items.ENCHANTED_BOOK, Component.literal("📚 " + Bijscholing.NAME + " →").withStyle(ChatFormatting.LIGHT_PURPLE), how, false));
        if (chosen.isEmpty()) {
            icons.setItem(COURSE_START, icon(Items.PAPER, Component.literal("Choose a piece of gear first").withStyle(ChatFormatting.YELLOW), List.of(), false));
            return;
        }
        icons.setItem(WORN_START + 7, chosen.copy());
        List<Bijscholing.Course> courses = Bijscholing.coursesFor(chosen);
        if (courses.isEmpty()) icons.setItem(COURSE_START, icon(Items.PAPER, Component.literal("No courses for this item").withStyle(ChatFormatting.YELLOW),
                List.of(line("It never breaks and already knows everything.", ChatFormatting.GRAY)), false));
        for (int i = 0; i < courses.size(); i++) icons.setItem(COURSE_START + i, courseIcon(chosen, courses.get(i)));
    }

    private net.minecraft.world.item.ItemStack courseIcon(net.minecraft.world.item.ItemStack stack, Bijscholing.Course c) {
        int now = Bijscholing.level(viewer, stack, c), next = Math.min(now + 1, c.maxLevel);
        boolean done = now >= c.maxLevel;
        String why = Bijscholing.blocker(viewer, owner, stack, c);
        List<Component> lore = new ArrayList<>();
        lore.add(line(c.joke, ChatFormatting.DARK_GRAY));
        if (c.effect != null) lore.add(line(c.effect, ChatFormatting.AQUA));
        lore.add(line("For: " + stack.getHoverName().getString() + " (now level " + now + " of " + c.maxLevel + ")", ChatFormatting.GRAY));
        if (!done) lore.add(line("Price: " + nl.hospimc.career.Wallet.format(c.euros(next)) + " + " + c.xpLevels(next) + " XP levels", ChatFormatting.GOLD));
        lore.add(Component.empty());
        lore.add(done ? line("✔ " + why, ChatFormatting.GREEN) : why == null ? line("▶ Click to follow the course", ChatFormatting.YELLOW) : line("✖ " + why, ChatFormatting.RED));
        return icon(why == null || done ? Items.ENCHANTED_BOOK : Items.BOOK, net.minecraft.world.item.enchantment.Enchantment.getFullname(c.holder(viewer), next).copy()
                .withStyle(done ? ChatFormatting.GREEN : why == null ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GRAY), lore, false);
    }

    private void onLectureButton(int column, ServerPlayer player) {
        if (column >= WORN_START && column < WORN_START + WORN.length) {
            net.minecraft.world.item.ItemStack worn = player.getItemBySlot(WORN[column - WORN_START]);
            if (Bijscholing.isGear(worn)) chosen = worn;
            return;
        }
        net.minecraft.world.item.ItemStack chosen = chosen();
        if (chosen.isEmpty()) return;
        List<Bijscholing.Course> courses = Bijscholing.coursesFor(chosen);
        int c = column - COURSE_START;
        if (c >= 0 && c < courses.size()) Bijscholing.follow(player, owner, chosen, courses.get(c));
    }

    private net.minecraft.world.item.ItemStack walletIcon() {
        int pct = nl.hospimc.career.Wallet.ereloonsupplementPct(nl.hospimc.career.Career.rank(viewer));
        List<Component> lore = new ArrayList<>();
        lore.add(line("Earn euros by handing in Mutualiteit klevertjes", ChatFormatting.GRAY));
        lore.add(line("(zombies drop them) to your receptionist or at Facturation.", ChatFormatting.GRAY));
        lore.add(pct > 0 ? line("Ereloonsupplement: +" + pct + "% on every trade-in", ChatFormatting.GOLD)
                : line("Ereloonsupplement: none yet (geconventioneerd)", ChatFormatting.DARK_GRAY));
        return icon(Items.GOLD_NUGGET, Component.literal("💶 Wallet: " + nl.hospimc.career.Wallet.format(nl.hospimc.career.Wallet.balance(viewer)))
                .withStyle(ChatFormatting.GOLD), lore, false);
    }

    private net.minecraft.world.item.ItemStack tradeInIcon(nl.hospimc.world.Shop.TradeIn t) {
        String why = nl.hospimc.world.Shop.tradeInBlocker(viewer, owner, t);
        int have = nl.hospimc.career.Career.countItem(viewer, t.item().get());
        int all = nl.hospimc.world.Shop.batches(viewer, t) * t.euros();
        int extra = nl.hospimc.career.Wallet.supplement(viewer, t.euros());
        List<Component> lore = new ArrayList<>();
        lore.add(line(t.count() + "× " + t.name() + " → " + nl.hospimc.career.Wallet.format(t.euros())
                + (extra > 0 ? " + " + nl.hospimc.career.Wallet.format(extra) + " supplement" : ""), ChatFormatting.GOLD));
        lore.add(line(t.joke(), ChatFormatting.DARK_GRAY));
        lore.add(Component.empty());
        lore.add(line("You carry " + have + " (hand in all: " + nl.hospimc.career.Wallet.format(all + nl.hospimc.career.Wallet.supplement(viewer, all)) + ")", ChatFormatting.GRAY));
        if (t.limited()) lore.add(line("Your daily limit: " + nl.hospimc.career.Wallet.format(nl.hospimc.world.Shop.tradeLeft(viewer)) + " of "
                + nl.hospimc.career.Wallet.format(nl.hospimc.world.Shop.TRADE_LIMIT) + " left", ChatFormatting.GRAY));
        lore.add(why == null ? line("▶ Click: hand in " + t.count() + "   ⇧ Shift-click: hand in all", ChatFormatting.YELLOW) : line("✖ " + why, ChatFormatting.RED));
        net.minecraft.world.item.ItemStack st = icon(t.item().get(), Component.literal("💶 Hand in " + t.count() + "× " + t.name())
                .withStyle(why == null ? ChatFormatting.GOLD : ChatFormatting.GRAY), lore, false);
        st.setCount(t.count());
        return st;
    }

    /** "Second-hand goods": how it works, or the chosen weapon, armor, trinket, backpack or medication with its price. */
    private net.minecraft.world.item.ItemStack sellIcon() {
        net.minecraft.world.item.ItemStack chosen = chosen();
        List<Component> lore = new ArrayList<>();
        if (chosen.isEmpty()) {
            lore.add(line("Click an old weapon, armor, trinket, backpack or medication", ChatFormatting.YELLOW));
            lore.add(line("in your inventory below to choose it.", ChatFormatting.YELLOW));
            for (nl.hospimc.item.GearTier t : nl.hospimc.item.GearTier.values()) {
                int euros = nl.hospimc.world.Shop.gearPrice(t);
                lore.add(line(t.label + ": " + (euros > 0 ? nl.hospimc.career.Wallet.format(euros) : "not for sale"), euros > 0 ? t.color : ChatFormatting.DARK_GRAY));
            }
            lore.add(line("Damaged weapons and armor pay less, down to half.", ChatFormatting.GRAY));
            lore.add(line("Armor that is cheap to make: Uncommon " + nl.hospimc.career.Wallet.format(nl.hospimc.world.Shop.cheapPrice(nl.hospimc.item.GearTier.UNCOMMON))
                    + ", Rare " + nl.hospimc.career.Wallet.format(nl.hospimc.world.Shop.cheapPrice(nl.hospimc.item.GearTier.RARE))
                    + ", Epic " + nl.hospimc.career.Wallet.format(nl.hospimc.world.Shop.cheapPrice(nl.hospimc.item.GearTier.EPIC)) + ".", ChatFormatting.GRAY));
            lore.add(line("Medication: about a quarter of the Pharmacy price.", ChatFormatting.GRAY));
            lore.add(line("Lightly used, mostly on patients.", ChatFormatting.DARK_GRAY));
            return icon(Items.CHEST, Component.literal("💶 Second-hand goods").withStyle(ChatFormatting.GOLD), lore, false);
        }
        String why = nl.hospimc.world.Shop.saleBlocker(viewer, owner, chosen);
        int euros = nl.hospimc.world.Shop.salePrice(chosen);
        boolean stack = chosen.getCount() > 1;
        if (euros > 0) {
            int extra = nl.hospimc.career.Wallet.supplement(viewer, euros);
            lore.add(line("You get " + nl.hospimc.career.Wallet.format(euros) + nl.hospimc.career.Wallet.supplementText(extra) + (stack ? " for one" : ""), ChatFormatting.GOLD));
            if (stack && why == null) {
                int n = nl.hospimc.world.Shop.saleCount(viewer, chosen), all = n * euros;
                lore.add(line("Sell " + n + " of " + chosen.getCount() + ": " + nl.hospimc.career.Wallet.format(all + nl.hospimc.career.Wallet.supplement(viewer, all)), ChatFormatting.GRAY));
            }
            if (chosen.isDamaged()) {
                int full = nl.hospimc.world.Shop.unusedPrice(chosen.getItem());
                if (euros < full) lore.add(line("Unused it would pay " + nl.hospimc.career.Wallet.format(full) + ".", ChatFormatting.GRAY));
            }
            if (nl.hospimc.world.Shop.isMedication(chosen)) lore.add(line("Resealed. Nobody counts the pills.", ChatFormatting.DARK_GRAY));
            if (chosen.isEnchanted()) lore.add(line("⚠ Its enchantments are gone too, and pay nothing extra.", ChatFormatting.RED));
            lore.add(line("Your daily limit: " + nl.hospimc.career.Wallet.format(nl.hospimc.world.Shop.tradeLeft(viewer)) + " of "
                    + nl.hospimc.career.Wallet.format(nl.hospimc.world.Shop.TRADE_LIMIT) + " left", ChatFormatting.GRAY));
        }
        lore.add(why != null ? line("✖ " + why, ChatFormatting.RED)
                : line(stack ? "▶ Click: sell one   ⇧ Shift-click: sell the stack" : "▶ Click here to sell it. There is no way back.", ChatFormatting.YELLOW));
        net.minecraft.world.item.ItemStack st = goods(chosen.getItem(), Component.literal("💶 Sell " + chosen.getHoverName().getString())
                .withStyle(why == null ? ChatFormatting.GOLD : ChatFormatting.GRAY), lore, why == null);
        st.setCount(chosen.getCount());
        if (chosen.isDamageableItem()) st.setDamageValue(chosen.getDamageValue());
        return st;
    }

    private List<nl.hospimc.world.Shop.Offer> offers() {
        return room == Room.FACTURATIE ? nl.hospimc.world.Shop.FACTURATIE : room == Room.PHARMACY ? nl.hospimc.world.Shop.PHARMACY : List.of();
    }

    private net.minecraft.world.item.ItemStack offerIcon(nl.hospimc.world.Shop.Offer o) {
        String why = nl.hospimc.world.Shop.blocker(viewer, owner, room, o);
        List<Component> lore = new ArrayList<>();
        lore.add(line("Price: " + o.priceText(), ChatFormatting.GOLD));
        lore.add(line("Wallet: " + nl.hospimc.career.Wallet.format(nl.hospimc.career.Wallet.balance(viewer)), ChatFormatting.GRAY));
        if (room == Room.FACTURATIE) lore.add(line("Purchases left for this hospital: " + nl.hospimc.world.Shop.left(viewer, owner) + "/" + nl.hospimc.world.Shop.dailyLimit(owner) + " per in-game day", ChatFormatting.GRAY));
        lore.add(Component.empty());
        lore.add(why == null ? line("▶ Click to buy", ChatFormatting.YELLOW) : line("✖ " + why, ChatFormatting.RED));
        net.minecraft.world.item.ItemStack st = goods(o.item().get(), Component.literal("🛒 " + o.count() + "× " + o.result().getHoverName().getString())
                .withStyle(why == null ? ChatFormatting.GREEN : ChatFormatting.GRAY), lore, false);
        st.setCount(o.count());
        return st;
    }

    private net.minecraft.world.item.ItemStack metalIcon(nl.hospimc.world.Shop.Metal m) {
        String why = nl.hospimc.world.Shop.metalBlocker(viewer, owner, m);
        int all = nl.hospimc.world.Shop.metalCount(viewer, m);
        List<Component> lore = new ArrayList<>();
        lore.add(line("Price: " + nl.hospimc.career.Wallet.format(m.euros()) + " each", ChatFormatting.GOLD));
        lore.add(line("Wallet: " + nl.hospimc.career.Wallet.format(nl.hospimc.career.Wallet.balance(viewer)), ChatFormatting.GRAY));
        lore.add(line("Left for you today: " + nl.hospimc.world.Shop.metalLeft(viewer, m) + "/" + m.perDay(), ChatFormatting.GRAY));
        lore.add(Component.empty());
        lore.add(why != null ? line("✖ " + why, ChatFormatting.RED)
                : line("▶ Click: buy 1" + (all > 1 ? "   ⇧ Shift-click: buy " + all + " for " + nl.hospimc.career.Wallet.format(all * m.euros()) : ""), ChatFormatting.YELLOW));
        return goods(m.item(), Component.literal("🛒 " + m.name()).withStyle(why == null ? ChatFormatting.GREEN : ChatFormatting.GRAY), lore, false);
    }

    @Override
    protected void onButton(int column, ServerPlayer player) {
        if (room == Room.PAAZ) { paazButton(column, player); return; }
        if (room == Room.WAITING_ROOM) {
            if (column == TICKET) {
                player.closeContainer();
                nl.hospimc.block.NumberBlock.takeNumber(player, pos);
            }
            return;
        }
        if (room == Room.LECTURE_HALL) {
            onLectureButton(column, player);
            return;
        }
        Container storage = deskStorage();
        if (storage == null) {
            player.sendOverlayMessage(Component.literal("The Reception Desk isn't loaded.").withStyle(ChatFormatting.RED));
            return;
        }
        List<nl.hospimc.world.Shop.Offer> offers = offers();
        int o = column - offerStart();
        if (o >= 0 && o < offers.size()) {
            nl.hospimc.world.Shop.buy(player, owner, room, offers.get(o));
            refreshIcons();
            return;
        }
        if (room == Room.FACTURATIE && column == SELL) {
            net.minecraft.world.item.ItemStack chosen = chosen();
            if (chosen.isEmpty()) player.sendOverlayMessage(Component.literal("First click what you want to sell in your inventory.").withStyle(ChatFormatting.YELLOW));
            else nl.hospimc.world.Shop.sell(player, owner, chosen, shiftClick);
            refreshIcons();
            return;
        }
        int m = column - METAL_START;
        if (room == Room.FACTURATIE && m >= 0 && m < nl.hospimc.world.Shop.METALS.size()) {
            nl.hospimc.world.Shop.buyMetal(player, owner, nl.hospimc.world.Shop.METALS.get(m), shiftClick);
            refreshIcons();
            return;
        }
        int t = column - TRADE_IN_START;
        if (room == Room.FACTURATIE && t >= 0 && t < nl.hospimc.world.Shop.TRADE_INS.size()) {
            nl.hospimc.world.Shop.tradeIn(player, owner, nl.hospimc.world.Shop.TRADE_INS.get(t), shiftClick);
            refreshIcons();
            return;
        }
        if (column == 6 && room == Room.LAB) {
            if (!Rooms.active(owner, Room.LAB)) player.sendOverlayMessage(Component.literal("The Lab isn't working.").withStyle(ChatFormatting.RED));
            else Pandemic.brewFromStorage(player, owner, storage);
        }
    }

    /** What a click in the player's own inventory chooses: gear for a course, or something to sell. */
    private boolean choosable(net.minecraft.world.item.ItemStack stack) {
        return room == Room.LECTURE_HALL ? Bijscholing.isGear(stack) : room == Room.FACTURATIE && nl.hospimc.world.Shop.isSellable(stack);
    }

    @Override
    public void clicked(int slot, int button, net.minecraft.world.inventory.ContainerInput input, Player player) {
        if (slot >= topSize && slot < slots.size() && getCarried().isEmpty()
                && (input == net.minecraft.world.inventory.ContainerInput.PICKUP || input == net.minecraft.world.inventory.ContainerInput.QUICK_MOVE)
                && choosable(slots.get(slot).getItem())) {
            // Clicking gear in your inventory chooses it instead of picking it up.
            if (player instanceof ServerPlayer) {
                chosen = slots.get(slot).getItem();
                refreshIcons();
                sendAllDataToRemote();
            }
            return;
        }
        shiftClick = input == net.minecraft.world.inventory.ContainerInput.QUICK_MOVE;
        super.clicked(slot, button, input, player);
    }

    @Override
    public void broadcastChanges() {
        if (++ticks % 20 == 0) refreshIcons();
        super.broadcastChanges();
    }

    @Override
    public boolean stillValid(Player player) {
        return super.stillValid(player) && player instanceof ServerPlayer sp && Claims.isMember(sp, owner);
    }
}
