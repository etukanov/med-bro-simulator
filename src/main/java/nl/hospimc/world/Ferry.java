package nl.hospimc.world;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import nl.hospimc.block.BouwhekBlock;
import nl.hospimc.block.BristolChartBlock;
import nl.hospimc.block.FurnitureBlock;
import nl.hospimc.block.SiteSwitchBlock;
import nl.hospimc.registry.ModBlocks;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** MS Norovirus during an Infectieziekten call: wash your hands, close the buffets, find Patient Zero by the chart on the cabin, sound the horn. Drawn by tools/ms_norovirus.py. */
final class Ferry extends Site {
    enum Steps implements Step {
        GEL("Wash your hands at the hand gel, all of you"),
        BUFFETS("Close the seafood buffets"),
        CABINS("Find Patient Zero: a type 7 on the chart"),
        HORN("Sound the horn on the bridge"),
        CALLED("Go to the pool deck");

        private final String objective;
        Steps(String objective) { this.objective = objective; }

        @Override
        public String objective() { return objective; }

        @Override
        public boolean counts() { return this == BUFFETS || this == CABINS; }
    }

    private static final int BUFFETS = 3, GUARDS = 5, WRONG_CABIN = 2, DINNER_GUESTS = 8;
    /** Ticks between the horn and the cook. */
    private static final int CALL_TICKS = 160;
    /** In the drawing: behind the pool bar, the top of the last stairs, and the helideck. */
    private static final BlockPos BAR = new BlockPos(36, 14, 20), STAIRS = new BlockPos(45, 14, 17), HELIDECK = new BlockPos(72, 6, 20);

    private static final int POOL_DECK = BAR.getY() - 2;

    private final Set<UUID> clean = new HashSet<>();
    private final Set<BlockPos> closed = new HashSet<>();
    private BlockPos patientZero;
    private long calledAt;

    Ferry(ServerLevel level, PoolElementStructurePiece piece) { super(Kind.FERRY, level, piece); }

    @Override
    void reset() {
        step = Steps.GEL;
        clean.clear();
        closed.clear();
        gates(ModBlocks.QUARANTINE_TAPE, false);
        List<StructureBlockInfo> charts = shuffled(all(ModBlocks.BRISTOL_CHART), level.getRandom());
        patientZero = charts.getFirst().pos();
        for (StructureBlockInfo i : charts) put(i.pos(), i.state().setValue(BristolChartBlock.TYPE, i.pos().equals(patientZero) ? 7 : 1 + level.getRandom().nextInt(6)));
    }

    @Override
    String arrival() { return "The ship is in quarantine: nobody gets past the tape with dirty hands. There is hand gel in the lobby, behind the helideck, and by the stairs up from the car deck."; }

    @Override
    String objective() { return step == Steps.BUFFETS ? step.objective() + " (" + closed.size() + "/" + BUFFETS + ")" : step.objective(); }

    @Override
    void tick(Raid raid, List<ServerPlayer> inZone, long now) {
        switch ((Steps) step) {
            case GEL -> {
                keep(ModBlocks.HAND_GEL);
                washed(raid);
            }
            case BUFFETS -> raid.waves(inZone, (closed.size() + 1) / (BUFFETS + 1.0));   // some for every deck
            case CABINS, HORN -> raid.waves(inZone);
            case CALLED -> { if (now - calledAt >= CALL_TICKS) raid.boss(inZone.getFirst()); }
        }
    }

    /** Opens the tape once everybody of the team who is on board has clean hands. */
    private void washed(Raid raid) {
        if (step != Steps.GEL || clean.isEmpty()) return;
        List<ServerPlayer> dirty = aboard(raid).stream().filter(p -> !clean.contains(p.getUUID())).toList();
        if (!dirty.isEmpty()) return;
        gates(ModBlocks.QUARANTINE_TAPE, true);
        raid.next(Steps.BUFFETS, "🧴 Clean hands, the tape comes off. The source is the seafood buffet, three of them. Nobody lets you close one while they're still eating: treat the guests first.");
    }

    private List<ServerPlayer> aboard(Raid raid) {
        return raid.team().stream().filter(p -> p.level() == level && p.isAlive() && !p.isSpectator() && closed().isInside(p.blockPosition())).toList();
    }

    @Override
    String use(Raid raid, ServerPlayer p, BlockPos pos, Block block) {
        if (block == ModBlocks.HAND_GEL) {
            if (!clean.add(p.getUUID())) return "🧴 Clean enough. You're a doctor, not a surgeon.";
            if (step == Steps.GEL) {
                washed(raid);
                if (step == Steps.GEL) raid.say("🧴 " + p.getPlainTextName() + " has clean hands. Now the rest of you.", ChatFormatting.AQUA);
            }
        } else if (block == ModBlocks.QUARANTINE_TAPE) return "☣ Not with those hands. Hand gel first, everybody.";
        else if (block == ModBlocks.BUFFET) {
            if (step == Steps.GEL) return "☣ Don't touch that. Hand gel first.";
            BlockPos buffet = middle(pos);
            if (closed.contains(buffet)) return "🦐 Closed. It's still moving under there.";
            int goal = (int) Math.ceil(raid.killsNeeded() * (closed.size() + 1) / (BUFFETS + 1.0));
            if (raid.kills() < goal) return "🦐 They're still eating! Treat " + (goal - raid.kills()) + " more first.";
            closed.add(buffet);
            for (StructureBlockInfo i : all(ModBlocks.BUFFET)) if (middle(i.pos()).equals(buffet)) put(i.pos(), i.state().setValue(SiteSwitchBlock.LIT, true));
            level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 2f, 0.6f);
            if (closed.size() == BUFFETS) raid.next(Steps.CABINS, "🦐 All buffets closed. Somebody brought this on board: Patient Zero is in one of the cabins upstairs. Every cabin has a stool chart next to the door. You want a type 7.");
            else {
                raid.say("🦐 Buffet closed, " + (BUFFETS - closed.size()) + " to go. The guests want their money back.", ChatFormatting.AQUA);
                raid.ambush(p, WRONG_CABIN + 1);
            }
        } else if (block == ModBlocks.BRISTOL_CHART) return "📋 " + BristolChartBlock.text(level.getBlockState(pos));
        else if (block == ModBlocks.CABIN_DOOR) return knock(raid, p, pos);
        else if (block == ModBlocks.SHIP_HORN) {
            if (((Steps) step).ordinal() < Steps.HORN.ordinal()) return "📯 Not yet: " + step.objective().toLowerCase(java.util.Locale.ROOT) + " first.";
            if (step != Steps.HORN) return null;
            if (raid.kills() < raid.killsNeeded()) return "📯 Not with sick passengers on deck. Treat " + (raid.killsNeeded() - raid.kills()) + " more first.";
            calledAt = level.getGameTime();
            put(pos, level.getBlockState(pos).setValue(SiteSwitchBlock.LIT, true));
            level.playSound(null, pos, SoundEvents.RAID_HORN.value(), SoundSource.BLOCKS, 16f, 0.5f);
            raid.next(Steps.CALLED, "📯 HOOOOONK. \"This is your captain. The kitchen is closed until further notice.\" Somebody in the kitchen doesn't agree, and he's on his way to the pool.");
            raid.ambush(p, GUARDS);
        }
        return null;
    }

    private String knock(Raid raid, ServerPlayer p, BlockPos pos) {
        if (((Steps) step).ordinal() < Steps.CABINS.ordinal()) return "🚪 \"Occupied!\" The buffets first.";
        if (step != Steps.CABINS) return "🚪 \"Room service?\" No.";
        BlockPos chart = all(ModBlocks.BRISTOL_CHART).stream().map(StructureBlockInfo::pos).min(Comparator.comparingDouble(pos::distSqr)).orElseThrow();
        for (StructureBlockInfo i : all(ModBlocks.CABIN_DOOR)) if (i.pos().getX() == pos.getX() && i.pos().getZ() == pos.getZ()) put(i.pos(), i.state().setValue(BouwhekBlock.OPEN, true));
        level.playSound(null, pos, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1.5f, 0.8f);
        BlockPos in = pos.relative(level.getBlockState(pos).getValue(FurnitureBlock.FACING).getOpposite(), 2).atY(floor(10));
        if (chart.equals(patientZero)) {
            raid.next(Steps.HORN, "🤢 Patient Zero! He had the mussels. Twice. Now warn the ship: the horn is on the bridge, all the way up.");
            return null;
        }
        for (int i = 0; i < WRONG_CABIN; i++) raid.patient(p, in);
        return "🚪 Wrong cabin. They were asleep. " + BristolChartBlock.text(level.getBlockState(chart));
    }

    /** The middle of the buffet this block is part of (each is two rows of five). */
    private BlockPos middle(BlockPos pos) {
        int[] rows = {18, 24, 30};
        BlockPos best = null;
        for (int x : rows) {
            BlockPos m = at(x, 6, 20);
            if (best == null || m.distSqr(pos) < best.distSqr(pos)) best = m;
        }
        return best;
    }

    @Override
    void open() {
        gates(ModBlocks.QUARANTINE_TAPE, true);
        for (StructureBlockInfo i : all(ModBlocks.CABIN_DOOR)) put(i.pos(), i.state().setValue(BouwhekBlock.OPEN, true));
    }

    @Override
    void skip(long now) {
        open();
        calledAt = now - CALL_TICKS;
        step = Steps.CALLED;
    }

    /** The pool deck. */
    @Override
    int[][] bossRoom() { return new int[][] {{14, POOL_DECK, 12, 67, 27, 28}}; }

    @Override
    BlockPos bossSpot() { return at(BAR); }

    /** Overboard: in the sea or next to the ship. The pool is higher up and doesn't count. */
    @Override
    boolean lost(Mob boss) { return !closed().isInside(boss.blockPosition()) || boss.isInWater() && height(boss.blockPosition().getY()) < POOL_DECK; }

    @Override
    String backAgain() { return "☠ The Ship's Cook: \"MAN OVERBOARD! ... Oh. That was me.\" He's back at the pool bar, and he smells of shrimp."; }

    @Override
    BlockPos landing() { return at(HELIDECK); }

    /** The dinner bell: whoever is still at a table in the restaurant comes up for seconds. */
    @Override
    void halfHealth(Raid raid, Mob boss) {
        int guests = 0;
        for (StructureBlockInfo i : all(ModBlocks.WAITING_PATIENT)) {
            if (guests == DINNER_GUESTS || !level.getBlockState(i.pos()).is(ModBlocks.WAITING_PATIENT)) continue;
            put(i.pos(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            raid.friend(EntityTypes.SKELETON, "Very Hungry Passenger", at(STAIRS.offset(guests % 2, 0, guests / 2 % 2)), 10, Items.BOWL, boss);
            guests++;
        }
        level.playSound(null, at(STAIRS), SoundEvents.BELL_BLOCK, SoundSource.HOSTILE, 4f, 0.8f);
        raid.say(guests == 0 ? "☠ The Ship's Cook rings the dinner bell. Nobody comes. Even they learned." : "☠ The Ship's Cook: \"DINNER IS SERVED!\" The guests come up the stairs for seconds.", ChatFormatting.DARK_PURPLE);
    }
}
