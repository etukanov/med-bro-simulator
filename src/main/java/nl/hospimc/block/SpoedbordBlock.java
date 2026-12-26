package nl.hospimc.block;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import nl.hospimc.menu.SpoedbordMenu;
import nl.hospimc.registry.ModBlocks;
import nl.hospimc.world.Claims;

import java.util.Map;

/**
 * The Spoedbord: the emergency board in your hospital where you take calls (raids). See {@link nl.hospimc.world.Calls}.
 * A digital screen of 3 by 2 blocks that hangs on the wall you click, or stands on legs anywhere else. FACING is where its front looks.
 * The {@link Part#BOTTOM} block is the one that counts: it holds the screen, and it is the Spoedarts' address.
 */
public class SpoedbordBlock extends Block implements EntityBlock {
    /** Which piece of the screen a block is, seen from the front. SINGLE = the small one-block board from worlds from before it was a screen. */
    public enum Part implements StringRepresentable {
        SINGLE(0, 0), BOTTOM_LEFT(-1, 0), BOTTOM(0, 0), BOTTOM_RIGHT(1, 0), TOP_LEFT(-1, 1), TOP(0, 1), TOP_RIGHT(1, 1);

        /** Blocks to the right of and above the bottom middle. */
        final int right, up;

        Part(int right, int up) {
            this.right = right;
            this.up = up;
        }

        @Override
        public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }

        private Part flipped() {
            for (Part p : values()) if (this != SINGLE && p != SINGLE && p.right == -right && p.up == up) return p;
            return this;
        }
    }

    /** The clicked block becomes the first of these that fits: the bottom middle if possible. */
    private static final Part[] BIG = {Part.BOTTOM, Part.TOP, Part.BOTTOM_LEFT, Part.BOTTOM_RIGHT, Part.TOP_LEFT, Part.TOP_RIGHT};

    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty STANDING = BooleanProperty.create("standing");
    private static final Map<Direction, VoxelShape> WALL = Map.of(
            Direction.NORTH, Block.box(0, 0, 14, 16, 16, 16), Direction.SOUTH, Block.box(0, 0, 0, 16, 16, 2),
            Direction.WEST, Block.box(14, 0, 0, 16, 16, 16), Direction.EAST, Block.box(0, 0, 0, 2, 16, 16));
    private static final VoxelShape STAND_X = Block.box(6.5, 0, 0, 9.5, 16, 16), STAND_Z = Block.box(0, 0, 6.5, 16, 16, 9.5);

    public SpoedbordBlock(Properties props) {
        super(props);
        // Boards from before they had a direction load as this: one block, on legs, so they never need a wall.
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(STANDING, true).setValue(PART, Part.SINGLE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING, STANDING, PART); }

    /** Where a piece goes when the bottom middle is at base. A viewer in front of it looks against FACING. */
    private static BlockPos at(BlockPos base, Direction facing, Part part) {
        return base.relative(facing.getCounterClockWise(), part.right).above(part.up);
    }

    /** The bottom middle of the screen that the block at pos is a piece of. */
    public static BlockPos base(BlockPos pos, BlockState state) {
        Part part = state.getValue(PART);
        return pos.relative(state.getValue(FACING).getClockWise(), part.right).below(part.up);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction side = ctx.getClickedFace();
        boolean wall = side.getAxis().isHorizontal() && !ctx.replacingClickedOnBlock();
        BlockState state = defaultBlockState().setValue(STANDING, !wall).setValue(FACING, wall ? side : ctx.getHorizontalDirection().getOpposite());
        // On a wall: rather shifted a block than sticking out past the wall.
        for (int pass = wall ? 0 : 1; pass < 2; pass++) for (Part part : BIG) {
            BlockState s = state.setValue(PART, part);
            if (!wall && part.up != (side == Direction.DOWN ? 1 : 0)) continue;   // on the floor, the clicked block is always a bottom one
            if (fits(ctx, s, pass == 0)) return s;
        }
        if (ctx.getPlayer() instanceof ServerPlayer p)
            p.sendOverlayMessage(Component.literal("The Spoedbord needs a free space 3 blocks wide and 2 blocks high.").withStyle(ChatFormatting.RED));
        return null;
    }

    private static boolean fits(BlockPlaceContext ctx, BlockState state, boolean backed) {
        Level level = ctx.getLevel();
        Direction f = state.getValue(FACING);
        BlockPos base = base(ctx.getClickedPos(), state);
        for (Part part : BIG) {
            BlockPos p = at(base, f, part);
            if (level.isOutsideBuildHeight(p) || !level.getWorldBorder().isWithinBounds(p) || !level.getBlockState(p).canBeReplaced()) return false;
            if (ctx.getPlayer() != null && !Claims.mayEdit(ctx.getPlayer(), level, p)) return false;
            if (backed && !level.getBlockState(p.relative(f.getOpposite())).isFaceSturdy(level, p.relative(f.getOpposite()), f)) return false;
        }
        return true;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity by, ItemStack stack) {
        super.setPlacedBy(level, pos, state, by, stack);
        if (level.isClientSide() || state.getValue(PART) == Part.SINGLE) return;
        BlockPos base = base(pos, state);
        for (Part part : BIG) if (part != state.getValue(PART))
            level.setBlock(at(base, state.getValue(FACING), part), state.setValue(PART, part), Block.UPDATE_ALL);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return hasScreen(state) ? new SpoedbordBlockEntity(pos, state) : null; }

    private static boolean hasScreen(BlockState state) { return state.getValue(PART) == Part.SINGLE || state.getValue(PART) == Part.BOTTOM; }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlocks.SPOEDBORD_ENTITY) return null;
        return (BlockEntityTicker<T>) (BlockEntityTicker<SpoedbordBlockEntity>) SpoedbordBlockEntity::tick;
    }

    /** Boards from before they were screens have no screen data in their chunk: give them some, or they'd stay dark. */
    public static void init() {
        ServerChunkEvents.CHUNK_LOAD.register((level, chunk, isNew) -> {
            if (isNew) return;
            LevelChunkSection[] sections = chunk.getSections();
            for (int i = 0; i < sections.length; i++) {
                if (sections[i].hasOnlyAir() || !sections[i].maybeHas(s -> s.is(ModBlocks.SPOEDBORD))) continue;
                BlockPos corner = new BlockPos(chunk.getPos().getMinBlockX(), SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(i)), chunk.getPos().getMinBlockZ());
                for (BlockPos p : BlockPos.betweenClosed(corner, corner.offset(15, 15, 15))) {
                    BlockState s = chunk.getBlockState(p);
                    if (s.is(ModBlocks.SPOEDBORD) && hasScreen(s)) chunk.getBlockEntity(p.immutable(), LevelChunk.EntityCreationType.IMMEDIATE);
                }
            }
        });
    }

    @Override
    protected VoxelShape getOcclusionShape(BlockState state) { return Shapes.empty(); }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        Direction f = state.getValue(FACING);
        return !state.getValue(STANDING) ? WALL.get(f) : f.getAxis() == Direction.Axis.X ? STAND_X : STAND_Z;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation r) { return state.setValue(FACING, r.rotate(state.getValue(FACING))); }

    @Override
    protected BlockState mirror(BlockState state, Mirror m) {
        BlockState s = rotate(state, m.getRotation(state.getValue(FACING)));
        return m == Mirror.NONE ? s : s.setValue(PART, s.getValue(PART).flipped());
    }

    /** The free floor next to the board's front where the Spoedarts stands, or null if there is no room. */
    public static BlockPos besideFront(Level level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (!(s.getBlock() instanceof SpoedbordBlock)) return null;
        Direction f = s.getValue(FACING);
        BlockPos front = pos.relative(f);
        int side = s.getValue(PART) == Part.SINGLE ? 1 : 2;   // not in front of the screen, if there's room
        for (BlockPos at : new BlockPos[]{front.relative(f.getClockWise(), side), front.relative(f.getCounterClockWise(), side),
                front.relative(f.getClockWise()), front.relative(f.getCounterClockWise()), front.relative(f)}) {
            for (int down = 0; down <= 2; down++) {   // a board on the wall hangs above the floor
                BlockPos feet = at.below(down);
                if (!level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()) break;
                if (level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP)
                        && level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty()) return feet;
            }
        }
        return null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer p) open(p, base(pos, state));
        return InteractionResult.SUCCESS;
    }

    /** Opens the board's menu, and calls the Spoedarts over if the hospital has a working Emergency Department. */
    public static void open(ServerPlayer p, BlockPos pos) {
        java.util.UUID h = Claims.ownerAt(p.level(), pos);
        if (h != null && h.equals(Claims.hospitalOf(p))) nl.hospimc.world.Doctors.atBoard(p.level(), pos, h, p);
        p.openMenu(new SimpleMenuProvider((id, inv, pl) -> new SpoedbordMenu(id, inv, p, pos), Component.literal("Spoedbord")));
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos, boolean moved) {
        // One piece gone, all gone. Whoever broke it already got the one item.
        BlockPos base = base(pos, state);
        if (state.getValue(PART) != Part.SINGLE) for (Part part : BIG) {
            BlockPos p = at(base, state.getValue(FACING), part);
            if (level.getBlockState(p) == state.setValue(PART, part)) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        // The Spoedarts goes home when the board is gone.
        for (var m : level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new net.minecraft.world.phys.AABB(base).inflate(6),
                m -> base.equals(nl.hospimc.world.Doctors.anchorOf(m)))) m.discard();
        super.affectNeighborsAfterRemoval(state, level, pos, moved);
    }
}
