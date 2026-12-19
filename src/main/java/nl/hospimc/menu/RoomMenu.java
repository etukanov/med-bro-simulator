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
import nl.hospimc.world.Claims;
import nl.hospimc.world.Hospital;
import nl.hospimc.world.Pandemic;
import nl.hospimc.world.Rooms;
import nl.hospimc.world.Rooms.Room;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Room block menu (one row): status and requirements, hire this room's staff, and (Lab) brew vaccines. */
public class RoomMenu extends ButtonMenu {
    private final ServerPlayer viewer;
    private final UUID owner;
    private final Room room;
    private int ticks;

    public RoomMenu(int id, Inventory inv, ServerPlayer viewer, UUID owner, Room room, BlockPos pos, net.minecraft.world.level.block.Block block) {
        super(MenuType.GENERIC_9x1, id, inv, new SimpleContainer(0), 1, 0, pos, block);
        this.viewer = viewer;
        this.owner = owner;
        this.room = room;
        refreshIcons();
    }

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
        for (int i = 1; i < 9; i++) icons.setItem(i, icon(Items.STAINED_GLASS_PANE.gray(), Component.literal(" "), List.of(), false));

        Hospital.Staff staff = Hospital.Staff.at(room);
        if (staff != null) icons.setItem(4, staffIcon(staff, deskStorage(), owner));
        List<nl.hospimc.world.Shop.Offer> offers = offers();
        for (int i = 0; i < offers.size(); i++) icons.setItem(OFFER_COLS[offers == nl.hospimc.world.Shop.PHARMACY ? 1 : 0][i], offerIcon(offers.get(i)));
        if (room == Room.LAB) {
            List<Component> vac = new ArrayList<>();
            vac.add(line("Takes from the desk storage: 3× Blood Sample, 2× Medical Textbook,", ChatFormatting.GRAY));
            vac.add(line("1× Adrenaline Shot, 4× ECTS Credit → 3 vaccines in the storage", ChatFormatting.GRAY));
            vac.add(line(Pandemic.active() ? "Click to brew" : "No pandemic right now", Pandemic.active() ? ChatFormatting.YELLOW : ChatFormatting.DARK_GRAY));
            icons.setItem(6, icon(ModItems.VACCINE, Component.literal("💉 Brew vaccine").withStyle(ChatFormatting.LIGHT_PURPLE), vac, false));
        }
    }

    private static final int[][] OFFER_COLS = {{1, 2, 3, 4, 5, 6, 7, 8}, {1, 2, 3, 5}};

    private List<nl.hospimc.world.Shop.Offer> offers() {
        return room == Room.FACTURATIE ? nl.hospimc.world.Shop.FACTURATIE : room == Room.PHARMACY ? nl.hospimc.world.Shop.PHARMACY : List.of();
    }

    private net.minecraft.world.item.ItemStack offerIcon(nl.hospimc.world.Shop.Offer o) {
        String why = nl.hospimc.world.Shop.blocker(viewer, owner, room, o);
        List<Component> lore = new ArrayList<>();
        lore.add(line("Price: " + o.priceText() + " (from your inventory)", ChatFormatting.GOLD));
        if (room == Room.FACTURATIE) lore.add(line("Purchases left for this hospital: " + nl.hospimc.world.Shop.left(viewer, owner) + "/" + nl.hospimc.world.Shop.DAILY_LIMIT + " per 20 min", ChatFormatting.GRAY));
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
        Container storage = deskStorage();
        if (storage == null) {
            player.sendOverlayMessage(Component.literal("The Reception Desk isn't loaded.").withStyle(ChatFormatting.RED));
            return;
        }
        Hospital.Staff staff = Hospital.Staff.at(room);
        List<nl.hospimc.world.Shop.Offer> offers = offers();
        int[] cols = OFFER_COLS[offers == nl.hospimc.world.Shop.PHARMACY ? 1 : 0];
        for (int i = 0; i < offers.size(); i++) if (cols[i] == column) {
            nl.hospimc.world.Shop.buy(player, owner, room, offers.get(i));
            refreshIcons();
            return;
        }
        if (column == 4 && staff != null) Hospital.hire(player, owner, staff, storage, (ServerLevel) player.level(), pos.above());
        else if (column == 6 && room == Room.LAB) {
            if (!Rooms.active(owner, Room.LAB)) player.sendOverlayMessage(Component.literal("The Lab isn't working.").withStyle(ChatFormatting.RED));
            else Pandemic.brewFromStorage(player, owner, storage);
        }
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
