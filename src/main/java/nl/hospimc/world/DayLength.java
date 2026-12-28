package nl.hospimc.world;

import net.minecraft.core.Holder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.clock.ClockInstance;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.clock.WorldClocks;
import nl.hospimc.Config;

import java.util.Optional;

/**
 * Longer days: doctors need time to head out on a call, fight and still get home before dark. Vanilla's
 * day (sunrise to sunset) and night (sunset to sunrise) are 10 real minutes each; here the overworld clock
 * runs slower during the day, so by default daylight lasts 15 minutes and the night stays vanilla.
 * Both lengths are in config/hospimc.json. Uses the clock's own rate, which clients follow smoothly.
 */
public final class DayLength {
    /** Clock ticks of the daytime half (sunrise to sunset) and of the night half; each is 10 minutes in vanilla. */
    private static final int HALF = 12_000;
    private static final float VANILLA_MINUTES = 10f;

    private DayLength() {}

    public static void tick(MinecraftServer s) {
        if (s.getTickCount() % 20 != 0) return;
        ServerLevel level = s.overworld();
        Optional<? extends Holder<WorldClock>> clock = level.registryAccess().get(WorldClocks.OVERWORLD);
        if (clock.isEmpty()) return;
        ClockInstance c = level.clockManager().getInstance(clock.get());
        if (c == null || c.isPaused()) return;
        float want = isDaytime(c.totalTicks()) ? rate(Config.get().dayLengthMinutes) : rate(Config.get().nightLengthMinutes);
        if (Math.abs(c.rate() - want) > 1e-4f) level.clockManager().setRate(clock.get(), want);
    }

    /** True between sunrise and sunset (clock time 0-12000 of each 24000-tick day). */
    public static boolean isDaytime(long clockTicks) { return Math.floorMod(clockTicks, 24_000L) < HALF; }

    /** Clock rate that makes a 12000-tick half day last this many real minutes (vanilla if the setting is 0 or less). */
    public static float rate(double minutes) {
        return minutes <= 0 ? 1f : (float) (VANILLA_MINUTES / minutes);
    }

    /** Which in-game day it is (counts up at every sunrise, and when a night is slept through). */
    public static long dayNumber(ServerLevel level) {
        return Math.floorDiv(level.getOverworldClockTime(), 24_000L);
    }

    /** Real ticks until dawn (clock time 23500, when it gets light), at the current night speed. */
    public static long ticksUntilDawn(ServerLevel level) {
        long t = Math.floorMod(level.getOverworldClockTime(), 24_000L);
        long left = Math.max(0, 23_500L - t);
        return (long) (left / rate(Config.get().nightLengthMinutes));
    }

    /** Real ticks until {@link #dayNumber} goes up (sunrise), at the current day and night speeds. */
    public static long ticksUntilNextDay(ServerLevel level) {
        long t = Math.floorMod(level.getOverworldClockTime(), 24_000L);
        double day = Math.max(0, HALF - t) / rate(Config.get().dayLengthMinutes);
        double night = Math.min(HALF, 24_000L - t) / rate(Config.get().nightLengthMinutes);
        return (long) (day + night);
    }

    /** Real ticks a whole night (sunset to dawn) takes at the current night speed. */
    public static long nightTicks() {
        return (long) (11_500 / rate(Config.get().nightLengthMinutes));
    }
}
