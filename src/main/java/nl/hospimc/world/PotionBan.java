package nl.hospimc.world;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.projectile.throwableitemprojectile.AbstractThrownPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.block.BrewingStandBlock;
import nl.hospimc.Config;
import nl.hospimc.item.Medication;

/**
 * With {@code disableVanillaPotions} on (the default), potions don't exist in HospiMC; medication does:
 * <ul>
 *   <li>brewing stands are closed ("no pharmacist's licence"), buy medication at the Pharmacy instead;</li>
 *   <li>potions in any loot (chests, mob drops, fishing) come out as medication;</li>
 *   <li>a potion you still have (creative, villagers, old worlds) is relabelled as medication when you try to use it;</li>
 *   <li>thrown potions (witches, dispensers) fly as medication.</li>
 * </ul>
 * Water bottles stay water bottles. The effects are kept exactly; only the item changes.
 *
 * <p>Operators switch it in the admin menu ("Potions"). Only the server decides: a player's own game has its own config file,
 * which says nothing about the server they are on, and a "no" there would keep the click from ever reaching the server.
 */
public final class PotionBan {
    private PotionBan() {}

    private static boolean on() { return Config.get().disableVanillaPotions; }

    public static boolean isVanillaPotion(ItemStack s) {
        return s.is(Items.POTION) || s.is(Items.SPLASH_POTION) || s.is(Items.LINGERING_POTION);
    }

    /** The medication for a vanilla potion stack (same count and effects), or null if it isn't one or has no effects. */
    public static ItemStack convert(ItemStack s) {
        if (!isVanillaPotion(s)) return null;
        PotionContents pc = s.get(DataComponents.POTION_CONTENTS);
        if (pc == null || !pc.hasEffects()) return null;
        Medication m = Medication.forPotion(pc, !s.is(Items.POTION));
        ItemStack out = m.stack(s.getCount());
        out.set(DataComponents.POTION_CONTENTS, new PotionContents(pc.potion(), java.util.Optional.of(m.color), pc.customEffects(), java.util.Optional.empty()));
        return out;
    }

    public static void init() {
        UseItemCallback.EVENT.register((player, level, hand) -> {
            if (level.isClientSide() || !on()) return InteractionResult.PASS;
            ItemStack held = player.getItemInHand(hand);
            ItemStack med = convert(held);
            if (med == null) return InteractionResult.PASS;
            if (player instanceof ServerPlayer sp) {
                sp.setItemInHand(hand, med);
                sp.sendOverlayMessage(Component.literal("💊 The pharmacist relabelled your potion: it's " + med.getHoverName().getString() + " now.")
                        .withStyle(ChatFormatting.AQUA));
            }
            return InteractionResult.FAIL;
        });

        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (level.isClientSide() || !on() || !(level.getBlockState(hit.getBlockPos()).getBlock() instanceof BrewingStandBlock)) return InteractionResult.PASS;
            if (player instanceof ServerPlayer sp) {
                sp.sendOverlayMessage(Component.literal("⚗ Brewing without a pharmacist's licence? The FAGG says no. Buy medication at the Pharmacy.")
                        .withStyle(ChatFormatting.RED));
            }
            return InteractionResult.FAIL;
        });

        LootTableEvents.MODIFY_DROPS.register((table, ctx, drops) -> {
            if (!on()) return;
            drops.replaceAll(s -> {
                ItemStack med = convert(s);
                return med == null ? s : med;
            });
        });

        // Witches (and dispensers) throw medication. Runs when the projectile is added, before its first tick.
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (!on() || !(entity instanceof AbstractThrownPotion potion)) return;
            ItemStack med = convert(potion.getItem());
            if (med != null) potion.setItem(med);
        });
    }
}
