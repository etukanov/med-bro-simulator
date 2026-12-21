package nl.hospimc.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import nl.hospimc.career.Career;
import nl.hospimc.career.Rank;
import nl.hospimc.registry.ModEffects;
import nl.hospimc.world.Burnout;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/** The class instruments. Each one is a melee weapon with an on-hit effect and/or a right-click ability. */
public final class Weapons {
    private Weapons() {}

    public static Set<Rank> fromTier(int tier) {
        EnumSet<Rank> s = EnumSet.noneOf(Rank.class);
        for (Rank r : Rank.values()) if (r.tier >= tier) s.add(r);
        return s;
    }

    /** Living entities near the player that are not the player and not on the player's team. */
    static List<LivingEntity> enemiesNear(ServerLevel level, ServerPlayer p, double radius) {
        return level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(radius),
                e -> e != p && e.isAlive() && !e.isAlliedTo(p) && !(e instanceof Player pl && (pl.isSpectator() || pl.isCreative())));
    }

    /** The player plus teammates nearby (vanilla /team). */
    static List<Player> alliesNear(ServerLevel level, ServerPlayer p, double radius) {
        return level.getEntitiesOfClass(Player.class, p.getBoundingBox().inflate(radius),
                e -> e == p || (e.isAlive() && e.isAlliedTo(p)));
    }

    // ── Geneeskunde-aspirant: still studying for the admission exam ──
    public static class ExamPencil extends MedicalWeapon {
        public ExamPencil(Properties props) {
            super(props, fromTier(0), "anyone", null, "cram session: speed I for 8s", 600);
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            p.addEffect(new MobEffectInstance(MobEffects.SPEED, 160, 0));
            p.sendOverlayMessage(Component.literal("✏ Cramming for the admission exam!").withStyle(ChatFormatting.GRAY));
            return true;
        }
    }

    // ── Geneeskunde student: first clinical skills lab ──
    public static class ReflexHammer extends MedicalWeapon {
        public ReflexHammer(Properties props) {
            super(props, fromTier(1), "Geneeskunde student or higher", "extra knockback, chance of slowness", null, 0);
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            Vec3 d = target.position().subtract(attacker.position()).normalize();
            target.knockback(0.6, -d.x, -d.z, level.damageSources().playerAttack(attacker), 1f);
            if (level.getRandom().nextFloat() < 0.3f) target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 0), attacker);
        }
    }

    // ── Stagiair: on the wards ──
    public static class Stethoscope extends MedicalWeapon {
        public Stethoscope(Properties props) {
            super(props, fromTier(2), "Stagiair or higher", null, "auscultate: players and hostile mobs within 20 blocks glow for 10s", 600);
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            List<ServerPlayer> found = level.getEntitiesOfClass(ServerPlayer.class, p.getBoundingBox().inflate(20),
                    o -> o != p && !o.isSpectator());
            level.playSound(null, p.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1f, 1f);
            List<net.minecraft.world.entity.Mob> monsters = level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(20),
                    m -> m instanceof net.minecraft.world.entity.monster.Enemy && m.isAlive());
            for (var m : monsters) m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 200, 0), p);
            if (!monsters.isEmpty()) p.sendSystemMessage(Component.literal("🩺 " + monsters.size() + " hostile mob(s) nearby now glow for 10s.").withStyle(ChatFormatting.DARK_AQUA));
            if (found.isEmpty()) {
                if (monsters.isEmpty()) p.sendSystemMessage(Component.literal("🩺 You only hear your own heartbeat.").withStyle(ChatFormatting.GRAY));
                return true;
            }
            p.sendSystemMessage(Component.literal("🩺 You hear " + found.size() + " heartbeat(s):").withStyle(ChatFormatting.AQUA));
            for (ServerPlayer o : found) {
                o.addEffect(new MobEffectInstance(MobEffects.GLOWING, 200, 0), p);
                p.sendSystemMessage(Component.literal("  " + o.getPlainTextName() + " ").append(Career.rankTag(Career.rank(o)))
                        .append(Component.literal(String.format(" — %.0f blocks, %.0f/%.0f ♥", p.distanceTo(o), o.getHealth() / 2, o.getMaxHealth() / 2))
                                .withStyle(ChatFormatting.GRAY)));
            }
            return true;
        }
    }

    // ── Co-assistent: drawing blood and giving injections ──
    public static class Syringe extends MedicalWeapon {
        public Syringe(Properties props) {
            super(props, fromTier(3), "Co-assistent or higher", "poisons", "inject yourself (+4 ♥) or a teammate (+6 ♥)", 200);
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            target.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 1), attacker);
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            p.heal(8f);
            level.sendParticles(ParticleTypes.HEART, p.getX(), p.getY() + 1.5, p.getZ(), 4, 0.3, 0.3, 0.3, 0);
            level.playSound(null, p.blockPosition(), SoundEvents.BEE_STING, SoundSource.PLAYERS, 0.7f, 1.6f);
            return true;
        }
        @Override
        public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
            if (player instanceof ServerPlayer sp && target.level() instanceof ServerLevel sl && target instanceof Player && target.isAlliedTo(sp)) {
                if (!canUse(sp)) { denyMessage(sp); return InteractionResult.FAIL; }
                if (sp.getCooldowns().isOnCooldown(stack)) return InteractionResult.FAIL;
                target.heal(12f);
                sl.sendParticles(ParticleTypes.HEART, target.getX(), target.getY() + 1.5, target.getZ(), 6, 0.3, 0.3, 0.3, 0);
                sp.getCooldowns().addCooldown(stack, 200);
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        }
    }

    // ── ASO (and both specialists) ───────────────────────────────────────
    public static class SutureNeedle extends MedicalWeapon {
        public SutureNeedle(Properties props) {
            super(props, EnumSet.of(Rank.ASO, Rank.SPECIALIST_INTERNE, Rank.SPECIALIST_HEELKUNDE),
                    "ASO or Specialist", "stitches the target up (slowness + weakness)", "stitch yourself: +6 ♥ and absorption", 400);
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, 1), attacker);
            target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 50, 0), attacker);
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            p.heal(12f);
            p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 400, 1));
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX(), p.getY() + 1, p.getZ(), 15, 0.4, 0.6, 0.4, 0);
            return true;
        }
    }

    // ── Specialist Interne Geneeskunde ───────────────────────────────────
    public static class Defibrillator extends MedicalWeapon {
        public Defibrillator(Properties props) {
            super(props, EnumSet.of(Rank.SPECIALIST_INTERNE), "Specialist Interne Geneeskunde",
                    "electric spark", "shock: 7 damage to enemies within 5 blocks, teammates +6 ♥", 300);
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getY() + 1, target.getZ(), 12, 0.3, 0.5, 0.3, 0.1);
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            for (LivingEntity e : enemiesNear(level, p, 5)) {
                e.hurtServer(level, level.damageSources().playerAttack(p), 7f);
                Vec3 d = e.position().subtract(p.position()).normalize();
                e.knockback(1.0, -d.x, -d.z, level.damageSources().playerAttack(p), 1f);
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, e.getX(), e.getY() + 1, e.getZ(), 20, 0.3, 0.6, 0.3, 0.2);
            }
            for (Player a : alliesNear(level, p, 5)) {
                a.heal(12f);
                level.sendParticles(ParticleTypes.HEART, a.getX(), a.getY() + 1.8, a.getZ(), 3, 0.3, 0.2, 0.3, 0);
            }
            level.playSound(null, p.blockPosition(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 0.4f, 2f);
            return true;
        }
    }

    /** Internist tank weapon: a steel oxygen cylinder swung like a club, which taunts everyone nearby. */
    public static class OxygenTank extends MedicalWeapon {
        public OxygenTank(Properties props) {
            super(props, EnumSet.of(Rank.SPECIALIST_INTERNE), "Specialist Interne Geneeskunde",
                    "heavy knockback, Slowness I 1.5s",
                    "code blue: enemies within 8 blocks are taunted (mobs attack you, players glow 6s + Slowness I 3s); you get Resistance I + Absorption I for 6s", 500);
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            Vec3 d = target.position().subtract(attacker.position()).normalize();
            target.knockback(0.8, -d.x, -d.z, level.damageSources().playerAttack(attacker), 0.8f);
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 0), attacker);
            level.sendParticles(ParticleTypes.CLOUD, target.getX(), target.getY() + 1, target.getZ(), 6, 0.3, 0.4, 0.3, 0.05);
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            for (LivingEntity e : enemiesNear(level, p, 8)) {
                if (e instanceof net.minecraft.world.entity.Mob m) m.setTarget(p);
                if (e instanceof Player) {
                    e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 120, 0), p);
                    e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 0), p);
                }
                level.sendParticles(ParticleTypes.ANGRY_VILLAGER, e.getX(), e.getY() + e.getBbHeight() + 0.3, e.getZ(), 2, 0.2, 0.1, 0.2, 0);
            }
            p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 120, 0));
            p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 120, 0));
            level.sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 1, p.getZ(), 40, 1.5, 0.6, 1.5, 0.08);
            level.playSound(null, p.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 1f, 1.4f);
            return true;
        }
    }

    // ── Specialist Heelkunde ─────────────────────────────────────────────
    public static class Scalpel extends MedicalWeapon {
        public Scalpel(Properties props) {
            super(props, EnumSet.of(Rank.SPECIALIST_HEELKUNDE), "Specialist Heelkunde", "bleeding",
                    "throw it: 6 damage + bleeding, and it comes straight back to your hand", 80);
        }
        public static final String TAG = "hospimc_scalpel";
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball blade =
                    new net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball(level, p, stack.copyWithCount(1));
            blade.addTag(TAG);
            blade.shootFromRotation(p, p.getXRot(), p.getYRot(), 0f, 2.2f, 0.3f);
            level.addFreshEntity(blade);
            level.playSound(null, p.blockPosition(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 0.8f, 1.6f);
            return true;
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            target.addEffect(new MobEffectInstance(ModEffects.BLEEDING, 80, 0), attacker);
            level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, target.getX(), target.getY() + 1, target.getZ(), 6, 0.3, 0.4, 0.3, 0.1);
        }
    }

    // ── HAIO (and Huisarts) ──────────────────────────────────────────────
    public static class BloodPressureCuff extends MedicalWeapon {
        public BloodPressureCuff(Properties props) {
            super(props, EnumSet.of(Rank.HAIO, Rank.HUISARTS), "HAIO or Huisarts",
                    "constricts (strong slowness)", "check your blood pressure: cures poison, bleeding and slowness", 300);
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 2), attacker);
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            p.removeEffect(MobEffects.POISON);
            p.removeEffect(MobEffects.SLOWNESS);
            p.removeEffect(MobEffects.WITHER);
            p.removeEffect(ModEffects.BLEEDING);
            p.heal(4f);
            p.sendOverlayMessage(Component.literal(String.format("Blood pressure 120/80 — %.0f/%.0f ♥", p.getHealth() / 2, p.getMaxHealth() / 2)).withStyle(ChatFormatting.GREEN));
            return true;
        }
    }

    // ── Huisarts ─────────────────────────────────────────────────────────
    public static class DoctorsBag extends MedicalWeapon {
        public DoctorsBag(Properties props) {
            super(props, EnumSet.of(Rank.HUISARTS), "Huisarts", null,
                    "house call: 6s Speed III and invisibility, in and out before anyone notices", 400);
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            p.addEffect(new MobEffectInstance(MobEffects.SPEED, 120, 2));
            p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 120, 0));
            level.sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.5, p.getZ(), 12, 0.3, 0.2, 0.3, 0.05);
            level.playSound(null, p.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.6f, 1.6f);
            return true;
        }
    }

    // ── ANIOS ────────────────────────────────────────────────────────────
    public static class Pager extends MedicalWeapon {
        public Pager(Properties props) {
            super(props, EnumSet.of(Rank.ANIOS), "ANIOS", null,
                    "night shift: 15s speed II, strength I and haste II, then 10s burnout", 1200);
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            p.addEffect(new MobEffectInstance(MobEffects.SPEED, 300, 1));
            p.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 300, 0));
            p.addEffect(new MobEffectInstance(MobEffects.HASTE, 300, 1));
            Burnout.schedule(p, 300);
            level.playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 1f, 2f);
            p.sendOverlayMessage(Component.literal("📞 DECT rings — night shift! (Belgian hospitals don't do pagers.)").withStyle(ChatFormatting.LIGHT_PURPLE));
            return true;
        }
    }

    // ── Geneeskunde student: the cheap early-game stick ──
    public static class TongueDepressor extends MedicalWeapon {
        public TongueDepressor(Properties props) {
            super(props, fromTier(1), "Geneeskunde student or higher", "say aah: fast jabs", null, 0);
        }
    }

    // ── Specialist Heelkunde: heavy, slow, breaks shields ──
    public static class BoneSaw extends MedicalWeapon {
        public BoneSaw(Properties props) {
            super(props, EnumSet.of(Rank.SPECIALIST_HEELKUNDE), "Specialist Heelkunde", "huge damage, disables shields for 5s, bleeding", null, 0);
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            target.addEffect(new MobEffectInstance(ModEffects.BLEEDING, 60, 0), attacker);
            level.playSound(null, target.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.4f, 1.8f);
        }
    }

    // ── Huisarts: throw prescriptions ──
    public static class PrescriptionPad extends MedicalWeapon {
        public static final String TAG = "hospimc_rx";

        public PrescriptionPad(Properties props) {
            super(props, EnumSet.of(Rank.HUISARTS), "Huisarts", null,
                    "throw a prescription: enemies get weakness + slowness II (8s), teammates a little speed", 30);
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball rx =
                    new net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball(level, p, new ItemStack(nl.hospimc.registry.ModItems.PRESCRIPTION));
            rx.addTag(TAG);
            rx.shootFromRotation(p, p.getXRot(), p.getYRot(), 0f, 1.4f, 0.5f);
            level.addFreshEntity(rx);
            level.playSound(null, p.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1f, 1.4f);
            return true;
        }

        /** Called from PvpRules when a prescription hits something. */
        public static void prescribe(ServerLevel level, ServerPlayer doctor, LivingEntity target) {
            if (target == doctor || target.isAlliedTo(doctor)) {
                target.addEffect(new MobEffectInstance(MobEffects.SPEED, 100, 0), doctor);
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, target.getX(), target.getY() + 1, target.getZ(), 8, 0.3, 0.5, 0.3, 0);
                if (target instanceof ServerPlayer tp) tp.sendOverlayMessage(Component.literal("📝 Dr. " + doctor.getPlainTextName() + " prescribed you a brisk walk.").withStyle(ChatFormatting.GREEN));
            } else {
                target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 160, 0), doctor);
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 160, 1), doctor);
                level.sendParticles(ParticleTypes.ANGRY_VILLAGER, target.getX(), target.getY() + 1, target.getZ(), 4, 0.3, 0.5, 0.3, 0);
                if (target instanceof ServerPlayer tp) tp.sendOverlayMessage(Component.literal("📝 Prescription: bed rest. You feel sluggish.").withStyle(ChatFormatting.RED));
            }
        }
    }

    // ── Huisarts ultimate: the prescription pen, a netherite stiletto ──
    public static class PrescriptionPen extends MedicalWeapon {
        public PrescriptionPen(Properties props) {
            super(props, EnumSet.of(Rank.HUISARTS), "Huisarts (ultimate)",
                    "+3 damage from behind; lifesteal: heals you 1 HP per hit (2 HP from behind)", null, 0);
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            Vec3 look = target.getViewVector(1f);
            Vec3 toAttacker = attacker.position().subtract(target.position()).normalize();
            boolean behind = look.x * toAttacker.x + look.z * toAttacker.z < -0.3;
            if (behind) {
                target.setInvulnerableTime(0);
                target.hurtServer(level, level.damageSources().playerAttack(attacker), 3f);
                level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + 1, target.getZ(), 10, 0.3, 0.4, 0.3, 0.2);
            }
            attacker.heal(behind ? 2f : 1f);
            level.sendParticles(ParticleTypes.HEART, attacker.getX(), attacker.getY() + 1.8, attacker.getZ(), 1, 0.2, 0.1, 0.2, 0);
        }
    }

    public static class AmputationSaw extends MedicalWeapon {
        public AmputationSaw(Properties props) {
            super(props, EnumSet.of(Rank.SPECIALIST_HEELKUNDE), "Specialist Heelkunde (ultimate)",
                    "massive damage, Bleeding II, disables shields for 5s", null, 0);
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            target.addEffect(new MobEffectInstance(ModEffects.BLEEDING, 80, 1), attacker);
            level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, target.getX(), target.getY() + 1, target.getZ(), 8, 0.3, 0.4, 0.3, 0.1);
        }
    }

    // ── Specialist Interne Geneeskunde ultimate: the MRI magnet (tank) ──
    public static class MriMagnet extends MedicalWeapon {
        public MriMagnet(Properties props) {
            super(props, EnumSet.of(Rank.SPECIALIST_INTERNE), "Specialist Interne (ultimate)", "heavy hits, slowness",
                    "magnetise: pull enemies within 10 blocks to you, they target you; you get Resistance I + Absorption II for 6s", 400);
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 0), attacker);
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            for (LivingEntity e : enemiesNear(level, p, 10)) {
                Vec3 pull = p.position().subtract(e.position());
                double d = Math.max(1, pull.length());
                e.setDeltaMovement(pull.normalize().scale(Math.min(1.6, d * 0.18)).add(0, 0.25, 0));
                e.needsSync = true;
                if (e instanceof net.minecraft.world.entity.Mob m) m.setTarget(p);
            }
            p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 120, 0));
            p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 120, 1));
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 1, p.getZ(), 40, 2, 1, 2, 0.2);
            level.playSound(null, p.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1f, 0.6f);
            return true;
        }
    }
}
