package nl.hospimc.world;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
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
import nl.hospimc.block.SiteSwitchBlock;
import nl.hospimc.registry.ModBlocks;

import java.util.List;

/**
 * De Mutualiteit during a Verzekeringsgeneeskunde call: take a form, get it stamped at three lokets in whatever order they feel like today, then ring
 * at Loket 4. Drawn by tools/mutualiteit.py: one loket on every floor, loket 1 on the ground floor.
 */
final class Mutualiteit extends Site {
    enum Steps implements Step {
        FORM("Take a form at the machine by the front door"),
        STAMPS("Get your form stamped"),
        BELL("Ring the bell at Loket 4 (top floor)"),
        BREAK("Wait for the clerk of Loket 4");

        private final String objective;
        Steps(String objective) { this.objective = objective; }

        @Override
        public String objective() { return objective; }

        @Override
        public boolean counts() { return this == STAMPS || this == BELL; }
    }

    private static final int STAMPS = 3, FLOOR = 5, GUARDS = 5;
    /** Seconds somebody has to stay at a loket, and how close. */
    private static final int WAIT = 25, NEAR = 8;
    /** "Back in 5 minutes": ticks until the clerk is really back. */
    private static final int BREAK_TICKS = 200;
    /** In the drawing: the carpet in front of Loket 4. */
    private static final BlockPos LOKET_4 = new BlockPos(21, 16, 26);
    private static final String[] FORMS = {"36B", "0.0.7", "704N", "E111", "Annex 82", "K9", "4711"};

    private List<Integer> order = List.of(1, 2, 3);
    private int stamps, waited;
    private boolean stamping, deserted;
    private long rang;

    Mutualiteit(ServerLevel level, PoolElementStructurePiece piece) { super(Kind.MUTUALITEIT, level, piece); }

    /** Lokets are numbered from the ground floor up. */
    private int loket(BlockPos pos) { return height(pos.getY()) / FLOOR + 1; }

    private void light(int loket, boolean on) {
        for (StructureBlockInfo i : all(ModBlocks.LOKET)) if (loket(i.pos()) == loket) put(i.pos(), i.state().setValue(SiteSwitchBlock.LIT, on));
    }

    @Override
    void reset() {
        step = Steps.FORM;
        order = shuffled(List.of(1, 2, 3), level.getRandom());
        stamps = waited = 0;
        stamping = deserted = false;
        gates(ModBlocks.BOUWHEK, false);
    }

    /** The square in front: the only solid ground around. */
    @Override
    BlockPos landing() { return at(kind.doorstep); }

    @Override
    String arrival() { return "The front door is at Y " + floor(1) + ". Nobody goes upstairs without a form: the machine is right behind the door."; }

    @Override
    String objective() {
        if (step != Steps.STAMPS) return step.objective();
        return stamping ? "Stay at Loket " + order.get(stamps) + ": " + Math.max(1, WAIT - waited) + " s" : "Get stamp " + (stamps + 1) + "/" + STAMPS + " at Loket " + order.get(stamps) + " (" + floorName(order.get(stamps)) + ")";
    }

    private static String floorName(int loket) { return new String[]{"ground floor", "first floor", "second floor", "top floor"}[loket - 1]; }

    @Override
    void tick(Raid raid, List<ServerPlayer> inZone, long now) {
        switch ((Steps) step) {
            case FORM -> keep(ModBlocks.TICKET_MACHINE);
            case STAMPS -> {
                if (raid.kills() < raid.killsNeeded()) raid.waves(inZone);
                if (stamping) stamp(raid, inZone);
            }
            case BELL -> { if (raid.kills() < raid.killsNeeded()) raid.waves(inZone); }
            case BREAK -> { if (now - rang >= BREAK_TICKS) raid.boss(inZone.getFirst()); }
        }
    }

    private void stamp(Raid raid, List<ServerPlayer> inZone) {
        int loket = order.get(stamps);
        StructureBlockInfo desk = all(ModBlocks.LOKET).stream().filter(i -> loket(i.pos()) == loket).toList().get(2);   // the middle of five
        if (inZone.stream().noneMatch(p -> Math.abs(p.getY() - desk.pos().getY()) < 3 && p.blockPosition().distSqr(desk.pos()) < NEAR * NEAR)) {
            if (!deserted) raid.say("🪟 Loket " + loket + ": \"Hello? If nobody's here I'm closing.\"", ChatFormatting.GRAY);
            deserted = true;
            return;
        }
        deserted = false;
        waited++;
        if (waited % 4 == 0) level.playSound(null, desk.pos(), SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1.5f, 0.8f);
        int goal = (int) Math.ceil(raid.killsNeeded() * (stamps + 1) / (STAMPS + 1.0));
        if (waited < WAIT) return;
        if (raid.kills() < goal) {
            waited = WAIT - 2;   // still busy with everybody else who's in here
            return;
        }
        light(loket, false);
        level.playSound(null, desk.pos(), SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 1f, 1.4f);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, desk.pos().getX() + 0.5, desk.pos().getY() + 1.5, desk.pos().getZ() + 0.5, 12, 1, 0.3, 0.3, 0);
        stamps++;
        stamping = false;
        waited = 0;
        if (stamps == STAMPS) raid.next(Steps.BELL, "🖨 STAMP! That's three. Now it only has to be handed in at Loket 4, on the top floor. There's a bell.");
        else raid.next(Steps.STAMPS, "🖨 STAMP! \"And now form " + form() + ", at Loket " + order.get(stamps) + ".\"");
    }

    private String form() { return FORMS[level.getRandom().nextInt(FORMS.length)]; }

    @Override
    String use(Raid raid, ServerPlayer p, BlockPos pos, Block block) {
        if (block == ModBlocks.TICKET_MACHINE) {
            if (step != Steps.FORM) return "📄 One form per illness.";
            gates(ModBlocks.BOUWHEK, true);
            level.playSound(null, pos, SoundEvents.VILLAGER_WORK_CARTOGRAPHER, SoundSource.BLOCKS, 1.5f, 1.2f);
            raid.next(Steps.STAMPS, "📄 " + p.getPlainTextName() + " has form " + form() + ", in five colours. It needs three stamps. \"First Loket " + order.getFirst() + ". No, I don't know why either.\"");
        } else if (block == ModBlocks.BOUWHEK) return "🚧 Not without a form. The machine is by the front door.";
        else if (block == ModBlocks.LOKET) {
            int loket = loket(pos);
            if (step == Steps.FORM) return "🪟 \"Do you have a form? No form, no loket.\"";
            if (step == Steps.BREAK) return "🪟 \"Back in 5 minutes.\"";
            if (loket == STAMPS + 1) {
                if (step != Steps.BELL) return "🔔 \"Back in 5 minutes.\" You don't have all your stamps anyway.";
                if (raid.kills() < raid.killsNeeded()) return "🔔 There's a queue. Treat " + (raid.killsNeeded() - raid.kills()) + " more first.";
                rang = level.getGameTime();
                level.playSound(null, pos, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 3f, 1.6f);
                raid.next(Steps.BREAK, "🔔 Ding. Somewhere behind the shutter a coffee cup is put down, very slowly.");
                raid.ambush(p, GUARDS);
                return null;
            }
            if (step != Steps.STAMPS) return "🪟 \"You've had my stamp. Next!\"";
            if (order.indexOf(loket) < stamps) return "🪟 \"You've had my stamp. Next!\"";
            if (loket != order.get(stamps)) return "🪟 \"Wrong loket. You need Loket " + order.get(stamps) + ", " + floorName(order.get(stamps)) + ".\"";
            if (stamping) return "🪟 \"One moment please.\" Treat the others in the meantime.";
            stamping = true;
            light(loket, true);
            level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 2f, 0.7f);
            raid.say("🪟 Loket " + loket + ": \"Let me see. One moment please.\" Stay close, or the shutter comes down.", ChatFormatting.AQUA);
        }
        return null;
    }

    @Override
    void open() { gates(ModBlocks.BOUWHEK, true); }

    @Override
    void skip(long now) {
        open();
        rang = now - BREAK_TICKS;
        step = Steps.BREAK;
    }

    @Override
    BlockPos bossSpot() {
        light(STAMPS + 1, true);
        return at(LOKET_4);
    }

    /** The colleagues of the other lokets, who never help anybody. */
    @Override
    void halfHealth(Raid raid, Mob boss) {
        for (int i = 1; i <= STAMPS; i++) raid.friend(EntityTypes.WITHER_SKELETON, "The Clerk of Loket " + i, at(LOKET_4.offset(0, 0, 2 * i - 4)), 14, Items.PAPER, boss);
        raid.say("☠ The Clerk of Loket 4: \"COLLEAGUES! This one says we made a MISTAKE!\" Lokets 1, 2 and 3 are open after all.", ChatFormatting.DARK_PURPLE);
    }
}
