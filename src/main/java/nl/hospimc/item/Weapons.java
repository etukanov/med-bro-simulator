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
            super(props, fromTier(0), "anyone", "multiple choice, every 4th charged hit: A) double damage, B) Slowness II for 3s, C) +1 ♥ for you, or D) none of the above",
                    "cram session: Speed I for 8s", 600);
        }
        @Override protected float trickDamage(ServerPlayer p, LivingEntity target, float damage) {
            return Tricks.answer(p) == 'A' ? damage : 0;
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            if (!ClassKit.heavy(attacker)) return;
            char answer = Tricks.answer(attacker);
            Tricks.nextQuestion(attacker);
            if (answer == 0) return;
            String text = switch (answer) {
                case 'A' -> "A) Double damage. Correct!";
                case 'B' -> "B) Slowness. Partial credit.";
                case 'C' -> "C) A snack break. +1 ♥";
                default -> "D) None of the above. Obviously.";
            };
            if (answer == 'B') target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1), attacker);
            if (answer == 'C') attacker.heal(2f);
            if (answer != 'D') level.sendParticles(answer == 'C' ? ParticleTypes.HEART : ParticleTypes.CRIT, target.getX(), target.getY() + 1, target.getZ(), 8, 0.3, 0.4, 0.3, 0.1);
            level.playSound(null, target.blockPosition(), answer == 'D' ? SoundEvents.VILLAGER_NO : SoundEvents.VILLAGER_YES, SoundSource.PLAYERS, 0.5f, 1.4f);
            attacker.sendOverlayMessage(Component.literal("✏ " + text).withStyle(answer == 'D' ? ChatFormatting.GRAY : ChatFormatting.YELLOW));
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
            super(props, fromTier(1), "Geneeskunde student or higher",
                    "extra knockback; knee-jerk: a charged hit launches the target 6 blocks up, about 2 damage when it lands (every 3s per target)", null, 0);
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            if (ClassKit.heavy(attacker) && Tricks.launch(level, target)) return;
            Vec3 d = target.position().subtract(attacker.position()).normalize();
            target.knockback(0.6, -d.x, -d.z, level.damageSources().playerAttack(attacker), 1f);
        }
    }

    // ── Stagiair: on the wards ──
    public static class Stethoscope extends MedicalWeapon {
        public Stethoscope(Properties props) {
            super(props, fromTier(2), "Stagiair or higher", "auscultation: your first charged hit on a glowing enemy does +3 damage", "auscultate: players and hostile mobs within 20 blocks glow for 10s", 600);
        }
        @Override protected float trickDamage(ServerPlayer p, LivingEntity target, float damage) {
            return Tricks.unheard(p, target) ? 3f : 0;
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            if (!ClassKit.heavy(attacker) || !Tricks.unheard(attacker, target)) return;
            Tricks.heard(attacker, target);
            level.sendParticles(ParticleTypes.ENCHANTED_HIT, target.getX(), target.getY() + 1, target.getZ(), 14, 0.3, 0.4, 0.3, 0.3);
            level.playSound(null, target.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1f, 1.2f);
            attacker.sendOverlayMessage(Component.literal("🩺 Found the murmur! +3").withStyle(ChatFormatting.AQUA));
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
            super(props, fromTier(3), "Co-assistent or higher", "Poison I for 4s; overdose: the 5th charged hit in a row on the same target makes the poison burst (+3 damage)", "inject yourself (+4 ♥) or a teammate (+6 ♥)", 200);
        }
        private static final int DOSES = 5, WINDOW = 60;

        @Override protected float trickDamage(ServerPlayer p, LivingEntity target, float damage) {
            return Tricks.streak(p, this, target, WINDOW) == DOSES - 1 ? 3f : 0;
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            if (ClassKit.heavy(attacker) && Tricks.addHit(attacker, this, target, WINDOW) == DOSES) {
                Tricks.resetStreak(attacker);
                target.removeEffect(MobEffects.POISON);
                level.sendParticles(ParticleTypes.ITEM_SLIME, target.getX(), target.getY() + 1, target.getZ(), 25, 0.4, 0.5, 0.4, 0.1);
                level.playSound(null, target.blockPosition(), SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 1f, 0.7f);
                attacker.sendOverlayMessage(Component.literal("💉 Overdose! +3 (wrong decimal point)").withStyle(ChatFormatting.GREEN));
                return;
            }
            target.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 0), attacker);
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

    // ── ASO (and both specialists) ───────────────────────────────────────
    public static class SutureNeedle extends MedicalWeapon {
        public SutureNeedle(Properties props) {
            super(props, EnumSet.of(Rank.ASO, Rank.SPECIALIST_INTERNE, Rank.SPECIALIST_HEELKUNDE, Rank.SPECIALIST_ANESTHESIE, Rank.SPECIALIST_RADIOLOGIE),
                    "ASO or Specialist", "Slowness II and Weakness I for 2.5s",
                    "stitch together: ties the enemy you look at (8 blocks) to the nearest other one for 5s: Slowness II for both, and 30% of what your needle does to one also hits the other. Sneak + right-click: stitch yourself, +6 ♥ and Absorption II for 20s", 400);
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, 1), attacker);
            target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 50, 0), attacker);
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            if (!p.isShiftKeyDown()) return Tricks.tie(level, p);
            p.heal(12f);
            p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 400, 1));
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX(), p.getY() + 1, p.getZ(), 15, 0.4, 0.6, 0.4, 0);
            return true;
        }
    }

    // ── Specialist Interne Geneeskunde ───────────────────────────────────
    public static class Defibrillator extends MedicalWeapon {
        public Defibrillator(Properties props) {
            super(props, EnumSet.of(Rank.SPECIALIST_INTERNE), "Internist",
                    "electric spark, life-steal: heals you 2 HP", "shock: 7 damage to enemies within 5 blocks, teammates +6 ♥", 300);
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getY() + 1, target.getZ(), 12, 0.3, 0.5, 0.3, 0.1);
            ClassKit.drain(level, attacker, target, 2f);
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

    /** Internist ultimate: a bag of O-negative. Every hit drains the target; right-click shares it with the team. */
    public static class TransfusionBag extends MedicalWeapon {
        public TransfusionBag(Properties props) {
            super(props, EnumSet.of(Rank.SPECIALIST_INTERNE), "Internist (ultimate)",
                    "life-steal: heals you 3 HP",
                    "transfusion: drain 4 HP from every enemy within 6 blocks into you; you and teammates get Regeneration II + Strength I for 8s", 400);
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            ClassKit.drain(level, attacker, target, 3f);
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            float drained = 0;
            for (LivingEntity e : enemiesNear(level, p, 6)) {
                if (!ClassKit.mayHurt(p, e)) continue;
                ClassKit.bonusDamage(level, p, e, 4f);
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
            super(props, EnumSet.of(Rank.SPECIALIST_ANESTHESIE), "Anesthesist",
                    "heavy knockback; a fully charged hit gives Slowness II + Weakness I for 3s",
                    "code blue: enemies within 8 blocks are taunted (mobs attack you, players glow 6s + Slowness I 3s); you get Resistance I + Absorption I for 6s", 500);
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
            super(props, EnumSet.of(Rank.SPECIALIST_ANESTHESIE), "Anesthesist",
                    "a fully charged hit gives Slowness I + Weakness I and nausea for 3s",
                    "intubate: the enemy you look at (within 4 blocks) can't move or fight back for 2s", 300);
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
            super(props, EnumSet.of(Rank.SPECIALIST_ANESTHESIE), "Anesthesist (ultimate)",
                    "every hit slows; a fully charged hit gives Slowness IV + Weakness II + darkness for 3s",
                    "induction: every enemy within 6 blocks gets Slowness III + Weakness II for 5s, and mobs forget you", 500);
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
            super(props, EnumSet.of(Rank.SPECIALIST_HEELKUNDE), "Chirurg", "stacking bleeding (up to II); precision cuts: +4 damage",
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
            ClassKit.stackBleed(attacker, target, 80, 2);
            ClassKit.surgicalCrit(level, attacker, target, 4f);
            level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, target.getX(), target.getY() + 1, target.getZ(), 6, 0.3, 0.4, 0.3, 0.1);
        }
    }

    // ── HAIO (and Huisarts) ──────────────────────────────────────────────
    public static class BloodPressureCuff extends MedicalWeapon {
        public BloodPressureCuff(Properties props) {
            super(props, EnumSet.of(Rank.HAIO, Rank.HUISARTS), "HAIO or Huisarts",
                    "Slowness III for 2s; inflate: the 4th charged hit in a row on the same target squeezes (+2.5 damage, stuck for 1s)", "check your blood pressure: cures poison, bleeding and slowness", 300);
        }
        private static final int PUMPS = 4, WINDOW = 60;

        @Override protected float trickDamage(ServerPlayer p, LivingEntity target, float damage) {
            return Tricks.streak(p, this, target, WINDOW) == PUMPS - 1 ? 2.5f : 0;
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            int pump = ClassKit.heavy(attacker) ? Tricks.addHit(attacker, this, target, WINDOW) : 1;
            if (pump < PUMPS) {
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 2), attacker);
                level.playSound(null, target.blockPosition(), SoundEvents.PUFFER_FISH_BLOW_UP, SoundSource.PLAYERS, 0.5f, 0.8f + pump * 0.2f);
                return;
            }
            Tricks.resetStreak(attacker);
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 20, 5), attacker);
            level.sendParticles(ParticleTypes.CLOUD, target.getX(), target.getY() + 1, target.getZ(), 14, 0.3, 0.4, 0.3, 0.08);
            level.playSound(null, target.blockPosition(), SoundEvents.PUFFER_FISH_BLOW_OUT, SoundSource.PLAYERS, 1f, 0.7f);
            attacker.sendOverlayMessage(Component.literal("🩸 220/130! \"Just relax your arm.\"").withStyle(ChatFormatting.RED));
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
            super(props, EnumSet.of(Rank.HUISARTS), "Huisarts", "Sneak + right-click: switch melee / ranged stance",
                    "melee stance: house call, 6s Speed III and invisibility. Ranged stance: throw a pill (5 damage)", 400);
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            if (p.isShiftKeyDown()) { ClassKit.switchStance(p, stack); return true; }
            if (ClassKit.ranged(stack)) {
                ClassKit.dart(level, p, stack, new ItemStack(nl.hospimc.registry.ModItems.PILL_STRIP), 5f, 1.6f);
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

    // ── ANIOS ────────────────────────────────────────────────────────────
    public static class Pager extends MedicalWeapon {
        private static final int WINDOW = 100;

        public Pager(Properties props) {
            super(props, EnumSet.of(Rank.ANIOS), "ANIOS", "conference call: every 4th charged hit it rings, and every other enemy within 4 blocks has to pick up (1 damage, Slowness II for 1.5s)",
                    "night shift: Speed II and Haste II for 15s, and it rings every 2nd charged hit; then 10s of burnout", 1200);
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            if (!ClassKit.heavy(attacker) || Tricks.addHit(attacker, this, null, WINDOW) < (Tricks.onNightShift(attacker) ? 2 : 4)) return;
            Tricks.resetStreak(attacker);
            level.playSound(null, target.blockPosition(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 1f, 1.8f);
            level.sendParticles(ParticleTypes.NOTE, target.getX(), target.getY() + target.getBbHeight() + 0.3, target.getZ(), 5, 0.4, 0.2, 0.4, 0.5);
            for (LivingEntity e : enemiesNear(level, attacker, 8)) {
                if (e == target || e.distanceToSqr(target) > 16 || !Tricks.hostile(attacker, e)) continue;
                ClassKit.bonusDamage(level, attacker, e, 1f);
                e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 1), attacker);
                level.sendParticles(ParticleTypes.NOTE, e.getX(), e.getY() + e.getBbHeight() + 0.3, e.getZ(), 3, 0.3, 0.2, 0.3, 0.5);
            }
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            p.addEffect(new MobEffectInstance(MobEffects.SPEED, 300, 1));
            p.addEffect(new MobEffectInstance(MobEffects.HASTE, 300, 1));
            Tricks.startNightShift(p, 300);
            Burnout.schedule(p, 300);
            level.playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 1f, 2f);
            p.sendOverlayMessage(Component.literal("📞 DECT rings — night shift! (Belgian hospitals don't do pagers.)").withStyle(ChatFormatting.LIGHT_PURPLE));
            return true;
        }
    }

    // ── Geneeskunde student: the cheap early-game stick ──
    public static class TongueDepressor extends MedicalWeapon {
        private static final int WINDOW = 30;

        public TongueDepressor(Properties props) {
            super(props, fromTier(1), "Geneeskunde student or higher", "say aah: each charged hit in a row on the same target does +0.5 damage (up to +1)",
                    "gag reflex: the enemy you look at (4 blocks) drops its attack and its melee hits do nothing for 1.5s (players: Weakness I for 1.5s)", 240);
        }
        @Override protected float trickDamage(ServerPlayer p, LivingEntity target, float damage) {
            return Math.min(2, Tricks.streak(p, this, target, WINDOW)) * 0.5f;
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            if (!ClassKit.heavy(attacker)) return;
            int jabs = Tricks.addHit(attacker, this, target, WINDOW);
            if (jabs == 3) attacker.sendOverlayMessage(Component.literal("👅 \"Aaaaaaah\"").withStyle(ChatFormatting.YELLOW));
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            LivingEntity t = lookTarget(p, 4);
            if (t == null) {
                p.sendOverlayMessage(Component.literal("Nobody to say \"aah\" in front of you.").withStyle(ChatFormatting.GRAY));
                return false;
            }
            t.stopUsingItem();
            if (t instanceof net.minecraft.world.entity.Mob m) m.setTarget(null);
            if (t instanceof net.minecraft.world.entity.monster.Creeper c) c.setSwellDir(-1);
            t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 30, t instanceof Player ? 0 : 4), p);
            level.sendParticles(ParticleTypes.SNEEZE, t.getX(), t.getEyeY(), t.getZ(), 12, 0.2, 0.1, 0.2, 0.05);
            level.playSound(null, t.blockPosition(), SoundEvents.LLAMA_SPIT, SoundSource.PLAYERS, 1f, 0.7f);
            p.sendOverlayMessage(Component.literal("👅 Gag reflex: present.").withStyle(ChatFormatting.GREEN));
            if (t instanceof ServerPlayer tp) tp.sendOverlayMessage(Component.literal("👅 *gag* That went a bit too far back.").withStyle(ChatFormatting.DARK_PURPLE));
            return true;
        }
    }

    // ── Specialist Heelkunde: heavy, slow, breaks shields ──
    public static class BoneSaw extends MedicalWeapon {
        public BoneSaw(Properties props) {
            super(props, EnumSet.of(Rank.SPECIALIST_HEELKUNDE), "Chirurg", "huge damage, disables shields for 5s, stacking bleeding (up to II); precision cuts: +6 damage", null, 0);
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            ClassKit.stackBleed(attacker, target, 60, 2);
            ClassKit.surgicalCrit(level, attacker, target, 6f);
            level.playSound(null, target.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.4f, 1.8f);
        }
    }

    // ── Huisarts: throw prescriptions ──
    public static class PrescriptionPad extends MedicalWeapon {
        public static final String TAG = "hospimc_rx";

        public PrescriptionPad(Properties props) {
            super(props, EnumSet.of(Rank.HUISARTS), "Huisarts", null,
                    "throw a prescription: enemies take 2 damage and get weakness + slowness II (8s, players 3s), teammates a little speed", 30);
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
            } else if (ClassKit.mayHurt(doctor, target)) {
                ClassKit.bonusDamage(level, doctor, target, 2f);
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
            super(props, EnumSet.of(Rank.HUISARTS), "Huisarts (ultimate)",
                    "+3 damage from behind; lifesteal: heals you 1 HP per hit (2 HP from behind). Sneak + right-click: switch melee / ranged stance",
                    "melee stance: sign a sick note, +4 ♥ and Speed I for 5s. Ranged stance: throw the pen like a dart (8 damage + 1 HP lifesteal, 0.75s)", 300);
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            Vec3 look = target.getViewVector(1f);
            Vec3 toAttacker = attacker.position().subtract(target.position()).normalize();
            boolean behind = look.x * toAttacker.x + look.z * toAttacker.z < -0.3;
            if (behind) {
                ClassKit.bonusDamage(level, attacker, target, 3f);
                level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + 1, target.getZ(), 10, 0.3, 0.4, 0.3, 0.2);
            }
            attacker.heal(behind ? 2f : 1f);
            level.sendParticles(ParticleTypes.HEART, attacker.getX(), attacker.getY() + 1.8, attacker.getZ(), 1, 0.2, 0.1, 0.2, 0);
        }
        @Override public void onDartHit(ServerLevel level, ServerPlayer shooter, LivingEntity target) { shooter.heal(1f); }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            if (p.isShiftKeyDown()) { ClassKit.switchStance(p, stack); return true; }
            if (ClassKit.ranged(stack)) {
                ClassKit.dart(level, p, stack, stack, 8f, 2.2f);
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

    public static class AmputationSaw extends MedicalWeapon {
        public AmputationSaw(Properties props) {
            super(props, EnumSet.of(Rank.SPECIALIST_HEELKUNDE), "Chirurg (ultimate)",
                    "massive damage, disables shields for 5s, stacking bleeding (up to III); precision cuts: +8 damage", null, 0);
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            ClassKit.stackBleed(attacker, target, 80, 3);
            ClassKit.surgicalCrit(level, attacker, target, 8f);
            level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, target.getX(), target.getY() + 1, target.getZ(), 8, 0.3, 0.4, 0.3, 0.1);
        }
    }

    // ── Specialist Interne Geneeskunde ultimate: the MRI magnet (tank) ──
    public static class MriMagnet extends MedicalWeapon {
        public MriMagnet(Properties props) {
            super(props, EnumSet.of(Rank.SPECIALIST_RADIOLOGIE), "Radioloog (ultimate)", "heavy hits, slowness. Sneak + right-click: fluoroscopy (enemies within 40 blocks glow through walls for 10s, 30s)",
                    "gradient pulse: a beam that pierces every enemy in a line (15 damage) and yanks them towards you", 30);
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 0), attacker);
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            if (p.isShiftKeyDown()) return ClassKit.fluoroscopy(level, p);
            for (LivingEntity e : ClassKit.beam(level, p, 40, 15f, ParticleTypes.ELECTRIC_SPARK)) {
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
            super(props, EnumSet.of(Rank.SPECIALIST_RADIOLOGIE), "Radioloog", "Sneak + right-click: fluoroscopy (enemies within 40 blocks glow through walls for 10s, 30s)",
                    "X-ray beam: pierces every enemy in a line within 32 blocks, 7 damage each", 20);
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            if (p.isShiftKeyDown()) return ClassKit.fluoroscopy(level, p);
            ClassKit.beam(level, p, 32, 7f, ParticleTypes.END_ROD);
            return true;
        }
        @Override protected int cooldownTicks(ServerPlayer p, ItemStack stack, boolean sneaking) { return sneaking ? 0 : 20; }
    }

    // ════════════════════════════════════════════════════════════════════
    // More tier-5 weapons. Every final class now has 1 Rare, 3 Epic and 1 Legendary weapon.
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
            super(props, EnumSet.of(Rank.SPECIALIST_HEELKUNDE), "Chirurg", "bleeding I; precision cuts: +3 damage",
                    "staple burst: fire 3 staples (2 damage each)", 40);
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            ClassKit.stackBleed(attacker, target, 60, 1);
            ClassKit.surgicalCrit(level, attacker, target, 3f);
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            for (int i = 0; i < 3; i++) ClassKit.dart(level, p, stack, new ItemStack(net.minecraft.world.item.Items.IRON_NUGGET), 2f, 2.0f);
            level.playSound(null, p.blockPosition(), SoundEvents.CROSSBOW_SHOOT, SoundSource.PLAYERS, 0.8f, 2f);
            return true;
        }
    }

    /** Epic. The diathermy pen: why stop the bleeding when you can set it on fire. */
    public static class CauteryPen extends MedicalWeapon {
        public CauteryPen(Properties props) {
            super(props, EnumSet.of(Rank.SPECIALIST_HEELKUNDE), "Chirurg", "sets the target on fire for 3s; precision cuts: +4 damage",
                    "cauterise yourself: stops your bleeding and infection, +2 ♥", 300);
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            target.igniteForSeconds(3f);
            ClassKit.surgicalCrit(level, attacker, target, 4f);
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
            super(props, EnumSet.of(Rank.SPECIALIST_INTERNE), "Internist", "finger prick, life-steal: heals you 1 HP",
                    "hypo! eat a sugar cube: +4 ♥ and a bit of food", 400);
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
            super(props, EnumSet.of(Rank.SPECIALIST_INTERNE), "Internist", "life-steal: heals you 2 HP",
                    "scope: pull the enemy you look at (10 blocks) to you, 4 damage and you drain 4 HP", 200);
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
            ClassKit.bonusDamage(level, p, t, 4f);
            ClassKit.drain(level, p, t, 4f);
            level.playSound(null, p.blockPosition(), SoundEvents.FISHING_BOBBER_RETRIEVE, SoundSource.PLAYERS, 1f, 0.8f);
            return true;
        }
    }

    // ── Anesthesist ─────────────────────────────────────────────────────
    /** Rare. The bag-valve mask. Squeeze. */
    public static class AmbuBag extends MedicalWeapon {
        public AmbuBag(Properties props) {
            super(props, EnumSet.of(Rank.SPECIALIST_ANESTHESIE), "Anesthesist", "a fully charged hit gives Slowness I for 2s",
                    "bag them: blows back every enemy in front of you (4 blocks) and weakens them for 3s", 240);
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
            super(props, EnumSet.of(Rank.SPECIALIST_ANESTHESIE), "Anesthesist", "a fully charged hit gives Weakness I + nausea for 3s",
                    "laughing gas: every enemy within 5 blocks gets Slowness II + Weakness I for 4s", 400);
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
            super(props, EnumSet.of(Rank.SPECIALIST_RADIOLOGIE), "Radioloog", "Sneak + right-click: fluoroscopy (enemies within 40 blocks glow through walls for 10s, 30s)",
                    "shoot contrast: 5 damage and the target glows for 5s (0.75s)", 15);
        }
        @Override public void onDartHit(ServerLevel level, ServerPlayer shooter, LivingEntity target) {
            target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0), shooter);
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            if (p.isShiftKeyDown()) return ClassKit.fluoroscopy(level, p);
            ClassKit.dart(level, p, stack, new ItemStack(net.minecraft.world.item.Items.GLOW_INK_SAC), 5f, 2.0f);
            return true;
        }
        @Override protected int cooldownTicks(ServerPlayer p, ItemStack stack, boolean sneaking) { return sneaking ? 0 : 15; }
    }

    /** Epic. The ultrasound probe: a short cone of sound waves ("even koud gelletje"). */
    public static class UltrasoundProbe extends MedicalWeapon {
        public UltrasoundProbe(Properties props) {
            super(props, EnumSet.of(Rank.SPECIALIST_RADIOLOGIE), "Radioloog", "Sneak + right-click: fluoroscopy (enemies within 40 blocks glow through walls for 10s, 30s)",
                    "ultrasound wave: every enemy in front of you within 7 blocks takes 5 damage and slows for 2s (1s)", 20);
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            if (p.isShiftKeyDown()) return ClassKit.fluoroscopy(level, p);
            float dmg = nl.hospimc.world.ArmorSets.radioloogSet(p) ? 6f : 5f;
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
            super(props, EnumSet.of(Rank.SPECIALIST_RADIOLOGIE), "Radioloog", "Sneak + right-click: fluoroscopy (enemies within 40 blocks glow through walls for 10s, 30s)",
                    "double-click: a 48-block beam that pierces every enemy in a line, 9 damage each, and marks them (glow 5s) (1.5s)", 30);
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            if (p.isShiftKeyDown()) return ClassKit.fluoroscopy(level, p);
            for (LivingEntity e : ClassKit.beam(level, p, 48, 9f, ParticleTypes.ELECTRIC_SPARK))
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
            super(props, EnumSet.of(Rank.HUISARTS), "Huisarts", "20% chance of nausea for 3s (you know where it's been). Sneak + right-click: switch melee / ranged stance",
                    "melee stance: fever check, enemies within 4 blocks catch fire for 3s (15s). Ranged stance: throw it (4 damage, 1s)", 300);
        }
        @Override protected void onHit(ServerLevel level, ServerPlayer attacker, LivingEntity target) {
            if (level.getRandom().nextFloat() < 0.2f) target.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 60, 0), attacker);
        }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            if (p.isShiftKeyDown()) { ClassKit.switchStance(p, stack); return true; }
            if (ClassKit.ranged(stack)) {
                ClassKit.dart(level, p, stack, stack, 4f, 1.8f);
                return true;
            }
            for (LivingEntity e : enemiesNear(level, p, 4)) if (ClassKit.mayHurt(p, e)) e.igniteForSeconds(3f);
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
            super(props, EnumSet.of(Rank.HUISARTS), "Huisarts", "Sneak + right-click: switch melee / ranged stance",
                    "melee stance: drink up, +4 ♥ and shake off slowness, weakness and mining fatigue (20s). Ranged stance: throw hot coffee (5 damage + 2s fire, 1s)", 400);
        }
        @Override public void onDartHit(ServerLevel level, ServerPlayer shooter, LivingEntity target) { target.igniteForSeconds(2f); }
        @Override protected boolean ability(ServerLevel level, ServerPlayer p, ItemStack stack) {
            if (p.isShiftKeyDown()) { ClassKit.switchStance(p, stack); return true; }
            if (ClassKit.ranged(stack)) {
                ClassKit.dart(level, p, stack, new ItemStack(nl.hospimc.registry.ModItems.COFFEE), 5f, 1.5f);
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
}
