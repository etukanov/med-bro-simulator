package nl.hospimc.world;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import nl.hospimc.helper.HelperEntity;
import nl.hospimc.registry.ModItems;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The signature attacks of the call bosses, on top of what their mob does by itself. Each boss with a {@link BossLook} has one.
 * It always warns first: a pose, a line of text and particles where it will land, long enough to walk out of it. The boss
 * stands still while it is busy, so whoever dodges gets a few free hits.
 *
 * <p>Damage is a multiple of the boss's normal hit, so it follows the triage colour. Armor and a raised vanilla shield help.
 * Hired helpers can't read a warning and take half.
 */
public final class BossMoves {
    /** The first attack comes this long after the boss appears. */
    private static final int FIRST = 80;
    /** Only players this close hear the warning. */
    private static final double WARN_RANGE = 32;
    private static final float HELPER_DAMAGE = 0.5f;
    private static final String PROP_TAG = "hospimc_bossprop";

    private static final int RED = 0xE02020, ORANGE = 0xFF8A1E, GREEN = 0x35C05A, YELLOW = 0xF2D23A, CYAN = 0x7FF0FF;

    private static final Map<UUID, Fight> FIGHTS = new HashMap<>();
    /** Props that belong to a running attack; any other one is left over from a crash. */
    private static final Set<UUID> PROPS = new HashSet<>();
    private static final List<Entity> STRAY_PROPS = new ArrayList<>();

    private BossMoves() {}

    private static final class Fight {
        final Mob boss;
        final BossLook look;
        long next;
        Move move;

        Fight(Mob boss, BossLook look, long next) {
            this.boss = boss;
            this.look = look;
            this.next = next;
        }
    }

    public static void init() {
        BossLook.init();
        ServerEntityEvents.ENTITY_LOAD.register((e, level) -> {
            if (e instanceof Display && e.entityTags().contains(PROP_TAG) && !PROPS.contains(e.getUUID())) STRAY_PROPS.add(e);
            // A boss whose chunk was unloaded for a while: it lost its look, which isn't saved, and maybe its freedom to move.
            if (e instanceof Mob m && m.entityTags().contains(Calls.BOSS_TAG) && m.getCustomName() != null) start(m, m.getCustomName().getString().replace("☠ ", ""));
        });
    }

    /** Gives a boss its look and its attack. Does nothing for a boss that has none. */
    static void start(Mob boss, String bossName) {
        BossLook look = BossLook.named(bossName);
        if (look == null) return;
        look.applyTo(boss);
        boss.setNoAi(false);
        Fight old = FIGHTS.put(boss.getUUID(), new Fight(boss, look, boss.level().getGameTime() + FIRST));
        if (old != null && old.move != null) old.move.cleanUp();
    }

    /** True while the boss is busy with its attack. */
    static boolean isBusy(Mob boss) {
        Fight f = FIGHTS.get(boss.getUUID());
        return f != null && f.move != null;
    }

    public static void clear() {
        FIGHTS.clear();
        PROPS.clear();
        STRAY_PROPS.clear();
    }

    /** Every tick. */
    public static void tick(MinecraftServer server) {
        STRAY_PROPS.forEach(Entity::discard);
        STRAY_PROPS.clear();
        if (FIGHTS.isEmpty()) return;
        for (Fight f : List.copyOf(FIGHTS.values())) {
            if (f.boss.isRemoved() || !f.boss.isAlive() || !(f.boss.level() instanceof ServerLevel level)) {
                if (f.move != null) f.move.cleanUp();
                FIGHTS.remove(f.boss.getUUID(), f);
                continue;
            }
            if (!level.isPositionEntityTicking(f.boss.blockPosition())) continue;   // nobody near: it waits
            if (f.move == null) {
                if (level.getGameTime() < f.next || !f.boss.onGround() && !f.boss.isInWater() || f.boss.isPassenger()) continue;
                Move m = move(f.look, level, f.boss);
                LivingEntity target = f.boss.getTarget();
                if (target == null || !canBeHit(target) || f.boss.distanceTo(target) > m.range || !f.boss.hasLineOfSight(target)) continue;
                m.target = target;
                if (!m.begin()) {
                    f.next = level.getGameTime() + 20;
                    continue;
                }
                f.move = m;
                if (m.rooted) f.boss.setNoAi(true);
            } else if (f.move.tick(f.move.t++)) {
                f.move.cleanUp();
                f.next = level.getGameTime() + f.move.pause;
                f.move = null;
            }
        }
    }

    private static Move move(BossLook look, ServerLevel level, Mob boss) {
        return switch (look) {
            case HYPOCHONDRIAC -> new Sneeze(level, boss);
            case DRUNK_STUDENT -> new Stagger(level, boss);
            case CHIEF_RESIDENT -> new WardRound(level, boss);
            case ANGRY_MOTHER -> new Handbag(level, boss);
            case HEAD_NURSE_GODELIEVE -> new IvPoles(level, boss);
            case BIG_PHARMA_REP -> new FreePens(level, boss);
            case MEDICAL_DIRECTOR -> new BudgetCuts(level, boss);
            case PROFESSOR_BOULPAEP -> new Chapter37(level, boss);
            case PROFESSOR_BORON -> new PopQuiz(level, boss);
            case MAGERE_HEIN -> new DeathCertificate(level, boss);
        };
    }

    // ───────────────────────────── what they share ─────────────────────────────

    private static boolean canBeHit(Entity e) {
        return e.isAlive() && (e instanceof ServerPlayer p ? !p.isCreative() && !p.isSpectator() : e instanceof HelperEntity);
    }

    /** One attack, from warning to end. */
    private abstract static class Move {
        final ServerLevel level;
        final Mob boss;
        /** The target must be this close to start, and in sight. */
        final double range;
        /** Ticks until the next one. */
        final int pause;
        boolean rooted = true;
        LivingEntity target;
        int t;
        private final List<Entity> props = new ArrayList<>();
        private final Set<UUID> hitOnce = new HashSet<>();

        Move(ServerLevel level, Mob boss, double range, int pauseSeconds) {
            this.level = level;
            this.boss = boss;
            this.range = range;
            this.pause = pauseSeconds * 20;
        }

        /** Aims and warns. False: this is not a good moment, and then it must not have done anything yet. */
        abstract boolean begin();

        /** t counts from 0. True: done. */
        abstract boolean tick(int t);

        void cleanUp() {
            for (Entity p : props) {
                PROPS.remove(p.getUUID());
                p.discard();
            }
            props.clear();
            if (!boss.isRemoved()) {
                boss.setNoAi(false);
                pose(BossLook.Cast.NONE);
            }
        }

        void pose(BossLook.Cast cast) { BossLook.setCast(boss, cast); }

        void warn(String line) {
            Component text = Component.literal("⚠ " + line).withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD);
            for (ServerPlayer p : level.players()) if (p.distanceToSqr(boss) < WARN_RANGE * WARN_RANGE) p.sendOverlayMessage(text);
        }

        void sound(Vec3 at, SoundEvent s, float volume, float pitch) { level.playSound(null, at.x, at.y, at.z, s, SoundSource.HOSTILE, volume, pitch); }

        void face(double yaw) {
            boss.setYRot((float) yaw);
            boss.setYBodyRot((float) yaw);
            boss.setYHeadRot((float) yaw);
        }

        /** Turns to a point and returns the horizontal direction to it. */
        Vec3 aim(Vec3 at) {
            Vec3 d = new Vec3(at.x - boss.getX(), 0, at.z - boss.getZ());
            d = d.lengthSqr() < 0.01 ? Vec3.directionFromRotation(0, boss.getYRot()) : d.normalize();
            face(yaw(d));
            return d;
        }

        /** Hits for a multiple of the boss's normal damage. False if a shield or a dodge stopped it. */
        boolean hit(LivingEntity v, double times) {
            double damage = boss.getAttributeValue(Attributes.ATTACK_DAMAGE) * times * (v instanceof HelperEntity ? HELPER_DAMAGE : 1);
            return v.hurtServer(level, level.damageSources().mobAttack(boss), (float) damage);
        }

        /** Like hit, but at most once per attack for everyone. */
        boolean hitOnce(LivingEntity v, double times) { return hitOnce.add(v.getUUID()) && hit(v, times); }

        void effect(LivingEntity v, Holder<MobEffect> effect, int seconds, int amplifier) {
            v.addEffect(new MobEffectInstance(effect, seconds * 20, amplifier), boss);
        }

        void shove(LivingEntity v, Vec3 direction, double push, double up) {
            Vec3 d = new Vec3(direction.x, 0, direction.z);
            if (d.lengthSqr() > 1e-4) d = d.normalize().scale(push);
            v.setDeltaMovement(d.x, up, d.z);
            v.syncVelocity = true;
        }

        /** Everyone the attack can hit within a flat distance of a point, on about the same height. */
        List<LivingEntity> near(Vec3 center, double radius) {
            return level.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(radius + 1, 3, radius + 1),
                    e -> canBeHit(e) && flat(e.position().subtract(center)) <= radius);
        }

        // particles: always sent far, or a player with few particles wouldn't see where it lands

        void particle(ParticleOptions p, double x, double y, double z, int n, double spread, double speed) {
            level.sendParticles(p, true, true, x, y, z, n, spread, spread / 2, spread, speed);
        }

        void dust(int color, double x, double y, double z) { particle(new DustParticleOptions(color, 1.4f), x, y, z, 1, 0, 0); }

        void ring(Vec3 c, double radius, int color) {
            int n = (int) Math.max(12, radius * 9);
            for (int i = 0; i < n; i++) {
                double a = i * Math.PI * 2 / n, x = c.x + Math.cos(a) * radius, z = c.z + Math.sin(a) * radius;
                dust(color, x, floor(x, c.y, z) + 0.15, z);
            }
        }

        void line(Vec3 from, Vec3 dir, double length, int color) {
            for (double d = 1; d < length; d += 0.5) {
                double x = from.x + dir.x * d, z = from.z + dir.z * d;
                dust(color, x, floor(x, from.y, z) + 0.15, z);
            }
        }

        /** The height of the floor at x, z, close to y. */
        double floor(double x, double y, double z) {
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
            for (int dy = 2; dy >= -4; dy--) {
                p.set(Mth.floor(x), Mth.floor(y) + dy, Mth.floor(z));
                var shape = level.getBlockState(p).getCollisionShape(level, p);
                if (!shape.isEmpty()) return p.getY() + shape.max(net.minecraft.core.Direction.Axis.Y);
            }
            return y;
        }

        Vec3 onFloor(Vec3 v) { return new Vec3(v.x, floor(v.x, v.y, v.z), v.z); }

        // props: vanilla display entities, moved by the attack and gone when it ends

        /** An item in the air. pitch: how far it is tipped over; its yaw follows the entity. */
        Entity itemProp(Item item, Vec3 at, float scale, float pitch) {
            CompoundTag tag = new CompoundTag();
            var ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
            tag.store("item", ItemStack.CODEC, ops, new ItemStack(item));
            tag.store("transformation", com.mojang.math.Transformation.EXTENDED_CODEC, new com.mojang.math.Transformation(new Vector3f(),
                    new Quaternionf().rotationX(pitch * Mth.DEG_TO_RAD), new Vector3f(scale), new Quaternionf()));
            return prop(EntityTypes.ITEM_DISPLAY, tag, at);
        }

        Entity textProp(Component text, Vec3 at, float scale) {
            CompoundTag tag = new CompoundTag();
            var ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
            tag.store("text", ComponentSerialization.CODEC, ops, text);
            tag.putString("billboard", "center");
            tag.store("transformation", com.mojang.math.Transformation.EXTENDED_CODEC, new com.mojang.math.Transformation(new Vector3f(),
                    new Quaternionf(), new Vector3f(scale), new Quaternionf()));
            return prop(EntityTypes.TEXT_DISPLAY, tag, at);
        }

        private Entity prop(EntityType<? extends Display> type, CompoundTag tag, Vec3 at) {
            Display d = type.create(level, EntitySpawnReason.EVENT);
            tag.putInt("teleport_duration", 2);
            tag.putFloat("view_range", 2f);
            d.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
            d.snapTo(at.x, at.y, at.z, 0, 0);
            d.addTag(PROP_TAG);
            PROPS.add(d.getUUID());
            props.add(d);
            level.addFreshEntity(d);
            return d;
        }

        void drop(Entity prop) {
            PROPS.remove(prop.getUUID());
            props.remove(prop);
            prop.discard();
        }
    }

    private static double flat(Vec3 v) { return Math.sqrt(v.x * v.x + v.z * v.z); }

    private static double yaw(Vec3 dir) { return Math.toDegrees(Math.atan2(-dir.x, dir.z)); }

    private static Vec3 turn(Vec3 dir, double degrees) { return dir.yRot((float) Math.toRadians(degrees)); }

    /** Something thrown in a straight line at chest height; it stops at walls. */
    private static final class Missile {
        final Entity prop;
        final Vec3 dir;
        Vec3 pos;
        double left;

        Missile(Entity prop, Vec3 pos, Vec3 dir, double range) {
            this.prop = prop;
            this.pos = pos;
            this.dir = dir;
            this.left = range;
            prop.setYRot((float) yaw(dir));
        }

        /** Moves on. Returns who it hit, or null; gone() tells whether it is still flying. */
        LivingEntity fly(Move m, double speed, double width) {
            Vec3 to = pos.add(dir.scale(speed));
            var wall = m.level.clip(new ClipContext(pos, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, m.boss));
            if (wall.getType() != HitResult.Type.MISS) {
                to = wall.getLocation();
                left = 0;
            }
            Vec3 from = pos;
            Vec3 end = to;
            LivingEntity hit = m.level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(width + 0.5, 1, width + 0.5),
                    e -> canBeHit(e) && e.getBoundingBox().inflate(width - 0.3, 0.3, width - 0.3).clip(from, end).isPresent()
                            || canBeHit(e) && e.getBoundingBox().inflate(width - 0.3, 0.3, width - 0.3).contains(from)).stream().findFirst().orElse(null);
            pos = to;
            left -= speed;
            if (hit != null) left = 0;
            prop.setPos(pos.x, pos.y, pos.z);
            return hit;
        }

        boolean gone() { return left <= 0; }
    }

    // ───────────────────────────── Groen ─────────────────────────────

    /** The Hypochondriac sneezes in a cone. You catch a random symptom, which was definitely what they had. */
    private static final class Sneeze extends Move {
        static final double REACH = 6, HALF_ANGLE = 32;
        private static final List<Map.Entry<String, Holder<MobEffect>>> SYMPTOMS = List.of(
                Map.entry("heavy legs (it's thrombosis)", MobEffects.SLOWNESS), Map.entry("a weak grip (it's ALS)", MobEffects.WEAKNESS),
                Map.entry("the munchies (it's a tapeworm)", MobEffects.HUNGER), Map.entry("stiff fingers (it's rheumatism)", MobEffects.MINING_FATIGUE));
        Vec3 dir;

        Sneeze(ServerLevel l, Mob b) { super(l, b, 7, 10); }

        @Override
        boolean begin() {
            dir = aim(target.position());
            pose(BossLook.Cast.SNEEZE);
            warn("\"Ah... aah... AAAH...\" Get out of the way!");
            sound(boss.position(), SoundEvents.PANDA_PRE_SNEEZE, 2f, 0.8f);
            return true;
        }

        @Override
        boolean tick(int t) {
            if (t < 30) {
                if (t % 5 == 0) {
                    line(boss.position(), turn(dir, HALF_ANGLE), REACH, YELLOW);
                    line(boss.position(), turn(dir, -HALF_ANGLE), REACH, YELLOW);
                    for (double a = -HALF_ANGLE; a <= HALF_ANGLE; a += 8) line(boss.position().add(turn(dir, a).scale(REACH - 1)), turn(dir, a), 1.4, YELLOW);
                }
                return false;
            }
            if (t == 30) {
                sound(boss.position(), SoundEvents.PANDA_SNEEZE, 2f, 0.7f);
                Vec3 nose = boss.getEyePosition();
                for (int i = 0; i < 40; i++) {
                    Vec3 v = turn(dir, (level.getRandom().nextDouble() * 2 - 1) * HALF_ANGLE).scale(level.getRandom().nextDouble() * REACH);
                    particle(i % 3 == 0 ? ParticleTypes.SNEEZE : ParticleTypes.CLOUD, nose.x + v.x, nose.y - 0.3 - level.getRandom().nextDouble() * 0.6, nose.z + v.z, 1, 0.1, 0.02);
                }
                for (LivingEntity v : near(boss.position(), REACH)) {
                    Vec3 d = v.position().subtract(boss.position());
                    if (flat(d) > 1 && dir.dot(new Vec3(d.x, 0, d.z).normalize()) < Math.cos(Math.toRadians(HALF_ANGLE + 4)) || !boss.hasLineOfSight(v)) continue;
                    if (!hit(v, 1.3)) continue;
                    var s = SYMPTOMS.get(level.getRandom().nextInt(SYMPTOMS.size()));
                    effect(v, s.getValue(), 5, 0);
                    shove(v, dir, 0.5, 0.25);
                    if (v instanceof ServerPlayer p) p.sendSystemMessage(Component.literal("🤧 You caught " + s.getKey() + ".").withStyle(ChatFormatting.YELLOW));
                }
            }
            return t >= 40;
        }
    }

    /** The Drunk Student charges in what they think is a straight line, and then has a little lie-down. */
    private static final class Stagger extends Move {
        static final double LENGTH = 10;
        static final int WARNING = 22, RUN = 16, NAP = 40;
        Vec3 dir;

        Stagger(ServerLevel l, Mob b) { super(l, b, 9, 10); }

        @Override
        boolean begin() {
            dir = aim(target.position());
            pose(BossLook.Cast.RAISE);
            warn("\"Watch THIS!\" Step aside!");
            sound(boss.position(), SoundEvents.PLAYER_BURP, 2f, 0.7f);
            return true;
        }

        @Override
        boolean tick(int t) {
            if (t < WARNING) {
                if (t % 5 == 0) {
                    Vec3 side = turn(dir, 90).scale(0.9);
                    line(boss.position().add(side), dir, LENGTH, ORANGE);
                    line(boss.position().subtract(side), dir, LENGTH, ORANGE);
                }
            } else if (t < WARNING + RUN) {
                if (t == WARNING) pose(BossLook.Cast.CHARGE);
                Vec3 wobble = turn(dir, 90).scale(Math.sin((t - WARNING) * 0.8) * 0.12);
                boss.move(MoverType.SELF, dir.scale(LENGTH / RUN).add(wobble).add(0, -0.3, 0));
                particle(ParticleTypes.SPLASH, boss.getX(), boss.getY() + 1.4, boss.getZ(), 3, 0.3, 0.1);
                for (LivingEntity v : near(boss.position(), 1.4)) if (hitOnce(v, 1.5)) {
                    effect(v, MobEffects.NAUSEA, 5, 0);
                    shove(v, dir, 0.9, 0.35);
                }
                if (boss.horizontalCollision) this.t = WARNING + RUN;
            } else if (t == WARNING + RUN) {
                pose(BossLook.Cast.FALLEN);
                warn("They fell asleep. Now!");
                sound(boss.position(), SoundEvents.PLAYER_BURP, 1.5f, 0.5f);
            } else {
                boss.move(MoverType.SELF, new Vec3(0, -0.4, 0));
                if (t % 12 == 0) particle(ParticleTypes.NOTE, boss.getX(), boss.getY() + 1, boss.getZ(), 1, 0.2, 0);
            }
            return t >= WARNING + RUN + NAP;
        }
    }

    // ───────────────────────────── Geel ─────────────────────────────

    /** The Chief Resident does the ward round: one fast lap, and everyone too close gets sixty discharge letters in the face. */
    private static final class WardRound extends Move {
        static final double RADIUS = 4;
        static final int WARNING = 25, SPIN = 10;

        WardRound(ServerLevel l, Mob b) { super(l, b, 5, 9); }

        @Override
        boolean begin() {
            aim(target.position());
            pose(BossLook.Cast.SPREAD);
            warn("\"WARD ROUND! Keep up!\" Back off!");
            sound(boss.position(), SoundEvents.BOOK_PAGE_TURN.value(), 2f, 0.7f);
            return true;
        }

        @Override
        boolean tick(int t) {
            if (t < WARNING) {
                if (t % 5 == 0) ring(boss.position(), RADIUS, RED);
                return false;
            }
            int s = t - WARNING;
            face(boss.getYRot() + 72);
            for (int i = 0; i < 3; i++) {
                double a = (s * 3 + i) * Math.PI * 2 / 11, r = 1.5 + level.getRandom().nextDouble() * (RADIUS - 1.5);
                particle(new ItemParticleOption(ParticleTypes.ITEM, Items.PAPER), boss.getX() + Math.cos(a) * r, boss.getY() + 1.1, boss.getZ() + Math.sin(a) * r, 3, 0.3, 0.1);
                particle(ParticleTypes.SWEEP_ATTACK, boss.getX() + Math.cos(a) * 2.5, boss.getY() + 1, boss.getZ() + Math.sin(a) * 2.5, 1, 0, 0);
            }
            if (s % 3 == 0) sound(boss.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1.5f, 1.2f);
            if (s < 5) for (LivingEntity v : near(boss.position(), RADIUS)) if (hitOnce(v, 1.4)) {
                shove(v, v.position().subtract(boss.position()), 1.0, 0.35);
                effect(v, MobEffects.SLOWNESS, 3, 0);
            }
            return s >= SPIN;
        }
    }

    /** The Angry Mother jumps to where you stood and lands handbag first. */
    private static final class Handbag extends Move {
        static final double RADIUS = 2.7;
        static final int WARNING = 24, FLIGHT = 12, REST = 14;
        Vec3 from, to;

        Handbag(ServerLevel l, Mob b) { super(l, b, 13, 9); }

        @Override
        boolean begin() {
            to = onFloor(target.position());
            aim(to);
            pose(BossLook.Cast.RAISE);
            warn("\"I KNOW THE HEAD OF DEPARTMENT!\" Get out of the circle!");
            sound(boss.position(), SoundEvents.GOAT_SCREAMING_PREPARE_RAM, 2f, 1.2f);
            return true;
        }

        @Override
        boolean tick(int t) {
            if (t < WARNING + FLIGHT && t % 5 == 0) { ring(to, RADIUS, RED); ring(to, RADIUS / 2, RED); }
            if (t == WARNING) {
                from = boss.position();
                sound(from, SoundEvents.GOAT_SCREAMING_LONG_JUMP, 2f, 1.1f);
            }
            if (t >= WARNING && t < WARNING + FLIGHT) {
                double f = (t - WARNING + 1) / (double) FLIGHT;
                Vec3 p = from.lerp(to, f).add(0, Math.sin(f * Math.PI) * 3, 0);
                boss.setPos(p.x, p.y, p.z);
                boss.resetFallDistance();
            }
            if (t == WARNING + FLIGHT) {
                pose(BossLook.Cast.NONE);
                sound(to, SoundEvents.MACE_SMASH_GROUND, 2f, 0.9f);
                particle(ParticleTypes.EXPLOSION, to.x, to.y + 0.5, to.z, 3, 1, 0);
                particle(ParticleTypes.CRIT, to.x, to.y + 0.4, to.z, 30, 1.6, 0.3);
                for (LivingEntity v : near(to, RADIUS)) if (hit(v, 1.5)) {
                    shove(v, v.position().subtract(to), 0.6, 0.5);
                    effect(v, MobEffects.WEAKNESS, 5, 0);
                }
            }
            return t >= WARNING + FLIGHT + REST;
        }
    }

    // ───────────────────────────── Oranje ─────────────────────────────

    /** Head Nurse Godelieve clears HER corridor: three IV poles, one after the other, each aimed anew. */
    private static final class IvPoles extends Move {
        static final double RANGE = 22;
        static final int AIM = 18, POLES = 3;
        final List<Missile> flying = new ArrayList<>();
        Vec3 dir;

        IvPoles(ServerLevel l, Mob b) { super(l, b, 18, 8); }

        @Override
        boolean begin() {
            pose(BossLook.Cast.THROW);
            warn("\"Who left this in MY corridor?!\" IV poles! Sidestep!");
            sound(boss.position(), SoundEvents.VILLAGER_NO, 2f, 0.8f);
            return true;
        }

        @Override
        boolean tick(int t) {
            int n = t / AIM, s = t % AIM;
            if (n < POLES) {
                if (s == 0) {
                    dir = aim(target.position());
                    pose(BossLook.Cast.THROW);
                }
                if (s % 5 == 0) line(boss.position(), dir, RANGE, RED);
                if (s == AIM - 1) {
                    Vec3 hand = boss.position().add(0, 1.1, 0).add(dir.scale(0.8));
                    flying.add(new Missile(itemProp(ModItems.IV_POLE, hand, 1.8f, 90), hand, dir, RANGE));
                    sound(hand, SoundEvents.TRIDENT_THROW.value(), 1.5f, 0.8f);
                }
            }
            for (Missile m : List.copyOf(flying)) {
                LivingEntity v = m.fly(this, 1.25, 0.6);
                if (v != null && hit(v, 1.2)) {
                    effect(v, MobEffects.SLOWNESS, 4, 1);
                    shove(v, m.dir, 0.7, 0.2);
                    if (v instanceof ServerPlayer p) p.sendOverlayMessage(Component.literal("💉 You are now attached to a drip.").withStyle(ChatFormatting.RED));
                }
                if (m.gone()) {
                    sound(m.pos, SoundEvents.ANVIL_LAND, 0.5f, 1.8f);
                    particle(ParticleTypes.CRIT, m.pos.x, m.pos.y, m.pos.z, 10, 0.3, 0.2);
                    drop(m.prop);
                    flying.remove(m);
                }
            }
            return n >= POLES && flying.isEmpty();
        }
    }

    /** The Big Pharma Rep hands out free pens, at speed, and free samples to the patients. */
    private static final class FreePens extends Move {
        static final double RANGE = 16, SAMPLES = 10;
        static final int WARNING = 24;
        final List<Missile> flying = new ArrayList<>();
        Vec3 dir;

        FreePens(ServerLevel l, Mob b) { super(l, b, 13, 8); }

        @Override
        boolean begin() {
            dir = aim(target.position());
            pose(BossLook.Cast.SPREAD);
            warn("\"FREE PENS! For everyone!\" Stand between the lines!");
            sound(boss.position(), SoundEvents.VILLAGER_YES, 2f, 1.3f);
            return true;
        }

        @Override
        boolean tick(int t) {
            if (t < WARNING) {
                if (t % 5 == 0) for (int i = -2; i <= 2; i++) line(boss.position(), turn(dir, i * 18), RANGE, ORANGE);
                return false;
            }
            if (t == WARNING) {
                Vec3 hand = boss.position().add(0, 1.2, 0);
                for (int i = -2; i <= 2; i++) {
                    Vec3 d = turn(dir, i * 18);
                    flying.add(new Missile(itemProp(ModItems.KLIKPEN, hand.add(d.scale(0.6)), 1.1f, 90), hand.add(d.scale(0.6)), d, RANGE));
                }
                sound(hand, SoundEvents.CROSSBOW_SHOOT, 1.5f, 1.4f);
                int sampled = 0;
                for (Mob m : level.getEntitiesOfClass(Mob.class, boss.getBoundingBox().inflate(SAMPLES), m -> m != boss && m.isAlive() && m.entityTags().contains(Calls.TAG))) {
                    effect(m, MobEffects.SPEED, 8, 0);
                    effect(m, MobEffects.STRENGTH, 8, 0);
                    particle(ParticleTypes.HAPPY_VILLAGER, m.getX(), m.getY() + 1.5, m.getZ(), 8, 0.4, 0);
                    sampled++;
                }
                if (sampled > 0) warn("The patients around the rep got free samples!");
            }
            for (Missile m : List.copyOf(flying)) {
                LivingEntity v = m.fly(this, 1.2, 0.45);
                if (v != null && hitOnce(v, 1.1) && v instanceof ServerPlayer p)
                    p.sendOverlayMessage(Component.literal("🖊 You got a free pen. In the shoulder.").withStyle(ChatFormatting.RED));
                if (m.gone()) {
                    drop(m.prop);
                    flying.remove(m);
                }
            }
            return flying.isEmpty() && t >= WARNING + 15;
        }
    }

    // ───────────────────────────── Rood ─────────────────────────────

    /** The Medical Director cuts the budget, and then your legs: two rings along the ground. Jump over them. */
    private static final class BudgetCuts extends Move {
        static final double REACH = 12, SPEED = 0.55;
        static final int WARNING = 26, BETWEEN = 18;
        Vec3 center;
        /** Per ring, so the second one hits whoever the first one hit too. */
        final List<Set<UUID>> cut = List.of(new HashSet<>(), new HashSet<>());

        BudgetCuts(ServerLevel l, Mob b) { super(l, b, 10, 8); }

        @Override
        boolean begin() {
            aim(target.position());
            center = boss.position();
            pose(BossLook.Cast.RAISE);
            warn("\"We're cutting the budget. And your LEGS.\" Jump over the rings!");
            sound(center, SoundEvents.SHEARS_SNIP.value(), 2f, 0.6f);
            return true;
        }

        @Override
        boolean tick(int t) {
            if (t < WARNING) {
                if (t % 6 == 0) { ring(center, 1.5, RED); sound(center, SoundEvents.SHEARS_SNIP.value(), 1.5f, 0.6f + t * 0.02f); }
                return false;
            }
            boolean busy = false;
            for (int i = 0; i < 2; i++) {
                int s = t - WARNING - i * BETWEEN;
                double r = 1 + s * SPEED;
                if (s < 0) { busy = true; continue; }
                if (r > REACH) continue;
                busy = true;
                if (s == 0) { sound(center, SoundEvents.SHEEP_SHEAR, 2f, 0.6f); pose(BossLook.Cast.RAISE); }
                ring(center, r, i == 0 ? RED : ORANGE);
                for (LivingEntity v : near(center, r + SPEED / 2 + 0.3)) {
                    if (flat(v.position().subtract(center)) < r - SPEED / 2 - 0.3 || !(v.onGround() || v instanceof HelperEntity) || !cut.get(i).add(v.getUUID())) continue;
                    if (hit(v, 1.1)) effect(v, MobEffects.SLOWNESS, 3, 1);
                }
            }
            return !busy;
        }
    }

    /** Professor Boulpaep drops chapter 37 on you. All of it, in the hardcover edition. */
    private static final class Chapter37 extends Move {
        static final double RADIUS = 3.5, HEIGHT = 14;
        static final int WARNING = 32, FALL = 8;
        Vec3 spot;
        Entity book;

        Chapter37(ServerLevel l, Mob b) { super(l, b, 18, 8); }

        @Override
        boolean begin() {
            spot = onFloor(target.position());
            aim(spot);
            pose(BossLook.Cast.RAISE);
            warn("\"Chapter 37. ALL of it.\" Look up, and get out of the circle!");
            sound(spot, SoundEvents.BOOK_PAGE_TURN.value(), 3f, 0.5f);
            book = itemProp(ModItems.DE_BORON, spot.add(0, HEIGHT, 0), 7f, 90);
            return true;
        }

        @Override
        boolean tick(int t) {
            if (t < WARNING + FALL) {
                if (t % 4 == 0) { ring(spot, RADIUS, RED); ring(spot, RADIUS * Math.max(0.1, 1 - t / (double) (WARNING + FALL)), ORANGE); }
                double y = t < WARNING ? HEIGHT - t * 0.1 : Mth.lerp((t - WARNING + 1) / (double) FALL, HEIGHT - WARNING * 0.1, 0.4);
                book.setPos(spot.x, spot.y + y, spot.z);
                if (t < WARNING) book.setYRot(t * 4);
                return false;
            }
            if (t == WARNING + FALL) {
                sound(spot, SoundEvents.MACE_SMASH_GROUND_HEAVY, 3f, 0.6f);
                sound(spot, SoundEvents.GENERIC_EXPLODE.value(), 1.2f, 0.7f);
                particle(ParticleTypes.EXPLOSION, spot.x, spot.y + 0.5, spot.z, 8, 2, 0);
                particle(new ItemParticleOption(ParticleTypes.ITEM, Items.PAPER), spot.x, spot.y + 0.6, spot.z, 60, 2, 0.3);
                for (LivingEntity v : near(spot, RADIUS)) if (hit(v, 1.6)) {
                    shove(v, v.position().subtract(spot), 0.5, 0.75);
                    effect(v, MobEffects.NAUSEA, 5, 0);
                    effect(v, MobEffects.SLOWNESS, 3, 1);
                }
                for (int i = 1; i <= 3; i++) ring(spot, RADIUS * i / 3, 0x8A7A66);
            }
            return t >= WARNING + FALL + 20;   // the book stays there for a moment
        }
    }

    // ───────────────────────────── Exam Week ─────────────────────────────

    /**
     * Professor Boron examines everybody nearby: true or false? Stand in the right circle before the time is up.
     * The professor keeps walking and hitting in the meantime, but throws no books.
     */
    private static final class PopQuiz extends Move {
        static final double CIRCLE = 2.3, APART = 3.8, CLASSROOM = 16;
        static final int TIME = 100;

        private record Question(String text, boolean answer) {}

        private static final List<Question> QUESTIONS = List.of(
                new Question("The heart has four chambers.", true),
                new Question("The left lung has three lobes.", false),
                new Question("Insulin lowers blood glucose.", true),
                new Question("An adult has 206 bones.", true),
                new Question("The aorta carries deoxygenated blood.", false),
                new Question("Mature human red blood cells have a nucleus.", false),
                new Question("The femur is the longest bone in the body.", true),
                new Question("The liver sits mostly on the left side.", false),
                new Question("The SA node is the heart's pacemaker.", true),
                new Question("EPO is made mainly in the kidneys.", true),
                new Question("Most potassium is outside the cells.", false),
                new Question("Furosemide works in the loop of Henle.", true),
                new Question("The optic nerve is cranial nerve III.", false),
                new Question("The pancreas makes glucagon.", true),
                new Question("The vagus nerve speeds up the heart.", false),
                new Question("The Boron & Boulpaep is light reading.", false));

        Question question;
        Vec3 yes, no;
        final Set<UUID> students = new HashSet<>();

        PopQuiz(ServerLevel l, Mob b) {
            super(l, b, 14, 12);
            rooted = false;
        }

        @Override
        boolean begin() {
            question = QUESTIONS.get(level.getRandom().nextInt(QUESTIONS.size()));
            // Between the two of them, so you see both circles while you look at the professor.
            Vec3 toBoss = boss.position().subtract(target.position()).multiply(1, 0, 1);
            Vec3 at = target.position().add(toBoss.normalize().scale(Math.min(4, toBoss.length() / 2)));
            Vec3 side = turn(toBoss.normalize(), 90).scale(APART);
            yes = onFloor(at.add(side));
            no = onFloor(at.subtract(side));
            if (!reachable(yes) || !reachable(no)) return false;
            for (LivingEntity v : near(at, CLASSROOM)) if (v instanceof ServerPlayer) students.add(v.getUUID());
            if (students.isEmpty()) return false;   // it is busy with a helper, and interns don't take exams
            textProp(Component.literal("TRUE").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD), yes.add(0, 1.5, 0), 2.2f);
            textProp(Component.literal("FALSE").withStyle(ChatFormatting.RED, ChatFormatting.BOLD), no.add(0, 1.5, 0), 2.2f);
            for (UUID id : students) if (level.getPlayerByUUID(id) instanceof ServerPlayer p) {
                p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket(5, TIME - 20, 10));
                p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(Component.literal(question.text).withStyle(ChatFormatting.WHITE)));
                p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(Component.literal("POP QUIZ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)));
                p.sendSystemMessage(Component.literal("📕 True or false: " + question.text).withStyle(ChatFormatting.GOLD));
            }
            warn("Green circle for TRUE, red for FALSE!");
            sound(boss.position(), SoundEvents.BELL_BLOCK, 3f, 1f);
            return true;
        }

        /** No quiz with an answer in a ravine or inside a wall. */
        private boolean reachable(Vec3 v) {
            BlockPos p = BlockPos.containing(v.x, v.y + 0.1, v.z);
            return Math.abs(v.y - target.getY()) <= 2 && level.getBlockState(p).getCollisionShape(level, p).isEmpty() && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty();
        }

        @Override
        boolean tick(int t) {
            if (t < TIME) {
                if (t % 5 == 0) { ring(yes, CIRCLE, GREEN); ring(no, CIRCLE, RED); }
                if (t % 20 == 0) warn("Green circle for TRUE, red for FALSE! " + (TIME - t) / 20);
                if (t >= TIME - 60 && t % 20 == 0) sound(target.position(), SoundEvents.NOTE_BLOCK_BELL.value(), 1.5f, 1.2f);
                return false;
            }
            Vec3 right = question.answer ? yes : no;
            sound(right, SoundEvents.BELL_BLOCK, 3f, 0.7f);
            for (UUID id : students) {
                if (!(level.getPlayerByUUID(id) instanceof ServerPlayer p) || !canBeHit(p)) continue;
                if (flat(p.position().subtract(right)) <= CIRCLE + 0.3) {
                    p.sendOverlayMessage(Component.literal("✔ Correct. The professor looks disappointed.").withStyle(ChatFormatting.GREEN));
                    effect(p, MobEffects.REGENERATION, 4, 0);
                } else {
                    p.sendOverlayMessage(Component.literal("✘ Wrong! It was " + (question.answer ? "TRUE" : "FALSE") + ". See you in September.").withStyle(ChatFormatting.RED));
                    if (hit(p, 1.5)) effect(p, MobEffects.WEAKNESS, 5, 0);
                    particle(ParticleTypes.ENCHANTED_HIT, p.getX(), p.getY() + 1, p.getZ(), 20, 0.4, 0.3);
                    sound(p.position(), SoundEvents.BOOK_PUT, 2f, 0.6f);
                }
            }
            return true;
        }
    }

    // ───────────────────────────── Code Zwart ─────────────────────────────

    /** Magere Hein fills in a death certificate. The circle follows you, stops, and that is where the scythe comes down. */
    private static final class DeathCertificate extends Move {
        static final double RADIUS = 3.2;
        static final int FOLLOW = 40, STRIKE = 26, REST = 16;
        Vec3 spot;

        DeathCertificate(ServerLevel l, Mob b) { super(l, b, 24, 8); }

        @Override
        boolean begin() {
            aim(target.position());
            spot = onFloor(target.position());
            pose(BossLook.Cast.SPREAD);
            warn("Death certificate for " + (target instanceof HelperEntity ? "your helper" : target.getName().getString()) + ". Run when the circle stops!");
            sound(boss.position(), SoundEvents.BELL_BLOCK, 3f, 0.5f);
            return true;
        }

        @Override
        boolean tick(int t) {
            if (t < FOLLOW) {
                if (!target.isAlive() || target.level() != level || target.distanceToSqr(boss) > 40 * 40) return true;   // it was too late anyway
                spot = onFloor(target.position());
                if (t % 4 == 0) ring(spot, RADIUS, CYAN);
                if (t % 10 == 0) sound(spot, SoundEvents.NOTE_BLOCK_BELL.value(), 1.5f, 0.5f);
                return false;
            }
            if (t == FOLLOW) {
                Vec3 old = boss.position();
                particle(ParticleTypes.LARGE_SMOKE, old.x, old.y + 1, old.z, 30, 0.5, 0.05);
                // Beside the target rather than inside it.
                Vec3 beside = onFloor(spot.add(new Vec3(old.x - spot.x, 0, old.z - spot.z).normalize().scale(1.2)));
                BlockPos p = BlockPos.containing(beside.x, beside.y + 0.1, beside.z);
                Vec3 to = Math.abs(beside.y - spot.y) < 1.1 && level.getBlockState(p).isAir() && level.getBlockState(p.above()).isAir() ? beside : spot;
                boss.setPos(to.x, to.y, to.z);
                boss.resetFallDistance();
                aim(target.position());
                particle(ParticleTypes.SOUL, to.x, to.y + 1, to.z, 30, 0.5, 0.05);
                pose(BossLook.Cast.RAISE);
                warn("NOW!");
                sound(spot, SoundEvents.WARDEN_SONIC_CHARGE, 2f, 1.4f);
            }
            if (t < FOLLOW + STRIKE) {
                if (t % 4 == 0) { ring(spot, RADIUS, RED); ring(spot, RADIUS / 2, RED); }
                return false;
            }
            if (t == FOLLOW + STRIKE) {
                pose(BossLook.Cast.NONE);
                boss.swing(net.minecraft.world.InteractionHand.MAIN_HAND, boss.getMainHandItem().getInteractAnimation(), true);
                sound(spot, SoundEvents.PLAYER_ATTACK_SWEEP, 3f, 0.5f);
                sound(spot, SoundEvents.WITHER_SPAWN, 0.4f, 1.6f);
                for (int i = 0; i < 16; i++) {
                    double a = i * Math.PI / 8;
                    particle(ParticleTypes.SWEEP_ATTACK, spot.x + Math.cos(a) * 2.4, spot.y + 1, spot.z + Math.sin(a) * 2.4, 1, 0, 0);
                    particle(ParticleTypes.SOUL_FIRE_FLAME, spot.x + Math.cos(a) * RADIUS, spot.y + 0.3, spot.z + Math.sin(a) * RADIUS, 2, 0.1, 0.02);
                }
                for (LivingEntity v : near(spot, RADIUS)) if (hit(v, 1.5)) {
                    effect(v, MobEffects.WITHER, 4, 1);
                    shove(v, v.position().subtract(spot), 0.5, 0.3);
                }
            }
            return t >= FOLLOW + STRIKE + REST;
        }
    }
}
