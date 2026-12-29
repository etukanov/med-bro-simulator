package nl.hospimc.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.List;
import java.util.function.Consumer;

/**
 * A trinket: a small lucky charm that only works in one of the two trinket slots next to your character in the
 * inventory (not in your pockets). Bonuses are applied by {@link nl.hospimc.gear.Gear}; two of the same don't stack.
 */
public class TrinketItem extends Item {
    /** One stat bonus. operation ADD_VALUE = flat, ADD_MULTIPLIED_BASE = percent (0.1 = +10%). */
    public record Bonus(Holder<Attribute> attribute, double amount, AttributeModifier.Operation operation, String text) {}

    /** Special effects that need code instead of a stat. */
    public enum Perk { NONE, NIGHT_VISION, CALL_LOOT, CHEAT_DEATH, ANTIVENOM, WARM, EARPLUGS, PARKING_CARD, BOSS_DAMAGE, DOUBLE_GLOVED, KILL_STREAK }

    public final List<Bonus> bonuses;
    public final Perk perk;
    private final String perkText;
    private final String flavour;

    public TrinketItem(Properties props, List<Bonus> bonuses, Perk perk, String perkText, String flavour) {
        super(props);
        this.bonuses = bonuses;
        this.perk = perk;
        this.perkText = perkText;
        this.flavour = flavour;
    }

    @Override
    public Component getName(ItemStack stack) {
        return GearTier.name(this, super.getName(stack));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(GearTier.of(this).line());
        out.accept(Component.literal("Trinket: works in a trinket slot (next to your character)").withStyle(ChatFormatting.DARK_AQUA));
        for (Bonus b : bonuses) out.accept(Component.literal(" " + b.text).withStyle(ChatFormatting.BLUE));
        if (perkText != null) out.accept(Component.literal(" " + perkText).withStyle(ChatFormatting.AQUA));
        out.accept(Component.literal("\"" + flavour + "\"").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        out.accept(Component.literal("Drops on death like everything you carry").withStyle(ChatFormatting.RED));
    }
}
