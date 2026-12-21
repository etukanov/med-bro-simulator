package nl.hospimc.menu;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import nl.hospimc.career.Career;
import nl.hospimc.career.CareerData;
import nl.hospimc.career.Rank;
import nl.hospimc.item.ResourceItem;
import nl.hospimc.registry.ModBlocks;

import java.util.ArrayList;
import java.util.List;

/**
 * Study desk menu: put XP items in the top two rows; when you close the menu they are turned into career XP.
 * The bottom row shows your progress and has a button per exam you can take next.
 */
public class StudyMenu extends ButtonMenu {
    private final ServerPlayer owner;
    private final List<Rank> examColumns = new ArrayList<>();
    private final Rank[] switchColumns = new Rank[9];
    private int lastValue = -1;
    private boolean studied;

    public StudyMenu(int id, Inventory inv, ServerPlayer player, BlockPos pos) {
        super(MenuType.GENERIC_9x3, id, inv, new SimpleContainer(18), 3, 2, pos, ModBlocks.STUDY_DESK);
        this.owner = player;
        refreshIcons();
    }

    /** Raw XP value of the items currently on the desk. */
    private int value() {
        int v = 0;
        for (int i = 0; i < storage.getContainerSize(); i++) {
            ItemStack s = storage.getItem(i);
            if (s.getItem() instanceof ResourceItem r) v += r.xpValue * s.getCount();
        }
        return v;
    }

    @Override
    protected void refreshIcons() {
        CareerData d = Career.get(owner);
        int v = value();
        lastValue = v;
        List<Component> info = new ArrayList<>();
        info.add(line("Class: " + d.rank().displayName, ChatFormatting.GRAY));
        info.add(line("XP: " + d.xp(), ChatFormatting.GREEN));
        info.add(line("On the desk now: " + v + " XP" + (v > 0 ? " (+ bonuses)" : ""), ChatFormatting.YELLOW));
        info.add(Component.empty());
        info.add(line("Put XP items in the slots above.", ChatFormatting.DARK_AQUA));
        info.add(line("When you close this menu they are", ChatFormatting.DARK_AQUA));
        info.add(line("added to your XP and your hospital's XP.", ChatFormatting.DARK_AQUA));
        info.add(line("Other items are given back.", ChatFormatting.DARK_AQUA));
        icons.setItem(0, icon(Items.WRITABLE_BOOK, Component.literal("📚 Study").withStyle(ChatFormatting.AQUA), info, false));
        for (int i = 1; i < 9; i++) icons.setItem(i, icon(Items.STAINED_GLASS_PANE.gray(), Component.literal(" "), List.of(), false));
        icons.setItem(2, icon(Items.BOOK, Component.literal("◀ Het Dossier").withStyle(ChatFormatting.YELLOW),
                List.of(line("Class tree, exams and sub-specialties.", ChatFormatting.GRAY),
                        line("Items on the desk are studied first.", ChatFormatting.DARK_GRAY)), false));

        List<Component> phdLore = new ArrayList<>();
        for (String l : nl.hospimc.career.Phd.statusLines(owner)) phdLore.add(line(l, ChatFormatting.GRAY));
        boolean phdClickable = !nl.hospimc.career.Phd.isDoctor(owner) && nl.hospimc.career.Phd.mayEnroll(d.rank());
        icons.setItem(1, icon(nl.hospimc.career.Phd.isDoctor(owner) ? Items.ENCHANTED_BOOK : Items.WRITTEN_BOOK,
                Component.literal("🎓 PhD").withStyle(ChatFormatting.LIGHT_PURPLE), phdLore, phdClickable));

        examColumns.clear();
        List<Rank> next = d.rank().next();
        // Slot 0 is info and slot 1 the PhD button; exams sit in the middle, class switches fill the free slots from the right.
        int[] cols = switch (next.size()) {
            case 1 -> new int[]{4};
            case 2 -> new int[]{3, 5};
            case 3 -> new int[]{3, 4, 5};
            default -> new int[]{2, 3, 4, 5};
        };
        for (int i = 0; i < next.size() && i < cols.length; i++) {
            Rank r = next.get(i);
            int projected = d.xp() + v;
            String why = Career.promotionBlocker(owner, r, projected);
            List<Component> lore = new ArrayList<>();
            lore.add(line("Needs " + r.xpRequired + " XP", projected >= r.xpRequired ? ChatFormatting.GREEN : ChatFormatting.RED));
            Item key = r.keyItem();
            if (key != null) lore.add(line((r.consumesKey() ? "Uses 1× " : "Own a ") + new ItemStack(key).getHoverName().getString(),
                    Career.countItem(owner, key) > 0 ? ChatFormatting.GREEN : ChatFormatting.RED));
            lore.add(line("The exam is a boss fight: beat the examiner in " + nl.hospimc.world.Exams.timeLimitMinutes(r) + " minutes.", ChatFormatting.GRAY));
            for (String perk : Career.perksOf(r)) lore.add(line("⭐ " + perk, ChatFormatting.YELLOW));
            lore.add(Component.empty());
            lore.add(why == null ? line("▶ Click to take the exam", ChatFormatting.YELLOW) : line("✖ " + why, ChatFormatting.RED));
            icons.setItem(cols[i], icon(Items.PAPER, Component.literal("🎓 Exam: " + r.displayName).withStyle(r.color), lore, why == null));
            while (examColumns.size() <= cols[i]) examColumns.add(null);
            examColumns.set(cols[i], r);
        }
        java.util.Arrays.fill(switchColumns, null);
        List<Rank> sw = Career.switchTargets(d.rank());
        List<Integer> free = new ArrayList<>();
        for (int slot = 8; slot >= 2; slot--) {
            final int s0 = slot;
            if (java.util.Arrays.stream(cols).limit(next.size()).noneMatch(c -> c == s0) && !(next.isEmpty() && slot == 4)) free.add(slot);
        }
        for (int i = 0; i < sw.size() && i < free.size(); i++) {
            Rank r = sw.get(i);
            int slot = free.get(i);
            String why = Career.switchBlocker(owner, r);
            List<Component> lore = new ArrayList<>();
            lore.add(line("Retrain to another class of your tier.", ChatFormatting.GRAY));
            lore.add(line("Costs " + Career.switchCostText(r) + ". No exam.", ChatFormatting.GOLD));
            lore.add(line("Needs " + r.xpRequired + " XP", d.xp() >= r.xpRequired ? ChatFormatting.GREEN : ChatFormatting.RED));
            lore.add(line("You can craft the new instruments; armor", ChatFormatting.GRAY));
            lore.add(line("of your old class comes off.", ChatFormatting.GRAY));
            lore.add(Component.empty());
            lore.add(why == null ? line("▶ Click to switch", ChatFormatting.YELLOW) : line("✖ " + why, ChatFormatting.RED));
            icons.setItem(slot, icon(Items.COMPASS, Component.literal("🔄 Switch to " + r.fullName()).withStyle(r.color), lore, why == null));
            switchColumns[slot] = r;
        }
        if (next.isEmpty()) {
            icons.setItem(4, icon(Items.NETHER_STAR, Component.literal("Fully trained").withStyle(ChatFormatting.GOLD),
                    List.of(line("Congratulations, Professor!", ChatFormatting.GRAY),
                            line("Time to write your own textbook.", ChatFormatting.DARK_GRAY)), true));
        }
    }

    @Override
    protected void onButton(int column, ServerPlayer player) {
        if (column == 1) {
            player.closeContainer(); // banks the items first (see removed)
            nl.hospimc.ui.Dossier.askPhd(player, () -> stillValid(player));
            return;
        }
        if (column == 2) {
            player.closeContainer(); // banks the items first (see removed)
            nl.hospimc.ui.Dossier.open(player, nl.hospimc.ui.Dossier.Source.STUDY_DESK, pos, nl.hospimc.world.Claims.hospitalOf(player), "tree");
            return;
        }
        if (column >= 0 && column < 9 && switchColumns[column] != null) {
            Rank target = switchColumns[column];
            player.closeContainer();
            nl.hospimc.ui.Dossier.askSwitch(player, target, () -> stillValid(player));
            return;
        }
        Rank r = column < examColumns.size() ? examColumns.get(column) : null;
        if (r == null) return;
        player.closeContainer(); // banks the items first (see removed)
        nl.hospimc.ui.Dossier.askExam(player, r, () -> stillValid(player));
    }

    @Override
    public void broadcastChanges() {
        if (value() != lastValue) refreshIcons();
        super.broadcastChanges();
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (studied || !(player instanceof ServerPlayer sp)) return;
        studied = true;
        int raw = 0;
        for (int i = 0; i < storage.getContainerSize(); i++) {
            ItemStack s = storage.removeItemNoUpdate(i);
            if (s.isEmpty()) continue;
            if (s.getItem() instanceof ResourceItem r && r.xpValue > 0) raw += r.xpValue * s.getCount();
            else Career.give(sp, s);
        }
        if (raw > 0) {
            int gained = Career.study(sp, raw);
            sp.sendSystemMessage(Component.literal("📚 You studied: +" + gained + " XP").withStyle(ChatFormatting.GREEN));
        }
    }
}
