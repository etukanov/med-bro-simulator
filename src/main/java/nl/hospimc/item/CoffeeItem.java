package nl.hospimc.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import nl.hospimc.registry.ModEffects;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/** Hospital coffee: speed, haste and faster weapon abilities for 90 seconds. Three cups within 5 minutes gives you the shakes. */
public class CoffeeItem extends Item {
    private static final long WINDOW = 20 * 60 * 5;
    private static final Map<UUID, Deque<Long>> CUPS = new HashMap<>();

    public static void clear() { CUPS.clear(); }

    public CoffeeItem(Properties props) {
        super(props);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (entity instanceof ServerPlayer p) drink(p);
        return super.finishUsingItem(stack, level, entity);
    }

    private static void drink(ServerPlayer p) {
        long now = p.level().getGameTime();
        Deque<Long> cups = CUPS.computeIfAbsent(p.getUUID(), k -> new ArrayDeque<>());
        while (!cups.isEmpty() && now - cups.peekFirst() > WINDOW) cups.pollFirst();
        cups.addLast(now);
        nl.hospimc.world.Advancements.grant(p, "coffee");
        if (cups.size() >= 3) {
            nl.hospimc.world.Advancements.grant(p, "shakes");
            p.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 200, 0));
            p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 600, 0));
            p.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, 600, 1));
            p.removeEffect(MobEffects.SPEED);
            p.removeEffect(MobEffects.HASTE);
            p.removeEffect(ModEffects.WIDE_AWAKE);
            p.sendOverlayMessage(Component.literal("☕ Too much coffee! You've got the shakes.").withStyle(ChatFormatting.RED));
        } else {
            p.addEffect(new MobEffectInstance(MobEffects.SPEED, 1800, 0));
            p.addEffect(new MobEffectInstance(MobEffects.HASTE, 1800, 0));
            p.addEffect(new MobEffectInstance(ModEffects.WIDE_AWAKE, 1800, 0));
            p.sendOverlayMessage(Component.literal(cups.size() == 2 ? "☕ Careful: one more cup soon and you'll get the shakes."
                    : "☕ Ah, coffee. Wide awake.").withStyle(cups.size() == 2 ? ChatFormatting.YELLOW : ChatFormatting.GOLD));
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.literal("Speed + Haste (1:30)").withStyle(ChatFormatting.BLUE));
        out.accept(Component.literal("Wide awake: weapon abilities recharge 20% faster (1:30)").withStyle(ChatFormatting.BLUE));
        out.accept(Component.literal("3 cups within 5 minutes gives the shakes").withStyle(ChatFormatting.DARK_GRAY));
    }
}
