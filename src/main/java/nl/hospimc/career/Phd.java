package nl.hospimc.career;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import nl.hospimc.HospiMC;
import nl.hospimc.registry.ModItems;

import java.util.List;

/**
 * The PhD: an optional side quest next to the rank ladder, from ASO / HAIO / ANIOS up.
 *
 * Enroll at a Study Desk, then write {@link #PAPERS_NEEDED} papers. Each paper costs "research data"
 * ({@link #dataItem()} + {@link #fileItem()}, handed in only when the paper is accepted). Most of the time Reviewer 2
 * shows up and you have to beat them first. With enough papers you defend in public against a jury of three.
 * While you're enrolled you live on a PhD salary: trade-ins pay {@link #SALARY_CUT_PCT}% less.
 * Passing gives "Dr." in front of your name, +2 max health and +5% study XP for good, and Professor requires it.
 *
 * TODO(extraction calls): research data is a stand-in (Blood Samples + Patient Files) until the calls/raids
 * thread adds casusverslagen and the Klinisch bioloog; swap {@link #dataItem()}/{@link #fileItem()} then.
 */
public final class Phd {
    /** stage: 0 = never enrolled, 1 = enrolled (writing papers), 2 = doctor. */
    public record PhdData(int stage, int papers) {
        public static final PhdData NONE = new PhdData(0, 0);
        public static final Codec<PhdData> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.optionalFieldOf("stage", 0).forGetter(PhdData::stage),
                Codec.INT.optionalFieldOf("papers", 0).forGetter(PhdData::papers)
        ).apply(i, PhdData::new));
    }

    public static final AttachmentType<PhdData> DATA = AttachmentRegistry.create(
            HospiMC.id("phd"), b -> b.persistent(PhdData.CODEC).copyOnDeath().initializer(() -> PhdData.NONE));

    public static final int PAPERS_NEEDED = 3;
    public static final int DATA_COUNT = 6;
    public static final int FILE_COUNT = 2;
    /** Chance that a submitted paper goes to Reviewer 2 (a boss fight) instead of being accepted straight away. */
    public static final float REVIEWER_2_CHANCE = 0.65f;
    public static final int SALARY_CUT_PCT = 30;
    public static final int STUDY_BONUS_PCT = 5;
    private static final Identifier HEALTH_MOD = HospiMC.id("phd_health");
    private static final String TEAM_DR = "hospimc_dr";
    private static final String TEAM_PROF = "hospimc_prof";

    private Phd() {}

    public static void init() { /* forces the attachment type to register */ }

    public static Item dataItem() { return ModItems.BLOOD_SAMPLE; }
    public static Item fileItem() { return ModItems.PATIENT_FILE; }

    public static PhdData get(ServerPlayer p) {
        PhdData d = p.getAttached(DATA);
        return d == null ? PhdData.NONE : d;
    }

    private static void set(ServerPlayer p, PhdData d) { p.setAttached(DATA, d); }

    /** Admin: the PhD never happened. Career.applyStats takes the hearts and the title off. */
    static void reset(ServerPlayer p) { p.removeAttached(DATA); }

    public static boolean isDoctor(ServerPlayer p) { return get(p).stage() >= 2; }
    public static boolean isEnrolled(ServerPlayer p) { return get(p).stage() == 1; }

    /** ASO, HAIO and ANIOS (tier 4) and everyone above can do a PhD. */
    public static boolean mayEnroll(Rank r) { return r.tier >= 4; }

    public static int salaryCutPct(ServerPlayer p) { return isEnrolled(p) ? SALARY_CUT_PCT : 0; }
    public static int studyBonusPct(ServerPlayer p) { return isDoctor(p) ? STUDY_BONUS_PCT : 0; }

    public static String costText() {
        return DATA_COUNT + "× Blood Sample + " + FILE_COUNT + "× Patient File";
    }

    private static boolean hasData(ServerPlayer p) {
        return Career.countItem(p, dataItem()) >= DATA_COUNT && Career.countItem(p, fileItem()) >= FILE_COUNT;
    }

    /** What the desk button would do next, for its label and tooltip. */
    public static List<String> statusLines(ServerPlayer p) {
        PhdData d = get(p);
        if (d.stage() >= 2) return List.of("You are a Doctor of Philosophy.", "+2 hearts, +5% study XP, \"Dr.\" title.");
        if (d.stage() == 0) {
            if (!mayEnroll(Career.rank(p))) return List.of("Available from ASO / HAIO / ANIOS.");
            return List.of("Click to enroll. Your promotor promises", "it will only take a few papers.",
                    "While enrolled: PhD salary (trade-ins -" + SALARY_CUT_PCT + "%).",
                    "Reward: \"Dr.\" title, +2 hearts, +5% study XP.", "Required for Professor.");
        }
        if (d.papers() < PAPERS_NEEDED) return List.of("Papers: " + d.papers() + "/" + PAPERS_NEEDED,
                "Click to submit a paper (" + costText() + ").", "Reviewer 2 may want to have a word.");
        return List.of("Papers: " + d.papers() + "/" + PAPERS_NEEDED, "Click to start your public defense:", "a jury of three, all at once.");
    }

    /** What the PhD button does next. */
    public enum Step { ENROLL, PAPER, DEFEND, DONE }

    public static Step nextStep(ServerPlayer p) {
        PhdData d = get(p);
        return d.stage() >= 2 ? Step.DONE : d.stage() == 0 ? Step.ENROLL : d.papers() < PAPERS_NEEDED ? Step.PAPER : Step.DEFEND;
    }

    /** Why the step can't be done right now, or null. */
    public static String blocker(ServerPlayer p, Step step) {
        if (nl.hospimc.world.Exams.inExam(p)) return "Finish your current exam first.";
        return switch (step) {
            case DONE -> "You already have a PhD. Nobody calls you \"Dr.\" anyway.";
            case ENROLL -> mayEnroll(Career.rank(p)) ? null : "You can only start a PhD as ASO, HAIO or ANIOS (or higher).";
            case PAPER -> hasData(p) ? null : "Not enough research data. A paper needs " + costText() + ".";
            case DEFEND -> null;
        };
    }

    /** The Study Desk's PhD button: enroll, submit a paper, or defend, whatever comes next. */
    public static void deskAction(ServerPlayer p) {
        PhdData d = get(p);
        String why = blocker(p, nextStep(p));
        if (why != null) {
            p.sendSystemMessage(Component.literal(why).withStyle(ChatFormatting.RED));
            return;
        }
        if (d.stage() == 0) {
            set(p, new PhdData(1, 0));
            p.sendSystemMessage(Component.literal("🎓 You signed up for a PhD. Your promotor says it will \"only take a few papers\".").withStyle(ChatFormatting.LIGHT_PURPLE));
            p.sendSystemMessage(Component.literal("   Write " + PAPERS_NEEDED + " papers (" + costText() + " each), then defend. Until then: PhD salary, trade-ins pay "
                    + SALARY_CUT_PCT + "% less.").withStyle(ChatFormatting.GRAY));
            return;
        }
        if (d.papers() < PAPERS_NEEDED) {
            submitPaper(p);
            return;
        }
        nl.hospimc.world.Exams.startDefense(p, Phd::graduate);
    }

    private static void submitPaper(ServerPlayer p) {
        if (p.getRandom().nextFloat() >= REVIEWER_2_CHANCE) {
            acceptPaper(p, "✅ Accepted with minor revisions! Reviewer 2 was on holiday.");
            return;
        }
        p.sendSystemMessage(Component.literal("📨 Your paper went out for review... and Reviewer 2 picked it up.").withStyle(ChatFormatting.GOLD));
        nl.hospimc.world.Exams.startReviewer2(p, pl -> {
            nl.hospimc.world.Advancements.grant(pl, "reviewer_2");
            acceptPaper(pl, "✅ Reviewer 2 grudgingly accepts your paper (\"but cite my work\").");
        });
    }

    private static void acceptPaper(ServerPlayer p, String message) {
        if (!hasData(p)) {
            p.sendSystemMessage(Component.literal("Accepted, but you lost your research data on the way. Bring " + costText() + " and submit again.").withStyle(ChatFormatting.RED));
            return;
        }
        Career.removeItem(p, dataItem(), DATA_COUNT);
        Career.removeItem(p, fileItem(), FILE_COUNT);
        PhdData d = get(p);
        set(p, new PhdData(1, d.papers() + 1));
        p.sendSystemMessage(Component.literal(message + " Papers: " + (d.papers() + 1) + "/" + PAPERS_NEEDED).withStyle(ChatFormatting.GREEN));
        if (d.papers() + 1 >= PAPERS_NEEDED)
            p.sendSystemMessage(Component.literal("🎓 That's enough papers. Book your public defense at a Study Desk.").withStyle(ChatFormatting.LIGHT_PURPLE));
        p.level().playSound(null, p.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1f, 1f);
    }

    private static void graduate(ServerPlayer p) {
        set(p, new PhdData(2, get(p).papers()));
        applyStats(p);
        updateTitle(p);
        p.heal(p.getMaxHealth());
        p.level().playSound(null, p.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1f, 1f);
        p.sendSystemMessage(Component.literal("🎓 The jury congratulates you: you are now a Doctor! +2 hearts and +5% study XP, for good.").withStyle(ChatFormatting.LIGHT_PURPLE));
        p.level().getServer().getPlayerList().broadcastSystemMessage(Component.literal("🎓 ").append(p.getName().copy().withStyle(ChatFormatting.BOLD))
                .append(Component.literal(" defended their PhD and is now Dr. " + p.getPlainTextName() + "!").withStyle(ChatFormatting.LIGHT_PURPLE)), false);
    }

    /** Re-applies the PhD's +2 max health (on join and after the defense). */
    public static void applyStats(ServerPlayer p) {
        AttributeInstance hp = p.getAttribute(Attributes.MAX_HEALTH);
        if (hp == null) return;
        if (isDoctor(p)) hp.addOrReplacePermanentModifier(new AttributeModifier(HEALTH_MOD, 2.0, AttributeModifier.Operation.ADD_VALUE));
        else hp.removeModifier(HEALTH_MOD);
    }

    /**
     * "Dr." (and "Prof. Dr." for professors) in front of the player's name in chat, the tab list and above their head,
     * through a scoreboard team. Players in another (vanilla) team keep that one.
     */
    /** The "Dr." and "Prof. Dr." nametag teams: titles only, their members are not allies. */
    public static boolean isTitleTeam(net.minecraft.world.scores.Team team) {
        return team != null && (team.getName().equals(TEAM_DR) || team.getName().equals(TEAM_PROF));
    }

    public static void updateTitle(ServerPlayer p) {
        MinecraftServer server = p.level().getServer();
        Scoreboard sb = server.getScoreboard();
        String name = p.getScoreboardName();
        PlayerTeam current = sb.getPlayersTeam(name);
        boolean ours = current == null || current.getName().equals(TEAM_DR) || current.getName().equals(TEAM_PROF);
        if (!ours) return;
        String want = !isDoctor(p) ? null : Career.rank(p).isProfessor() ? TEAM_PROF : TEAM_DR;
        if (want == null) {
            if (current != null) sb.removePlayerFromTeam(name, current);
            return;
        }
        if (current != null && current.getName().equals(want)) return;
        PlayerTeam team = sb.getPlayerTeam(want);
        if (team == null) {
            team = sb.addPlayerTeam(want);
            team.setPlayerPrefix(Component.literal(want.equals(TEAM_PROF) ? "Prof. Dr. " : "Dr. ")
                    .withStyle(want.equals(TEAM_PROF) ? ChatFormatting.GOLD : ChatFormatting.LIGHT_PURPLE));
        }
        sb.addPlayerToTeam(name, team);
    }
}
