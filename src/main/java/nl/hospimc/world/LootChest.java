package nl.hospimc.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The chest a call's mini-boss leaves behind, with everything it drops. An ordinary chest that anybody can open (rivals too),
 * but it disappears once it is empty. After a server restart it stays behind as a normal chest, loot included.
 */
public final class LootChest {
    private static final int REACH = 5;
    /** The chests that go away when they are empty. */
    private static final Set<GlobalPos> PLACED = new HashSet<>();

    private LootChest() {}

    static void clear() { PLACED.clear(); }

    /** Puts the loot in a chest where the boss fell. Returns null if there is no room for one: then it lies on the floor. */
    static BlockPos leave(ServerLevel level, LivingEntity boss, List<ItemStack> loot) {
        BlockPos pos = findSpot(level, boss.blockPosition());
        // Above the void, in lava, up a pole...: next to whoever is close by instead.
        Player near = level.getNearestPlayer(boss, 64);
        if (pos == null && near != null) pos = findSpot(level, near.blockPosition());
        if (pos != null) {
            Direction facing = near == null ? Direction.NORTH : near.getDirection().getOpposite();
            level.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing)
                    .setValue(ChestBlock.WATERLOGGED, level.getFluidState(pos).is(FluidTags.WATER)));
        }
        if (pos == null || !(level.getBlockEntity(pos) instanceof ChestBlockEntity chest)) {
            for (ItemStack s : loot) Block.popResource(level, boss.blockPosition(), s);
            return null;
        }
        chest.applyComponents(DataComponentMap.builder().set(DataComponents.CUSTOM_NAME, Component.literal("Call loot")).build(), DataComponentPatch.EMPTY);
        int slot = 0;
        for (ItemStack s : loot) {
            while (!s.isEmpty()) {
                ItemStack part = s.split(s.getMaxStackSize());
                if (slot < chest.getContainerSize()) chest.setItem(slot++, part);
                else Block.popResource(level, pos.above(), part);
            }
        }
        PLACED.add(GlobalPos.of(level.dimension(), pos));
        level.playSound(null, pos, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 1f, 0.8f);
        return pos;
    }

    /** The closest free block with a floor and room for the lid, not where a player stands and never on hospital grounds (only its members could open it there). */
    private static BlockPos findSpot(ServerLevel level, BlockPos center) {
        for (BlockPos pos : BlockPos.withinManhattan(center, REACH)) {
            if (level.isInWorldBounds(pos) && level.isLoaded(pos) && isFree(level, pos) && isFree(level, pos.above())
                    && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                    && level.getEntitiesOfClass(Player.class, new AABB(pos)).isEmpty() && Claims.ownerAt(level, pos) == null) return pos.immutable();
        }
        return null;
    }

    /** Air, water or something like grass or snow, but not lava. */
    private static boolean isFree(ServerLevel level, BlockPos pos) {
        BlockState at = level.getBlockState(pos);
        return at.canBeReplaced() && !level.getFluidState(pos).is(FluidTags.LAVA);
    }

    /** Once a second: a little sparkle on every chest with loot, and the empty ones go away when nobody looks into them. */
    static void tick(MinecraftServer s) {
        if (PLACED.isEmpty() || s.getTickCount() % 20 != 0) return;
        PLACED.removeIf(at -> {
            ServerLevel level = s.getLevel(at.dimension());
            BlockPos pos = at.pos();
            if (level == null) return true;
            if (!level.isLoaded(pos)) return false;
            if (!(level.getBlockEntity(pos) instanceof ChestBlockEntity chest)) return true;   // mined or blown up: vanilla drops what was in it
            if (!chest.isEmpty()) {
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 4, 0.35, 0.2, 0.35, 0);
                return false;
            }
            if (ChestBlockEntity.getOpenCount(level, pos) > 0) return false;
            level.sendParticles(ParticleTypes.POOF, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 12, 0.3, 0.3, 0.3, 0.02);
            level.setBlockAndUpdate(pos, level.getFluidState(pos).createLegacyBlock());
            return true;
        });
    }
}
