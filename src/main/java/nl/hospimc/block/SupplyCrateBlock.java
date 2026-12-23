package nl.hospimc.block;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import nl.hospimc.item.GearTier;
import nl.hospimc.world.LootHooks;

/**
 * A medical supply crate (Common, Rare or Legendary), found in structures: open it (right-click) for a random roll of
 * medical loot, then it is gone. Mining it keeps it closed.
 */
public class SupplyCrateBlock extends Block {
    public final GearTier tier;

    public SupplyCrateBlock(Properties props, GearTier tier) {
        super(props);
        this.tier = tier;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        sl.removeBlock(pos, false);
        for (ItemStack s : LootHooks.rollSupplyCrate(sl.getRandom(), tier)) Block.popResource(sl, pos, s);
        sl.playSound(null, pos, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 1f, 0.8f);
        if (tier == GearTier.LEGENDARY) sl.playSound(null, pos, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.BLOCKS, 0.7f, 1f);
        sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 15 * tier.stars, 0.4, 0.4, 0.4, 0.2);
        p.sendOverlayMessage(Component.literal("📦 You opened a " + tier.label + " supply crate.")
                .withStyle(tier == GearTier.COMMON ? ChatFormatting.WHITE : tier.color));
        return InteractionResult.SUCCESS;
    }
}
