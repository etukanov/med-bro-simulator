package nl.hospimc.world;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.cubemob.Slime;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import nl.hospimc.block.FurnitureBlock;
import nl.hospimc.block.TlLampBlock;
import nl.hospimc.registry.ModBlocks;
import nl.hospimc.worldgen.PlaceStructure;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The Studentenkot: every doorbell brings one student down, the dishes in the kitchen are alive, and the Landlord lives in the cellar.
 * Beat him and the deposits come back. The coordinates are those of kot() in tools/explorable_places.py.
 */
public final class Kot extends Place {
    static final String LANDLORD = "The Landlord";
    private static final String STUDENT = "hospimc_kot_";
    private static final BlockPos DOOR = new BlockPos(16, 1, 19), HALLWAY = new BlockPos(16, 1, 17), CELLAR = new BlockPos(15, -4, 13);
    private static final int WALK_DOWN = 40, RENT = 650, XP = 25;
    /** Each hit that lands makes the next one this much harder, up to the maximum. */
    private static final double INDEXATION = 1.08, MOST = 2, DAMAGE = 4, HEALTH = 90;
    private static final String[] ANSWERS = {"\"Is that the pizza?\"", "\"It's OPEN!\" It isn't.", "\"Wasn't me. I was at a lecture.\"", "\"If it's about the noise: which noise?\"", "\"Five minutes! I have an exam in January!\""};

    /** Students on their way down: number and when they get there. */
    private final Map<Integer, Long> coming = new HashMap<>();
    private double index = 1;
    private boolean dark;

    Kot(ServerLevel level, PoolElementStructurePiece piece) {
        super(PlaceStructure.Place.STUDENTENKOT, level, piece);
        lights(true);
    }

    @Override
    void tick(List<ServerPlayer> players, long now) {
        for (var e : List.copyOf(coming.entrySet())) if (now >= e.getValue()) {
            coming.remove(e.getKey());
            arrive(e.getKey(), players);
        }
        if (tickBoss(players)) {
            if (!dark && boss.getHealth() < boss.getMaxHealth() / 2) cutPower(players);
            return;
        }
        if (now % 10 != 0) return;
        BlockPos box = all(ModBlocks.DEPOSIT_BOX).getFirst().pos();
        if (!level.getBlockState(box).is(ModBlocks.DEPOSIT_BOX)) return;   // the deposits are back: he won't be
        List<ServerPlayer> below = players.stream().filter(p -> !p.isCreative() && isIn(p, 8, -5, 7, 20, -2, 18)).toList();
        if (below.isEmpty()) return;
        index = 1;
        fight(LANDLORD, "\"No visitors after ten. And you owe me for the stairs.\"", at(CELLAR), HEALTH, DAMAGE, Items.PAPER, below.getFirst(), below, ChatFormatting.GOLD, BossEvent.BossBarColor.YELLOW);
    }

    @Override
    boolean use(ServerPlayer p, BlockPos pos, Block block, BlockHitResult hit) {
        if (block == ModBlocks.KOT_BELLS) {
            if (!Places.tooSoon(p, 12)) ring(p, pos, button(level.getBlockState(pos), pos, hit) + 1);
            return true;
        }
        if (block != ModBlocks.DIRTY_DISHES) return false;
        dishes(p, pos);
        return true;
    }

    // ── the bells ──

    /** Which of the eight buttons, from the top left to the bottom right. */
    private static int button(BlockState state, BlockPos pos, BlockHitResult hit) {
        Vec3 v = hit.getLocation().subtract(Vec3.atLowerCornerOf(pos));
        Direction right = state.getValue(FurnitureBlock.FACING).getCounterClockWise();
        boolean second = (v.x - 0.5) * right.getStepX() + (v.z - 0.5) * right.getStepZ() > 0;
        return Math.clamp(Math.round((12.25 - v.y * 16) / 3), 0, 3) * 2 + (second ? 1 : 0);
    }

    private Mob student(int n) {
        return level.getEntitiesOfClass(Mob.class, AABB.of(box).inflate(24), m -> m.isAlive() && m.entityTags().contains(STUDENT + n)).stream().findFirst().orElse(null);
    }

    private void ring(ServerPlayer p, BlockPos pos, int n) {
        sound(pos, SoundEvents.NOTE_BLOCK_BIT.value(), 1f, 0.6f + n * 0.1f);
        Mob m = student(n);
        String line = m == null ? "🔔 Room " + n + ". Nobody. You know exactly why." : coming.containsKey(n) ? "🔔 \"COMING! Jeez.\""
                : !inRoom(m) ? "🔔 Room " + n + " is already down here somewhere." : "🔔 " + m.getName().getString() + ": " + ANSWERS[level.getRandom().nextInt(ANSWERS.length)];
        p.sendOverlayMessage(Component.literal(line).withStyle(ChatFormatting.YELLOW));
        if (m == null || coming.containsKey(n) || !inRoom(m)) return;
        coming.put(n, level.getServer().getTickCount() + (long) WALK_DOWN);
        sound(at(18, 5, 12), SoundEvents.WOODEN_DOOR_OPEN, 1f, 0.8f);
    }

    /** Not in the hallway or outside. */
    private boolean inRoom(Mob m) { return isIn(m, 7, 5, 6, 21, 22, 19) || isIn(m, 8, 1, 7, 13, 3, 18) || isIn(m, 14, 1, 7, 15, 3, 12); }

    private void arrive(int n, List<ServerPlayer> players) {
        Mob m = student(n);
        if (m == null) return;
        Vec3 to = Vec3.atBottomCenterOf(at(HALLWAY));
        m.teleportTo(to.x, to.y, to.z);
        sound(at(HALLWAY), SoundEvents.WOODEN_DOOR_OPEN, 1.5f, 0.8f);
        BlockState door = level.getBlockState(at(DOOR));
        if (door.getBlock() instanceof DoorBlock d) d.setOpen(null, level, door, at(DOOR), true);
        players.stream().filter(p -> !p.isCreative()).min(Comparator.comparingDouble(p -> p.distanceToSqr(m))).ifPresent(m::setTarget);
    }

    /** Which button of the bells somebody at home pressed. */
    public static void ringAtHome(ServerPlayer p, BlockPos pos, BlockHitResult hit) {
        if (Places.tooSoon(p, 20)) return;
        int n = button(p.level().getBlockState(pos), pos, hit) + 1;
        p.level().playSound(null, pos, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 2f, 0.6f + n * 0.1f);
        UUID hospital = Claims.ownerAt(p.level(), pos);
        Component line = Component.literal("🔔 " + p.getPlainTextName() + " rings bell " + n + (hospital == null ? "." : " at the hospital.")).withStyle(ChatFormatting.YELLOW);
        for (ServerPlayer other : p.level().getServer().getPlayerList().getPlayers())
            if (hospital != null && Claims.isMember(other, hospital) || other.level() == p.level() && other.blockPosition().closerThan(pos, 24)) other.sendOverlayMessage(line);
    }

    // ── the dishes ──

    private void dishes(ServerPlayer p, BlockPos pos) {
        for (StructureBlockInfo i : all(ModBlocks.DIRTY_DISHES)) if (level.getBlockState(i.pos()).is(ModBlocks.DIRTY_DISHES)) level.removeBlock(i.pos(), false);
        level.setBlockAndUpdate(pos, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
        fill(pos, "studentenkot");
        sound(pos, SoundEvents.DECORATED_POT_SHATTER.value(), 2f, 0.7f);
        level.sendParticles(ParticleTypes.ITEM_SLIME, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 40, 0.6, 0.4, 0.6, 0.1);
        BlockPos floor = at(11, 1, 9);
        if (mob(EntityTypes.SLIME, "Lasagne (2019)", floor, 16, p) instanceof Slime s) {
            s.setSize(2, true);
            s.setCustomNameVisible(true);
        }
        for (int i = 0; i < 3; i++) mob(EntityTypes.SILVERFISH, "Something From the Sink", at(10 + i, 1, 8 + i % 2), 8, p);
        p.sendSystemMessage(Component.literal("🍽 You touched the dishes. The dishes touch you back.").withStyle(ChatFormatting.GREEN));
    }

    // ── the landlord ──

    @Override
    void bossHit(ServerPlayer victim) {
        index = Math.min(MOST, index * INDEXATION);
        boss.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(DAMAGE * index);
        victim.sendOverlayMessage(Component.literal("📈 Indexation! The rent is now €" + Math.round(RENT * index) + ". So is the next hit.").withStyle(ChatFormatting.RED));
    }

    private void cutPower(List<ServerPlayer> players) {
        dark = true;
        lights(false);
        sound(boss.blockPosition(), SoundEvents.BEACON_DEACTIVATE, 2f, 0.7f);
        tell(players, "☠ The Landlord: \"Electricity is NOT included.\"", ChatFormatting.GOLD);
        for (ServerPlayer p : players) if (p.distanceToSqr(boss) < 24 * 24) p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0, false, false));
        boss.addEffect(new MobEffectInstance(MobEffects.GLOWING, MobEffectInstance.INFINITE_DURATION, 0, false, false));   // so you can still find him
    }

    private void lights(boolean on) {
        dark = !on;
        for (StructureBlockInfo i : all(ModBlocks.TL_LAMP)) {
            BlockState now = level.getBlockState(i.pos());
            if (now.is(ModBlocks.TL_LAMP)) put(i.pos(), now.setValue(TlLampBlock.LIT, on && i.state().getValue(TlLampBlock.LIT)));
        }
    }

    @Override
    void endFight() {
        super.endFight();
        if (dark) lights(true);
    }

    @Override
    void won(List<ServerPlayer> players) {
        StructureBlockInfo box = all(ModBlocks.DEPOSIT_BOX).getFirst();
        openChest(box.pos(), box.state().getValue(FurnitureBlock.FACING), "studentenkot_deposit");
        reward(players, "deposit_returned", XP, "🔑 The deposits are back. Eight of them, minus wear, tear and \"administration\".");
    }
}
