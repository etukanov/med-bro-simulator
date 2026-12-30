package nl.hospimc.world;

import net.minecraft.core.BlockPos;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import nl.hospimc.block.FurnitureBlock;
import nl.hospimc.block.MorgueDrawerBlock;
import nl.hospimc.block.NumberBlock;
import nl.hospimc.block.TlLampBlock;
import nl.hospimc.registry.ModBlocks;

import java.util.ArrayList;
import java.util.List;

/**
 * The Jessa Ziekenhuis bouwwerf during a Longziekten call: which step the team is at, and everything in the building that moves
 * with it (stair fences, lamps, drawers, the number display). Where things are comes from the structure's own template.
 */
final class Bouwwerf extends Site {
    /** The raid, step by step. The boss comes after CALLED. */
    enum Steps implements Step {
        TICKET("Take a ticket in the waiting hall"),
        POWER("Pull the power lever in the basement"),
        WARD("Clear the ward on the first floor"),
        NEXT("Press NEXT on the director's desk (second floor)"),
        CALLED("Go back to the waiting hall");

        private final String objective;
        Steps(String objective) { this.objective = objective; }

        @Override
        public String objective() { return objective; }

        @Override
        public boolean counts() { return this == WARD; }
    }

    /** What the display says when you arrive, and whose turn it is at the end. */
    static final int SERVING = 12, LONGEST_WAITING = 743;
    /** Ticks between the NEXT button and the boss getting up. */
    static final int CALL_TICKS = 160;
    private static final int GUARDS = 5;

    long calledAt;
    private int tickets = LONGEST_WAITING;

    Bouwwerf(ServerLevel level, PoolElementStructurePiece piece) { super(Kind.BOUWWERF, level, piece); }

    /** Everything back in its place for a new team: patients seated, drawers shut, stairs closed, lights out. */
    @Override
    void reset() {
        step = Steps.TICKET;
        show(SERVING);
        fences(false);
        lights(false);
    }

    /** Opens or closes the fences around the stairs (the ones along the street stay shut). */
    void fences(boolean open) { gates(ModBlocks.BOUWHEK, open); }

    private void lights(boolean on) {
        for (StructureBlockInfo i : all(ModBlocks.TL_LAMP)) {
            BlockState now = level.getBlockState(i.pos());
            if (now.is(ModBlocks.TL_LAMP)) put(i.pos(), now.setValue(TlLampBlock.LIT, on));
        }
    }

    void show(int number) {
        for (StructureBlockInfo i : all(ModBlocks.NUMBER_DISPLAY)) if (level.getBlockEntity(i.pos()) instanceof NumberBlock.Entity e) e.set(number);
    }

    int nextTicket() { return ++tickets; }

    /** The lever is down: lights on, and the drawers of the morgue slide open. Returns where somebody can climb out. */
    List<BlockPos> power() {
        lights(true);
        for (StructureBlockInfo i : all(ModBlocks.EMERGENCY_GENERATOR)) {
            put(i.pos(), i.state().setValue(BlockStateProperties.LIT, true));
            level.playSound(null, i.pos(), SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 2f, 0.6f);
        }
        List<BlockPos> out = new ArrayList<>();
        for (StructureBlockInfo i : all(ModBlocks.MORGUE_DRAWER)) {
            if (!level.getBlockState(i.pos()).is(ModBlocks.MORGUE_DRAWER) || i.pos().getY() != floor(-5) || (i.pos().getX() + i.pos().getZ()) % 2 != 0) continue;
            put(i.pos(), i.state().setValue(MorgueDrawerBlock.OPEN, true));
            level.playSound(null, i.pos(), SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1.5f, 0.6f);
            out.add(i.pos().relative(i.state().getValue(FurnitureBlock.FACING), 2));
        }
        return out;
    }

    /** An iron lung or a bed on the ward, not right next to the player, whose owner can climb out; null when the player isn't on that floor. */
    BlockPos wardBed(BlockPos player, RandomSource r) {
        if (Math.abs(player.getY() - floor(6)) > 2 || !box.isInside(player)) return null;
        List<BlockPos> beds = new ArrayList<>();
        for (Block b : List.of(ModBlocks.IRON_LUNG, ModBlocks.HOSPITAL_BED)) for (StructureBlockInfo i : all(b)) {
            double d = i.pos().distSqr(player);
            if (i.pos().getY() == floor(6) && i.state().getValue(BlockStateProperties.BED_PART) == BedPart.HEAD && d > 16 && d < 26 * 26
                    && level.getBlockState(i.pos().above()).isAir() && level.getBlockState(i.pos().above(2)).isAir()) beds.add(i.pos().above());
        }
        if (beds.isEmpty()) return null;
        BlockPos bed = beds.get(r.nextInt(beds.size()));
        level.playSound(null, bed, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 1f, 0.6f);
        return bed;
    }

    /** NEXT: the display races through 71 years of patients. */
    void roll(long now) {
        double t = Math.min(1, (now - calledAt) / (CALL_TICKS * 0.8));
        show((int) Math.round(SERVING + (LONGEST_WAITING - SERVING) * t * t));
        for (StructureBlockInfo i : all(ModBlocks.NUMBER_DISPLAY)) level.playSound(null, i.pos(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 2f, t < 1 ? 1.4f : 0.7f);
    }

    /** Number 743 gets up: his seat is a normal bench from now on. Null if he has left it already. */
    /** The waiting hall; its window side is round. */
    @Override
    int[][] bossRoom() { return new int[][] {{38, 0, 11, 49, 6, 23}, {50, 0, 12, 51, 6, 22}, {52, 0, 13, 52, 6, 21}, {53, 0, 15, 53, 6, 19}}; }

    @Override
    BlockPos bossSpot() {
        for (StructureBlockInfo i : all(ModBlocks.NUMBER_743)) {
            if (!level.getBlockState(i.pos()).is(ModBlocks.NUMBER_743)) continue;
            put(i.pos(), ModBlocks.RECEPTION_BENCH.defaultBlockState().setValue(FurnitureBlock.FACING, i.state().getValue(FurnitureBlock.FACING)));
            return i.pos().relative(i.state().getValue(FurnitureBlock.FACING));
        }
        return null;
    }

    /** Everybody still on a bench in the waiting hall stands up. Returns where. */
    List<BlockPos> standUp() {
        List<BlockPos> out = new ArrayList<>();
        BlockPos seat = all(ModBlocks.NUMBER_743).getFirst().pos();
        for (StructureBlockInfo i : all(ModBlocks.WAITING_PATIENT)) {
            if (i.pos().getY() != seat.getY() || i.pos().distSqr(seat) > 14 * 14 || !level.getBlockState(i.pos()).is(ModBlocks.WAITING_PATIENT)) continue;
            level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, i.pos(), Block.getId(i.state()));
            put(i.pos(), ModBlocks.RECEPTION_BENCH.defaultBlockState().setValue(FurnitureBlock.FACING, i.state().getValue(FurnitureBlock.FACING)));
            out.add(i.pos().above());
        }
        return out;
    }

    @Override
    String arrival() { return "The stairs are fenced off: nobody goes up or down without a number. Take one at the ticket machine: through the front door, then right."; }

    @Override
    void open() { fences(true); }

    @Override
    void skip(long now) {
        fences(true);
        step = Steps.CALLED;
    }

    @Override
    BlockPos patientSpot(ServerPlayer target, RandomSource r) {
        return step == Steps.WARD ? wardBed(target.blockPosition(), r) : Calls.spotNear(level, target.blockPosition(), 8, 16);
    }

    @Override
    void tick(Raid raid, List<ServerPlayer> inZone, long now) {
        if (step == Steps.TICKET) keep(ModBlocks.TICKET_MACHINE);   // can be taken home as furniture, but not while the raid still needs it
        switch ((Steps) step) {
            case TICKET, NEXT -> { }
            case POWER -> { if (raid.kills() < raid.killsNeeded() / 2) raid.waves(inZone); }   // the rest is waiting on the ward
            case WARD -> {
                if (raid.kills() < raid.killsNeeded()) raid.waves(inZone);
                else raid.next(Steps.NEXT, "🛏 The ward is quiet. Somebody still has to call the next patient: the director's desk is one floor up, on the red carpet.");
            }
            case CALLED -> {
                roll(now);
                if (now - calledAt >= CALL_TICKS) raid.boss(inZone.getFirst());
            }
        }
    }

    @Override
    String use(Raid raid, ServerPlayer p, BlockPos pos, Block block) {
        if (block == ModBlocks.TICKET_MACHINE) {
            if (step != Steps.TICKET) return "🎫 One ticket per patient, please.";
            int number = nextTicket();
            fences(true);
            level.playSound(null, pos, SoundEvents.VILLAGER_WORK_CARTOGRAPHER, SoundSource.BLOCKS, 1.5f, 1.5f);
            level.playSound(null, pos, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 2f, 0.7f);
            raid.next(Steps.POWER, "🎫 " + p.getPlainTextName() + " is number " + number + ". Now serving: 0" + SERVING
                    + ". The builders open the stairs, but there's no power: the generator is in the basement, in the boiler room.");
        } else if (block == ModBlocks.EMERGENCY_GENERATOR) {
            if (step == Steps.TICKET) return "⚡ \"Do you have a number?\" Take a ticket in the waiting hall first.";
            if (step != Steps.POWER) return "⚡ It's running. Don't touch it, nobody knows how it works.";
            List<BlockPos> drawers = power();
            raid.next(Steps.WARD, "⚡ Lights on! The morgue drawers were on the same circuit. They're behind you.");
            for (int i = 0; i < Math.min(drawers.size(), GUARDS); i++) raid.patient(p, drawers.get(i));
        } else if (block == ModBlocks.NEXT_BUTTON) {
            if (((Steps) step).ordinal() < Steps.NEXT.ordinal()) return "🔴 Not yet: " + step.objective().toLowerCase(java.util.Locale.ROOT) + " first.";
            if (step == Steps.NEXT) {
                calledAt = level.getGameTime();
                level.setBlock(pos, level.getBlockState(pos).setValue(nl.hospimc.block.SiteSwitchBlock.LIT, true), Block.UPDATE_ALL);
                level.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 2f, 0.6f);
                raid.next(Steps.CALLED, "📢 \"Number seven hundred and forty-three. Number 743, to the waiting hall, please.\" The director's secretaries want a word with you too.");
                raid.ambush(p, GUARDS);
            }
        } else if (block == ModBlocks.NUMBER_DISPLAY) return "It only listens to the button on the director's desk.";
        else if (block == ModBlocks.BOUWHEK) return "🚧 The builders only let you through with a number: " + Steps.TICKET.objective().toLowerCase(java.util.Locale.ROOT) + ".";
        return null;
    }

    /** Everybody who was still waiting stands up, right behind Number 743. */
    @Override
    void halfHealth(Raid raid, Mob boss) {
        List<BlockPos> up = standUp();
        for (BlockPos pos : up) raid.friend(EntityTypes.SKELETON, "Very Patient Patient", pos, 10, Items.PAPER, boss);
        raid.say(up.isEmpty() ? "☠ Number 743: \"Who's with me?\" The waiting hall is empty. Awkward." : "☠ Number 743: \"They're letting people jump the QUEUE!\" The whole waiting hall stands up.", ChatFormatting.DARK_PURPLE);
    }
}
