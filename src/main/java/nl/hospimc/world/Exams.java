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

    /** What a fight is for: a rank exam, or the PhD's Reviewer 2 and defense jury. */
    public enum Kind { RANK, REVIEWER_2, JURY }

    /** target is null for PhD fights. The fight is passed when every examiner is dead; then onPass runs. */
    private record Exam(Rank target, Kind kind, java.util.List<UUID> examiners, ServerBossEvent bar, long deadline,
                        java.util.List<UUID> adds, boolean[] enraged, java.util.function.Consumer<ServerPlayer> onPass) {}

    /**
     * One examiner per tier. Tuned so a player with the best gear of the tier below wins in roughly 20-40 seconds
     * of fighting while losing most of their health (numbers in the README).
     */
    private record Boss(net.minecraft.world.entity.EntityType<? extends Mob> type, String name, double hp, double damage, double speed,
                        double armor, double knockbackResist, boolean resistance, java.util.function.Supplier<net.minecraft.world.item.Item> held) {}

    /** Minutes you get for the exam to target: the endgame exams are longer fights. */
    public static int timeLimitMinutes(Rank target) {
        return target.tier >= 8 ? 8 : target.tier >= 6 ? 6 : 5;
    }

    /**
     * The examiner for the jump to target. Tiers 1-5 have one examiner each; the endgame exams (6-7) have a
     * specialist and a huisarts flavour with the same stats, and the Professor exam (8) is the same for everyone.
     */
    private static Boss boss(Rank target) {
        boolean gp = target.isHuisartsLine();
        return switch (target.tier) {
            case 6 -> new Boss(net.minecraft.world.entity.EntityTypes.ZOMBIE, gp ? "Accreditation Inspector" : "Hoofdgeneesheer",
                    240, 8, 0.28, 10, 0.8, true, () -> nl.hospimc.registry.ModItems.CLIPBOARD);
            case 7 -> new Boss(net.minecraft.world.entity.EntityTypes.WITHER_SKELETON, gp ? "RIZIV Controlearts" : "Chairman of the Board",
                    320, 9, 0.28, 12, 0.9, true, () -> nl.hospimc.registry.ModItems.PATIENT_FILE);
            case 8 -> new Boss(net.minecraft.world.entity.EntityTypes.WITHER_SKELETON, "The Author of the Boron & Boulpaep",
                    450, 10, 0.29, 14, 1.0, true, () -> nl.hospimc.registry.ModItems.DE_BORON);
            default -> boss(target.tier);
        };
    }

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

    /** Spawns one examiner in its outfit. The Lecture Hall makes it start at 75% health. */
    private static Mob spawnBoss(ServerPlayer p, ServerLevel level, BlockPos pos, Boss spec, net.minecraft.world.item.Item[] outfit, int tired) {
        Mob boss = Spawning.spawn(level, spec.type(), pos, spec.name(), spec.hp(), TAG);
        if (boss == null) return null;
        if (boss instanceof net.minecraft.world.entity.monster.zombie.Zombie z) z.setBaby(false);
        boss.setCanPickUpLoot(false);
        setAttr(boss, net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE, spec.damage());
        setAttr(boss, net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED, spec.speed());
        setAttr(boss, net.minecraft.world.entity.ai.attributes.Attributes.ARMOR, spec.armor());
        setAttr(boss, net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE, spec.knockbackResist());
        net.minecraft.world.entity.EquipmentSlot[] slots = {net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST,
                net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET};
        for (int i = 0; i < 4; i++) boss.setItemSlot(slots[i], new net.minecraft.world.item.ItemStack(outfit[i]));
        boss.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(spec.held().get()));
        boss.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, net.minecraft.world.item.ItemStack.EMPTY);
        for (net.minecraft.world.entity.EquipmentSlot s : net.minecraft.world.entity.EquipmentSlot.values()) boss.setDropChance(s, 0f);
        if (spec.resistance()) boss.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, -1, 0));
        boss.setHealth(boss.getMaxHealth() * (1f - lectureHallPct(tired) / 100f));
        boss.setPersistenceRequired();
        boss.setTarget(p);
        return boss;
    }

    /** True (and tells the player) when they fight in their own hospital and its Lecture Hall works. */
    /** Health the examiner loses at Lecture Hall level 0-3. */
    public static int lectureHallPct(int level) {
        return switch (level) { case 1 -> 25; case 2 -> 35; case 3 -> 45; default -> 0; };
    }

    /** The Lecture Hall's working level (0 if none) when they fight in their own hospital, and tells the player. */
    private static int lectureHall(ServerPlayer p, ServerLevel level) {
        UUID home = Claims.ownerAt(level, p.blockPosition());
        int lvl = home != null && Claims.isMember(p, home) ? Rooms.working(home, Rooms.Room.LECTURE_HALL) : 0;
        if (lvl > 0) {
            p.sendSystemMessage(Component.literal("🎓 Lecture Hall " + Rooms.roman(lvl) + ": the examiners are " + (lvl >= 3 ? "exhausted" : lvl == 2 ? "quite tired" : "a bit tired")
                    + " today (" + lectureHallPct(lvl) + "% less health).").withStyle(ChatFormatting.AQUA));
            return lvl;
        }
        return 0;
    }

    /**
     * Starts a fight against the given examiners; the player passes when all of them are dead.
     * Shared by the rank exams and the PhD (Reviewer 2, the defense jury).
     */
    private static boolean startFight(ServerPlayer p, Rank target, Kind kind, java.util.List<Boss> specs, java.util.List<net.minecraft.world.item.Item[]> outfits,
                                      String barTitle, int minutes, java.util.function.Consumer<ServerPlayer> onPass) {
        if (inExam(p)) {
            p.sendSystemMessage(Component.literal("You are already taking an exam!").withStyle(ChatFormatting.RED));
            return false;
        }
        ServerLevel level = p.level();
        int tired = lectureHall(p, level);
        java.util.List<UUID> ids = new java.util.ArrayList<>();
        BlockPos first = null;
        for (int i = 0; i < specs.size(); i++) {
            BlockPos pos = Spawning.surfaceNear(level, p.blockPosition(), 4, 8);
            if (pos == null) pos = p.blockPosition();
            if (first == null) first = pos;
            Mob boss = spawnBoss(p, level, pos, specs.get(i), outfits.get(i), tired);
            if (boss != null) ids.add(boss.getUUID());
        }
        if (ids.isEmpty()) return false;
        ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(), Component.literal(barTitle),
                kind == Kind.RANK ? BossEvent.BossBarColor.YELLOW : BossEvent.BossBarColor.PINK, BossEvent.BossBarOverlay.PROGRESS);
        bar.addPlayer(p);
        EXAMS.put(p.getUUID(), new Exam(target, kind, ids, bar, level.getGameTime() + 20L * 60 * minutes, new java.util.ArrayList<>(), new boolean[3], onPass));
        level.playSound(null, first, SoundEvents.ANVIL_USE, SoundSource.HOSTILE, 1f, 0.6f);
        return true;
    }

    /** Spawns the examiner for the jump to target. The caller has already checked the requirements. */
    public static boolean start(ServerPlayer p, Rank target) {
        Boss spec = boss(target);
        if (!startFight(p, target, Kind.RANK, java.util.List.of(spec), java.util.List.<net.minecraft.world.item.Item[]>of(outfitFor(target)),
                "Exam: " + spec.name() + " → " + target.displayName, timeLimitMinutes(target), pl -> Career.finishPromotion(pl, target))) return false;
        p.sendSystemMessage(Component.literal("📝 Exam started! Defeat the " + spec.name() + " within " + timeLimitMinutes(target) + " minutes.").withStyle(ChatFormatting.YELLOW));
        if (target.isProfessor()) {
            p.level().getServer().getPlayerList().broadcastSystemMessage(Component.literal("📕 ").append(p.getName().copy().withStyle(ChatFormatting.BOLD))
                    .append(Component.literal(" is defending their Professor exam against The Author of the Boron & Boulpaep. Pray for them.").withStyle(ChatFormatting.GOLD)), false);
        }
        return true;
    }

    /**
     * Reviewer 2 shows up to "review" your paper. Scales with your tier (about as tough as your own last exam).
     * Every 15 s: "major revisions" (Slowness II 3 s); at half health asks for additional experiments (heals 15%, once).
     */
    public static boolean startReviewer2(ServerPlayer p, java.util.function.Consumer<ServerPlayer> onPass) {
        int tier = Math.max(4, Career.rank(p).tier);
        Boss spec = new Boss(net.minecraft.world.entity.EntityTypes.ZOMBIE, "Reviewer 2", 60 + 25 * tier, 4 + tier / 2.0, 0.27,
                2 * tier, 0.5, true, () -> nl.hospimc.registry.ModItems.CLIPBOARD);
        if (!startFight(p, null, Kind.REVIEWER_2, java.util.List.of(spec), java.util.List.<net.minecraft.world.item.Item[]>of(nl.hospimc.registry.ModItems.EXAMINER_OUTFITS[0]),
                "Peer review: Reviewer 2", 4, onPass)) return false;
        p.sendSystemMessage(Component.literal("📝 Reviewer 2 has some \"minor\" comments. Defeat them within 4 minutes or your paper is rejected.").withStyle(ChatFormatting.YELLOW));
        return true;
    }

    /**
     * The public PhD defense: a jury of three at once (Promotor, Co-promotor and the External Jury Member, who actually read it).
     * Scales with your tier. Every 20 s the external member asks about your methods section (Weakness I 4 s).
     */
    public static boolean startDefense(ServerPlayer p, java.util.function.Consumer<ServerPlayer> onPass) {
        double m = 1 + 0.15 * (Math.max(4, Career.rank(p).tier) - 4);
        var o = nl.hospimc.registry.ModItems.EXAMINER_OUTFITS;
        java.util.List<Boss> jury = java.util.List.of(
                new Boss(net.minecraft.world.entity.EntityTypes.ZOMBIE, "Promotor", 80 * m, 3 * m, 0.25, 4, 0.3, false, () -> nl.hospimc.registry.ModItems.TEXTBOOK),
                new Boss(net.minecraft.world.entity.EntityTypes.SKELETON, "Co-promotor", 70 * m, 4 * m, 0.27, 4, 0.3, false, () -> nl.hospimc.registry.ModItems.PATIENT_FILE),
                new Boss(net.minecraft.world.entity.EntityTypes.WITHER_SKELETON, "External Jury Member", 140 * m, 7 * m, 0.27, 8, 0.7, true, () -> nl.hospimc.registry.ModItems.DE_BORON));
        if (!startFight(p, null, Kind.JURY, jury, java.util.List.<net.minecraft.world.item.Item[]>of(o[1], o[2], o[4]), "PhD defense: the jury", 6, onPass)) return false;
        p.sendSystemMessage(Component.literal("🎓 Your public defense begins. Beat all three jury members within 6 minutes. Your family is watching.").withStyle(ChatFormatting.YELLOW));
        p.level().getServer().getPlayerList().broadcastSystemMessage(Component.literal("🎓 ").append(p.getName().copy().withStyle(ChatFormatting.BOLD))
                .append(Component.literal(" is defending their PhD. There will be a reception with sandwiches afterwards.").withStyle(ChatFormatting.LIGHT_PURPLE)), false);
        return true;
    }

    public static void tick(MinecraftServer server) {
        if (EXAMS.isEmpty() || server.getTickCount() % 10 != 0) return;
        Iterator<Map.Entry<UUID, Exam>> it = EXAMS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Exam> e = it.next();
            Exam exam = e.getValue();
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            String fail = null;
            java.util.List<Mob> alive = new java.util.ArrayList<>();
            if (p != null) for (UUID id : exam.examiners()) {
                if (p.level().getEntity(id) instanceof Mob m && m.isAlive()) alive.add(m);
                else if (fail == null) fail = "You left the exam room.";
            }
            if (p == null || !p.isAlive()) fail = "You collapsed during the exam.";
            else if (p.level().getGameTime() > exam.deadline()) fail = "Time's up!";
            else if (alive.stream().allMatch(m -> m.distanceTo(p) > 48) && !alive.isEmpty()) fail = "You left the exam room.";
            if (!alive.isEmpty()) {
                float hp = 0, max = 0;
                for (Mob m : alive) { hp += m.getHealth(); max += m.getMaxHealth(); }
                exam.bar().setProgress(Math.max(0f, Math.min(1f, hp / max)));
                if (fail == null) {
                    for (Mob m : alive) m.setTarget(p);
                    special(exam, alive.get(alive.size() - 1), p);
                }
            }
            if (fail != null) {
                exam.bar().removeAllPlayers();
                for (UUID id : exam.examiners()) discard(server, id);
                discardAdds(exam, server);
                if (p != null) p.sendSystemMessage(Component.literal("❌ " + (exam.kind() == Kind.REVIEWER_2 ? "Paper rejected: " : "Exam failed: ") + fail
                        + " Your items were not used; try again.").withStyle(ChatFormatting.RED));
                it.remove();
            }
        }
    }

    /** Boss mechanics: the Head of Department calls junior residents, the RIZIV examiner gets angry at half health. */
    private static void special(Exam exam, Mob boss, ServerPlayer p) {
        ServerLevel level = (ServerLevel) boss.level();
        if (exam.kind() != Kind.RANK) { phdSpecial(exam, boss, p, level); return; }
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
        if (exam.target().tier >= 6) { endgameSpecial(exam, boss, p, level); return; }
        if (exam.target().tier >= 5 && !exam.enraged()[0] && boss.getHealth() < boss.getMaxHealth() / 2) {
            exam.enraged()[0] = true;
            boss.addEffect(new MobEffectInstance(MobEffects.SPEED, -1, 0));
            p.sendSystemMessage(Component.literal("⚖ The RIZIV Board is not impressed. The examiner speeds up!").withStyle(ChatFormatting.DARK_RED));
        }
    }

    /** Reviewer 2 and the defense jury. */
    private static void phdSpecial(Exam exam, Mob boss, ServerPlayer p, ServerLevel level) {
        long t = level.getGameTime();
        if (exam.kind() == Kind.REVIEWER_2) {
            if (t % 300 < 10) {
                p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1));
                p.sendSystemMessage(Component.literal("📝 Reviewer 2: \"Major revisions.\" (Slowness)").withStyle(ChatFormatting.GOLD));
            }
            if (!exam.enraged()[0] && boss.getHealth() < boss.getMaxHealth() / 2) {
                exam.enraged()[0] = true;
                boss.heal(boss.getMaxHealth() * 0.15f);
                p.sendSystemMessage(Component.literal("🧪 Reviewer 2 requests additional experiments! (+15% health)").withStyle(ChatFormatting.DARK_RED));
            }
        } else if (t % 400 < 10) {
            p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80, 0));
            p.sendSystemMessage(Component.literal("🎓 The External Jury Member has a question about your methods section. (Weakness)").withStyle(ChatFormatting.GOLD));
        }
    }

    private static net.minecraft.world.item.Item[] outfitFor(Rank target) {
        var outfits = nl.hospimc.registry.ModItems.EXAMINER_OUTFITS;
        if (target.tier >= 8) return new net.minecraft.world.item.Item[]{nl.hospimc.registry.ModItems.CONSULTANT_GLASSES,
                nl.hospimc.registry.ModItems.CONSULTANT_JACKET, nl.hospimc.registry.ModItems.CONSULTANT_TROUSERS, nl.hospimc.registry.ModItems.CONSULTANT_SHOES};
        if (target.tier == 6) return outfits[3]; // Head of Department's suit, one size up
        return outfits[Math.max(1, Math.min(5, target.tier)) - 1];
    }

    /** Spawns up to max living adds (named name, hp health) around the boss. */
    private static void spawnAdds(Exam exam, Mob boss, ServerPlayer p, ServerLevel level, String name, double hp, double damage,
                                  int count, int max, net.minecraft.world.item.Item helmet) {
        exam.adds().removeIf(id -> { Entity a = level.getEntity(id); return a == null || !a.isAlive(); });
        for (int i = 0; i < count && exam.adds().size() < max; i++) {
            BlockPos at = Spawning.surfaceNear(level, boss.blockPosition(), 1, 3);
            if (at == null) at = boss.blockPosition();
            Mob add = Spawning.spawn(level, net.minecraft.world.entity.EntityTypes.ZOMBIE, at, name, hp, TAG + "_add");
            if (add == null) continue;
            if (add instanceof net.minecraft.world.entity.monster.zombie.Zombie z) z.setBaby(false);
            setAttr(add, net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE, damage);
            add.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(helmet));
            add.setDropChance(net.minecraft.world.entity.EquipmentSlot.HEAD, 0f);
            add.setTarget(p);
            exam.adds().add(add.getUUID());
        }
    }

    /**
     * Endgame exam mechanics. Flags: [0] enraged at half health, [1] Professor's second edition (heal at 25%).
     *  - Tier 6 (Hoofdgeneesheer / Accreditation Inspector): every 15 s a budget cut / paperwork check (Weakness I 4 s).
     *  - Tier 7 (Chairman of the Board / RIZIV Controlearts): every 20 s two consultants / mutualiteit advisers join; enrages at half.
     *  - Tier 8 (The Author of the Boron &amp; Boulpaep): every 15 s a pop quiz (Slowness II + Mining Fatigue 4 s), every 25 s
     *    multiple-choice questions join, enrages at half (Speed + Strength), and at 25% publishes a second edition (heals 20% once).
     */
    private static void endgameSpecial(Exam exam, Mob boss, ServerPlayer p, ServerLevel level) {
        long t = level.getGameTime();
        int tier = exam.target().tier;
        boolean gp = exam.target().isHuisartsLine();
        if (tier == 6 && t % 300 < 10) {
            p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80, 0));
            p.sendSystemMessage(Component.literal(gp ? "📋 The inspector wants to see your accreditation points. All of them. Weakness!"
                    : "📉 The Hoofdgeneesheer announces budget cuts. Weakness!").withStyle(ChatFormatting.GOLD));
        }
        if (tier == 7 && t % 400 < 10) {
            spawnAdds(exam, boss, p, level, gp ? "Mutualiteit Adviser" : "Management Consultant", 14, 3, 2, 4, nl.hospimc.registry.ModItems.CONSULTANT_GLASSES);
            p.sendSystemMessage(Component.literal(gp ? "🧾 Two mutualiteit advisers arrive to check your billing codes!"
                    : "📊 The Chairman hires two management consultants. They brought spreadsheets!").withStyle(ChatFormatting.GOLD));
        }
        if (tier >= 8) {
            if (t % 300 < 10) {
                p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 80, 1));
                p.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, 80, 0));
                String[] quiz = {"Pop quiz: derive the Goldman-Hodgkin-Katz equation. You freeze.",
                        "\"Have you even read chapter 37?\" You have not.",
                        "Pop quiz: draw the nephron from memory. Including the colours."};
                p.sendSystemMessage(Component.literal("📕 " + quiz[(int) ((t / 300) % quiz.length)]).withStyle(ChatFormatting.GOLD));
            }
            if (t % 500 < 10) {
                spawnAdds(exam, boss, p, level, "Multiple Choice Question", 12, 3, 3, 5, nl.hospimc.registry.ModItems.EXAM_PENCIL);
                p.sendSystemMessage(Component.literal("❓ Three multiple choice questions appear. All answers look correct.").withStyle(ChatFormatting.GOLD));
            }
            if (!exam.enraged()[1] && boss.getHealth() < boss.getMaxHealth() / 4) {
                exam.enraged()[1] = true;
                boss.heal(boss.getMaxHealth() * 0.2f);
                p.sendSystemMessage(Component.literal("📚 The Author publishes a SECOND EDITION! (+20% health, 300 more pages)").withStyle(ChatFormatting.DARK_RED));
            }
        }
        if (tier >= 7 && !exam.enraged()[0] && boss.getHealth() < boss.getMaxHealth() / 2) {
            exam.enraged()[0] = true;
            boss.addEffect(new MobEffectInstance(MobEffects.SPEED, -1, 0));
            if (tier >= 8) boss.addEffect(new MobEffectInstance(MobEffects.STRENGTH, -1, 0));
            p.sendSystemMessage(Component.literal(tier >= 8 ? "🔥 \"That's not what it says on page 1.204!\" The Author is furious!"
                    : gp ? "⚖ The Controlearts found an irregularity. They speed up!" : "💼 The Chairman smells a deficit. They speed up!").withStyle(ChatFormatting.DARK_RED));
        }
    }

    private static void discardAdds(Exam exam, MinecraftServer server) {
        for (UUID id : exam.adds()) discard(server, id);
    }

    /** Removes a mob whatever dimension it is in: the player may have left for another one. */
    private static void discard(MinecraftServer server, UUID id) {
        for (ServerLevel l : server.getAllLevels()) {
            Entity a = l.getEntity(id);
            if (a != null) a.discard();
        }
    }

    /** True if this mob belongs to an exam that is still going on (see Leftovers). */
    static boolean isRunning(UUID mob) {
        for (Exam x : EXAMS.values()) if (x.examiners().contains(mob) || x.adds().contains(mob)) return true;
        return false;
    }

    /** An examiner died: when it was the last one of a fight, whoever was taking it passes. */
    public static void onDeath(LivingEntity dead, MinecraftServer server) {
        if (!dead.entityTags().contains(TAG)) return;
        Iterator<Map.Entry<UUID, Exam>> it = EXAMS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Exam> e = it.next();
            Exam exam = e.getValue();
            if (!exam.examiners().remove(dead.getUUID())) continue;
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            if (!exam.examiners().isEmpty()) {
                if (p != null) p.sendSystemMessage(Component.literal("✔ " + dead.getName().getString() + " is satisfied. " + exam.examiners().size() + " to go.").withStyle(ChatFormatting.GREEN));
                continue;
            }
            exam.bar().removeAllPlayers();
            discardAdds(exam, server);
            it.remove();
            if (p != null) {
                if (exam.kind() == Kind.RANK) p.sendSystemMessage(Component.literal("✅ Exam passed!").withStyle(ChatFormatting.GREEN));
                exam.onPass().accept(p);
            }
        }
    }

    public static void clear() {
        EXAMS.values().forEach(x -> x.bar().removeAllPlayers());
        EXAMS.clear();
    }
}
