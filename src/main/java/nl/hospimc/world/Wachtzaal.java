package nl.hospimc.world;

import com.mojang.math.Transformation;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import nl.hospimc.block.BouwhekBlock;
import nl.hospimc.block.FurnitureBlock;
import nl.hospimc.block.TlLampBlock;
import nl.hospimc.block.WallClockBlock;
import nl.hospimc.career.Career;
import nl.hospimc.career.Wallet;
import nl.hospimc.registry.ModBlocks;
import nl.hospimc.registry.ModItems;
import nl.hospimc.worldgen.PlaceStructure;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The Wachtzaal in the End: a waiting room that you leave through one purple door and enter again through the other. Is everything as it was the first
 * time, walk on; is something wrong, turn around. Five in a row and it's your turn. The coordinates are those of wachtzaal() in
 * tools/explorable_places.py.
 */
public final class Wachtzaal extends Place {
    private static final String ENDERMAN = "hospimc_wachtzaal";
    /** Where you step through a door, and how far that brings you: to just in front of the other one. */
    private static final double WEST = 8.6, EAST = 58.4, SHIFT = 49.4;
    private static final int NEEDED = 5, TOGETHER = 100, XP = 50, MISTAKE_PCT = 60;
    private static final String[] SERVING = {"12", "1,904", "17,386", "43,052", "71,999", "98,214"};
    private static final BlockPos CRATE = new BlockPos(31, 1, 10), CHEST = new BlockPos(34, 1, 10);
    private static final BlockPos PLANT = new BlockPos(10, 1, 15);

    private record Change(BlockPos pos, BlockState now) {}

    /** Something that is wrong. told: what you hear when you missed it. */
    private record Mistake(String told, List<Change> changes) {}

    private final List<Mistake> mistakes = new ArrayList<>();
    private final List<Mistake> left = new ArrayList<>();
    /** What the current mistake replaced. */
    private final Map<BlockPos, BlockState> before = new HashMap<>();
    private final Mistake upsideDown = new Mistake("The number on the wall was upside down.", List.of()), counters = new Mistake("There were two counters 3.", List.of());
    private Mistake mistake;
    private boolean started, first;
    /** -1: they came in at the west end, 1: at the east end. */
    private int from, right;
    private long lastCross;

    Wachtzaal(ServerLevel level, PoolElementStructurePiece piece) {
        super(PlaceStructure.Place.WACHTZAAL, level, piece);
        if (!isDone()) clean();
        List<StructureBlockInfo> benches = all(ModBlocks.OLD_BENCH).stream().filter(this::inside).toList(), patients = all(ModBlocks.WAITING_PATIENT).stream().filter(this::inside).toList();
        add("The clocks ran backwards.", all(ModBlocks.WALL_CLOCK), i -> i.state().setValue(WallClockBlock.INVERTED, true));
        add("Every bench had turned around.", java.util.stream.Stream.concat(benches.stream(), patients.stream()).toList(), i -> i.state().setValue(FurnitureBlock.FACING, i.state().getValue(FurnitureBlock.FACING).getOpposite()));
        add("Everybody had gone home. Nobody ever goes home.", patients, i -> ModBlocks.OLD_BENCH.defaultBlockState().setValue(FurnitureBlock.FACING, i.state().getValue(FurnitureBlock.FACING)));
        add("Both ticket machines were gone.", all(ModBlocks.TICKET_MACHINE), i -> Blocks.AIR.defaultBlockState());
        add("The vending machines had turned their backs on you.", all(ModBlocks.VENDING_MACHINE), i -> i.state().setValue(FurnitureBlock.FACING, i.state().getValue(FurnitureBlock.FACING).getOpposite()));
        add("Half the lights were out.", all(ModBlocks.TL_LAMP).stream().filter(i -> local(Vec3.atBottomCenterOf(i.pos())).z > 18).toList(), i -> i.state().setValue(TlLampBlock.LIT, false));
        add("Somebody had bricked up the windows by the door.", all(Blocks.GLASS_PANE).stream().filter(i -> { Vec3 v = local(Vec3.atBottomCenterOf(i.pos())); return v.z > 25 && (v.x > 24 && v.x < 30 || v.x > 36 && v.x < 42); }).toList(), i -> Blocks.CONCRETE.white().defaultBlockState());
        Direction south = turned(Direction.SOUTH);
        mistakes.add(new Mistake("There was one patient too many.", List.of(new Change(at(29, 1, 19), ModBlocks.WAITING_PATIENT.defaultBlockState().setValue(FurnitureBlock.FACING, south)))));
        mistakes.add(new Mistake("Counter 2 was open. Counter 2 is never open.", box(21, 2, 13, 23, 3, 13, ModBlocks.ROLLER_SHUTTER.defaultBlockState().setValue(FurnitureBlock.FACING, south).setValue(BouwhekBlock.OPEN, true))));
        mistakes.add(new Mistake("There was a red stain on the floor.", box(38, 0, 19, 40, 0, 20, Blocks.CONCRETE.red().defaultBlockState())));
        mistakes.add(new Mistake("The queue had given up and left.", List.of(26, 27, 28, 29, 38, 39, 40).stream().map(x -> new Change(at(x, 1, 16), Blocks.AIR.defaultBlockState())).toList()));
        mistakes.add(new Mistake("The plant stood on the ceiling.", List.of(new Change(at(PLANT), Blocks.AIR.defaultBlockState()))));
        mistakes.add(upsideDown);
        mistakes.add(counters);
        if (isDone()) showTexts(SERVING[NEEDED]);
        else showTexts(SERVING[0]);
    }

    /** The small islands around it are made later than the hall, and may stick through its walls. */
    private void clean() {
        for (Block block : List.of(Blocks.GLASS_PANE, Blocks.PURPUR_BLOCK, Blocks.CONCRETE.white(), ModBlocks.TL_LAMP, ModBlocks.PURPLE_DOOR)) for (StructureBlockInfo i : all(block))
            if (level.getBlockState(i.pos()).is(Blocks.END_STONE)) put(i.pos(), i.state());
        for (int x = 8; x <= 58; x++) for (int y = 1; y <= 6; y++) for (int z = 9; z <= 25; z++)
            if (level.getBlockState(at(x, y, z)).is(Blocks.END_STONE)) put(at(x, y, z), Blocks.AIR.defaultBlockState());
    }

    private boolean inside(StructureBlockInfo i) { return local(Vec3.atBottomCenterOf(i.pos())).z < 26; }

    private void add(String told, List<StructureBlockInfo> where, java.util.function.Function<StructureBlockInfo, BlockState> now) {
        mistakes.add(new Mistake(told, where.stream().map(i -> new Change(i.pos(), now.apply(i))).toList()));
    }

    private List<Change> box(int x0, int y0, int z0, int x1, int y1, int z1, BlockState now) {
        List<Change> out = new ArrayList<>();
        for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) out.add(new Change(at(x, y, z), now));
        return out;
    }

    private boolean isDone() { return level.getBlockState(all(ModBlocks.COUNTER_DOOR).getFirst().pos()).getValueOrElse(BouwhekBlock.OPEN, false); }

    // ── the hall ──

    @Override
    void tick(List<ServerPlayer> players, long now) {
        for (ServerPlayer p : players) {
            if (!isIn(p, 8, 0, 9, 58, 6, 25)) continue;
            double x = local(p.position()).x;
            if (x < WEST) cross(p, -1, players, now);
            else if (x > EAST) cross(p, 1, players, now);
        }
        if (now % 40 == 0) for (Enderman e : level.getEntitiesOfClass(Enderman.class, AABB.of(box).inflate(48), e -> e.entityTags().contains(ENDERMAN) && e.getTarget() == null && !isIn(e, 9, 0, 14, 57, 6, 24))) {
            Vec3 back = world(12 + level.getRandom().nextInt(43), 1, 19.5);
            e.teleportTo(back.x, back.y, back.z);
        }
    }

    /** side: -1 = through the west door, 1 = through the east door. */
    private void cross(ServerPlayer p, int side, List<ServerPlayer> players, long now) {
        Vec3 d = world(-side * SHIFT, 0, 0).subtract(world(0, 0, 0));
        p.teleportTo(level, d.x, d.y, d.z, Relative.ALL, 0, 0, false);
        if (isDone()) return;
        if (!started) {
            p.sendOverlayMessage(Component.literal("🎫 Take a number first.").withStyle(ChatFormatting.LIGHT_PURPLE));
            return;
        }
        if (now - lastCross < TOGETHER) return;   // a colleague, right behind the first
        lastCross = now;
        List<ServerPlayer> inside = players.stream().filter(o -> isIn(o, 8, 0, 9, 58, 6, 25)).toList();
        if (first) {
            first = false;
            tell(inside, "🚪 Same waiting room. Or is it? If something is wrong, turn around. If all is well, walk on.", ChatFormatting.LIGHT_PURPLE);
        } else if ((side != from) == (mistake == null)) {
            right++;
            if (right == NEEDED) {
                next(null);
                win(inside);
                return;
            }
            sound(p.blockPosition(), SoundEvents.NOTE_BLOCK_BELL.value(), 1.5f, 0.8f + right * 0.1f);
            for (ServerPlayer o : inside) o.sendOverlayMessage(Component.literal("🔔 Now serving: " + SERVING[right] + " (" + right + " of " + NEEDED + ")").withStyle(ChatFormatting.GREEN));
        } else {
            right = 0;
            sound(p.blockPosition(), SoundEvents.NOTE_BLOCK_BASS.value(), 1.5f, 0.5f);
            tell(inside, "🔔 Now serving: 12. " + (mistake == null ? "Nothing was wrong. You're seeing things, there's a counter for that." : mistake.told), ChatFormatting.RED);
        }
        from = -side;
        if (left.isEmpty()) left.addAll(mistakes);
        next(level.getRandom().nextInt(100) < MISTAKE_PCT ? left.remove(level.getRandom().nextInt(left.size())) : null);
    }

    /** The hall for the next round: the last mistake undone, the new one made. */
    private void next(Mistake m) {
        before.forEach((pos, state) -> put(pos, state));
        before.clear();
        mistake = m;
        if (m != null) for (Change c : m.changes) {
            before.put(c.pos, level.getBlockState(c.pos));
            put(c.pos, c.now);
        }
        showTexts(SERVING[right]);
    }

    private void showTexts(String serving) {
        clearTexts();
        text(33.5, mistake == upsideDown ? 5.8 : 5.2, 17.03, 2.6f, Component.literal(serving).withStyle(ChatFormatting.RED, ChatFormatting.BOLD), mistake == upsideDown ? 180 : 0);
        int[] at = {14, 22, 33, 43, 51};
        for (int i = 0; i < at.length; i++)
            text(at[i] + 0.5, 4.25, 14.03, 2f, Component.literal("Counter " + (mistake == counters && i == 3 ? 3 : i + 1)).withStyle(i == 2 ? ChatFormatting.DARK_GREEN : ChatFormatting.DARK_GRAY), 0);
        if (mistake == null || mistake.changes.size() != 1 || !mistake.changes.getFirst().pos.equals(at(PLANT))) return;
        CompoundTag tag = new CompoundTag();
        tag.store("block_state", BlockState.CODEC, Blocks.POTTED_DEAD_BUSH.defaultBlockState());
        tag.store("transformation", Transformation.EXTENDED_CODEC, new Transformation(new Vector3f(-0.5f, 0, 0.5f), new Quaternionf().rotateX((float) Math.PI), new Vector3f(1), new Quaternionf()));
        display(EntityTypes.BLOCK_DISPLAY, tag, world(PLANT.getX() + 0.5, 7, PLANT.getZ() + 0.5));
    }

    @Override
    boolean use(ServerPlayer p, BlockPos pos, Block block, BlockHitResult hit) {
        if (block != ModBlocks.TICKET_MACHINE || all(ModBlocks.TICKET_MACHINE).stream().noneMatch(i -> i.pos().equals(pos))) return false;
        if (Places.tooSoon(p, 20)) return true;
        sound(pos, SoundEvents.VILLAGER_WORK_CARTOGRAPHER, 1f, 1.5f);
        if (isDone()) p.sendOverlayMessage(Component.literal("🎫 Out of paper. You were the last one.").withStyle(ChatFormatting.GRAY));
        else if (started) p.sendOverlayMessage(Component.literal("🎫 You still have number 98,214. Now serving: " + SERVING[right] + ".").withStyle(ChatFormatting.LIGHT_PURPLE));
        else {
            started = first = true;
            right = 0;
            tell(List.of(p), "🎫 You are number 98,214. Now serving: 12. Have a good look around, then leave through a purple door.", ChatFormatting.LIGHT_PURPLE);
        }
        return true;
    }

    private void win(List<ServerPlayer> players) {
        for (StructureBlockInfo i : all(ModBlocks.COUNTER_DOOR)) put(i.pos(), i.state().setValue(BouwhekBlock.OPEN, true));
        level.setBlockAndUpdate(at(CRATE), ModBlocks.RARE_SUPPLY_CRATE.defaultBlockState());
        openChest(at(CHEST), turned(Direction.SOUTH), "wachtzaal");
        sound(at(36, 1, 14), SoundEvents.IRON_DOOR_OPEN, 2f, 0.8f);
        for (ServerPlayer p : players) Calls.title(p, Component.literal("98,214").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD), Component.literal("Counter 3, please. The steel door is open.").withStyle(ChatFormatting.GRAY));
        won(players);
    }

    @Override
    void won(List<ServerPlayer> players) { reward(players, "next_please", XP, "🎫 It's your turn. The doctor left in 2004, but the cupboard is still full."); }

    @Override
    void rest() {
        right = isDone() ? NEEDED : 0;
        started = first = false;
        next(null);
        super.rest();
    }

    /** One euro, please. */
    public static void vend(ServerPlayer p, BlockPos pos, BlockHitResult hit) {
        if (Places.tooSoon(p, 20)) return;
        if (Career.get(p).euros() < 1) {
            p.sendOverlayMessage(Component.literal("🥤 It wants €1. You don't have €1.").withStyle(ChatFormatting.RED));
            return;
        }
        Wallet.add(p, -1);
        String[] lines = {"It thanks you for your donation.", "The spiral turns. The cookie doesn't.", "Your coffee falls down next to the cup. There is no cup.", "\"OUT OF ORDER\", it says. It did take the euro.", "You kick it. It kicks back, emotionally.", "Something fell. Behind the machine."};
        boolean lucky = p.getRandom().nextInt(12) == 0;
        if (lucky && !p.addItem(new ItemStack(ModItems.COFFEE))) p.drop(new ItemStack(ModItems.COFFEE), false, Prediction.SERVER_ONLY);
        p.level().playSound(null, pos, lucky ? SoundEvents.DISPENSER_DISPENSE : SoundEvents.DISPENSER_FAIL, SoundSource.BLOCKS, 1f, 0.8f);
        p.sendOverlayMessage(Component.literal("🥤 " + (lucky ? "A coffee! Quick, before it notices." : lines[p.getRandom().nextInt(lines.length)])).withStyle(lucky ? ChatFormatting.GREEN : ChatFormatting.GRAY));
    }
}
