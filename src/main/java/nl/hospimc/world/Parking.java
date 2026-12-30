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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import nl.hospimc.block.FurnitureBlock;
import nl.hospimc.block.SiteSwitchBlock;
import nl.hospimc.block.TlLampBlock;
import nl.hospimc.registry.ModBlocks;

import java.util.ArrayList;
import java.util.List;

/**
 * The hospital car park during a Geriatrie call: take a ticket, find three lost visitors by their honking cars, pay on level -5, and get out in the
 * dark. Drawn by tools/parking.py: the floor of level -n is 1 + 5n blocks under the grass.
 */
final class Parking extends Site {
    enum Steps implements Step {
        TICKET("Take a ticket at the barrier (level -1)"),
        CARS("Find the honking car"),
        PAY("Pay at the machine on level -5"),
        UP("Get back up to the exit on level -1, in the dark");

        private final String objective;
        Steps(String objective) { this.objective = objective; }

        @Override
        public String objective() { return objective; }

        @Override
        public boolean counts() { return this == CARS || this == PAY; }
    }

    private static final int CARS = 3, GUARDS = 5, LURKERS = 3, LURK_SECONDS = 12, LURKS = 4, ANGRY_DRIVERS = 5;

    private List<BlockPos> cars = List.of();
    private int found, dark;

    Parking(ServerLevel level, PoolElementStructurePiece piece) { super(Kind.PARKING, level, piece); }

    /** 1 for level -1. */
    private int storey(int y) { return Math.max(1, Math.min(5, (-height(y) + 3) / 5)); }

    @Override
    void reset() {
        step = Steps.TICKET;
        found = dark = 0;
        gates(ModBlocks.SLAGBOOM, false);
        lights(true);
        // Three cars on three different levels, further down every time. Never on the first one.
        List<Integer> levels = shuffled(List.of(2, 3, 4, 5), level.getRandom()).subList(0, CARS).stream().sorted().toList();
        List<BlockPos> pick = new ArrayList<>();
        for (int l : levels) shuffled(all(ModBlocks.LICENSE_PLATE), level.getRandom()).stream().map(StructureBlockInfo::pos).filter(p -> storey(p.getY()) == l).findFirst().ifPresent(pick::add);
        cars = List.copyOf(pick);
    }

    private void lights(boolean on) {
        for (StructureBlockInfo i : all(ModBlocks.TL_LAMP)) {
            BlockState now = level.getBlockState(i.pos());
            if (now.is(ModBlocks.TL_LAMP)) put(i.pos(), now.setValue(TlLampBlock.LIT, on && i.state().getValue(TlLampBlock.LIT)));
        }
    }

    private void honk(BlockPos car, boolean on) {
        BlockState now = level.getBlockState(car);
        if (now.is(ModBlocks.LICENSE_PLATE)) put(car, now.setValue(SiteSwitchBlock.LIT, on));
    }

    @Override
    String arrival() { return "Drive down the ramp and take a ticket, or the barrier stays shut. Three visitors went in to look for their car. Listen for the horn."; }

    @Override
    String objective() { return step == Steps.CARS && found < cars.size() ? step.objective() + " " + (found + 1) + "/" + cars.size() + " (level -" + storey(cars.get(found).getY()) + ")" : step.objective(); }

    @Override
    void tick(Raid raid, List<ServerPlayer> inZone, long now) {
        switch ((Steps) step) {
            case TICKET -> keep(ModBlocks.TICKET_MACHINE);
            case CARS -> {
                raid.waves(inZone, (found + 1) / (CARS + 1.0));   // some for every level
                BlockPos car = cars.get(found);
                boolean loud = now / 20 % 3 != 2;   // honk, honk, breathe
                honk(car, loud);
                if (!loud) return;
                level.playSound(null, car, SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(), SoundSource.BLOCKS, 3f, 1.6f);
                level.sendParticles(ParticleTypes.NOTE, car.getX() + 0.5, car.getY() + 1.5, car.getZ() + 0.5, 1, 0.3, 0.2, 0.3, 1);
            }
            case PAY -> raid.waves(inZone);
            case UP -> {
                ServerPlayer up = inZone.stream().filter(p -> closed().isInside(p.blockPosition()) && storey(p.blockPosition().getY()) == 1).findFirst().orElse(null);
                if (up != null) {
                    raid.boss(up);
                    return;
                }
                if (++dark % LURK_SECONDS == 0 && dark <= LURK_SECONDS * LURKS) raid.ambush(inZone.get(level.getRandom().nextInt(inZone.size())), LURKERS);
            }
        }
    }

    @Override
    String use(Raid raid, ServerPlayer p, BlockPos pos, Block block) {
        if (block == ModBlocks.TICKET_MACHINE) {
            if (step != Steps.TICKET) return "🎫 You have a ticket. Don't lose it. A lost ticket is €4,000.";
            gates(ModBlocks.SLAGBOOM, true);
            level.playSound(null, pos, SoundEvents.VILLAGER_WORK_CARTOGRAPHER, SoundSource.BLOCKS, 1.5f, 1.2f);
            level.playSound(null, pos, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 2f, 0.6f);
            raid.next(Steps.CARS, "🎫 " + p.getPlainTextName() + " took a ticket. The first hour is free, the rest isn't. Somewhere down there a car is honking: that's the first lost visitor.");
        } else if (block == ModBlocks.SLAGBOOM) return "🅿 Take a ticket first, like everybody else.";
        else if (block == ModBlocks.LICENSE_PLATE) {
            if (step != Steps.CARS) return "🚗 1-JES-009. There's a moss garden on the dashboard.";
            if (!pos.equals(cars.get(found))) return "🚗 Not this one. This one stopped honking in 2011.";
            honk(pos, false);
            found++;
            level.playSound(null, pos, SoundEvents.VILLAGER_CELEBRATE, SoundSource.BLOCKS, 1.5f, 0.7f);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 16, 0.6, 0.5, 0.6, 0);
            raid.ambush(p, LURKERS);
            if (found == cars.size()) raid.next(Steps.PAY, "🚗 That's all three. They'd like to go home, but nobody has paid. The machine is on level -5 and takes coins only. The patients have coins.");
            else raid.next(Steps.CARS, "🚗 Visitor " + found + " of " + cars.size() + " found: \"I only came for the flowers.\" The next one is honking on level -" + storey(cars.get(found).getY()) + ".");
        } else if (block == ModBlocks.PAY_MACHINE) {
            if (((Steps) step).ordinal() < Steps.PAY.ordinal()) return "🅿 Not yet: " + objective().toLowerCase(java.util.Locale.ROOT) + " first.";
            if (step != Steps.PAY) return "🅿 PAID. Thank you. You have 4 minutes to leave.";
            if (raid.kills() < raid.killsNeeded()) return "🅿 Coins only. You're short: treat " + (raid.killsNeeded() - raid.kills()) + " more patients.";
            put(pos, level.getBlockState(pos).setValue(SiteSwitchBlock.LIT, true));
            lights(false);
            dark = 0;
            level.playSound(null, pos, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 4f, 0.6f);
            raid.next(Steps.UP, "🅿 €11,482.50, exact change. Clunk. The lights are on a timer, and you were just too late. Get back up to the exit. You're not alone.");
            raid.ambush(p, GUARDS);
        }
        return null;
    }

    @Override
    void open() {
        gates(ModBlocks.SLAGBOOM, true);
        lights(true);
        for (BlockPos car : cars) honk(car, false);
    }

    @Override
    void skip(long now) {
        gates(ModBlocks.SLAGBOOM, true);
        step = Steps.UP;
        dark = LURK_SECONDS * LURKS;
    }

    /** Right in front of the exit. The lights come back on: this one wants you to see it. */
    /** Level -1, without the ramps. */
    @Override
    int[][] bossRoom() { return new int[][] {{10, -6, 5, 39, -2, 38}, {1, -6, 20, 9, -2, 38}, {40, -6, 23, 46, -2, 38}, {40, -6, 5, 46, -2, 11}}; }

    @Override
    BlockPos bossSpot() {
        lights(true);
        return at(12, -5, 24);
    }

    @Override
    void halfHealth(Raid raid, Mob boss) {
        List<StructureBlockInfo> parked = shuffled(all(ModBlocks.LICENSE_PLATE).stream().filter(i -> storey(i.pos().getY()) == 1).toList(), level.getRandom());
        int n = Math.min(ANGRY_DRIVERS, parked.size());
        for (int i = 0; i < n; i++) {
            BlockPos car = parked.get(i).pos();
            level.playSound(null, car, SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(), SoundSource.BLOCKS, 3f, 1.2f);
            raid.friend(EntityTypes.ZOMBIE_VILLAGER, "Angry Driver", car.relative(parked.get(i).state().getValue(FurnitureBlock.FACING)), 12, Items.PAPER, boss);
        }
        raid.say("☠ The Barrier: \"TICKET. NOT. VALID.\" Every driver on level -1 gets out to have a word with you.", ChatFormatting.DARK_PURPLE);
    }
}
