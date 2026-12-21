package nl.hospimc.world;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import nl.hospimc.career.Career;
import nl.hospimc.registry.ModItems;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Two counters. Facturation department (billing): trade gold and diamonds for XP items and a few loot-only items.
 * Prices sit around 8-12 XP per gold ingot and 25-30 XP per diamond, and each hospital can make
 * {@link #DAILY_LIMIT} purchases there per 20 minutes (one Minecraft day), so buying can speed a career up but
 * never replace looting. RIZIV Numbers are never sold.
 * Pharmacy: buy consumables (no XP value) for iron and gold, without a limit.
 */
public final class Shop {
    public static final int DAILY_LIMIT = 8;

    public record Price(Supplier<Item> item, int count) {
        String text() { return count + "× " + new ItemStack(item.get()).getHoverName().getString(); }
    }
    public record Offer(Supplier<Item> item, int count, List<Price> prices) {
        public ItemStack result() { return new ItemStack(item.get(), count); }
        public String priceText() {
            StringBuilder b = new StringBuilder();
            for (Price p : prices) b.append(b.length() > 0 ? " + " : "").append(p.text());
            return b.toString();
        }
    }

    private static Price gold(int n) { return new Price(() -> Items.GOLD_INGOT, n); }
    private static Price diamond(int n) { return new Price(() -> Items.DIAMOND, n); }

    private static Price iron(int n) { return new Price(() -> Items.IRON_INGOT, n); }

    public static final List<Offer> PHARMACY = List.of(
            new Offer(() -> ModItems.COFFEE, 2, List.of(iron(1))),
            new Offer(() -> ModItems.HOSPITAL_BADGE, 8, List.of(iron(2))),
            new Offer(() -> ModItems.DE_BORON, 2, List.of(gold(1))),
            new Offer(() -> ModItems.SURGICAL_SCISSORS, 4, List.of(iron(2), gold(1))));

    public static final List<Offer> FACTURATIE = List.of(
            new Offer(() -> ModItems.BANDAGE, 4, List.of(gold(1))),
            new Offer(() -> ModItems.PILL_STRIP, 3, List.of(gold(1))),
            new Offer(() -> ModItems.BLOOD_SAMPLE, 2, List.of(gold(1))),
            new Offer(() -> ModItems.ECTS, 1, List.of(gold(2))),
            new Offer(() -> ModItems.ADRENALINE, 1, List.of(gold(3))),
            new Offer(() -> ModItems.TEXTBOOK, 2, List.of(diamond(1))),
            new Offer(() -> ModItems.PATIENT_FILE, 1, List.of(diamond(2))),
            new Offer(() -> ModItems.TRAINING_POSITION, 1, List.of(diamond(8), new Price(() -> ModItems.PATIENT_FILE, 4))));

    private static final Map<UUID, long[]> USED = new HashMap<>();   // owner -> {day, purchases}

    private Shop() {}

    public static int left(ServerPlayer p, UUID owner) {
        long day = p.level().getGameTime() / 24000L;
        long[] u = USED.get(owner);
        return u == null || u[0] != day ? DAILY_LIMIT : (int) (DAILY_LIMIT - u[1]);
    }

    public static String blocker(ServerPlayer p, UUID owner, Rooms.Room room, Offer o) {
        if (!Rooms.active(owner, room)) return "The " + room.displayName + " isn't working.";
        if (room == Rooms.Room.FACTURATIE && left(p, owner) <= 0) return "No purchases left for now (" + DAILY_LIMIT + " per 20 minutes per hospital).";
        for (Price pr : o.prices()) if (Career.countItem(p, pr.item().get()) < pr.count()) return "You need " + pr.text() + " in your inventory.";
        return null;
    }

    public static void buy(ServerPlayer p, UUID owner, Rooms.Room room, Offer o) {
        String why = blocker(p, owner, room, o);
        if (why != null) {
            p.sendOverlayMessage(Component.literal(why).withStyle(ChatFormatting.RED));
            return;
        }
        for (Price pr : o.prices()) Career.removeItem(p, pr.item().get(), pr.count());
        if (room == Rooms.Room.FACTURATIE) {
            long day = p.level().getGameTime() / 24000L;
            long[] u = USED.computeIfAbsent(owner, k -> new long[]{day, 0});
            if (u[0] != day) { u[0] = day; u[1] = 0; }
            u[1]++;
        }
        Career.give(p, o.result());
        p.level().playSound(null, p.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.PLAYERS, 0.8f, 1.2f);
        p.sendOverlayMessage(Component.literal("🛒 Bought " + o.result().getCount() + "× " + o.result().getHoverName().getString()
                + (room == Rooms.Room.FACTURATIE ? " (" + left(p, owner) + " purchases left for now)" : "")).withStyle(ChatFormatting.GREEN));
    }
}
