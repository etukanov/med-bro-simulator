package nl.hospimc.menu;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import nl.hospimc.block.HospitalSignBlock;
import nl.hospimc.block.HospitalSignBlock.Arrow;
import nl.hospimc.registry.ModBlocks;
import nl.hospimc.world.Rooms.Room;

import java.util.List;

/** Picking what a hospital sign says: the special rooms, and below them the arrow. Every click changes the sign at once. */
public class HospitalSignMenu extends ButtonMenu {
    private static final int[] ROOM_SLOTS = {1, 2, 3, 4, 5, 6, 7, 10, 11, 12, 14, 15, 16, 13};
    private static final int LEFT = 20, NONE = 22, RIGHT = 24;
    private final ServerPlayer viewer;
    /** The player stands behind the sign, where left and right are swapped. */
    private final boolean behind;

    public HospitalSignMenu(int id, Inventory inv, ServerPlayer viewer, BlockPos pos) {
        super(MenuType.GENERIC_9x3, id, inv, new SimpleContainer(0), 3, 0, 3, pos, ModBlocks.HOSPITAL_SIGN);
        BlockState s = sign(viewer);
        Direction f = s == null ? Direction.NORTH : s.getValue(HospitalSignBlock.FACING);
        behind = (viewer.getX() - pos.getX() - .5) * f.getStepX() + (viewer.getZ() - pos.getZ() - .5) * f.getStepZ() < 0;
        this.viewer = viewer;
        refreshIcons();
    }

    private BlockState sign(ServerPlayer p) {
        BlockState s = p.level().getBlockState(pos);
        return s.is(ModBlocks.HOSPITAL_SIGN) ? s : null;
    }

    private Arrow seen(Arrow a) { return behind ? a.fromBehind() : a; }

    @Override
    protected void refreshIcons() {
        BlockState s = sign(viewer);
        if (s == null) return;
        for (int i = 0; i < 27; i++) icons.setItem(i, icon(Items.STAINED_GLASS_PANE.gray(), Component.literal(" "), List.of(), false));
        for (Room r : Room.values()) {
            boolean on = s.getValue(HospitalSignBlock.ROOM) == r;
            icons.setItem(ROOM_SLOTS[r.ordinal()], icon(r.block().asItem(), Component.literal(r.displayName).withStyle(on ? ChatFormatting.GREEN : ChatFormatting.AQUA),
                    List.of(line(joke(r), ChatFormatting.GRAY), line(on ? "On the sign now" : "Click to put it on the sign", ChatFormatting.YELLOW)), on));
        }
        arrow(LEFT, Arrow.LEFT, "Arrow to the left");
        arrow(NONE, Arrow.NONE, "No arrow: it's right here");
        arrow(RIGHT, Arrow.RIGHT, "Arrow to the right");
    }

    private void arrow(int slot, Arrow a, String name) {
        boolean on = seen(sign(viewer).getValue(HospitalSignBlock.ARROW)) == a;
        icons.setItem(slot, icon(a == Arrow.NONE ? Items.BARRIER : Items.ARROW, Component.literal(name).withStyle(on ? ChatFormatting.GREEN : ChatFormatting.AQUA),
                List.of(line(on ? "On the sign now" : a == Arrow.NONE ? "Click to pick" : "As you see it from where you stand", ChatFormatting.YELLOW)), on));
    }

    @Override
    protected void onButton(int column, ServerPlayer p) {
        BlockState s = sign(p);
        if (s == null || !stillValid(p)) return;
        BlockState now = switch (column) {
            case LEFT -> s.setValue(HospitalSignBlock.ARROW, seen(Arrow.LEFT));
            case NONE -> s.setValue(HospitalSignBlock.ARROW, Arrow.NONE);
            case RIGHT -> s.setValue(HospitalSignBlock.ARROW, seen(Arrow.RIGHT));
            default -> {
                for (Room r : Room.values()) if (ROOM_SLOTS[r.ordinal()] == column) yield s.setValue(HospitalSignBlock.ROOM, r);
                yield s;
            }
        };
        if (now != s) p.level().setBlock(pos, now, 3);
    }

    private static String joke(Room r) {
        return switch (r) {
            case PHARMACY -> "Everything is out of stock, except paracetamol.";
            case WAITING_ROOM -> "Magazines from 2009 included.";
            case CAFETERIA -> "Follow the smell. Or don't.";
            case LAB -> "Your sample was haemolysed. Again.";
            case ICU -> "Beeping is normal. No beeping is not.";
            case EMERGENCY -> "Only four hours from this sign.";
            case OPERATING_ROOM -> "Fasting since yesterday, moved to tomorrow.";
            case FACTURATIE -> "The most painful room in the building.";
            case RADIOLOGY -> "Any metal on you? Any metal in you?";
            case LECTURE_HALL -> "Quiet please, people are sleeping.";
            case HELIPAD -> "Hold on to your wig.";
            case PATHOLOGY -> "Nobody ever complains here.";
            case PAAZ -> "And how does this sign make you feel?";
            case WARD -> "Visiting hours: now. No, now.";
        };
    }
}
