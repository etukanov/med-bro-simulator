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
 * Room block menu: status and requirements, hire this room's staff, and (Lab) brew vaccines.
 * Shop rooms get extra rows: the Pharmacy two "Kopen" rows (consumables and medication), the Facturation department a "Terugbetaling" (trade-in)
 * row and a "Kopen" row. Everything is paid from your euro wallet.
 */
public class RoomMenu extends ButtonMenu {
    private final ServerPlayer viewer;
    private final UUID owner;
    private final Room room;
    private int ticks;
    private boolean shiftClick;

    public RoomMenu(int id, Inventory inv, ServerPlayer viewer, UUID owner, Room room, BlockPos pos, net.minecraft.world.level.block.Block block) {
        super(menuType(room), id, inv, new SimpleContainer(0), rows(room), 0, rows(room), pos, block);
        this.viewer = viewer;
        this.owner = owner;
        this.room = room;
        refreshIcons();
    }

    private static int rows(Room room) {
        return room == Room.FACTURATIE || room == Room.PHARMACY ? 3 : 1;
    }

    private static MenuType<?> menuType(Room room) {
        return switch (rows(room)) {
            case 3 -> MenuType.GENERIC_9x3;
            case 2 -> MenuType.GENERIC_9x2;
            default -> MenuType.GENERIC_9x1;
        };
    }

    /** Slot of the first trade-in (Facturation row 2) and of the first offer (last row), after the row's label. */
    private static final int TRADE_IN_START = 10;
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
        lore.add(line(room.perk, ChatFormatting.GRAY));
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

        Hospital.Staff staff = Hospital.Staff.at(room);
        if (staff != null) icons.setItem(4, staffIcon(staff, deskStorage(), owner));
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
            tl.add(line("Hand items in for euros. No limit.", ChatFormatting.GRAY));
            tl.add(line("Click: hand in one batch. Shift-click: hand in all.", ChatFormatting.GRAY));
            int pct = nl.hospimc.career.Wallet.ereloonsupplementPct(nl.hospimc.career.Career.rank(viewer));
            tl.add(pct > 0 ? line("Your ereloonsupplement: +" + pct + "% on top", ChatFormatting.GOLD)
                    : line("Ereloonsupplement: only for huisartsen (+15%) and specialists (+25%)", ChatFormatting.DARK_GRAY));
            icons.setItem(TRADE_IN_START - 1, icon(ModItems.KLEVERTJE, Component.literal("💶 Terugbetaling →").withStyle(ChatFormatting.GOLD), tl, false));
            List<nl.hospimc.world.Shop.TradeIn> trades = nl.hospimc.world.Shop.TRADE_INS;
            for (int i = 0; i < trades.size(); i++) icons.setItem(TRADE_IN_START + i, tradeInIcon(trades.get(i)));
        }
        if (room == Room.LAB) {
            List<Component> vac = new ArrayList<>();
            vac.add(line("Takes from the desk storage: 3× Blood Sample, 2× Medical Textbook,", ChatFormatting.GRAY));
            vac.add(line("1× Adrenaline Shot, 4× ECTS Credit → 3 vaccines in the storage", ChatFormatting.GRAY));
            vac.add(line(Pandemic.active() ? "Click to brew" : "No pandemic right now", Pandemic.active() ? ChatFormatting.YELLOW : ChatFormatting.DARK_GRAY));
            icons.setItem(6, icon(ModItems.VACCINE, Component.literal("💉 Brew vaccine").withStyle(ChatFormatting.LIGHT_PURPLE), vac, false));
        }
        if (room == Room.PAAZ) paazIcons();
    }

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

    private net.minecraft.world.item.ItemStack walletIcon() {
        int pct = nl.hospimc.career.Wallet.ereloonsupplementPct(nl.hospimc.career.Career.rank(viewer));
        List<Component> lore = new ArrayList<>();
        lore.add(line("Earn euros by handing in Mutualiteit klevertjes", ChatFormatting.GRAY));
        lore.add(line("(zombies drop them) at the Facturation department.", ChatFormatting.GRAY));
        lore.add(pct > 0 ? line("Ereloonsupplement: +" + pct + "% on every trade-in", ChatFormatting.GOLD)
                : line("Ereloonsupplement: none yet (geconventioneerd)", ChatFormatting.DARK_GRAY));
        return icon(Items.GOLD_NUGGET, Component.literal("💶 Wallet: " + nl.hospimc.career.Wallet.format(nl.hospimc.career.Wallet.balance(viewer)))
                .withStyle(ChatFormatting.GOLD), lore, false);
    }

    private net.minecraft.world.item.ItemStack tradeInIcon(nl.hospimc.world.Shop.TradeIn t) {
        String why = nl.hospimc.world.Shop.tradeInBlocker(viewer, owner, t);
        int have = nl.hospimc.career.Career.countItem(viewer, t.item().get());
        int all = have / t.count() * t.euros();
        int extra = nl.hospimc.career.Wallet.supplement(viewer, t.euros());
        List<Component> lore = new ArrayList<>();
        lore.add(line(t.count() + "× " + t.name() + " → " + nl.hospimc.career.Wallet.format(t.euros())
                + (extra > 0 ? " + " + nl.hospimc.career.Wallet.format(extra) + " supplement" : ""), ChatFormatting.GOLD));
        lore.add(line(t.joke(), ChatFormatting.DARK_GRAY));
        lore.add(Component.empty());
        lore.add(line("You carry " + have + " (all: " + nl.hospimc.career.Wallet.format(all + nl.hospimc.career.Wallet.supplement(viewer, all)) + ")", ChatFormatting.GRAY));
        lore.add(why == null ? line("▶ Click: hand in " + t.count() + "   ⇧ Shift-click: hand in all", ChatFormatting.YELLOW) : line("✖ " + why, ChatFormatting.RED));
        net.minecraft.world.item.ItemStack st = icon(t.item().get(), Component.literal("💶 Hand in " + t.count() + "× " + t.name())
                .withStyle(why == null ? ChatFormatting.GOLD : ChatFormatting.GRAY), lore, false);
        st.setCount(t.count());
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
        net.minecraft.world.item.ItemStack st = icon(o.item().get(), Component.literal("🛒 " + o.count() + "× " + o.result().getHoverName().getString())
                .withStyle(why == null ? ChatFormatting.GREEN : ChatFormatting.GRAY), lore, false);
        st.setCount(o.count());
        return st;
    }

    static net.minecraft.world.item.ItemStack staffIcon(Hospital.Staff staff, Container storage, UUID owner) {
        String why = storage == null ? "The Reception Desk isn't loaded." : Hospital.hireBlocker(owner, staff, storage);
        boolean hired = Hospital.hasStaff(owner, staff);
        List<Component> lore = new ArrayList<>();
        lore.add(line(staff.perk, ChatFormatting.GRAY));
        lore.add(line("Cost (from the desk storage): " + staff.costText(), ChatFormatting.GRAY));
        lore.add(line("Staff: " + Hospital.staffCount(owner) + "/" + Hospital.tier(owner).maxStaff + " (" + Hospital.tier(owner).prefix + ")", ChatFormatting.GRAY));
        lore.add(Component.empty());
        lore.add(hired ? line("✔ Hired", ChatFormatting.GREEN) : why == null ? line("▶ Click to hire", ChatFormatting.YELLOW) : line("✖ " + why, ChatFormatting.RED));
        return icon(staff == Hospital.Staff.SECURITY ? Items.IRON_INGOT : Items.EMERALD,
                Component.literal("Hire: " + staff.displayName).withStyle(hired ? ChatFormatting.GREEN : ChatFormatting.AQUA), lore, hired);
    }

    @Override
    protected void onButton(int column, ServerPlayer player) {
        if (room == Room.PAAZ) { paazButton(column, player); return; }
        Container storage = deskStorage();
        if (storage == null) {
            player.sendOverlayMessage(Component.literal("The Reception Desk isn't loaded.").withStyle(ChatFormatting.RED));
            return;
        }
        Hospital.Staff staff = Hospital.Staff.at(room);
        List<nl.hospimc.world.Shop.Offer> offers = offers();
        int o = column - offerStart();
        if (o >= 0 && o < offers.size()) {
            nl.hospimc.world.Shop.buy(player, owner, room, offers.get(o));
            refreshIcons();
            return;
        }
        int t = column - TRADE_IN_START;
        if (room == Room.FACTURATIE && t >= 0 && t < nl.hospimc.world.Shop.TRADE_INS.size()) {
            nl.hospimc.world.Shop.tradeIn(player, owner, nl.hospimc.world.Shop.TRADE_INS.get(t), shiftClick);
            refreshIcons();
            return;
        }
        if (column == 4 && staff != null) {
            String why = Hospital.hireBlocker(owner, staff, storage);
            if (why != null) {
                player.sendOverlayMessage(Component.literal(why).withStyle(ChatFormatting.RED));
                return;
            }
            player.closeContainer();
            nl.hospimc.ui.Dossier.askHire(player, owner, staff, true, () -> {
                Container now = deskStorage();
                if (now != null && stillValid(player)) Hospital.hire(player, owner, staff, now, (ServerLevel) player.level(), pos.above());
            });
        }
        else if (column == 6 && room == Room.LAB) {
            if (!Rooms.active(owner, Room.LAB)) player.sendOverlayMessage(Component.literal("The Lab isn't working.").withStyle(ChatFormatting.RED));
            else Pandemic.brewFromStorage(player, owner, storage);
        }
    }

    @Override
    public void clicked(int slot, int button, net.minecraft.world.inventory.ContainerInput input, Player player) {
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
