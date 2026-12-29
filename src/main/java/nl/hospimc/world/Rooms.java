package nl.hospimc.world;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.level.Level;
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
 * They form a small tree (each may need a parent upgrade) and cost euros plus items (there is no hospital XP). If the owner is killed by an enemy inside their own base, one upgrade is raided.
 */
public final class Rooms {
    public enum Room implements net.minecraft.util.StringRepresentable {
        PHARMACY("Pharmacy", null, 0, "every 5 minutes: 2 bandages + 1 pill strip in the desk storage",
                new Cost(() -> ModItems.BANDAGE, 8), new Cost(() -> ModItems.PILL_STRIP, 8)),
        WAITING_ROOM("Waiting Room", null, 0, "+4 blocks of base radius",
                new Cost(() -> ModItems.BLOOD_SAMPLE, 8), new Cost(() -> ModItems.ECTS, 2)),
        CAFETERIA("Cafeteria", PHARMACY, 1, "every 5 minutes: 2 coffees in the desk storage",
                new Cost(() -> Items.COCOA_BEANS, 16), new Cost(() -> ModItems.ECTS, 4)),
        LAB("Lab", PHARMACY, 1, "+25% XP when studying; brew the vaccine during a pandemic",
                new Cost(() -> ModItems.BLOOD_SAMPLE, 12), new Cost(() -> ModItems.TEXTBOOK, 4)),
        ICU("ICU", PHARMACY, 2, "respawn in a bed in your base with regeneration II, absorption and resistance",
                new Cost(() -> ModItems.ADRENALINE, 4), new Cost(() -> ModItems.BLOOD_SAMPLE, 10), new Cost(() -> ModItems.PATIENT_FILE, 2), new Cost(() -> ModItems.CIRCUIT_BOARD, 1)),
        EMERGENCY("Emergency Department", PHARMACY, 1, "wachtdienst: +50% XP per kill (the Spoedarts moves in at level II)",
                new Cost(() -> ModItems.BANDAGE, 6), new Cost(() -> ModItems.ADRENALINE, 4), new Cost(() -> ModItems.PATIENT_FILE, 2)),
        OPERATING_ROOM("Operating Room", LAB, 2, "regeneration II instead of I for everyone in your base",
                new Cost(() -> ModItems.ECTS, 10), new Cost(() -> ModItems.ADRENALINE, 4), new Cost(() -> ModItems.SURGICAL_KIT, 2)),
        FACTURATIE("Facturation department", PHARMACY, 1, "billing counter: hand in klevertjes and ores for euros, buy XP items with euros (8 purchases per in-game day)",
                new Cost(() -> ModItems.ECTS, 6), new Cost(() -> ModItems.PATIENT_FILE, 2), new Cost(() -> Items.GOLD_INGOT, 4)),
        RADIOLOGY("Radiology Dept.", LAB, 2, "intruders in your base glow and every member gets a warning",
                new Cost(() -> ModItems.CIRCUIT_BOARD, 2), new Cost(() -> ModItems.TEXTBOOK, 6), new Cost(() -> ModItems.PATIENT_FILE, 3)),
        LECTURE_HALL("Lecture Hall", WAITING_ROOM, 1, "+10% XP when studying (8 a.m. lectures, attendance is mandatory)",
                new Cost(() -> ModItems.TEXTBOOK, 4), new Cost(() -> ModItems.ECTS, 6), new Cost(() -> ModItems.PATIENT_FILE, 2)),
        HELIPAD("Helipad", EMERGENCY, 3, "once per in-game day, when the first member clocks in, a Supply Crate lands in the desk storage",
                new Cost(() -> ModItems.ADRENALINE, 8), new Cost(() -> ModItems.STERILE_STEEL, 8), new Cost(() -> ModItems.CIRCUIT_BOARD, 2), new Cost(() -> ModItems.PATIENT_FILE, 6)),
        PATHOLOGY("Pathology (Morgue)", LAB, 2, "when a member dies on a call, an intern does the autopsy and recovers a quarter of their Ereloonnota's and Casusverslagen into the desk storage",
                new Cost(() -> ModItems.PATIENT_FILE, 4), new Cost(() -> ModItems.TEXTBOOK, 4), new Cost(() -> Items.BONE_BLOCK, 4)),
        /** Psychiatrische Afdeling van een Algemeen Ziekenhuis. See Paaz. */
        PAAZ("PAAZ", WAITING_ROOM, 1, "psychiatry, for doctors: lie down on the couch to clear your burnout",
                new Cost(() -> ModItems.PILL_STRIP, 8), new Cost(() -> ModItems.PATIENT_FILE, 2), new Cost(() -> Items.PAPER, 16)),
        /** Longer stays for the patients of the Spreekuur, see Ward. The only room you never need. */
        WARD("Ward", PHARMACY, 2, "optional: some rare Spreekuur patients stay the night (2 beds). Do your round the next day for " + nl.hospimc.career.Wallet.format(Ward.EUROS) + " and " + Ward.XP + " XP",
                new Cost(() -> ModItems.BANDAGE, 8), new Cost(() -> ModItems.PATIENT_FILE, 2), new Cost(() -> ModItems.COFFEE, 4));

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

        /** Not needed to upgrade the hospital: the Spreekuur is for who likes it. */
        public boolean optional() { return this == WARD; }

        public String id() { return name().toLowerCase(Locale.ROOT); }

        /** Its name in block states (the hospital signs). */
        @Override public String getSerializedName() { return id(); }

        public String costText() { return Rooms.costText(costs); }

        /** What the room does at a level (1 = what it does when first built). */
        public String perk(int level) {
            if (level <= 1) return perk;
            boolean three = level >= 3;
            return switch (this) {
                case PHARMACY -> three ? "every 5 minutes: 4 bandages, 2 pill strips and an adrenaline shot (the Apotheker found the good cabinet)"
                        : "an Apotheker moves in: members within 6 blocks get Regeneration II; every 5 minutes: 4 bandages + 2 pill strips";
                case WAITING_ROOM -> three ? "+12 blocks of base radius (a waiting room so big people forget why they came)" : "+8 blocks of base radius; intruders have to take a number first: Slowness I";
                case CAFETERIA -> three ? "every 5 minutes: 8 coffees, and the coffee is actually hot" : "every 5 minutes: 6 coffees";
                case LAB -> three ? "+70% XP when studying; the Klinisch bioloog adds double lab results to every extracted call"
                        : "+50% XP when studying; a Klinisch bioloog moves in: blood samples into Casusverslagen, lab results on every extracted call";
                case ICU -> three ? "ICU respawn with regeneration III, full absorption and resistance II: you wake up better than before"
                        : "ICU respawn lasts twice as long";
                case EMERGENCY -> three ? "Spoedarts hands out Rood calls and Code Zwart structure calls"
                        : "a Spoedarts takes post at your Spoedbord: calls with modifiers and Oranje calls (Rood and Code Zwart need level III); Regeneration I for your member with wachtdienst";
                case OPERATING_ROOM -> three ? "regeneration III for everyone in your base (the surgeons finally washed their hands)"
                        : "regeneration II and resistance I for everyone in your base";
                case FACTURATIE -> three ? "16 purchases per in-game day (the Boekhouder discovered overtime)" : "a Boekhouder moves in behind the counter; 12 purchases per in-game day";
                case RADIOLOGY -> three ? "intruders also get slowness and weakness (radiation is good for you, trust me)"
                        : "a Radiologisch technoloog moves in: reveals each call's mini-boss on the Spoedbord, call mobs show through walls";
                case LECTURE_HALL -> three ? "every Bijscholing at full level, plus Mending and Looting (the good courses, with sandwiches)"
                        : "Bijscholing at the podium: enchant mod gear with extra damage, Protection, Unbreaking and more, up to level II";
                case HELIPAD -> three ? "the daily delivery is 2 Supply Crates and an adrenaline shot for whoever clocks in, and once a day the helicopter flies your team to a call for free" : "the daily delivery is 2 Supply Crates";
                case PATHOLOGY -> three ? "the autopsy recovers ALL Ereloonnota's and Casusverslagen of a member who dies on a call"
                        : "an Anatoom-patholoog moves in: the autopsy recovers half the call loot";
                case PAAZ -> three ? "Second opinion: choose your own diagnosis instead of a random one"
                        : "a Psychiater moves in: a " + nl.hospimc.career.Wallet.format(Paaz.SESSION_EUROS) + " session gives a random diagnosis, a small buff for " + Paaz.MINUTES + " minutes";
                case WARD -> three ? "4 beds for patients who stay (visiting hours are a suggestion)" : "3 beds for patients who stay";
            };
        }

        /** Euros for this level (from the hospital kas, then the wallet of the one who clicks), on top of the items. */
        public int euros(int level) {
            int base = switch (level) { case 1 -> 150; case 2 -> 400; default -> 1000; };
            return base * (minTier + 1);
        }

        /** The hospital tier (ordinal) a level needs. */
        public int tierFor(int level) {
            return Math.min(minTier + level - 1, Hospital.Tier.values().length - 1);
        }

        /** Level cost text: items × level, plus euros. */
        public String costText(int level) {
            List<String> parts = new ArrayList<>();
            parts.add(nl.hospimc.career.Wallet.format(euros(level)));
            for (Cost c : costs) parts.add(c.count * level + "× " + new ItemStack(c.item.get()).getHoverName().getString());
            return String.join(", ", parts);
        }

        /** The placeable room block for this upgrade. */
        public net.minecraft.world.level.block.Block block() {
            return switch (this) {
                case PHARMACY -> nl.hospimc.registry.ModBlocks.MEDICINE_CABINET;
                case WAITING_ROOM -> nl.hospimc.registry.ModBlocks.TICKET_MACHINE;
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
                case PAAZ -> nl.hospimc.registry.ModBlocks.PAAZ_COUCH;
                case WARD -> nl.hospimc.registry.ModBlocks.NURSES_STATION;
            };
        }

        /** Blocks that must be within RoomBlock.RANGE blocks of the room block for it to work. */
        public List<Need> needs() {
            return switch (this) {
                case PHARMACY -> List.of(new Need("Medicine Fridge", 1, s -> s.is(nl.hospimc.registry.ModBlocks.MEDICINE_FRIDGE)));
                case WAITING_ROOM -> List.of(new Need("stairs or Waiting Room Bench (seats)", 4, SEAT),
                        new Need("flower pot", 1, s -> s.getBlock() instanceof net.minecraft.world.level.block.FlowerPotBlock));
                case CAFETERIA -> List.of(new Need("smoker", 1, s -> s.is(net.minecraft.world.level.block.Blocks.SMOKER)),
                        new Need("stairs or Waiting Room Bench (seats)", 2, SEAT));
                case LAB -> List.of(new Need("brewing stand", 1, s -> s.is(net.minecraft.world.level.block.Blocks.BREWING_STAND)),
                        new Need("cauldron", 1, s -> s.getBlock() instanceof net.minecraft.world.level.block.AbstractCauldronBlock));
                case ICU -> List.of(new Need("bed", 2, BED),
                        new Need("IV drip", 1, nl.hospimc.block.IvPoleBlock::isBase));
                case EMERGENCY -> List.of(new Need("bed", 1, BED),
                        new Need("IV drip", 1, nl.hospimc.block.IvPoleBlock::isBase),
                        new Need("Spoedbord", 1, s -> s.is(nl.hospimc.registry.ModBlocks.SPOEDBORD)));
                case OPERATING_ROOM -> List.of(new Need("IV drip", 1, nl.hospimc.block.IvPoleBlock::isBase),
                        new Need("lamp (TL Lamp, Surgical Lamp, lantern or sea lantern)", 2, s -> s.getBlock() instanceof net.minecraft.world.level.block.LanternBlock
                                || s.is(net.minecraft.world.level.block.Blocks.SEA_LANTERN) || s.is(nl.hospimc.registry.ModBlocks.TL_LAMP) && s.getValue(nl.hospimc.block.TlLampBlock.LIT)
                                || s.is(nl.hospimc.registry.ModBlocks.SURGICAL_LAMP) && s.getValue(nl.hospimc.block.GadgetBlock.LIT)));
                case FACTURATIE -> List.of(new Need("Archiefkast", 1, s -> s.is(nl.hospimc.registry.ModBlocks.ARCHIEFKAST)),
                        new Need("cartography table", 1, s -> s.is(net.minecraft.world.level.block.Blocks.CARTOGRAPHY_TABLE)));
                case RADIOLOGY -> List.of(new Need("iron block", 3, s -> s.is(net.minecraft.world.level.block.Blocks.IRON_BLOCK)),
                        new Need("redstone lamp", 1, s -> s.is(net.minecraft.world.level.block.Blocks.REDSTONE_LAMP)));
                case LECTURE_HALL -> List.of(new Need("stairs or Waiting Room Bench (seats)", 8, SEAT),
                        new Need("Blackboard", 1, s -> s.is(nl.hospimc.registry.ModBlocks.BLACKBOARD)));
                case HELIPAD -> List.of(new Need("smooth stone slab", 8, s -> s.is(net.minecraft.world.level.block.Blocks.SMOOTH_STONE_SLAB)));
                case PATHOLOGY -> List.of(new Need("bone block (specimen collection)", 2, s -> s.is(net.minecraft.world.level.block.Blocks.BONE_BLOCK)),
                        new Need("soul lantern (it's a morgue)", 1, s -> s.is(net.minecraft.world.level.block.Blocks.SOUL_LANTERN)));
                case PAAZ -> List.of(new Need("bookshelf (all Freud)", 2, s -> s.is(net.minecraft.world.level.block.Blocks.BOOKSHELF)),
                        new Need("stairs or Waiting Room Bench (the Psychiater's chair)", 1, SEAT),
                        new Need("flower pot", 1, s -> s.getBlock() instanceof net.minecraft.world.level.block.FlowerPotBlock));
                case WARD -> List.of(new Need("bed", 2, BED), new Need("IV drip", 1, nl.hospimc.block.IvPoleBlock::isBase));
            };
        }
    }

    /** Something to sit on: stairs or the blue bench. */
    private static final java.util.function.Predicate<net.minecraft.world.level.block.state.BlockState> SEAT =
            s -> s.is(net.minecraft.tags.BlockTags.STAIRS) || s.is(nl.hospimc.registry.ModBlocks.RECEPTION_BENCH);

    /** A bed, counted once. */
    private static final java.util.function.Predicate<net.minecraft.world.level.block.state.BlockState> BED = s -> s.getBlock() instanceof net.minecraft.world.level.block.BedBlock
            && s.getValue(net.minecraft.world.level.block.BedBlock.PART) == net.minecraft.world.level.block.state.properties.BedPart.HEAD;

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
    /** Unused: hospital XP was removed (everything costs euros). Still registered so old saves load without warnings. */
    private static final Codec<Map<UUID, Integer>> XP_CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.INT);
    public static final AttachmentType<Map<UUID, Integer>> HOSPITAL_XP = AttachmentRegistry.create(
            HospiMC.id("hospital_xp"), b -> b.persistent(XP_CODEC).initializer(Map::of));

    /** Upgrades whose room block is placed in the base with everything it needs nearby. */
    public static final AttachmentType<Map<UUID, List<String>>> ACTIVE = AttachmentRegistry.create(
            HospiMC.id("rooms_active"), b -> b.persistent(CODEC).initializer(Map::of));

    /**
     * Which room block keeps each active room running. A hospital can place the same room block twice, and without this
     * a complete one and an incomplete one would keep switching the room on and off (with a chat message every time).
     */
    private static final Codec<Map<UUID, Map<String, GlobalPos>>> KEEPER_CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.unboundedMap(Codec.STRING, GlobalPos.CODEC));
    public static final AttachmentType<Map<UUID, Map<String, GlobalPos>>> KEEPERS = AttachmentRegistry.create(
            HospiMC.id("room_keepers"), b -> b.persistent(KEEPER_CODEC).initializer(Map::of));

    /** Room levels (I-III) per hospital: room id → level. A built room without an entry is level I. */
    private static final Codec<Map<UUID, Map<String, Integer>>> LEVEL_CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.unboundedMap(Codec.STRING, Codec.INT));
    public static final AttachmentType<Map<UUID, Map<String, Integer>>> LEVELS = AttachmentRegistry.create(
            HospiMC.id("room_levels"), b -> b.persistent(LEVEL_CODEC).initializer(Map::of));

    public static final int MAX_LEVEL = 3;
    /** Level III needs a huisarts or specialist (rank tier 5) in the hospital. */
    public static final int LEVEL3_RANK_TIER = 5;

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

    /** 0 if not built, else the room's level (1-3). */
    public static int level(UUID owner, Room room) {
        if (!has(owner, room)) return 0;
        Map<String, Integer> m = server.overworld().getAttachedOrElse(LEVELS, Map.of()).getOrDefault(owner, Map.of());
        return Math.max(1, Math.min(MAX_LEVEL, m.getOrDefault(room.id(), 1)));
    }

    /** The level that counts for effects: 0 unless the room block is placed and working. */
    public static int working(UUID owner, Room room) {
        return active(owner, room) ? level(owner, room) : 0;
    }

    private static void setLevel(UUID owner, Room room, int level) {
        Map<UUID, Map<String, Integer>> all = new HashMap<>(server.overworld().getAttachedOrElse(LEVELS, Map.of()));
        Map<String, Integer> m = new HashMap<>(all.getOrDefault(owner, Map.of()));
        if (level <= 1) m.remove(room.id());
        else m.put(room.id(), level);
        all.put(owner, Map.copyOf(m));
        server.overworld().setAttached(LEVELS, Map.copyOf(all));
    }

    public static String roman(int level) {
        return switch (level) { case 1 -> "I"; case 2 -> "II"; case 3 -> "III"; default -> "-"; };
    }

    /** The room block at pos has everything it needs: the room works. */
    public static void blockWorks(Level level, BlockPos pos, UUID owner, Room room) {
        if (server == null || owner == null) return;
        if (!active(owner, room) || !keptElsewhere(null, owner, room)) setKeeper(owner, room, GlobalPos.of(level.dimension(), pos));
        setActive(owner, room, true, "");
    }

    /**
     * The room block at pos is broken, moved or incomplete. The room only stops if no other room block keeps it running.
     * missing: what it still needs nearby ("1× Archiefkast"), or "" if that isn't the reason.
     */
    public static void blockStopped(Level level, BlockPos pos, UUID owner, Room room, String missing) {
        if (server == null || owner == null || keptElsewhere(GlobalPos.of(level.dimension(), pos), owner, room)) return;
        setKeeper(owner, room, null);
        setActive(owner, room, false, missing);
    }

    /** Another room block than the one at self keeps this room running, and it still stands inside the hospital. */
    private static boolean keptElsewhere(GlobalPos self, UUID owner, Room room) {
        GlobalPos k = server.overworld().getAttachedOrElse(KEEPERS, Map.of()).getOrDefault(owner, Map.of()).get(room.id());
        if (k == null || k.equals(self)) return false;
        ServerLevel l = server.getLevel(k.dimension());
        if (l == null || !owner.equals(Claims.ownerAt(l, k.pos()))) return false;
        return !l.isLoaded(k.pos()) || l.getBlockState(k.pos()).getBlock() == room.block();
    }

    /** Where the block stands that keeps this room running, or null if it isn't in this world. */
    public static BlockPos blockOf(UUID owner, Room room, ServerLevel level) {
        GlobalPos k = server.overworld().getAttachedOrElse(KEEPERS, Map.of()).getOrDefault(owner, Map.of()).get(room.id());
        return k == null || !k.dimension().equals(level.dimension()) ? null : k.pos();
    }

    private static void setKeeper(UUID owner, Room room, GlobalPos at) {
        Map<UUID, Map<String, GlobalPos>> all = new HashMap<>(server.overworld().getAttachedOrElse(KEEPERS, Map.of()));
        Map<String, GlobalPos> m = new HashMap<>(all.getOrDefault(owner, Map.of()));
        if (java.util.Objects.equals(m.get(room.id()), at)) return;
        if (at == null) m.remove(room.id());
        else m.put(room.id(), at);
        all.put(owner, Map.copyOf(m));
        server.overworld().setAttached(KEEPERS, Map.copyOf(all));
    }

    /** Switches the room on or off and tells the members. Room blocks go through blockWorks and blockStopped. */
    public static void setActive(UUID owner, Room room, boolean on, String missing) {
        if (server == null || owner == null) return;
        Map<UUID, List<String>> m = new HashMap<>(server.overworld().getAttachedOrElse(ACTIVE, Map.of()));
        List<String> l = new ArrayList<>(m.getOrDefault(owner, List.of()));
        boolean changed = on ? !l.contains(room.id()) && l.add(room.id()) : l.remove(room.id());
        if (!changed) return;
        m.put(owner, List.copyOf(l));
        server.overworld().setAttached(ACTIVE, Map.copyOf(m));
        Component msg = Component.literal(on ? "✔ The " + room.displayName + " is up and running." : "⚠ The " + room.displayName + " stopped working: "
                        + (missing.isEmpty() ? "check its room block." : "it needs " + missing + " within " + nl.hospimc.block.RoomBlock.RANGE + " blocks of its room block."))
                .withStyle(on ? ChatFormatting.GREEN : ChatFormatting.GOLD);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (Claims.isMember(p, owner)) {
            if (on) p.sendOverlayMessage(msg);
            else p.sendSystemMessage(msg);   // in chat, so you can still read it later
        }
    }

    private static void setRooms(UUID owner, List<Room> rooms) {
        Map<UUID, List<String>> m = new HashMap<>(all());
        m.put(owner, rooms.stream().map(Room::id).toList());
        server.overworld().setAttached(DATA, Map.copyOf(m));
    }

    /** The hospital is gone for good: forget its rooms and their levels. */
    static void forget(UUID owner) {
        drop(DATA, owner);
        drop(ACTIVE, owner);
        drop(KEEPERS, owner);
        drop(LEVELS, owner);
        drop(HOSPITAL_XP, owner);
    }

    private static <T> void drop(AttachmentType<Map<UUID, T>> type, UUID owner) {
        Map<UUID, T> m = new HashMap<>(server.overworld().getAttachedOrElse(type, Map.of()));
        if (m.remove(owner) != null) server.overworld().setAttached(type, Map.copyOf(m));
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

    /** Why this upgrade can't be built yet, or null if it can (items checked against the storage, no euro check). */
    public static String blocker(UUID owner, Room room, Container storage) { return blocker(null, owner, room, storage); }

    /**
     * Why the next level of this room (level I = building it) can't be bought, or null if it can.
     * Items come from the desk storage; euros from the hospital kas, then the wallet of p (skipped when p is null).
     */
    public static String blocker(ServerPlayer p, UUID owner, Room room, Container storage) {
        int cur = level(owner, room), next = cur + 1;
        if (cur >= MAX_LEVEL) return "Already level III. It doesn't go to IV, we checked.";
        String role = p == null ? null : Claims.managerBlocker(p, owner, "buy upgrades");
        if (role != null) return role;
        if (cur == 0 && room.parent != null && !has(owner, room.parent)) return "Build the " + room.parent.displayName + " first.";
        if (cur > 0 && !active(owner, room)) return "Place its room block and get it working before you expand it.";
        int needTier = room.tierFor(next);
        if (Hospital.tier(owner).ordinal() < needTier) return (cur == 0 ? "" : "Level " + roman(next) + ": ") + "your hospital must be a "
                + Hospital.Tier.values()[needTier].prefix + " first.";
        if (next == MAX_LEVEL && Hospital.topMemberTier(owner, p) < LEVEL3_RANK_TIER)
            return "Level III needs a huisarts or specialist in the hospital (online, or the owner).";
        for (Cost c : room.costs) {
            if (count(storage, c.item.get()) < c.count * next) return "Put " + room.costText(next).replaceFirst("^€[0-9.]+, ", "") + " in the desk storage.";
        }
        if (p != null && Kas.available(p, owner) < room.euros(next))
            return "Costs " + nl.hospimc.career.Wallet.format(room.euros(next)) + " (" + Kas.shortText(p, owner) + ").";
        return null;
    }

    /** Builds the room (level I) or buys its next level. */
    public static boolean build(ServerPlayer p, UUID owner, Room room, Container storage) {
        String why = blocker(p, owner, room, storage);
        if (why != null) {
            p.sendOverlayMessage(Component.literal(why).withStyle(ChatFormatting.RED));
            return false;
        }
        int next = level(owner, room) + 1;
        if (!Kas.spend(p, owner, room.euros(next))) return false;
        for (Cost c : room.costs) remove(storage, c.item.get(), c.count * next);
        Component msg;
        if (next == 1) {
            List<Room> rooms = new ArrayList<>(of(owner));
            rooms.add(room);
            setRooms(owner, rooms);
            deliver(owner, new ItemStack(room.block()));
            p.level().playSound(null, p.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 1f, 1.2f);
            msg = Component.literal("🏗 " + p.getPlainTextName() + " bought the " + room.displayName + " block. It is in the desk storage: place it in the base to open it.").withStyle(ChatFormatting.GREEN);
        } else {
            setLevel(owner, room, next);
            p.level().playSound(null, p.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1f, 1.3f);
            msg = Component.literal("🏗 " + p.getPlainTextName() + " expanded the " + room.displayName + " to level " + roman(next) + ": " + room.perk(next) + ".").withStyle(ChatFormatting.GREEN);
        }
        for (ServerPlayer o : server.getPlayerList().getPlayers()) if (Claims.isMember(o, owner)) o.sendSystemMessage(msg);
        return true;
    }

    /** Owner killed by an enemy inside their own base: one upgrade is raided. */
    public static void raid(ServerLevel level, ServerPlayer owner, ServerPlayer raider) {
        UUID id = Claims.ownedBy(owner.getUUID());
        if (id == null) return;
        List<Room> rooms = new ArrayList<>(of(id));
        if (rooms.isEmpty()) return;
        Room lost = rooms.get(level.getRandom().nextInt(rooms.size()));
        int lvl = level(id, lost);
        for (Cost c : lost.costs) Block.popResource(level, owner.blockPosition(), new ItemStack(c.item.get(), Math.max(1, c.count * lvl / 2)));
        if (lvl > 1) {
            // An expanded room loses a level instead of the whole department.
            setLevel(id, lost, lvl - 1);
            level.getServer().getPlayerList().broadcastSystemMessage(Component.literal("🔥 " + raider.getPlainTextName() + " raided the "
                    + lost.displayName + " of " + owner.getPlainTextName() + ": it drops to level " + roman(lvl - 1) + "!").withStyle(ChatFormatting.RED), false);
            return;
        }
        rooms.remove(lost);
        // Upgrades that depended on it go too.
        List<Room> gone = new ArrayList<>(List.of(lost));
        while (rooms.removeIf(r -> gone.contains(r.parent) && gone.add(r))) { }   // and what depended on those
        setRooms(id, rooms);
        for (Room r : gone) setLevel(id, r, 1);
        level.getServer().getPlayerList().broadcastSystemMessage(Component.literal("🔥 " + raider.getPlainTextName() + " raided the "
                + lost.displayName + " of " + owner.getPlainTextName() + "!").withStyle(ChatFormatting.RED), false);
    }

    /** In old worlds the bench was the Waiting Room's room block: put a ticket machine in its place, and the bench in the desk storage. */
    private static void replaceBenches() {
        for (var e : server.overworld().getAttachedOrElse(KEEPERS, Map.of()).entrySet()) {
            GlobalPos at = e.getValue().get(Room.WAITING_ROOM.id());
            ServerLevel l = at == null ? null : server.getLevel(at.dimension());
            if (l == null || !l.isLoaded(at.pos()) || l.getBlockState(at.pos()).is(Room.WAITING_ROOM.block())) continue;
            net.minecraft.world.level.block.state.BlockState old = l.getBlockState(at.pos());
            if (old.is(nl.hospimc.registry.ModBlocks.RECEPTION_BENCH) && e.getKey().equals(Claims.ownerAt(l, at.pos()))) {
                var facing = nl.hospimc.block.FurnitureBlock.FACING;
                l.setBlockAndUpdate(at.pos(), Room.WAITING_ROOM.block().defaultBlockState().setValue(facing, old.getValue(facing)));
                deliver(e.getKey(), new ItemStack(old.getBlock()));
            } else blockStopped(l, at.pos(), e.getKey(), Room.WAITING_ROOM, "");
        }
    }

    /** The timed deliveries stop at this many in the desk storage. Enough for every upgrade, except Helipad III (24 adrenaline: add 8 by hand). */
    private static final int STOCK = 64, STOCK_ADRENALINE = 16;

    /** A timed delivery: tops the desk storage up to the limit. Unlike deliver, what doesn't fit never drops on the desk. */
    private static void restock(UUID owner, Item item, int count, int limit) {
        DeskBlockEntity desk = DeskBlockEntity.of(server, owner);
        if (desk == null) return;
        int n = Math.min(count, limit - count(desk.storage, item));
        if (n > 0) desk.storage.addItem(new ItemStack(item, n));
    }

    /** Every 5 minutes the pharmacy and cafeteria restock the desk storage. */
    public static void tick(MinecraftServer s) {
        if (s.getTickCount() % 20 == 0) replaceBenches();
        if (s.getTickCount() % (20 * 60 * 5) != 0) return;
        for (Map.Entry<UUID, List<String>> e : all().entrySet()) {
            UUID owner = e.getKey();
            GlobalPos core = Claims.coreOf(owner);
            if (core == null) continue;
            int ph = working(owner, Room.PHARMACY);
            if (ph > 0) {
                restock(owner, ModItems.BANDAGE, ph >= 2 ? 4 : 2, STOCK);
                restock(owner, ModItems.PILL_STRIP, ph >= 2 ? 2 : 1, STOCK);
                if (ph >= 3) restock(owner, ModItems.ADRENALINE, 1, STOCK_ADRENALINE);
            }
            int caf = working(owner, Room.CAFETERIA);
            if (caf > 0) restock(owner, ModItems.COFFEE, 2 * caf + (caf >= 2 ? 2 : 0), STOCK);
        }
    }
}
