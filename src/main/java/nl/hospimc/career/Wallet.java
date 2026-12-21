package nl.hospimc.career;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * The euro (€) wallet. XP is your progress (it is banked at the Study Desk and never spent);
 * euros are what you spend, at the pharmacy and the billing counter.
 *
 * You earn euros by handing things in at the Facturation department: mostly Mutualiteit klevertjes
 * (zombies drop them, because of course the patient never brings one) and spare ores.
 * Huisartsen and specialists bill an "ereloonsupplement" on top of every trade-in.
 */
public final class Wallet {
    private Wallet() {}

    public static int balance(ServerPlayer p) { return Career.get(p).euros(); }

    /** "€1.234": Belgian style, with a dot for thousands. */
    public static String format(int euros) {
        String s = String.format(java.util.Locale.ROOT, "%,d", euros).replace(',', '.');
        return "€" + s;
    }

    public static void add(ServerPlayer p, int euros) { Career.set(p, Career.get(p).addEuros(euros)); }

    /** Takes euros out of the wallet. Returns false (and takes nothing) if there aren't enough. */
    public static boolean spend(ServerPlayer p, int euros) {
        if (balance(p) < euros) return false;
        add(p, -euros);
        return true;
    }

    /**
     * The ereloonsupplement (the extra fee on top of the official tariff), in percent, on every trade-in.
     * Only "real" doctors can charge it: specialists ask the most, the huisarts a bit less, everyone else is
     * still "geconventioneerd" and gets the official tariff.
     */
    public static int ereloonsupplementPct(Rank r) {
        int pct = switch (r.branch()) {
            case SPECIALIST_HEELKUNDE, SPECIALIST_INTERNE, SPECIALIST_ANESTHESIE, SPECIALIST_RADIOLOGIE -> 25;
            case HUISARTS -> 15;
            default -> 0;
        };
        // Staflid / Praktijkhouder and up: "you know, with my experience..." +5%.
        return r.tier >= 6 ? pct + 5 : pct;
    }

    /**
     * The player's own ereloonsupplement plus their hospital's Kringvoorzitter bonus (kringtarief), minus the
     * PhD salary cut while they are doing a PhD. Can be negative.
     */
    public static int totalPct(ServerPlayer p) {
        return ereloonsupplementPct(Career.rank(p)) + Career.hospitalEuroBonusPct(p) - Phd.salaryCutPct(p);
    }

    /** The supplement on top of a trade-in worth base euros. */
    public static int supplement(ServerPlayer p, int base) {
        return base * totalPct(p) / 100;
    }

    public static Component balanceLine(ServerPlayer p) {
        int pct = totalPct(p);
        return Component.literal("Wallet: ").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(format(balance(p))).withStyle(ChatFormatting.GOLD))
                .append(Component.literal(pct > 0 ? "   Ereloonsupplement: +" + pct + "%" : pct < 0 ? "   PhD salary: " + pct + "% on trade-ins"
                        : "   Ereloonsupplement: none (geconventioneerd)")
                        .withStyle(ChatFormatting.DARK_GRAY));
    }
}
