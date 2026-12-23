package nl.hospimc.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import nl.hospimc.career.Career;
import nl.hospimc.career.Rank;

import java.util.function.Consumer;

/**
 * Surgical scissors: the surgeon's consumable throw. One pair fans out into three blades (short range, spread),
 * unlike the single scalpel that comes back. Only a Specialist Heelkunde can throw them.
 */
public class ScissorsItem extends Item {
    public static final String TAG = "hospimc_scissors";
    public static final float DAMAGE = 2.5f;

    private static final GearText TEXT = GearText.of("Chirurg", "There were four pairs at the start of the operation.",
            GearText.rightClick(30, "throw 3 blades, 2.5 damage + Bleeding I for 2s each"), "Used up when thrown");

    public ScissorsItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp && !sp.isCreative() && Career.rank(sp).branch() != Rank.SPECIALIST_HEELKUNDE) {
            sp.sendOverlayMessage(Component.literal("Only a surgeon knows how to throw these (Chirurg)").withStyle(ChatFormatting.RED));
            return InteractionResult.FAIL;
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SHEEP_SHEAR, SoundSource.PLAYERS, 0.8f, 1.6f);
        if (level instanceof ServerLevel sl) {
            for (float yaw : new float[]{-9f, 0f, 9f}) {
                Snowball blade = new Snowball(sl, player, stack.copyWithCount(1));
                blade.addTag(TAG);
                blade.shootFromRotation(player, player.getXRot(), player.getYRot() + yaw, 0f, 1.6f, 1.5f);
                sl.addFreshEntity(blade);
            }
        }
        player.getCooldowns().addCooldown(stack, 30);
        stack.consume(1, player);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        TEXT.append(stack, out);
    }
}
