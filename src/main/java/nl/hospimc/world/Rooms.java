package nl.hospimc.world;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import nl.hospimc.HospiMC;
import nl.hospimc.block.DeskBlockEntity;
import nl.hospimc.registry.ModItems;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Hospital upgrades, bought from the reception desk menu with items from the shared storage.
 * They form a small tree (each may need a parent upgrade) and need enough hospital XP, which members
 * earn by studying. If the owner is killed by an enemy inside their own base, one upgrade is raided.
 */
public final class Rooms {
    public enum Room {
        PHARMACY("Pharmacy", null, 0, "every 5 minutes: 2 bandages + 1 pill strip in the desk storage",
                new Cost(() -> ModItems.BANDAGE, 8), new Cost(() -> ModItems.PILL_STRIP, 8)),
        WAITING_ROOM("Waiting Room", null, 0, "+4 blocks of base radius",
                new Cost(() -> ModItems.BLOOD_SAMPLE, 8), new Cost(() -> ModItems.ECTS, 2)),
        CAFETERIA("Cafeteria", PHARMACY, 1, "every 5 minutes: 2 coffees in the desk storage",
                new Cost(() -> Items.COCOA_BEANS, 16), new Cost(() -> ModItems.ECTS, 4)),
        LAB("Lab", PHARMACY, 1, "+25% XP when studying; brew the vaccine during a pandemic; a Klinisch bioloog analyses blood samples into Casusverslagen and adds lab results to every extracted call",
                new Cost(() -> ModItems.BLOOD_SAMPLE, 12), new Cost(() -> ModItems.TEXTBOOK, 4)),
        ICU("ICU", PHARMACY, 2, "respawn in a bed in your base with regeneration II, absorption and resistance",
                new Cost(() -> ModItems.ADRENALINE, 4), new Cost(() -> ModItems.BLOOD_SAMPLE, 10), new Cost(() -> ModItems.PATIENT_FILE, 2), new Cost(() -> ModItems.CIRCUIT_BOARD, 1)),
        EMERGENCY("Emergency Department", PHARMACY, 1, "a Spoedarts takes post at your Spoedbord: specialised calls (modifiers, Oranje and Rood); on call: +50% XP per kill and +5 hospital XP each",
                new Cost(() -> ModItems.BANDAGE, 6), new Cost(() -> ModItems.ADRENALINE, 4), new Cost(() -> ModItems.PATIENT_FILE, 2)),
        OPERATING_ROOM("Operating Room", LAB, 2, "regeneration II instead of I for everyone in your base",
                new Cost(() -> ModItems.ECTS, 10), new Cost(() -> ModItems.ADRENALINE, 4), new Cost(() -> ModItems.SURGICAL_KIT, 2)),
        FACTURATIE("Facturation department", PHARMACY, 1, "billing counter: hand in klevertjes and ores for euros, buy XP items with euros (8 purchases per 20 minutes)",
                new Cost(() -> ModItems.ECTS, 6), new Cost(() -> ModItems.PATIENT_FILE, 2), new Cost(() -> Items.GOLD_INGOT, 4)),
        RADIOLOGY("Radiology", LAB, 2, "intruders in your base glow and every member gets a warning; a Dienstdoende radioloog reveals each call's mini-boss on the Spoedbord, and call mobs show through walls",
                new Cost(() -> ModItems.CIRCUIT_BOARD, 2), new Cost(() -> ModItems.TEXTBOOK, 6), new Cost(() -> ModItems.PATIENT_FILE, 3)),
        LECTURE_HALL("Lecture Hall", WAITING_ROOM, 3, "exams taken in your base: the examiner starts with 25% less health",
                new Cost(() -> ModItems.TEXTBOOK, 10), new Cost(() -> ModItems.ECTS, 16), new Cost(() -> ModItems.PATIENT_FILE, 4)),
        HELIPAD("Helipad", EMERGENCY, 3, "every 10 minutes a Supply Crate lands in the desk storage",
                new Cost(() -> ModItems.ADRENALINE, 8), new Cost(() -> ModItems.STERILE_STEEL, 8), new Cost(() -> ModItems.CIRCUIT_BOARD, 2), new Cost(() -> ModItems.PATIENT_FILE, 6)),
        PATHOLOGY("Pathology (Morgue)", LAB, 2, "an Anatoom-patholoog: when a member dies on a call, the autopsy recovers half their Ereloonnota's and Casusverslagen into the desk storage",
                new Cost(() -> ModItems.PATIENT_FILE, 4), new Cost(() -> ModItems.TEXTBOOK, 4), new Cost(() -> Items.BONE_BLOCK, 4));

        public final String displayName;
        public final Room parent;
        public final int minTier;
        public final String perk;
        public final Cost[] costs;

        Room(String displayName, Room parent, int minTier, String perk, Cost... costs) {
            this.displayName = displayName;
            this.parent = parent;
            this.minTier = minTier;
            this.perk = perk;
            this.costs = costs;
        }

        public String id() { return name().toLowerCase(Locale.ROOT); }

        public String costText() { return Rooms.costText(costs); }

        /** The placeable room block for this upgrade. */
        public net.minecraft.world.level.block.Block block() {
            return switch (this) {
                case PHARMACY -> nl.hospimc.registry.ModBlocks.MEDICINE_CABINET;
                case WAITING_ROOM -> nl.hospimc.registry.ModBlocks.RECEPTION_BENCH;
                case CAFETERIA -> nl.hospimc.registry.ModBlocks.COFFEE_MACHINE;
                case LAB -> nl.hospimc.registry.ModBlocks.LAB_BENCH;
                case ICU -> nl.hospimc.registry.ModBlocks.ICU_MONITOR;
                case OPERATING_ROOM -> nl.hospimc.registry.ModBlocks.OPERATING_TABLE;
                case EMERGENCY -> nl.hospimc.registry.ModBlocks.TRAUMA_BAY;
                case RADIOLOGY -> nl.hospimc.registry.ModBlocks.MRI_SCANNER;
                case FACTURATIE -> nl.hospimc.registry.ModBlocks.BILLING_COUNTER;
                case LECTURE_HALL -> nl.hospimc.registry.ModBlocks.LECTURE_PODIUM;
                case HELIPAD -> nl.hospimc.registry.ModBlocks.HELIPAD_BEACON;
                case PATHOLOGY -> nl.hospimc.registry.ModBlocks.AUTOPSY_TABLE;
            };
        }

        /** Blocks that must be within 5 blocks of the room block for it to work. */
        public List<Need> needs() {
            return switch (this) {
                case PHARMACY -> List.of(new Need("chest or barrel", 2, s -> s.getBlock() instanceof net.minecraft.world.level.block.ChestBlock
                        || s.getBlock() instanceof net.minecraft.world.level.block.BarrelBlock));
                case WAITING_ROOM -> List.of(new Need("stairs (seats)", 4, s -> s.is(net.minecraft.tags.BlockTags.STAIRS)),
                        new Need("flower pot", 1, s -> s.getBlock() instanceof net.minecraft.world.level.block.FlowerPotBlock));
                case CAFETERIA -> List.of(new Need("smoker", 1, s -> s.is(net.minecraft.world.level.block.Blocks.SMOKER)),
                        new Need("stairs (seats)", 2, s -> s.is(net.minecraft.tags.BlockTags.STAIRS)));
                case LAB -> List.of(new Need("brewing stand", 1, s -> s.is(net.minecraft.world.level.block.Blocks.BREWING_STAND)),
                        new Need("cauldron", 1, s -> s.getBlock() instanceof net.minecraft.world.level.block.AbstractCauldronBlock));
                case ICU -> List.of(new Need("bed", 2, s -> s.getBlock() instanceof net.minecraft.world.level.block.BedBlock
                                && s.getValue(net.minecraft.world.level.block.BedBlock.PART) == net.minecraft.world.level.block.state.properties.BedPart.HEAD),
                        new Need("IV drip", 1, nl.hospimc.block.IvPoleBlock::isBase));
                case EMERGENCY -> List.of(new Need("bed", 1, s -> s.getBlock() instanceof net.minecraft.world.level.block.BedBlock
                                && s.getValue(net.minecraft.world.level.block.BedBlock.PART) == net.minecraft.world.level.block.state.properties.BedPart.HEAD),
                        new Need("IV drip", 1, nl.hospimc.block.IvPoleBlock::isBase),
                        new Need("bell", 1, s -> s.is(net.minecraft.world.level.block.Blocks.BELL)));
                case OPERATING_ROOM -> List.of(new Need("IV drip", 1, nl.hospimc.block.IvPoleBlock::isBase),
                        new Need("lantern or sea lantern", 2, s -> s.getBlock() instanceof net.minecraft.world.level.block.LanternBlock
                                || s.is(net.minecraft.world.level.block.Blocks.SEA_LANTERN)));
                case FACTURATIE -> List.of(new Need("barrel", 1, s -> s.getBlock() instanceof net.minecraft.world.level.block.BarrelBlock),
                        new Need("cartography table", 1, s -> s.is(net.minecraft.world.level.block.Blocks.CARTOGRAPHY_TABLE)));
                case RADIOLOGY -> List.of(new Need("iron block", 3, s -> s.is(net.minecraft.world.level.block.Blocks.IRON_BLOCK)),
                        new Need("redstone lamp", 1, s -> s.is(net.minecraft.world.level.block.Blocks.REDSTONE_LAMP)));
                case LECTURE_HALL -> List.of(new Need("stairs (seats)", 8, s -> s.is(net.minecraft.tags.BlockTags.STAIRS)),
                        new Need("lectern", 1, s -> s.is(net.minecraft.world.level.block.Blocks.LECTERN)));
                case HELIPAD -> List.of(new Need("smooth stone slab", 8, s -> s.is(net.minecraft.world.level.block.Blocks.SMOOTH_STONE_SLAB)),
                        new Need("lightning rod", 1, s -> s.getBlock() instanceof net.minecraft.world.level.block.LightningRodBlock));
                case PATHOLOGY -> List.of(new Need("bone block (specimen collection)", 2, s -> s.is(net.minecraft.world.level.block.Blocks.BONE_BLOCK)),
                        new Need("soul lantern (it's a morgue)", 1, s -> s.is(net.minecraft.world.level.block.Blocks.SOUL_LANTERN)));
            };
        }
    }

    /** A requirement near a room block. */
    public record Need(String label, int count, java.util.function.Predicate<net.minecraft.world.level.block.state.BlockState> test) {}

    public static String costText(Cost[] costs) {
        List<String> parts = new ArrayList<>();
        for (Cost c : costs) parts.add(c.count + "× " + new ItemStack(c.item.get()).getHoverName().getString());
        return String.join(", ", parts);
    }

    public record Cost(Supplier<Item> item, int count) {}

    private static final Codec<Map<UUID, List<String>>> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.STRING.listOf());
    public static final AttachmentType<Map<UUID, List<String>>> DATA = AttachmentRegistry.create(
            HospiMC.id("rooms"), b -> b.persistent(CODEC).initializer(Map::of));
    private static final Codec<Map<UUID, Integer>> XP_CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.INT);
    public static final AttachmentType<Map<UUID, Integer>> HOSPITAL_XP = AttachmentRegistry.create(
            HospiMC.id("hospital_xp"), b -> b.persistent(XP_CODEC).initializer(Map::of));

    /** Upgrades whose room block is placed in the base with everything it needs nearby. */
    public static final AttachmentType<Map<UUID, List<String>>> ACTIVE = AttachmentRegistry.create(
            HospiMC.id("rooms_active"), b -> b.persistent(CODEC).initializer(Map::of));

    private static MinecraftServer server;

    private Rooms() {}

    public static void init() {}

    public static void setServer(MinecraftServer s) { server = s; }

    private static Map<UUID, List<String>> all() {
        if (server == null) return Map.of();
        return server.overworld().getAttachedOrElse(DATA, Map.of());
    }

    public static List<Room> of(UUID owner) {
        List<Room> out = new ArrayList<>();
        if (owner == null) return out;
        for (String id : all().getOrDefault(owner, List.of())) {
            for (Room r : Room.values()) if (r.id().equals(id)) out.add(r);
        }
        return out;
    }

    public static boolean has(UUID owner, Room room) { return owner != null && of(owner).contains(room); }

    /** Built, and its room block is working (placed in the base with its requirements nearby). */
    public static boolean active(UUID owner, Room room) {
        if (!has(owner, room) || server == null) return false;
        return server.overworld().getAttachedOrElse(ACTIVE, Map.of()).getOrDefault(owner, List.of()).contains(room.id());
    }

    public static void setActive(UUID owner, Room room, boolean on) {
        if (server == null || owner == null) return;
        Map<UUID, List<String>> m = new HashMap<>(server.overworld().getAttachedOrElse(ACTIVE, Map.of()));
        List<String> l = new ArrayList<>(m.getOrDefault(owner, List.of()));
        boolean changed = on ? !l.contains(room.id()) && l.add(room.id()) : l.remove(room.id());
        if (!changed) return;
        m.put(owner, List.copyOf(l));
        server.overworld().setAttached(ACTIVE, Map.copyOf(m));
        Component msg = Component.literal(on ? "✔ The " + room.displayName + " is up and running." : "⚠ The " + room.displayName + " stopped working: check its room block.")
                .withStyle(on ? ChatFormatting.GREEN : ChatFormatting.GOLD);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (Claims.isMember(p, owner)) p.sendOverlayMessage(msg);
    }

    private static void setRooms(UUID owner, List<Room> rooms) {
        Map<UUID, List<String>> m = new HashMap<>(all());
        m.put(owner, rooms.stream().map(Room::id).toList());
        server.overworld().setAttached(DATA, Map.copyOf(m));
    }

    // ── Hospital XP ──

    public static int hospitalXp(UUID owner) {
        if (server == null || owner == null) return 0;
        return server.overworld().getAttachedOrElse(HOSPITAL_XP, Map.of()).getOrDefault(owner, 0);
    }

    public static void addHospitalXp(UUID owner, int xp) {
        if (server == null || owner == null || xp == 0) return;
        Map<UUID, Integer> m = new HashMap<>(server.overworld().getAttachedOrElse(HOSPITAL_XP, Map.of()));
        m.put(owner, Math.max(0, m.getOrDefault(owner, 0) + xp));
        server.overworld().setAttached(HOSPITAL_XP, Map.copyOf(m));
    }

    // ── Container helpers ──

    public static int count(Container c, Item item) {
        int n = 0;
        for (int i = 0; i < c.getContainerSize(); i++) if (c.getItem(i).is(item)) n += c.getItem(i).getCount();
        return n;
    }

    public static void remove(Container c, Item item, int count) {
        for (int i = 0; i < c.getContainerSize() && count > 0; i++) {
            ItemStack s = c.getItem(i);
            if (s.is(item)) {
                int take = Math.min(count, s.getCount());
                c.removeItem(i, take);
                count -= take;
            }
        }
        c.setChanged();
    }

    /** Puts items in the hospital's desk storage; whatever doesn't fit drops on top of the desk. */
    public static void deliver(UUID owner, ItemStack stack) {
        DeskBlockEntity desk = DeskBlockEntity.of(server, owner);
        if (desk == null) return;
        ItemStack rest = desk.storage.addItem(stack);
        if (!rest.isEmpty() && desk.getLevel() instanceof ServerLevel sl) Block.popResource(sl, desk.getBlockPos().above(), rest);
    }

    /** Why this upgrade can't be built yet, or null if it can (cost checked against the storage). */
    public static String blocker(UUID owner, Room room, Container storage) {
        if (has(owner, room)) return "Already built.";
        if (room.parent != null && !has(owner, room.parent)) return "Build the " + room.parent.displayName + " first.";
        if (Hospital.tier(owner).ordinal() < room.minTier) return "Your hospital must be a " + Hospital.Tier.values()[room.minTier].prefix + " first.";
        for (Cost c : room.costs) {
            if (count(storage, c.item.get()) < c.count) return "Put " + room.costText() + " in the desk storage.";
        }
        return null;
    }

    public static boolean build(ServerPlayer p, UUID owner, Room room, Container storage) {
        String why = blocker(owner, room, storage);
        if (why != null) {
            p.sendOverlayMessage(Component.literal(why).withStyle(ChatFormatting.RED));
            return false;
        }
        for (Cost c : room.costs) remove(storage, c.item.get(), c.count);
        List<Room> rooms = new ArrayList<>(of(owner));
        rooms.add(room);
        setRooms(owner, rooms);
        deliver(owner, new ItemStack(room.block()));
        p.level().playSound(null, p.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 1f, 1.2f);
        Component msg = Component.literal("🏗 " + p.getPlainTextName() + " bought the " + room.displayName + ". Its room block is in the desk storage: place it in the base to open it.").withStyle(ChatFormatting.GREEN);
        for (ServerPlayer o : server.getPlayerList().getPlayers()) if (Claims.isMember(o, owner)) o.sendSystemMessage(msg);
        return true;
    }

    /** Owner killed by an enemy inside their own base: one upgrade is raided. */
    public static void raid(ServerLevel level, ServerPlayer owner, ServerPlayer raider) {
        List<Room> rooms = new ArrayList<>(of(owner.getUUID()));
        if (rooms.isEmpty()) return;
        Room lost = rooms.remove(level.getRandom().nextInt(rooms.size()));
        // Upgrades that depended on it go too.
        rooms.removeIf(r -> r.parent == lost);
        setRooms(owner.getUUID(), rooms);
        for (Cost c : lost.costs) Block.popResource(level, owner.blockPosition(), new ItemStack(c.item.get(), Math.max(1, c.count / 2)));
        level.getServer().getPlayerList().broadcastSystemMessage(Component.literal("🔥 " + raider.getPlainTextName() + " raided the "
                + lost.displayName + " of " + owner.getPlainTextName() + "!").withStyle(ChatFormatting.RED), false);
    }

    /** Every 5 minutes the pharmacy and cafeteria fill the desk storage. */
    public static void tick(MinecraftServer s) {
        if (s.getTickCount() % (20 * 60 * 5) != 0) return;
        for (Map.Entry<UUID, List<String>> e : all().entrySet()) {
            UUID owner = e.getKey();
            GlobalPos core = Claims.coreOf(owner);
            if (core == null) continue;
            if (active(owner, Room.PHARMACY)) {
                deliver(owner, new ItemStack(ModItems.BANDAGE, 2));
                deliver(owner, new ItemStack(ModItems.PILL_STRIP, 1));
            }
            if (active(owner, Room.CAFETERIA)) deliver(owner, new ItemStack(ModItems.COFFEE, Hospital.hasStaff(owner, Hospital.Staff.BARISTA) ? 4 : 2));
            if (active(owner, Room.HELIPAD) && s.getTickCount() % (20 * 60 * 10) == 0) deliver(owner, new ItemStack(nl.hospimc.registry.ModBlocks.SUPPLY_CRATE));
        }
    }
}
