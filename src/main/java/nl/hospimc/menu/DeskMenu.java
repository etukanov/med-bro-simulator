package nl.hospimc.menu;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import nl.hospimc.block.DeskBlockEntity;
import nl.hospimc.registry.ModBlocks;
import nl.hospimc.registry.ModItems;
import nl.hospimc.world.Claims;
import nl.hospimc.world.Hospital;
import nl.hospimc.career.Career;
import nl.hospimc.world.Rooms;
import nl.hospimc.world.Rooms.Room;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Reception desk menu: top row = hospital info, upgrade tree, tier upgrade and security; the 5 rows below = shared storage. */
public class DeskMenu extends ButtonMenu {
    private static final Room[] ORDER = {Room.PHARMACY, Room.WAITING_ROOM, Room.CAFETERIA, Room.LAB, Room.EMERGENCY, Room.ICU, Room.OPERATING_ROOM, Room.RADIOLOGY, Room.LECTURE_HALL, Room.HELIPAD, Room.FACTURATIE, Room.PATHOLOGY, Room.PAAZ};
    /** Menu slot of each room in ORDER: 1-7 in the top row, 9-12, 16 and 17 in the second row. */
    private static final int[] SLOT = {1, 2, 3, 4, 5, 6, 7, 9, 10, 11, 12, 16, 17};
    private final UUID owner;
    private int ticks;
    private ServerPlayer viewer;

    private ServerPlayer viewer() { return viewer; }

    public DeskMenu(int id, Inventory inv, DeskBlockEntity desk, UUID owner) {
        super(MenuType.GENERIC_9x6, id, inv, desk.storage, 6, 0, 2, desk.getBlockPos(), ModBlocks.RECEPTION_DESK);
        this.owner = owner;
        this.viewer = inv.player instanceof ServerPlayer sp ? sp : null;
        refreshIcons();
    }

    @Override
    protected boolean mayStore(net.minecraft.world.item.ItemStack stack) { return StorageMenu.isUpgradeItem(stack); }

    @Override
    protected void refreshIcons() {
        Hospital.Tier tier = Hospital.tier(owner);
        List<Component> info = new ArrayList<>();
        info.add(line("Hoofdgeneesheer: " + Claims.ownerName(owner), ChatFormatting.GRAY));
        info.add(line("Tier: " + tier.prefix + " (" + (tier.ordinal() + 1) + "/" + Hospital.Tier.values().length + ")", ChatFormatting.GRAY));
        info.add(line("Upgrades: " + Rooms.of(owner).size() + "/" + ORDER.length + "   Staff: " + Hospital.staffCount(owner) + "/" + tier.maxStaff, ChatFormatting.GRAY));
        info.add(line("Base area: " + (2 * Claims.radius(owner) + 1) + "×" + (2 * Claims.radius(owner) + 1), ChatFormatting.GRAY));
        info.add(Component.empty());
        info.add(line("The rows below are shared storage for every member.", ChatFormatting.DARK_AQUA));
        info.add(line("Upgrades and staff are paid from that storage.", ChatFormatting.DARK_AQUA));
        info.add(line("Euros come from the hospital kas (" + nl.hospimc.career.Wallet.format(nl.hospimc.world.Kas.balance(owner)) + "), then your wallet.", ChatFormatting.DARK_AQUA));
        info.add(Component.empty());
        String rename = Claims.ownerBlocker(viewer(), owner, "rename the hospital");
        info.add(rename == null ? line("▶ Click to rename the hospital (" + nl.hospimc.career.Wallet.format(Hospital.RENAME_COST) + ")", ChatFormatting.YELLOW)
                : line("✖ " + rename, ChatFormatting.RED));
        icons.setItem(0, icon(Items.BOOK, Component.literal("🏥 " + Hospital.name(owner)).withStyle(ChatFormatting.AQUA), info, false));
        for (int i = 0; i < ORDER.length; i++) icons.setItem(SLOT[i], roomIcon(ORDER[i]));

        Hospital.Tier next = tier.next();
        List<Component> up = new ArrayList<>();
        if (next == null) {
            up.add(line("Your hospital is a UZ: the top tier.", ChatFormatting.GOLD));
        } else {
            String why = Hospital.upgradeBlocker(owner, storage);
            if (why == null) why = Hospital.upgradeBlocker(viewer(), owner, storage);
            up.add(line("Next: " + next.prefix + " " + Hospital.baseName(owner), ChatFormatting.GRAY));
            up.add(line("+" + (next.extraRadius - tier.extraRadius) + " blocks base radius, " + next.maxStaff + " staff"
                    + (next == Hospital.Tier.UZ ? ", +10% study XP and a second Code Zwart call a day" : next == Hospital.Tier.ZIEKENHUISNETWERK ? ", +5% study XP and the Helipad"
                    : ", unlocks new upgrades and room levels"), ChatFormatting.GRAY));
            if (next.minRankTier > 0) up.add(line("Needs a member of rank tier " + next.minRankTier, Hospital.topMemberTier(owner, null) >= next.minRankTier ? ChatFormatting.GREEN : ChatFormatting.RED));
            up.add(line("Cost: " + next.costText(), ChatFormatting.GRAY));
            up.add(Component.empty());
            up.add(why == null ? line("▶ Click to upgrade", ChatFormatting.YELLOW) : line("✖ " + why, ChatFormatting.RED));
        }
        icons.setItem(8, icon(Items.NETHER_STAR, Component.literal("⬆ Hospital tier").withStyle(ChatFormatting.LIGHT_PURPLE), up, next == null));
        // second row: three more rooms, then staff
        icons.setItem(13, RoomMenu.staffIcon(viewer(), Hospital.Staff.SECURITY, storage, owner));
        List<Component> staffLore = new ArrayList<>();
        for (Hospital.Staff st : Hospital.Staff.values()) {
            if (st.room == null) continue;
            boolean hired = Hospital.hasStaff(owner, st);
            staffLore.add(line((hired ? "✔ " : "○ ") + st.displayName + ": " + st.perk, hired ? ChatFormatting.GREEN : ChatFormatting.GRAY));
            if (!hired) staffLore.add(line("    hire at the " + st.room.displayName + " room block", ChatFormatting.DARK_AQUA));
        }
        icons.setItem(14, icon(Items.EMERALD, Component.literal("👥 Staff (" + Hospital.staffCount(owner) + "/" + tier.maxStaff + ")").withStyle(ChatFormatting.AQUA), staffLore, false));
        int r = Claims.radius(owner);
        icons.setItem(15, icon(Items.SPYGLASS, Component.literal("📏 Show base border").withStyle(ChatFormatting.AQUA),
                List.of(line("Base: " + (2 * r + 1) + "×" + (2 * r + 1) + " blocks (radius " + r + ")", ChatFormatting.GRAY),
                        line("Draws the border with particles for 30 seconds.", ChatFormatting.GRAY),
                        line("Also: /medbro border", ChatFormatting.DARK_GRAY), Component.empty(),
                        line("▶ Click to show", ChatFormatting.YELLOW)), false));
    }

    private net.minecraft.world.item.ItemStack roomIcon(Room r) {
        boolean built = Rooms.has(owner, r);
        boolean active = Rooms.active(owner, r);
        int lvl = Rooms.level(owner, r);
        String why = lvl >= Rooms.MAX_LEVEL || (built && !active) ? null : Rooms.blocker(viewer(), owner, r, storage);
        List<Component> lore = new ArrayList<>();
        for (int l = 1; l <= Rooms.MAX_LEVEL; l++)
            lore.add(line((l <= lvl ? "✔ " : "○ ") + Rooms.roman(l) + ": " + r.perk(l), l <= lvl ? ChatFormatting.GREEN : ChatFormatting.GRAY));
        lore.add(Component.empty());
        if (r.parent != null) lore.add(line("Requires: " + r.parent.displayName, Rooms.has(owner, r.parent) ? ChatFormatting.GREEN : ChatFormatting.RED));
        lore.add(line("Hospital tier: " + Hospital.Tier.values()[r.minTier].prefix, Hospital.tier(owner).ordinal() >= r.minTier ? ChatFormatting.GREEN : ChatFormatting.RED));
        if (lvl < Rooms.MAX_LEVEL) lore.add(line((lvl == 0 ? "Cost: " : "Level " + Rooms.roman(lvl + 1) + " cost: ") + r.costText(lvl + 1), ChatFormatting.GRAY));
        lore.add(line("You get a " + new net.minecraft.world.item.ItemStack(r.block()).getHoverName().getString() + " to place in the base.", ChatFormatting.DARK_AQUA));
        StringBuilder needs = new StringBuilder("It needs nearby: ");
        for (int i = 0; i < r.needs().size(); i++) needs.append(i > 0 ? ", " : "").append(r.needs().get(i).count()).append("× ").append(r.needs().get(i).label());
        lore.add(line(needs.toString(), ChatFormatting.DARK_AQUA));
        lore.add(Component.empty());
        if (active && lvl < Rooms.MAX_LEVEL) lore.add(why == null ? line("▶ Click to expand to level " + Rooms.roman(lvl + 1), ChatFormatting.YELLOW) : line("✖ " + why, ChatFormatting.RED));
        else if (active) lore.add(line("● Level III and working", ChatFormatting.GREEN));
        else if (built) lore.add(line("○ Bought, not working yet. Click for a new room block if you lost it.", ChatFormatting.GOLD));
        else if (why == null) lore.add(line("▶ Click to buy", ChatFormatting.YELLOW));
        else lore.add(line("✖ " + why, ChatFormatting.RED));
        ChatFormatting color = active ? ChatFormatting.GREEN : built ? ChatFormatting.GOLD : why == null ? ChatFormatting.YELLOW : ChatFormatting.GRAY;
        return icon(iconItem(r), Component.literal(r.displayName + (lvl > 0 ? " " + Rooms.roman(lvl) : "")).withStyle(color), lore, active);
    }

    private static Item iconItem(Room r) {
        return switch (r) {
            case PHARMACY -> ModItems.PILL_STRIP;
            case WAITING_ROOM -> Items.OAK_STAIRS;
            case CAFETERIA -> ModItems.COFFEE;
            case LAB -> Items.BREWING_STAND;
            case ICU -> Items.BED.red();
            case OPERATING_ROOM -> ModItems.SCALPEL;
            case EMERGENCY -> Items.BELL;
            case RADIOLOGY -> Items.IRON_BLOCK;
            case LECTURE_HALL -> Items.LECTERN;
            case HELIPAD -> Items.END_ROD;
            case FACTURATIE -> Items.GOLD_INGOT;
            case PATHOLOGY -> Items.BONE_BLOCK;
            case PAAZ -> ModItems.PAAZ_COUCH;
        };
    }

    private static Room roomAt(int slot) {
        for (int i = 0; i < SLOT.length; i++) if (SLOT[i] == slot) return ORDER[i];
        return null;
    }

    @Override
    protected void onButton(int column, ServerPlayer player) {
        if (column == 0) {
            String why = Claims.ownerBlocker(player, owner, "rename the hospital");
            if (why != null) { player.sendOverlayMessage(line(why, ChatFormatting.RED)); return; }
            UUID o = owner;
            player.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inv, pl) -> new RenameMenu(id, inv, player, o, pos),
                    Component.literal("Rename " + Hospital.name(owner))));
        } else if (roomAt(column) != null) {
            Room r = roomAt(column);
            if (Rooms.active(owner, r)) {
                if (Rooms.level(owner, r) < Rooms.MAX_LEVEL) Rooms.build(player, owner, r, storage);
            } else if (Rooms.has(owner, r)) {
                if (Rooms.count(storage, r.block().asItem()) == 0 && Career.countItem(player, r.block().asItem()) == 0) {
                    Rooms.deliver(owner, new net.minecraft.world.item.ItemStack(r.block()));
                    player.sendOverlayMessage(Component.literal("A new room block is in the storage.").withStyle(ChatFormatting.GREEN));
                }
            } else Rooms.build(player, owner, r, storage);
        } else if (column == 8) Hospital.upgrade(player, owner, storage);
        else if (column == 15) { player.closeContainer(); nl.hospimc.world.Border.show(player, owner); }
        else if (column == 13) Hospital.hire(player, owner, Hospital.Staff.SECURITY, storage, (net.minecraft.server.level.ServerLevel) player.level(), pos.above());
    }

    @Override
    public void broadcastChanges() {
        if (++ticks % 10 == 0) refreshIcons();
        super.broadcastChanges();
    }

    @Override
    public boolean stillValid(Player player) {
        return super.stillValid(player) && player instanceof ServerPlayer sp && Claims.isMember(sp, owner);
    }
}
