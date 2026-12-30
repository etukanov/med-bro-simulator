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
 * The signature attacks of the call bosses (those of the examiners: {@link ExamMoves}), on top of what their mob does by itself. Each boss with a {@link BossLook} has one.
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

    static final int RED = 0xE02020, ORANGE = 0xFF8A1E, GREEN = 0x35C05A, YELLOW = 0xF2D23A, CYAN = 0x7FF0FF;

    /** The bosses of the Code Zwart buildings: below half health they wait only half as long between two attacks. */
    private static final Set<BossLook> ZWART = java.util.EnumSet.of(BossLook.NUMBER_743, BossLook.SHIPS_COOK, BossLook.CLERK_LOKET_4, BossLook.BARRIER, BossLook.GISCORRECTIE);

    /** On a Rood call and a Code Zwart a signature attack also poisons you. With these bosses that is Poison (textbooks, smoke, soup, red ink), with the others Wither. */
    private static final Set<BossLook> POISONS = java.util.EnumSet.of(BossLook.PROFESSOR_BOULPAEP, BossLook.PROFESSOR_BORON, BossLook.BURNS_UNIT_HEAD, BossLook.KERSTMAN, BossLook.SHIPS_COOK, BossLook.GISCORRECTIE);

    private static final Map<UUID, Fight> FIGHTS = new HashMap<>();
    /** Props that belong to a running attack; any other one is left over from a crash. */
    private static final Set<UUID> PROPS = new HashSet<>();
    private static final List<Entity> STRAY_PROPS = new ArrayList<>();

    private BossMoves() {}

    private static final class Fight {
        final Mob boss;
        final BossLook look;
        long next;
        int attacks;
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
            if (e instanceof Mob m && (m.entityTags().contains(Calls.BOSS_TAG) || m.entityTags().contains(Exams.TAG)) && m.getCustomName() != null) start(m, m.getCustomName().getString().replace("☠ ", ""));
        });
    }

    /** Gives a boss its look and its attack. Does nothing for a boss that has none. */
    static void start(Mob boss, String bossName) {
        BossLook look = BossLook.named(bossName);
        if (look == null) return;
        look.applyTo(boss);
        // Evokers run from players, but these directors stay and fight. Done here, because a reload brings the goal back.
        if (boss instanceof net.minecraft.world.entity.monster.illager.Evoker) boss.removeAllGoals(g -> g instanceof net.minecraft.world.entity.ai.goal.AvoidEntityGoal);
        boss.setNoAi(false);
        Fight old = FIGHTS.put(boss.getUUID(), new Fight(boss, look, boss.level().getGameTime() + FIRST));
        if (old != null && old.move != null) old.move.cleanUp();
    }

    /** True while the boss is busy with its attack. */
    static boolean isBusy(Mob boss) {
        Fight f = FIGHTS.get(boss.getUUID());
        return f != null && f.move != null;
    }

    /** What damage to this mob is multiplied by: more than 1 while a boss's attack has left it wide open (see {@link Move#weakness}). */
    public static float weakness(LivingEntity victim) {
        if (FIGHTS.isEmpty()) return 1;
        Fight f = FIGHTS.get(victim.getUUID());
        return f == null || f.move == null ? 1 : f.move.weakness();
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
                Site room = ZWART.contains(f.look) ? Calls.roomOf(f.boss) : null;
                if (room != null && f.attacks % (f.boss.getHealth() < f.boss.getMaxHealth() / 2 ? 2 : 3) == 1) {   // in turns with its own attack
                    Move m = new WholeRoom(level, f.boss, f.look, room.room());
                    f.attacks++;
                    if (m.begin()) {
                        f.move = m;
                        f.boss.setNoAi(true);
                        continue;
                    }
                }
                Move m = f.look == BossLook.MINISTER_OF_HEALTH ? ministerMove(f.attacks, level, f.boss) : move(f.look, level, f.boss);
                LivingEntity target = f.boss.getTarget();
                if (target == null || !canBeHit(target) || f.boss.distanceTo(target) > m.range || !f.boss.hasLineOfSight(target)) continue;
                if (f.look.isExaminer() && target.hasEffect(MobEffects.SLOWNESS)) continue;   // some examiners slow you down by themselves
                if (f.look.isJury() && !juryTurn(f, level)) continue;
                m.target = target;
                if (!m.begin()) {
                    f.next = level.getGameTime() + 20;
                    continue;
                }
                f.move = m;
                f.attacks++;
                if (m.rooted) f.boss.setNoAi(true);
            } else if (f.move.tick(f.move.t++)) {
                f.move.cleanUp();
                f.next = level.getGameTime() + (ZWART.contains(f.look) && f.boss.getHealth() < f.boss.getMaxHealth() / 2 ? f.move.pause / 2 : f.move.pause);
                f.move = null;
            }
        }
    }

    /**
     * What every boss of a Code Zwart building does in turns with its own attack: it jumps to a corner of its room and hits the whole room at once.
     * Running away doesn't help, and the room is locked. The only safe places are the green circles, which are always within a short walk for everybody.
     */
    private static final class WholeRoom extends Move {
        static final double RADIUS = 2.2, TIMES = 1.3;
        static final int WARNING = 110, REST = 40;
        /** How far everybody has to walk to a circle, at least and at most, in blocks. */
        static final int NEAREST = 5, FURTHEST = 14;
        private static final int GREEN_GLASS = 0x35FF6A;
        final List<net.minecraft.world.level.levelgen.structure.BoundingBox> room;
        final BossLook look;
        final List<Vec3> safe = new ArrayList<>();
        /** Where the floor is: that's where everything happens. */
        final List<BlockPos> ground = new ArrayList<>();

        WholeRoom(ServerLevel l, Mob b, BossLook look, List<net.minecraft.world.level.levelgen.structure.BoundingBox> room) {
            super(l, b, 64, 8);
            this.look = look;
            this.room = room;
        }

        private List<LivingEntity> inside() {
            List<LivingEntity> in = new ArrayList<>();
            for (var box : room) in.addAll(level.getEntitiesOfClass(LivingEntity.class, AABB.of(box).inflate(0, 1, 0), e -> mayHit(e) && !in.contains(e) && inRoom(e.blockPosition())));
            return in;
        }

        private boolean inRoom(BlockPos p) { return room.stream().anyMatch(b -> b.isInside(p)); }

        private boolean open(BlockPos p) {
            var shape = level.getBlockState(p).getCollisionShape(level, p);
            return shape.isEmpty() || shape.max(net.minecraft.core.Direction.Axis.Y) <= 0.51 && shape.max(net.minecraft.core.Direction.Axis.Y) >= 0;
        }

        private boolean canStand(BlockPos p) {
            if (!inRoom(p) || !open(p) || !level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()) return false;
            return !level.getFluidState(p).isEmpty() || !level.getBlockState(p.below()).getCollisionShape(level, p.below()).isEmpty();
        }

        /** Where your feet are when you stand here: on a carpet or half a block a bit higher or lower. */
        private Vec3 feet(BlockPos p) {
            var in = level.getBlockState(p).getCollisionShape(level, p);
            var under = level.getBlockState(p.below()).getCollisionShape(level, p.below());
            double up = !in.isEmpty() ? in.max(net.minecraft.core.Direction.Axis.Y) : under.isEmpty() ? 0 : under.max(net.minecraft.core.Direction.Axis.Y) - 1;
            return Vec3.atBottomCenterOf(p).add(0, up, 0);
        }

        /** Everywhere in the room you can walk to from here, and how many steps that is. */
        private Map<BlockPos, Integer> walk(BlockPos from) {
            Map<BlockPos, Integer> steps = new java.util.LinkedHashMap<>();
            BlockPos start = null;
            for (int dy = 0; dy >= -4 && start == null; dy--) if (canStand(from.offset(0, dy, 0))) start = from.offset(0, dy, 0);
            for (BlockPos p : BlockPos.betweenClosed(from.offset(-1, -1, -1), from.offset(1, 1, 1))) if (start == null && canStand(p)) start = p.immutable();
            if (start == null) return steps;
            java.util.ArrayDeque<BlockPos> todo = new java.util.ArrayDeque<>(List.of(start));
            steps.put(start, 0);
            while (!todo.isEmpty()) {
                BlockPos p = todo.poll();
                for (var d : net.minecraft.core.Direction.Plane.HORIZONTAL) for (int dy = 1; dy >= -3; dy--) {
                    BlockPos q = p.relative(d).above(dy);
                    if (!canStand(q)) continue;
                    if (dy == 1 && !open(p.above(2))) continue;
                    boolean clear = true;
                    for (int y = q.getY() + 1; y <= p.getY() + 1; y++) clear &= open(q.atY(y));
                    if (clear && steps.putIfAbsent(q, steps.get(p) + 1) == null) todo.add(q);
                    break;
                }
            }
            return steps;
        }

        /** Dry, and with floor on every side, at most this much higher or lower (benches). */
        private boolean fits(BlockPos p, Set<BlockPos> floor, int uneven) {
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                boolean found = false;
                for (int y = -uneven; y <= uneven; y++) found |= floor.contains(p.offset(x, y, z)) && level.getFluidState(p.offset(x, y, z)).isEmpty();
                if (!found) return false;
            }
            return true;
        }

        /** Adds a safe circle at a random place this far away: on a flat piece of floor if there is one, else wherever it fits. */
        private boolean circle(Map<BlockPos, Integer> steps, List<LivingEntity> players, int min, int max, double apart) {
            for (int uneven = 0; uneven <= 2; uneven++) if (circle(steps, players, min, max, apart, uneven)) return true;
            return false;
        }

        private boolean circle(Map<BlockPos, Integer> steps, List<LivingEntity> players, int min, int max, double apart, int uneven) {
            List<BlockPos> spots = new ArrayList<>();
            steps.forEach((p, n) -> {
                Vec3 at = Vec3.atBottomCenterOf(p);
                if (n >= min && n <= max && (uneven == 2 ? level.getFluidState(p).isEmpty() : fits(p, steps.keySet(), uneven)) && safe.stream().allMatch(s -> s.distanceTo(at) >= apart)
                        && (min == 0 || players.stream().allMatch(v -> flat(v.position().subtract(at)) > RADIUS + 0.5))) spots.add(p);
            });
            return !spots.isEmpty() && safe.add(feet(spots.get(level.getRandom().nextInt(spots.size()))));
        }

        @Override
        boolean begin() {
            List<LivingEntity> players = inside().stream().filter(v -> v instanceof ServerPlayer).toList();
            if (players.isEmpty()) return false;
            List<Map<BlockPos, Integer>> walks = players.stream().map(v -> walk(v.blockPosition())).toList();
            // One within reach of everybody, and then some more, so there is a choice.
            for (Map<BlockPos, Integer> w : walks) {
                if (w.entrySet().stream().anyMatch(e -> e.getValue() <= FURTHEST && safe.contains(feet(e.getKey())))) continue;
                if (!circle(w, players, NEAREST, FURTHEST, 0)) circle(w, players, 0, FURTHEST, 0);
            }
            if (safe.isEmpty()) return false;
            for (int i = safe.size(); i < 2 + Math.max(0, players.size() - 2) / 2; i++) circle(walks.get(level.getRandom().nextInt(walks.size())), players, NEAREST, FURTHEST, 6);
            Set<BlockPos> all = new HashSet<>();
            walks.forEach(w -> all.addAll(w.keySet()));
            ground.addAll(all);
            Vec3 corner = corner(all);
            if (corner != null) {
                puff();
                boss.stopRiding();
                boss.getNavigation().stop();
                boss.setDeltaMovement(Vec3.ZERO);
                boss.teleportTo(corner.x, corner.y, corner.z);
                boss.resetFallDistance();
                puff();
            }
            sound(boss.position(), SoundEvents.ENDERMAN_TELEPORT, 3f, 0.6f);
            sound(boss.position(), SoundEvents.RAID_HORN.value(), 6f, 0.8f);
            aim(safe.getFirst());
            pose(BossLook.Cast.RAISE);
            for (Vec3 s : safe) textProp(Component.literal("SAFE\n▼").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD), s.add(0, 2.6, 0), 2f);
            for (LivingEntity v : players) {
                ServerPlayer p = (ServerPlayer) v;
                p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket(3, 60, 10));
                p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(Component.literal("Get in a green circle!").withStyle(ChatFormatting.GREEN)));
                p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(Component.literal("⚠ THE WHOLE ROOM ⚠").withStyle(ChatFormatting.RED, ChatFormatting.BOLD)));
                p.sendSystemMessage(Component.literal("☠ " + boss.getName().getString().replace("☠ ", "") + ": " + line()).withStyle(ChatFormatting.DARK_PURPLE));
            }
            return true;
        }

        private String line() {
            return switch (look) {
                case NUMBER_743 -> "\"NOW SERVING: ALL NUMBERS. AT ONCE.\"";
                case SHIPS_COOK -> "\"All you can eat? ALL OF YOU WILL EAT!\"";
                case CLERK_LOKET_4 -> "\"Wrong form. Wrong floor. EVERYBODY: REFUSED!\"";
                case BARRIER -> "\"LEVEL -1 IS FULL. PLEASE LEAVE. YOU CAN'T.\"";
                default -> "\"The average was too high. Minus points for the WHOLE ROOM!\"";
            };
        }

        private void puff() { particle(ParticleTypes.PORTAL, boss.getX(), boss.getY() + 1, boss.getZ(), 60, 0.6, 0.6); }

        /** The corner furthest away from the safe circles where it fits. */
        private Vec3 corner(Set<BlockPos> floor) {
            int x0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, z0 = Integer.MAX_VALUE, z1 = Integer.MIN_VALUE;
            for (BlockPos p : floor) {
                x0 = Math.min(x0, p.getX());
                x1 = Math.max(x1, p.getX());
                z0 = Math.min(z0, p.getZ());
                z1 = Math.max(z1, p.getZ());
            }
            Vec3 best = null;
            double furthest = -1;
            for (int[] c : new int[][]{{x0, z0}, {x0, z1}, {x1, z0}, {x1, z1}}) {
                List<BlockPos> nearby = floor.stream().sorted(java.util.Comparator.comparingInt((BlockPos p) -> Math.abs(p.getX() - c[0]) + Math.abs(p.getZ() - c[1]))).toList();
                BlockPos spot = nearby.stream().limit(80).filter(p -> fits(p, floor, 0) && bossFits(p)).findFirst()   // not on a railing or a bench
                        .orElseGet(() -> nearby.stream().filter(this::bossFits).findFirst().orElse(null));
                if (spot == null) continue;
                Vec3 at = feet(spot);
                double away = safe.stream().mapToDouble(s -> s.distanceTo(at)).min().orElse(0);
                if (away > furthest) {
                    furthest = away;
                    best = at;
                }
            }
            return best;
        }

        private boolean bossFits(BlockPos p) {
            if (!level.getFluidState(p).isEmpty()) return false;
            Vec3 at = feet(p);
            return level.noCollision(boss, boss.getBoundingBox().move(at.subtract(boss.position())).deflate(0.01));
        }

        private boolean isSafe(LivingEntity v) { return safe.stream().anyMatch(s -> flat(v.position().subtract(s)) <= RADIUS + 0.3 && Math.abs(v.getY() - s.y) < 2.5); }

        @Override
        boolean tick(int t) {
            if (t < WARNING) {
                if (t % 4 == 0) for (Vec3 s : safe) {
                    ring(s, RADIUS, GREEN_GLASS);
                    for (double y = 0.4; y < 2.4; y += 0.4) dust(GREEN_GLASS, s.x, s.y + y, s.z);
                }
                // The floor turns red, more and more.
                for (int i = 0; i < 3 + t / 8; i++) {
                    BlockPos p = ground.get(level.getRandom().nextInt(ground.size()));
                    Vec3 at = Vec3.atBottomCenterOf(p);
                    if (safe.stream().allMatch(s -> flat(at.subtract(s)) > RADIUS + 0.5)) dust(RED, at.x, at.y + 0.2, at.z);
                }
                if (t % 20 == 10) {
                    Component left = Component.literal("⚠ Get in a green circle! " + ((WARNING - t) / 20)).withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD);
                    for (LivingEntity v : inside()) if (v instanceof ServerPlayer p) {
                        p.sendOverlayMessage(isSafe(v) ? Component.literal("✔ Safe. Stay here! " + ((WARNING - t) / 20)).withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD) : left);
                        level.playSound(null, v.blockPosition(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.HOSTILE, 1.5f, 0.7f + t / 100f);
                    }
                }
                return false;
            }
            if (t > WARNING) return t >= WARNING + REST;   // out of breath: come and get it
            pose(BossLook.Cast.SWING);
            for (int i = 0; i < Math.min(60, ground.size()); i++) {
                BlockPos p = ground.get(level.getRandom().nextInt(ground.size()));
                Vec3 at = Vec3.atBottomCenterOf(p);
                if (safe.stream().allMatch(s -> flat(at.subtract(s)) > RADIUS + 1)) particle(i % 3 == 0 ? ParticleTypes.EXPLOSION : ParticleTypes.LARGE_SMOKE, at.x, at.y + 0.6, at.z, 2, 0.4, 0.05);
            }
            for (LivingEntity v : inside()) {
                if (isSafe(v)) {
                    if (v instanceof ServerPlayer p) p.sendOverlayMessage(Component.literal("✔ Missed you.").withStyle(ChatFormatting.GREEN));
                    continue;
                }
                level.playSound(null, v.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2f, 0.7f);
                if (hit(v, TIMES) && v instanceof ServerPlayer p) p.sendOverlayMessage(Component.literal("✘ That was the whole room. The green circle wasn't.").withStyle(ChatFormatting.RED));
            }
            return false;
        }
    }

    /** The minister has three attacks and takes turns; below half health there is less time in between. */
    private static Move ministerMove(int turn, ServerLevel level, Mob boss) {
        int pause = boss.getHealth() < boss.getMaxHealth() / 2 ? 4 : 7;
        return switch (turn % 3) {
            case 0 -> new RibbonCutting(level, boss, pause);
            case 1 -> new SupplementCap(level, boss, pause);
            default -> new ReformPackage(level, boss, pause);
        };
    }

    /** No more attacks from this boss. */
    static void stop(Mob boss) {
        Fight f = FIGHTS.remove(boss.getUUID());
        if (f != null && f.move != null) f.move.cleanUp();
    }

    private static Move move(BossLook look, ServerLevel level, Mob boss) {
        return switch (look) {
            case HYPOCHONDRIAC -> new Sneeze(level, boss);
            case DRUNK_STUDENT -> new Stagger(level, boss);
            case CHIEF_RESIDENT -> new WardRound(level, boss);
            case ANGRY_MOTHER -> new Handbag(level, boss, "\"I KNOW THE HEAD OF DEPARTMENT!\"", MobEffects.WEAKNESS);
            case FEESTVARKEN -> new Handbag(level, boss, "\"BELLY FLOP!\"", MobEffects.NAUSEA);
            case HEAD_NURSE_GODELIEVE -> new IvPoles(level, boss);
            case BIG_PHARMA_REP -> new FreePens(level, boss);
            case MEDICAL_DIRECTOR -> new BudgetCuts(level, boss);
            case PROFESSOR_BOULPAEP -> new Chapter37(level, boss);
            case PROFESSOR_BORON -> new PopQuiz(level, boss);
            case ANATOMY_SKELETON -> new Volunteer(level, boss, Volunteer.SKELETON);
            case BOMMA_GERMAINE -> new Volunteer(level, boss, Volunteer.BOMMA);
            case PRIVATE_CLINIC_CEO -> new Invoices(level, boss);
            case BURNS_UNIT_HEAD -> new Sterilisation(level, boss);
            case CLOSED_WARD_NURSE -> new Hush(level, boss);
            case DECOMPRESSION_CHAMBER -> new DecompressionStop(level, boss);
            case BIG_PHARMA_CEO -> new PillWave(level, boss);
            case KERSTMAN -> new Presents(level, boss);
            case NUMBER_743 -> new Queue(level, boss);
            case SHIPS_COOK -> new SecondHelping(level, boss);
            case CLERK_LOKET_4 -> new Refused(level, boss);
            case BARRIER -> new BarrierSweep(level, boss);
            case GISCORRECTIE -> new GuessCorrection(level, boss);
            case LANDLORD -> new Indexation(level, boss);
            case BINGO_CALLER -> new BingoCall(level, boss);
            default -> ExamMoves.move(look, level, boss);
        };
    }

    /** The jury attacks one at a time, with a breather in between. */
    private static boolean juryTurn(Fight me, ServerLevel level) {
        for (Fight f : FIGHTS.values()) {
            if (f == me || !f.look.isJury() || f.boss.getTarget() != me.boss.getTarget()) continue;
            if (f.move != null) {
                me.next = level.getGameTime() + 50;
                return false;
            }
        }
        return true;
    }

    // ───────────────────────────── what they share ─────────────────────────────

    private static boolean canBeHit(Entity e) {
        return e.isAlive() && (e instanceof ServerPlayer p ? !p.isCreative() && !p.isSpectator() : e instanceof HelperEntity);
    }

    /** One attack, from warning to end. */
    abstract static class Move {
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

        /** Whether this attack may hit them: examiners only bother their own student. */
        boolean mayHit(Entity e) {
            BossLook look = BossLook.of(boss);
            return canBeHit(e) && (look == null || !look.isExaminer() || e == target);
        }

        /** Aims and warns. False: this is not a good moment, and then it must not have done anything yet. */
        abstract boolean begin();

        /** t counts from 0. True: done. */
        abstract boolean tick(int t);

        /** What damage to the boss is multiplied by right now. */
        float weakness() { return 1; }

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
            if (!v.hurtServer(level, level.damageSources().mobAttack(boss), (float) damage)) return false;
            if (boss.entityTags().contains(Calls.VENOM_TAG)) {
                if (POISONS.contains(BossLook.of(boss))) effect(v, MobEffects.POISON, 6, 1);
                else effect(v, MobEffects.WITHER, 5, 1);
            }
            return true;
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
                    e -> mayHit(e) && flat(e.position().subtract(center)) <= radius);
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

        /** True if somebody can stand here, on about the height of y. */
        boolean isFree(Vec3 v, double y) {
            BlockPos p = BlockPos.containing(v.x, v.y + 0.1, v.z);
            return Math.abs(v.y - y) <= 2 && level.getBlockState(p).getCollisionShape(level, p).isEmpty() && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty();
        }

        /** How far v is from the line through "from", counted to one side; negative on the other. */
        static double beside(Vec3 v, Vec3 from, Vec3 dir) { return (v.z - from.z) * dir.x - (v.x - from.x) * dir.z; }

        static double along(Vec3 v, Vec3 from, Vec3 dir) { return (v.x - from.x) * dir.x + (v.z - from.z) * dir.z; }

        Vec3 onFloor(Vec3 v) { return new Vec3(v.x, floor(v.x, v.y, v.z), v.z); }

        // props: vanilla display entities, moved by the attack and gone when it ends

        /** An item in the air. pitch: how far it is tipped over; its yaw follows the entity. */
        Entity itemProp(Item item, Vec3 at, float scale, float pitch) { return itemProp(item, at, new Vector3f(scale), pitch, 0); }

        Entity itemProp(Item item, Vec3 at, Vector3f scale, float pitch, float yaw) { return itemProp(new ItemStack(item), at, scale, pitch, yaw); }

        Entity itemProp(ItemStack item, Vec3 at, Vector3f scale, float pitch, float yaw) {
            CompoundTag tag = new CompoundTag();
            var ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
            tag.store("item", ItemStack.CODEC, ops, item);
            tag.store("transformation", com.mojang.math.Transformation.EXTENDED_CODEC, new com.mojang.math.Transformation(new Vector3f(),
                    new Quaternionf().rotationYXZ(-yaw * Mth.DEG_TO_RAD, pitch * Mth.DEG_TO_RAD, 0), scale, new Quaternionf()));
            CompoundTag light = new CompoundTag();   // always bright: some start inside the floor, or fight in the dark
            light.putInt("sky", 15);
            light.putInt("block", 15);
            tag.put("brightness", light);
            return prop(EntityTypes.ITEM_DISPLAY, tag, at);
        }

        /** An item that only exists to show one of our models. */
        static ItemStack model(String name) {
            ItemStack s = new ItemStack(Items.PAPER);
            s.set(net.minecraft.core.component.DataComponents.ITEM_MODEL, nl.hospimc.HospiMC.id(name));
            return s;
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

    static double flat(Vec3 v) { return Math.sqrt(v.x * v.x + v.z * v.z); }

    static double yaw(Vec3 dir) { return Math.toDegrees(Math.atan2(-dir.x, dir.z)); }

    static Vec3 turn(Vec3 dir, double degrees) { return dir.yRot((float) Math.toRadians(degrees)); }

    /** Something thrown in a straight line at chest height; it stops at walls. */
    static final class Missile {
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
                    e -> m.mayHit(e) && e.getBoundingBox().inflate(width - 0.3, 0.3, width - 0.3).clip(from, end).isPresent()
                            || m.mayHit(e) && e.getBoundingBox().inflate(width - 0.3, 0.3, width - 0.3).contains(from)).stream().findFirst().orElse(null);
            pos = to;
            left -= speed;
            if (hit != null) left = 0;
            prop.setPos(pos.x, pos.y, pos.z);
            return hit;
        }

        boolean gone() { return left <= 0; }
    }

    // ───────────────────────────── Kerstwacht ─────────────────────────────

    /** De Kerstman has something for everyone: three presents, one after the other, each on somebody's head. */
    private static final class Presents extends Move {
        static final double RANGE = 16, RADIUS = 2.3, TOP = 7;
        static final int WARNING = 20, FLIGHT = 24, BETWEEN = 16, COUNT = 3;
        private final Vec3[] spots = new Vec3[COUNT];
        private final Entity[] presents = new Entity[COUNT];
        private Vec3 from;

        Presents(ServerLevel l, Mob b) { super(l, b, 14, 9); }

        @Override
        boolean begin() {
            aim(target.position());
            from = boss.position().add(0, 2.2, 0);
            pose(BossLook.Cast.RAISE);
            warn("\"HO HO HO! Something for EVERYONE!\" Get out of the circles!");
            sound(boss.position(), SoundEvents.BELL_BLOCK, 2f, 1.2f);
            return true;
        }

        @Override
        boolean tick(int t) {
            boolean done = true;
            for (int i = 0; i < COUNT; i++) {
                int s = t - WARNING - i * BETWEEN;
                if (s < 0) { done = false; continue; }
                if (s == 0) launch(i);
                if (s > FLIGHT) continue;
                done = false;
                double f = s / (double) FLIGHT;
                Vec3 p = from.lerp(spots[i], f).add(0, Math.sin(f * Math.PI) * TOP, 0);
                presents[i].setPos(p.x, p.y + 0.4, p.z);
                if (s % 4 == 0) { ring(spots[i], RADIUS, RED); ring(spots[i], RADIUS / 2, GREEN); }
                if (s == FLIGHT) land(i);
            }
            return done;
        }

        private void launch(int i) {
            List<LivingEntity> around = near(boss.position(), RANGE);
            LivingEntity lucky = i == 0 && mayHit(target) || around.isEmpty() ? target : around.get(level.getRandom().nextInt(around.size()));
            spots[i] = onFloor(lucky.position());
            aim(spots[i]);
            presents[i] = itemProp(ModItems.KERSTCADEAU, from, 1.4f, 0);
            sound(from, SoundEvents.SNOWBALL_THROW, 2f, 0.6f);
        }

        private void land(int i) {
            Vec3 at = spots[i];
            drop(presents[i]);
            particle(ParticleTypes.EXPLOSION, at.x, at.y + 0.5, at.z, 2, 0.6, 0);
            particle(new ItemParticleOption(ParticleTypes.ITEM, ModItems.KERSTCADEAU), at.x, at.y + 0.5, at.z, 25, 0.6, 0.25);
            particle(ParticleTypes.SNOWFLAKE, at.x, at.y + 0.5, at.z, 25, 1, 0.1);
            sound(at, SoundEvents.GENERIC_EXPLODE.value(), 1.2f, 1.4f);
            for (LivingEntity v : near(at, RADIUS)) if (hit(v, 1.2)) {
                shove(v, v.position().subtract(at), 0.5, 0.35);
                effect(v, MobEffects.SLOWNESS, 3, 0);
                if (v instanceof ServerPlayer p) p.sendSystemMessage(Component.literal("🎁 You got socks. Again.").withStyle(ChatFormatting.RED));
            }
        }
    }

    // ───────────────────────────── the places without a call ─────────────────────────────

    /** The Landlord raises the rent in three steps, each wider than the one before. Get away from him. Every hit that lands makes the next one harder, see Kot. */
    private static final class Indexation extends Move {
        static final int WARNING = 24, STEP = 14;
        static final double[] RADIUS = {2.5, 4, 5.5};

        Indexation(ServerLevel l, Mob b) { super(l, b, 7, 9); }

        @Override
        boolean begin() {
            aim(target.position());
            pose(BossLook.Cast.RAISE);
            warn("\"INDEXATION!\" Three rises, each one wider. Back off!");
            sound(boss.position(), SoundEvents.VILLAGER_WORK_LIBRARIAN, 2f, 0.7f);
            return true;
        }

        @Override
        boolean tick(int t) {
            int step = (t - WARNING + STEP) / STEP;   // 0 while it warns, 1 when the first one lands
            if (step < RADIUS.length && t % 4 == 0) ring(boss.position(), RADIUS[step], step == 0 ? YELLOW : step == 1 ? ORANGE : RED);
            if (t < WARNING || (t - WARNING) % STEP != 0) return t > WARNING + STEP * RADIUS.length;
            int landed = (t - WARNING) / STEP;
            if (landed >= RADIUS.length) return true;
            Vec3 at = boss.position();
            sound(at, SoundEvents.ANVIL_LAND, 0.7f, 0.8f + landed * 0.3f);
            for (int i = 0; i < 40; i++) {
                double a = i * Math.PI / 20, r = RADIUS[landed] * (0.4 + 0.6 * level.getRandom().nextDouble());
                particle(new ItemParticleOption(ParticleTypes.ITEM, Items.PAPER), at.x + Math.cos(a) * r, at.y + 0.3, at.z + Math.sin(a) * r, 1, 0.1, 0.1);
            }
            for (LivingEntity v : near(at, RADIUS[landed])) if (hit(v, 1.1)) shove(v, v.position().subtract(at), 0.5, 0.25);
            return false;
        }
    }

    /** The Bingo Caller reads a number: that square of the card lights up, and two seconds later it blows up. Below half health he reads two at a time. */
    private static final class BingoCall extends Move {
        static final int FUSE = 40;
        private final List<Integer> squares = new ArrayList<>();
        private Rusthuis hall;

        BingoCall(ServerLevel l, Mob b) {
            super(l, b, 24, 3);
            rooted = false;
        }

        @Override
        boolean begin() {
            hall = Places.bingoOf(boss);
            if (hall == null) return false;
            int at = hall.squareAt(target), count = at < 0 || boss.getHealth() < boss.getMaxHealth() / 2 ? 2 : 1;
            if (at >= 0) squares.add(at);
            while (squares.size() < count) {
                int s = level.getRandom().nextInt(Rusthuis.SIZE * Rusthuis.SIZE);
                if (!squares.contains(s)) squares.add(s);
            }
            pose(BossLook.Cast.POINT);
            warn("\"" + String.join("! And ", squares.stream().map(hall::name).toList()) + "!\" Get off the lit square!");
            for (int s : squares) {
                hall.light(s);
                sound(hall.middle(s), SoundEvents.NOTE_BLOCK_BELL.value(), 2f, 0.7f + s % 5 * 0.15f);
            }
            return true;
        }

        @Override
        boolean tick(int t) {
            if (t < FUSE) {
                if (t % 5 == 0) for (int s : squares) {
                    Vec3 c = hall.middle(s);
                    for (double d = -1; d < 1; d += 0.25) {
                        int color = t < FUSE / 2 ? YELLOW : RED;
                        dust(color, c.x + d, c.y + 0.15, c.z - 1);
                        dust(color, c.x + 1, c.y + 0.15, c.z + d);
                        dust(color, c.x - d, c.y + 0.15, c.z + 1);
                        dust(color, c.x - 1, c.y + 0.15, c.z - d);
                    }
                    if (t % 10 == 0) sound(c, SoundEvents.NOTE_BLOCK_HAT.value(), 1.5f, 1 + t / (float) FUSE);
                }
                return false;
            }
            List<ServerPlayer> inside = level.players().stream().filter(p -> p.isAlive() && hall.inHall(p)).toList();
            for (int s : squares) {
                Vec3 c = hall.middle(s);
                particle(ParticleTypes.EXPLOSION, c.x, c.y + 0.5, c.z, 3, 0.7, 0);
                particle(ParticleTypes.LAVA, c.x, c.y + 0.3, c.z, 12, 0.7, 0);
                sound(c, SoundEvents.GENERIC_EXPLODE.value(), 1.2f, 1.3f);
                for (LivingEntity v : near(c, 2)) if (hall.squareAt(v) == s && hitOnce(v, 1.6)) shove(v, v.position().subtract(c), 0.4, 0.45);
                hall.mark(s, inside);
            }
            return true;
        }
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
    /** Het Feestvarken does the same without a handbag. */
    private static final class Handbag extends Move {
        static final double RADIUS = 2.7;
        static final int WARNING = 24, FLIGHT = 12, REST = 14;
        final String shout;
        final Holder<MobEffect> after;
        Vec3 from, to;

        Handbag(ServerLevel l, Mob b, String shout, Holder<MobEffect> after) {
            super(l, b, 13, 9);
            this.shout = shout;
            this.after = after;
        }

        @Override
        boolean begin() {
            to = onFloor(target.position());
            aim(to);
            pose(BossLook.Cast.RAISE);
            warn(shout + " Get out of the circle!");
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
                    effect(v, after, 5, 0);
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

    /** Frank Vandenbroucke opens a new wing: two ribbons, one after the other. Whoever stands on one is part of the ceremony. */
    private static final class RibbonCutting extends Move {
        static final double LENGTH = 13, HALF_WIDTH = 1.3;
        static final int WARNING = 28, SECOND = 20;
        Vec3 from, dir;

        RibbonCutting(ServerLevel l, Mob b, int pause) { super(l, b, 11, pause); }

        @Override
        boolean begin() {
            roll();
            warn("\"I now declare this wing... OPEN!\" Get off the ribbon!");
            return true;
        }

        private void roll() {
            from = boss.position();
            dir = aim(target.position());
            pose(BossLook.Cast.RAISE);
            sound(from, SoundEvents.NOTE_BLOCK_BELL.value(), 2f, 0.8f);
        }

        @Override
        boolean tick(int t) {
            boolean first = t <= WARNING;
            int s = first ? t : t - WARNING - 1, wait = first ? WARNING : SECOND;
            if (!first && s == 0) {
                if (!canBeHit(target)) return true;
                roll();
            }
            if (s < wait) {
                if (s % 4 == 0) for (int side = -1; side <= 1; side++) line(from.add(-dir.z * side * HALF_WIDTH, 0, dir.x * side * HALF_WIDTH), dir, LENGTH, RED);
                return false;
            }
            pose(BossLook.Cast.SWING);
            sound(from.add(dir.scale(3)), SoundEvents.SHEEP_SHEAR, 3f, 0.5f);
            for (double d = 1; d < LENGTH; d++) {
                Vec3 at = from.add(dir.scale(d));
                particle(ParticleTypes.SWEEP_ATTACK, at.x, floor(at.x, at.y, at.z) + 0.8, at.z, 1, 0, 0);
            }
            for (LivingEntity v : near(from, LENGTH)) {
                double along = along(v.position(), from, dir);
                if (along < 0 || Math.abs(beside(v.position(), from, dir)) > HALF_WIDTH + 0.2 || !boss.hasLineOfSight(v)) continue;
                if (!hit(v, 1.3)) continue;
                shove(v, dir, 0.6, 0.35);
                effect(v, MobEffects.WEAKNESS, 4, 0);
            }
            return t >= WARNING + 1 + SECOND;
        }
    }

    /** Frank Vandenbroucke caps the supplements: a ceiling comes down around him. Get out from under it, or make yourself small (sneak). */
    private static final class SupplementCap extends Move {
        static final double HALF = 6, HIGH = 6, LOW = 1.55;
        static final int WARNING = 40, STAYS = 12;
        Vec3 center;
        Entity cap, label;

        SupplementCap(ServerLevel l, Mob b, int pause) { super(l, b, 8, pause); }

        @Override
        boolean begin() {
            aim(target.position());
            center = boss.position();
            pose(BossLook.Cast.RAISE);
            warn("\"Supplements are CAPPED now.\" Get out, or sneak!");
            sound(center, SoundEvents.PISTON_EXTEND, 2f, 0.5f);
            cap = itemProp(Items.SMOOTH_QUARTZ_SLAB, center.add(0, HIGH, 0), new Vector3f((float) HALF * 2, 0.6f, (float) HALF * 2), 0, 0);
            label = textProp(Component.literal("MAXIMUM").withStyle(ChatFormatting.RED, ChatFormatting.BOLD), center.add(0, HIGH + 0.6, 0), 4);
            return true;
        }

        @Override
        boolean tick(int t) {
            double y = Math.max(LOW, HIGH - (HIGH - LOW) * t / WARNING);
            cap.setPos(center.x, center.y + y, center.z);
            label.setPos(center.x, center.y + y + 0.6, center.z);
            if (t < WARNING) {
                if (t % 5 == 0) {
                    for (int side = -1; side <= 1; side += 2) {
                        line(center.add(-HALF, 0, side * HALF), new Vec3(1, 0, 0), HALF * 2, RED);
                        line(center.add(side * HALF, 0, -HALF), new Vec3(0, 0, 1), HALF * 2, RED);
                    }
                    sound(center, SoundEvents.NOTE_BLOCK_BASS.value(), 1.5f, 1.2f - t * 0.015f);
                }
                return false;
            }
            if (t == WARNING) {
                pose(BossLook.Cast.SWING);
                sound(center, SoundEvents.ANVIL_LAND, 1.5f, 0.6f);
            }
            for (LivingEntity v : near(center, HALF * 1.5)) {
                Vec3 d = v.position().subtract(center);
                if (Math.abs(d.x) > HALF || Math.abs(d.z) > HALF || v.isCrouching() || !hitOnce(v, 1.4)) continue;
                effect(v, MobEffects.SLOWNESS, 3, 1);
                if (v instanceof ServerPlayer p) p.sendOverlayMessage(Component.literal("📉 You have been capped.").withStyle(ChatFormatting.RED));
            }
            return t >= WARNING + STAYS;
        }
    }

    /** Frank Vandenbroucke presents the reforms, all of them at once: files rain down on the marked spots. */
    private static final class ReformPackage extends Move {
        static final double RADIUS = 1.7, HEIGHT = 9;
        static final int ROUNDS = 4, BETWEEN = 16, WARNING = 26, FALL = 8;

        private record File(Vec3 spot, int lands, Entity prop) {}

        final List<File> files = new ArrayList<>();

        ReformPackage(ServerLevel l, Mob b, int pause) { super(l, b, 14, pause); }

        @Override
        boolean begin() {
            aim(target.position());
            pose(BossLook.Cast.RAISE);
            warn("\"Just a few small reforms.\" Off the marked spots!");
            sound(boss.position(), SoundEvents.BOOK_PAGE_TURN.value(), 2f, 0.6f);
            return true;
        }

        private void announce(Vec3 at, int t) {
            Vec3 spot = onFloor(at);
            files.add(new File(spot, t + WARNING, itemProp(Items.WRITTEN_BOOK, spot.add(0, HEIGHT, 0), 2.6f, 90)));
        }

        @Override
        boolean tick(int t) {
            if (t % BETWEEN == 0 && t / BETWEEN < ROUNDS) {
                for (LivingEntity v : near(boss.position(), range)) if (v instanceof ServerPlayer || v == target) announce(v.position(), t);
                for (int i = 0; i < 2; i++) announce(boss.position().add(turn(new Vec3(1, 0, 0), level.getRandom().nextInt(360)).scale(2 + level.getRandom().nextDouble() * 5)), t);
                sound(boss.position(), SoundEvents.BOOK_PAGE_TURN.value(), 2f, 0.8f);
            }
            for (File f : List.copyOf(files)) {
                int left = f.lands - t;
                if (left % 5 == 0) ring(f.spot, RADIUS, left <= FALL ? RED : ORANGE);
                if (left > FALL) continue;
                f.prop.setPos(f.spot.x, f.spot.y + 0.3 + (HEIGHT - 0.3) * Math.max(0, left) / FALL, f.spot.z);
                if (left > 0) continue;
                for (LivingEntity v : near(f.spot, RADIUS + 0.2)) if (hit(v, 0.9)) effect(v, MobEffects.SLOWNESS, 2, 0);
                sound(f.spot, SoundEvents.GENERIC_BIG_FALL, 1.5f, 0.7f);
                particle(new ItemParticleOption(ParticleTypes.ITEM, Items.PAPER), f.spot.x, f.spot.y + 0.5, f.spot.z, 14, 0.7, 0.15);
                drop(f.prop);
                files.remove(f);
            }
            return files.isEmpty() && t >= ROUNDS * BETWEEN;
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
            if (!isFree(yes, target.getY()) || !isFree(no, target.getY())) return false;   // no answers in a ravine or inside a wall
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

    // ───────────────────────────── special calls and Code Zwart ─────────────────────────────

    /** The Skelet van de anatomieles needs a volunteer. The circle follows you, stops, and that is where all 206 bones come down. */
    private static final class Volunteer extends Move {
        static final double RADIUS = 3.2;
        static final int FOLLOW = 40, STRIKE = 26, REST = 16;
        /** Who does it: what they shout, the crumbs they leave, and what is left of you. */
        record Style(String shout, Item crumbs, SoundEvent start, SoundEvent arrive, SoundEvent strike, Holder<MobEffect> after, String hitLine) {}
        static final Style SKELETON = new Style("\"I need a VOLUNTEER. You there!\"", Items.BONE, SoundEvents.SKELETON_AMBIENT, SoundEvents.SKELETON_HORSE_AMBIENT, SoundEvents.SKELETON_DEATH,
                MobEffects.WITHER, "🦴 You are now a teaching aid.");
        static final Style BOMMA = new Style("\"Come here, give bomma a KISS!\"", Items.COOKIE, SoundEvents.WITCH_AMBIENT, SoundEvents.WITCH_CELEBRATE, SoundEvents.WITCH_HURT,
                MobEffects.SLOWNESS, "💋 She says you've lost weight. You have: about eight hearts.");
        final Style style;
        Vec3 spot;

        Volunteer(ServerLevel l, Mob b, Style style) {
            super(l, b, 24, 8);
            this.style = style;
        }

        @Override
        boolean begin() {
            aim(target.position());
            spot = onFloor(target.position());
            pose(BossLook.Cast.SPREAD);
            warn(style.shout + " Run when the circle stops!");
            sound(boss.position(), style.start, 3f, 0.5f);
            return true;
        }

        @Override
        boolean tick(int t) {
            if (t < FOLLOW) {
                if (!target.isAlive() || target.level() != level || target.distanceToSqr(boss) > 40 * 40) return true;   // skipped class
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
                particle(new ItemParticleOption(ParticleTypes.ITEM, style.crumbs), to.x, to.y + 1, to.z, 30, 0.5, 0.1);
                pose(BossLook.Cast.RAISE);
                warn("NOW!");
                sound(spot, style.arrive, 2f, 1.4f);
            }
            if (t < FOLLOW + STRIKE) {
                if (t % 4 == 0) { ring(spot, RADIUS, RED); ring(spot, RADIUS / 2, RED); }
                return false;
            }
            if (t == FOLLOW + STRIKE) {
                pose(BossLook.Cast.NONE);
                boss.swing(net.minecraft.world.InteractionHand.MAIN_HAND, boss.getMainHandItem().getInteractAnimation(), true);
                sound(spot, SoundEvents.PLAYER_ATTACK_SWEEP, 3f, 0.5f);
                sound(spot, style.strike, 3f, 0.6f);
                for (int i = 0; i < 16; i++) {
                    double a = i * Math.PI / 8;
                    particle(ParticleTypes.SWEEP_ATTACK, spot.x + Math.cos(a) * 2.4, spot.y + 1, spot.z + Math.sin(a) * 2.4, 1, 0, 0);
                    particle(new ItemParticleOption(ParticleTypes.ITEM, style.crumbs), spot.x + Math.cos(a) * 2, spot.y + 0.8, spot.z + Math.sin(a) * 2, 5, 0.4, 0.2);
                }
                for (LivingEntity v : near(spot, RADIUS)) if (hit(v, 1.5)) {
                    effect(v, style.after, 4, 1);
                    if (v instanceof ServerPlayer p) p.sendOverlayMessage(Component.literal(style.hitLine).withStyle(ChatFormatting.RED));
                    shove(v, v.position().subtract(spot), 0.5, 0.3);
                }
            }
            return t >= FOLLOW + STRIKE + REST;
        }
    }

    /** The CEO of the Private Clinic sends two invoices after you. They are a little slower than you are, and expire after a while. */
    private static final class Invoices extends Move {
        static final double SPEED = 0.17;
        static final int WARNING = 24, VALID = 95;
        final List<Entity> invoices = new ArrayList<>();

        Invoices(ServerLevel l, Mob b) { super(l, b, 16, 9); }

        @Override
        boolean begin() {
            aim(target.position());
            pose(BossLook.Cast.THROW);
            warn("\"You haven't paid yet.\" Keep walking, the invoices follow you!");
            sound(boss.position(), SoundEvents.VILLAGER_TRADE, 2f, 0.7f);
            return true;
        }

        @Override
        boolean tick(int t) {
            if (t < WARNING) return false;
            if (t == WARNING) {
                Vec3 dir = aim(target.position());
                for (int side = -1; side <= 1; side += 2) invoices.add(itemProp(Items.PAPER, boss.position().add(turn(dir, side * 50).scale(1.6)).add(0, 1, 0), 1.8f, 60));
                pose(BossLook.Cast.POINT);
                sound(boss.position(), SoundEvents.BOOK_PAGE_TURN.value(), 2f, 0.6f);
            }
            for (Entity bill : List.copyOf(invoices)) {
                Vec3 at = bill.position(), d = target.position().add(0, 1, 0).subtract(at);
                Vec3 to = at.add(d.lengthSqr() < 0.01 ? Vec3.ZERO : d.normalize().scale(SPEED));
                boolean torn = level.clip(new ClipContext(at, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, boss)).getType() != HitResult.Type.MISS;
                bill.setPos(to.x, to.y, to.z);
                bill.setYRot(t * 12);
                if (t % 2 == 0) dust(RED, to.x, to.y - 0.3, to.z);
                LivingEntity v = level.getEntitiesOfClass(LivingEntity.class, new AABB(to, to).inflate(0.45), this::mayHit).stream().findFirst().orElse(null);
                if (v != null && hit(v, 1.2)) {
                    effect(v, MobEffects.WEAKNESS, 4, 0);
                    if (v instanceof ServerPlayer p) p.sendOverlayMessage(Component.literal("🧾 Invoiced. The supplement hurts the most.").withStyle(ChatFormatting.RED));
                }
                if (v == null && !torn && t < WARNING + VALID) continue;
                particle(new ItemParticleOption(ParticleTypes.ITEM, Items.PAPER), to.x, to.y, to.z, 12, 0.3, 0.1);
                sound(to, SoundEvents.BOOK_PAGE_TURN.value(), 1.5f, 1.4f);
                drop(bill);
                invoices.remove(bill);
            }
            return invoices.isEmpty() || !target.isAlive() || target.level() != level;
        }
    }

    /** The Head of the Burns Unit sterilises the room: four jets of fire that turn around. Walk along with them, or stay out of reach. */
    private static final class Sterilisation extends Move {
        static final double REACH = 7, DEGREES = 1.7;
        static final int WARNING = 28, TURNING = 52, JETS = 4;
        Vec3 dir;
        boolean clockwise;
        final Map<UUID, Integer> burnt = new HashMap<>();

        Sterilisation(ServerLevel l, Mob b) { super(l, b, 7, 8); }

        @Override
        boolean begin() {
            dir = turn(aim(target.position()), 45);   // you start between two of them
            clockwise = level.getRandom().nextBoolean();
            pose(BossLook.Cast.SPREAD);
            warn("\"We're going to sterilise this.\" Walk along with the flames!");
            sound(boss.position(), SoundEvents.FIRECHARGE_USE, 2f, 0.6f);
            return true;
        }

        @Override
        boolean tick(int t) {
            Vec3 c = boss.position();
            if (t < WARNING) {
                if (t % 5 == 0) for (int i = 0; i < JETS; i++) {
                    line(c, turn(dir, i * 90), REACH, ORANGE);
                    // Which way it will turn.
                    line(c.add(turn(dir, i * 90).scale(REACH - 1)), turn(dir, i * 90 + (clockwise ? -90 : 90)), 2.5, YELLOW);
                }
                return false;
            }
            dir = turn(dir, clockwise ? -DEGREES : DEGREES);
            face(yaw(dir));
            for (int i = 0; i < JETS; i++) {
                Vec3 jet = turn(dir, i * 90);
                if (t % 2 == 0) for (double d = 0.8; d < REACH; d += 0.6) particle(ParticleTypes.FLAME, c.x + jet.x * d, c.y + 0.6, c.z + jet.z * d, 2, 0.12, 0.01);
                for (LivingEntity v : near(c, REACH)) {
                    double far = along(v.position(), c, jet);
                    if (far < 0.4 || Math.abs(beside(v.position(), c, jet)) > 0.65 || t < burnt.getOrDefault(v.getUUID(), 0)) continue;
                    burnt.put(v.getUUID(), t + 20);
                    if (hit(v, 1)) v.igniteForSeconds(3);
                }
            }
            if (t % 8 == 0) sound(c, SoundEvents.BLAZE_SHOOT.value(), 1f, 0.7f);
            return t >= WARNING + TURNING;
        }
    }

    /** The Head Nurse of the Closed Ward wants SILENCE. The wave only finds those who don't crouch. */
    private static final class Hush extends Move {
        static final double REACH = 17, SPEED = 0.7;
        static final int WARNING = 44;

        Hush(ServerLevel l, Mob b) { super(l, b, 14, 9); }

        @Override
        boolean begin() {
            aim(target.position());
            pose(BossLook.Cast.HUSH);
            warn("\"SHHHHHH.\" Crouch, and stay down!");
            sound(boss.position(), SoundEvents.WARDEN_LISTENING_ANGRY, 3f, 0.7f);
            return true;
        }

        @Override
        boolean tick(int t) {
            Vec3 c = boss.position();
            if (t < WARNING) {
                if (t % 11 == 0) { ring(c, 1.5 + t * 0.03, CYAN); sound(c, SoundEvents.WARDEN_HEARTBEAT, 3f, 0.8f); }
                if (t == 22) warn("CROUCH!");
                return false;
            }
            if (t == WARNING) {
                pose(BossLook.Cast.SPREAD);
                sound(c, SoundEvents.WARDEN_SONIC_BOOM, 2f, 0.6f);
            }
            double r = 1 + (t - WARNING) * SPEED;
            ring(c, r, CYAN);
            for (LivingEntity v : near(c, r + SPEED / 2)) {
                if (!(v instanceof ServerPlayer p) || flat(v.position().subtract(c)) < r - SPEED * 1.5 || p.isShiftKeyDown()) continue;   // helpers know the rules of the ward
                if (!hitOnce(p, 0.6)) continue;
                shove(p, p.position().subtract(c), 0.9, 0.35);
                effect(p, MobEffects.SLOWNESS, 3, 1);
                p.sendSystemMessage(Component.literal("🤫 She heard you.").withStyle(ChatFormatting.DARK_AQUA));
            }
            return r >= REACH;
        }
    }

    /** The Decompression Chamber calls a decompression stop: whoever moves before it is over gets the bends. */
    private static final class DecompressionStop extends Move {
        static final double REACH = 18, SLACK = 1.4;
        static final int WARNING = 40, STOP = 50;
        /** Where everybody was when the bell rang, and where they were a tick ago. */
        final Map<UUID, Vec3> divers = new HashMap<>(), before = new HashMap<>();

        DecompressionStop(ServerLevel l, Mob b) { super(l, b, 16, 9); }

        @Override
        boolean begin() {
            pose(BossLook.Cast.POINT);
            warn("DECOMPRESSION STOP. Hold still when the bell rings!");
            sound(boss.position(), SoundEvents.CONDUIT_ACTIVATE, 3f, 0.6f);
            return true;
        }

        @Override
        boolean tick(int t) {
            Vec3 c = boss.position().add(0, 1, 0);
            particle(ParticleTypes.BUBBLE, c.x, c.y + 1, c.z, 6, 1, 0.1);
            if (t < WARNING) return false;
            if (t == WARNING) {
                for (ServerPlayer p : level.players()) if (mayHit(p) && p.distanceToSqr(boss) < REACH * REACH) divers.put(p.getUUID(), p.position());
                sound(c, SoundEvents.BELL_BLOCK, 4f, 0.8f);
            }
            if ((t - WARNING) % 10 == 0) warn("DON'T MOVE! " + (int) Math.ceil((WARNING + STOP - t) / 20.0));
            for (UUID id : List.copyOf(divers.keySet())) {
                if (!(level.getPlayerByUUID(id) instanceof ServerPlayer p) || !mayHit(p)) {
                    divers.remove(id);
                    continue;
                }
                Vec3 moved = p.position().subtract(before.getOrDefault(id, p.position()));
                before.put(id, p.position());
                if (p.hurtTime > 0) divers.computeIfPresent(id, (k, at) -> at.add(moved));   // knocked away, not their fault
                Vec3 at = divers.get(id), d = p.position().subtract(at);
                if (t % 4 == 0) for (int i = 0; i < 16; i++) dust(CYAN, at.x + Math.cos(i * Math.PI / 8) * SLACK, p.getY() + 0.3, at.z + Math.sin(i * Math.PI / 8) * SLACK);
                if (flat(d) < SLACK && d.y < SLACK) continue;   // sinking is fine
                divers.remove(id);
                if (hit(p, 1.6)) effect(p, MobEffects.NAUSEA, 5, 0);
                particle(ParticleTypes.BUBBLE_POP, p.getX(), p.getY() + 1, p.getZ(), 40, 0.5, 0.2);
                sound(p.position(), SoundEvents.GENERIC_EXPLODE.value(), 1f, 1.6f);
                p.sendSystemMessage(Component.literal("🫧 You came up too fast. That's the bends.").withStyle(ChatFormatting.AQUA));
            }
            return t >= WARNING + STOP;
        }
    }

    /** The Big Pharma CEO opens the bottle: two waves of pills, each with one gap to stand in. */
    private static final class PillWave extends Move {
        static final double WIDTH = 7.5, GAP = 1.7, SPEED = 0.35, LENGTH = 18;
        static final int WARNING = 40, BETWEEN = 36;
        Vec3 from, dir;
        final double[] gap = new double[2];
        final List<List<Entity>> pills = List.of(new ArrayList<>(), new ArrayList<>());
        final List<Set<UUID>> overdosed = List.of(new HashSet<>(), new HashSet<>());

        PillWave(ServerLevel l, Mob b) { super(l, b, 13, 8); }

        @Override
        boolean begin() {
            dir = aim(target.position());
            from = boss.position();
            int side = level.getRandom().nextBoolean() ? 1 : -1;
            gap[0] = side * (1.8 + level.getRandom().nextDouble() * 1.4);
            gap[1] = -side * (1 + level.getRandom().nextDouble() * 1.4);
            pose(BossLook.Cast.RAISE);
            warn("\"One pill three times a day? Take them ALL.\" Stand between the green lines!");
            sound(from, SoundEvents.RAVAGER_ROAR, 1.5f, 1.3f);
            return true;
        }

        private Vec3 point(double along, double beside) { return from.add(dir.scale(along)).add(-dir.z * beside, 0, dir.x * beside); }

        @Override
        boolean tick(int t) {
            boolean busy = false;
            for (int i = 0; i < 2; i++) {
                int s = t - WARNING - i * BETWEEN;
                double at = 1.5 + s * SPEED;
                if (at > LENGTH) {
                    for (Entity pill : List.copyOf(pills.get(i))) drop(pill);
                    pills.get(i).clear();
                    continue;
                }
                busy = true;
                if (s < -BETWEEN && i == 1) continue;   // one gap at a time
                if (t % 5 == 0) for (int side = -1; side <= 1; side += 2) line(point(Math.max(0, at), gap[i] + side * GAP), dir, LENGTH - Math.max(0, at), GREEN);
                if (s < 0) {
                    if (i == 0 && t % 5 == 0) for (double b = -WIDTH; b <= WIDTH; b += 0.5) if (Math.abs(b - gap[i]) > GAP) {
                        Vec3 p = point(1.5, b);
                        dust(RED, p.x, floor(p.x, p.y, p.z) + 0.15, p.z);
                    }
                    continue;
                }
                if (s == 0) {
                    for (double b = -WIDTH; b <= WIDTH; b++) if (Math.abs(b - gap[i]) > GAP) pills.get(i).add(itemProp(ModItems.PILL_STRIP, point(1.5, b).add(0, 0.8, 0), 1.3f, 0));
                    sound(from, SoundEvents.CROSSBOW_SHOOT, 2f, 0.5f);
                }
                int k = 0;
                for (double b = -WIDTH; b <= WIDTH; b++) if (Math.abs(b - gap[i]) > GAP) {
                    Vec3 p = onFloor(point(at, b));
                    Entity pill = pills.get(i).get(k++);
                    pill.setPos(p.x, p.y + 0.8 + Math.sin(s * 0.6 + b) * 0.35, p.z);
                    pill.setYRot(s * 25);
                    if (t % 2 == 0) dust(k % 2 == 0 ? RED : 0xF4F4F0, p.x, p.y + 0.3, p.z);
                }
                for (LivingEntity v : near(from, LENGTH + 1)) {
                    double lateral = beside(v.position(), from, dir);
                    if (Math.abs(along(v.position(), from, dir) - at) > 0.6 || Math.abs(lateral) > WIDTH + 0.5 || Math.abs(lateral - gap[i]) < GAP || !overdosed.get(i).add(v.getUUID())) continue;
                    if (!hit(v, 1.1)) continue;
                    shove(v, dir, 0.6, 0.3);
                    effect(v, level.getRandom().nextBoolean() ? MobEffects.NAUSEA : MobEffects.SLOWNESS, 4, 0);
                    if (v instanceof ServerPlayer p) p.sendOverlayMessage(Component.literal("💊 Side effects may include: this.").withStyle(ChatFormatting.RED));
                }
            }
            return !busy;
        }
    }

    /** Number 743 has seniority: three rows of waiting patients shuffle across the room, each with one gap in the queue. */
    private static final class Queue extends Move {
        static final double WIDTH = 7, STEP = 1.4, GAP = 1.6, SPEED = 0.2, LENGTH = 15;
        static final int WARNING = 45, BETWEEN = 34, ROWS = 3;
        Vec3 from, dir;
        final double[] gap = new double[ROWS];
        final List<List<Entity>> rows = new ArrayList<>();
        final List<Set<UUID>> trampled = new ArrayList<>();

        Queue(ServerLevel l, Mob b) { super(l, b, 13, 9); }

        @Override
        boolean begin() {
            dir = aim(target.position());
            from = boss.position();
            int side = level.getRandom().nextBoolean() ? 1 : -1;
            for (int i = 0; i < ROWS; i++) {
                gap[i] = side * (1 + level.getRandom().nextDouble() * 1.8);
                side = -side;
                rows.add(new ArrayList<>());
                trampled.add(new HashSet<>());
            }
            pose(BossLook.Cast.POINT);
            warn("\"I was here FIRST!\" The queue is coming: stand in the gap, between the green lines!");
            sound(from, SoundEvents.NOTE_BLOCK_BELL.value(), 2f, 0.7f);
            sound(from, SoundEvents.VILLAGER_NO, 2f, 0.5f);
            return true;
        }

        private Vec3 point(double along, double beside) { return from.add(dir.scale(along)).add(-dir.z * beside, 0, dir.x * beside); }

        @Override
        boolean tick(int t) {
            boolean busy = false;
            for (int i = 0; i < ROWS; i++) {
                int s = t - WARNING - i * BETWEEN;
                double at = 1.5 + s * SPEED;
                List<Entity> row = rows.get(i);
                if (at > LENGTH) {
                    for (Entity e : List.copyOf(row)) drop(e);
                    row.clear();
                    continue;
                }
                busy = true;
                if (s < -BETWEEN) continue;   // one gap at a time
                if (t % 5 == 0) for (int side = -1; side <= 1; side += 2) line(point(Math.max(0, at), gap[i] + side * GAP), dir, LENGTH - Math.max(0, at), GREEN);
                if (s < 0) continue;
                if (s == 0) {
                    ItemStack patient = model("queue_patient");
                    for (double b = -WIDTH; b <= WIDTH; b += STEP) if (Math.abs(b - gap[i]) > GAP) {
                        Entity e = itemProp(patient, point(1.5, b).add(0, 0.9, 0), new Vector3f(1), 0, 0);
                        e.setYRot((float) yaw(dir));
                        row.add(e);
                    }
                }
                if (t % 7 == 0) sound(point(at, 0), SoundEvents.SKELETON_STEP, 1.2f, 0.7f);
                int k = 0;
                for (double b = -WIDTH; b <= WIDTH; b += STEP) if (Math.abs(b - gap[i]) > GAP) {
                    Vec3 p = onFloor(point(at, b));
                    row.get(k++).setPos(p.x, p.y + 0.9 + Math.abs(Math.sin(s * 0.35 + b * 2)) * 0.12, p.z);
                }
                for (LivingEntity v : near(from, LENGTH + 1)) {
                    double lateral = beside(v.position(), from, dir);
                    if (Math.abs(along(v.position(), from, dir) - at) > 0.6 || Math.abs(lateral) > WIDTH + 0.6 || Math.abs(lateral - gap[i]) < GAP || !trampled.get(i).add(v.getUUID())) continue;
                    if (!hit(v, 1.1)) continue;
                    shove(v, dir, 0.4, 0.2);
                    effect(v, MobEffects.SLOWNESS, 4, 1);
                    if (v instanceof ServerPlayer p) p.sendOverlayMessage(Component.literal("🎫 Trampled by the queue. You wither away waiting.").withStyle(ChatFormatting.RED));
                }
            }
            return !busy;
        }
    }

    /** The Ship's Cook serves seconds: two waves of soup over the whole deck. It isn't deep, so anything to stand on will do, and so will a good jump. */
    private static final class SecondHelping extends Move {
        static final double WIDTH = 8, SPEED = 0.32, LENGTH = 18, DEPTH = 0.45;
        static final int WARNING = 40, BETWEEN = 34, WAVES = 2;
        Vec3 from, dir;
        final List<List<Entity>> waves = List.of(new ArrayList<>(), new ArrayList<>());
        final List<Set<UUID>> soaked = List.of(new HashSet<>(), new HashSet<>());

        SecondHelping(ServerLevel l, Mob b) { super(l, b, 14, 8); }

        @Override
        boolean begin() {
            dir = aim(target.position());
            from = boss.position();
            pose(BossLook.Cast.SWING);
            warn("\"Second helping!\" Here comes the soup: get up on something, or jump over it!");
            sound(from, SoundEvents.BUCKET_EMPTY, 2f, 0.5f);
            return true;
        }

        private Vec3 point(double along, double beside) { return from.add(dir.scale(along)).add(-dir.z * beside, 0, dir.x * beside); }

        @Override
        boolean tick(int t) {
            boolean busy = false;
            for (int i = 0; i < WAVES; i++) {
                int s = t - WARNING - i * BETWEEN;
                double at = 1.5 + s * SPEED;
                List<Entity> wave = waves.get(i);
                if (at > LENGTH) {
                    for (Entity e : List.copyOf(wave)) drop(e);
                    wave.clear();
                    continue;
                }
                busy = true;
                if (s < 0) {
                    if (i == 0 && t % 5 == 0) for (double b = -WIDTH; b <= WIDTH; b += 0.5) {
                        Vec3 p = onFloor(point(1.5, b));
                        dust(0x9BC23A, p.x, p.y + 0.15, p.z);
                    }
                    continue;
                }
                if (s == 0) {
                    for (double b = -WIDTH; b <= WIDTH; b++) {
                        Entity e = itemProp(model("soup_wave"), point(1.5, b).add(0, 0.5, 0), new Vector3f(1.02f, 1, 1), 0, 0);
                        e.setYRot((float) yaw(dir));
                        wave.add(e);
                    }
                    sound(from, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 2f, 0.7f);
                }
                if (t % 6 == 0) sound(point(at, 0), SoundEvents.SLIME_SQUISH, 1.5f, 0.6f);
                int k = 0;
                for (double b = -WIDTH; b <= WIDTH; b++) {
                    Vec3 p = point(at, b);
                    wave.get(k++).setPos(p.x, from.y + 0.2 + Math.sin(s * 0.4 + b) * 0.1, p.z);
                }
                for (LivingEntity v : near(from, LENGTH + 1)) {
                    if (Math.abs(along(v.position(), from, dir) - at) > 0.6 || Math.abs(beside(v.position(), from, dir)) > WIDTH + 0.5 || v.getY() > from.y + DEPTH || !soaked.get(i).add(v.getUUID())) continue;
                    if (!hit(v, 1.1)) continue;
                    shove(v, dir, 0.7, 0.2);
                    effect(v, MobEffects.NAUSEA, 5, 0);
                    effect(v, MobEffects.HUNGER, 8, 2);
                    if (v instanceof ServerPlayer p) p.sendOverlayMessage(Component.literal("🍲 Chef's special. Again.").withStyle(ChatFormatting.RED));
                }
            }
            return !busy;
        }
    }

    /** The Clerk of Loket 4 refuses you, five times in a row: a stamp the size of a desk comes down wherever you stand. Keep moving. */
    private static final class Refused extends Move {
        static final double RADIUS = 2.3, DROP = 7;
        static final int WARNING = 30, EVERY = 20, FALL = 18, STAMPS = 5, REST = 14;
        private record Stamp(Vec3 at, Entity prop, int from) {}
        final List<Stamp> stamps = new ArrayList<>();
        final List<UUID> applicants = new ArrayList<>();

        Refused(ServerLevel l, Mob b) { super(l, b, 22, 8); }

        @Override
        boolean begin() {
            aim(target.position());
            for (LivingEntity v : near(boss.position(), 24)) if (v instanceof ServerPlayer) applicants.add(v.getUUID());
            if (applicants.isEmpty()) applicants.add(target.getUUID());
            pose(BossLook.Cast.RAISE);
            warn("\"Wrong form. Wrong form. WRONG FORM.\" Five stamps: don't stand still!");
            sound(boss.position(), SoundEvents.VILLAGER_NO, 2f, 0.5f);
            return true;
        }

        @Override
        boolean tick(int t) {
            int s = t - WARNING;
            if (s >= 0 && s % EVERY == 0 && s / EVERY < STAMPS) for (UUID id : applicants) {
                if (!(level.getEntity(id) instanceof LivingEntity v) || !canBeHit(v)) continue;
                Vec3 at = onFloor(v.position());
                stamps.add(new Stamp(at, itemProp(model("refused_stamp"), at.add(0, DROP, 0), new Vector3f((float) RADIUS * 1.6f), 0, 0), t));
                sound(at, SoundEvents.BOOK_PAGE_TURN.value(), 2f, 0.6f);
            }
            for (Stamp st : List.copyOf(stamps)) {
                int age = t - st.from;
                if (age % 3 == 0) { ring(st.at, RADIUS, RED); ring(st.at, RADIUS * age / FALL, ORANGE); }
                double down = Math.min(1, age / (double) FALL);
                st.prop.setPos(st.at.x, st.at.y + RADIUS * 0.8 + DROP * (1 - down * down), st.at.z);
                if (age < FALL) continue;
                stamps.remove(st);
                drop(st.prop);
                sound(st.at, SoundEvents.ANVIL_LAND, 1.5f, 0.7f);
                particle(new ItemParticleOption(ParticleTypes.ITEM, Items.PAPER), st.at.x, st.at.y + 0.3, st.at.z, 40, 1.2, 0.1);
                for (LivingEntity v : near(st.at, RADIUS)) {
                    if (!hit(v, 1.2)) continue;
                    effect(v, MobEffects.SLOWNESS, 2, 1);
                    if (v instanceof ServerPlayer p) p.sendOverlayMessage(Component.literal("REFUSED").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
                }
            }
            return s >= (STAMPS - 1) * EVERY + FALL + REST;
        }
    }

    /** The Barrier swings its arm all the way round, twice, at the height of your shins. It's a barrier: go over it. */
    private static final class BarrierSweep extends Move {
        static final double REACH = 9, HEIGHT = 0.6;
        static final int WARNING = 34, TURNS = 2;
        /** Degrees per tick, in the first and the second turn. */
        static final double[] SPEED = {7, 9.5};
        Vec3 center;
        double angle, start;
        int turn;
        final List<Entity> arm = new ArrayList<>();
        final List<Set<UUID>> mown = List.of(new HashSet<>(), new HashSet<>());

        BarrierSweep(ServerLevel l, Mob b) { super(l, b, 9, 8); }

        private Vec3 along(double degrees, double r) { return center.add(turn(new Vec3(0, 0, 1), degrees).scale(r)); }

        @Override
        boolean begin() {
            Vec3 d = aim(target.position());
            center = boss.position();
            start = Math.toDegrees(Math.atan2(d.x, d.z)) + 140;   // starts behind you, so everybody sees it coming
            angle = 0;
            pose(BossLook.Cast.POINT);
            warn("\"PLEASE. STAND. BACK.\" The arm comes round twice: jump over it!");
            sound(center, SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(), 3f, 1.4f);
            return true;
        }

        @Override
        boolean tick(int t) {
            if (t < WARNING) {
                if (t % 6 == 0) { ring(center, REACH, YELLOW); line(center, turn(new Vec3(0, 0, 1), start), REACH, RED); }
                if (t % 10 == 0) sound(center, SoundEvents.NOTE_BLOCK_BIT.value(), 2f, 1.2f);
                return false;
            }
            if (t == WARNING) for (int i = 1; i <= REACH; i++) arm.add(itemProp(model("barrier_arm"), along(start, i), new Vector3f(1), 0, 0));
            double step = SPEED[turn], before = start + angle;
            angle += step;
            double now = start + angle;
            Vec3 dir = turn(new Vec3(0, 0, 1), now);
            for (int i = 0; i < arm.size(); i++) {
                Vec3 p = along(now, i + 1);
                arm.get(i).setPos(p.x, center.y + 0.45, p.z);
                arm.get(i).setYRot((float) yaw(dir) + 90);
            }
            face(yaw(dir));
            if (t % 4 == 0) sound(along(now, REACH / 2), SoundEvents.PLAYER_ATTACK_SWEEP, 1.2f, 0.6f);
            for (LivingEntity v : near(center, REACH + 0.3)) {
                Vec3 d = v.position().subtract(center);
                double behind = Mth.wrapDegrees(Math.toDegrees(Math.atan2(d.x, d.z)) - before);
                if (behind < -2 || behind > step + 2 || d.y > HEIGHT || d.y < -1.5 || !mown.get(turn).add(v.getUUID()) || !hit(v, 1.2)) continue;
                shove(v, dir.yRot((float) Math.toRadians(90)), 0.9, 0.35);
                effect(v, MobEffects.SLOWNESS, 3, 1);
                if (v instanceof ServerPlayer p) p.sendOverlayMessage(Component.literal("🅿 Ticket not valid. Mind the exhaust fumes.").withStyle(ChatFormatting.RED));
            }
            if (angle >= 360) {
                angle -= 360;
                turn++;
            }
            return turn == TURNS;
        }
    }

    /**
     * De Giscorrectie asks a question. The floor around it is the answer sheet, in four parts: stand on the right one before the red pen comes down.
     * Walking off the sheet is leaving it blank, and that costs a little too.
     */
    private static final class GuessCorrection extends Move {
        static final double RADIUS = 8, CLASSROOM = 18;
        /** Ticks to answer, and then until the red minuses land: a last chance to cheat. */
        static final int TIME = 120, FALL = 12;
        /** Where the parts are, seen from the boss, in the order A to D. */
        static final Vec3[] PARTS = {new Vec3(-1, 0, -1), new Vec3(1, 0, -1), new Vec3(-1, 0, 1), new Vec3(1, 0, 1)};
        static final double DROP = 7;
        MultipleChoice question;
        Vec3 center;
        final List<Entity> minuses = new ArrayList<>();

        GuessCorrection(ServerLevel l, Mob b) { super(l, b, 12, 9); }

        private int part(Vec3 at) { return (at.x < center.x ? 0 : 1) + (at.z < center.z ? 0 : 2); }

        private List<ServerPlayer> students() { return near(center, CLASSROOM).stream().filter(v -> v instanceof ServerPlayer).map(v -> (ServerPlayer) v).toList(); }

        @Override
        boolean begin() {
            center = boss.position();
            List<ServerPlayer> students = students();
            if (students.isEmpty()) return false;   // it is busy with a helper, and interns don't take exams
            question = MultipleChoice.ask(level.getRandom().nextInt(MultipleChoice.COUNT), level.getRandom());
            for (int i = 0; i < PARTS.length; i++) textProp(Component.literal(MultipleChoice.letter(i) + "\n").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                    .append(Component.literal(question.answers().get(i)).withStyle(ChatFormatting.WHITE).withStyle(s -> s.withBold(false))), onFloor(center.add(PARTS[i].scale(3.2))).add(0, 1.4, 0), 1.6f);
            for (ServerPlayer p : students) {
                p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket(5, TIME - 30, 10));
                p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(Component.literal(question.text()).withStyle(ChatFormatting.WHITE)));
                p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(Component.empty()));
                p.sendSystemMessage(Component.literal(question.line()).withStyle(ChatFormatting.GOLD));
            }
            pose(BossLook.Cast.RAISE);
            warn("Stand on the right answer!");
            sound(center, SoundEvents.BELL_BLOCK, 3f, 0.9f);
            return true;
        }

        @Override
        boolean tick(int t) {
            if (t < TIME) {
                if (t % 5 == 0) {
                    ring(center, RADIUS, YELLOW);
                    for (int i = 0; i < 4; i++) line(center, turn(new Vec3(0, 0, 1), i * 90), RADIUS, YELLOW);
                }
                if (t % 20 == 0) warn("Stand on the right answer! " + (TIME - t) / 20);
                if (t >= TIME - 60 && t % 20 == 0) sound(center, SoundEvents.NOTE_BLOCK_BELL.value(), 2f, 1.2f);
                return false;
            }
            if (t == TIME) {
                pose(BossLook.Cast.SWING);
                sound(center, SoundEvents.VILLAGER_NO, 2f, 0.6f);
                for (int i = 0; i < PARTS.length; i++) if (i != question.right()) for (double[] d : new double[][]{{2.2, 2.2}, {5, 1.8}, {1.8, 5}, {4.6, 4.6}})
                    minuses.add(itemProp(model("minus_point"), onFloor(center.add(PARTS[i].x * d[0], 0, PARTS[i].z * d[1])).add(0, DROP, 0), new Vector3f(2.6f), 0, 0));
            }
            double down = Math.min(1, (t - TIME) / (double) FALL);
            for (Entity e : minuses) e.setPos(e.getX(), center.y + 1.3 + DROP * (1 - down * down), e.getZ());
            if (t % 3 == 0) for (double r = 1.5; r < RADIUS; r += 1.5) for (int a = 5; a < 90; a += 14) for (int i = 0; i < PARTS.length; i++) {
                double x = center.x + PARTS[i].x * r * Math.cos(Math.toRadians(a)), z = center.z + PARTS[i].z * r * Math.sin(Math.toRadians(a));
                dust(i == question.right() ? GREEN : RED, x, floor(x, center.y, z) + 0.15, z);
            }
            if (t < TIME + FALL) return false;
            if (t > TIME + FALL) return t >= TIME + FALL + 14;
            sound(center, SoundEvents.ANVIL_LAND, 1.5f, 0.6f);
            for (ServerPlayer p : students()) {
                boolean blank = flat(p.position().subtract(center)) > RADIUS + 0.3;
                if (!blank && part(p.position()) == question.right()) {
                    p.sendOverlayMessage(Component.literal("✔ Correct. No bonus, that's not how this works.").withStyle(ChatFormatting.GREEN));
                    effect(p, MobEffects.REGENERATION, 4, 0);
                    continue;
                }
                p.sendOverlayMessage(Component.literal((blank ? "– Left blank. " : "✘ Guess correction! ") + "It was " + question.rightAnswer() + ".").withStyle(ChatFormatting.RED));
                if (hit(p, blank ? 0.6 : 1.4) && !blank) effect(p, MobEffects.WEAKNESS, 5, 0);
            }
            return false;
        }
    }
}
