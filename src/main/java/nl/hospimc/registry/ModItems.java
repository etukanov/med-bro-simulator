package nl.hospimc.registry;

import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.level.block.Block;
import nl.hospimc.item.ArmorPiece;
import nl.hospimc.HospiMC;
import nl.hospimc.item.KeyItem;
import nl.hospimc.item.ResourceItem;
import nl.hospimc.item.Weapons;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAssets;
import java.util.function.Function;

public final class ModItems {
    public static final List<Item> ALL = new ArrayList<>();
    /** Every trinket, in tier order (see nl.hospimc.gear.Gear). */
    public static final List<nl.hospimc.item.TrinketItem> TRINKETS = new ArrayList<>();

    // ── Resources: study them at a Study Desk for XP ──
    public static final Item BANDAGE = register("bandage", p -> new ResourceItem(p, 2,
            sp -> sp.heal(4f), 40, "dress your wound (+2 ♥)"), new Item.Properties().stacksTo(16));
    public static final Item PILL_STRIP = register("pill_strip", p -> new ResourceItem(p, 3,
            sp -> sp.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 120, 0)), 100, "regeneration"), new Item.Properties().stacksTo(16));
    public static final Item BLOOD_SAMPLE = register("blood_sample", p -> new ResourceItem(p, 5), new Item.Properties());
    public static final Item ECTS = register("ects", p -> new ResourceItem(p, 10), new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final Item TEXTBOOK = register("textbook", p -> new ResourceItem(p, 15), new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));
    public static final Item ADRENALINE = register("adrenaline", p -> new ResourceItem(p, 20, ModItems::adrenaline, 400,
            "speed + strength (10s)"), new Item.Properties().stacksTo(8).rarity(Rarity.RARE));
    public static final Item PATIENT_FILE = register("patient_file", p -> new ResourceItem(p, 25), new Item.Properties().rarity(Rarity.RARE));

    public static final Item VACCINE = register("vaccine", p -> new ResourceItem(p, 0, nl.hospimc.world.Pandemic::vaccinate, 20,
            "cure the pandemic infection and become immune for 20 minutes"), new Item.Properties().stacksTo(8).rarity(Rarity.EPIC));

    // ── Key items: needed for promotions ──
    public static final Item TRAINING_POSITION = register("training_position", p -> new KeyItem(p, "Needed to become ASO or HAIO"),
            new Item.Properties().stacksTo(4).rarity(Rarity.RARE));
    public static final Item RIZIV_NUMBER = register("riziv_number", p -> new KeyItem(p, "Needed to become Specialist or Huisarts"),
            new Item.Properties().stacksTo(4).rarity(Rarity.EPIC));

    // ── Instruments (class weapons), in career order ──
    public static final Item EXAM_PENCIL = weapon("exam_pencil", Weapons.ExamPencil::new, ToolMaterial.WOOD, 1f, -2.0f, Rarity.COMMON);
    public static final Item REFLEX_HAMMER = weapon("reflex_hammer", Weapons.ReflexHammer::new, ToolMaterial.STONE, 3f, -2.8f, Rarity.COMMON);
    public static final Item STETHOSCOPE = weapon("stethoscope", Weapons.Stethoscope::new, ToolMaterial.IRON, 1.5f, -2.4f, Rarity.UNCOMMON);
    public static final Item SYRINGE = weapon("syringe", Weapons.Syringe::new, ToolMaterial.IRON, 1f, -1.8f, Rarity.UNCOMMON);
    public static final Item SUTURE_NEEDLE = weapon("suture_needle", Weapons.SutureNeedle::new, ToolMaterial.DIAMOND, 2f, -2.3f, Rarity.RARE);
    public static final Item BLOOD_PRESSURE_CUFF = weapon("blood_pressure_cuff", Weapons.BloodPressureCuff::new, ToolMaterial.DIAMOND, 2.5f, -2.5f, Rarity.RARE);
    public static final Item PAGER = weapon("pager", Weapons.Pager::new, ToolMaterial.DIAMOND, 2f, -2.4f, Rarity.RARE);
    public static final Item DEFIBRILLATOR = weapon("defibrillator", Weapons.Defibrillator::new, ToolMaterial.NETHERITE, 1f, -2.4f, Rarity.EPIC);
    public static final Item OXYGEN_TANK = weapon("oxygen_tank", Weapons.OxygenTank::new, ToolMaterial.NETHERITE, 3.5f, -2.9f, Rarity.EPIC);
    public static final Item SCALPEL = weapon("scalpel", Weapons.Scalpel::new, ToolMaterial.NETHERITE, 1f, -2.4f, Rarity.EPIC);
    public static final Item TONGUE_DEPRESSOR = weapon("tongue_depressor", Weapons.TongueDepressor::new, ToolMaterial.WOOD, 1.5f, -1.4f, Rarity.COMMON);
    public static final Item BONE_SAW = register("bone_saw", Weapons.BoneSaw::new, breakable(new Item.Properties().sword(ToolMaterial.NETHERITE, 7f, -3.1f), Rarity.EPIC)
            .component(DataComponents.WEAPON, new net.minecraft.world.item.component.Weapon(1, 5f)));
    public static final Item PRESCRIPTION_PAD = weapon("prescription_pad", Weapons.PrescriptionPad::new, ToolMaterial.IRON, 1.5f, -2.4f, Rarity.EPIC);
    public static final Item PRESCRIPTION_PEN = ultimate("prescription_pen", Weapons.PrescriptionPen::new, ToolMaterial.NETHERITE, 0f, -2.0f);
    public static final Item AMPUTATION_SAW = nl.hospimc.item.GearTier.set(register("amputation_saw", Weapons.AmputationSaw::new, new Item.Properties().sword(ToolMaterial.NETHERITE, 8f, -3.0f)
            .component(DataComponents.WEAPON, new net.minecraft.world.item.component.Weapon(1, 5f))
            .rarity(Rarity.EPIC).component(DataComponents.UNBREAKABLE, Unit.INSTANCE)), nl.hospimc.item.GearTier.LEGENDARY);
    public static final Item MRI_MAGNET = ultimate("mri_magnet", Weapons.MriMagnet::new, ToolMaterial.NETHERITE, 4f, -3.0f);
    /** Only used as the thrown prescription's look. */
    public static final Item PRESCRIPTION = hidden("prescription", p -> new nl.hospimc.item.KeyItem(p, "The note thrown by the Huisarts' Prescription Pad. It does nothing on its own."));
    // ── Final-class additions: Anesthesist, Internist and Radioloog ──
    public static final Item LARYNGOSCOPE = weapon("laryngoscope", Weapons.Laryngoscope::new, ToolMaterial.DIAMOND, 2.5f, -2.6f, Rarity.EPIC);
    public static final Item XRAY_GUN = weapon("xray_gun", Weapons.XrayGun::new, ToolMaterial.IRON, 1f, -2.4f, Rarity.EPIC);
    public static final Item PROPOFOL_PUMP = ultimate("propofol_pump", Weapons.PropofolPump::new, ToolMaterial.NETHERITE, 6f, -2.9f);
    public static final Item TRANSFUSION_BAG = ultimate("transfusion_bag", Weapons.TransfusionBag::new, ToolMaterial.NETHERITE, 2f, -2.4f);
    public static final Item DOCTORS_BAG = weapon("doctors_bag", Weapons.DoctorsBag::new, ToolMaterial.NETHERITE, 3.5f, -2.8f, Rarity.EPIC);
    // ── More tier-5 weapons: each final class has 1 Rare, 3 Epic and 1 Legendary ──
    public static final Item SKIN_STAPLER = weapon("skin_stapler", Weapons.SkinStapler::new, ToolMaterial.DIAMOND, 1f, -2.4f, Rarity.RARE);
    public static final Item CAUTERY_PEN = weapon("cautery_pen", Weapons.CauteryPen::new, ToolMaterial.NETHERITE, 1.5f, -2.4f, Rarity.EPIC);
    public static final Item GLUCOMETER = weapon("glucometer", Weapons.Glucometer::new, ToolMaterial.DIAMOND, 0.5f, -2.4f, Rarity.RARE);
    public static final Item ENDOSCOPE = weapon("endoscope", Weapons.Endoscope::new, ToolMaterial.NETHERITE, 1.5f, -2.6f, Rarity.EPIC);
    public static final Item AMBU_BAG = weapon("ambu_bag", Weapons.AmbuBag::new, ToolMaterial.DIAMOND, 2f, -2.8f, Rarity.RARE);
    public static final Item NITROUS_TANK = weapon("nitrous_tank", Weapons.NitrousTank::new, ToolMaterial.NETHERITE, 2.5f, -2.8f, Rarity.EPIC);
    public static final Item CONTRAST_INJECTOR = weapon("contrast_injector", Weapons.ContrastInjector::new, ToolMaterial.IRON, 0.5f, -2.4f, Rarity.RARE);
    public static final Item ULTRASOUND_PROBE = weapon("ultrasound_probe", Weapons.UltrasoundProbe::new, ToolMaterial.IRON, 1f, -2.4f, Rarity.EPIC);
    public static final Item PACS_MOUSE = weapon("pacs_mouse", Weapons.PacsMouse::new, ToolMaterial.IRON, 0f, -2.4f, Rarity.EPIC);
    public static final Item RECTAL_THERMOMETER = weapon("rectal_thermometer", Weapons.RectalThermometer::new, ToolMaterial.DIAMOND, 0f, -2.4f, Rarity.RARE);
    public static final Item COFFEE_THERMOS = weapon("coffee_thermos", Weapons.CoffeeThermos::new, ToolMaterial.NETHERITE, 2.5f, -2.8f, Rarity.EPIC);

    // ── Armor ──
    public static final ArmorMaterial COAT_MATERIAL = new ArmorMaterial(12,
            Map.of(ArmorType.HELMET, 2, ArmorType.CHESTPLATE, 6, ArmorType.LEGGINGS, 5, ArmorType.BOOTS, 2, ArmorType.BODY, 6),
            15, SoundEvents.ARMOR_EQUIP_LEATHER, 0f, 0f, TagKey.create(Registries.ITEM, HospiMC.id("repairs_coat")),
            ResourceKey.create(EquipmentAssets.ROOT_ID, HospiMC.id("white_coat")));
    public static final ArmorMaterial SURGICAL_MATERIAL = new ArmorMaterial(22,
            Map.of(ArmorType.HELMET, 2, ArmorType.CHESTPLATE, 6, ArmorType.LEGGINGS, 5, ArmorType.BOOTS, 2, ArmorType.BODY, 6),
            12, SoundEvents.ARMOR_EQUIP_LEATHER, 0.5f, 0f, TagKey.create(Registries.ITEM, HospiMC.id("repairs_surgical")),
            ResourceKey.create(EquipmentAssets.ROOT_ID, HospiMC.id("surgical")));

    public static final ArmorMaterial CASUAL_MATERIAL = material(5, 1, 3, 2, 1, 15, 0f, "repairs_casual", "casual");
    public static final ArmorMaterial PATIENT_MATERIAL = material(5, 1, 3, 2, 1, 15, 0f, "repairs_casual", "patient_gown");
    public static final ArmorMaterial SCRUBS_MATERIAL = material(15, 2, 5, 4, 1, 12, 0f, "repairs_scrubs", "scrubs");
    public static final ArmorMaterial REINFORCED_MATERIAL = material(25, 2, 7, 5, 2, 10, 1f, "repairs_fabric", "reinforced_coat");
    public static final ArmorMaterial SURGEON_MATERIAL = material(33, 3, 8, 6, 3, 10, 2f, "repairs_specialist", "surgeon");
    public static final ArmorMaterial CONSULTANT_MATERIAL = new ArmorMaterial(33, Map.of(ArmorType.HELMET, 3, ArmorType.CHESTPLATE, 8, ArmorType.LEGGINGS, 6, ArmorType.BOOTS, 3, ArmorType.BODY, 8),
            10, SoundEvents.ARMOR_EQUIP_LEATHER, 2f, 0.1f, TagKey.create(Registries.ITEM, HospiMC.id("repairs_specialist")),
            ResourceKey.create(EquipmentAssets.ROOT_ID, HospiMC.id("consultant")));
    public static final ArmorMaterial HUISARTS_MATERIAL = material(33, 3, 8, 6, 3, 10, 2f, "repairs_specialist", "huisarts");
    public static final ArmorMaterial ANESTHESIA_MATERIAL = material(33, 3, 8, 6, 3, 10, 2f, "repairs_specialist", "anesthesia");
    public static final ArmorMaterial RADIOLOGY_MATERIAL = material(33, 3, 8, 6, 3, 10, 2f, "repairs_specialist", "radiology");

    // Aspirant: hoodie, jeans and a student pass
    public static final Item HOODIE = armor("hoodie", CASUAL_MATERIAL, ArmorType.CHESTPLATE, Rarity.COMMON, ArmorPiece.Text.of("Aspirant wear"));
    public static final Item JEANS = armor("jeans", CASUAL_MATERIAL, ArmorType.LEGGINGS, Rarity.COMMON, ArmorPiece.Text.of("Aspirant wear"));
    public static final Item STUDENT_PASS = register("student_pass", p -> new ArmorPiece(p, ArmorPiece.Text.of("Your ticket to the lecture hall", "Carry it: Speed I")), new Item.Properties().stacksTo(1));
    // Student: scrubs (chainmail level)
    public static final Item SCRUB_CAP = armor("scrub_cap", SCRUBS_MATERIAL, ArmorType.HELMET, Rarity.COMMON, SCRUBS_BONUS());
    public static final Item SCRUB_TOP = armor("scrub_top", SCRUBS_MATERIAL, ArmorType.CHESTPLATE, Rarity.COMMON, SCRUBS_BONUS());
    public static final Item SCRUB_PANTS = armor("scrub_pants", SCRUBS_MATERIAL, ArmorType.LEGGINGS, Rarity.COMMON, SCRUBS_BONUS());
    public static final Item SCRUB_SHOES = armor("scrub_shoes", SCRUBS_MATERIAL, ArmorType.BOOTS, Rarity.COMMON, SCRUBS_BONUS());

    /** Wearable, and what you need to own to become Co-assistent. Found as loot or crafted. */
    public static final Item WHITE_COAT = armor("white_coat", COAT_MATERIAL, ArmorType.CHESTPLATE, Rarity.UNCOMMON,
            new ArmorPiece.Text(COAT_BONUS().bonus(), List.of("Own one to become Co-assistent")));
    public static final Item SURGICAL_CAP = armor("surgical_cap", SURGICAL_MATERIAL, ArmorType.HELMET, Rarity.UNCOMMON, SURGICAL_LINES());
    public static final Item SURGICAL_GOWN = armor("surgical_gown", SURGICAL_MATERIAL, ArmorType.CHESTPLATE, Rarity.UNCOMMON, SURGICAL_LINES());
    public static final Item SURGICAL_DRAPES = armor("surgical_drapes", SURGICAL_MATERIAL, ArmorType.LEGGINGS, Rarity.UNCOMMON, SURGICAL_LINES());
    public static final Item SURGICAL_CLOGS = armor("surgical_clogs", SURGICAL_MATERIAL, ArmorType.BOOTS, Rarity.UNCOMMON, SURGICAL_LINES());

    /** Worn by zombie patients; a joke item you can wear yourself (leather level). */
    public static final Item PATIENT_GOWN = armor("patient_gown", PATIENT_MATERIAL, ArmorType.CHESTPLATE, Rarity.COMMON,
            new ArmorPiece.Text(List.of(), List.of("Open at the back", "Taken off an escaped patient")));
    // Stagiair / Co-assistent: name badge + white coat + hospital clogs (iron level)
    public static final Item NAME_BADGE = armor("name_badge", COAT_MATERIAL, ArmorType.HELMET, Rarity.UNCOMMON, COAT_BONUS());
    public static final Item HOSPITAL_CLOGS = armor("hospital_clogs", COAT_MATERIAL, ArmorType.BOOTS, Rarity.UNCOMMON, COAT_BONUS());
    // ASO / HAIO / ANIOS: reinforced coat with DECT clip
    public static final Item REINFORCED_COAT = armor("reinforced_coat", REINFORCED_MATERIAL, ArmorType.CHESTPLATE, Rarity.RARE,
            ArmorPiece.Text.of("Between iron and diamond; made for residents", "DECT clip: your instruments recharge 25% faster"));

    // Specialist sets (diamond level, class-locked)
    public static final Item SURGEON_LOUPES = classArmor("surgeon_loupes", SURGEON_MATERIAL, ArmorType.HELMET, SURGEON_LINES());
    public static final Item SURGEON_GOWN = classArmor("surgeon_gown", SURGEON_MATERIAL, ArmorType.CHESTPLATE, SURGEON_LINES());
    public static final Item SURGEON_TROUSERS = classArmor("surgeon_trousers", SURGEON_MATERIAL, ArmorType.LEGGINGS, SURGEON_LINES());
    public static final Item SURGEON_SHOES = classArmor("surgeon_shoes", SURGEON_MATERIAL, ArmorType.BOOTS, SURGEON_LINES());
    public static final Item CONSULTANT_GLASSES = classArmor("consultant_glasses", CONSULTANT_MATERIAL, ArmorType.HELMET, CONSULTANT_LINES());
    public static final Item CONSULTANT_JACKET = classArmor("consultant_jacket", CONSULTANT_MATERIAL, ArmorType.CHESTPLATE, CONSULTANT_LINES());
    public static final Item CONSULTANT_TROUSERS = classArmor("consultant_trousers", CONSULTANT_MATERIAL, ArmorType.LEGGINGS, CONSULTANT_LINES());
    public static final Item CONSULTANT_SHOES = classArmor("consultant_shoes", CONSULTANT_MATERIAL, ArmorType.BOOTS, CONSULTANT_LINES());
    public static final Item HUISARTS_CAP = classArmor("huisarts_cap", HUISARTS_MATERIAL, ArmorType.HELMET, HUISARTS_LINES());
    public static final Item HUISARTS_CARDIGAN = classArmor("huisarts_cardigan", HUISARTS_MATERIAL, ArmorType.CHESTPLATE, HUISARTS_LINES());
    public static final Item HUISARTS_CORDUROYS = classArmor("huisarts_corduroys", HUISARTS_MATERIAL, ArmorType.LEGGINGS, HUISARTS_LINES());
    public static final Item HUISARTS_BOOTS = classArmor("huisarts_boots", HUISARTS_MATERIAL, ArmorType.BOOTS, HUISARTS_LINES());
    public static final Item ANESTHESIA_CAP = classArmor("anesthesia_cap", ANESTHESIA_MATERIAL, ArmorType.HELMET, ANESTHESIA_LINES());
    public static final Item ANESTHESIA_TOP = classArmor("anesthesia_top", ANESTHESIA_MATERIAL, ArmorType.CHESTPLATE, ANESTHESIA_LINES());
    public static final Item ANESTHESIA_TROUSERS = classArmor("anesthesia_trousers", ANESTHESIA_MATERIAL, ArmorType.LEGGINGS, ANESTHESIA_LINES());
    public static final Item ANESTHESIA_CROCS = classArmor("anesthesia_crocs", ANESTHESIA_MATERIAL, ArmorType.BOOTS, ANESTHESIA_LINES());
    public static final Item LEAD_GLASSES = classArmor("lead_glasses", RADIOLOGY_MATERIAL, ArmorType.HELMET, RADIOLOGY_LINES());
    public static final Item LEAD_APRON = classArmor("lead_apron", RADIOLOGY_MATERIAL, ArmorType.CHESTPLATE, RADIOLOGY_LINES());
    public static final Item LEAD_SKIRT = classArmor("lead_skirt", RADIOLOGY_MATERIAL, ArmorType.LEGGINGS, RADIOLOGY_LINES());
    public static final Item DARKROOM_SLIPPERS = classArmor("darkroom_slippers", RADIOLOGY_MATERIAL, ArmorType.BOOTS, RADIOLOGY_LINES());

    // ── Odd pieces: no set, no class lock. One small bonus each, so a full class set stays the better choice ──
    public static final List<Item> ODD_ARMOR = new java.util.ArrayList<>();
    public static final Item NEUSMASKER = oddArmor("neusmasker", material(15, 1, 3, 2, 1, 15, 0f, "repairs_bandage", "neusmasker"), ArmorType.HELMET, Rarity.COMMON,
            ArmorPiece.Text.of("Worn under the nose, as is tradition. Protects your chin."), null, 0, null);
    public static final Item FESTIVAL_WELLIES = oddArmor("festival_wellies", material(25, 2, 5, 4, 2, 12, 0f, "repairs_bandage", "festival_wellies"), ArmorType.BOOTS, Rarity.UNCOMMON,
            ArmorPiece.Text.of("Three days of first aid in a wet field. That is mostly mud.", "Walk faster through water"),
            net.minecraft.world.entity.ai.attributes.Attributes.WATER_MOVEMENT_EFFICIENCY, 0.33, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE);
    public static final Item STEUNKOUSEN = oddArmor("steunkousen", material(25, 2, 5, 4, 2, 12, 0f, "repairs_bandage", "steunkousen"), ArmorType.LEGGINGS, Rarity.UNCOMMON,
            ArmorPiece.Text.of("Took a nurse and twenty minutes to put on", "+5% movement speed (excellent venous return)"),
            net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED, 0.05, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
    public static final Item HALSKRAAG = oddArmor("halskraag", material(40, 2, 6, 5, 2, 10, 1f, "repairs_fabric", "halskraag"), ArmorType.HELMET, Rarity.RARE,
            ArmorPiece.Text.of("You can't look back, only forward. Very inspiring.", "30% less knockback"),
            net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE, 0.3, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE);
    public static final Item HEUPBESCHERMER = oddArmor("heupbeschermer", material(60, 3, 7, 6, 3, 10, 2f, "repairs_fabric", "heupbeschermer"), ArmorType.LEGGINGS, Rarity.EPIC,
            ArmorPiece.Text.of("Property of woonzorgcentrum Avondrust, room 12", "Half fall damage (the geriatrician insists)"),
            net.minecraft.world.entity.ai.attributes.Attributes.FALL_DAMAGE_MULTIPLIER, -0.5, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
    /** Its infection immunity lives in ArmorSets and Pandemic. */
    public static final Item COVID_SUIT = oddArmor("covid_suit", material(60, 3, 7, 6, 3, 10, 2f, "repairs_fabric", "covid_suit"), ArmorType.CHESTPLATE, Rarity.EPIC,
            ArmorPiece.Text.of("Left over from 2020. The basement still has 40,000 of them.", "Immune to infection"), null, 0, null);

    // ── Drinks ──
    public static final Item COFFEE = register("coffee", nl.hospimc.item.CoffeeItem::new, new Item.Properties().stacksTo(16)
            .food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(1).saturationModifier(0.1f).alwaysEdible().build(),
                    net.minecraft.world.item.component.Consumables.DEFAULT_DRINK)
            .usingConvertsTo(net.minecraft.world.item.Items.GLASS_BOTTLE));

    // ── Throwables ──
    /** Thrown like a shuriken by anyone; crafted 8 at a time. */
    // Crafting components (no XP value: they are made, not studied)
    public static final Item STERILE_STEEL = register("sterile_steel", p -> new nl.hospimc.item.KeyItem(p, "Component: scissors, surgical kits, circuit boards, rooms"), new Item.Properties());
    public static final Item SURGICAL_KIT = register("surgical_kit", p -> new nl.hospimc.item.KeyItem(p, "Component: surgeon set, Operating Room, Amputation Saw"), new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));
    public static final Item MEDICAL_FABRIC = register("medical_fabric", p -> new nl.hospimc.item.KeyItem(p, "Component: Reinforced Coat, medicine consultant set"), new Item.Properties());
    public static final Item CIRCUIT_BOARD = register("circuit_board", p -> new nl.hospimc.item.KeyItem(p, "Component: ICU, Radiology, Helipad, MRI Magnet"), new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));
    // Shields (vanilla blocking via the BLOCKS_ATTACKS component)
    private static final net.minecraft.tags.TagKey<net.minecraft.world.damagesource.DamageType> MELEE =
            net.minecraft.tags.TagKey.create(Registries.DAMAGE_TYPE, HospiMC.id("melee"));
    public static final Item CLIPBOARD = register("clipboard", p -> new nl.hospimc.item.ShieldItem(p,
            "Patient notes, now load-bearing.", "blocks melee fully and projectiles by half"), new Item.Properties().durability(nl.hospimc.item.GearTier.COMMON.shieldDurability)
            .repairable(net.minecraft.tags.ItemTags.WOODEN_TOOL_MATERIALS)
            .delayedComponent(DataComponents.BLOCKS_ATTACKS, look -> new net.minecraft.world.item.component.BlocksAttacks(0.25f, 1.5f,
                    java.util.List.of(
                            new net.minecraft.world.item.component.BlocksAttacks.DamageReduction(90f, java.util.Optional.of(look.getOrThrow(MELEE)), 0f, 1f),
                            new net.minecraft.world.item.component.BlocksAttacks.DamageReduction(90f, java.util.Optional.of(look.getOrThrow(net.minecraft.tags.DamageTypeTags.IS_PROJECTILE)), 0f, 0.5f)),
                    new net.minecraft.world.item.component.BlocksAttacks.ItemDamageFunction(3f, 1f, 1f),
                    java.util.Optional.of(look.getOrThrow(net.minecraft.tags.DamageTypeTags.BYPASSES_SHIELD)),
                    java.util.Optional.of(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(net.minecraft.sounds.SoundEvents.BOOK_PUT)), java.util.Optional.of(net.minecraft.sounds.SoundEvents.SHIELD_BREAK))));
    public static final Item LEAD_SHIELD = register("lead_shield", p -> new nl.hospimc.item.ShieldItem(p,
            "Radiology swears it's only 2 mSv.", "blocks everything in front, projectiles from almost any side"), new Item.Properties().durability(nl.hospimc.item.GearTier.UNCOMMON.shieldDurability).rarity(Rarity.UNCOMMON).repairable(repairs("repairs_instruments"))
            .delayedComponent(DataComponents.BLOCKS_ATTACKS, look -> new net.minecraft.world.item.component.BlocksAttacks(0.2f, 0.5f,
                    java.util.List.of(
                            new net.minecraft.world.item.component.BlocksAttacks.DamageReduction(90f, java.util.Optional.empty(), 0f, 1f),
                            new net.minecraft.world.item.component.BlocksAttacks.DamageReduction(170f, java.util.Optional.of(look.getOrThrow(net.minecraft.tags.DamageTypeTags.IS_PROJECTILE)), 0f, 1f)),
                    new net.minecraft.world.item.component.BlocksAttacks.ItemDamageFunction(3f, 1f, 1f),
                    java.util.Optional.of(look.getOrThrow(net.minecraft.tags.DamageTypeTags.BYPASSES_SHIELD)),
                    java.util.Optional.of(net.minecraft.sounds.SoundEvents.SHIELD_BLOCK), java.util.Optional.of(net.minecraft.sounds.SoundEvents.SHIELD_BREAK))));
    // ── New shields, one per gear tier above Uncommon ──
    public static final Item BEDPAN = register("bedpan", p -> new nl.hospimc.item.ShieldItem(p,
            "Clean. Probably.", "blocks everything in front, raises almost instantly (CLANG)"),
            new Item.Properties().durability(nl.hospimc.item.GearTier.RARE.shieldDurability).rarity(Rarity.RARE).repairable(net.minecraft.tags.ItemTags.IRON_TOOL_MATERIALS)
            .delayedComponent(DataComponents.BLOCKS_ATTACKS, look -> shield(look, 0.05f, 1f, 100f, 100f,
                    BuiltInRegistries.SOUND_EVENT.wrapAsHolder(net.minecraft.sounds.SoundEvents.ANVIL_LAND))));
    public static final Item SPOED_DOOR = register("spoed_door", p -> new nl.hospimc.item.ShieldItem(p,
            "Ripped off the emergency department. Still says DO NOT ENTER.", "blocks everything from the front and sides; axes only stun it half as long"),
            new Item.Properties().durability(nl.hospimc.item.GearTier.EPIC.shieldDurability).rarity(Rarity.EPIC).repairable(net.minecraft.tags.ItemTags.IRON_TOOL_MATERIALS)
            .delayedComponent(DataComponents.BLOCKS_ATTACKS, look -> shield(look, 0.25f, 0.5f, 180f, 180f,
                    BuiltInRegistries.SOUND_EVENT.wrapAsHolder(net.minecraft.sounds.SoundEvents.IRON_DOOR_CLOSE))));
    public static final Item FULL_COVERAGE = nl.hospimc.item.GearTier.set(register("full_coverage", p -> new nl.hospimc.item.ShieldItem(p,
            "Hospitalisation insurance, full coverage. Paid in klevertjes. Read the small print.", "blocks everything from every side, never breaks, axes can't stun it"),
            new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).component(DataComponents.UNBREAKABLE, Unit.INSTANCE)
            .delayedComponent(DataComponents.BLOCKS_ATTACKS, look -> shield(look, 0.1f, 0f, 360f, 360f,
                    net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN))),
            nl.hospimc.item.GearTier.LEGENDARY);

    public static final Item SURGICAL_SCISSORS = register("surgical_scissors", nl.hospimc.item.ScissorsItem::new, new Item.Properties().stacksTo(16).rarity(Rarity.RARE));
    public static final Item HOSPITAL_BADGE = register("hospital_badge", nl.hospimc.item.BadgeItem::new, new Item.Properties().stacksTo(64));
    public static final Item DE_BORON = register("de_boron", nl.hospimc.item.DeBoronItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).component(DataComponents.UNBREAKABLE, Unit.INSTANCE));
    /** Medication: replaces vanilla potions (see nl.hospimc.world.PotionBan). */
    public static final List<Item> MEDICATION = nl.hospimc.item.Medication.registerAll(ModItems::register);
    /** Currency drop: zombies drop these, the billing counter turns them into euros. */
    public static final Item KLEVERTJE = register("klevertje", nl.hospimc.item.KlevertjeItem::new, new Item.Properties().stacksTo(64));

    /** Call loot: unpaid invoices (euros once you're home) and case reports (XP at the Study Desk). */
    public static final Item ERELOONNOTA = register("ereloonnota", nl.hospimc.item.EreloonnotaItem::new, new Item.Properties().stacksTo(64).rarity(Rarity.UNCOMMON));
    public static final Item CASUSVERSLAG = register("casusverslag", p -> new ResourceItem(p, 40), new Item.Properties().stacksTo(16).rarity(Rarity.RARE));
    /** Teleport home: a 10 s wait for the ambulance, blocked on calls, 10 min cooldown. */
    public static final Item AMBULANCE_PRESCRIPTION = register("ambulance_prescription", nl.hospimc.item.AmbulancePrescriptionItem::new, new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));

    // ── Trinkets: two trinket slots next to your character. Common to Legendary, mostly from calls ──
    public static final Item KLIKPEN = trinket("klikpen", Rarity.COMMON, null, List.of(
            bonus(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED, 0.10, true, "+10% attack speed")),
            nl.hospimc.item.TrinketItem.Perk.NONE, null, "Click. Click. Click. The whole ward knows you're nervous.");
    public static final Item PENLAMPJE = trinket("penlampje", Rarity.COMMON, null, List.of(),
            nl.hospimc.item.TrinketItem.Perk.NIGHT_VISION, "Night vision", "Pupils equal, round, reactive to light. Yours too, now.");
    public static final Item FARMALOBBY_LANYARD = trinket("farmalobby_lanyard", Rarity.UNCOMMON, null, List.of(
            bonus(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED, 0.10, true, "+10% speed")),
            nl.hospimc.item.TrinketItem.Perk.NONE, null, "Free with every lunch symposium. The sandwiches were worth it.");
    public static final Item BADEENDJE = trinket("badeendje", Rarity.UNCOMMON, null, List.of(
            bonus(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH, 2, false, "+1 ♥ max health")),
            nl.hospimc.item.TrinketItem.Perk.NONE, null, "The emergency department's rubber duck. Explain your diagnosis to it first.");
    public static final Item KOFFIEKAART = trinket("koffiekaart", Rarity.RARE, null, List.of(
            bonus(net.minecraft.world.entity.ai.attributes.Attributes.BLOCK_BREAK_SPEED, 0.25, true, "+25% mining speed"),
            bonus(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED, 0.05, true, "+5% speed")),
            nl.hospimc.item.TrinketItem.Perk.NONE, null, "10-beurtenkaart from the cafetaria. Nine stamps. The machine is broken.");
    public static final Item POCKET_HARRISON = trinket("pocket_harrison", Rarity.RARE, null, List.of(
            bonus(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR, 2, false, "+2 armor"),
            bonus(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS, 1, false, "+1 armor toughness")),
            nl.hospimc.item.TrinketItem.Perk.NONE, null, "The pocket edition. Still doesn't fit in any pocket.");
    public static final Item GELUKSPIEPER = trinket("gelukspieper", Rarity.EPIC, null, List.of(
            bonus(net.minecraft.world.entity.ai.attributes.Attributes.LUCK, 1, false, "+1 luck")),
            nl.hospimc.item.TrinketItem.Perk.CALL_LOOT, "+25% loot chance from patients on calls", "It has never once gone off during a quiet night shift.");
    public static final Item REANIMATIE_ANNIE = trinket("reanimatie_annie", Rarity.EPIC, null, List.of(),
            nl.hospimc.item.TrinketItem.Perk.CHEAT_DEATH, "Cheat death: survive a killing blow with 3 ♥ (once per 5 minutes)", "Keychain of the CPR doll. 30 compressions, 2 breaths, 0 complaints.");
    public static final Item DECAANSRING = trinket("decaansring", Rarity.EPIC, nl.hospimc.item.GearTier.LEGENDARY, List.of(
            bonus(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE, 3, false, "+3 attack damage"),
            bonus(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH, 4, false, "+2 ♥ max health"),
            bonus(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED, 0.10, true, "+10% speed"),
            bonus(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR, 2, false, "+2 armor")),
            nl.hospimc.item.TrinketItem.Perk.NONE, null, "The Dean's signet ring. Only drops from Code Zwart calls. Nobody asks how you got it.");

    // ── Backpacks: worn in the backpack slot, opened with B. Drop (full) when you die ──
    public static final Item EASTPAK = register("eastpak", p -> new nl.hospimc.item.BackpackItem(p, 1,
            "Every first-year's Eastpak. Signed by the whole class, smells like the anatomy lab."), new Item.Properties().stacksTo(1));
    public static final Item ORGAANKOELBOX = register("orgaankoelbox", p -> new nl.hospimc.item.BackpackItem(p, 2,
            "Organ transport cooler. Currently holds two sandwiches and a kidney (not yours)."), new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
    public static final Item MUG_RUGZAK = register("mug_rugzak", p -> new nl.hospimc.item.BackpackItem(p, 3,
            "The MUG team's backpack: everything for a resuscitation in a ditch, plus snacks."), new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));

    // ── Blocks ──
    public static final Item RECEPTION_DESK = blockItem(ModBlocks.RECEPTION_DESK, Rarity.RARE);
    public static final Item SUPPLY_CRATE = blockItem(ModBlocks.SUPPLY_CRATE, Rarity.UNCOMMON);
    public static final Item STUDY_DESK = blockItem(ModBlocks.STUDY_DESK, Rarity.UNCOMMON);
    public static final Item SPOEDBORD = blockItem(ModBlocks.SPOEDBORD, Rarity.UNCOMMON);
    public static final Item AUTOPSY_TABLE = blockItem(ModBlocks.AUTOPSY_TABLE, Rarity.RARE);
    public static final Item PAAZ_COUCH = blockItem(ModBlocks.PAAZ_COUCH, Rarity.UNCOMMON);
    public static final Item IV_POLE = blockItem(ModBlocks.IV_POLE, Rarity.UNCOMMON);
    public static final Item ARCHIEFKAST = register("archiefkast", p -> new nl.hospimc.item.ArchiveItem(ModBlocks.ARCHIEFKAST, p),
            new Item.Properties().useBlockDescriptionPrefix().rarity(Rarity.RARE).stacksTo(1));
    public static final Item MEDICINE_CABINET = blockItem(ModBlocks.MEDICINE_CABINET, Rarity.UNCOMMON);
    public static final Item WAITING_BENCH = blockItem(ModBlocks.RECEPTION_BENCH, Rarity.UNCOMMON);
    public static final Item COFFEE_MACHINE = blockItem(ModBlocks.COFFEE_MACHINE, Rarity.UNCOMMON);
    public static final Item LAB_BENCH = blockItem(ModBlocks.LAB_BENCH, Rarity.RARE);
    public static final Item ICU_MONITOR = blockItem(ModBlocks.ICU_MONITOR, Rarity.RARE);
    public static final Item OPERATING_TABLE = blockItem(ModBlocks.OPERATING_TABLE, Rarity.EPIC);
    public static final Item TRAUMA_BAY = blockItem(ModBlocks.TRAUMA_BAY, Rarity.RARE);
    public static final Item BILLING_COUNTER = blockItem(ModBlocks.BILLING_COUNTER, Rarity.RARE);
    public static final Item MRI_SCANNER = blockItem(ModBlocks.MRI_SCANNER, Rarity.RARE);
    public static final Item LECTURE_PODIUM = blockItem(ModBlocks.LECTURE_PODIUM, Rarity.EPIC);
    public static final Item HELIPAD_BEACON = blockItem(ModBlocks.HELIPAD_BEACON, Rarity.EPIC);

    public static final CreativeModeTab TAB = Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, HospiMC.id("main"),
            FabricCreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.hospimc"))
                    .icon(() -> new ItemStack(STETHOSCOPE))
                    .displayItems((params, out) -> ALL.stream().filter(i -> !isGear(i))
                            .sorted(java.util.Comparator.comparingInt(ModItems::mainOrder).thenComparing(nl.hospimc.item.GearTier::of)).forEach(out::accept))
                    .build());

    /**
     * "Gear" tab: every instrument (weapon), shield and wearable, so the main tab keeps the loot, blocks and key items.
     * Fabric puts mod tabs in alphabetical order of their id, so this id has to sort after "main".
     */
    public static final CreativeModeTab GEAR_TAB = Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, HospiMC.id("main_gear"),
            FabricCreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.hospimc.gear"))
                    .icon(() -> new ItemStack(SCALPEL))
                    .displayItems((params, out) -> ALL.stream().filter(ModItems::isGear)
                            .sorted(java.util.Comparator.comparing(ModItems::gearType).thenComparing(nl.hospimc.item.GearTier::of)).forEach(out::accept))
                    .build());

    /** Sections of the gear tab, in display order. Within a section items go from Common to Legendary. */
    public enum GearType { ARMOR, WEAPON, SHIELD, THROWABLE, TRINKET, BACKPACK }

    public static GearType gearType(Item item) {
        if (item instanceof nl.hospimc.item.TrinketItem) return GearType.TRINKET;
        if (item instanceof nl.hospimc.item.BackpackItem) return GearType.BACKPACK;
        if (item instanceof nl.hospimc.item.DeBoronItem || item instanceof nl.hospimc.item.BadgeItem
                || item instanceof nl.hospimc.item.ScissorsItem) return GearType.THROWABLE;
        if (item.components().has(DataComponents.BLOCKS_ATTACKS)) return GearType.SHIELD;
        if (item instanceof nl.hospimc.item.MedicalWeapon || item.components().has(DataComponents.WEAPON)) return GearType.WEAPON;
        return GearType.ARMOR;
    }

    /** Sections of the main tab: hospital blocks, key items and components, study items, medication, money and the rest. */
    private static int mainOrder(Item item) {
        if (item instanceof BlockItem) return 0;
        if (item instanceof KeyItem) return 1;
        if (item instanceof ResourceItem) return 2;
        if (MEDICATION.contains(item)) return 3;
        return 4;
    }

    /** Weapons (sword stats), throwables, shields (block attacks) and anything you can wear. Read lazily, after components are bound. */
    public static boolean isGear(Item item) {
        var c = item.components();
        return c.has(DataComponents.WEAPON) || c.has(DataComponents.BLOCKS_ATTACKS) || c.has(DataComponents.EQUIPPABLE)
                || item instanceof ArmorPiece || item instanceof nl.hospimc.item.DeBoronItem
                || item instanceof nl.hospimc.item.BadgeItem || item instanceof nl.hospimc.item.ScissorsItem
                || item instanceof nl.hospimc.item.TrinketItem || item instanceof nl.hospimc.item.BackpackItem;
    }

    /** Cosmetic outfits worn by the exam bosses (not in the creative tab, never dropped). Index: tier - 1; pieces head, chest, legs, feet. */
    public static final Item[][] EXAMINER_OUTFITS = examinerOutfits();

    private static Item[][] examinerOutfits() {
        String[] ids = {"proctor", "anatomy", "clinical", "head", "riziv"};
        ArmorType[] types = {ArmorType.HELMET, ArmorType.CHESTPLATE, ArmorType.LEGGINGS, ArmorType.BOOTS};
        String[] slots = {"head", "chest", "legs", "feet"};
        Item[][] out = new Item[ids.length][4];
        for (int i = 0; i < ids.length; i++) {
            ArmorMaterial m = material(100, 0, 0, 0, 0, 1, 0f, "repairs_casual", "examiner_" + ids[i]);
            for (int j = 0; j < 4; j++) {
                ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, HospiMC.id("examiner_" + ids[i] + "_" + slots[j]));
                out[i][j] = Registry.register(BuiltInRegistries.ITEM, key, new Item(new Item.Properties().humanoidArmor(m, types[j]).setId(key)));
            }
        }
        return out;
    }

    /** Registers an internal item that is not shown in the creative tab (still has a name and texture). */
    private static Item hidden(String name, Function<Item.Properties, Item> factory) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, HospiMC.id(name));
        return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(new Item.Properties().setId(key)));
    }

    private ModItems() {}

    private static void adrenaline(ServerPlayer sp) {
        sp.addEffect(new MobEffectInstance(MobEffects.SPEED, 200, 1));
        sp.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 200, 0));
    }

    private static Item trinket(String name, Rarity rarity, nl.hospimc.item.GearTier override, List<nl.hospimc.item.TrinketItem.Bonus> bonuses,
                                nl.hospimc.item.TrinketItem.Perk perk, String perkText, String flavour) {
        Item item = register(name, p -> new nl.hospimc.item.TrinketItem(p, bonuses, perk, perkText, flavour), new Item.Properties().stacksTo(1).rarity(rarity));
        if (override != null) nl.hospimc.item.GearTier.set(item, override);
        TRINKETS.add((nl.hospimc.item.TrinketItem) item);
        return item;
    }

    private static nl.hospimc.item.TrinketItem.Bonus bonus(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute, double amount, boolean percent, String text) {
        return new nl.hospimc.item.TrinketItem.Bonus(attribute, amount, percent
                ? net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_BASE
                : net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE, text);
    }

    private static Item register(String name, Function<Item.Properties, Item> factory, Item.Properties props) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, HospiMC.id(name));
        Item item = Registry.register(BuiltInRegistries.ITEM, key, factory.apply(props.setId(key)));
        ALL.add(item);
        return item;
    }

    // Every class set reads the same: three gold lines (which set, stats, special) and one gray line (who may wear it).
    private static ArmorPiece.Text SCRUBS_BONUS() { return ArmorPiece.Text.of("Student wear", "Full Scrubs set:", "XP items fly to you"); }
    private static ArmorPiece.Text SURGICAL_LINES() { return ArmorPiece.Text.of("Anyone can wear this. Please don't operate."); }
    private static ArmorPiece.Text COAT_BONUS() { return ArmorPiece.Text.of("Stagiair and Co-assistent wear", "Full White Coat set (badge, coat, clogs):", "+10% XP when studying"); }
    private static ArmorPiece.Text SURGEON_LINES() { return classSet("Surgeon set (damage)", "+6 hearts, Strength I, Haste II", "Every melee hit makes the target bleed", "Chirurg"); }
    private static ArmorPiece.Text CONSULTANT_LINES() { return classSet("Medicine consultant set (tank)", "+3 hearts, Resistance I, hard to knock back", "Immune to poison, bleeding and infection", "Internist"); }
    private static ArmorPiece.Text HUISARTS_LINES() { return classSet("Huisarts set (thief)", "+8 hearts, Resistance I, Speed II, Jump Boost", "No fall damage, +3 damage from behind", "Huisarts"); }
    private static ArmorPiece.Text ANESTHESIA_LINES() { return classSet("Anesthesia set (bruiser)", "+2 hearts, Resistance I", "Immune to slowness and weakness", "Anesthesist"); }
    private static ArmorPiece.Text RADIOLOGY_LINES() { return classSet("Lead apron set (ranged)", "+6 hearts, Resistance I, Night Vision, Speed I", "X-ray beams +3 damage", "Radioloog"); }

    private static ArmorPiece.Text classSet(String set, String stats, String special, String wearer) {
        return ArmorPiece.Text.of("Only the " + wearer + " can wear this", "Full " + set + ":", stats, special);
    }

    /** Shield stats: block delay (s), axe-stun scale, blocking angle for any damage and for projectiles (degrees). */
    private static net.minecraft.world.item.component.BlocksAttacks shield(net.minecraft.core.HolderLookup.Provider look,
            float delay, float disableScale, float angle, float projectileAngle, net.minecraft.core.Holder<net.minecraft.sounds.SoundEvent> sound) {
        return new net.minecraft.world.item.component.BlocksAttacks(delay, disableScale,
                java.util.List.of(
                        new net.minecraft.world.item.component.BlocksAttacks.DamageReduction(angle, java.util.Optional.empty(), 0f, 1f),
                        new net.minecraft.world.item.component.BlocksAttacks.DamageReduction(projectileAngle,
                                java.util.Optional.of(look.getOrThrow(net.minecraft.tags.DamageTypeTags.IS_PROJECTILE)), 0f, 1f)),
                new net.minecraft.world.item.component.BlocksAttacks.ItemDamageFunction(3f, 1f, 1f),
                java.util.Optional.of(look.getOrThrow(net.minecraft.tags.DamageTypeTags.BYPASSES_SHIELD)),
                java.util.Optional.of(sound), java.util.Optional.of(net.minecraft.sounds.SoundEvents.SHIELD_BREAK));
    }

    private static ArmorMaterial material(int dur, int h, int c, int l, int b, int ench, float tough, String tag, String asset) {
        return new ArmorMaterial(dur, Map.of(ArmorType.HELMET, h, ArmorType.CHESTPLATE, c, ArmorType.LEGGINGS, l, ArmorType.BOOTS, b, ArmorType.BODY, c),
                ench, SoundEvents.ARMOR_EQUIP_LEATHER, tough, 0f, TagKey.create(Registries.ITEM, HospiMC.id(tag)),
                ResourceKey.create(EquipmentAssets.ROOT_ID, HospiMC.id(asset)));
    }

    private static Item armor(String name, ArmorMaterial mat, ArmorType type, Rarity rarity, ArmorPiece.Text text) {
        return register(name, p -> new ArmorPiece(p, text), armorProps(mat, type, rarity));
    }

    /** Durability comes from the tier, not from the material. */
    private static Item.Properties armorProps(ArmorMaterial mat, ArmorType type, Rarity rarity) {
        return new Item.Properties().humanoidArmor(mat, type).rarity(rarity)
                .durability(type.getDurability(nl.hospimc.item.GearTier.of(rarity).armorDurability));
    }

    /** A piece of a specialist or huisarts set: Legendary, never breaks. */
    private static Item classArmor(String name, ArmorMaterial mat, ArmorType type, ArmorPiece.Text text) {
        return nl.hospimc.item.GearTier.set(register(name, p -> new ArmorPiece(p, text), new Item.Properties().humanoidArmor(mat, type)
                .rarity(Rarity.EPIC).component(DataComponents.UNBREAKABLE, Unit.INSTANCE)), nl.hospimc.item.GearTier.LEGENDARY);
    }

    /** Armor that belongs to no set and no class. The bonus is an attribute on the item (null for none). */
    private static Item oddArmor(String name, ArmorMaterial mat, ArmorType type, Rarity rarity, ArmorPiece.Text text,
                                 net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute, double amount,
                                 net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation op) {
        Item.Properties props = armorProps(mat, type, rarity);
        if (attribute != null) props.attributes(mat.createAttributes(type).withModifierAdded(attribute,
                new net.minecraft.world.entity.ai.attributes.AttributeModifier(HospiMC.id(name), amount, op),
                net.minecraft.world.entity.EquipmentSlotGroup.bySlot(type.getSlot())));
        Item item = register(name, p -> new ArmorPiece(p, text), props);
        ODD_ARMOR.add(item);
        return item;
    }

    private static Item weapon(String name, Function<Item.Properties, Item> factory, ToolMaterial mat, float dmg, float speed, Rarity rarity) {
        return register(name, factory, breakable(new Item.Properties().sword(mat, dmg, speed), rarity));
    }

    /** Durability by tier. Common and Uncommon instruments are repaired with iron, Rare and Epic ones with Sterile Steel. */
    private static Item.Properties breakable(Item.Properties sword, Rarity rarity) {
        boolean basic = rarity == Rarity.COMMON || rarity == Rarity.UNCOMMON;
        return sword.rarity(rarity).durability(nl.hospimc.item.GearTier.of(rarity).weaponDurability)
                .repairable(repairs(basic ? "repairs_basic_instruments" : "repairs_instruments"));
    }

    /** A Legendary class weapon: never breaks. */
    private static Item ultimate(String name, Function<Item.Properties, Item> factory, ToolMaterial mat, float dmg, float speed) {
        return nl.hospimc.item.GearTier.set(register(name, factory, new Item.Properties().sword(mat, dmg, speed).rarity(Rarity.EPIC)
                .component(DataComponents.UNBREAKABLE, Unit.INSTANCE)), nl.hospimc.item.GearTier.LEGENDARY);
    }

    private static TagKey<Item> repairs(String tag) { return TagKey.create(Registries.ITEM, HospiMC.id(tag)); }

    private static Item blockItem(Block block, Rarity rarity) {
        return register(BuiltInRegistries.BLOCK.getKey(block).getPath(), p -> new BlockItem(block, p),
                new Item.Properties().useBlockDescriptionPrefix().rarity(rarity));
    }

    public static void init() {}
}
