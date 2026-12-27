package nl.hospimc.world;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import nl.hospimc.block.BouwhekBlock;
import nl.hospimc.block.FurnitureBlock;
import nl.hospimc.registry.ModBlocks;
import nl.hospimc.registry.ModItems;
import nl.hospimc.worldgen.PlaceStructure;

import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Rusthuis Avondrood: turn the drum on the stage and bingo night starts, with the doors shut. The Bingo Caller lights up the squares of the card
 * on the floor (see BossMoves.BingoCall); five in a row wakes everybody who was sitting. The coordinates are those of rusthuis() in
 * tools/explorable_places.py.
 */
public final class Rusthuis extends Place {
    static final String CALLER = "The Bingo Caller";
    static final int SIZE = 5;
    /** The top left block of the card; every square is two by two. */
    private static final int CARD_X = 23, CARD_Z = 11;
    private static final BlockPos STAGE = new BlockPos(28, 2, 6);
    private static final int EMPTY = 20 * 10, XP = 50, NUMBERS = 75;
    /** The numbers that every drum at home has given already. */
    private static final Map<GlobalPos, BitSet> DRAWN = new HashMap<>();

    /** The squares that were called, [column][row]. The one in the middle is free. */
    private final boolean[][] called = new boolean[SIZE][SIZE];
    private long lastInside;

    Rusthuis(ServerLevel level, PoolElementStructurePiece piece) {
        super(PlaceStructure.Place.RUSTHUIS, level, piece);
        shutters(true);
        newCard();
    }

    static void clear() { DRAWN.clear(); }

    @Override
    void tick(List<ServerPlayer> players, long now) {
        if (!tickBoss(players)) return;
        if (players.stream().anyMatch(this::inHall)) lastInside = now;
        else if (now - lastInside > EMPTY) {
            rest();
            tell(players, "🎱 The Bingo Caller packed his numbers. Next game: whenever you turn the drum.", ChatFormatting.GRAY);
        }
    }

    boolean inHall(Entity e) { return isIn(e, 20, 0, 5, 36, 6, 21); }

    @Override
    boolean use(ServerPlayer p, BlockPos pos, Block block, BlockHitResult hit) {
        if (block != ModBlocks.BINGO_DRUM || all(ModBlocks.BINGO_DRUM).stream().noneMatch(i -> i.pos().equals(pos))) return false;
        if (Places.tooSoon(p, 20)) return true;
        sound(pos, SoundEvents.ITEM_FRAME_ROTATE_ITEM, 1.5f, 0.8f);
        if (boss != null) p.sendOverlayMessage(Component.literal("🎱 \"One caller at a time, please!\"").withStyle(ChatFormatting.RED));
        else if (!level.getBlockState(prizes().pos()).is(ModBlocks.PRIZE_TABLE)) p.sendOverlayMessage(Component.literal("🎱 Out of balls. And out of callers.").withStyle(ChatFormatting.GRAY));
        else start(p);
        return true;
    }

    private StructureBlockInfo prizes() { return all(ModBlocks.PRIZE_TABLE).getFirst(); }

    private void start(ServerPlayer p) {
        List<ServerPlayer> inside = level.players().stream().filter(o -> o.isAlive() && !o.isSpectator() && inHall(o)).toList();
        newCard();
        shutters(false);
        lastInside = level.getServer().getTickCount();
        fight(CALLER, "\"Eyes down! And the doors stay SHUT until somebody has a full card.\"", at(STAGE), 160, 6, Items.PAPER, p, inside, ChatFormatting.RED, BossEvent.BossBarColor.RED);
        tell(inside, "🎱 Get off a square when it lights up. Squares stay lit, and five in a row is BINGO. You don't want bingo.", ChatFormatting.YELLOW);
    }

    private void shutters(boolean open) {
        for (StructureBlockInfo i : all(ModBlocks.ROLLER_SHUTTER)) put(i.pos(), i.state().setValue(BouwhekBlock.OPEN, open));
        if (!open) sound(at(28, 2, 21), SoundEvents.IRON_DOOR_CLOSE, 2f, 0.6f);
    }

    // ── the card ──

    /** The square somebody stands on as column * 5 + row, or -1. */
    int squareAt(Entity e) {
        Vec3 v = local(e.position());
        int a = (int) Math.floor((v.x - CARD_X) / 2), b = (int) Math.floor((v.z - CARD_Z) / 2);
        return a >= 0 && a < SIZE && b >= 0 && b < SIZE && v.y < 3 ? a * SIZE + b : -1;
    }

    /** The middle of a square, on the floor. */
    Vec3 middle(int square) { return world(CARD_X + square / SIZE * 2 + 1, 1, CARD_Z + square % SIZE * 2 + 1); }

    /** What he shouts for it: every column has its own letter and its own fifteen numbers. */
    String name(int square) { return "BINGO".charAt(square / SIZE) + "-" + (square / SIZE * 15 + 1 + (square % SIZE) * 3 + level.getRandom().nextInt(3)); }

    private void paint(int square, boolean lit) {
        for (int i = 0; i < 4; i++) {
            BlockPos pos = at(CARD_X + square / SIZE * 2 + i % 2, 0, CARD_Z + square % SIZE * 2 + i / 2);
            BlockState now = level.getBlockState(pos), own = own(square);
            if (now.is(lit ? own.getBlock() : ModBlocks.BINGO_LIGHT)) put(pos, lit ? ModBlocks.BINGO_LIGHT.defaultBlockState() : own);
        }
    }

    /** The color a square was drawn in. */
    private static BlockState own(int square) {
        int a = square / SIZE, b = square % SIZE;
        return (a == 2 && b == 2 ? Blocks.CONCRETE.yellow() : (a + b) % 2 == 1 ? Blocks.CONCRETE.red() : Blocks.CONCRETE.white()).defaultBlockState();
    }

    void light(int square) { paint(square, true); }

    /** The square blew up: it stays lit, and that may be bingo. */
    void mark(int square, List<ServerPlayer> players) {
        called[square / SIZE][square % SIZE] = true;
        if (bingo()) shout(players);
    }

    private boolean isCalled(int a, int b) { return called[a][b] || a == 2 && b == 2; }

    private boolean bingo() {
        boolean down = true, up = true;
        for (int i = 0; i < SIZE; i++) {
            boolean column = true, row = true;
            for (int j = 0; j < SIZE; j++) { column &= isCalled(i, j); row &= isCalled(j, i); }
            if (column || row) return true;
            down &= isCalled(i, i);
            up &= isCalled(i, SIZE - 1 - i);
        }
        return down || up;
    }

    private void newCard() {
        for (int s = 0; s < SIZE * SIZE; s++) {
            called[s / SIZE][s % SIZE] = false;
            paint(s, false);
        }
    }

    private void shout(List<ServerPlayer> players) {
        int up = 0;
        for (StructureBlockInfo i : all(ModBlocks.BINGO_REGULAR)) {
            Vec3 v = local(Vec3.atBottomCenterOf(i.pos()));
            if (v.x > 19 && v.x < 38 && v.z < 23 && wake(i.pos(), players.isEmpty() ? null : players.get(up % players.size()))) up++;
        }
        for (ServerPlayer p : players) Calls.title(p, Component.literal("BINGO!").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                Component.literal(up > 0 ? "Everybody gets up. All " + up + " of them have the same card." : "But there is nobody left to shout it.").withStyle(ChatFormatting.GRAY));
        sound(at(28, 2, 15), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE.value(), 2f, 1.2f);
        newCard();
    }

    // ── the regulars ──

    @Override
    void hit(ServerPlayer p, BlockPos pos, Block block) {
        if (block == ModBlocks.BINGO_REGULAR && all(ModBlocks.BINGO_REGULAR).stream().anyMatch(i -> i.pos().equals(pos)) && wake(pos, p))
            p.sendOverlayMessage(Component.literal("💀 \"I was ONE number away!\"").withStyle(ChatFormatting.RED));
    }

    /** Somebody gets up; their chair stays. */
    private boolean wake(BlockPos pos, LivingEntity target) {
        BlockState seat = level.getBlockState(pos);
        if (!seat.is(ModBlocks.BINGO_REGULAR)) return false;
        Direction front = seat.getValue(FurnitureBlock.FACING);
        level.setBlockAndUpdate(pos, ModBlocks.ARMCHAIR.defaultBlockState().setValue(FurnitureBlock.FACING, front));
        BlockPos next = pos.relative(front);
        Mob m = mob(EntityTypes.SKELETON, "Bingo Regular", level.getBlockState(next).getCollisionShape(level, next).isEmpty() ? next : pos.above(), 16, target);
        if (m == null) return true;
        wear(m, EquipmentSlot.MAINHAND, Items.STICK);
        wear(m, EquipmentSlot.HEAD, ModItems.SLAAPMASKER);
        wear(m, EquipmentSlot.CHEST, ModItems.PATIENT_GOWN);
        sound(pos, SoundEvents.SKELETON_AMBIENT, 1f, 0.7f);
        return true;
    }

    // ── the end ──

    @Override
    void endFight() {
        super.endFight();
        shutters(true);
        newCard();
    }

    @Override
    void won(List<ServerPlayer> players) {
        openChest(prizes().pos(), prizes().state().getValue(FurnitureBlock.FACING), "rusthuis_prizes");
        reward(players, "full_house", XP, "🎁 A full card! The prize table is yours. The ham is from 1997.");
    }

    /** The drum in your own hospital: a number for everybody who can hear it. */
    public static void drawAtHome(ServerPlayer p, BlockPos pos, BlockHitResult hit) {
        if (Places.tooSoon(p, 20)) return;
        BitSet drawn = DRAWN.computeIfAbsent(GlobalPos.of(p.level().dimension(), pos), k -> new BitSet());
        String line;
        if (p.isSecondaryUseActive() || drawn.cardinality() == NUMBERS) {
            drawn.clear();
            line = "🎱 All the balls are back in the drum. New game!";
        } else {
            int n = p.getRandom().nextInt(NUMBERS);
            while (drawn.get(n)) n = (n + 1) % NUMBERS;
            drawn.set(n);
            line = "🎱 " + "BINGO".charAt(n / 15) + "-" + (n + 1) + "!" + (n + 1 == 22 ? " Two little ducks. They're for the liver ward." : n + 1 == 69 ? " Grow up." : "");
        }
        p.level().playSound(null, pos, SoundEvents.ITEM_FRAME_ROTATE_ITEM, SoundSource.BLOCKS, 1.5f, 1.2f);
        Component text = Component.literal(line).withStyle(ChatFormatting.GOLD);
        for (ServerPlayer other : p.level().players()) if (other.blockPosition().closerThan(pos, 24)) other.sendSystemMessage(text);
    }
}
