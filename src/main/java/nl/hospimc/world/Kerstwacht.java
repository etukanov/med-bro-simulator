package nl.hospimc.world;

import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import nl.hospimc.Config;
import nl.hospimc.registry.ModItems;

import java.time.LocalDate;
import java.time.MonthDay;
import java.util.List;
import java.util.Locale;

/**
 * The Kerstwacht: somebody has to work over Christmas. From 24 December to 6 January (Driekoningen), on the server's own calendar,
 * the Spoedbord now and then has a call to a man stuck in a chimney ({@link Chimney}), who turns out
 * to be De Kerstman. The config option "kerstwacht" can keep it on or off all year.
 */
public final class Kerstwacht {
    private static final MonthDay FIRST = MonthDay.of(12, 24), LAST = MonthDay.of(1, 6);
    /** Chance that a day's calls include the chimney. */
    static final float CALL_CHANCE = 0.25f;
    static final String BOSS = "De Kerstman";

    private Kerstwacht() {}

    public static boolean isActive() {
        return switch (Config.get().kerstwacht == null ? "auto" : Config.get().kerstwacht.toLowerCase(Locale.ROOT)) {
            case "on" -> true;
            case "off" -> false;
            default -> isSeason(LocalDate.now());
        };
    }

    static boolean isSeason(LocalDate date) {
        MonthDay day = MonthDay.from(date);
        return !day.isBefore(FIRST) || !day.isAfter(LAST);   // the season runs over New Year
    }

    public static void init() {
        Chimney.init();
        ServerPlayerEvents.JOIN.register(p -> {
            if (isActive()) p.sendSystemMessage(Component.literal("🎄 Kerstwacht: you drew the short straw and work over Christmas. "
                    + "Somebody may get stuck in a chimney: keep an eye on the Spoedbord.").withStyle(ChatFormatting.RED));
        });
        // There used to be Santa hats. Saved ones turn into a cookie (ModItems), and that looks odd on a zombie's head.
        ServerEntityEvents.ENTITY_LOAD.register((e, level) -> {
            if (e instanceof Mob mob && mob.getItemBySlot(EquipmentSlot.HEAD).is(Items.COOKIE)) mob.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        });
    }

    /** The chimney call in this triage colour; De Kerstman is about as tough as the other mini-bosses of that colour. */
    static Calls.Offer offer(Calls.Triage triage, int bearing) {
        double[] s = switch (triage) {   // health, damage, armor
            case GROEN -> new double[]{45, 3, 2};
            case GEEL -> new double[]{95, 6, 6};
            case ORANJE -> new double[]{170, 9, 10};
            case ROOD, ZWART -> new double[]{290, 12, 14};
        };
        return new Calls.Offer(triage, Calls.Modifier.CHIMNEY, new Calls.Boss(() -> EntityTypes.HUSK, BOSS, "\"BMI 41? That's all fluid. And I'm NOT taking those statins.\"",
                s[0], s[1], s[2], null, triage == Calls.Triage.GROEN ? 0 : 1), bearing);
    }

    /** What De Kerstman leaves behind on top of a mini-boss's normal loot: his cookies, and coal for whoever deserves it. */
    static void loot(List<ItemStack> loot, RandomSource random) {
        loot.add(new ItemStack(Items.COOKIE, 4 + random.nextInt(5)));
        loot.add(new ItemStack(Items.COAL));
    }
}
