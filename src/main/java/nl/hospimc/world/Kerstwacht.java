package nl.hospimc.world;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.illager.AbstractIllager;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import nl.hospimc.Config;
import nl.hospimc.helper.Helpers;
import nl.hospimc.registry.ModItems;

import java.time.LocalDate;
import java.time.MonthDay;
import java.util.Locale;

/**
 * The Kerstwacht: somebody has to work over Christmas. From 24 December to 6 January (Driekoningen), on the server's own calendar,
 * patients wear Santa hats and the Spoedbord now and then has a call to a man stuck in a chimney ({@link Chimney}), who turns out
 * to be De Kerstman. The config option "kerstwacht" can keep it on or off all year.
 */
public final class Kerstwacht {
    private static final MonthDay FIRST = MonthDay.of(12, 24), LAST = MonthDay.of(1, 6);
    /** Chance that a day's calls include the chimney. */
    static final float CALL_CHANCE = 0.25f;
    /** Of the patients that just wander around; on a call they all wear one. */
    private static final float HAT_CHANCE = 1 / 3f;
    private static final float HAT_DROP = 0.05f;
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
            if (isActive()) p.sendSystemMessage(Component.literal("🎄 Kerstwacht: you drew the short straw and work over Christmas. Patients wear Santa hats, "
                    + "and somebody may get stuck in a chimney: keep an eye on the Spoedbord.").withStyle(ChatFormatting.RED));
        });
        // Whoever still wears a hat after the holidays takes it off.
        ServerEntityEvents.ENTITY_LOAD.register((e, level) -> {
            if (e instanceof Mob mob && wearsHat(mob) && !isActive()) mob.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((e, source) -> {
            if (e instanceof Mob mob && wearsHat(mob) && e.level() instanceof ServerLevel level && Helpers.killer(source, e) != null
                    && level.getRandom().nextFloat() < HAT_DROP) Block.popResource(level, e.blockPosition(), new ItemStack(ModItems.KERSTMUTS));
        });
    }

    private static boolean wearsHat(Mob mob) { return mob.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.KERSTMUTS); }

    /** Puts a hat on a patient with a bare head that fits one. It is only for show: no armor, and no shade from the sun (MobMixin). */
    static void giveHat(Mob mob) {
        if (!(mob instanceof Zombie || mob instanceof AbstractSkeleton || mob instanceof AbstractIllager) || !mob.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) return;
        mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.KERSTMUTS));
        mob.setDropChance(EquipmentSlot.HEAD, 0f);
    }

    /** For a patient outside a call. */
    static void maybeGiveHat(Mob mob) {
        if (isActive() && mob.getRandom().nextFloat() < HAT_CHANCE) giveHat(mob);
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

    /** What De Kerstman leaves behind on top of a mini-boss's normal loot: his hat, his cookies, and coal for whoever deserves it. */
    static void loot(ServerLevel level, net.minecraft.world.entity.LivingEntity boss) {
        Block.popResource(level, boss.blockPosition(), new ItemStack(ModItems.KERSTMUTS));
        Block.popResource(level, boss.blockPosition(), new ItemStack(Items.COOKIE, 4 + level.getRandom().nextInt(5)));
        Block.popResource(level, boss.blockPosition(), new ItemStack(Items.COAL));
    }
}
