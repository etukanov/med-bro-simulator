package nl.hospimc.world;

import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import nl.hospimc.Config;
import nl.hospimc.item.Weapons;
import nl.hospimc.registry.ModItems;

import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * Patients as quests: villagers fall ill. A Stagiair or higher diagnoses them with a stethoscope;
 * then anyone with the right treatment can cure them for patient files. Rivals can steal your patients.
 */
public final class Patients {
    private static final String ILL = "hospimc_ill";
    private static final String DIAGNOSED = "hospimc_diagnosed";
    private static final String DISEASE_PREFIX = "hospimc_disease_";
    private static final String SINCE_PREFIX = "hospimc_since_";
    private static final long RECOVER_AFTER = 20L * 60 * 15;

    public enum Disease {
        FRACTURE("Fracture", () -> ModItems.BANDAGE),
        INFECTION("Infection", () -> ModItems.PILL_STRIP),
        ANAPHYLAXIS("Anaphylactic shock", () -> ModItems.ADRENALINE),
        ANEMIA("Anemia", () -> ModItems.BLOOD_SAMPLE);

        final String displayName;
        final Supplier<Item> treatment;

        Disease(String displayName, Supplier<Item> treatment) {
            this.displayName = displayName;
            this.treatment = treatment;
        }

        String treatmentName() { return new ItemStack(treatment.get()).getHoverName().getString(); }
    }

    private Patients() {}

    public static void init() {
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (!(entity instanceof Villager v) || !v.entityTags().contains(ILL)) return InteractionResult.PASS;
            if (!(player instanceof ServerPlayer sp) || !(level instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
            Disease d = diseaseOf(v);
            if (d == null) return InteractionResult.PASS;
            ItemStack held = sp.getItemInHand(hand);
            boolean diagnosed = v.entityTags().contains(DIAGNOSED);

            if (held.getItem() instanceof Weapons.Stethoscope steth) {
                if (!steth.canUse(sp)) { steth.denyMessage(sp); return InteractionResult.FAIL; }
                if (!diagnosed) {
                    v.addTag(DIAGNOSED);
                    v.setCustomName(Component.literal("🤒 " + d.displayName + " → " + d.treatmentName()).withStyle(ChatFormatting.RED));
                    sl.playSound(null, v.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.NEUTRAL, 0.8f, 1.2f);
                }
                sp.sendSystemMessage(Component.literal("🩺 Diagnosis: " + d.displayName + ". Treat with: " + d.treatmentName() + ".").withStyle(ChatFormatting.AQUA));
                return InteractionResult.SUCCESS;
            }
            boolean isTreatmentItem = false;
            for (Disease any : Disease.values()) if (held.getItem() == any.treatment.get()) isTreatmentItem = true;
            if (!isTreatmentItem) return InteractionResult.PASS;
            if (!diagnosed) {
                sp.sendSystemMessage(Component.literal("Diagnose this patient first (a Stagiair or higher with a stethoscope).").withStyle(ChatFormatting.YELLOW));
                return InteractionResult.SUCCESS;
            }
            if (held.getItem() != d.treatment.get()) {
                sp.sendSystemMessage(Component.literal("That's the wrong treatment for " + d.displayName + "!").withStyle(ChatFormatting.RED));
                return InteractionResult.SUCCESS;
            }
            if (!sp.isCreative()) held.shrink(1);
            cure(v);
            Advancements.grant(sp, "patient_cured");
            nl.hospimc.career.Career.give(sp, new ItemStack(ModItems.PATIENT_FILE, 2));
            sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, v.getX(), v.getY() + 1.5, v.getZ(), 15, 0.4, 0.4, 0.4, 0);
            sl.playSound(null, v.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.NEUTRAL, 0.6f, 1.5f);
            sp.sendSystemMessage(Component.literal("💚 Patient treated! You received 2 patient files.").withStyle(ChatFormatting.GREEN));
            return InteractionResult.SUCCESS;
        });
    }

    private static Disease diseaseOf(Villager v) {
        for (String t : v.entityTags()) {
            if (t.startsWith(DISEASE_PREFIX)) {
                try { return Disease.valueOf(t.substring(DISEASE_PREFIX.length()).toUpperCase(Locale.ROOT)); }
                catch (IllegalArgumentException ignored) { }
            }
        }
        return null;
    }

    private static boolean isIllnessTag(String t) {
        return t.equals(ILL) || t.equals(DIAGNOSED) || t.startsWith(DISEASE_PREFIX) || t.startsWith(SINCE_PREFIX);
    }

    /** Hospital staff (receptionist, doctors) are villagers too, but they never call in sick. */
    private static boolean isStaff(Villager v) {
        return v.entityTags().stream().anyMatch(t -> t.startsWith("hospimc_") && !isIllnessTag(t));
    }

    private static void cure(Villager v) {
        for (String t : List.copyOf(v.entityTags())) if (isIllnessTag(t)) v.removeTag(t);
        v.setCustomName(null);
        v.setCustomNameVisible(false);
        v.removeEffect(MobEffects.SLOWNESS);
        v.removeEffect(MobEffects.GLOWING);
    }

    public static void tick(MinecraftServer server) {
        int every = Config.get().patientIntervalSeconds;
        if (every <= 0 || server.getTickCount() % (20 * every) != 0) return;
        ServerLevel level = server.overworld();
        var r = level.getRandom();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.level() != level) continue;
            List<Villager> near = level.getEntitiesOfClass(Villager.class, p.getBoundingBox().inflate(48), v -> v.isAlive() && !isStaff(v));
            for (Villager v : near) {
                // Sick villagers recover on their own after a while.
                if (v.entityTags().contains(ILL)) {
                    long since = v.entityTags().stream().filter(t -> t.startsWith(SINCE_PREFIX))
                            .mapToLong(t -> Long.parseLong(t.substring(SINCE_PREFIX.length()))).findFirst().orElse(0);
                    if (level.getGameTime() - since > RECOVER_AFTER) cure(v);
                }
            }
            if (r.nextFloat() > 0.35f) continue;
            List<Villager> healthy = near.stream().filter(v -> !v.entityTags().contains(ILL) && !v.hasCustomName()).toList();   // being ill takes over the name
            if (healthy.isEmpty()) continue;
            Villager v = healthy.get(r.nextInt(healthy.size()));
            Disease d = Disease.values()[r.nextInt(Disease.values().length)];
            v.addTag(ILL);
            v.addTag(DISEASE_PREFIX + d.name().toLowerCase(Locale.ROOT));
            v.addTag(SINCE_PREFIX + level.getGameTime());
            v.setCustomName(Component.literal("🤒 Sick villager").withStyle(ChatFormatting.RED));
            v.setCustomNameVisible(true);
            v.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, (int) RECOVER_AFTER, 1));
            v.addEffect(new MobEffectInstance(MobEffects.GLOWING, (int) RECOVER_AFTER, 0));
            for (ServerPlayer o : level.getEntitiesOfClass(ServerPlayer.class, v.getBoundingBox().inflate(64), x -> true)) {
                o.sendSystemMessage(Component.literal(String.format("🤒 A villager fell ill near %d, %d. First doctor there gets the patient!",
                        v.blockPosition().getX(), v.blockPosition().getZ())).withStyle(ChatFormatting.YELLOW));
            }
        }
    }
}
