package nl.hospimc.block;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import nl.hospimc.gear.Gear;
import nl.hospimc.registry.ModBlocks;

import java.util.Map;
import java.util.UUID;

/**
 * The Kleedkast (locker): right-click swaps what you wear (armor and both trinkets) with the outfit inside.
 * It belongs to whoever has clothes in it; an empty one is free for anyone. The block entity lives in the lower half.
 */
public class KleedkastBlock extends Block implements EntityBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    /** Someone's clothes are inside: the little sign by the lock turns from green to red. */
    public static final BooleanProperty TAKEN = BooleanProperty.create("taken");
    private static final Map<Direction, VoxelShape> SHAPES = Map.of(
            Direction.NORTH, Block.box(0, 0, 1, 16, 16, 16), Direction.SOUTH, Block.box(0, 0, 0, 16, 16, 15),
            Direction.WEST, Block.box(1, 0, 0, 16, 16, 16), Direction.EAST, Block.box(0, 0, 0, 15, 16, 16));
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    /** Holding the button clicks every 4 ticks. Without this pause you'd keep changing back and forth. */
    private static final int PAUSE = 8;

    public KleedkastBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HALF, DoubleBlockHalf.LOWER).setValue(TAKEN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING, HALF, TAKEN); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockPos above = ctx.getClickedPos().above();
        if (!ctx.getLevel().isInsideBuildHeight(above) || !ctx.getLevel().getBlockState(above).canBeReplaced(ctx)) return null;
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity by, ItemStack stack) {
        level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), 3);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
                                     BlockPos otherPos, BlockState other, RandomSource random) {
        DoubleBlockHalf half = state.getValue(HALF);
        if (dir == (half == DoubleBlockHalf.LOWER ? Direction.UP : Direction.DOWN)) {
            if (!other.is(this) || other.getValue(HALF) == half) return Blocks.AIR.defaultBlockState();
            return half == DoubleBlockHalf.UPPER ? state.setValue(TAKEN, other.getValue(TAKEN)) : state;
        }
        return super.updateShape(state, level, ticks, pos, dir, otherPos, other, random);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        // Creative: breaking the top must not leave a locker item from the bottom. The clothes inside still drop.
        if (!level.isClientSide() && player.preventsBlockDrops() && state.getValue(HALF) == DoubleBlockHalf.UPPER && level.getBlockState(pos.below()).is(this))
            level.setBlock(pos.below(), Blocks.AIR.defaultBlockState(), 35);
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected VoxelShape getOcclusionShape(BlockState state) { return Shapes.empty(); }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return SHAPES.get(state.getValue(FACING)); }

    @Override
    protected BlockState rotate(BlockState state, Rotation r) { return state.setValue(FACING, r.rotate(state.getValue(FACING))); }

    @Override
    protected BlockState mirror(BlockState state, Mirror m) { return rotate(state, m.getRotation(state.getValue(FACING))); }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? new Entity(pos, state) : null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        BlockPos base = state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos : pos.below();
        if (player instanceof ServerPlayer p && level.getBlockEntity(base) instanceof Entity locker) change(p, locker);
        return InteractionResult.SUCCESS;
    }

    private static void change(ServerPlayer p, Entity locker) {
        long now = p.level().getGameTime(), last = locker.lastClick;
        locker.lastClick = now;
        if (last >= 0 && now - last < PAUSE) return;
        if (locker.owner != null && !locker.owner.equals(p.getUUID())) {
            p.sendOverlayMessage(Component.literal("🔒 These are " + locker.ownerName + "'s clothes. Find your own locker.").withStyle(ChatFormatting.RED));
            return;
        }
        // Each stack moves from one place to the other, all within this one click: nothing is ever copied.
        SimpleContainer trinkets = Gear.of(p);
        boolean stuck = false, on = false, off = false;
        for (int i = 0; i < Entity.SIZE; i++) {
            boolean armor = i < ARMOR.length;
            int trinket = i - ARMOR.length;
            ItemStack worn = armor ? p.getItemBySlot(ARMOR[i]) : trinkets.getItem(trinket), stored = locker.outfit.get(i);
            if (worn.isEmpty() && stored.isEmpty()) continue;
            if (armor && !p.isCreative() && EnchantmentHelper.has(worn, EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE)) {   // Curse of Binding
                stuck = true;
                continue;
            }
            on |= !stored.isEmpty();
            off |= !worn.isEmpty();
            locker.outfit.set(i, worn);
            if (armor) p.setItemSlot(ARMOR[i], stored);
            else trinkets.setItem(trinket, stored);
        }
        if (!on && !off) {
            p.sendOverlayMessage(Component.literal(stuck ? "That's cursed. It won't come off, not even for a shower." : "The locker is empty, and you have nothing to put in it.").withStyle(ChatFormatting.GRAY));
            return;
        }
        locker.assign(p);
        p.level().playSound(null, locker.getBlockPos(), SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.6f, 1.4f);
        String text = on && off ? "👕 Changed. Your other outfit is in the locker." : on ? "👕 Dressed. The locker is empty again." : "👕 Your outfit is in the locker. Mind the draught.";
        p.sendOverlayMessage(Component.literal(text + (stuck ? " The cursed part stays on." : "")).withStyle(ChatFormatting.AQUA));
    }

    /** One outfit (head, chest, legs, feet, two trinkets) and whose it is. */
    public static class Entity extends BlockEntity {
        static final int SIZE = ARMOR.length + 2;
        public final NonNullList<ItemStack> outfit = NonNullList.withSize(SIZE, ItemStack.EMPTY);
        public UUID owner;
        String ownerName = "";
        long lastClick = -1;

        public Entity(BlockPos pos, BlockState state) {
            super(ModBlocks.KLEEDKAST_ENTITY, pos, state);
        }

        /** The locker is p's while something is inside, and nobody's when it's empty. */
        void assign(Player p) {
            boolean taken = outfit.stream().anyMatch(s -> !s.isEmpty());
            owner = taken ? p.getUUID() : null;
            ownerName = taken ? p.getPlainTextName() : "";
            setChanged();
            if (level != null && getBlockState().getValue(TAKEN) != taken) level.setBlock(worldPosition, getBlockState().setValue(TAKEN, taken), 3);
        }

        @Override
        protected void loadAdditional(ValueInput in) {
            super.loadAdditional(in);
            outfit.clear();
            ContainerHelper.loadAllItems(in, outfit);
            ownerName = in.getStringOr("owner_name", "");
            String o = in.getStringOr("owner", "");
            try { owner = o.isEmpty() ? null : UUID.fromString(o); } catch (IllegalArgumentException e) { owner = null; }
        }

        @Override
        protected void saveAdditional(ValueOutput out) {
            super.saveAdditional(out);
            ContainerHelper.saveAllItems(out, outfit);
            if (owner == null) return;
            out.putString("owner", owner.toString());
            out.putString("owner_name", ownerName);
        }

        @Override
        public void preRemoveSideEffects(BlockPos pos, BlockState state) {
            if (level != null) Containers.dropContents(level, pos, outfit);
            outfit.clear();
            super.preRemoveSideEffects(pos, state);
        }
    }
}
