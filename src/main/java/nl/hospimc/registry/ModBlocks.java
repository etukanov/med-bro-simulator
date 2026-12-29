package nl.hospimc.registry;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import nl.hospimc.HospiMC;
import nl.hospimc.block.BigParts;
import nl.hospimc.block.HospitalCoreBlock;
import nl.hospimc.block.SupplyCrateBlock;
import nl.hospimc.item.GearTier;

import java.util.function.Function;

import static nl.hospimc.block.BigParts.at;
import static nl.hospimc.block.FurnitureBlock.box;

public final class ModBlocks {
    public static final Block RECEPTION_DESK = register("reception_desk", p -> new HospitalCoreBlock(p, Shapes.or(box(0, 0, 0, 16, 13, 6), box(0, 0, 6, 16, 10, 16))),
            BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(5f, 1200f).lightLevel(s -> 10).noOcclusion());
    public static final Block SUPPLY_CRATE = register("supply_crate", p -> new SupplyCrateBlock(p, GearTier.COMMON),
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(2.5f).lightLevel(s -> 12));
    public static final Block RARE_SUPPLY_CRATE = register("rare_supply_crate", p -> new SupplyCrateBlock(p, GearTier.RARE),
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(2.5f).lightLevel(s -> 12));
    public static final Block LEGENDARY_SUPPLY_CRATE = register("legendary_supply_crate", p -> new SupplyCrateBlock(p, GearTier.LEGENDARY),
            BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(2.5f).lightLevel(s -> 14));
    public static final Block STUDY_DESK = register("study_desk", p -> new nl.hospimc.block.StudyDeskBlock(p, box(0, 0, 0, 16, 12.5, 16)),
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.5f).noOcclusion());

    /** The emergency screen where you take calls (raids). */
    public static final Block SPOEDBORD = register("spoedbord", nl.hospimc.block.SpoedbordBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(2.5f, 6f).lightLevel(s -> 7).noOcclusion()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE));
    public static final net.minecraft.world.level.block.entity.BlockEntityType<nl.hospimc.block.SpoedbordBlockEntity> SPOEDBORD_ENTITY = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, HospiMC.id("spoedbord"),
            new net.minecraft.world.level.block.entity.BlockEntityType<>(nl.hospimc.block.SpoedbordBlockEntity::new, java.util.Set.of(SPOEDBORD)));

    /** Centraal Archief: big shared storage (180 slots) for a hospital's members. */
    public static final Block ARCHIEFKAST = register("archiefkast", p -> new nl.hospimc.block.ArchiveBlock(p, box(0, 0, 2, 16, 16, 16)),
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(3f, 1200f).noOcclusion());
    public static final net.minecraft.world.level.block.entity.BlockEntityType<nl.hospimc.block.ArchiveBlock.Entity> ARCHIVE_ENTITY = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, HospiMC.id("archiefkast"),
            new net.minecraft.world.level.block.entity.BlockEntityType<>(nl.hospimc.block.ArchiveBlock.Entity::new, java.util.Set.of(ARCHIEFKAST)));

    public static final Block IV_POLE = register("iv_pole", nl.hospimc.block.IvPoleBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2f, 6f).noOcclusion());
    public static final net.minecraft.world.level.block.entity.BlockEntityType<nl.hospimc.block.IvPoleBlock.Entity> IV_POLE_ENTITY = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, HospiMC.id("iv_pole"),
            new net.minecraft.world.level.block.entity.BlockEntityType<>(nl.hospimc.block.IvPoleBlock.Entity::new, java.util.Set.of(IV_POLE)));

    // Doors: staff only inside a hospital
    public static final Block SPOED_DOOR = register("spoed_door", nl.hospimc.block.HospitalDoorBlock::new, door(MapColor.COLOR_RED));
    public static final Block HOSPITAL_DOOR = register("hospital_door", nl.hospimc.block.HospitalDoorBlock::new, door(MapColor.SNOW));
    public static final Block ENTRANCE_DOOR = register("entrance_door", nl.hospimc.block.EntranceDoorBlock::new, door(MapColor.METAL));
    public static final net.minecraft.world.level.block.entity.BlockEntityType<nl.hospimc.block.EntranceDoorBlock.Sensor> ENTRANCE_DOOR_ENTITY = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, HospiMC.id("entrance_door"),
            new net.minecraft.world.level.block.entity.BlockEntityType<>(nl.hospimc.block.EntranceDoorBlock.Sensor::new, java.util.Set.of(ENTRANCE_DOOR)));

    // Hospital floors, also as stairs and slabs
    public static final Block WHITE_LINOLEUM = floor("white_linoleum", MapColor.SNOW);
    public static final Block WHITE_LINOLEUM_STAIRS = stairs("white_linoleum_stairs", WHITE_LINOLEUM, MapColor.SNOW);
    public static final Block WHITE_LINOLEUM_SLAB = slab("white_linoleum_slab", MapColor.SNOW);
    public static final Block MINT_LINOLEUM = floor("mint_linoleum", MapColor.GRASS);
    public static final Block MINT_LINOLEUM_STAIRS = stairs("mint_linoleum_stairs", MINT_LINOLEUM, MapColor.GRASS);
    public static final Block MINT_LINOLEUM_SLAB = slab("mint_linoleum_slab", MapColor.GRASS);
    public static final Block LIGHT_BLUE_LINOLEUM = floor("light_blue_linoleum", MapColor.COLOR_LIGHT_BLUE);
    public static final Block LIGHT_BLUE_LINOLEUM_STAIRS = stairs("light_blue_linoleum_stairs", LIGHT_BLUE_LINOLEUM, MapColor.COLOR_LIGHT_BLUE);
    public static final Block LIGHT_BLUE_LINOLEUM_SLAB = slab("light_blue_linoleum_slab", MapColor.COLOR_LIGHT_BLUE);
    public static final Block GRAY_LINOLEUM = floor("gray_linoleum", MapColor.COLOR_GRAY);
    public static final Block GRAY_LINOLEUM_STAIRS = stairs("gray_linoleum_stairs", GRAY_LINOLEUM, MapColor.COLOR_GRAY);
    public static final Block GRAY_LINOLEUM_SLAB = slab("gray_linoleum_slab", MapColor.COLOR_GRAY);

    // Furniture
    /** Locker: swaps what you wear with the outfit inside. */
    public static final Block KLEEDKAST = register("kleedkast", nl.hospimc.block.KleedkastBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.5f, 1200f).sound(BlockSoundSets.METAL).noOcclusion()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE));
    public static final net.minecraft.world.level.block.entity.BlockEntityType<nl.hospimc.block.KleedkastBlock.Entity> KLEEDKAST_ENTITY = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, HospiMC.id("kleedkast"),
            new net.minecraft.world.level.block.entity.BlockEntityType<>(nl.hospimc.block.KleedkastBlock.Entity::new, java.util.Set.of(KLEEDKAST)));
    /** A normal bed in every way, so it counts for the ICU and the Emergency Department too. Villagers don't claim it. */
    public static final Block HOSPITAL_BED = register("hospital_bed", p -> new net.minecraft.world.level.block.BedBlock(net.minecraft.world.item.DyeColor.WHITE, p),
            BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(0.4f).sound(BlockSoundSets.METAL).noOcclusion()
                    .bounceRestitution(0.75f).fallDistanceReduction(0.5f).pushReaction(net.minecraft.world.level.material.PushReaction.POPPED));
    public static final Block TL_LAMP = register("tl_lamp", nl.hospimc.block.TlLampBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.NONE).strength(0.3f).sound(BlockSoundSets.GLASS).lightLevel(s -> s.getValue(nl.hospimc.block.TlLampBlock.LIT) ? 15 : 0).noOcclusion()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.POPPED));

    /** Trash bin: whatever is inside is gone at the next sunrise. */
    public static final Block RMA_VAT = register("rma_vat", nl.hospimc.block.RmaVatBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(1f, 6f).sound(BlockSoundSets.METAL).noOcclusion()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE));
    public static final net.minecraft.world.level.block.entity.BlockEntityType<nl.hospimc.block.RmaVatBlock.Entity> RMA_VAT_ENTITY = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, HospiMC.id("rma_vat"),
            new net.minecraft.world.level.block.entity.BlockEntityType<>(nl.hospimc.block.RmaVatBlock.Entity::new, java.util.Set.of(RMA_VAT)));

    /** The building permit: a UZ places it to add an annex to its grounds. */
    public static final Block BOUWVERGUNNING = register("bouwvergunning", p -> new nl.hospimc.block.BouwvergunningBlock(p,
                    Shapes.or(box(2, 0, 7.5, 4, 16, 9.5), box(12, 0, 7.5, 14, 16, 9.5), box(1, 5, 6.5, 15, 16, 7.5))),
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(2f, 1200f).sound(BlockSoundSets.WOOD).noOcclusion()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE));

    public static final Block IRON_LUNG = register("iron_lung", nl.hospimc.block.IronLungBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.5f, 6f).sound(BlockSoundSets.METAL).noOcclusion()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE));
    /** The Waiting Room's room block, but also something to find in the call buildings. */
    public static final Block TICKET_MACHINE = register("ticket_machine", p -> new nl.hospimc.block.TicketMachineBlock(p, Shapes.or(box(3, 0, 3, 13, 2, 13), box(5.5, 2, 6, 10.5, 9, 10), box(3.5, 9, 4, 12.5, 16, 12))),
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(2f, 6f).sound(BlockSoundSets.METAL).noOcclusion());
    public static final Block NUMBER_DISPLAY = register("number_display", p -> new nl.hospimc.block.NumberBlock(p, box(0, 3, 13, 16, 13, 16)),
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(2f, 6f).sound(BlockSoundSets.METAL).lightLevel(s -> 5).noOcclusion());
    public static final net.minecraft.world.level.block.entity.BlockEntityType<nl.hospimc.block.NumberBlock.Entity> NUMBER_ENTITY = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, HospiMC.id("number"),
            new net.minecraft.world.level.block.entity.BlockEntityType<>(nl.hospimc.block.NumberBlock.Entity::new, java.util.Set.of(TICKET_MACHINE, NUMBER_DISPLAY)));

    // Only in the Jessa Ziekenhuis bouwwerf, see tools/jessa_bouwwerf.py and world/Bouwwerf
    public static final Block MORGUE_DRAWER = register("morgue_drawer", nl.hospimc.block.MorgueDrawerBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.5f, 6f).sound(BlockSoundSets.METAL).noOcclusion()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE));
    public static final Block WAITING_PATIENT = register("waiting_patient", p -> new nl.hospimc.block.WaitingPatientBlock(p,
                    "\"Is it my turn yet?\"", "He came in with a cough.", "She only needed a doctor's note.", "\"They said five minutes.\"", "His parking ticket expired in 1961."),
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(0.8f).sound(BlockSoundSets.BONE_BLOCK).noOcclusion());
    public static final Block NUMBER_743 = register("number_743", p -> new nl.hospimc.block.WaitingPatientBlock(p,
                    "Number 743. He has been waiting since 1953.", "\"Don't even think about jumping the queue.\"", "\"Is that 744 behind me? Good. BEHIND me.\""),
            fixed(MapColor.SNOW));
    public static final Block EMERGENCY_GENERATOR = register("emergency_generator", p -> new nl.hospimc.block.SiteSwitchBlock(p, box(0, 0, 1, 16, 15, 16),
            "Clunk. No fuel. The purchase order is from 1987."), fixed(MapColor.COLOR_ORANGE).lightLevel(s -> s.getValue(nl.hospimc.block.SiteSwitchBlock.LIT) ? 9 : 0));
    public static final Block NEXT_BUTTON = register("next_button", p -> new nl.hospimc.block.SiteSwitchBlock(p, box(3, 0, 3, 13, 6, 13),
            "Nobody has pressed this since 1953. Nobody is listening either."), fixed(MapColor.COLOR_RED).lightLevel(s -> s.getValue(nl.hospimc.block.SiteSwitchBlock.LIT) ? 12 : 4));
    public static final Block BOUWHEK = register("bouwhek", p -> new nl.hospimc.block.BouwhekBlock(p, "🚧 Verboden voor onbevoegden. The builders are on a break until 2031."),
            BlockBehaviour.Properties.of().mapColor(MapColor.NONE).strength(12f, 1200f).sound(BlockSoundSets.CHAIN).noOcclusion());

    // From the other Code Zwart buildings, see tools/site_blocks.py and world/Site. These two you can make yourself:
    public static final Block HAND_GEL = register("hand_gel", nl.hospimc.block.HandGelBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(1f, 6f).sound(BlockSoundSets.METAL).noOcclusion());
    public static final Block BRISTOL_CHART = register("bristol_chart", nl.hospimc.block.BristolChartBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(0.5f).sound(BlockSoundSets.WOOD).noOcclusion().noCollision());
    // MS Norovirus
    public static final Block CABIN_DOOR = register("cabin_door", p -> new nl.hospimc.block.BouwhekBlock(p, "🚪 \"Occupied!\""), fixed(MapColor.SNOW));
    public static final Block QUARANTINE_TAPE = register("quarantine_tape", p -> new nl.hospimc.block.BouwhekBlock(p, "☣ Quarantine. It has been two weeks for eleven years now."), fixed(MapColor.COLOR_YELLOW));
    public static final Block BUFFET = register("buffet", p -> new nl.hospimc.block.SiteSwitchBlock(p, box(0, 0, 0, 16, 12, 16), "All you can eat. You can't."), fixed(MapColor.METAL));
    public static final Block SHIP_HORN = register("ship_horn", p -> new nl.hospimc.block.SiteSwitchBlock(p, Shapes.or(box(0, 0, 1, 16, 11, 16), box(6, 11, 7, 10, 16, 11)),
            "Pffft. Even the horn is dehydrated."), fixed(MapColor.COLOR_GRAY));
    // De Mutualiteit
    public static final Block LOKET = register("loket", p -> new nl.hospimc.block.SiteSwitchBlock(p, Shapes.or(box(0, 0, 0, 16, 11, 16), box(0, 11, 8, 16, 16, 9)),
            "Closed. The next one is closed as well."), fixed(MapColor.WOOD).lightLevel(s -> s.getValue(nl.hospimc.block.SiteSwitchBlock.LIT) ? 9 : 0));
    // The hospital car park
    public static final Block PAY_MACHINE = register("pay_machine", p -> new nl.hospimc.block.SiteSwitchBlock(p, box(1, 0, 3, 15, 16, 15),
            "€2 for the first hour. €900 for the second."), fixed(MapColor.COLOR_YELLOW).lightLevel(s -> 7));
    public static final Block SLAGBOOM = register("slagboom", p -> new nl.hospimc.block.BouwhekBlock(p, "🅿 It opens for ambulances. And for nobody else."), fixed(MapColor.COLOR_RED));
    public static final Block LICENSE_PLATE = register("license_plate", p -> new nl.hospimc.block.SiteSwitchBlock(p, box(0, 4, 15, 16, 14, 16),
            "Parked here in 2009. The ticket under the wiper is a small book."), fixed(MapColor.SNOW).lightLevel(s -> s.getValue(nl.hospimc.block.SiteSwitchBlock.LIT) ? 12 : 0));
    // UHasselt. The blackboard and the course notes you can make yourself:
    public static final Block BLACKBOARD = register("blackboard", nl.hospimc.block.BlackboardBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).strength(1f).sound(BlockSoundSets.WOOD).noOcclusion().noCollision());
    public static final Block SYLLABUS = register("syllabus", nl.hospimc.block.SyllabusBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(0.5f).sound(BlockSoundSets.WOOD).noOcclusion());
    public static final Block INFO_DESK = register("info_desk", p -> new nl.hospimc.block.SiteSwitchBlock(p, box(0, 0, 0, 16, 13, 16), "\"The info desk is closed for information.\""), fixed(MapColor.WOOD));
    public static final Block ENTRY_GATE = register("entry_gate", p -> new nl.hospimc.block.BouwhekBlock(p, "🎓 Students only. You still look like one, but no."), fixed(MapColor.METAL));
    public static final Block PROJECTOR = register("projector", p -> new nl.hospimc.block.SiteSwitchBlock(p, box(2, 0, 2, 14, 14, 14),
            "\"No signal.\" It has never had a signal."), fixed(MapColor.COLOR_GRAY).lightLevel(s -> s.getValue(nl.hospimc.block.SiteSwitchBlock.LIT) ? 12 : 0));
    public static final Block ANSWER_BOX = register("answer_box", p -> new nl.hospimc.block.SiteSwitchBlock(p, box(1, 0, 2, 15, 12, 16), "When in doubt: C. It isn't C."), fixed(MapColor.COLOR_ORANGE));
    public static final Block HAND_IN_TRAY = register("hand_in_tray", p -> new nl.hospimc.block.SiteSwitchBlock(p, box(0, 0, 0, 16, 16, 16), "\"Office hours: by appointment. Appointments: during office hours.\""), fixed(MapColor.WOOD));

    // The places you explore without a call, see tools/place_blocks.py and world/Places. These you can make yourself:
    public static final Block KOT_BELLS = register("kot_bells", p -> new nl.hospimc.block.PlaceBlock(p, box(3, 1, 14.5, 13, 15, 16), nl.hospimc.world.Kot::ringAtHome),
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(1f, 6f).sound(BlockSoundSets.METAL).noOcclusion().noCollision());
    public static final Block BEER_CRATE = register("beer_crate", p -> new nl.hospimc.block.FurnitureBlock(p, box(0, 0, 2, 16, 16, 14)),
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(0.8f).sound(BlockSoundSets.WOOD).noOcclusion());
    public static final Block PIZZA_BOX = register("pizza_box", p -> new nl.hospimc.block.FurnitureBlock(p, box(1, 0, 1, 15, 5, 15)),
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(0.3f).sound(BlockSoundSets.WOOL).noOcclusion());
    public static final Block ARMCHAIR = register("armchair", p -> new nl.hospimc.block.SeatBlock(p, Shapes.or(box(0, 0, 2, 16, 8, 15), box(2, 8, 12, 14, 16, 15.5)), "Nobody has ever got up from this chair on their own."),
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_RED).strength(1.5f).sound(BlockSoundSets.WOOD).noOcclusion());
    public static final Block BINGO_REGULAR = register("bingo_regular", p -> new nl.hospimc.block.BingoRegularBlock(p,
                    "\"Shhh. He's about to call.\"", "One number away since 1997.", "She has four cards. That's not allowed.", "\"Is it Thursday?\"", "Her visitors are on their way. From 2003."),
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_RED).strength(1.5f).sound(BlockSoundSets.BONE_BLOCK).noOcclusion());
    public static final Block ROLLATOR = register("rollator", p -> new nl.hospimc.block.FurnitureBlock(p, box(2, 0, 1, 14, 14, 14)),
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(1f, 6f).sound(BlockSoundSets.METAL).noOcclusion());
    public static final Block WHEELCHAIR = register("wheelchair", p -> new nl.hospimc.block.SeatBlock(p, Shapes.or(box(1, 0, 1, 15, 8, 14), box(3, 8, 12.5, 13, 16, 14)), "It pulls to the left. They all do."),
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLUE).strength(1.5f, 6f).sound(BlockSoundSets.METAL).noOcclusion());
    public static final Block BINGO_DRUM = register("bingo_drum", p -> new nl.hospimc.block.PlaceBlock(p, box(1, 0, 2.5, 15, 15, 13.5), nl.hospimc.world.Rusthuis::drawAtHome),
            BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(1.5f).sound(BlockSoundSets.METAL).noOcclusion());
    /** A whole machine in one block: the model is almost two high, the block itself is one. */
    public static final Block VENDING_MACHINE = register("vending_machine", p -> new nl.hospimc.block.PlaceBlock(p, box(0, 0, 2, 16, 16, 16), nl.hospimc.world.Wachtzaal::vend),
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(2.5f, 6f).sound(BlockSoundSets.METAL).lightLevel(s -> 7).noOcclusion());
    // Studentenkot
    public static final Block DIRTY_DISHES = register("dirty_dishes", p -> new nl.hospimc.block.PlaceBlock(p, box(1, 0, 1, 15, 9, 15), nl.hospimc.world.Places.says("They are load-bearing by now.")), fixed(MapColor.SNOW));
    public static final Block DEPOSIT_BOX = register("deposit_box", p -> new nl.hospimc.block.PlaceBlock(p, box(0, 0, 1, 16, 16, 16),
            nl.hospimc.world.Places.says("🔒 Eight deposits. The landlord has the key, and an explanation for every scratch.")), fixed(MapColor.COLOR_GRAY));
    // Rusthuis Avondrood
    public static final Block PRIZE_TABLE = register("prize_table", p -> new nl.hospimc.block.PlaceBlock(p, box(0, 0, 1, 16, 11, 16),
            nl.hospimc.world.Places.says("🎁 First prize: a ham. You need a full card, and a dead caller.")), fixed(MapColor.COLOR_RED));
    public static final Block BINGO_LIGHT = register("bingo_light", Block::new, fixed(MapColor.COLOR_ORANGE).lightLevel(s -> 12));
    public static final Block ROLLER_SHUTTER = register("roller_shutter", p -> new nl.hospimc.block.BouwhekBlock(p, "Closed. It says so on the shutter."), fixed(MapColor.METAL));
    // Wachtzaal
    public static final Block COUNTER_DOOR = register("counter_door", p -> new nl.hospimc.block.BouwhekBlock(p, "🔒 Staff only. Take a number."), fixed(MapColor.METAL));
    public static final Block PURPLE_DOOR = register("purple_door", p -> new nl.hospimc.block.FurnitureBlock(p, box(0, 0, 7.5, 16, 16, 8.5)), fixed(MapColor.COLOR_PURPLE).noCollision().lightLevel(s -> 11));
    public static final Block WALL_CLOCK = register("wall_clock", nl.hospimc.block.WallClockBlock::new, fixed(MapColor.SNOW).noCollision());
    /** Looks like the Waiting Room Bench, but can't be taken home. */
    public static final Block OLD_BENCH = register("old_bench", p -> new nl.hospimc.block.SeatBlock(p, box(0, 0, 1, 16, 8, 15), "Your number is 98,214. They're at 12."),
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(2f, 6f).noOcclusion().noLootTable());

    // One piece of decoration for every room, see tools/room_decor.py and world/RoomDecor
    public static final Block MAGAZINE_TABLE = register("magazine_table", p -> new nl.hospimc.block.PlaceBlock(p, box(0, 0, 0, 16, 9, 16), nl.hospimc.world.RoomDecor::magazines),
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.5f).sound(BlockSoundSets.WOOD).noOcclusion());
    public static final Block PRIVACY_CURTAIN = register("privacy_curtain", nl.hospimc.block.PrivacyCurtainBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(0.8f).sound(BlockSoundSets.WOOL).noOcclusion().noCollision()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE));
    public static final Block LIGHTBOX = register("lightbox", nl.hospimc.block.LightboxBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(1f).sound(BlockSoundSets.METAL).noOcclusion().noCollision()
                    .lightLevel(s -> s.getValue(nl.hospimc.block.LightboxBlock.FILM) == 0 ? 0 : 11));
    public static final Block MICROSCOPE = register("microscope", p -> new nl.hospimc.block.PlaceBlock(p, Shapes.or(box(1, 0, 2, 15, 10, 15), box(4.5, 10, 3.5, 11.5, 16, 13)), nl.hospimc.world.RoomDecor::microscope),
            BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(1.5f, 6f).sound(BlockSoundSets.METAL).noOcclusion());
    public static final Block MEDICINE_FRIDGE = register("medicine_fridge", nl.hospimc.block.MedicineFridgeBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(2f, 6f).sound(BlockSoundSets.METAL).lightLevel(s -> 5).noOcclusion()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE));
    public static final Block MICROWAVE = register("microwave", nl.hospimc.block.MicrowaveBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(2f, 6f).sound(BlockSoundSets.METAL).lightLevel(s -> s.getValue(nl.hospimc.block.MicrowaveBlock.LIT) ? 9 : 0).noOcclusion()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE));
    public static final net.minecraft.world.level.block.entity.BlockEntityType<nl.hospimc.block.MicrowaveBlock.Entity> MICROWAVE_ENTITY = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, HospiMC.id("microwave"),
            new net.minecraft.world.level.block.entity.BlockEntityType<>(nl.hospimc.block.MicrowaveBlock.Entity::new, java.util.Set.of(MICROWAVE)));
    public static final Block TEACHING_SKELETON = register("teaching_skeleton", nl.hospimc.block.TeachingSkeletonBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(1f).sound(BlockSoundSets.BONE_BLOCK).noOcclusion()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE));
    public static final net.minecraft.world.level.block.entity.BlockEntityType<nl.hospimc.block.TeachingSkeletonBlock.Entity> TEACHING_SKELETON_ENTITY = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, HospiMC.id("teaching_skeleton"),
            new net.minecraft.world.level.block.entity.BlockEntityType<>(nl.hospimc.block.TeachingSkeletonBlock.Entity::new, java.util.Set.of(TEACHING_SKELETON)));
    public static final Block ORGAN_SCALE = register("organ_scale", nl.hospimc.block.OrganScaleBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(1.5f, 6f).sound(BlockSoundSets.METAL).noOcclusion());
    public static final Block INKBLOT_PAINTING = register("inkblot_painting", nl.hospimc.block.InkblotBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(0.5f).sound(BlockSoundSets.WOOD).noOcclusion().noCollision());
    /** Shows the time of the game. Not the WALL_CLOCK of the Wachtzaal, which stands still. */
    public static final Block HOSPITAL_CLOCK = register("hospital_clock", nl.hospimc.block.HospitalClockBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(0.5f).sound(BlockSoundSets.METAL).noOcclusion().noCollision());
    public static final net.minecraft.world.level.block.entity.BlockEntityType<nl.hospimc.block.HospitalClockBlock.Entity> HOSPITAL_CLOCK_ENTITY = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, HospiMC.id("hospital_clock"),
            new net.minecraft.world.level.block.entity.BlockEntityType<>(nl.hospimc.block.HospitalClockBlock.Entity::new, java.util.Set.of(HOSPITAL_CLOCK)));
    // The larger pieces, see tools/big_furniture.py, block/BigParts and world/Gadgets
    public static final Block TV = register("tv", nl.hospimc.block.TvBlock::new,
            gadget(MapColor.COLOR_BLACK).lightLevel(s -> s.getValue(nl.hospimc.block.TvBlock.CHANNEL) == 0 ? 0 : 7).noCollision());
    public static final Block CT_SCANNER = register("ct_scanner", p -> new nl.hospimc.block.GadgetBlock(p, new BigParts(2, 2, 3, 2,
                    at(10, 0, 5, 22, 8.5, 33), at(9.5, 8.5, 1, 22.5, 11, 46), at(1, 0, 33, 31, 7, 46), at(1, 7, 33, 6.5, 27, 46), at(25.5, 7, 33, 31, 27, 46), at(2, 22, 33, 30, 30, 46)),
                    60, nl.hospimc.world.Gadgets::scan, nl.hospimc.world.Gadgets::scanned),
            gadget(MapColor.SNOW).lightLevel(s -> s.getValue(nl.hospimc.block.GadgetBlock.LIT) ? 10 : 0));
    public static final Block COMPUTER = register("computer", p -> new nl.hospimc.block.GadgetBlock(p, BigParts.single(at(.5, 0, 3, 15.5, 1, 13), at(.5, 1, 9.5, 15.5, 14, 13)), nl.hospimc.world.Gadgets::computer),
            gadget(MapColor.COLOR_BLACK).strength(1f, 6f).lightLevel(s -> s.getValue(nl.hospimc.block.GadgetBlock.LIT) ? 5 : 0));
    public static final Block OFFICE_DESK = register("office_desk", p -> new nl.hospimc.block.BigFurnitureBlock(p, new BigParts(2, 1, 1, 0,
                    at(0, 14.5, 0, 32, 16, 16), at(.5, 0, 1, 2, 14.5, 15), at(2, 4, 13.5, 21, 14.5, 14.5), at(21, 0, 1, 31.5, 14.5, 15)), null),
            gadget(MapColor.WOOD).sound(BlockSoundSets.WOOD));
    public static final Block ROLLING_CHAIR = register("rolling_chair", nl.hospimc.block.RollingChairBlock::new, gadget(MapColor.COLOR_BLUE).strength(1f, 6f));
    public static final Block VENTILATOR = register("ventilator", p -> new nl.hospimc.block.GadgetBlock(p, new BigParts(1, 2, 1, 0, at(2, 0, 3, 14, 2.5, 14), at(2.5, 2.5, 4, 15.5, 18, 14), at(1.5, 18, 6, 14.5, 29, 9)),
                    nl.hospimc.world.Gadgets::ventilator), gadget(MapColor.SNOW).lightLevel(s -> s.getValue(nl.hospimc.block.GadgetBlock.LIT) ? 5 : 0));
    public static final Block SURGICAL_LAMP = register("surgical_lamp", nl.hospimc.block.SurgicalLampBlock::new,
            gadget(MapColor.SNOW).strength(1f, 6f).lightLevel(s -> s.getValue(nl.hospimc.block.GadgetBlock.LIT) ? 15 : 0));
    /** Not the Crash Cart: that is a weapon. */
    public static final Block CRASH_TROLLEY = register("crash_trolley", nl.hospimc.block.CrashTrolleyBlock::new, gadget(MapColor.COLOR_RED));
    public static final Block PILL_CART = register("pill_cart", nl.hospimc.block.PillCartBlock::new, gadget(MapColor.COLOR_LIGHT_GREEN));
    public static final Block APRON_RACK = register("apron_rack", p -> new nl.hospimc.block.BigFurnitureBlock(p, new BigParts(1, 2, 1, 0, at(1, 0, 4, 15, 1, 13), at(1.5, 1, 5, 14.5, 28, 9)),
            nl.hospimc.world.Gadgets::apron), gadget(MapColor.COLOR_BLUE).sound(BlockSoundSets.WOOL));
    public static final Block CENTRIFUGE = register("centrifuge", p -> new nl.hospimc.block.GadgetBlock(p, BigParts.single(at(1, 0, 1, 15, 9, 15)), 100, nl.hospimc.world.Gadgets::spin, nl.hospimc.world.Gadgets::spun),
            gadget(MapColor.SNOW));
    public static final Block TRAY_RACK = register("tray_rack", p -> new nl.hospimc.block.BigFurnitureBlock(p, new BigParts(1, 2, 1, 0, at(1, 0, 1.5, 15, 29, 14.5)), nl.hospimc.world.Gadgets::menu), gadget(MapColor.METAL));
    public static final Block PRINTER = register("printer", p -> new nl.hospimc.block.PlaceBlock(p, box(1, 0, 3, 15, 16, 15.5), nl.hospimc.world.Gadgets::print), gadget(MapColor.SNOW));
    public static final Block AQUARIUM = register("aquarium", p -> new nl.hospimc.block.BigFurnitureBlock(p, new BigParts(2, 2, 1, 0, at(.5, 0, 1, 31.5, 27, 16)), nl.hospimc.world.Gadgets::fish),
            gadget(MapColor.WATER).sound(BlockSoundSets.GLASS).lightLevel(s -> 9));
    public static final Block SINK = register("sink", p -> new nl.hospimc.block.PlaceBlock(p, Shapes.or(box(3, 0, 6, 13, 9, 15), box(1, 9, 2, 15, 13, 16), box(7, 13, 8, 9, 16, 15)), nl.hospimc.world.Gadgets::wash), gadget(MapColor.SNOW));
    public static final Block PLASTIC_PLANT = register("plastic_plant", p -> new nl.hospimc.block.BigFurnitureBlock(p, new BigParts(1, 2, 1, 0, at(3.5, 0, 3.5, 12.5, 8, 12.5), at(3, 8, 3, 13, 28, 13)), nl.hospimc.world.Gadgets::plant),
            gadget(MapColor.PLANT).strength(0.5f).sound(BlockSoundSets.GRASS));

    /** The slots of the Medicine Fridge, the Morgue Drawer, the Crash Trolley and the Pill Cart. */
    public static final net.minecraft.world.level.block.entity.BlockEntityType<nl.hospimc.block.StorageFurnitureBlock.Entity> STORAGE_FURNITURE_ENTITY = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, HospiMC.id("storage_furniture"),
            new net.minecraft.world.level.block.entity.BlockEntityType<>(nl.hospimc.block.StorageFurnitureBlock.Entity::new, java.util.Set.of(MEDICINE_FRIDGE, MORGUE_DRAWER, CRASH_TROLLEY, PILL_CART)));

    /** One sign for all special rooms: click it to pick the room and the arrow. */
    public static final Block HOSPITAL_SIGN = register("hospital_sign", nl.hospimc.block.HospitalSignBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLUE).strength(1f).lightLevel(s -> 6).noOcclusion().noCollision().pushReaction(net.minecraft.world.level.material.PushReaction.POPPED));

    public static final Block MEDICINE_CABINET = room("medicine_cabinet", nl.hospimc.world.Rooms.Room.PHARMACY, MapColor.SNOW,
            box(0, 0, 3.5, 16, 16, 16));
    /** The blue seat. Counts as a seat for every room that needs stairs, see Rooms.SEAT. */
    public static final Block RECEPTION_BENCH = register("waiting_bench", p -> new nl.hospimc.block.SeatBlock(p, Shapes.or(box(0, 0, 1, 16, 8, 13), box(1, 8, 12, 15, 16, 13.5)),
            "The doctor will see you in 3 to 5 working days."), roomProps(MapColor.COLOR_LIGHT_BLUE));
    public static final Block COFFEE_MACHINE = room("coffee_machine", nl.hospimc.world.Rooms.Room.CAFETERIA, MapColor.COLOR_BROWN,
            Shapes.or(box(0, 0, 1, 16, 6, 16), box(2, 6, 2.5, 14, 16, 15)));
    public static final Block LAB_BENCH = bigRoom("lab_bench", nl.hospimc.world.Rooms.Room.LAB, MapColor.COLOR_GRAY,
            Shapes.or(box(0, 0, 1, 16, 10, 16), box(0, 10, 0, 16, 11, 16)),
            new BigParts(2, 2, 1, 0, at(0, 0, 1, 32, 10, 16), at(0, 10, 0, 32, 11, 16), at(0, 11, 14, 32, 18.5, 15), at(0, 18.5, 8, 32, 30, 15)));
    public static final Block ICU_MONITOR = bigRoom("icu_monitor", nl.hospimc.world.Rooms.Room.ICU, MapColor.COLOR_BLACK,
            Shapes.or(box(2, 0, 3, 14, 2, 14), box(4.5, 2, 5.5, 11.5, 8, 9), box(1, 7.5, 6, 15, 16, 10)),
            new BigParts(2, 2, 1, 0, at(2, 0, 2, 13, 2, 13), at(2, 2, 3.5, 13, 30.25, 8.5), at(15.5, 0, 2, 31.5, 13, 15.5), at(22.5, 13, 9, 24.5, 17, 11), at(15, 17, 8, 32, 31, 11.5)));
    public static final Block OPERATING_TABLE = longRoom("operating_table", nl.hospimc.world.Rooms.Room.OPERATING_ROOM, MapColor.COLOR_CYAN,
            Shapes.or(box(4, 0, 8, 12, 8, 16), box(1.5, 8, 0, 14.5, 11, 16)),
            Shapes.or(box(4, 0, 0, 12, 8, 8), box(1.5, 8, 0, 14.5, 11, 16)));
    public static final Block TRAUMA_BAY = longRoom("trauma_bay", nl.hospimc.world.Rooms.Room.EMERGENCY, MapColor.COLOR_RED,
            box(1, 0, 0, 15, 10, 16),
            Shapes.or(box(1, 0, 0, 15, 10, 16), box(2, 10, 8, 14, 14, 16)));
    public static final Block BILLING_COUNTER = room("billing_counter", nl.hospimc.world.Rooms.Room.FACTURATIE, MapColor.COLOR_YELLOW,
            Shapes.or(box(0, 0, 1, 16, 10, 15), box(0, 10, 0, 16, 11, 16), box(7, 11, 5, 15, 15.5, 13)));
    public static final Block MRI_SCANNER = bigRoom("mri_scanner", nl.hospimc.world.Rooms.Room.RADIOLOGY, MapColor.SNOW,
            Shapes.or(box(0, 0, 5, 16, 5, 15), box(0, 5, 5, 3, 16, 15), box(13, 5, 5, 16, 16, 15), box(3, 13, 5, 13, 16, 15), box(4.5, 0, 0, 11.5, 6, 16)),
            new BigParts(2, 2, 3, 1, at(9, 0, 4, 23, 7.5, 18), at(8.5, 7.5, .5, 23.5, 10, 46), at(1, 0, 18, 31, 7, 47), at(1, 7, 18, 7, 24, 47), at(25, 7, 18, 31, 24, 47), at(1, 22, 18, 31, 27, 47), at(4, 27, 18, 28, 31, 47)));
    public static final Block LECTURE_PODIUM = room("lecture_podium", nl.hospimc.world.Rooms.Room.LECTURE_HALL, MapColor.COLOR_BROWN,
            Shapes.or(box(2, 0, 3, 14, 1.5, 14), box(3, 1.5, 5, 13, 11, 13), box(1.5, 11, 3, 14.5, 15, 14)));
    public static final Block HELIPAD_BEACON = room("helipad_beacon", nl.hospimc.world.Rooms.Room.HELIPAD, MapColor.COLOR_GRAY,
            Shapes.or(box(3, 0, 3, 13, 3, 13), box(6, 3, 6, 10, 9, 10), box(4.5, 9, 4.5, 11.5, 16, 11.5)));
    public static final Block AUTOPSY_TABLE = longRoom("autopsy_table", nl.hospimc.world.Rooms.Room.PATHOLOGY, MapColor.METAL,
            Shapes.or(box(2, 0, 2, 14, 8, 16), box(1, 8, 0, 15, 10, 16)),
            Shapes.or(box(2, 0, 0, 14, 8, 14), box(1, 8, 0, 15, 10, 16)));
    public static final Block NURSES_STATION = room("nurses_station", nl.hospimc.world.Rooms.Room.WARD, MapColor.TERRACOTTA_WHITE,
            Shapes.or(box(0, 0, 1, 16, 10, 15), box(0, 10, 0, 16, 11, 16), box(6, 11, 6, 14, 16, 12)));
    /** The PAAZ couch: two blocks long, and you can lie on it. */
    public static final Block PAAZ_COUCH = register("paaz_couch", p -> new nl.hospimc.block.PaazCouchBlock(p, nl.hospimc.world.Rooms.Room.PAAZ),
            roomProps(MapColor.COLOR_BROWN).pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE));
    public static final net.minecraft.world.level.block.entity.BlockEntityType<nl.hospimc.block.RoomBlock.Entity> ROOM_ENTITY = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, HospiMC.id("room"),
            new net.minecraft.world.level.block.entity.BlockEntityType<>(nl.hospimc.block.RoomBlock.Entity::new,
                    java.util.Set.of(MEDICINE_CABINET, RECEPTION_BENCH /* only in old worlds */, COFFEE_MACHINE, LAB_BENCH, ICU_MONITOR, OPERATING_TABLE, TRAUMA_BAY, BILLING_COUNTER, MRI_SCANNER, LECTURE_PODIUM, HELIPAD_BEACON, AUTOPSY_TABLE, PAAZ_COUCH, NURSES_STATION)));

    public static final net.minecraft.world.level.block.entity.BlockEntityType<nl.hospimc.block.DeskBlockEntity> DESK_ENTITY = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, HospiMC.id("reception_desk"),
            new net.minecraft.world.level.block.entity.BlockEntityType<>(nl.hospimc.block.DeskBlockEntity::new, java.util.Set.of(RECEPTION_DESK)));

    private ModBlocks() {}

    private static Block register(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties props) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, HospiMC.id(name));
        return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(props.setId(key)));
    }

    private static BlockBehaviour.Properties door(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).strength(3f, 6f).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.POPPED);
    }

    /** Can't be broken: a call needs it. */
    private static BlockBehaviour.Properties fixed(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).strength(-1f, 3600000f).noOcclusion().noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE);
    }

    private static BlockBehaviour.Properties building(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).strength(1.5f, 6f);
    }

    private static Block floor(String name, MapColor color) {
        return register(name, Block::new, building(color));
    }

    private static Block stairs(String name, Block full, MapColor color) {
        return register(name, p -> new net.minecraft.world.level.block.StairBlock(full.defaultBlockState(), p) {}, building(color));
    }

    private static Block slab(String name, MapColor color) {
        return register(name, net.minecraft.world.level.block.SlabBlock::new, building(color));
    }

    private static Block room(String name, nl.hospimc.world.Rooms.Room r, MapColor color, VoxelShape shape) {
        return register(name, p -> new nl.hospimc.block.RoomBlock(p, r, shape), roomProps(color));
    }

    /** Several blocks, see BigParts. old: its shape when it was one block. */
    private static Block bigRoom(String name, nl.hospimc.world.Rooms.Room r, MapColor color, VoxelShape old, BigParts parts) {
        return register(name, p -> new nl.hospimc.block.BigRoomBlock(p, r, old, parts), roomProps(color).pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE));
    }

    private static BlockBehaviour.Properties gadget(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).strength(2f, 6f).sound(BlockSoundSets.METAL).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE);
    }

    /** Two blocks long, see LongRoomBlock. */
    private static Block longRoom(String name, nl.hospimc.world.Rooms.Room r, MapColor color, VoxelShape foot, VoxelShape head) {
        return register(name, p -> new nl.hospimc.block.LongRoomBlock(p, r, foot, head), roomProps(color).pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE));
    }

    private static BlockBehaviour.Properties roomProps(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).strength(2.5f, 6f).lightLevel(st -> 4).noOcclusion();
    }

    public static void init() {}
}
