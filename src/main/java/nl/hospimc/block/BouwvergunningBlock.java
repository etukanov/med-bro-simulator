package nl.hospimc.block;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;
import nl.hospimc.career.Career;
import nl.hospimc.registry.ModItems;
import nl.hospimc.world.Annexes;
import nl.hospimc.world.Border;
import nl.hospimc.world.Claims;
import nl.hospimc.world.Hospital;

import java.util.UUID;

/** The Bouwvergunning: the yellow building-permit poster. Where a UZ places it, the hospital grows an annex. See {@link Annexes}. */
public class BouwvergunningBlock extends FurnitureBlock {
    public BouwvergunningBlock(Properties props, VoxelShape north) { super(props, north); }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity by, ItemStack stack) {
        super.setPlacedBy(level, pos, state, by, stack);
        if (!(level instanceof ServerLevel sl) || !(by instanceof ServerPlayer p)) return;
        String why = Annexes.placeBlocker(p, sl, pos);
        if (why == null) {
            Annexes.place(p, sl, pos);
            return;
        }
        sl.removeBlock(pos, false);
        if (!p.isCreative()) Career.give(p, new ItemStack(ModItems.BOUWVERGUNNING));
        p.sendSystemMessage(Component.literal("🏗 " + why).withStyle(ChatFormatting.RED));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        UUID h = Annexes.ownerOfPost(level, pos);
        if (h == null) p.sendSystemMessage(Component.literal("🏗 An expired permit. Nobody is building anything here.").withStyle(ChatFormatting.GRAY));
        else if (!Claims.isMember(p, h)) p.sendSystemMessage(Component.literal("🏗 Annex of " + Hospital.name(h) + ". Objections could be filed until yesterday.").withStyle(ChatFormatting.GRAY));
        else if (Annexes.connected(h, pos)) Border.show(p, h);
        else p.sendSystemMessage(Component.literal("🏗 This annex doesn't border your hospital any more, so it does nothing. Break it and place it at the edge of your border.").withStyle(ChatFormatting.RED));
        return InteractionResult.SUCCESS_SERVER;
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        Annexes.removed(level, pos);
    }
}
