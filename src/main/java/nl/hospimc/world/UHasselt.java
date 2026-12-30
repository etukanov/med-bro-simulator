package nl.hospimc.world;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import nl.hospimc.block.SiteSwitchBlock;
import nl.hospimc.registry.ModBlocks;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

/**
 * The UHasselt during a Studentengeneeskunde call: get a student card, sit through a lecture that runs over, pass a multiple choice exam with guess
 * correction and hand it in at the dean's office. Drawn by tools/uhasselt.py.
 */
final class UHasselt extends Site {
    enum Steps implements Step {
        CARD("Get a student card at the info desk"),
        LECTURE("Start the projector in the aula"),
        EXAM("Take the exam in the exam hall"),
        HAND_IN("Hand in your exam at the dean's office (top floor of Gebouw E)"),
        CORRECTING("Go to the agora of Gebouw E for your result");

        private final String objective;
        Steps(String objective) { this.objective = objective; }

        @Override
        public String objective() { return objective; }

        @Override
        public boolean counts() { return this == LECTURE || this == HAND_IN; }
    }

    /** Seconds a lecture takes, how many "last" slides come after that, and how long each of those is. */
    private static final int LECTURE = 30, EXTRA_SLIDES = 2, SLIDE = 10;
    private static final int PASS = 4, WRONG_ANSWER = 3, GUARDS = 5;
    /** Ticks: how long the exam hall thinks about an answer, and the dean about the whole exam. */
    private static final int THINK_TICKS = 50, CORRECT_TICKS = 160;
    private static final String BOARD_TAG = "hospimc_exam_board";
    /** In the drawing: the middle of the agora, the floor of the aula from corner to corner, and the exam hall's board. */
    private static final BlockPos AGORA = new BlockPos(63, 1, 24), AULA_FROM = new BlockPos(3, 0, 3), AULA_TO = new BlockPos(25, 9, 21), BOARD = new BlockPos(36, 5, 5);

    /** How many of the patients turn up before the exam, and before the walk to the dean: the others are waiting further on. */
    private static final double LECTURE_SHARE = 0.4, EXAM_SHARE = 0.7;

    private boolean lecturing, deserted;
    private int sat, score;
    private long answeredAt, handedInAt;
    private List<Integer> questions = List.of();
    private int asked;
    private MultipleChoice question;

    UHasselt(ServerLevel level, PoolElementStructurePiece piece) { super(Kind.UHASSELT, level, piece); }

    @Override
    void reset() {
        step = Steps.CARD;
        lecturing = deserted = false;
        sat = score = asked = 0;
        question = null;
        questions = shuffled(IntStream.range(0, MultipleChoice.COUNT).boxed().toList(), level.getRandom());
        gates(ModBlocks.ENTRY_GATE, false);
        wipeBoard();
    }

    @Override
    String arrival() { return "The glass hall is open, the rest is for students only. Get a student card at the info desk, on the right behind the front door."; }

    private int lectureLength() { return LECTURE + EXTRA_SLIDES * SLIDE; }

    @Override
    String objective() {
        if (step == Steps.LECTURE && lecturing) return "Stay in the aula: " + (sat < LECTURE ? LECTURE - sat + " s" : "\"one last slide\"");
        if (step == Steps.EXAM) return "Exam: " + score + "/" + PASS + " points. Press A, B, C or D under the board";
        return step.objective();
    }

    @Override
    void tick(Raid raid, List<ServerPlayer> inZone, long now) {
        switch ((Steps) step) {
            case CARD -> keep(ModBlocks.INFO_DESK);
            case LECTURE -> {
                keep(ModBlocks.PROJECTOR);
                raid.waves(inZone, LECTURE_SHARE);
                if (lecturing) lecture(raid, inZone);
            }
            case EXAM -> {
                keep(ModBlocks.ANSWER_BOX);
                raid.waves(inZone, EXAM_SHARE);
                if (question == null && now - answeredAt >= THINK_TICKS) ask(raid);
            }
            case HAND_IN -> {
                keep(ModBlocks.HAND_IN_TRAY);
                raid.waves(inZone);
            }
            case CORRECTING -> { if (now - handedInAt >= CORRECT_TICKS) raid.boss(inZone.getFirst()); }
        }
    }

    // ── the lecture ──

    private void lecture(Raid raid, List<ServerPlayer> inZone) {
        BlockPos a = at(AULA_FROM), b = at(AULA_TO), projector = all(ModBlocks.PROJECTOR).getFirst().pos();
        AABB aula = AABB.encapsulatingFullBlocks(a, b);
        if (inZone.stream().noneMatch(p -> aula.contains(p.position()))) {
            if (!deserted) raid.say("🎓 \"Where is everybody going? Attendance is mandatory!\" The lecture waits until somebody is back in the aula.", ChatFormatting.GRAY);
            deserted = true;
            return;
        }
        deserted = false;
        sat++;
        if (sat % 4 == 0) level.playSound(null, projector, SoundEvents.VILLAGER_AMBIENT, SoundSource.BLOCKS, 1.2f, 0.6f);
        int over = sat - LECTURE;
        if (over >= 0 && over < EXTRA_SLIDES * SLIDE && over % SLIDE == 0) {
            raid.say(over == 0 ? "🎓 \"I see we're out of time. One last slide.\"" : "🎓 \"And this is REALLY the last one.\"", ChatFormatting.AQUA);
            raid.ambush(inZone.stream().filter(p -> aula.contains(p.position())).findFirst().orElseThrow(), 2);
        }
        if (sat < lectureLength()) return;
        if (raid.kills() < raid.killsNeeded() / 3) {
            sat = lectureLength() - 2;   // somebody in the front row still has a question
            return;
        }
        lecturing = false;
        for (StructureBlockInfo i : all(ModBlocks.PROJECTOR)) put(i.pos(), i.state());
        level.playSound(null, projector, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 2f, 0.8f);
        answeredAt = level.getGameTime();
        raid.next(Steps.EXAM, "🎓 \"Any questions? No? The exam is now, in the hall next door.\" You need " + PASS + " points. A wrong answer costs you one: that's the guess correction.");
    }

    // ── the exam ──

    private void ask(Raid raid) {
        question = MultipleChoice.ask(questions.get(asked++ % questions.size()), level.getRandom());
        for (StructureBlockInfo i : all(ModBlocks.ANSWER_BOX)) put(i.pos(), i.state());
        writeBoard();
        level.playSound(null, at(BOARD), SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.BLOCKS, 2f, 1.2f);
        raid.say(question.line(), ChatFormatting.GOLD);
    }

    /** The answer boxes from A to D, which stand from left to right. */
    private List<BlockPos> boxes() { return all(ModBlocks.ANSWER_BOX).stream().map(StructureBlockInfo::pos).sorted(Comparator.comparingDouble(p -> p.distSqr(at(0, 1, 5)))).toList(); }

    private String answer(Raid raid, ServerPlayer p, BlockPos pos) {
        if (question == null) return "📝 One moment, the next question is being photocopied.";
        int given = boxes().indexOf(pos);
        put(pos, level.getBlockState(pos).setValue(SiteSwitchBlock.LIT, true));
        MultipleChoice q = question;
        question = null;
        answeredAt = level.getGameTime();
        if (given == q.right()) {
            score++;
            level.playSound(null, pos, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 1f, 1.5f);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 1.3, pos.getZ() + 0.5, 12, 0.5, 0.3, 0.5, 0);
            if (score < PASS) {
                raid.say("✔ " + q.rightAnswer() + ". " + score + "/" + PASS + ".", ChatFormatting.GREEN);
                return null;
            }
            wipeBoard();
            raid.next(Steps.HAND_IN, "✔ " + q.rightAnswer() + ". " + p.getPlainTextName() + " puts the pen down: that's a pass, for now. Hand it in at the dean's office, on the top floor of Gebouw E at the end of de straat.");
            return null;
        }
        boolean lost = score > 0;
        score = Math.max(0, score - 1);
        level.playSound(null, pos, SoundEvents.VILLAGER_NO, SoundSource.BLOCKS, 1.5f, 0.7f);
        raid.say("✘ " + p.getPlainTextName() + " says " + MultipleChoice.letter(given) + ". It was " + q.rightAnswer() + (lost ? ". Guess correction: one point off, " + score + "/" + PASS + "." : ". You can't go below zero, but you're trying."), ChatFormatting.RED);
        raid.ambush(p, WRONG_ANSWER);
        return null;
    }

    private void wipeBoard() {
        for (Display.TextDisplay d : level.getEntitiesOfClass(Display.TextDisplay.class, new AABB(at(BOARD)).inflate(4), d -> d.entityTags().contains(BOARD_TAG))) d.discard();
    }

    /** The question on the blackboard, in fixed letters. */
    private void writeBoard() {
        wipeBoard();
        MutableComponent text = Component.literal(question.text() + "\n").withStyle(ChatFormatting.WHITE);
        for (int i = 0; i < question.answers().size(); i++) text.append(Component.literal("\n" + MultipleChoice.letter(i) + ")  ").withStyle(ChatFormatting.GOLD)).append(Component.literal(question.answers().get(i)).withStyle(ChatFormatting.WHITE));
        Vec3 front = Vec3.atBottomCenterOf(at(BOARD)), wall = Vec3.atBottomCenterOf(at(BOARD.north()));
        Vec3 out = front.subtract(wall);
        CompoundTag tag = new CompoundTag();
        tag.store("text", ComponentSerialization.CODEC, level.registryAccess().createSerializationContext(NbtOps.INSTANCE), text);
        tag.putString("billboard", "fixed");
        tag.putInt("line_width", 280);
        tag.putString("alignment", "left");
        tag.putInt("background", 0);
        tag.store("transformation", com.mojang.math.Transformation.EXTENDED_CODEC, new com.mojang.math.Transformation(new org.joml.Vector3f(), new org.joml.Quaternionf(), new org.joml.Vector3f(2.2f), new org.joml.Quaternionf()));
        Display.TextDisplay d = EntityTypes.TEXT_DISPLAY.create(level, EntitySpawnReason.EVENT);
        d.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
        Vec3 pos = wall.add(out.scale(0.56));
        d.snapTo(pos.x, pos.y, pos.z, (float) BossMoves.yaw(out), 0);
        d.addTag(BOARD_TAG);
        level.addFreshEntity(d);
    }

    // ── what they click ──

    @Override
    String use(Raid raid, ServerPlayer p, BlockPos pos, Block block) {
        if (block == ModBlocks.INFO_DESK) {
            if (step != Steps.CARD) return "🎓 \"One card per student. Yes, the photo has to stay like that.\"";
            for (StructureBlockInfo i : all(ModBlocks.INFO_DESK)) put(i.pos(), i.state().setValue(SiteSwitchBlock.LIT, true));
            gates(ModBlocks.ENTRY_GATE, true);
            level.playSound(null, pos, SoundEvents.VILLAGER_WORK_CARTOGRAPHER, SoundSource.BLOCKS, 1.5f, 1.2f);
            raid.next(Steps.LECTURE, "🎓 " + p.getPlainTextName() + " has a student card. The photo is from the worst day of their life. The gates are open, and you're late: the lecture is in the aula, on your left across de straat. Start the projector.");
        } else if (block == ModBlocks.ENTRY_GATE) return "🎓 Students only. Student cards are at the info desk.";
        else if (block == ModBlocks.PROJECTOR) {
            if (step != Steps.LECTURE) return step == Steps.CARD ? "🎓 Guests can't use the projector. Student card first." : "🎓 No more slides. Please, no more slides.";
            if (lecturing) return "🎓 \"I'm on slide 12 of 142. Sit down.\"";
            lecturing = true;
            put(pos, level.getBlockState(pos).setValue(SiteSwitchBlock.LIT, true));
            level.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.5f, 1.4f);
            raid.say("🎓 \"Good morning. I'll keep it short.\" The lecture takes " + LECTURE + " seconds. Stay in the aula, and keep the back row quiet.", ChatFormatting.AQUA);
        } else if (block == ModBlocks.ANSWER_BOX) return step == Steps.EXAM ? answer(raid, p, pos) : ((Steps) step).ordinal() < Steps.EXAM.ordinal() ? "📝 The exam hasn't started. Follow the lecture first." : "📝 Pens down. You passed.";
        else if (block == ModBlocks.HAND_IN_TRAY) {
            if (((Steps) step).ordinal() < Steps.HAND_IN.ordinal()) return "📥 Hand in what? You haven't passed anything yet.";
            if (step != Steps.HAND_IN) return "📥 It's being corrected. Wait in the agora.";
            if (raid.kills() < raid.killsNeeded()) return "📥 There are still students waiting for you. Treat " + (raid.killsNeeded() - raid.kills()) + " more first.";
            handedInAt = level.getGameTime();
            put(pos, level.getBlockState(pos).setValue(SiteSwitchBlock.LIT, true));
            level.playSound(null, pos, SoundEvents.BOOK_PUT, SoundSource.BLOCKS, 2f, 0.7f);
            raid.next(Steps.CORRECTING, "📥 Handed in. \"Results within six weeks.\" Or right now: something with a red pen is waiting for you in the agora, downstairs.");
            raid.ambush(p, GUARDS);
        }
        return null;
    }

    @Override
    void open() {
        gates(ModBlocks.ENTRY_GATE, true);
        wipeBoard();
    }

    @Override
    void skip(long now) {
        open();
        handedInAt = now - CORRECT_TICKS;
        step = Steps.CORRECTING;
    }

    /** The agora. */
    @Override
    int[][] bossRoom() { return new int[][] {{52, -1, 13, 74, 4, 35}}; }

    @Override
    BlockPos bossSpot() { return at(AGORA); }

    /** The exam committee meets: nobody in there has ever changed a grade. */
    @Override
    void halfHealth(Raid raid, Mob boss) {
        String[] committee = {"The Ombudsperson", "The Second Chance Exam", "The Deliberation"};
        List<BlockPos> chairs = new ArrayList<>(List.of(at(AGORA.offset(-4, 0, -4)), at(AGORA.offset(4, 0, -4)), at(AGORA.offset(0, 0, 5))));
        for (int i = 0; i < committee.length; i++) raid.friend(EntityTypes.SKELETON, committee[i], chairs.get(i), 14, Items.PAPER, boss);
        raid.say("☠ De Giscorrectie: \"I hereby call the exam committee.\" The Ombudsperson, the Second Chance Exam and the Deliberation take their seats.", ChatFormatting.DARK_PURPLE);
    }
}
