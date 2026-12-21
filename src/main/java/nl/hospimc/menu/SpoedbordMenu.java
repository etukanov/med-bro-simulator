package nl.hospimc.menu;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import nl.hospimc.career.Career;
import nl.hospimc.career.Wallet;
import nl.hospimc.registry.ModBlocks;
import nl.hospimc.registry.ModItems;
import nl.hospimc.world.Calls;
import nl.hospimc.world.Claims;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Spoedbord menu (one row): how calls work, today's calls, and the running call (click to abandon). */
public class SpoedbordMenu extends ButtonMenu {
    private static final int[] OFFER_COLS = {2, 4, 6, 7};
    private final ServerPlayer viewer;
    private boolean confirmAbandon;

    public SpoedbordMenu(int id, Inventory inv, ServerPlayer viewer, BlockPos pos) {
        super(MenuType.GENERIC_9x1, id, inv, new SimpleContainer(0), 1, 0, pos, ModBlocks.SPOEDBORD);
        this.viewer = viewer;
        refreshIcons();
    }

    @Override
    protected void refreshIcons() {
        for (int i = 0; i < 9; i++) icons.setItem(i, icon(Items.STAINED_GLASS_PANE.gray(), Component.literal(" "), List.of(), false));
        List<Component> how = new ArrayList<>();
        how.add(line("1. Take a call. 2. Drive to the smoke.", ChatFormatting.GRAY));
        how.add(line("3. Treat the patients, beat the mini-boss.", ChatFormatting.GRAY));
        how.add(line("4. Carry the loot home alive.", ChatFormatting.GRAY));
        how.add(Component.empty());
        how.add(line("Calls pay in loot: Ereloonnota's (" + Wallet.format(Calls.NOTA_EUROS) + " each),", ChatFormatting.GOLD));
        how.add(line("Casusverslagen (XP), klevertjes, key items...", ChatFormatting.GOLD));
        how.add(line("It only counts once you're back inside your", ChatFormatting.GOLD));
        how.add(line("hospital. Die, and it's on the floor for anyone.", ChatFormatting.RED));
        how.add(line("Ambulance chasers hunt you on the way home.", ChatFormatting.RED));
        icons.setItem(0, icon(Items.BELL, Component.literal("🚑 Spoedbord").withStyle(ChatFormatting.RED), how, false));

        UUID h = Claims.hospitalOf(viewer);
        if (h == null) {
            icons.setItem(4, icon(Items.BARRIER, Component.literal("No hospital").withStyle(ChatFormatting.RED),
                    List.of(line("Calls go out from your hospital. Get invited to one (any tier),", ChatFormatting.GRAY),
                            line("or open your own praktijk from tier 5 (specialist or huisarts).", ChatFormatting.GRAY)), false));
            return;
        }
        boolean er = Calls.hasSpoedarts(h);
        List<Component> doc = new ArrayList<>();
        if (Calls.hasTraumaCenter(h)) {
            doc.add(line("On duty: all calls, with modifiers,", ChatFormatting.GREEN));
            doc.add(line("up to Oranje, Rood and Code Zwart (rank permitting).", ChatFormatting.GREEN));
        } else if (er) {
            doc.add(line("On duty: Groen and Geel calls with modifiers.", ChatFormatting.GREEN));
            doc.add(line("Expand the " + nl.hospimc.world.Rooms.Room.EMERGENCY.displayName + " to level III", ChatFormatting.GRAY));
            doc.add(line("for Oranje, Rood and Code Zwart calls.", ChatFormatting.GRAY));
        } else {
            doc.add(line("Nobody on duty: only routine Groen and Geel calls.", ChatFormatting.GOLD));
            doc.add(line("Expand the " + nl.hospimc.world.Rooms.Room.EMERGENCY.displayName + " to level II", ChatFormatting.GRAY));
            doc.add(line("and a Spoedarts takes post here: calls with modifiers;", ChatFormatting.GRAY));
            doc.add(line("level III: Oranje, Rood and Code Zwart.", ChatFormatting.GRAY));
        }
        icons.setItem(1, icon(er ? ModItems.STETHOSCOPE : Items.BARRIER, Component.literal(er ? "🩺 Spoedarts on duty" : "🩺 No Spoedarts")
                .withStyle(er ? ChatFormatting.GREEN : ChatFormatting.GRAY), doc, false));
        String status = Calls.statusLine(viewer);
        if (status != null) {
            List<Component> lore = new ArrayList<>();
            lore.add(line(status, ChatFormatting.AQUA));
            lore.add(Component.empty());
            lore.add(confirmAbandon ? line("⚠ Click again to really abandon the call", ChatFormatting.RED) : line("Click: abandon the call", ChatFormatting.DARK_GRAY));
            icons.setItem(8, icon(Items.RECOVERY_COMPASS, Component.literal("📟 Running call").withStyle(ChatFormatting.AQUA), lore, true));
        }
        List<Calls.Offer> offers = Calls.offers(h);
        for (int i = 0; i < OFFER_COLS.length && i < offers.size(); i++) icons.setItem(OFFER_COLS[i], offerIcon(offers.get(i)));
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
            lore.add(line("Structure call: the nearest " + o.dungeon().where.toLowerCase(java.util.Locale.ROOT) + " in " + o.dungeon().dimensionName(), ChatFormatting.AQUA));
            lore.add(line("Needs a huisarts or specialist to lead it", ChatFormatting.DARK_PURPLE));
        } else {
            lore.add(line(o.modifier().displayName, ChatFormatting.WHITE));
            lore.add(line(o.modifier().description, ChatFormatting.GRAY));
            lore.add(line("Where: " + o.triage().minDist + "-" + o.triage().maxDist + " blocks " + Calls.bearingText(o.bearing()), ChatFormatting.AQUA));
        }
        if (o.rewardPct() > 0) lore.add(line("+" + o.rewardPct() + "% on invoices and the extraction bonus", ChatFormatting.GOLD));
        lore.add(Component.empty());
        lore.add(line("Patients to treat: " + o.triage().kills + ", then a mini-boss", ChatFormatting.GRAY));
        lore.add(line("Patients are " + Math.round(o.triage().hpMult * 100) + "% tough, hit " + Math.round(o.triage().dmgMult * 100) + "% as hard", ChatFormatting.GRAY));
        lore.add(line("Extraction bonus: " + Wallet.format(o.triage().extractEuros * (100 + o.rewardPct()) / 100), ChatFormatting.GOLD));
        if (Calls.isHuisarts(viewer)) lore.add(line("🏠 Huisbezoek bonus: +" + Calls.HUISBEZOEK_EXTRACT_PCT + "% extraction bonus, +"
                + Calls.HUISBEZOEK_NOTA_PCT + "% invoice drops", ChatFormatting.DARK_GREEN));
        if (nl.hospimc.world.Rooms.working(Claims.hospitalOf(viewer), nl.hospimc.world.Rooms.Room.RADIOLOGY) >= 2) {
            lore.add(line("Mini-boss (Dienstdoende radioloog's imaging): " + o.boss().name(), ChatFormatting.LIGHT_PURPLE));
            lore.add(line("  " + o.boss().quote(), ChatFormatting.DARK_GRAY));
        } else {
            lore.add(line("Mini-boss: ??? (no Dienstdoende radioloog to do the imaging)", ChatFormatting.DARK_GRAY));
        }
        lore.add(line("Mini-boss loot: ~" + o.triage().bossNotas + " Ereloonnota's, " + o.triage().bossReports + " Casusverslagen", ChatFormatting.GOLD));
        lore.add(Component.empty());
        lore.add(why == null ? line("▶ Click to take the call (members within 16 blocks come along)", ChatFormatting.YELLOW) : line("✖ " + why, ChatFormatting.RED));
        if (o.dungeon() != null) lore.add(line("Loot: chance at an ultimate weapon and a RIZIV Number", ChatFormatting.LIGHT_PURPLE));
        return icon(iconFor(o.triage()), Component.literal(o.title()).withStyle(why == null ? o.triage().color : ChatFormatting.GRAY), lore, why == null);
    }

    @Override
    protected void onButton(int column, ServerPlayer player) {
        if (column == 8 && Calls.statusLine(player) != null) {
            if (confirmAbandon) {
                Calls.abandon(player);
                confirmAbandon = false;
            } else confirmAbandon = true;
            return;
        }
        confirmAbandon = false;
        UUID h = Claims.hospitalOf(player);
        if (h == null) return;
        List<Calls.Offer> offers = Calls.offers(h);
        for (int i = 0; i < OFFER_COLS.length && i < offers.size(); i++) if (OFFER_COLS[i] == column) {
            if (Calls.take(player, offers.get(i))) player.closeContainer();
            return;
        }
    }
}
