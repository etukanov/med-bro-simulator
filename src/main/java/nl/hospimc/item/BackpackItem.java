package nl.hospimc.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import nl.hospimc.gear.Gear;

import java.util.function.Consumer;

/**
 * A backpack: extra rows of storage, worn in the backpack slot (next to your character in the inventory).
 * Open it with the backpack key (default B) or /rugzak. Contents live on the item itself, so if you die the whole
 * bag drops, full, for anyone to pick up: the same rule as all other call loot. Invoices inside still get filed when
 * you get home.
 */
public class BackpackItem extends Item {
    public final int rows;
    private final String flavour;

    public BackpackItem(Properties props, int rows, String flavour) {
        super(props.component(DataComponents.CONTAINER, ItemContainerContents.EMPTY));
        this.rows = rows;
        this.flavour = flavour;
    }

    public int size() { return rows * 9; }

    public static boolean isEmpty(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyItemCopyStream().findAny().isEmpty();
    }

    /** No bags in bags (also keeps them out of shulker boxes and bundles). */
    @Override
    public boolean canFitInsideContainerItems() { return false; }

    /** Right-click in hand: put it on (if the backpack slot is free), or open the one you're wearing. */
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer sp) Gear.useBackpackInHand(sp, hand);
        return InteractionResult.SUCCESS;
    }

    @Override
    public Component getName(ItemStack stack) {
        return GearTier.name(this, super.getName(stack));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(GearTier.of(this).line());
        out.accept(Component.literal("Backpack: " + size() + " extra slots. Wear it in the backpack slot.").withStyle(ChatFormatting.DARK_AQUA));
        out.accept(Component.literal("Right-click to put it on. Open it with B (rebindable) or /rugzak.").withStyle(ChatFormatting.AQUA));
        ItemContainerContents c = stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
        long used = c.nonEmptyItemCopyStream().count();
        out.accept(Component.literal("Packed: " + used + "/" + size()).withStyle(ChatFormatting.GRAY));
        out.accept(Component.literal("Dies with you: the full bag drops where you fell").withStyle(ChatFormatting.RED));
        out.accept(Component.literal("\"" + flavour + "\"").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }
}
