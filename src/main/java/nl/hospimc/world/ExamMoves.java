package nl.hospimc.world;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import nl.hospimc.registry.ModItems;
import nl.hospimc.world.BossMoves.Missile;
import nl.hospimc.world.BossMoves.Move;

import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

import static nl.hospimc.world.BossMoves.CYAN;
import static nl.hospimc.world.BossMoves.GREEN;
import static nl.hospimc.world.BossMoves.ORANGE;
import static nl.hospimc.world.BossMoves.RED;
import static nl.hospimc.world.BossMoves.YELLOW;
import static nl.hospimc.world.BossMoves.flat;
import static nl.hospimc.world.BossMoves.turn;
import static nl.hospimc.world.BossMoves.yaw;

/**
 * The signature attacks of the examiners, Reviewer 2 and the PhD jury. They work like those of the call bosses
 * ({@link BossMoves}), but only ever hit the student, and wait until a slowed student can walk again.
 */
final class ExamMoves {
    private ExamMoves() {}

    static Move move(BossLook look, ServerLevel level, Mob boss) {
        return switch (look) {
            case EXAM_PROCTOR -> new PencilsDown(level, boss);
            case ANATOMY_PROFESSOR -> new Femur(level, boss);
            case CLINICAL_EXAMINER -> new NextStation(level, boss);
            case HEAD_OF_DEPARTMENT -> new MyOffice(level, boss);
            case RIZIV_EXAMINER -> new Denied(level, boss);
            case HOOFDGENEESHEER -> new Fore(level, boss);
            case ACCREDITATION_INSPECTOR -> new RedTape(level, boss);
            case CHAIRMAN -> new Merger(level, boss);
            case CONTROLEARTS -> new Audit(level, boss);
            case STATISTICIAN -> new BellCurve(level, boss);
            case REVIEWER_2 -> new Comments(level, boss);
            case PROMOTOR -> new Deadline(level, boss);
            case CO_PROMOTOR -> new LateFlight(level, boss);
            case EXTERNAL_JURY_MEMBER -> new Questions(level, boss);
            default -> throw new IllegalArgumentException(look + " has no signature attack");
        };
    }

    private static void tell(LivingEntity v, String text, ChatFormatting color) {
        if (v instanceof ServerPlayer p) p.sendOverlayMessage(Component.literal(text).withStyle(color));
    }

    // ───────────────────────────── rank exams ─────────────────────────────

    /** The Proctor calls time: whoever hits them while the pencils are down is cheating. */
    private static final class PencilsDown extends Move {
        static final int WARNING = 22, DOWN = 44;
        int since;

        PencilsDown(ServerLevel l, Mob b) { super(l, b, 12, 9); }

        @Override
        boolean begin() {
            aim(target.position());
            pose(BossLook.Cast.RAISE);
            warn("\"PENCILS DOWN!\" Stop hitting!");
            sound(boss.position(), SoundEvents.BELL_BLOCK, 2f, 1.4f);
            return true;
        }

        @Override
        boolean tick(int t) {
            if (t == WARNING) since = boss.tickCount;
            if (t < WARNING) return false;
            if ((t - WARNING) % 10 == 0) {
                ring(boss.position(), 1.6, RED);
                warn("PENCILS DOWN! Don't hit! " + (int) Math.ceil((WARNING + DOWN - t) / 20.0));
                sound(boss.position(), SoundEvents.NOTE_BLOCK_HAT.value(), 2f, 1f);
            }
            if (boss.getLastHurtByMob() == target && boss.getLastHurtByMobTimestamp() > since) {
                if (hit(target, 1.8)) {
                    effect(target, MobEffects.WEAKNESS, 4, 0);
                    shove(target, target.position().subtract(boss.position()), 0.8, 0.3);
                }
                tell(target, "✏ Still writing! That's a minus one.", ChatFormatting.RED);
                sound(target.position(), SoundEvents.VILLAGER_NO, 2f, 0.8f);
                return true;
            }
            if (t < WARNING + DOWN) return false;
            tell(target, "✔ You may continue.", ChatFormatting.GREEN);
            return true;
        }
    }

    /** The Professor of Anatomy throws a femur, and it comes back. */
    private static final class Femur extends Move {
        static final double RANGE = 13;
        static final int WARNING = 24;
        Vec3 dir;
        Missile bone;
        boolean back;

        Femur(ServerLevel l, Mob b) { super(l, b, 11, 8); }

        @Override
        boolean begin() {
            dir = aim(target.position());
            pose(BossLook.Cast.THROW);
            warn("\"Name this bone!\" Sidestep, it comes back!");
            sound(boss.position(), SoundEvents.SKELETON_AMBIENT, 2f, 0.7f);
            return true;
        }

        @Override
        boolean tick(int t) {
            if (t <= WARNING || !back) if (t % 5 == 0) line(boss.position(), dir, RANGE, RED);
            if (t < WARNING) return false;
            Vec3 hand = boss.position().add(0, 1.1, 0).add(dir.scale(0.8));
            if (t == WARNING) {
                bone = new Missile(itemProp(Items.BONE, hand, 1.8f, 90), hand, dir, RANGE);
                pose(BossLook.Cast.POINT);
            }
            LivingEntity v = bone.fly(this, 0.75, 0.55);
            bone.prop.setYRot(t * 40);
            if (t % 4 == 0) sound(bone.pos, SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 1.5f);
            if (v != null && hit(v, 1.4)) {
                effect(v, MobEffects.SLOWNESS, 2, 0);
                tell(v, "🦴 It was the femur.", ChatFormatting.RED);
            }
            if (!bone.gone()) return false;
            if (back) return true;
            back = true;
            double far = flat(bone.pos.subtract(hand));
            if (far < 1) return true;
            bone = new Missile(bone.prop, bone.pos, dir.scale(-1), far);
            return false;
        }
    }

    /** The Clinical Skills Examiner rings the bell for the next station. Be there before the time is up. */
    private static final class NextStation extends Move {
        static final double CIRCLE = 2.2, AWAY = 5.5;
        static final int TIME = 70;
        Vec3 station;

        NextStation(ServerLevel l, Mob b) { super(l, b, 12, 9); }

        @Override
        boolean begin() {
            double a = level.getRandom().nextInt(360);
            for (int i = 0; i < 8 && station == null; i++) {
                Vec3 v = onFloor(target.position().add(turn(new Vec3(AWAY, 0, 0), a + i * 45)));
                if (isFree(v, target.getY())) station = v;
            }
            if (station == null) return false;
            aim(target.position());
            pose(BossLook.Cast.RAISE);
            textProp(Component.literal("STATION " + (1 + level.getRandom().nextInt(12))).withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD), station.add(0, 1.8, 0), 1.8f);
            warn("\"NEXT STATION!\" Run to the green circle!");
            sound(boss.position(), SoundEvents.BELL_BLOCK, 3f, 1.2f);
            return true;
        }

        @Override
        boolean tick(int t) {
            if (t < TIME) {
                if (t % 5 == 0) {
                    ring(station, CIRCLE, GREEN);
                    Vec3 d = station.subtract(target.position());
                    if (flat(d) > CIRCLE) line(target.position(), new Vec3(d.x, 0, d.z).normalize(), flat(d) - CIRCLE + 0.5, YELLOW);   // it may be behind you
                }
                if (t % 20 == 0) sound(target.position(), SoundEvents.NOTE_BLOCK_BELL.value(), 1.5f, 1f + t * 0.01f);
                return false;
            }
            sound(station, SoundEvents.BELL_BLOCK, 3f, 0.8f);
            if (flat(target.position().subtract(station)) <= CIRCLE + 0.3) {
                tell(target, "✔ You washed your hands. One point.", ChatFormatting.GREEN);
            } else {
                tell(target, "✘ Too late. You also forgot to introduce yourself.", ChatFormatting.RED);
                if (hit(target, 1.6)) effect(target, MobEffects.WEAKNESS, 4, 0);
                particle(ParticleTypes.CRIT, target.getX(), target.getY() + 1, target.getZ(), 20, 0.4, 0.3);
            }
            return true;
        }
    }

    /** The Head of Department wants to see you in the office. Now. And then slams the door. */
    private static final class MyOffice extends Move {
        static final double PULL = 13, RADIUS = 3.4;
        static final int WARNING = 24, SLAM = 34;

        MyOffice(ServerLevel l, Mob b) { super(l, b, 11, 9); }

        @Override
        boolean begin() {
            aim(target.position());
            pose(BossLook.Cast.POINT);
            warn("\"My office. NOW.\" You get pulled in, then run!");
            sound(boss.position(), SoundEvents.VILLAGER_NO, 2f, 0.6f);
            return true;
        }

        @Override
        boolean tick(int t) {
            Vec3 c = boss.position();
            if (t < WARNING) {
                if (t % 6 == 0) ring(c, PULL * (1 - t / (double) WARNING) + 1, CYAN);
                return false;
            }
            if (t == WARNING) {
                sound(c, SoundEvents.FISHING_BOBBER_RETRIEVE, 2f, 0.5f);
                Vec3 d = c.subtract(target.position());
                double far = flat(d);
                if (mayHit(target) && far < PULL && far > 2.5) shove(target, d, Math.min(1.3, (far - 1.8) / 7), 0.32);
                pose(BossLook.Cast.RAISE);
                warn("Get OUT of the circle!");
            }
            if (t < WARNING + SLAM) {
                if (t % 4 == 0) { ring(c, RADIUS, RED); ring(c, RADIUS / 2, RED); }
                return false;
            }
            if (t == WARNING + SLAM) {
                pose(BossLook.Cast.NONE);
                sound(c, SoundEvents.IRON_DOOR_CLOSE, 3f, 0.5f);
                sound(c, SoundEvents.MACE_SMASH_GROUND, 2f, 0.8f);
                particle(ParticleTypes.EXPLOSION, c.x, c.y + 0.5, c.z, 5, 1.6, 0);
                for (LivingEntity v : near(c, RADIUS)) if (hit(v, 1.4)) {
                    shove(v, v.position().subtract(c), 0.8, 0.4);
                    tell(v, "🚪 That went well.", ChatFormatting.RED);
                }
            }
            return t >= WARNING + SLAM + 12;
        }
    }

    /** The RIZIV Board stamps your file: a stamp from above, and red ink in four directions. Stand on a diagonal. */
    private static final class Denied extends Move {
        static final double RADIUS = 2.4, ARMS = 10, HALF_WIDTH = 0.9, HEIGHT = 11;
        static final int WARNING = 36, FALL = 7;
        Vec3 spot, dir;
        Entity stamp;

        Denied(ServerLevel l, Mob b) { super(l, b, 15, 8); }

        @Override
        boolean begin() {
            dir = aim(target.position());
            spot = onFloor(target.position());
            pose(BossLook.Cast.RAISE);
            warn("\"Article 73: DENIED.\" Out of the circle, off the lines!");
            sound(boss.position(), SoundEvents.BOOK_PUT, 3f, 0.5f);
            stamp = itemProp(ModItems.RIZIV_NUMBER, spot.add(0, HEIGHT, 0), 5f, 90);
            return true;
        }

        @Override
        boolean tick(int t) {
            if (t < WARNING + FALL) {
                if (t % 5 == 0) {
                    ring(spot, RADIUS, RED);
                    for (int i = 0; i < 4; i++) {
                        Vec3 arm = turn(dir, i * 90), side = turn(arm, 90).scale(HALF_WIDTH);
                        line(spot.add(arm.scale(RADIUS - 1)).add(side), arm, ARMS - RADIUS, ORANGE);
                        line(spot.add(arm.scale(RADIUS - 1)).subtract(side), arm, ARMS - RADIUS, ORANGE);
                    }
                }
                double y = t < WARNING ? HEIGHT : Mth.lerp((t - WARNING + 1) / (double) FALL, HEIGHT, 1);
                stamp.setPos(spot.x, spot.y + y, spot.z);
                return false;
            }
            if (t == WARNING + FALL) {
                pose(BossLook.Cast.NONE);
                sound(spot, SoundEvents.ANVIL_LAND, 2f, 0.5f);
                sound(spot, SoundEvents.MACE_SMASH_GROUND, 2f, 0.7f);
                particle(ParticleTypes.EXPLOSION, spot.x, spot.y + 0.5, spot.z, 4, 1.4, 0);
                for (int i = 0; i < 4; i++) {
                    Vec3 arm = turn(dir, i * 90);
                    for (double d = 1; d < ARMS; d += 0.5) for (int k = 0; k < 3; k++) dust(RED, spot.x + arm.x * d, spot.y + 0.3 + k * 0.4, spot.z + arm.z * d);
                }
                for (LivingEntity v : near(spot, ARMS)) {
                    double a = Math.abs(along(v.position(), spot, dir)), b = Math.abs(beside(v.position(), spot, dir));
                    if (flat(v.position().subtract(spot)) > RADIUS && Math.min(a, b) > HALF_WIDTH + 0.2) continue;
                    if (hit(v, 1.4)) {
                        effect(v, MobEffects.SLOWNESS, 3, 0);
                        tell(v, "🟥 DENIED. You may appeal within 30 days.", ChatFormatting.RED);
                    }
                }
            }
            return t >= WARNING + FALL + 16;
        }
    }

    /** The Hoofdgeneesheer tees off: one enormous swing over everything in front. Behind them is the safest place. */
    private static final class Fore extends Move {
        static final double RADIUS = 6;
        static final int WARNING = 38, REST = 16;
        Vec3 dir;

        Fore(ServerLevel l, Mob b) { super(l, b, 7, 8); }

        @Override
        boolean begin() {
            dir = aim(target.position());
            pose(BossLook.Cast.SWING);
            warn("\"FORE!\" Get behind them, or far away!");
            sound(boss.position(), SoundEvents.VILLAGER_CELEBRATE, 2f, 0.7f);
            return true;
        }

        @Override
        boolean tick(int t) {
            Vec3 c = boss.position();
            if (t < WARNING) {
                if (t % 5 == 0) {
                    for (double a = -90; a <= 90; a += 5) {
                        Vec3 edge = c.add(turn(dir, a).scale(RADIUS));
                        dust(RED, edge.x, floor(edge.x, edge.y, edge.z) + 0.15, edge.z);
                    }
                    for (int a = -90; a <= 90; a += 30) line(c, turn(dir, a), RADIUS, Math.abs(a) == 90 ? RED : ORANGE);
                }
                return false;
            }
            if (t == WARNING) {
                pose(BossLook.Cast.THROW);
                sound(c, SoundEvents.PLAYER_ATTACK_SWEEP, 3f, 0.6f);
                sound(c, SoundEvents.WOODEN_TRAPDOOR_CLOSE, 3f, 1.6f);
                for (int a = -90; a <= 90; a += 15) for (double d = 2; d < RADIUS; d += 1.5) {
                    Vec3 p = c.add(turn(dir, a).scale(d));
                    particle(ParticleTypes.SWEEP_ATTACK, p.x, p.y + 0.8, p.z, 1, 0, 0);
                }
                for (LivingEntity v : near(c, RADIUS)) if (along(v.position(), c, dir) > -0.2 && hit(v, 1.4)) {
                    shove(v, dir, 1.4, 0.7);
                    tell(v, "⛳ Hole in one. You were the ball.", ChatFormatting.RED);
                }
            }
            return t >= WARNING + REST;
        }
    }

    /** The Accreditation Inspector puts red tape around everything: three strips, each right through where you stand. */
    private static final class RedTape extends Move {
        static final double LENGTH = 9, HALF_WIDTH = 0.9;
        static final int STRIPS = 3, EVERY = 16, DELAY = 26;

        private record Strip(Vec3 middle, Vec3 dir, int snaps) {}

        final List<Strip> strips = new ArrayList<>();
        double angle;

        RedTape(ServerLevel l, Mob b) { super(l, b, 15, 8); }

        @Override
        boolean begin() {
            aim(target.position());
            angle = level.getRandom().nextInt(180);
            pose(BossLook.Cast.THROW);
            warn("\"There's a procedure for that.\" Step off the red tape!");
            sound(boss.position(), SoundEvents.VILLAGER_WORK_CARTOGRAPHER, 3f, 0.7f);
            return true;
        }

        @Override
        boolean tick(int t) {
            if (t % EVERY == 0 && t / EVERY < STRIPS) {
                strips.add(new Strip(target.position(), turn(new Vec3(1, 0, 0), angle + t / EVERY * 55), t + DELAY));
                aim(target.position());
                sound(target.position(), SoundEvents.BOOK_PAGE_TURN.value(), 2f, 0.7f);
            }
            for (Strip s : List.copyOf(strips)) {
                Vec3 end = s.middle.subtract(s.dir.scale(LENGTH));
                if (t < s.snaps) {
                    if ((s.snaps - t) % 5 == 0) for (int side = -1; side <= 1; side++) line(end.add(turn(s.dir, 90).scale(side * HALF_WIDTH)), s.dir, LENGTH * 2, side == 0 ? 0xF4F4F0 : RED);
                    continue;
                }
                strips.remove(s);
                sound(s.middle, SoundEvents.CROSSBOW_SHOOT, 2f, 0.6f);
                for (double d = 0; d < LENGTH * 2; d += 0.4) {
                    Vec3 p = end.add(s.dir.scale(d));
                    for (int k = 0; k < 2; k++) dust(k == 0 ? RED : 0xF4F4F0, p.x, p.y + 0.4 + k * 0.6, p.z);
                }
                for (LivingEntity v : near(s.middle, LENGTH))
                    if (Math.abs(beside(v.position(), s.middle, s.dir)) < HALF_WIDTH + 0.2 && hit(v, 0.9)) tell(v, "📋 Form 27B is missing.", ChatFormatting.RED);
            }
            return strips.isEmpty() && t / EVERY >= STRIPS;
        }
    }

    /** The Chairman announces a merger: two walls of gold come together, and whoever is in between is redundant. */
    private static final class Merger extends Move {
        static final double APART = 7, HALF_LENGTH = 5, SPEED = 0.16;
        static final int WARNING = 24;
        Vec3 middle, dir;
        final List<Entity> walls = new ArrayList<>();

        Merger(ServerLevel l, Mob b) { super(l, b, 14, 8); }

        @Override
        boolean begin() {
            dir = aim(target.position());
            middle = onFloor(target.position());
            pose(BossLook.Cast.SPREAD);
            warn("\"I'm announcing a MERGER.\" Walk out between the walls, away or towards them!");
            sound(boss.position(), SoundEvents.VILLAGER_TRADE, 3f, 0.6f);
            for (int side = -1; side <= 1; side += 2) for (double a = -HALF_LENGTH + 0.5; a <= HALF_LENGTH; a += 1.5) walls.add(itemProp(Items.GOLD_BLOCK, at(a, side * APART), 3f, 0));
            return true;
        }

        private Vec3 at(double along, double beside) { return onFloor(middle.add(dir.scale(along)).add(-dir.z * beside, 0, dir.x * beside)).add(0, 0.8, 0); }

        @Override
        boolean tick(int t) {
            double apart = t < WARNING ? APART : Math.max(0, APART - (t - WARNING) * SPEED);
            if (t % 5 == 0) for (int side = -1; side <= 1; side += 2) {
                line(at(-HALF_LENGTH - 1, side * apart), dir, HALF_LENGTH * 2 + 1, RED);
                line(at(side * HALF_LENGTH, 0).add(turn(dir, 90).scale(-apart)), turn(dir, 90), apart * 2, GREEN);   // this way out
            }
            if (t < WARNING) return false;
            int k = 0;
            for (int side = -1; side <= 1; side += 2) for (double a = -HALF_LENGTH + 0.5; a <= HALF_LENGTH; a += 1.5) {
                Vec3 p = at(a, side * apart);
                walls.get(k++).setPos(p.x, p.y, p.z);
            }
            if (t % 6 == 0) sound(middle, SoundEvents.PISTON_EXTEND, 1.5f, 0.6f);
            for (LivingEntity v : near(middle, APART + HALF_LENGTH)) {
                double b = Math.abs(beside(v.position(), middle, dir));
                if (Math.abs(along(v.position(), middle, dir)) > HALF_LENGTH || Math.abs(b - apart) > 0.7) continue;
                if (hitOnce(v, 1.5)) {
                    effect(v, MobEffects.WEAKNESS, 4, 0);
                    tell(v, "💼 Your position has become redundant.", ChatFormatting.RED);
                }
            }
            if (apart > 0) return false;
            sound(middle, SoundEvents.ANVIL_LAND, 2f, 0.6f);
            particle(ParticleTypes.CRIT, middle.x, middle.y + 1, middle.z, 40, 2, 0.3);
            return true;
        }
    }

    /** The Controlearts goes through your prescriptions with a magnifying glass, and a beam of light that keeps coming after you. */
    private static final class Audit extends Move {
        static final double REACH = 10, WALK = 0.13;
        static final int WARNING = 24, AUDIT = 85;
        Vec3 dir;
        int hurtAgain;

        Audit(ServerLevel l, Mob b) { super(l, b, 9, 8); }

        @Override
        boolean begin() {
            dir = turn(aim(target.position()), level.getRandom().nextBoolean() ? 45 : -45);
            pose(BossLook.Cast.POINT);
            warn("\"Let's look at your prescriptions.\" Keep walking, away from the beam!");
            sound(boss.position(), SoundEvents.SPYGLASS_USE, 3f, 0.7f);
            return true;
        }

        @Override
        boolean tick(int t) {
            Vec3 c = boss.position(), to = target.position().subtract(c);
            if (t < WARNING) {
                if (t % 5 == 0) line(c, dir, REACH, YELLOW);
                return false;
            }
            // It moves over the ground slower than you walk, however far away you are.
            double off = Math.toDegrees(Math.atan2(beside(target.position(), c, dir), along(target.position(), c, dir)));
            double step = Math.min(4, Math.toDegrees(WALK / Math.max(1, flat(to))));
            dir = turn(dir, -Math.clamp(off, -step, step));
            face(yaw(dir));
            if (t % 2 == 0) {
                line(c, dir, REACH, 0xFFF6C0);
                for (double d = 1; d < REACH; d += 1.2) particle(ParticleTypes.END_ROD, c.x + dir.x * d, c.y + 0.9, c.z + dir.z * d, 1, 0.05, 0);
            }
            if (t % 10 == 0) sound(c, SoundEvents.BEACON_AMBIENT, 1.5f, 1.6f);
            if (t >= hurtAgain) for (LivingEntity v : near(c, REACH)) {
                if (along(v.position(), c, dir) < 0 || Math.abs(beside(v.position(), c, dir)) > 0.6 || !hit(v, 0.9)) continue;
                hurtAgain = t + 25;
                v.igniteForSeconds(1);
                tell(v, "🔍 Aha. An antibiotic. For a cold.", ChatFormatting.RED);
            }
            return t >= WARNING + AUDIT;
        }
    }

    /** The statistician takes three samples of you. Each time a normal distribution comes up around the mean, which is you: be an outlier. */
    private static final class BellCurve extends Move {
        static final double[] BARS = {0.8, 1.8, 3.4, 4.4, 3.4, 1.8, 0.8};
        static final double WIDE = BARS.length / 2.0, DEEP = 3;
        static final int FIRST = 40, NEXT = 32, RISE = 3, STAY = 12, SAMPLES = 3;
        /** After the last sample he is wide open: for this many ticks, damage to him counts this many times. */
        static final int WEAK = 100;
        static final float WEAKNESS = 2;
        boolean weak;
        Vec3 mean, dir;
        int sample = 1, up = FIRST;
        final List<Entity> bars = new ArrayList<>();
        Entity label;

        BellCurve(ServerLevel l, Mob b) { super(l, b, 14, 9); }

        @Override
        boolean begin() {
            pose(BossLook.Cast.RAISE);
            warn("\"Let's take a SAMPLE.\" You are the mean. Be an outlier, get out of the red!");
            draw();
            return true;
        }

        private void draw() {
            dir = aim(target.position());
            mean = onFloor(target.position());
            label = textProp(Component.literal("n = " + sample).withStyle(ChatFormatting.RED, ChatFormatting.BOLD), mean.add(0, 3, 0), 2f);
            sound(mean, SoundEvents.NOTE_BLOCK_BIT.value(), 2f, 0.5f + 0.3f * sample);
        }

        private Vec3 bar(int i, double height) { return mean.add(-dir.z * (i + 0.5 - WIDE), height, dir.x * (i + 0.5 - WIDE)); }

        @Override
        boolean tick(int t) {
            if (t < up) {
                if ((up - t) % 5 == 0) for (int i = 0; i <= BARS.length; i++) line(bar(i, 0).add(dir.z * 0.5, 0, -dir.x * 0.5).subtract(dir.scale(DEEP)), dir, DEEP * 2, i == 0 || i == BARS.length ? RED : ORANGE);
                if (up - t == NEXT - STAY) { bars.forEach(this::drop); bars.clear(); }   // the previous sample
                return false;
            }
            int rise = t - up;
            if (rise == 0) {
                drop(label);
                for (int i = 0; i < BARS.length; i++) {
                    bars.add(itemProp(BARS[i] > 4 ? Items.CONCRETE.red() : BARS[i] > 1 ? Items.CONCRETE.blue() : Items.CONCRETE.lightBlue(),
                            bar(i, -BARS[i] / 2), new Vector3f(0.98f, (float) BARS[i], (float) DEEP * 2), 0, (float) yaw(dir)));
                }
                sound(mean, SoundEvents.PISTON_EXTEND, 3f, 0.6f);
                sound(mean, SoundEvents.MACE_SMASH_GROUND, 2f, 0.8f);
                for (LivingEntity v : near(mean, WIDE + DEEP)) {
                    if (Math.abs(beside(v.position(), mean, dir)) > WIDE + 0.2 || Math.abs(along(v.position(), mean, dir)) > DEEP + 0.2 || !hit(v, 1.2)) continue;
                    effect(v, MobEffects.NAUSEA, 4, 0);
                    shove(v, v.position().subtract(mean), 0.3, 0.6);
                    tell(v, "📊 You are within the 95% confidence interval. p < 0.05.", ChatFormatting.RED);
                }
            }
            if (rise <= RISE) {
                for (int i = 0; i < BARS.length; i++) {
                    Vec3 p = bar(i, BARS[i] * (rise / (double) RISE - 0.5));
                    bars.get(i).setPos(p.x, p.y, p.z);
                }
                return false;
            }
            if (sample == SAMPLES) return rise >= STAY && recount(rise - STAY);
            sample++;
            up = t + NEXT;
            warn(sample == SAMPLES ? "\"n = 3. Now it's a STUDY.\"" : "\"Not significant. Again!\"");
            draw();
            return false;
        }

        /** The numbers don't add up. He stands there recounting on his fingers, and everything that hits him hurts more. */
        private boolean recount(int since) {
            if (since == 0) {
                weak = true;
                bars.forEach(this::drop);
                bars.clear();
                pose(BossLook.Cast.SPREAD);
                label = textProp(Component.literal("÷ 0 ?!").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD), boss.position().add(0, 4, 0), 2.4f);
                sound(boss.position(), SoundEvents.PLAYER_LEVELUP, 2f, 1.6f);
            }
            if (since % 20 == 0) tell(target, "★ He divided by ZERO! Double damage: " + (WEAK - since) / 20 + " s", ChatFormatting.GREEN);
            if (since % 5 == 0) {
                ring(boss.position(), 1.4, GREEN);
                particle(ParticleTypes.ENCHANTED_HIT, boss.getX(), boss.getY() + 2.4, boss.getZ(), 6, 0.4, 0.2);
            }
            return since >= WEAK;
        }

        @Override
        float weakness() { return weak ? WEAKNESS : 1; }
    }

    // ───────────────────────────── PhD ─────────────────────────────

    /** Reviewer 2 has comments. Five of them, numbered, wherever you go. */
    private static final class Comments extends Move {
        static final double RADIUS = 1.8;
        static final int COUNT = 5, EVERY = 10, DELAY = 26;

        private record Comment(Vec3 at, Entity number, int lands) {}

        final List<Comment> comments = new ArrayList<>();

        Comments(ServerLevel l, Mob b) { super(l, b, 16, 8); }

        @Override
        boolean begin() {
            aim(target.position());
            pose(BossLook.Cast.THROW);
            warn("\"I have some MINOR comments.\" Keep walking!");
            sound(boss.position(), SoundEvents.VILLAGER_WORK_LIBRARIAN, 3f, 0.6f);
            return true;
        }

        @Override
        boolean tick(int t) {
            if (t % EVERY == 0 && t / EVERY < COUNT) {
                Vec3 at = onFloor(target.position());
                comments.add(new Comment(at, textProp(Component.literal((t / EVERY + 1) + ".").withStyle(ChatFormatting.RED, ChatFormatting.BOLD), at.add(0, 0.6, 0), 2.4f), t + DELAY));
                aim(at);
                sound(at, SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, 1.5f, 0.8f + t * 0.01f);
            }
            for (Comment c : List.copyOf(comments)) {
                if (t < c.lands) {
                    if ((c.lands - t) % 5 == 0) ring(c.at, RADIUS, RED);
                    continue;
                }
                comments.remove(c);
                drop(c.number);
                particle(ParticleTypes.EXPLOSION, c.at.x, c.at.y + 0.5, c.at.z, 2, 0.5, 0);
                sound(c.at, SoundEvents.GENERIC_EXPLODE.value(), 0.7f, 1.6f);
                for (LivingEntity v : near(c.at, RADIUS)) if (hit(v, 0.7)) tell(v, "📝 \"The authors should cite Reviewer 2 (2009, 2011, 2014).\"", ChatFormatting.RED);
            }
            return comments.isEmpty() && t / EVERY >= COUNT;
        }
    }

    /** The Promotor reminds you of the deadline. It is closing in: jump over it. */
    private static final class Deadline extends Move {
        static final double START = 8, SPEED = 0.2;
        static final int WARNING = 20;
        Vec3 spot;

        Deadline(ServerLevel l, Mob b) { super(l, b, 14, 9); }

        @Override
        boolean begin() {
            aim(target.position());
            spot = onFloor(target.position());
            pose(BossLook.Cast.POINT);
            warn("\"The deadline is closing in!\" Jump over the ring!");
            sound(spot, SoundEvents.BELL_BLOCK, 2f, 1f);
            return true;
        }

        @Override
        boolean tick(int t) {
            double r = Math.max(0.1, START - Math.max(0, t - WARNING) * SPEED);
            if (t % 2 == 0) ring(spot, r, t % 4 == 0 ? RED : ORANGE);
            if (t % 10 == 0) sound(spot, SoundEvents.NOTE_BLOCK_HAT.value(), 2f, 1f + t * 0.01f);
            if (t < WARNING) return false;
            for (LivingEntity v : near(spot, r + 0.45)) {
                if (flat(v.position().subtract(spot)) < r - 0.45 || !v.onGround() || !hitOnce(v, 1.6)) continue;
                effect(v, MobEffects.WEAKNESS, 3, 0);
                tell(v, "⏰ You missed the deadline.", ChatFormatting.RED);
            }
            return r <= 0.1;
        }
    }

    /** The Co-promotor comes straight from the airport, and lands right behind you. */
    private static final class LateFlight extends Move {
        static final double RADIUS = 2.6;
        static final int WARNING = 26, STRIKE = 26;
        Vec3 spot;

        LateFlight(ServerLevel l, Mob b) { super(l, b, 16, 9); }

        @Override
        boolean begin() {
            pose(BossLook.Cast.RAISE);
            warn("\"Sorry, my flight is landing NOW!\" Look behind you!");
            sound(boss.position(), SoundEvents.ELYTRA_FLYING, 1f, 1.5f);
            return true;
        }

        @Override
        boolean tick(int t) {
            if (t < WARNING) {
                particle(ParticleTypes.CLOUD, boss.getX(), boss.getY() + 0.3, boss.getZ(), 3, 0.4, 0.05);
                return false;
            }
            if (t == WARNING) {
                Vec3 behind = onFloor(target.position().subtract(Vec3.directionFromRotation(0, target.getYRot()).scale(1.6)));
                spot = isFree(behind, target.getY()) ? behind : onFloor(target.position());
                particle(ParticleTypes.LARGE_SMOKE, boss.getX(), boss.getY() + 1, boss.getZ(), 20, 0.4, 0.05);
                boss.setPos(spot.x, spot.y, spot.z);
                boss.resetFallDistance();
                aim(target.position());
                particle(ParticleTypes.CLOUD, spot.x, spot.y + 0.5, spot.z, 25, 0.6, 0.1);
                sound(spot, SoundEvents.PLAYER_TELEPORT, 2f, 0.9f);
                warn("Behind you! Out of the circle!");
            }
            if (t < WARNING + STRIKE) {
                if (t % 4 == 0) { ring(spot, RADIUS, RED); ring(spot, RADIUS / 2, RED); }
                return false;
            }
            if (t == WARNING + STRIKE) {
                pose(BossLook.Cast.NONE);
                sound(spot, SoundEvents.MACE_SMASH_GROUND, 1.5f, 1.2f);
                particle(ParticleTypes.CRIT, spot.x, spot.y + 0.4, spot.z, 25, 1.2, 0.3);
                for (LivingEntity v : near(spot, RADIUS)) if (hit(v, 1.6)) {
                    shove(v, v.position().subtract(spot), 0.7, 0.35);
                    tell(v, "🧳 Hit by hand luggage.", ChatFormatting.RED);
                }
            }
            return t >= WARNING + STRIKE + 14;
        }
    }

    /** The External Jury Member read all of it, and has questions. Three salvos; the second one goes through the gaps of the first. */
    private static final class Questions extends Move {
        static final double RANGE = 15, STEP = 24;
        static final int EVERY = 26, SALVOS = 3;
        final List<Missile> flying = new ArrayList<>();
        Vec3 dir;

        Questions(ServerLevel l, Mob b) { super(l, b, 13, 9); }

        @Override
        boolean begin() {
            dir = aim(target.position());
            pose(BossLook.Cast.POINT);
            warn("\"I have a question about page 4.\" Stand between the lines, they change!");
            sound(boss.position(), SoundEvents.VILLAGER_AMBIENT, 2f, 0.5f);
            return true;
        }

        /** Two lines to the side of you and one right at you, or the gaps in between. */
        private static List<Double> angles(int salvo) { return salvo % 2 == 0 ? List.of(-STEP, 0.0, STEP) : List.of(-STEP * 1.5, -STEP / 2, STEP / 2, STEP * 1.5); }

        @Override
        boolean tick(int t) {
            int salvo = t / EVERY, s = t % EVERY;
            if (salvo < SALVOS) {
                if (s % 5 == 0) for (double a : angles(salvo)) line(boss.position(), turn(dir, a), RANGE, RED);
                if (s == EVERY - 1) {
                    Vec3 mouth = boss.position().add(0, 1.1, 0);
                    for (double a : angles(salvo)) {
                        Vec3 d = turn(dir, a), at = mouth.add(d.scale(0.8));
                        flying.add(new Missile(textProp(Component.literal("?").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), at, 3f), at, d, RANGE));
                    }
                    sound(mouth, SoundEvents.VILLAGER_AMBIENT, 2f, 0.8f + salvo * 0.2f);
                }
            }
            for (Missile m : List.copyOf(flying)) {
                LivingEntity v = m.fly(this, 1, 0.4);
                if (v != null && hit(v, 0.9)) tell(v, "❓ \"This is more of a comment, really.\"", ChatFormatting.RED);
                if (!m.gone()) continue;
                drop(m.prop);
                flying.remove(m);
            }
            return salvo >= SALVOS && flying.isEmpty();
        }
    }
}
