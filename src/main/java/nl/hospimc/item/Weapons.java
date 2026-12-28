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

import static nl.hospimc.item.GearText.*;

/** The class instruments. Each one is a melee weapon with an on-hit effect and/or a right-click ability. */
public final class Weapons {
    private Weapons() {}

    // Description lines shared by the weapons of one class
    /** Radioloog: see {@link ClassKit#fluoroscopy}. */
    private static final String FLUOROSCOPY = sneakRightClick(600, "fluoroscopy, enemies within 40 blocks glow through walls for 10s");
    /** Huisarts: see {@link ClassKit#switchStance}. */
    private static final String SWITCH_STANCE = sneakRightClick(0, "switch between melee and ranged");
    /** Chirurg: see {@link ClassKit#surgicalCrit}. */
    private static String precisionCut(int damage) { return "Precision cut: +" + damage + " damage (25% of hits, always on a jump crit)"; }

    public static Set<Rank> fromTier(int tier) {
        EnumSet<Rank> s = EnumSet.noneOf(Rank.class);
        for (Rank r : Rank.values()) if (r.tier >= tier) s.add(r);
        return s;
    }

    /** A tier 4 class instrument: only that class uses it in its own tier, and everyone from tier 5 up keeps it (Eldar, 2026-12-27). */
    private static Set<Rank> orHigher(Rank rank) {
        Set<Rank> s = fromTier(rank.tier + 1);
        s.add(rank);
        return s;
    }

    /** Living entities near the player that they may hurt: no teammates, and no players at all while PvP is off. */
    static List<LivingEntity> enemiesNear(ServerLevel level, ServerPlayer p, double radius) {
        return level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(radius),
                e -> e.isAlive() && ClassKit.mayHurt(p, e) && !(e instanceof Player pl && (pl.isSpectator() || pl.isCreative())));
    }

    /** The player plus teammates nearby (hospital colleagues or vanilla /team). */
    static List<Player> alliesNear(ServerLevel level, ServerPlayer p, double radius) {
        return level.getEntitiesOfClass(Player.class, p.getBoundingBox().inflate(radius),
                e -> e == p || (e.isAlive() && e.isAlliedTo(p)));
    }

    // ── Geneeskunde-aspirant: still studying for the admission exam ──
    public static class ExamPencil extends MedicalWeapon {
        public ExamPencil(Properties props) {
            super(props, fromTier(0), "anyone", 600, "HB only. Colour inside the circles.",
                    rightClick(600, "cram session, Speed I for 8s"));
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
            super(props, fromTier(1), "Geneeskunde student or higher", 0, "Aim for the knee. The rest is assault.",
                    hit("extra knockback, 30% chance of Slowness I for 2s"));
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
            super(props, fromTier(2), "Stagiair or higher", 600, "Always cold. That's not a defect.",
                    rightClick(600, "players and hostile mobs within 20 blocks glow for 10s, and you hear how much ♥ the players have"),
                    "Right-click a sick villager: diagnose it");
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
            super(props, fromTier(3), "Co-assistent or higher", 200, "Third attempt. The vein is fine, it's you.",
                    hit("Poison II for 3s"),
                    rightClick(200, "+4 ♥ for you, or +6 ♥ for the teammate you click"));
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
                startCooldown(sp, stack, 200);
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        }
    }

    // ── ASO, and everyone from tier 5 up ─────────────────────────────────
    public static class SutureNeedle extends MedicalWeapon {
        public SutureNeedle(Properties props) {
            super(props, orHigher(Rank.ASO), "ASO, or anyone from tier 5 up", 400, "One more stitch. Famous last words.",
                    hit("Slowness II + Weakness I for 2.5s"),
                    rightClick(400, "stitch yourself, +6 ♥ and Absorption II for 20s"));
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
            super(props, EnumSet.of(Rank.SPECIALIST_INTERNE), "Internist", 300, "Everybody clear! You too, student.",
                    hit("+1 ♥ for you"),
                    rightClick(300, "8 damage and a shove to enemies within 5 blocks, +6 ♥ for you and your teammates"));
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getY() + 1, target.getZ(), 12, 0.3, 0.5, 0.3, 0.1);
            ClassKit.drain(level, attacker, target, 2f);
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            for (LivingEntity e : enemiesNear(level, p, 5)) {
                e.hurtServer(level, level.damageSources().playerAttack(p), 8f);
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

    /** Internist ultimate: a bag of O-negative. Every hit drains the target; right-click shares it with the team. */
    public static class TransfusionBag extends MedicalWeapon {
        public TransfusionBag(Properties props) {
            super(props, EnumSet.of(Rank.SPECIALIST_INTERNE), "Internist", 400, "O-negative. Fits everyone, and nobody asks whose it was.",
                    hit("+1.5 ♥ for you"),
                    rightClick(400, "5 damage to enemies within 6 blocks, +2 ♥ for you per enemy (up to 8 ♥). You and your teammates get Regeneration II + Strength I for 8s"));
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            ClassKit.drain(level, attacker, target, 3f);
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            float drained = 0;
            for (LivingEntity e : enemiesNear(level, p, 6)) {
                if (!ClassKit.mayHurt(p, e)) continue;
                ClassKit.bonusDamage(level, p, e, 5f);
                ClassKit.drain(level, p, e, 0f);
                drained += 4f;
            }
            p.heal(Math.min(16f, drained));
            for (Player a : alliesNear(level, p, 6)) {
                a.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 160, 1));
                a.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 160, 0));
                level.sendParticles(ParticleTypes.HEART, a.getX(), a.getY() + 1.8, a.getZ(), 4, 0.3, 0.2, 0.3, 0);
            }
            level.playSound(null, p.blockPosition(), SoundEvents.HONEY_DRINK.value(), SoundSource.PLAYERS, 1f, 0.7f);
            return true;
        }
    }

    /** Anesthesist tank weapon: a steel oxygen cylinder swung like a club, which taunts everyone nearby. */
    public static class OxygenTank extends MedicalWeapon {
        public OxygenTank(Properties props) {
            super(props, EnumSet.of(Rank.SPECIALIST_ANESTHESIE), "Anesthesist", 500, "Keep away from open flames. And from heads.",
                    hit("extra knockback"),
                    chargedHit("Slowness II + Weakness I for 3s"),
                    rightClick(500, "mobs within 8 blocks attack you, enemy players glow for 6s and get Slowness I for 3s. You get Resistance I + Absorption I for 6s"));
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            Vec3 d = target.position().subtract(attacker.position()).normalize();
            target.knockback(0.8, -d.x, -d.z, level.damageSources().playerAttack(attacker), 0.8f);
            if (ClassKit.heavy(attacker)) ClassKit.sedate(level, attacker, target, 60, 1, 0);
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

    /** Anesthesist: the laryngoscope, a steel club with a light on the end. */
    public static class Laryngoscope extends MedicalWeapon {
        public Laryngoscope(Properties props) {
            super(props, EnumSet.of(Rank.SPECIALIST_ANESTHESIE), "Anesthesist", 300, "Open wide. No, wider.",
                    chargedHit("Slowness I + Weakness I + Nausea for 3s"),
                    rightClick(300, "intubate the enemy you look at (4 blocks), Slowness VI + Weakness IV for 2s"));
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            if (!ClassKit.heavy(attacker)) return;
            ClassKit.sedate(level, attacker, target, 60, 0, 0);
            target.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 60, 0), attacker);
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            var hit = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(p, p.getEyePosition(),
                    p.getEyePosition().add(p.getViewVector(1f).scale(4)), p.getBoundingBox().expandTowards(p.getViewVector(1f).scale(4)).inflate(1),
                    e -> e instanceof LivingEntity le && le.isAlive() && ClassKit.mayHurt(p, le), 16);
            if (hit == null || !(hit.getEntity() instanceof LivingEntity target)) {
                p.sendOverlayMessage(Component.literal("Nobody to intubate in front of you.").withStyle(ChatFormatting.GRAY));
                return false;
            }
            ClassKit.sedate(level, p, target, 40, 5, 3);
            level.sendParticles(ParticleTypes.END_ROD, target.getX(), target.getEyeY(), target.getZ(), 10, 0.2, 0.2, 0.2, 0.02);
            level.playSound(null, target.blockPosition(), SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.PLAYERS, 1f, 1.5f);
            if (target instanceof ServerPlayer tp) tp.sendOverlayMessage(Component.literal("👄 You've been intubated. Breathe.").withStyle(ChatFormatting.DARK_PURPLE));
            return true;
        }
    }

    /** Anesthesist ultimate: the propofol pump. "Count back from ten..." */
    public static class PropofolPump extends MedicalWeapon {
        public PropofolPump(Properties props) {
            super(props, EnumSet.of(Rank.SPECIALIST_ANESTHESIE), "Anesthesist", 500, "Count back from ten...",
                    hit("Slowness I for 1.5s"),
                    chargedHit("Slowness IV + Weakness II + Darkness for 3s"),
                    rightClick(500, "Slowness III + Weakness II for 5s to enemies within 6 blocks, and mobs forget about you"));
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            if (ClassKit.heavy(attacker)) {
                ClassKit.sedate(level, attacker, target, 60, 3, 1);
                target.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0), attacker);
            } else {
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 0), attacker);
            }
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            for (LivingEntity e : enemiesNear(level, p, 6)) {
                if (!ClassKit.mayHurt(p, e)) continue;
                ClassKit.sedate(level, p, e, 100, 2, 1);
                if (e instanceof net.minecraft.world.entity.Mob m && m.getTarget() == p) m.setTarget(null);
                if (e instanceof ServerPlayer tp) tp.sendOverlayMessage(Component.literal("💤 Count back from ten... nine... eig...").withStyle(ChatFormatting.DARK_PURPLE));
            }
            level.sendParticles(ParticleTypes.WHITE_ASH, p.getX(), p.getY() + 1, p.getZ(), 80, 3, 1, 3, 0.02);
            level.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.2f, 0.5f);
            return true;
        }
    }

    // ── Specialist Heelkunde ─────────────────────────────────────────────
    public static class Scalpel extends MedicalWeapon {
        public Scalpel(Properties props) {
            super(props, EnumSet.of(Rank.SPECIALIST_HEELKUNDE), "Chirurg", 80, "The sharp side goes towards the patient.",
                    hit("Bleeding for 4s, stacks up to II"),
                    precisionCut(5),
                    rightClick(80, "throw it, 10 damage + Bleeding I for 4s. It comes straight back"));
        }
        public static final String TAG = "hospimc_scalpel";
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball blade =
                    new net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball(level, p, stack.copyWithCount(1));
            blade.addTag(TAG);
            ClassKit.markThrown(level, blade, stack);
            blade.shootFromRotation(p, p.getXRot(), p.getYRot(), 0f, 2.2f, 0.3f);
            level.addFreshEntity(blade);
            level.playSound(null, p.blockPosition(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 0.8f, 1.6f);
            return true;
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            ClassKit.stackBleed(attacker, target, 80, 2);
            ClassKit.surgicalCrit(level, attacker, target, 5f);
            level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, target.getX(), target.getY() + 1, target.getZ(), 6, 0.3, 0.4, 0.3, 0.1);
        }
    }

    // ── HAIO, and everyone from tier 5 up ────────────────────────────────
    public static class BloodPressureCuff extends MedicalWeapon {
        public BloodPressureCuff(Properties props) {
            super(props, orHigher(Rank.HAIO), "HAIO, or anyone from tier 5 up", 300, "Relax your arm. No, relax. RELAX.",
                    hit("Slowness III for 2s"),
                    rightClick(300, "+2 ♥ for you, stops Poison, Bleeding, Slowness and Wither"));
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
            super(props, EnumSet.of(Rank.HUISARTS), "Huisarts", 400, "Weighs nine kilos. Eight of those are expired samples.",
                    melee(400, "house call, Speed III + Invisibility for 6s"),
                    ranged(15, "throw a pill, 9 damage"),
                    SWITCH_STANCE);
        }
        @Override protected boolean hasStances() { return true; }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            if (p.isShiftKeyDown()) { ClassKit.switchStance(p, stack); return true; }
            if (ClassKit.ranged(stack)) {
                ClassKit.dart(level, p, stack, new ItemStack(nl.hospimc.registry.ModItems.PILL_STRIP), 9f, 1.6f);
                return true;
            }
            p.addEffect(new MobEffectInstance(MobEffects.SPEED, 120, 2));
            p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 120, 0));
            level.sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.5, p.getZ(), 12, 0.3, 0.2, 0.3, 0.05);
            level.playSound(null, p.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.6f, 1.6f);
            return true;
        }
        @Override protected int cooldownTicks(ServerPlayer p, ItemStack stack, boolean sneaking) {
            return sneaking ? 0 : ClassKit.ranged(stack) ? 15 : 400;
        }
    }

    // ── ANIOS, and everyone from tier 5 up ───────────────────────────────
    public static class Pager extends MedicalWeapon {
        public Pager(Properties props) {
            super(props, orHigher(Rank.ANIOS), "ANIOS, or anyone from tier 5 up", 1200, "It only rings when you sit down.",
                    rightClick(1200, "night shift, Speed II + Strength I + Haste II for 15s, then Weakness II + Slowness I for 10s"));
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

    // ── ASO, HAIO, ANIOS and everyone above: three Epic weapons they share. One handles like a sword, one like a spear, one like an axe ──
    private static final Set<Rank> RESIDENTS_UP = fromTier(4);

    /** The sword. The handover list never ends, so it also hits whoever stands next to your target. */
    public static class Overdrachtslijst extends MedicalWeapon {
        public Overdrachtslijst(Properties props) {
            super(props, RESIDENTS_UP, "ASO, HAIO, ANIOS or higher", 300, "Bed 12 is stable. Don't ask about bed 13.",
                    chargedHit("4 damage to other enemies within 2 blocks of the target"),
                    rightClick(300, "handover, the enemy you look at (6 blocks) gets all your bad effects (up to 10s), plus Slowness I + Weakness I for 3s"));
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            if (!ClassKit.heavy(attacker)) return;
            boolean any = false;
            for (LivingEntity e : enemiesNear(level, attacker, 6)) {
                if (e == target || e.distanceToSqr(target) > 4) continue;
                ClassKit.bonusDamage(level, attacker, e, 4f);
                any = true;
            }
            if (any) level.sendParticles(ParticleTypes.SWEEP_ATTACK, target.getX(), target.getY() + 1, target.getZ(), 1, 0, 0, 0, 0);
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            LivingEntity t = lookTarget(p, 6);
            if (t == null) {
                p.sendOverlayMessage(Component.literal("Nobody here to hand over to. You stay until someone shows up.").withStyle(ChatFormatting.GRAY));
                return false;
            }
            t.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 0), p);
            t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0), p);
            int n = 0;
            for (MobEffectInstance e : List.copyOf(p.getActiveEffects())) {
                if (e.getEffect().value().getCategory() != net.minecraft.world.effect.MobEffectCategory.HARMFUL || e.isInfiniteDuration()) continue;
                p.removeEffect(e.getEffect());
                t.addEffect(new MobEffectInstance(e.getEffect(), Math.min(200, e.getDuration()), Math.min(1, e.getAmplifier())), p);
                n++;
            }
            level.sendParticles(ParticleTypes.ENCHANT, t.getX(), t.getY() + 1.5, t.getZ(), 25, 0.4, 0.5, 0.4, 0.2);
            level.playSound(null, p.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.5f, 0.8f);
            p.sendOverlayMessage(Component.literal(n == 0 ? "Handover done: \"quiet shift, nothing special.\"" : "Handover done. Your " + (n == 1 ? "problem is" : n + " problems are") + " theirs now.")
                    .withStyle(ChatFormatting.AQUA));
            return true;
        }
    }

    /** The spear: vanilla jab and charge (see MedicalWeapon.use), so no separate right-click trick. */
    public static class Wondhaak extends MedicalWeapon {
        public Wondhaak(Properties props) {
            super(props, RESIDENTS_UP, "ASO, HAIO, ANIOS or higher", 0, "Hold this for me. For three hours.",
                    hit("goes through every enemy in line, up to 4.5 blocks away"),
                    "Hold right-click: charge like a spear, more damage the faster you run + Bleeding II for 4s");
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            if (attacker.isUsingItem() && ClassKit.mayHurt(attacker, target)) target.addEffect(new MobEffectInstance(ModEffects.BLEEDING, 80, 1), attacker);
        }
    }

    /** The axe: slow and heavy, and it knocks shields down. */
    public static class Fietspomp extends MedicalWeapon {
        public Fietspomp(Properties props) {
            super(props, RESIDENTS_UP, "ASO, HAIO, ANIOS or higher", 240, "For the bike in the basement. Or a flat patient.",
                    hit("disables shields for 5s"),
                    rightClick(240, "6 damage and strong knockback to enemies in front of you (5 blocks)"));
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            for (LivingEntity e : cone(level, p, 5)) {
                ClassKit.bonusDamage(level, p, e, 6f);
                Vec3 d = e.position().subtract(p.position()).normalize();
                e.knockback(1.4, -d.x, -d.z, level.damageSources().playerAttack(p), 1.4f);
            }
            Vec3 dir = p.getViewVector(1f), at = p.getEyePosition().add(dir);
            for (int i = 0; i < 20; i++) level.sendParticles(ParticleTypes.CLOUD, at.x, at.y - 0.3, at.z, 0, dir.x + p.getRandom().nextGaussian() * 0.25, dir.y, dir.z + p.getRandom().nextGaussian() * 0.25, 0.5);
            level.playSound(null, p.blockPosition(), SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 1f, 1.3f);
            return true;
        }
    }

    // ── Geneeskunde student: the cheap early-game stick ──
    public static class TongueDepressor extends MedicalWeapon {
        public TongueDepressor(Properties props) {
            super(props, fromTier(1), "Geneeskunde student or higher", 0, "Say aah.");
        }
    }

    // ── Specialist Heelkunde: heavy, slow, breaks shields ──
    public static class BoneSaw extends MedicalWeapon {
        public BoneSaw(Properties props) {
            super(props, EnumSet.of(Rank.SPECIALIST_HEELKUNDE), "Chirurg", 0, "Orthopaedics calls this one the gentle option.",
                    hit("Bleeding for 3s, stacks up to II. Disables shields for 5s"),
                    precisionCut(8));
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            ClassKit.stackBleed(attacker, target, 60, 2);
            ClassKit.surgicalCrit(level, attacker, target, 8f);
            level.playSound(null, target.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.4f, 1.8f);
        }
    }

    // ── Huisarts: throw prescriptions ──
    public static class PrescriptionPad extends MedicalWeapon {
        public static final String TAG = "hospimc_rx";

        public PrescriptionPad(Properties props) {
            super(props, EnumSet.of(Rank.HUISARTS), "Huisarts", 30, "Nobody can read it. The pharmacist just guesses.",
                    rightClick(30, "throw a prescription, 7 damage, Slowness II + Weakness I for 8s (players 3s). Teammates get Speed I for 5s"));
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball rx =
                    new net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball(level, p, new ItemStack(nl.hospimc.registry.ModItems.PRESCRIPTION));
            rx.addTag(TAG);
            ClassKit.markThrown(level, rx, stack);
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
            } else if (ClassKit.mayHurt(doctor, target)) {
                ClassKit.bonusDamage(level, doctor, target, 7f);
                int ticks = target instanceof net.minecraft.world.entity.player.Player ? 60 : 160;   // 8s would lock a player down for a whole duel
                target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, 0), doctor);
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, 1), doctor);
                level.sendParticles(ParticleTypes.ANGRY_VILLAGER, target.getX(), target.getY() + 1, target.getZ(), 4, 0.3, 0.5, 0.3, 0);
                if (target instanceof ServerPlayer tp) tp.sendOverlayMessage(Component.literal("📝 Prescription: bed rest. You feel sluggish.").withStyle(ChatFormatting.RED));
            }
        }
    }

    // ── Huisarts ultimate: the prescription pen, a netherite stiletto ──
    public static class PrescriptionPen extends MedicalWeapon {
        public PrescriptionPen(Properties props) {
            super(props, EnumSet.of(Rank.HUISARTS), "Huisarts", 300, "Mightier than the scalpel. Stolen from a drug rep.",
                    hit("+0.5 ♥ for you. From behind: +4 damage, and +1 ♥ instead"),
                    melee(300, "sign a sick note, +4 ♥ and Speed I for 5s"),
                    ranged(15, "throw the pen, 12 damage and +0.5 ♥ for you"),
                    SWITCH_STANCE);
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            Vec3 look = target.getViewVector(1f);
            Vec3 toAttacker = attacker.position().subtract(target.position()).normalize();
            boolean behind = look.x * toAttacker.x + look.z * toAttacker.z < -0.3;
            if (behind) {
                ClassKit.bonusDamage(level, attacker, target, 4f);
                level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + 1, target.getZ(), 10, 0.3, 0.4, 0.3, 0.2);
            }
            attacker.heal(behind ? 2f : 1f);
            level.sendParticles(ParticleTypes.HEART, attacker.getX(), attacker.getY() + 1.8, attacker.getZ(), 1, 0.2, 0.1, 0.2, 0);
        }
        @Override public void onDartHit(ServerLevel level, ServerPlayer shooter, LivingEntity target) { shooter.heal(1f); }
        @Override protected boolean hasStances() { return true; }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            if (p.isShiftKeyDown()) { ClassKit.switchStance(p, stack); return true; }
            if (ClassKit.ranged(stack)) {
                ClassKit.dart(level, p, stack, stack, 12f, 2.2f);
                return true;
            }
            p.heal(8f);
            p.addEffect(new MobEffectInstance(MobEffects.SPEED, 100, 0));
            p.sendOverlayMessage(Component.literal("📝 Sick note signed: three days of rest. Starting now.").withStyle(ChatFormatting.GREEN));
            return true;
        }
        @Override protected int cooldownTicks(ServerPlayer p, ItemStack stack, boolean sneaking) {
            return sneaking ? 0 : ClassKit.ranged(stack) ? 15 : 300;
        }
    }

    /** Chirurg ultimate: the hardest hits of all, and a spin for when the whole waiting room attacks at once. */
    public static class AmputationSaw extends MedicalWeapon {
        private static final int SPIN_COOLDOWN = 200;
        private static final double SPIN_RADIUS = 4;
        private static final float SPIN_DAMAGE = 5f;

        public AmputationSaw(Properties props) {
            super(props, EnumSet.of(Rank.SPECIALIST_HEELKUNDE), "Chirurg", SPIN_COOLDOWN, "Straight from 1860. So is the bedside manner.",
                    hit("Bleeding for 4s, stacks up to III. Disables shields for 5s"),
                    precisionCut(10),
                    rightClick(SPIN_COOLDOWN, "spin around, " + (int) SPIN_DAMAGE + " damage + Bleeding II for 4s to enemies within " + (int) SPIN_RADIUS + " blocks"));
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            for (LivingEntity e : enemiesNear(level, p, SPIN_RADIUS)) {
                // Not through walls, and it leaves villagers, staff, pets and farm animals alone
                if (!ClassKit.hostile(p, e) || !p.hasLineOfSight(e)) continue;
                ClassKit.bonusDamage(level, p, e, SPIN_DAMAGE);
                e.addEffect(new MobEffectInstance(ModEffects.BLEEDING, 80, 1), p);
                level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, e.getX(), e.getY() + 1, e.getZ(), 6, 0.3, 0.4, 0.3, 0.1);
            }
            for (int i = 0; i < 12; i++) {
                double a = i * Math.PI / 6;
                level.sendParticles(ParticleTypes.SWEEP_ATTACK, p.getX() + Math.cos(a) * 2.5, p.getY(0.5), p.getZ() + Math.sin(a) * 2.5, 1, 0, 0, 0, 0);
            }
            level.playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1f, 0.6f);
            level.playSound(null, p.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.4f, 1.6f);
            return true;
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            ClassKit.stackBleed(attacker, target, 80, 3);
            ClassKit.surgicalCrit(level, attacker, target, 10f);
            level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, target.getX(), target.getY() + 1, target.getZ(), 8, 0.3, 0.4, 0.3, 0.1);
        }
    }

    // ── Specialist Interne Geneeskunde ultimate: the MRI magnet (tank) ──
    public static class MriMagnet extends MedicalWeapon {
        public MriMagnet(Properties props) {
            super(props, EnumSet.of(Rank.SPECIALIST_RADIOLOGIE), "Radioloog", 30, "Any metal on you? We'll find out.",
                    hit("Slowness I for 1.5s"),
                    rightClick(30, "beam through every enemy in a line (40 blocks), 21 damage, and pulls them to you"),
                    FLUOROSCOPY);
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 0), attacker);
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            if (p.isShiftKeyDown()) return ClassKit.fluoroscopy(level, p);
            for (LivingEntity e : ClassKit.beam(level, p, 40, 21f, ParticleTypes.ELECTRIC_SPARK)) {
                Vec3 pull = p.position().subtract(e.position());
                e.setDeltaMovement(pull.normalize().scale(Math.min(1.4, pull.length() * 0.12)).add(0, 0.25, 0));
                e.needsSync = true;
            }
            return true;
        }
        @Override protected int cooldownTicks(ServerPlayer p, ItemStack stack, boolean sneaking) { return sneaking ? 0 : 30; }
    }

    /** Radioloog: a portable X-ray gun. The beam goes through people, which is exactly what X-rays are for. */
    public static class XrayGun extends MedicalWeapon {
        public XrayGun(Properties props) {
            super(props, EnumSet.of(Rank.SPECIALIST_RADIOLOGIE), "Radioloog", 20, "It goes straight through people. That's the whole idea.",
                    rightClick(20, "beam through every enemy in a line (32 blocks), 9 damage"),
                    FLUOROSCOPY);
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            if (p.isShiftKeyDown()) return ClassKit.fluoroscopy(level, p);
            ClassKit.beam(level, p, 32, 9f, ParticleTypes.END_ROD);
            return true;
        }
        @Override protected int cooldownTicks(ServerPlayer p, ItemStack stack, boolean sneaking) { return sneaking ? 0 : 20; }
    }

    // ════════════════════════════════════════════════════════════════════
    // More tier-5 weapons. Every final class has 1 Rare, 3 Epic and 2 Legendary weapons (the second ones are at the end).
    // ════════════════════════════════════════════════════════════════════

    /** The living enemy the player looks at within range, or null. */
    static LivingEntity lookTarget(ServerPlayer p, double range) {
        Vec3 eye = p.getEyePosition(), dir = p.getViewVector(1f);
        var hit = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(p, eye, eye.add(dir.scale(range)),
                p.getBoundingBox().expandTowards(dir.scale(range)).inflate(1),
                e -> e instanceof LivingEntity le && le.isAlive() && ClassKit.mayHurt(p, le), range * range);
        if (hit == null || !(hit.getEntity() instanceof LivingEntity le)) return null;
        var wall = p.level().clip(new net.minecraft.world.level.ClipContext(eye, le.getEyePosition(),
                net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
        return wall.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? le : null;
    }

    /** Enemies within range in front of the player (a cone of about 90°). */
    static List<LivingEntity> cone(ServerLevel level, ServerPlayer p, double range) {
        Vec3 dir = p.getViewVector(1f);
        return enemiesNear(level, p, range).stream().filter(e -> ClassKit.mayHurt(p, e)
                && e.position().add(0, e.getBbHeight() / 2, 0).subtract(p.getEyePosition()).normalize().dot(dir) > 0.7).toList();
    }

    // ── Chirurg ─────────────────────────────────────────────────────────
    /** Rare. The skin stapler: "we'll close with staples, it's quicker". */
    public static class SkinStapler extends MedicalWeapon {
        public SkinStapler(Properties props) {
            super(props, EnumSet.of(Rank.SPECIALIST_HEELKUNDE), "Chirurg", 40, "We'll close with staples. It's quicker.",
                    hit("Bleeding I for 3s"),
                    precisionCut(4),
                    rightClick(40, "fire 3 staples, 4 damage each"));
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            ClassKit.stackBleed(attacker, target, 60, 1);
            ClassKit.surgicalCrit(level, attacker, target, 4f);
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            for (int i = 0; i < 3; i++) ClassKit.dart(level, p, stack, new ItemStack(net.minecraft.world.item.Items.IRON_NUGGET), 4f, 2.0f);
            level.playSound(null, p.blockPosition(), SoundEvents.CROSSBOW_SHOOT, SoundSource.PLAYERS, 0.8f, 2f);
            return true;
        }
    }

    /** Epic. The diathermy pen: why stop the bleeding when you can set it on fire. */
    public static class CauteryPen extends MedicalWeapon {
        public CauteryPen(Properties props) {
            super(props, EnumSet.of(Rank.SPECIALIST_HEELKUNDE), "Chirurg", 300, "Smells like barbecue. Nobody mentions it.",
                    hit("Fire for 3s"),
                    precisionCut(5),
                    rightClick(300, "+2 ♥ for you, stops your Bleeding and Infection"));
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            nl.hospimc.world.Exams.ignite(attacker, target, 3f);
            ClassKit.surgicalCrit(level, attacker, target, 5f);
            level.sendParticles(ParticleTypes.SMOKE, target.getX(), target.getY() + 1, target.getZ(), 6, 0.2, 0.3, 0.2, 0.02);
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            p.removeEffect(ModEffects.BLEEDING);
            p.removeEffect(ModEffects.INFECTION);
            p.heal(4f);
            level.playSound(null, p.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.8f, 1.6f);
            p.sendOverlayMessage(Component.literal("🔥 Bzzzt. Smells like barbecue. Bleeding stopped.").withStyle(ChatFormatting.RED));
            return true;
        }
    }

    // ── Internist ───────────────────────────────────────────────────────
    /** Rare. The glucometer: every hit is a finger prick. */
    public static class Glucometer extends MedicalWeapon {
        public Glucometer(Properties props) {
            super(props, EnumSet.of(Rank.SPECIALIST_INTERNE), "Internist", 400, "Just a little prick.",
                    hit("+0.5 ♥ for you"),
                    rightClick(400, "eat a sugar cube, +4 ♥ and a bit of food"));
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            ClassKit.drain(level, attacker, target, 1f);
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            p.heal(8f);
            p.getFoodData().eat(3, 0.6f);
            level.playSound(null, p.blockPosition(), SoundEvents.GENERIC_EAT.value(), SoundSource.PLAYERS, 1f, 1.2f);
            p.sendOverlayMessage(Component.literal(String.format("🩸 Glucose: %.1f mmol/L. Better.", 4 + p.getRandom().nextFloat() * 3)).withStyle(ChatFormatting.BLUE));
            return true;
        }
    }

    /** Epic. The gastroscope, used as a whip. "Scopie van boven of van onder?" */
    public static class Endoscope extends MedicalWeapon {
        public Endoscope(Properties props) {
            super(props, EnumSet.of(Rank.SPECIALIST_INTERNE), "Internist", 200, "Scopie van boven of van onder?",
                    hit("+1 ♥ for you"),
                    rightClick(200, "pull the enemy you look at (10 blocks) to you, 5 damage, +2 ♥ for you"));
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            ClassKit.drain(level, attacker, target, 2f);
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            LivingEntity t = lookTarget(p, 10);
            if (t == null) {
                p.sendOverlayMessage(Component.literal("Nothing to scope. Clean mucosa everywhere.").withStyle(ChatFormatting.GRAY));
                return false;
            }
            Vec3 pull = p.position().subtract(t.position());
            t.setDeltaMovement(pull.normalize().scale(Math.min(1.6, pull.length() * 0.18)).add(0, 0.3, 0));
            t.needsSync = true;
            ClassKit.bonusDamage(level, p, t, 5f);
            ClassKit.drain(level, p, t, 4f);
            level.playSound(null, p.blockPosition(), SoundEvents.FISHING_BOBBER_RETRIEVE, SoundSource.PLAYERS, 1f, 0.8f);
            return true;
        }
    }

    /** Epic. Runs someone else's blood through a filter and keeps whatever good stuff was in it. */
    public static class DialysisFilter extends MedicalWeapon {
        private static final List<net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect>> WANTED = List.of(
                MobEffects.STRENGTH, MobEffects.RESISTANCE, MobEffects.REGENERATION, MobEffects.ABSORPTION, MobEffects.SPEED);
        /** Longer buffs are part of who you are (bosses' own Resistance), not something in the blood. */
        private static final int LONGEST = 20 * 60 * 10;

        public DialysisFilter(Properties props) {
            super(props, EnumSet.of(Rank.SPECIALIST_INTERNE), "Internist", 400, "Three times a week, four hours. Bring a book.",
                    hit("+1 ♥ for you"),
                    rightClick(400, "steal one buff from the enemy you look at (6 blocks) for 8s, 5 damage and +2 ♥ for you"));
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            ClassKit.drain(level, attacker, target, 2f);
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            LivingEntity t = lookTarget(p, 6);
            if (t == null) {
                p.sendOverlayMessage(Component.literal("Nobody to dialyse. Come back Monday, Wednesday or Friday.").withStyle(ChatFormatting.GRAY));
                return false;
            }
            MobEffectInstance buff = bestBuff(t);
            if (buff != null) {   // before the damage, so a stolen Resistance no longer softens it
                t.removeEffect(buff.getEffect());
                p.addEffect(new MobEffectInstance(buff.getEffect(), 160, Math.min(1, buff.getAmplifier())), p);
                p.sendOverlayMessage(Component.literal("Filtered out: ").append(buff.getEffect().value().getDisplayName())
                        .append(". Yours now.").withStyle(ChatFormatting.BLUE));
            } else {
                p.sendOverlayMessage(Component.literal("Nothing useful in the filter. Just urea.").withStyle(ChatFormatting.GRAY));
            }
            ClassKit.bonusDamage(level, p, t, 5f);
            ClassKit.drain(level, p, t, 4f);
            level.playSound(null, p.blockPosition(), SoundEvents.BREWING_STAND_BREW, SoundSource.PLAYERS, 1f, 0.8f);
            return true;
        }
        /** The buff worth stealing most, or null. */
        private static MobEffectInstance bestBuff(LivingEntity t) {
            return t.getActiveEffects().stream()
                    .filter(e -> e.getEffect().value().getCategory() == net.minecraft.world.effect.MobEffectCategory.BENEFICIAL
                            && !e.isInfiniteDuration() && e.getDuration() <= LONGEST)
                    .min(java.util.Comparator.comparingInt(e -> {
                        int i = WANTED.indexOf(e.getEffect());
                        return i < 0 ? WANTED.size() : i;
                    })).orElse(null);
        }
    }

    // ── Anesthesist ─────────────────────────────────────────────────────
    /** Rare. The bag-valve mask. Squeeze. */
    public static class AmbuBag extends MedicalWeapon {
        public AmbuBag(Properties props) {
            super(props, EnumSet.of(Rank.SPECIALIST_ANESTHESIE), "Anesthesist", 240, "Squeeze. Release. Stop hitting people with it.",
                    chargedHit("Slowness I for 2s"),
                    rightClick(240, "blow back every enemy in front of you (4 blocks), Weakness I for 3s"));
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            if (ClassKit.heavy(attacker)) target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 0), attacker);
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            for (LivingEntity e : cone(level, p, 4)) {
                Vec3 d = e.position().subtract(p.position()).normalize();
                e.knockback(1.2, -d.x, -d.z, level.damageSources().playerAttack(p), 1f);
                e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0), p);
            }
            level.sendParticles(ParticleTypes.CLOUD, p.getX(), p.getEyeY(), p.getZ(), 20, 0.6, 0.3, 0.6, 0.15);
            level.playSound(null, p.blockPosition(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 0.8f, 1.4f);
            return true;
        }
    }

    /** Epic. A cylinder of nitrous oxide. Everybody's laughing, nobody's fighting. */
    public static class NitrousTank extends MedicalWeapon {
        public NitrousTank(Properties props) {
            super(props, EnumSet.of(Rank.SPECIALIST_ANESTHESIE), "Anesthesist", 400, "Everybody's laughing, nobody's fighting.",
                    chargedHit("Weakness I + Nausea for 3s"),
                    rightClick(400, "Slowness II + Weakness I for 4s to enemies within 5 blocks"));
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            if (!ClassKit.heavy(attacker)) return;
            target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0), attacker);
            target.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 60, 0), attacker);
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            for (LivingEntity e : enemiesNear(level, p, 5)) {
                if (!ClassKit.mayHurt(p, e)) continue;
                ClassKit.sedate(level, p, e, 80, 1, 0);
                if (e instanceof ServerPlayer tp) tp.sendOverlayMessage(Component.literal("😂 Hahaha... why are you laughing? Why is everything so slow?").withStyle(ChatFormatting.DARK_PURPLE));
            }
            level.sendParticles(ParticleTypes.POOF, p.getX(), p.getY() + 1, p.getZ(), 60, 2.5, 0.8, 2.5, 0.02);
            level.playSound(null, p.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 1f, 0.6f);
            return true;
        }
    }

    // ── Radioloog ───────────────────────────────────────────────────────
    /** Rare. The contrast injector: shoots a blob of contrast, and suddenly the target shows up nicely. */
    public static class ContrastInjector extends MedicalWeapon {
        public ContrastInjector(Properties props) {
            super(props, EnumSet.of(Rank.SPECIALIST_RADIOLOGIE), "Radioloog", 15, "You'll feel warm, as if you wet yourself. That's normal.",
                    rightClick(15, "shoot contrast, 8 damage, and the target glows for 5s"),
                    FLUOROSCOPY);
        }
        @Override public void onDartHit(ServerLevel level, ServerPlayer shooter, LivingEntity target) {
            target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0), shooter);
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            if (p.isShiftKeyDown()) return ClassKit.fluoroscopy(level, p);
            ClassKit.dart(level, p, stack, new ItemStack(net.minecraft.world.item.Items.GLOW_INK_SAC), 8f, 2.0f);
            return true;
        }
        @Override protected int cooldownTicks(ServerPlayer p, ItemStack stack, boolean sneaking) { return sneaking ? 0 : 15; }
    }

    /** Epic. The ultrasound probe: a short cone of sound waves ("even koud gelletje"). */
    public static class UltrasoundProbe extends MedicalWeapon {
        public UltrasoundProbe(Properties props) {
            super(props, EnumSet.of(Rank.SPECIALIST_RADIOLOGIE), "Radioloog", 20, "Even koud gelletje.",
                    rightClick(20, "hit every enemy in front of you (7 blocks), 7 damage + Slowness I for 2s"),
                    FLUOROSCOPY);
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            if (p.isShiftKeyDown()) return ClassKit.fluoroscopy(level, p);
            float dmg = nl.hospimc.world.ArmorSets.radioloogSet(p) ? 8f : 7f;
            for (LivingEntity e : cone(level, p, 7)) {
                ClassKit.bonusDamage(level, p, e, dmg);
                e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 0), p);
                level.sendParticles(ParticleTypes.SONIC_BOOM, e.getX(), e.getY() + 1, e.getZ(), 1, 0, 0, 0, 0);
            }
            level.playSound(null, p.blockPosition(), SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.PLAYERS, 0.5f, 2f);
            return true;
        }
        @Override protected int cooldownTicks(ServerPlayer p, ItemStack stack, boolean sneaking) { return sneaking ? 0 : 20; }
    }

    /** Epic. The PACS mouse: scroll, scroll, scroll... click. A long-range sniper beam. */
    public static class PacsMouse extends MedicalWeapon {
        public PacsMouse(Properties props) {
            super(props, EnumSet.of(Rank.SPECIALIST_RADIOLOGIE), "Radioloog", 30, "Scroll, scroll, scroll... click. Clinical correlation advised.",
                    rightClick(30, "beam through every enemy in a line (48 blocks), 12 damage, and they glow for 5s"),
                    FLUOROSCOPY);
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            if (p.isShiftKeyDown()) return ClassKit.fluoroscopy(level, p);
            for (LivingEntity e : ClassKit.beam(level, p, 48, 12f, ParticleTypes.ELECTRIC_SPARK))
                e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0), p);
            level.playSound(null, p.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 1f, 1.8f);
            return true;
        }
        @Override protected int cooldownTicks(ServerPlayer p, ItemStack stack, boolean sneaking) { return sneaking ? 0 : 30; }
    }

    // ── Huisarts ────────────────────────────────────────────────────────
    /** Rare. The rectal thermometer. Nobody wants to be hit by it. Nobody. */
    public static class RectalThermometer extends MedicalWeapon {
        public RectalThermometer(Properties props) {
            super(props, EnumSet.of(Rank.HUISARTS), "Huisarts", 300, "You don't want to know where it's been.",
                    hit("20% chance of Nausea for 3s"),
                    melee(300, "fever check, Fire for 3s to enemies within 4 blocks"),
                    ranged(20, "throw it, 8 damage"),
                    SWITCH_STANCE);
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            if (level.getRandom().nextFloat() < 0.2f) target.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 60, 0), attacker);
        }
        @Override protected boolean hasStances() { return true; }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            if (p.isShiftKeyDown()) { ClassKit.switchStance(p, stack); return true; }
            if (ClassKit.ranged(stack)) {
                ClassKit.dart(level, p, stack, stack, 8f, 1.8f);
                return true;
            }
            for (LivingEntity e : enemiesNear(level, p, 4)) if (ClassKit.mayHurt(p, e)) nl.hospimc.world.Exams.ignite(p, e, 3f);
            level.sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 1, p.getZ(), 30, 2, 0.5, 2, 0.02);
            p.sendOverlayMessage(Component.literal("🌡 39.8°C. Everybody here has a fever. Literally.").withStyle(ChatFormatting.GOLD));
            return true;
        }
        @Override protected int cooldownTicks(ServerPlayer p, ItemStack stack, boolean sneaking) {
            return sneaking ? 0 : ClassKit.ranged(stack) ? 20 : 300;
        }
    }

    /** Epic. The coffee thermos from the house-call bag. "De koffie staat al klaar, dokter." */
    public static class CoffeeThermos extends MedicalWeapon {
        public CoffeeThermos(Properties props) {
            super(props, EnumSet.of(Rank.HUISARTS), "Huisarts", 400, "De koffie staat al klaar, dokter.",
                    melee(400, "+4 ♥ for you, stops Slowness, Weakness and Mining Fatigue"),
                    ranged(20, "throw hot coffee, 8 damage + Fire for 2s"),
                    SWITCH_STANCE);
        }
        @Override public void onDartHit(ServerLevel level, ServerPlayer shooter, LivingEntity target) { nl.hospimc.world.Exams.ignite(shooter, target, 2f); }
        @Override protected boolean hasStances() { return true; }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            if (p.isShiftKeyDown()) { ClassKit.switchStance(p, stack); return true; }
            if (ClassKit.ranged(stack)) {
                ClassKit.dart(level, p, stack, new ItemStack(nl.hospimc.registry.ModItems.COFFEE), 8f, 1.5f);
                return true;
            }
            p.heal(8f);
            p.removeEffect(MobEffects.SLOWNESS);
            p.removeEffect(MobEffects.WEAKNESS);
            p.removeEffect(MobEffects.MINING_FATIGUE);
            level.playSound(null, p.blockPosition(), SoundEvents.GENERIC_DRINK.value(), SoundSource.PLAYERS, 1f, 1f);
            p.sendOverlayMessage(Component.literal("☕ Patient number 14 also offered a koekje.").withStyle(ChatFormatting.GOLD));
            return true;
        }
        @Override protected int cooldownTicks(ServerPlayer p, ItemStack stack, boolean sneaking) {
            return sneaking ? 0 : ClassKit.ranged(stack) ? 20 : 400;
        }
    }

    // ════════════════════════════════════════════════════════════════════
    // The second Legendary of every final class (Eldar, 2026-12-28). Each plays differently from the first one:
    // the numbers stay close, so which one you carry is a matter of taste.
    // ════════════════════════════════════════════════════════════════════

    /** Enemies near a point that an area effect may hit: not through walls, and it leaves villagers, staff, pets and farm animals alone. */
    private static List<LivingEntity> splash(ServerLevel level, ServerPlayer p, LivingEntity center, double radius) {
        return level.getEntitiesOfClass(LivingEntity.class, center.getBoundingBox().inflate(radius),
                e -> e != center && e.isAlive() && e.distanceTo(center) <= radius && ClassKit.hostile(p, e) && ClassKit.mayHurt(p, e)
                        && !(e instanceof Player pl && (pl.isSpectator() || pl.isCreative())) && center.hasLineOfSight(e));
    }

    /** Chirurg: the surgical robot. Fast and with a long arm, where the Amputation Saw is slow and hits everyone around you. */
    public static class DaVinciArm extends MedicalWeapon {
        private static final int COOLDOWN = 200;
        private static final double RANGE = 12;
        private static final int CUTS = 3;
        private static final float CUT_DAMAGE = 4f;
        /** Extra reach in blocks, set as an attribute in ModItems. */
        public static final double REACH = 1;

        public DaVinciArm(Properties props) {
            super(props, EnumSet.of(Rank.SPECIALIST_HEELKUNDE), "Chirurg", COOLDOWN, "Two million euros. Takes out the same appendix, only slower.",
                    "+" + (int) REACH + " block reach",
                    hit("Bleeding for 4s, stacks up to II"),
                    precisionCut(5),
                    rightClick(COOLDOWN, "operate from a distance, " + CUTS + " cuts of " + (int) CUT_DAMAGE + " damage + Bleeding II for 4s to the enemy you look at (" + (int) RANGE + " blocks)"));
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            ClassKit.stackBleed(attacker, target, 80, 2);
            ClassKit.surgicalCrit(level, attacker, target, 5f);
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            LivingEntity t = lookTarget(p, RANGE);
            if (t == null) {
                p.sendOverlayMessage(Component.literal("No patient on the table. The robot is still rebooting anyway.").withStyle(ChatFormatting.GRAY));
                return false;
            }
            for (int i = 0; i < CUTS && t.isAlive(); i++) ClassKit.bonusDamage(level, p, t, CUT_DAMAGE);
            t.addEffect(new MobEffectInstance(ModEffects.BLEEDING, 80, 1), p);
            Vec3 a = p.getEyePosition().add(0, -0.4, 0), b = t.position().add(0, t.getBbHeight() * 0.6, 0);
            for (int i = 1; i <= 12; i++) {
                Vec3 v = a.lerp(b, i / 12.0);
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, v.x, v.y, v.z, 1, 0, 0, 0, 0);
            }
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, b.x, b.y, b.z, CUTS, 0.4, 0.4, 0.4, 0);
            level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, b.x, b.y, b.z, 8, 0.3, 0.4, 0.3, 0.1);
            level.playSound(null, p.blockPosition(), SoundEvents.PISTON_EXTEND, SoundSource.PLAYERS, 0.6f, 1.8f);
            level.playSound(null, t.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1f, 1.5f);
            return true;
        }
    }

    /** Anesthesist: the crash cart. Gets you into the fight, where the Propofol Pump keeps the fight away from you. */
    public static class CrashCart extends MedicalWeapon {
        private static final int COOLDOWN = 240;
        private static final double LENGTH = 6, HALF_WIDTH = 1.5;
        private static final float RAM_DAMAGE = 8f;

        public CrashCart(Properties props) {
            super(props, EnumSet.of(Rank.SPECIALIST_ANESTHESIE), "Anesthesist", COOLDOWN, "One wheel doesn't turn. It's always this one.",
                    chargedHit("Slowness II + Weakness I for 3s"),
                    rightClick(COOLDOWN, "ram " + (int) LENGTH + " blocks forward, " + (int) RAM_DAMAGE + " damage, a shove and Slowness II + Weakness II for 3s to every enemy in the way. Absorption I for you for 8s"));
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            if (ClassKit.heavy(attacker)) ClassKit.sedate(level, attacker, target, 60, 1, 0);
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            Vec3 dir = Vec3.directionFromRotation(0, p.getYRot());
            Vec3 from = p.position();
            for (LivingEntity e : enemiesNear(level, p, LENGTH + HALF_WIDTH)) {
                if (!ClassKit.hostile(p, e) || Math.abs(e.getY() - p.getY()) > 2.5 || !p.hasLineOfSight(e)) continue;
                Vec3 d = e.position().subtract(from);
                double along = d.x * dir.x + d.z * dir.z, side = d.x * -dir.z + d.z * dir.x, reach = HALF_WIDTH + e.getBbWidth() / 2;
                if (along < -0.5 || along > LENGTH + e.getBbWidth() / 2 || Math.abs(side) > reach) continue;
                ClassKit.bonusDamage(level, p, e, RAM_DAMAGE);
                ClassKit.sedate(level, p, e, 60, 1, 1);
                // Out of the way: to the side they are on already, and a bit along
                double s = side < 0 ? -1 : 1;
                e.knockback(0.9, dir.z * s - dir.x * 0.5, -dir.x * s - dir.z * 0.5, level.damageSources().playerAttack(p), RAM_DAMAGE);
                level.sendParticles(ParticleTypes.CRIT, e.getX(), e.getY() + 1, e.getZ(), 10, 0.3, 0.4, 0.3, 0.2);
            }
            p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 160, 0));
            // The player's own client moves the player, so it has to hear about the push (like the vanilla spear's lunge)
            p.setDeltaMovement(dir.x * 1.3, Math.max(0.2, p.getDeltaMovement().y), dir.z * 1.3);
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(p));
            p.applyPostImpulseGraceTime(10);
            level.sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.2, p.getZ(), 20, 0.4, 0.1, 0.4, 0.05);
            level.playSound(null, p.blockPosition(), SoundEvents.MINECART_RIDING, SoundSource.PLAYERS, 0.6f, 1.6f);
            level.playSound(null, p.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.3f, 1.8f);
            p.sendOverlayMessage(Component.literal("🚨 Coming through! Coming through!").withStyle(ChatFormatting.RED));
            return true;
        }
    }

    /** Internist: the fecal transplant. Cures the team and ruins the day of a whole group, where the Transfusion Bag is about your own health. */
    public static class FecalTransplant extends MedicalWeapon {
        private static final int COOLDOWN = 240;
        private static final double RANGE = 14, SPLASH = 4, TEAM = 8;
        private static final float DAMAGE = 12f;

        public FecalTransplant(Properties props) {
            super(props, EnumSet.of(Rank.SPECIALIST_INTERNE), "Internist", COOLDOWN, "The donor wishes to remain anonymous.",
                    hit("+1.5 ♥ for you, 25% chance of Nausea for 3s"),
                    rightClick(COOLDOWN, (int) DAMAGE + " damage + Weakness II + Nausea for 5s to the enemy you look at (" + (int) RANGE + " blocks) and enemies within " + (int) SPLASH
                            + " blocks of it. You and your teammates get +4 ♥ and lose all bad effects, except Burnout"));
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            ClassKit.drain(level, attacker, target, 3f);
            if (level.getRandom().nextFloat() < 0.25f) target.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 60, 0), attacker);
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            LivingEntity t = lookTarget(p, RANGE);
            if (t != null) {
                List<LivingEntity> hit = new java.util.ArrayList<>(splash(level, p, t, SPLASH));
                hit.add(t);
                for (LivingEntity e : hit) {
                    ClassKit.bonusDamage(level, p, e, DAMAGE);
                    e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 1), p);
                    e.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 100, 0), p);
                    if (e instanceof ServerPlayer tp) tp.sendOverlayMessage(Component.literal("💩 You have received a donation.").withStyle(ChatFormatting.GOLD));
                }
                var mess = new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.MUD.defaultBlockState());
                level.sendParticles(mess, t.getX(), t.getY() + 1, t.getZ(), 80, SPLASH / 3, 0.5, SPLASH / 3, 0.1);
                level.playSound(null, t.blockPosition(), SoundEvents.SLIME_ATTACK, SoundSource.PLAYERS, 1.5f, 0.6f);
            }
            for (Player a : alliesNear(level, p, TEAM)) {
                a.heal(8f);
                // Burnout stays: only rest helps against that
                for (MobEffectInstance e : List.copyOf(a.getActiveEffects()))
                    if (e.getEffect().value().getCategory() == net.minecraft.world.effect.MobEffectCategory.HARMFUL && !e.is(ModEffects.BURNOUT)) a.removeEffect(e.getEffect());
                level.sendParticles(ParticleTypes.HEART, a.getX(), a.getY() + 1.8, a.getZ(), 3, 0.3, 0.2, 0.3, 0);
            }
            level.playSound(null, p.blockPosition(), SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 1f, 0.6f);
            p.sendOverlayMessage(Component.literal("💩 Transplanted. Your gut flora has never been better.").withStyle(ChatFormatting.GOLD));
            return true;
        }
    }

    /** Radioloog: the Gamma Knife. Two hundred beams that meet in one spot, where the MRI Magnet hits everyone in a line. */
    public static class GammaKnife extends MedicalWeapon {
        private static final int COOLDOWN = 35;
        private static final double RANGE = 36, SPLASH = 3;
        private static final float DAMAGE = 18f, SPLASH_DAMAGE = 10f;

        public GammaKnife(Properties props) {
            super(props, EnumSet.of(Rank.SPECIALIST_RADIOLOGIE), "Radioloog", COOLDOWN, "Not a knife. Nobody reads the leaflet.",
                    hit("Glowing for 5s"),
                    rightClick(COOLDOWN, "all beams meet on the first enemy in line (" + (int) RANGE + " blocks), " + (int) DAMAGE + " damage, and " + (int) SPLASH_DAMAGE + " to enemies within " + (int) SPLASH + " blocks of it"),
                    FLUOROSCOPY);
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0), attacker);
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            if (p.isShiftKeyDown()) return ClassKit.fluoroscopy(level, p);
            LivingEntity t = lookTarget(p, RANGE);
            level.playSound(null, p.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.6f, 2f);
            if (t == null) {   // a miss costs the recharge too, like the other beams
                Vec3 end = p.getEyePosition().add(p.getViewVector(1f).scale(8));
                rays(level, p.getEyePosition().add(0, -0.2, 0), end, 0);
                return true;
            }
            float extra = nl.hospimc.world.ArmorSets.radioloogSet(p) ? 1f : 0f;
            Vec3 focus = t.position().add(0, t.getBbHeight() * 0.6, 0);
            List<LivingEntity> around = splash(level, p, t, SPLASH);   // before the hit: the target may be gone after it
            ClassKit.bonusDamage(level, p, t, DAMAGE + extra);
            for (LivingEntity e : around) ClassKit.bonusDamage(level, p, e, SPLASH_DAMAGE + extra);
            rays(level, p.getEyePosition().add(0, -0.2, 0), focus, 1.2);
            level.sendParticles(ParticleTypes.END_ROD, focus.x, focus.y, focus.z, 25, 0.2, 0.2, 0.2, 0.15);
            level.playSound(null, t.blockPosition(), SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 0.8f, 1.6f);
            return true;
        }
        /** Four beams that start {@code spread} blocks apart and meet in {@code focus}. */
        private static void rays(ServerLevel level, Vec3 from, Vec3 focus, double spread) {
            Vec3 dir = focus.subtract(from);
            Vec3 side = new Vec3(-dir.z, 0, dir.x).normalize().scale(spread);
            for (Vec3 off : List.of(side, side.scale(-1), new Vec3(0, spread, 0), Vec3.ZERO)) {
                Vec3 start = from.add(off).add(dir.normalize());
                int n = (int) Math.max(2, dir.length() / 1.2);
                for (int i = 0; i < n; i++) {
                    Vec3 v = start.lerp(focus, i / (double) n);
                    level.sendParticles(ParticleTypes.HAPPY_VILLAGER, v.x, v.y, v.z, 1, 0, 0, 0, 0);
                }
            }
        }
        @Override protected int cooldownTicks(ServerPlayer p, ItemStack stack, boolean sneaking) { return sneaking ? 0 : COOLDOWN; }
    }

    /** Huisarts: the computer of the practice, with a blue screen. Keeps a crowd busy, where the Prescription Pen is for one patient at a time. */
    public static class PraktijkPc extends MedicalWeapon {
        private static final int MELEE_COOLDOWN = 300, RANGED_COOLDOWN = 20;
        private static final double RADIUS = 5;
        private static final int DISKS = 3;
        private static final float DISK_DAMAGE = 8f, FAN = 5f;

        public PraktijkPc(Properties props) {
            super(props, EnumSet.of(Rank.HUISARTS), "Huisarts", MELEE_COOLDOWN, "Windows XP. The practice software runs on nothing else.",
                    hit("+0.5 ♥ for you, 25% chance they get a pop-up: Slowness II + Blindness for 2s"),
                    melee(MELEE_COOLDOWN, "\"updating, please wait\", Slowness IV for 3s to enemies within " + (int) RADIUS + " blocks, and mobs forget about you. +4 ♥ for you"),
                    ranged(RANGED_COOLDOWN, "throw a fan of " + DISKS + " floppy disks, " + (int) DISK_DAMAGE + " damage each"),
                    SWITCH_STANCE);
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            attacker.heal(1f);
            if (level.getRandom().nextFloat() >= 0.25f) return;
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1), attacker);
            target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0), attacker);
            if (target instanceof ServerPlayer tp) tp.sendOverlayMessage(Component.literal("💻 A pop-up! You are the 1,000,000th patient. Click here.").withStyle(ChatFormatting.GRAY));
        }
        /** Paper that looks like a floppy disk, so it needs no item of its own and keeps paper's tag for hitting players. */
        private static ItemStack floppy() {
            ItemStack disk = new ItemStack(net.minecraft.world.item.Items.PAPER);
            disk.set(net.minecraft.core.component.DataComponents.ITEM_MODEL, nl.hospimc.HospiMC.id("floppy_disk"));
            return disk;
        }
        @Override protected boolean hasStances() { return true; }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            if (p.isShiftKeyDown()) { ClassKit.switchStance(p, stack); return true; }
            if (ClassKit.ranged(stack)) {
                for (int i = 0; i < DISKS; i++)
                    ClassKit.dart(level, p, stack, floppy(), DISK_DAMAGE, 1.8f, (i - (DISKS - 1) / 2f) * FAN);
                level.playSound(null, p.blockPosition(), SoundEvents.DISPENSER_LAUNCH, SoundSource.PLAYERS, 1f, 1.4f);
                return true;
            }
            for (LivingEntity e : enemiesNear(level, p, RADIUS)) {
                if (!ClassKit.hostile(p, e) || !p.hasLineOfSight(e)) continue;
                e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 3), p);
                if (e instanceof net.minecraft.world.entity.Mob m && m.getTarget() == p) m.setTarget(null);
                if (e instanceof ServerPlayer tp) tp.sendOverlayMessage(Component.literal("💻 Installing update 1 of 214. Do not turn off your doctor.").withStyle(ChatFormatting.DARK_GREEN));
                level.sendParticles(ParticleTypes.NOTE, e.getX(), e.getY() + e.getBbHeight() + 0.3, e.getZ(), 1, 0, 0, 0, 0);
            }
            p.heal(8f);
            level.playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.PLAYERS, 1f, 1.2f);
            p.sendOverlayMessage(Component.literal("💻 Updating, please wait. Nobody goes anywhere.").withStyle(ChatFormatting.GREEN));
            return true;
        }
        @Override protected int cooldownTicks(ServerPlayer p, ItemStack stack, boolean sneaking) {
            return sneaking ? 0 : ClassKit.ranged(stack) ? RANGED_COOLDOWN : MELEE_COOLDOWN;
        }
    }
}
