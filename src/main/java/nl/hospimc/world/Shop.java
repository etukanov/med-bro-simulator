package nl.hospimc.world;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import nl.hospimc.HospiMC;
import nl.hospimc.career.Career;
import nl.hospimc.career.Wallet;
import nl.hospimc.item.BackpackItem;
import nl.hospimc.item.GearTier;
import nl.hospimc.item.Medication;
import nl.hospimc.item.TrinketItem;
import nl.hospimc.registry.ModItems;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Everything costs euros (€) now; XP is only progress.
 *
 * Facturation department (billing counter), three rows:
 *  - Terugbetaling (trade-in): hand in Mutualiteit klevertjes, ores and junk for euros. Huisartsen and specialists
 *    get their ereloonsupplement (+15% / +25%) on top. No limit on klevertjes; ores,
 *    emeralds, rotten flesh and second-hand goods together pay at most {@link #TRADE_LIMIT} per player per in-game day, because
 *    farms and villagers would otherwise earn far more than calls do.
 *    The receptionist takes the klevertjes too, in every hospital ({@link #tradeKlevertjes}), so a new Praktijk earns something.
 *  - Second-hand goods (same row): a Common to Epic mod weapon, armor piece, trinket or empty backpack, or medication, for euros, see {@link #salePrice}.
 *  - Kopen: XP items for euros. Prices keep the old exchange rate (1 gold = €10, 1 diamond = €30), and each hospital
 *    can make {@link #DAILY_LIMIT} purchases per in-game day (25 real minutes with the default day and night lengths), so buying can speed a career up but
 *    never replace looting. RIZIV Numbers are never sold.
 *  - Metals: iron, gold and diamonds for at least twice what the trade-in pays, with a daily limit per player instead ({@link Metal}).
 * Pharmacy: consumables and medication (no XP value) for euros, without a limit.
 */
public final class Shop {
    public static final int DAILY_LIMIT = 8;
    /** Euros per player per in-game day for vanilla items (see {@link TradeIn#limited}) and second-hand goods, before the ereloonsupplement. */
    public static final int TRADE_LIMIT = 100;

    /** Player -> [in-game day, euros they got for limited trade-ins that day]. */
    private static final AttachmentType<List<Long>> TRADED = AttachmentRegistry.create(
            HospiMC.id("limited_trade_ins"), b -> b.persistent(Codec.LONG.listOf()).copyOnDeath());

    /** Player -> [in-game day, then how many of each {@link #METALS} they bought that day]. */
    private static final AttachmentType<List<Long>> METALS_BOUGHT = AttachmentRegistry.create(
            HospiMC.id("metals_bought"), b -> b.persistent(Codec.LONG.listOf()).copyOnDeath());

    /** Makes sure the attachment types are registered. */
    public static void init() {}

    private static long today(ServerPlayer p) { return DayLength.dayNumber(p.level().getServer().overworld()); }

    /** Euros p can still get today for ores, emeralds, rotten flesh and second-hand goods. */
    public static int tradeLeft(ServerPlayer p) {
        List<Long> t = p.getAttached(TRADED);
        return t == null || t.size() != 2 || t.get(0) != today(p) ? TRADE_LIMIT : (int) Math.max(0, TRADE_LIMIT - t.get(1));
    }

    /** Admin: a clean slate for this player. */
    public static void reset(ServerPlayer p) {
        p.removeAttached(TRADED);
        p.removeAttached(METALS_BOUGHT);
    }

    /** Purchases per in-game day: 8 / 12 / 16 at Facturation level I / II / III. */
    public static int dailyLimit(UUID owner) {
        return DAILY_LIMIT + 4 * Math.max(0, Rooms.level(owner, Rooms.Room.FACTURATIE) - 1);
    }

    /** An extra item that must be handed in on top of the euro price (e.g. Patient Files for a Training Position). */
    public record Price(Supplier<Item> item, int count) {
        String text() { return count + "× " + new ItemStack(item.get()).getHoverName().getString(); }
    }

    /** Buy count× item for euros (+ extra items). */
    public record Offer(Supplier<Item> item, int count, int euros, List<Price> extras) {
        public ItemStack result() { return new ItemStack(item.get(), count); }
        public String priceText() {
            StringBuilder b = new StringBuilder(Wallet.format(euros));
            for (Price p : extras) b.append(" + ").append(p.text());
            return b.toString();
        }
    }

    /** Hand in count× item for euros (before the ereloonsupplement). joke is shown in the tooltip; limited: counts towards TRADE_LIMIT. */
    public record TradeIn(Supplier<Item> item, int count, int euros, boolean limited, String joke) {
        public String name() { return new ItemStack(item.get()).getHoverName().getString(); }
    }

    private static Offer offer(Supplier<Item> item, int count, int euros) { return new Offer(item, count, euros, List.of()); }
    private static Offer med(Medication m, int count, int euros) { return offer(m::item, count, euros); }

    public static final List<Offer> PHARMACY = List.of(
            offer(() -> ModItems.COFFEE, 2, 3),
            offer(() -> ModItems.HOSPITAL_BADGE, 8, 6),
            offer(() -> ModItems.SURGICAL_SCISSORS, 4, 16),
            // Medication (replaces potions). Vervallen Dafalgan is never sold: only witches still have it.
            med(Medication.DAFALGAN, 2, 8),
            med(Medication.PERFUSIE, 1, 12),
            med(Medication.RILATINE, 1, 10),
            med(Medication.TESTOSTERON, 1, 14),
            med(Medication.IMODIUM, 1, 10),
            med(Medication.VENTOLIN, 1, 8),
            med(Medication.OOGDRUPPELS, 1, 6),
            med(Medication.PLACEBO, 1, 15),
            med(Medication.CAFEINE, 1, 8),
            med(Medication.VALIUM, 1, 8),
            med(Medication.XANAX, 2, 12),
            med(Medication.STATINES, 2, 12),
            med(Medication.LAVEMENT, 1, 15),
            offer(() -> ModItems.EASTPAK, 1, 40));

    public static final List<Offer> FACTURATIE = List.of(
            offer(() -> ModItems.BANDAGE, 4, 10),
            offer(() -> ModItems.PILL_STRIP, 3, 10),
            offer(() -> ModItems.BLOOD_SAMPLE, 2, 10),
            offer(() -> ModItems.ECTS, 1, 20),
            offer(() -> ModItems.ADRENALINE, 1, 30),
            offer(() -> ModItems.TEXTBOOK, 2, 30),
            offer(() -> ModItems.PATIENT_FILE, 1, 60),
            new Offer(() -> ModItems.TRAINING_POSITION, 1, 240, List.of(new Price(() -> ModItems.PATIENT_FILE, 4))));

    /**
     * Sold one by one for euros, at most perDay per player per in-game day; doesn't use up the hospital's purchases.
     * Keep the price well above the trade-in price plus the highest ereloonsupplement, or players can buy and sell back for profit.
     */
    public record Metal(Item item, int euros, int perDay) {
        public String name() { return new ItemStack(item).getHoverName().getString(); }
    }

    /** The order is saved in {@link #METALS_BOUGHT}: only add at the end. */
    public static final List<Metal> METALS = List.of(
            new Metal(Items.IRON_INGOT, 6, 16),
            new Metal(Items.GOLD_INGOT, 20, 8),
            new Metal(Items.DIAMOND, 100, 2));

    /** Taken at Facturation and by every receptionist, for the same price. */
    public static final TradeIn KLEVERTJES = new TradeIn(() -> ModItems.KLEVERTJE, 1, 3, false, "The mutualiteit pays you back. Eventually.");

    public static final List<TradeIn> TRADE_INS = List.of(
            KLEVERTJES,
            new TradeIn(() -> Items.ROTTEN_FLESH, 16, 2, true, "Sold to the anatomy lab as \"donor material\"."),
            new TradeIn(() -> Items.IRON_INGOT, 1, 3, true, "Scrap value of one old bedpan."),
            new TradeIn(() -> Items.GOLD_INGOT, 1, 10, true, "Melted-down retirement watch."),
            new TradeIn(() -> Items.EMERALD, 1, 15, true, "A grateful villager's \"envelope\"."),
            new TradeIn(() -> Items.DIAMOND, 1, 30, true, "Don't ask where it came from."),
            new TradeIn(() -> ModItems.DE_BORON, 1, 1, false, "Second-hand, every line highlighted in four colours."));

    private static final Map<UUID, long[]> USED = new HashMap<>();   // owner -> {day, purchases}

    public static void clear() { USED.clear(); }

    private Shop() {}

    public static int left(ServerPlayer p, UUID owner) {
        long day = DayLength.dayNumber((net.minecraft.server.level.ServerLevel) p.level());
        long[] u = USED.get(owner);
        return u == null || u[0] != day ? dailyLimit(owner) : (int) Math.max(0, dailyLimit(owner) - u[1]);
    }

    public static String blocker(ServerPlayer p, UUID owner, Rooms.Room room, Offer o) {
        if (!Rooms.active(owner, room)) return "The " + room.displayName + " isn't working.";
        if (room == Rooms.Room.FACTURATIE && left(p, owner) <= 0) return "No purchases left for now (" + dailyLimit(owner) + " per in-game day per hospital).";
        if (Wallet.balance(p) < o.euros()) return "You need " + Wallet.format(o.euros()) + " (you have " + Wallet.format(Wallet.balance(p)) + ").";
        for (Price pr : o.extras()) if (Career.countItem(p, pr.item().get()) < pr.count()) return "You also need " + pr.text() + " in your inventory.";
        return null;
    }

    public static void buy(ServerPlayer p, UUID owner, Rooms.Room room, Offer o) {
        String why = blocker(p, owner, room, o);
        if (why != null) {
            p.sendOverlayMessage(Component.literal(why).withStyle(ChatFormatting.RED));
            return;
        }
        Wallet.spend(p, o.euros());
        for (Price pr : o.extras()) Career.removeItem(p, pr.item().get(), pr.count());
        if (room == Rooms.Room.FACTURATIE) {
            long day = DayLength.dayNumber((net.minecraft.server.level.ServerLevel) p.level());
            long[] u = USED.computeIfAbsent(owner, k -> new long[]{day, 0});
            if (u[0] != day) { u[0] = day; u[1] = 0; }
            u[1]++;
        }
        Career.give(p, o.result());
        if (!StaffNoise.quiet(owner)) p.level().playSound(null, p.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.PLAYERS, 0.8f, 1.2f);
        p.sendOverlayMessage(Component.literal("🛒 Bought " + o.result().getCount() + "× " + o.result().getHoverName().getString()
                + " for " + Wallet.format(o.euros()) + " (" + Wallet.format(Wallet.balance(p)) + " left"
                + (room == Rooms.Room.FACTURATIE ? ", " + left(p, owner) + " purchases left for now" : "") + ")").withStyle(ChatFormatting.GREEN));
    }

    /** How many of this metal p already bought today. */
    private static int metalBought(ServerPlayer p, Metal m) {
        List<Long> b = p.getAttached(METALS_BOUGHT);
        int i = METALS.indexOf(m) + 1;
        return b == null || b.size() <= i || b.get(0) != today(p) ? 0 : b.get(i).intValue();
    }

    /** How many of this metal p can still buy today. */
    public static int metalLeft(ServerPlayer p, Metal m) { return Math.max(0, m.perDay() - metalBought(p, m)); }

    /** How many p can buy right now: what the daily limit and the wallet allow. */
    public static int metalCount(ServerPlayer p, Metal m) { return Math.min(metalLeft(p, m), Wallet.balance(p) / m.euros()); }

    public static String metalBlocker(ServerPlayer p, UUID owner, Metal m) {
        if (!Rooms.active(owner, Rooms.Room.FACTURATIE)) return "The " + Rooms.Room.FACTURATIE.displayName + " isn't working.";
        if (metalLeft(p, m) <= 0) return "Sold out for you: " + m.perDay() + " per in-game day. Come back tomorrow.";
        if (Wallet.balance(p) < m.euros()) return "You need " + Wallet.format(m.euros()) + " (you have " + Wallet.format(Wallet.balance(p)) + ").";
        return null;
    }

    /** Buys one, or (all) as many as {@link #metalCount} allows. */
    public static void buyMetal(ServerPlayer p, UUID owner, Metal m, boolean all) {
        String why = metalBlocker(p, owner, m);
        if (why != null) {
            p.sendOverlayMessage(Component.literal(why).withStyle(ChatFormatting.RED));
            return;
        }
        int count = all ? metalCount(p, m) : 1;
        if (!Wallet.spend(p, count * m.euros())) return;
        List<Long> bought = new ArrayList<>();
        bought.add(today(p));
        for (Metal o : METALS) bought.add((long) metalBought(p, o) + (o == m ? count : 0));
        p.setAttached(METALS_BOUGHT, List.copyOf(bought));
        Career.give(p, new ItemStack(m.item(), count));
        if (!StaffNoise.quiet(owner)) p.level().playSound(null, p.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.PLAYERS, 0.8f, 1.2f);
        p.sendOverlayMessage(Component.literal("🛒 Bought " + count + "× " + m.name() + " for " + Wallet.format(count * m.euros())
                + " (" + Wallet.format(Wallet.balance(p)) + " left, " + metalLeft(p, m) + " more today)").withStyle(ChatFormatting.GREEN));
    }

    public static String tradeInBlocker(ServerPlayer p, UUID owner, TradeIn t) {
        if (!Rooms.active(owner, Rooms.Room.FACTURATIE)) return "The " + Rooms.Room.FACTURATIE.displayName + " isn't working.";
        if (Career.countItem(p, t.item().get()) < t.count()) return "You need " + t.count() + "× " + t.name() + " in your inventory.";
        if (t.limited() && tradeLeft(p) < t.euros()) return limitText(p);
        return null;
    }

    private static String limitText(ServerPlayer p) {
        return "The fiscus is watching: ores, emeralds, rotten flesh and second-hand goods pay at most " + Wallet.format(TRADE_LIMIT)
                + " a day (" + Wallet.format(tradeLeft(p)) + " left). Klevertjes and calls have no limit.";
    }

    /** How many batches p can hand in right now: what they carry, and for limited items what the daily limit still allows. */
    public static int batches(ServerPlayer p, TradeIn t) {
        int n = Career.countItem(p, t.item().get()) / t.count();
        return t.limited() ? Math.min(n, tradeLeft(p) / t.euros()) : n;
    }

    /** Hands in one batch, or (all) as many as {@link #batches} allows. */
    public static void tradeIn(ServerPlayer p, UUID owner, TradeIn t, boolean all) {
        String why = tradeInBlocker(p, owner, t);
        if (why != null) {
            p.sendOverlayMessage(Component.literal(why).withStyle(ChatFormatting.RED));
            return;
        }
        handIn(p, t, all ? batches(p, t) : 1);
    }

    /** At the receptionist: hands in every klevertje p carries. No Facturation needed; the caller checks the membership. */
    public static void tradeKlevertjes(ServerPlayer p) {
        int n = batches(p, KLEVERTJES);
        if (n > 0) handIn(p, KLEVERTJES, n);
    }

    private static void handIn(ServerPlayer p, TradeIn t, int batches) {
        Career.removeItem(p, t.item().get(), batches * t.count());
        pay(p, batches * t.count() + "× " + t.name(), batches * t.euros(), t.limited());
    }

    /** Pays base euros plus the ereloonsupplement for what was just handed in, and counts it towards the daily limit if limited. */
    private static void pay(ServerPlayer p, String what, int base, boolean limited) {
        if (limited) p.setAttached(TRADED, List.of(today(p), (long) TRADE_LIMIT - tradeLeft(p) + base));
        int extra = Wallet.supplement(p, base);
        Wallet.add(p, base + extra);
        p.level().playSound(null, p.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8f, 1.6f);
        p.sendOverlayMessage(Component.literal("💶 " + what + " → " + Wallet.format(base)
                + Wallet.supplementText(extra)
                + " (wallet: " + Wallet.format(Wallet.balance(p)) + ")").withStyle(ChatFormatting.GOLD));
    }

    // ── Second-hand goods: instruments, armor, trinkets, backpacks and medication ──

    /** What an unused weapon, an unused armor piece, a trinket or a backpack of this tier pays, before the ereloonsupplement; 0: can't be sold.
     * A Rare weapon stays below the €30 of the diamond in it, an Epic one below the €60 of its two diamonds. */
    public static int gearPrice(GearTier tier) {
        return switch (tier) {
            case COMMON -> 1;
            case UNCOMMON -> 5;
            case RARE -> 20;
            case EPIC -> 50;
            case LEGENDARY -> 0;
        };
    }

    /**
     * Armor that is mostly wool, leather or a little iron, or Epic with only one diamond in it. It pays about half ({@link #cheapPrice}), or crafting it to sell would
     * earn more than its materials are worth. Check new armor recipes against this list.
     */
    private static boolean isCheapToMake(Item item) {
        return List.of(ModItems.SURGICAL_CAP, ModItems.SURGICAL_GOWN, ModItems.SURGICAL_DRAPES, ModItems.SURGICAL_CLOGS,
                ModItems.NAME_BADGE, ModItems.FESTIVAL_WELLIES, ModItems.HALSKRAAG, ModItems.LOOPGIPS,
                ModItems.SLAAPMASKER, ModItems.PYJAMABROEK, ModItems.ANTISLIPSOKKEN).contains(item);
    }

    /** What an unused piece of armor that {@link #isCheapToMake} pays. */
    public static int cheapPrice(GearTier tier) {
        return switch (tier) {
            case UNCOMMON -> 2;
            case RARE -> 12;
            case EPIC -> 25;
            default -> gearPrice(tier);
        };
    }

    /** What this weapon, armor piece, trinket or backpack pays when unused; 0: can't be sold. */
    public static int unusedPrice(Item item) {
        GearTier tier = GearTier.of(item);
        return isCheapToMake(item) ? cheapPrice(tier) : gearPrice(tier);
    }

    /** What one of this medication pays: a quarter of its Pharmacy price rounded down, at least €1 (also for what the Pharmacy doesn't sell). */
    public static int medicationPrice(Item item) {
        for (Offer o : PHARMACY) if (o.item().get() == item) return Math.max(1, o.euros() / (4 * o.count()));
        return 1;
    }

    /** What one item of this very stack pays; damaged weapons and armor pay less, down to half (always at least €1). 0: can't be sold. */
    public static int salePrice(ItemStack stack) {
        if (isMedication(stack)) return medicationPrice(stack.getItem());
        int full = isSellable(stack) ? unusedPrice(stack.getItem()) : 0;
        if (full == 0 || !stack.isDamageableItem()) return full;
        double wear = (double) stack.getDamageValue() / stack.getMaxDamage();
        return (int) Math.max(1, Math.round(full * (1 - wear / 2)));
    }

    /** One of the mod's own weapons, of any tier. */
    public static boolean isWeapon(ItemStack stack) {
        return Bijscholing.isGear(stack) && ModItems.gearType(stack.getItem()) == ModItems.GearType.WEAPON;
    }

    /** One of the mod's own armor pieces, of any tier. */
    public static boolean isArmor(ItemStack stack) {
        return Bijscholing.isGear(stack) && ModItems.gearType(stack.getItem()) == ModItems.GearType.ARMOR;
    }

    public static boolean isMedication(ItemStack stack) { return Medication.of(stack.getItem()) != null; }

    /** What the second-hand button takes: mod weapons, mod armor, trinkets, backpacks and medication (Legendary gear and full backpacks are still refused, see {@link #saleBlocker}). */
    public static boolean isSellable(ItemStack stack) {
        return isWeapon(stack) || isArmor(stack) || stack.getItem() instanceof TrinketItem || stack.getItem() instanceof BackpackItem || isMedication(stack);
    }

    /** Why this can't be sold right now, or null if at least one of the stack can. */
    public static String saleBlocker(ServerPlayer p, UUID owner, ItemStack stack) {
        if (!Rooms.active(owner, Rooms.Room.FACTURATIE)) return "The " + Rooms.Room.FACTURATIE.displayName + " isn't working.";
        if (!isSellable(stack)) return "Only instruments (mod weapons), mod armor, trinkets, backpacks and medication can be sold here.";
        if (stack.getItem() instanceof BackpackItem && !BackpackItem.isEmpty(stack)) return "There is still something in it. Empty it first.";
        int euros = salePrice(stack);
        if (euros == 0) return GearTier.of(stack.getItem()).label + (isWeapon(stack) ? " instruments" : isArmor(stack) ? " armor" : " trinkets") + " can't be sold. The ethics committee would like a word.";
        return tradeLeft(p) < euros ? limitText(p) : null;
    }

    /** How many of this stack p can still sell today. */
    public static int saleCount(ServerPlayer p, ItemStack stack) {
        int euros = salePrice(stack);
        return euros == 0 ? 0 : Math.min(stack.getCount(), tradeLeft(p) / euros);
    }

    /** Sells one, or (all) as many as {@link #saleCount} allows, of this exact stack in the player's inventory, not just any of the same kind. */
    public static void sell(ServerPlayer p, UUID owner, ItemStack stack, boolean all) {
        String why = saleBlocker(p, owner, stack);
        if (why != null) {
            p.sendOverlayMessage(Component.literal(why).withStyle(ChatFormatting.RED));
            return;
        }
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            if (p.getInventory().getItem(i) != stack) continue;
            int count = all ? saleCount(p, stack) : 1;
            int euros = count * salePrice(stack);
            String name = (stack.getMaxStackSize() > 1 ? count + "× " : "") + stack.getHoverName().getString();
            if (count == stack.getCount()) p.getInventory().setItem(i, ItemStack.EMPTY);
            else stack.shrink(count);
            pay(p, name, euros, true);
            return;
        }
    }
}
