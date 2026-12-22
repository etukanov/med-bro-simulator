package nl.hospimc.registry;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffect;
import nl.hospimc.HospiMC;
import nl.hospimc.effect.BleedingEffect;

public final class ModEffects {
    public static final Holder<MobEffect> BLEEDING =
            Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, HospiMC.id("bleeding"), new BleedingEffect());

    public static final Holder<MobEffect> INFECTION =
            Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, HospiMC.id("infection"), new nl.hospimc.effect.InfectionEffect());
    public static final Holder<MobEffect> IMMUNITY =
            Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, HospiMC.id("immunity"), new nl.hospimc.effect.ImmunityEffect());
    /** From Hospital Coffee. */
    public static final Holder<MobEffect> WIDE_AWAKE =
            Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, HospiMC.id("wide_awake"), new nl.hospimc.effect.WideAwakeEffect());

    public static final Holder<MobEffect> BURNOUT =
            Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, HospiMC.id("burnout"), new nl.hospimc.effect.BurnoutEffect());

    private ModEffects() {}

    public static void init() {}
}
