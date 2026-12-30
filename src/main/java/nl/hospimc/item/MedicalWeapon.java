package nl.hospimc.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import nl.hospimc.career.Career;
import nl.hospimc.career.Rank;

import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Base for every class instrument. Only players with an allowed rank can hit with it (left click) or use its
 * ability (right click), in either hand and in creative mode too; the damage check lives in {@link nl.hospimc.world.PvpRules}.
 */
public abstract class MedicalWeapon extends Item {
    private final Set<Rank> allowed;
    private final String requirement;
    private final GearText text;
    private final int abilityCooldown;

    /**
     * requirement: who can use it ("Chirurg", "Stagiair or higher"). abilityCooldownTicks: 0 when right-click does nothing.
     * effects: the lines that say what it does, made with the helpers in {@link GearText}.
     */
    protected MedicalWeapon(Properties props, Set<Rank> allowed, String requirement, int abilityCooldownTicks, String joke, String... effects) {
        super(props);
        this.allowed = allowed;
        this.requirement = requirement;
        this.abilityCooldown = abilityCooldownTicks;
        this.text = GearText.of(requirement, joke, effects);
    }

    public boolean canUse(ServerPlayer p) {
        if (p.isCreative() && nl.hospimc.Config.get().creativeIgnoresQualification) return true;
        return allowed.contains(Career.rank(p)) || allowed.contains(Career.rank(p).branch());
    }

    public void denyMessage(ServerPlayer p) {
        p.sendOverlayMessage(Component.literal("You are not qualified for this instrument yet (" + requirement + ")").withStyle(ChatFormatting.RED));
    }

    /** Extra effect on a melee hit. Runs on the server only. */
    protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {}

    /** Seconds of fire that a melee hit gives. Also lit just before a killing blow, so the meat falls cooked like with Fire Aspect; {@link #onHit} comes after the loot. */
    protected float fireSeconds() { return 0; }

    /** What a dart does just before its damage, for fire: so an animal that dies of the dart drops cooked meat. Server only. */
    public void beforeDartHit(ServerLevel level, ServerPlayer shooter, LivingEntity target) {}

    /** Extra effect when a dart thrown with this weapon (ClassKit.dart showing this item) hits. Server only. */
    public void onDartHit(ServerLevel level, ServerPlayer shooter, LivingEntity target) {}

    /** Right-click ability. Return true if it was used (starts the cooldown). Runs on the server only. */
    protected boolean ability(ServerLevel level, ServerPlayer player, ItemStack stack) { return false; }

    /** Huisarts weapons that sneak + right-click between melee and ranged: that also works while they recharge. */
    protected boolean hasStances() { return false; }

    /** Cooldown after a successful right-click; 0 for none. sneaking: whether it was a sneak + right-click. */
    protected int cooldownTicks(ServerPlayer p, ItemStack stack, boolean sneaking) { return abilityCooldown; }

    /** Starts an ability cooldown (shared by all radioloog weapons, and by Huisarts throws): 25% shorter in a Reinforced Coat or the Overuren set, 20% shorter on Hospital Coffee, 10% with Interventionele radiologie. */
    protected static void startCooldown(ServerPlayer p, ItemStack stack, int ticks) {
        if (p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).is(nl.hospimc.registry.ModItems.REINFORCED_COAT)
                || nl.hospimc.world.ArmorSets.overurenSet(p)) ticks = ticks * 3 / 4;
        if (p.hasEffect(nl.hospimc.registry.ModEffects.WIDE_AWAKE)) ticks = ticks * 4 / 5;
        ticks = nl.hospimc.career.SubSpecialty.recharge(p, ticks);
        p.getCooldowns().addCooldown(stack, ticks);
        // The scanner room has one power supply: all radioloog weapons recharge together, so swapping can't chain beams.
        List<Item> radiology = nl.hospimc.registry.ModItems.radiologyWeapons();
        if (radiology.contains(stack.getItem())) for (Item other : radiology) if (!stack.is(other)) p.getCooldowns().addCooldown(new ItemStack(other), ticks);
        // Same for Huisarts throws, but never cut a longer recharge (a heal) short.
        List<Item> huisarts = nl.hospimc.registry.ModItems.huisartsWeapons();
        if (ClassKit.ranged(stack) && huisarts.contains(stack.getItem())) for (Item other : huisarts) {
            ItemStack o = new ItemStack(other);
            if (!p.getCooldowns().isOnCooldown(o)) p.getCooldowns().addCooldown(o, ticks);
        }
    }

    @Override
    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        super.hurtEnemy(stack, target, attacker);
        if (attacker instanceof ServerPlayer sp && target.level() instanceof ServerLevel sl && canUse(sp)) {
            if (fireSeconds() > 0) nl.hospimc.world.Exams.ignite(sp, target, fireSeconds());
            onHit(sl, sp, target);
        }
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.has(DataComponents.KINETIC_WEAPON)) {   // handles like a vanilla spear: holding right-click is the charge
            if (player instanceof ServerPlayer sp && !canUse(sp)) {
                denyMessage(sp);
                return InteractionResult.FAIL;
            }
            return super.use(level, player, hand);
        }
        if (abilityCooldown == 0) return InteractionResult.PASS;
        if (player instanceof ServerPlayer sp && level instanceof ServerLevel sl) {
            if (!canUse(sp)) {
                denyMessage(sp);
                return InteractionResult.FAIL;
            }
            boolean sneaking = sp.isShiftKeyDown();
            boolean ranged = ClassKit.ranged(stack);
            if (ClassKit.with(nl.hospimc.world.Bijscholing.damageFactor(sl, stack), () -> ability(sl, sp, stack))) {
                int cd = cooldownTicks(sp, stack, sneaking);
                if (cd > 0) startCooldown(sp, stack, cd);
                // Switching stance is free. Melee hits wear it too, through the WEAPON component.
                if (ClassKit.ranged(stack) == ranged) stack.hurtAndBreak(1, sp, hand);
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.FAIL;
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public Component getName(ItemStack stack) {
        return GearTier.name(this, super.getName(stack));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        text.append(stack, out);
    }
}
