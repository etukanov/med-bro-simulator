package nl.hospimc.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import nl.hospimc.career.Career;
import nl.hospimc.registry.ModBlocks;
import nl.hospimc.registry.ModItems;
import nl.hospimc.world.RoomDecor;

/** The microwave of the Cafeteria: one piece of food at a time, no fuel. Whatever you put in, the room smells of fish. */
public class MicrowaveBlock extends FurnitureBlock implements EntityBlock {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    /** As long as a furnace takes. */
    public static final int TIME = 200;

    public MicrowaveBlock(Properties props) {
        super(props, box(0, 0, 1, 16, 16, 16));
        registerDefaultState(defaultBlockState().setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(LIT);
    }

    /** What this turns into when you heat it: the cooked version, or the same thing but warm. Empty if it isn't food. */
    static ItemStack heated(ServerLevel level, ItemStack food) {
        SingleRecipeInput in = new SingleRecipeInput(food);
        var recipe = level.recipeAccess().getRecipeFor(RecipeType.SMOKING, in, level);
        if (recipe.isPresent()) return recipe.get().value().assemble(in);
        return food.has(DataComponents.FOOD) || food.is(ModItems.COFFEE) ? food.copyWithCount(1) : ItemStack.EMPTY;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty()) return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (!(player instanceof ServerPlayer p) || !(level.getBlockEntity(pos) instanceof Entity oven)) return InteractionResult.SUCCESS;
        if (!oven.food.isEmpty()) return useWithoutItem(state, level, pos, player, hit);
        if (RoomDecor.tooSoon(p)) return InteractionResult.SUCCESS;   // you were still holding the button to take the last one out
        if (heated(p.level(), stack).isEmpty()) RoomDecor.say(p, "That's not food. It says so on the door.");
        else oven.start(stack.consumeAndReturn(1, p), p);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer p) || !(level.getBlockEntity(pos) instanceof Entity oven) || RoomDecor.tooSoon(p)) return InteractionResult.SUCCESS;
        if (oven.food.isEmpty()) RoomDecor.say(p, "Empty, apart from what exploded in it last week. Hold some food.");
        else if (oven.left > 0) RoomDecor.say(p, "Another " + (oven.left + 19) / 20 + " seconds. Staring doesn't help.");
        else {
            ItemStack out = oven.food;
            oven.food = ItemStack.EMPTY;
            oven.setChanged();
            level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.5f, 1.6f);
            RoomDecor.say(p, out.getHoverName().getString() + ". Lava on the outside, ice in the middle.");
            Career.give(p, out);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Entity(pos, state); }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlocks.MICROWAVE_ENTITY) return null;
        return (BlockEntityTicker<T>) (BlockEntityTicker<Entity>) (l, pos, s, oven) -> { if (oven.left > 0) oven.turn((ServerLevel) l); };
    }

    public static class Entity extends BlockEntity {
        /** What is on the plate: raw while it turns, heated when it's done. */
        ItemStack food = ItemStack.EMPTY;
        /** Ticks to go. */
        int left;
        private String cook = "";

        public Entity(BlockPos pos, BlockState state) { super(ModBlocks.MICROWAVE_ENTITY, pos, state); }

        public ItemStack food() { return food; }

        void start(ItemStack one, ServerPlayer p) {
            food = one;
            left = TIME;
            cook = p.getPlainTextName();
            setChanged();
            level.setBlock(worldPosition, getBlockState().setValue(LIT, true), Block.UPDATE_ALL);
            level.playSound(null, worldPosition, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.5f, 1.6f);
        }

        void turn(ServerLevel sl) {
            setChanged();
            if (left % 20 == 0) sl.playSound(null, worldPosition, SoundEvents.MINECART_INSIDE, SoundSource.BLOCKS, 0.08f, 0.5f);
            if (--left > 0) return;
            boolean fish = food.is(net.minecraft.tags.ItemTags.FISHES);
            ItemStack out = heated(sl, food);
            if (!out.isEmpty()) food = out;   // a recipe can disappear while the server is off
            sl.setBlock(worldPosition, getBlockState().setValue(LIT, false), Block.UPDATE_ALL);
            RoomDecor.ding(sl, worldPosition, fish, cook);
        }

        @Override
        protected void loadAdditional(ValueInput in) {
            super.loadAdditional(in);
            food = in.read("food", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
            left = in.getIntOr("left", 0);
            cook = in.getStringOr("cook", "");
        }

        @Override
        protected void saveAdditional(ValueOutput out) {
            super.saveAdditional(out);
            out.store("food", ItemStack.OPTIONAL_CODEC, food);
            out.putInt("left", left);
            out.putString("cook", cook);
        }

        @Override
        public void preRemoveSideEffects(BlockPos pos, BlockState state) {
            if (level != null) Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), food);
            food = ItemStack.EMPTY;
            super.preRemoveSideEffects(pos, state);
        }
    }
}
