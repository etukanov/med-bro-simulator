package nl.hospimc.world;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import nl.hospimc.career.Career;
import nl.hospimc.career.Rank;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/** Exams are boss fights: an examiner appears next to your desk and you must defeat them to be promoted. */
public final class Exams {
    public static final String TAG = "hospimc_examiner";
    private static final int TIME_LIMIT_TICKS = 20 * 60 * 5;

    private record Exam(Rank target, UUID examiner, ServerBossEvent bar, long deadline, java.util.List<UUID> adds, boolean[] enraged) {}

    /**
     * One examiner per tier. Tuned so a player with the best gear of the tier below wins in roughly 20-40 seconds
     * of fighting while losing most of their health (numbers in the README).
     */
    private record Boss(net.minecraft.world.entity.EntityType<? extends Mob> type, String name, double hp, double damage, double speed,
                        double armor, double knockbackResist, boolean resistance, java.util.function.Supplier<net.minecraft.world.item.Item> held) {}

    private static Boss boss(int tier) {
        return switch (tier) {
            case 1 -> new Boss(net.minecraft.world.entity.EntityTypes.ZOMBIE, "Admission Exam Proctor", 35, 2, 0.23, 0, 0, false, () -> nl.hospimc.registry.ModItems.CLIPBOARD);
            case 2 -> new Boss(net.minecraft.world.entity.EntityTypes.SKELETON, "Professor of Anatomy", 55, 4, 0.27, 2, 0, false, () -> net.minecraft.world.item.Items.BONE);
            case 3 -> new Boss(net.minecraft.world.entity.EntityTypes.ZOMBIE, "Clinical Skills Examiner", 70, 5, 0.26, 4, 0.3, false, () -> nl.hospimc.registry.ModItems.PATIENT_FILE);
            case 4 -> new Boss(net.minecraft.world.entity.EntityTypes.ZOMBIE, "Head of Department", 110, 7, 0.27, 6, 0.6, true, () -> nl.hospimc.registry.ModItems.PRESCRIPTION);
            default -> new Boss(net.minecraft.world.entity.EntityTypes.WITHER_SKELETON, "RIZIV Board Examiner", 170, 7, 0.27, 8, 0.8, true, () -> nl.hospimc.registry.ModItems.RIZIV_NUMBER);
        };
    }

    private static void setAttr(Mob m, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> a, double v) {
        var inst = m.getAttribute(a);
        if (inst != null) inst.setBaseValue(v);
    }

    private static final Map<UUID, Exam> EXAMS = new HashMap<>();

    private Exams() {}

    public static boolean inExam(ServerPlayer p) { return EXAMS.containsKey(p.getUUID()); }

    /** Spawns the examiner for the jump to target. The caller has already checked the requirements. */
    public static boolean start(ServerPlayer p, Rank target) {
        if (inExam(p)) {
            p.sendSystemMessage(Component.literal("You are already taking an exam!").withStyle(ChatFormatting.RED));
            return false;
        }
        ServerLevel level = p.level();
        BlockPos pos = Spawning.surfaceNear(level, p.blockPosition(), 4, 8);
        if (pos == null) pos = p.blockPosition();
        Boss spec = boss(Math.max(1, Math.min(5, target.tier)));
        Mob boss = Spawning.spawn(level, spec.type(), pos, spec.name(), spec.hp(), TAG);
        if (boss == null) return false;
        if (boss instanceof net.minecraft.world.entity.monster.zombie.Zombie z) z.setBaby(false);
        boss.setCanPickUpLoot(false);
        setAttr(boss, net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE, spec.damage());
        setAttr(boss, net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED, spec.speed());
        setAttr(boss, net.minecraft.world.entity.ai.attributes.Attributes.ARMOR, spec.armor());
        setAttr(boss, net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE, spec.knockbackResist());
        var outfit = nl.hospimc.registry.ModItems.EXAMINER_OUTFITS[Math.max(1, Math.min(5, target.tier)) - 1];
        net.minecraft.world.entity.EquipmentSlot[] slots = {net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST,
                net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET};
        for (int i = 0; i < 4; i++) boss.setItemSlot(slots[i], new net.minecraft.world.item.ItemStack(outfit[i]));
        boss.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(spec.held().get()));
        boss.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, net.minecraft.world.item.ItemStack.EMPTY);
        for (net.minecraft.world.entity.EquipmentSlot s : net.minecraft.world.entity.EquipmentSlot.values()) boss.setDropChance(s, 0f);
        if (spec.resistance()) boss.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, -1, 0));
        boss.setHealth(boss.getMaxHealth());
        UUID home = Claims.ownerAt(level, p.blockPosition());
        if (home != null && Claims.isMember(p, home) && Rooms.active(home, Rooms.Room.LECTURE_HALL)) {
            boss.setHealth(boss.getMaxHealth() * 0.75f);
            p.sendSystemMessage(Component.literal("🎓 Lecture Hall: the examiner is a bit tired today (25% less health).").withStyle(ChatFormatting.AQUA));
        }
        boss.setPersistenceRequired();
        boss.setTarget(p);
        ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(), Component.literal("Exam: " + boss.getCustomName().getString() + " → " + target.displayName),
                BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.PROGRESS);
        bar.addPlayer(p);
        EXAMS.put(p.getUUID(), new Exam(target, boss.getUUID(), bar, level.getGameTime() + TIME_LIMIT_TICKS, new java.util.ArrayList<>(), new boolean[1]));
        level.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.HOSTILE, 1f, 0.6f);
        p.sendSystemMessage(Component.literal("📝 Exam started! Defeat the " + boss.getCustomName().getString() + " within 5 minutes.").withStyle(ChatFormatting.YELLOW));
        return true;
    }

    public static void tick(MinecraftServer server) {
        if (EXAMS.isEmpty() || server.getTickCount() % 10 != 0) return;
        Iterator<Map.Entry<UUID, Exam>> it = EXAMS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Exam> e = it.next();
            Exam exam = e.getValue();
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            Entity boss = p == null ? null : p.level().getEntity(exam.examiner());
            String fail = null;
            if (p == null || !p.isAlive()) fail = "You collapsed during the exam.";
            else if (boss == null || !boss.isAlive()) fail = null; // handled in onDeath, or despawned below
            else if (p.level().getGameTime() > exam.deadline()) fail = "Time's up!";
            else if (boss.distanceTo(p) > 48) fail = "You left the exam room.";
            if (boss instanceof LivingEntity lb) {
                exam.bar().setProgress(lb.getHealth() / lb.getMaxHealth());
                if (boss instanceof Mob m && fail == null) {
                    m.setTarget(p);
                    special(exam, m, p);
                }
            } else if (fail == null) {
                fail = "The examiner left.";
            }
            if (fail != null) {
                exam.bar().removeAllPlayers();
                if (boss != null) boss.discard();
                discardAdds(exam, p == null ? null : p.level());
                if (p != null) p.sendSystemMessage(Component.literal("❌ Exam failed: " + fail + " Your key items were not used; try again.").withStyle(ChatFormatting.RED));
                it.remove();
            }
        }
    }

    /** Boss mechanics: the Head of Department calls junior residents, the RIZIV examiner gets angry at half health. */
    private static void special(Exam exam, Mob boss, ServerPlayer p) {
        ServerLevel level = (ServerLevel) boss.level();
        if (exam.target().tier == 4 && level.getGameTime() % 400 < 10) {
            exam.adds().removeIf(id -> { Entity a = level.getEntity(id); return a == null || !a.isAlive(); });
            for (int i = 0; i < 2 && exam.adds().size() < 4; i++) {
                BlockPos at = Spawning.surfaceNear(level, boss.blockPosition(), 1, 3);
                if (at == null) at = boss.blockPosition();
                Mob add = Spawning.spawn(level, net.minecraft.world.entity.EntityTypes.ZOMBIE, at, "Junior Resident", 8, TAG + "_add");
                if (add == null) continue;
                if (add instanceof net.minecraft.world.entity.monster.zombie.Zombie z) z.setBaby(true);
                setAttr(add, net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE, 2);
                add.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(nl.hospimc.registry.ModItems.SCRUB_CAP));
                add.setTarget(p);
                exam.adds().add(add.getUUID());
            }
            p.sendSystemMessage(Component.literal("📞 The Head of Department calls two junior residents on their DECT!").withStyle(ChatFormatting.GOLD));
        }
        if (exam.target().tier >= 5 && !exam.enraged()[0] && boss.getHealth() < boss.getMaxHealth() / 2) {
            exam.enraged()[0] = true;
            boss.addEffect(new MobEffectInstance(MobEffects.SPEED, -1, 0));
            p.sendSystemMessage(Component.literal("⚖ The RIZIV Board is not impressed. The examiner speeds up!").withStyle(ChatFormatting.DARK_RED));
        }
    }

    private static void discardAdds(Exam exam, ServerLevel level) {
        if (level == null) return;
        for (UUID id : exam.adds()) { Entity a = level.getEntity(id); if (a != null) a.discard(); }
    }

    /** The examiner died: whoever was taking that exam passes. */
    public static void onDeath(LivingEntity dead, MinecraftServer server) {
        if (!dead.entityTags().contains(TAG)) return;
        Iterator<Map.Entry<UUID, Exam>> it = EXAMS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Exam> e = it.next();
            if (!e.getValue().examiner().equals(dead.getUUID())) continue;
            e.getValue().bar().removeAllPlayers();
            if (dead.level() instanceof ServerLevel dl) discardAdds(e.getValue(), dl);
            it.remove();
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            if (p != null) {
                p.sendSystemMessage(Component.literal("✅ Exam passed!").withStyle(ChatFormatting.GREEN));
                Career.finishPromotion(p, e.getValue().target());
            }
        }
    }

    public static void clear() {
        EXAMS.values().forEach(x -> x.bar().removeAllPlayers());
        EXAMS.clear();
    }
}
