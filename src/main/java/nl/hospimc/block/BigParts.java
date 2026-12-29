package nl.hospimc.block;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import nl.hospimc.world.Claims;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The blocks one large machine is made of, seen from the front: PART 1 is the front left one (the machine itself: it drops the item and, for a
 * room block, is the room block), then to the right, then the row behind it, then the layer above. The model comes from tools/big_furniture.py and
 * is drawn by one of the blocks; sizes and order must stay the same there.
 *
 * <p>PART 0 is a machine of a single block. The MRI scanner, the lab bench and the ICU monitor were that small before 2.2.0, and those that already
 * stand in a hospital stay small and keep working until somebody places them again.
 */
public final class BigParts {
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 10);
    /** The machine as it was, in one block. */
    public static final int OLD = 0;
    public static final int MAIN = 1;

    /** One block of the machine, counted from the front left one. */
    private record Cell(int right, int up, int back) {}

    private final int wide, high, deep;
    private final List<Cell> cells = new ArrayList<>();
    private final List<Map<Direction, VoxelShape>> shapes = new ArrayList<>();

    /**
     * highFrom: the first row from the front that is as high as the machine; the rows before it are one block high.
     * boxes: the shape, seen from the front in 1/16 blocks: {left, bottom, front, right, top, back}, up to 16 times the size.
     */
    public BigParts(int wide, int high, int deep, int highFrom, double[]... boxes) {
        this.wide = wide;
        this.high = high;
        this.deep = deep;
        for (int up = 0; up < high; up++) for (int back = up == 0 ? 0 : highFrom; back < deep; back++) for (int right = 0; right < wide; right++) {
            cells.add(new Cell(right, up, back));
            VoxelShape shape = Shapes.empty();
            for (double[] b : boxes) {
                double x0 = Math.max(b[0] - right * 16, 0), y0 = Math.max(b[1] - up * 16, 0), z0 = Math.max(b[2] - back * 16, 0);
                double x1 = Math.min(b[3] - right * 16, 16), y1 = Math.min(b[4] - up * 16, 16), z1 = Math.min(b[5] - back * 16, 16);
                if (x0 < x1 && y0 < y1 && z0 < z1) shape = Shapes.or(shape, FurnitureBlock.box(x0, y0, z0, x1, y1, z1));
            }
            shapes.add(Shapes.rotateHorizontal(shape));
        }
    }

    /** For a machine of one block that shares its code with the large ones. */
    public static BigParts single(double[]... boxes) { return new BigParts(1, 1, 1, 0, boxes); }

    public static double[] at(double x0, double y0, double z0, double x1, double y1, double z1) { return new double[]{x0, y0, z0, x1, y1, z1}; }

    private boolean known(int part) { return part >= MAIN && part <= cells.size(); }

    VoxelShape shape(BlockState state) {
        int part = state.getValue(PART);
        return shapes.get(known(part) ? part - 1 : 0).get(state.getValue(FurnitureBlock.FACING));
    }

    private static BlockPos move(BlockPos from, Cell c, Direction facing, int times) {
        Direction back = facing.getOpposite();
        return from.relative(back.getClockWise(), c.right * times).relative(back, c.back * times).above(c.up * times);
    }

    /** Where the block is that everything about this machine happens in. */
    public BlockPos main(BlockState state, BlockPos pos) {
        int part = state.getValue(PART);
        return known(part) ? move(pos, cells.get(part - 1), state.getValue(FurnitureBlock.FACING), -1) : pos;
    }

    private static boolean is(BlockState wanted, int part, BlockState found) {
        return found.is(wanted.getBlock()) && found.getValue(PART) == part && found.getValue(FurnitureBlock.FACING) == wanted.getValue(FurnitureBlock.FACING);
    }

    /** False if the block on this side should be another part of the same machine, and isn't any more. */
    boolean holds(BlockState state, Direction side, BlockState neighbour) {
        int part = state.getValue(PART);
        if (!known(part)) return true;
        Cell c = cells.get(part - 1);
        Direction back = state.getValue(FurnitureBlock.FACING).getOpposite(), right = back.getClockWise();
        Cell next = side == Direction.UP ? new Cell(c.right, c.up + 1, c.back) : side == Direction.DOWN ? new Cell(c.right, c.up - 1, c.back)
                : side == right ? new Cell(c.right + 1, c.up, c.back) : side == right.getOpposite() ? new Cell(c.right - 1, c.up, c.back)
                : side == back ? new Cell(c.right, c.up, c.back + 1) : new Cell(c.right, c.up, c.back - 1);
        int other = cells.indexOf(next) + 1;
        return other == 0 || is(state, other, neighbour);
    }

    /**
     * What goes in the block you clicked: the front left of the machine or, if there is no room to the right of it, the front right.
     * Null if it doesn't fit, and then it tells how much room it needs.
     */
    BlockState place(BlockState machine, BlockPlaceContext ctx) {
        Direction facing = ctx.getHorizontalDirection().getOpposite();
        BlockState state = machine.setValue(FurnitureBlock.FACING, facing);
        for (int right = 0; right < wide; right++) {
            BlockPos main = move(ctx.getClickedPos(), new Cell(right, 0, 0), facing, -1);
            if (fits(state, ctx, main)) return state.setValue(PART, MAIN + right);
        }
        if (ctx.getPlayer() instanceof ServerPlayer p) p.sendOverlayMessage(Component.literal("📐 Doesn't fit. Needs free space: " + wide + " wide, " + deep + " deep and " + high + " high"
                + (Claims.ownerAt(p.level(), ctx.getClickedPos()) == null ? "." : ", inside the hospital border.")).withStyle(ChatFormatting.RED));
        return null;
    }

    private boolean fits(BlockState state, BlockPlaceContext ctx, BlockPos main) {
        Level level = ctx.getLevel();
        UUID owner = level.isClientSide() ? null : Claims.ownerAt(level, ctx.getClickedPos());
        for (int i = 0; i < cells.size(); i++) {
            BlockPos at = move(main, cells.get(i), state.getValue(FurnitureBlock.FACING), 1);
            if (level.isOutsideBuildHeight(at) || !level.getWorldBorder().isWithinBounds(at) || !level.getBlockState(at).canBeReplaced(ctx)
                    || !level.isUnobstructed(state.setValue(PART, i + 1), at, CollisionContext.empty())) return false;
            if (!level.isClientSide() && !java.util.Objects.equals(owner, Claims.ownerAt(level, at))) return false;
        }
        return true;
    }

    /** The first block stands: adds the others. */
    void finish(Level level, BlockPos pos, BlockState state) {
        if (level.isClientSide() || !known(state.getValue(PART))) return;
        BlockPos main = main(state, pos);
        for (int i = 0; i < cells.size(); i++) if (i + 1 != state.getValue(PART)) level.setBlock(move(main, cells.get(i), state.getValue(FurnitureBlock.FACING), 1), state.setValue(PART, i + 1), 3);
    }

    /** In creative, breaking another part must not leave a drop from the main one. */
    void breaking(Level level, BlockPos pos, BlockState state, Player player) {
        BlockPos main = main(state, pos);
        if (!level.isClientSide() && player.isCreative() && !main.equals(pos) && is(state, MAIN, level.getBlockState(main))) level.setBlock(main, Blocks.AIR.defaultBlockState(), 35);
    }

    /** Changes the whole machine, for example to its version with the light on. */
    public <T extends Comparable<T>> void set(Level level, BlockPos main, Property<T> property, T value) {
        BlockState state = level.getBlockState(main);
        if (!known(state.getValue(PART))) {
            level.setBlock(main, state.setValue(property, value), 3);
            return;
        }
        for (int i = 0; i < cells.size(); i++) {
            BlockPos at = move(main, cells.get(i), state.getValue(FurnitureBlock.FACING), 1);
            BlockState s = level.getBlockState(at);
            if (is(state, i + 1, s)) level.setBlock(at, s.setValue(property, value), 3);
        }
    }
}
