package nl.hospimc.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import nl.hospimc.block.BouwhekBlock;
import nl.hospimc.block.FurnitureBlock;
import nl.hospimc.block.MorgueDrawerBlock;
import nl.hospimc.block.NumberBlock;
import nl.hospimc.block.TlLampBlock;
import nl.hospimc.registry.ModBlocks;
import nl.hospimc.worldgen.BouwwerfStructure;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The Jessa Ziekenhuis bouwwerf during a Longziekten call: which step the team is at, and everything in the building that moves
 * with it (stair fences, lamps, drawers, the number display). Where things are comes from the structure's own template.
 */
final class Bouwwerf {
    /** The raid, step by step. The boss comes after CALLED. */
    enum Step {
        TICKET("Take a ticket in the waiting hall"),
        POWER("Pull the power lever in the basement"),
        WARD("Clear the ward on the first floor"),
        NEXT("Press NEXT on the director's desk (second floor)"),
        CALLED("Go back to the waiting hall");

        final String objective;
        Step(String objective) { this.objective = objective; }
    }

    /** What the display says when you arrive, and whose turn it is at the end. */
    static final int SERVING = 12, LONGEST_WAITING = 743;
    /** Ticks between the NEXT button and the boss getting up. */
    static final int CALL_TICKS = 160;
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    final ServerLevel level;
    final BoundingBox box;
    private final PoolElementStructurePiece piece;
    private final Map<Block, List<StructureBlockInfo>> blocks = new HashMap<>();
    Step step = Step.TICKET;
    long calledAt;
    private int tickets = LONGEST_WAITING;

    private Bouwwerf(ServerLevel level, PoolElementStructurePiece piece) {
        this.level = level;
        this.piece = piece;
        this.box = piece.getBoundingBox();
    }

    /** The building whose start lies in the chunk of pos, or null. */
    static Bouwwerf startingAt(ServerLevel level, BlockPos pos) {
        var structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(BouwwerfStructure.KEY);
        return structure == null ? null : of(level, level.getChunk(pos).getStartForStructure(structure));
    }

    /** The building around pos, or null. */
    static Bouwwerf around(ServerLevel level, BlockPos pos) {
        var structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(BouwwerfStructure.KEY);
        return structure == null ? null : of(level, level.structureManager().getStructureAt(pos, structure));
    }

    private static Bouwwerf of(ServerLevel level, StructureStart start) {
        return start != null && !start.getPieces().isEmpty() && start.getPieces().getFirst() instanceof PoolElementStructurePiece p ? new Bouwwerf(level, p) : null;
    }

    /** Whether this step is about treating patients, so whether there is something to count. */
    boolean counts() { return step == Step.WARD; }

    BlockPos centre() { return box.getCenter(); }

    /** Every place in the building where this kind of block belongs, with the state it was built in. */
    private List<StructureBlockInfo> all(Block block) {
        return blocks.computeIfAbsent(block, b -> level.getStructureTemplateManager().getOrEmpty(BouwwerfStructure.ID)
                .filterBlocks(piece.getPosition(), new StructurePlaceSettings().setRotation(piece.getRotation()), b));
    }

    private int floor(int y) { return box.minY() + BouwwerfStructure.GROUND + y; }

    /** Everything back in its place for a new team: patients seated, drawers shut, stairs closed, lights out. */
    void reset() {
        step = Step.TICKET;
        for (Block b : List.of(ModBlocks.TICKET_MACHINE, ModBlocks.NUMBER_DISPLAY, ModBlocks.EMERGENCY_GENERATOR, ModBlocks.NEXT_BUTTON,
                ModBlocks.WAITING_PATIENT, ModBlocks.NUMBER_743, ModBlocks.MORGUE_DRAWER)) for (StructureBlockInfo i : all(b)) put(i.pos(), i.state());
        show(SERVING);
        fences(false);
        lights(false);
    }

    private void put(BlockPos pos, BlockState state) { if (level.getBlockState(pos) != state) level.setBlock(pos, state, QUIET); }

    /** Opens or closes the fences around the stairs (the ones along the street stay shut). */
    void fences(boolean open) {
        for (StructureBlockInfo i : all(ModBlocks.BOUWHEK)) if (i.state().getValue(BouwhekBlock.OPEN)) put(i.pos(), i.state().setValue(BouwhekBlock.OPEN, open));
    }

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

    /** The ticket machine can be taken home as furniture, but not while the raid still needs it. */
    void keepTicketMachine() {
        if (step == Step.TICKET) for (StructureBlockInfo i : all(ModBlocks.TICKET_MACHINE)) put(i.pos(), i.state());
    }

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

    /** Number 743 gets up: his seat is a normal bench from now on. Returns where he stands, or null if he has left it already. */
    BlockPos leaveSeat() {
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
}
