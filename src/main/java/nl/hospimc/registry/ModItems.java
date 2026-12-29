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
import nl.hospimc.item.GearText;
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
            sp -> sp.heal(4f), 40, "dress your wound (+2 ♥)"), new Item.Properties());
    public static final Item PILL_STRIP = register("pill_strip", p -> new ResourceItem(p, 3,
            sp -> sp.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 120, 0)), 100, "regeneration"), new Item.Properties());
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
    public static final Item EXAM_PENCIL = weapon("exam_pencil", Weapons.ExamPencil::new, ToolMaterial.WOOD, 4f, -2.0f, Rarity.COMMON);
    public static final Item REFLEX_HAMMER = weapon("reflex_hammer", Weapons.ReflexHammer::new, ToolMaterial.STONE, 7.5f, -2.8f, Rarity.COMMON);
    public static final Item STETHOSCOPE = weapon("stethoscope", Weapons.Stethoscope::new, ToolMaterial.IRON, 6.5f, -2.4f, Rarity.UNCOMMON);
    public static final Item SYRINGE = weapon("syringe", Weapons.Syringe::new, ToolMaterial.IRON, 7f, -2.4f, Rarity.UNCOMMON);
    public static final Item SUTURE_NEEDLE = weapon("suture_needle", Weapons.SutureNeedle::new, ToolMaterial.DIAMOND, 7f, -2.3f, Rarity.RARE);
    public static final Item BLOOD_PRESSURE_CUFF = weapon("blood_pressure_cuff", Weapons.BloodPressureCuff::new, ToolMaterial.DIAMOND, 7.5f, -2.5f, Rarity.RARE);
    public static final Item PAGER = weapon("pager", Weapons.Pager::new, ToolMaterial.DIAMOND, 7.5f, -2.4f, Rarity.RARE);
    // Shared by ASO, HAIO and ANIOS: speed and reach of a vanilla sword, spear and axe
    public static final Item OVERDRACHTSLIJST = weapon("overdrachtslijst", Weapons.Overdrachtslijst::new, ToolMaterial.NETHERITE, 7f, -2.4f, Rarity.EPIC);
    public static final Item WONDHAAK = register("wondhaak", Weapons.Wondhaak::new, breakable(new Item.Properties()
            .spear(ToolMaterial.DIAMOND, 1.05f, 1.4f, 0.5f, 3f, 10f, 6.5f, 5.1f, 10f, 4.6f).attributes(jab(14, 1.05f)), Rarity.EPIC));
    public static final Item FIETSPOMP = register("fietspomp", Weapons.Fietspomp::new, breakable(new Item.Properties().sword(ToolMaterial.NETHERITE, 11f, -3.0f), Rarity.EPIC)
            .component(DataComponents.WEAPON, new net.minecraft.world.item.component.Weapon(1, 5f)));
    public static final Item DEFIBRILLATOR = weapon("defibrillator", Weapons.Defibrillator::new, ToolMaterial.NETHERITE, 9f, -2.4f, Rarity.EPIC);
    public static final Item OXYGEN_TANK = weapon("oxygen_tank", Weapons.OxygenTank::new, ToolMaterial.NETHERITE, 15f, -2.9f, Rarity.EPIC);
    public static final Item SCALPEL = weapon("scalpel", Weapons.Scalpel::new, ToolMaterial.NETHERITE, 9f, -2.4f, Rarity.EPIC);
    public static final Item TONGUE_DEPRESSOR = weapon("tongue_depressor", Weapons.TongueDepressor::new, ToolMaterial.WOOD, 5f, -2.0f, Rarity.COMMON);
    public static final Item BONE_SAW = register("bone_saw", Weapons.BoneSaw::new, breakable(new Item.Properties().sword(ToolMaterial.NETHERITE, 15f, -3.1f), Rarity.EPIC)
            .component(DataComponents.WEAPON, new net.minecraft.world.item.component.Weapon(1, 5f)));
    public static final Item PRESCRIPTION_PAD = weapon("prescription_pad", Weapons.PrescriptionPad::new, ToolMaterial.IRON, 8f, -2.4f, Rarity.EPIC);
    public static final Item PRESCRIPTION_PEN = ultimate("prescription_pen", Weapons.PrescriptionPen::new, ToolMaterial.NETHERITE, 8f, -2.4f);
    public static final Item AMPUTATION_SAW = nl.hospimc.item.GearTier.set(register("amputation_saw", Weapons.AmputationSaw::new, new Item.Properties().sword(ToolMaterial.NETHERITE, 17f, -3.0f)
            .component(DataComponents.WEAPON, new net.minecraft.world.item.component.Weapon(1, 5f))
            .rarity(Rarity.EPIC).component(DataComponents.UNBREAKABLE, Unit.INSTANCE)), nl.hospimc.item.GearTier.LEGENDARY);
    public static final Item MRI_MAGNET = ultimate("mri_magnet", Weapons.MriMagnet::new, ToolMaterial.NETHERITE, 10f, -3.0f);
    /** Only used as the thrown prescription's look. */
    public static final Item PRESCRIPTION = hidden("prescription", p -> new nl.hospimc.item.KeyItem(p, "The note thrown by the Huisarts' Prescription Pad. It does nothing on its own."));
    // ── Final-class additions: Anesthesist, Internist and Radioloog ──
    public static final Item LARYNGOSCOPE = weapon("laryngoscope", Weapons.Laryngoscope::new, ToolMaterial.DIAMOND, 12.5f, -2.6f, Rarity.EPIC);
    public static final Item XRAY_GUN = weapon("xray_gun", Weapons.XrayGun::new, ToolMaterial.IRON, 6.5f, -2.4f, Rarity.EPIC);
    public static final Item PROPOFOL_PUMP = ultimate("propofol_pump", Weapons.PropofolPump::new, ToolMaterial.NETHERITE, 15f, -2.9f);
    public static final Item TRANSFUSION_BAG = ultimate("transfusion_bag", Weapons.TransfusionBag::new, ToolMaterial.NETHERITE, 11f, -2.4f);
    public static final Item DOCTORS_BAG = weapon("doctors_bag", Weapons.DoctorsBag::new, ToolMaterial.NETHERITE, 11f, -2.8f, Rarity.EPIC);
    // ── More tier-5 weapons: each final class has 1 Rare, 3 Epic and 1 Legendary ──
    public static final Item SKIN_STAPLER = weapon("skin_stapler", Weapons.SkinStapler::new, ToolMaterial.DIAMOND, 7f, -2.4f, Rarity.RARE);
    public static final Item CAUTERY_PEN = weapon("cautery_pen", Weapons.CauteryPen::new, ToolMaterial.NETHERITE, 9.5f, -2.4f, Rarity.EPIC);
    public static final Item GLUCOMETER = weapon("glucometer", Weapons.Glucometer::new, ToolMaterial.DIAMOND, 7f, -2.4f, Rarity.RARE);
    public static final Item ENDOSCOPE = weapon("endoscope", Weapons.Endoscope::new, ToolMaterial.NETHERITE, 11f, -2.6f, Rarity.EPIC);
    public static final Item DIALYSIS_FILTER = weapon("dialysis_filter", Weapons.DialysisFilter::new, ToolMaterial.NETHERITE, 9.5f, -2.4f, Rarity.EPIC);
    public static final Item AMBU_BAG = weapon("ambu_bag", Weapons.AmbuBag::new, ToolMaterial.DIAMOND, 11f, -2.8f, Rarity.RARE);
    public static final Item NITROUS_TANK = weapon("nitrous_tank", Weapons.NitrousTank::new, ToolMaterial.NETHERITE, 14f, -2.8f, Rarity.EPIC);
    public static final Item CONTRAST_INJECTOR = weapon("contrast_injector", Weapons.ContrastInjector::new, ToolMaterial.IRON, 6.5f, -2.4f, Rarity.RARE);
    public static final Item ULTRASOUND_PROBE = weapon("ultrasound_probe", Weapons.UltrasoundProbe::new, ToolMaterial.IRON, 6.5f, -2.4f, Rarity.EPIC);
    public static final Item PACS_MOUSE = weapon("pacs_mouse", Weapons.PacsMouse::new, ToolMaterial.IRON, 6.5f, -2.4f, Rarity.EPIC);
    public static final Item RECTAL_THERMOMETER = weapon("rectal_thermometer", Weapons.RectalThermometer::new, ToolMaterial.DIAMOND, 7f, -2.4f, Rarity.RARE);
    public static final Item COFFEE_THERMOS = weapon("coffee_thermos", Weapons.CoffeeThermos::new, ToolMaterial.NETHERITE, 10f, -2.8f, Rarity.EPIC);

    // ── The second Legendary of every final class ──
    public static final Item DA_VINCI_ARM = legendary("da_vinci_arm", Weapons.DaVinciArm::new, new Item.Properties().sword(ToolMaterial.NETHERITE, 10f, -2.7f)
            .attributes(longArm(15, 1.3, Weapons.DaVinciArm.REACH)));
    public static final Item CRASH_CART = ultimate("crash_cart", Weapons.CrashCart::new, ToolMaterial.NETHERITE, 16f, -2.9f);
    public static final Item FECAL_TRANSPLANT = ultimate("fecal_transplant", Weapons.FecalTransplant::new, ToolMaterial.NETHERITE, 12f, -2.4f);
    public static final Item GAMMA_KNIFE = ultimate("gamma_knife", Weapons.GammaKnife::new, ToolMaterial.NETHERITE, 6f, -2.4f);
    public static final Item PRAKTIJK_PC = ultimate("praktijk_pc", Weapons.PraktijkPc::new, ToolMaterial.NETHERITE, 11f, -2.6f);
    /** Every Legendary class weapon, two per final class: what a Code Zwart boss can drop. */
    public static final List<Item> ULTIMATES = List.of(AMPUTATION_SAW, DA_VINCI_ARM, PROPOFOL_PUMP, CRASH_CART, TRANSFUSION_BAG, FECAL_TRANSPLANT,
            MRI_MAGNET, GAMMA_KNIFE, PRESCRIPTION_PEN, PRAKTIJK_PC);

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
    public static final Item HOODIE = armor("hoodie", CASUAL_MATERIAL, ArmorType.CHESTPLATE, Rarity.COMMON, GearText.of("anyone", "The aspirant's uniform. Slept in at least twice."));
    public static final Item JEANS = armor("jeans", CASUAL_MATERIAL, ArmorType.LEGGINGS, Rarity.COMMON, GearText.of("anyone", "Banned on every ward. You don't have a ward yet."));
    public static final Item STUDENT_PASS = register("student_pass", p -> new ArmorPiece(p, GearText.of("anyone", "Your ticket to the lecture hall. The 8 AM one, so run.", "Anywhere in your inventory: Speed I")), new Item.Properties().stacksTo(1));
    // Student: scrubs (chainmail level)
    public static final Item SCRUB_CAP = armor("scrub_cap", SCRUBS_MATERIAL, ArmorType.HELMET, Rarity.COMMON, SCRUBS_LINES());
    public static final Item SCRUB_TOP = armor("scrub_top", SCRUBS_MATERIAL, ArmorType.CHESTPLATE, Rarity.COMMON, SCRUBS_LINES());
    public static final Item SCRUB_PANTS = armor("scrub_pants", SCRUBS_MATERIAL, ArmorType.LEGGINGS, Rarity.COMMON, SCRUBS_LINES());
    public static final Item SCRUB_SHOES = armor("scrub_shoes", SCRUBS_MATERIAL, ArmorType.BOOTS, Rarity.COMMON, SCRUBS_LINES());

    /** Wearable, and what you need to own to become Co-assistent. Found as loot or crafted. */
    public static final Item WHITE_COAT = armor("white_coat", COAT_MATERIAL, ArmorType.CHESTPLATE, Rarity.UNCOMMON,
            coatSet("Needed to become Co-assistent"));
    public static final Item SURGICAL_CAP = armor("surgical_cap", SURGICAL_MATERIAL, ArmorType.HELMET, Rarity.UNCOMMON, SURGICAL_LINES());
    public static final Item SURGICAL_GOWN = armor("surgical_gown", SURGICAL_MATERIAL, ArmorType.CHESTPLATE, Rarity.UNCOMMON, SURGICAL_LINES());
    public static final Item SURGICAL_DRAPES = armor("surgical_drapes", SURGICAL_MATERIAL, ArmorType.LEGGINGS, Rarity.UNCOMMON, SURGICAL_LINES());
    public static final Item SURGICAL_CLOGS = armor("surgical_clogs", SURGICAL_MATERIAL, ArmorType.BOOTS, Rarity.UNCOMMON, SURGICAL_LINES());

    /** Worn by zombie patients; a joke item you can wear yourself (leather level). */
    public static final Item PATIENT_GOWN = armor("patient_gown", PATIENT_MATERIAL, ArmorType.CHESTPLATE, Rarity.COMMON,
            GearText.of("anyone", "Taken off an escaped patient. Open at the back."));
    // Stagiair / Co-assistent: name badge + white coat + hospital clogs (iron level)
    public static final Item NAME_BADGE = armor("name_badge", COAT_MATERIAL, ArmorType.HELMET, Rarity.UNCOMMON, coatSet());
    public static final Item HOSPITAL_CLOGS = armor("hospital_clogs", COAT_MATERIAL, ArmorType.BOOTS, Rarity.UNCOMMON, coatSet());
    // ASO / HAIO / ANIOS: reinforced coat with DECT clip
    public static final Item REINFORCED_COAT = armor("reinforced_coat", REINFORCED_MATERIAL, ArmorType.CHESTPLATE, Rarity.RARE,
            GearText.of("anyone", "Made for residents. The pockets hold two DECTs and a sandwich.", "Weapon abilities recharge 25% faster (DECT clip)"));

    // Overuren set: Epic, for everyone from tier 4 up
    public static final ArmorMaterial OVERUREN_MATERIAL = material(60, 3, 7, 6, 3, 10, 2f, "repairs_fabric", "overuren");
    public static final Item SLAAPMASKER = armor("slaapmasker", OVERUREN_MATERIAL, ArmorType.HELMET, Rarity.EPIC, OVERUREN_LINES());
    public static final Item DIENSTFLEECE = armor("dienstfleece", OVERUREN_MATERIAL, ArmorType.CHESTPLATE, Rarity.EPIC, OVERUREN_LINES());
    public static final Item PYJAMABROEK = armor("pyjamabroek", OVERUREN_MATERIAL, ArmorType.LEGGINGS, Rarity.EPIC, OVERUREN_LINES());
    public static final Item ANTISLIPSOKKEN = armor("antislipsokken", OVERUREN_MATERIAL, ArmorType.BOOTS, Rarity.EPIC, OVERUREN_LINES());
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
            GearText.of("anyone", "Worn under the nose, as is tradition. Protects your chin."), null, 0, null);
    public static final Item FESTIVAL_WELLIES = oddArmor("festival_wellies", material(25, 2, 5, 4, 2, 12, 0f, "repairs_bandage", "festival_wellies"), ArmorType.BOOTS, Rarity.UNCOMMON,
            GearText.of("anyone", "Three days of first aid in a wet field. That is mostly mud.", "Walk faster through water"),
            net.minecraft.world.entity.ai.attributes.Attributes.WATER_MOVEMENT_EFFICIENCY, 0.33, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE);
    public static final Item STEUNKOUSEN = oddArmor("steunkousen", material(25, 2, 5, 4, 2, 12, 0f, "repairs_bandage", "steunkousen"), ArmorType.LEGGINGS, Rarity.UNCOMMON,
            GearText.of("anyone", "Took a nurse and twenty minutes to put on. Excellent venous return.", "+5% speed"),
            net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED, 0.05, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
    public static final Item HALSKRAAG = oddArmor("halskraag", material(40, 2, 6, 5, 2, 10, 1f, "repairs_fabric", "halskraag"), ArmorType.HELMET, Rarity.RARE,
            GearText.of("anyone", "You can't look back, only forward. Very inspiring.", "30% less knockback"),
            net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE, 0.3, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE);
    public static final Item WACHTBROEK = oddArmor("wachtbroek", material(40, 2, 6, 5, 2, 10, 1f, "repairs_fabric", "wachtbroek"), ArmorType.LEGGINGS, Rarity.RARE,
            GearText.of("anyone", "Eleven pockets, and the DECT is always in the last one.", "Sneak twice as fast"),
            net.minecraft.world.entity.ai.attributes.Attributes.SNEAKING_SPEED, 0.3, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE);
    public static final Item LOOPGIPS = oddArmor("loopgips", material(40, 2, 6, 5, 2, 10, 1f, "repairs_fabric", "loopgips"), ArmorType.BOOTS, Rarity.RARE,
            GearText.of("anyone", "Six weeks, both feet. The whole ski class signed it.", "Step up full blocks without jumping"),
            net.minecraft.world.entity.ai.attributes.Attributes.STEP_HEIGHT, 0.4, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE);
    public static final Item HEUPBESCHERMER = oddArmor("heupbeschermer", material(60, 3, 7, 6, 3, 10, 2f, "repairs_fabric", "heupbeschermer"), ArmorType.LEGGINGS, Rarity.EPIC,
            GearText.of("anyone", "Property of woonzorgcentrum Avondrust, room 12. The geriatrician insists.", "50% less fall damage"),
            net.minecraft.world.entity.ai.attributes.Attributes.FALL_DAMAGE_MULTIPLIER, -0.5, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
    /** Its infection immunity lives in ArmorSets and Pandemic. */
    public static final Item COVID_SUIT = oddArmor("covid_suit", material(60, 3, 7, 6, 3, 10, 2f, "repairs_fabric", "covid_suit"), ArmorType.CHESTPLATE, Rarity.EPIC,
            GearText.of("anyone", "Left over from 2020. The basement still has 40,000 of them.", "Immune to Infection"), null, 0, null);

    // ── Drinks ──
    public static final Item COFFEE = register("coffee", nl.hospimc.item.CoffeeItem::new, new Item.Properties()
            .food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(1).saturationModifier(0.1f).alwaysEdible().build(),
                    net.minecraft.world.item.component.Consumables.DEFAULT_DRINK)
            .usingConvertsTo(net.minecraft.world.item.Items.GLASS_BOTTLE));

    // ── Throwables ──
    /** Thrown like a shuriken by anyone; crafted 8 at a time. */
    // Crafting components (no XP value: they are made, not studied)
    public static final Item STERILE_STEEL = register("sterile_steel", p -> new nl.hospimc.item.KeyItem(p, "Component: scissors, surgical kits, circuit boards, rooms"), new Item.Properties());
    public static final Item SURGICAL_KIT = register("surgical_kit", p -> new nl.hospimc.item.KeyItem(p, "Component: surgeon set, Operating Room, Legendary weapons"), new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));
    public static final Item MEDICAL_FABRIC = register("medical_fabric", p -> new nl.hospimc.item.KeyItem(p, "Component: Reinforced Coat, medicine consultant set"), new Item.Properties());
    public static final Item CIRCUIT_BOARD = register("circuit_board", p -> new nl.hospimc.item.KeyItem(p, "Component: ICU, Radiology Dept., Helipad, Legendary weapons"), new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));
    public static final Item SURGICAL_SCISSORS = register("surgical_scissors", nl.hospimc.item.ScissorsItem::new, new Item.Properties().stacksTo(16).rarity(Rarity.RARE));
    public static final Item HOSPITAL_BADGE = register("hospital_badge", nl.hospimc.item.BadgeItem::new, new Item.Properties().stacksTo(64));
    /** Legendary in rarity only: any class can throw it, so it stays weaker than the class ultimates. */
    public static final Item DE_BORON = nl.hospimc.item.GearTier.set(register("de_boron", nl.hospimc.item.DeBoronItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)
            .component(DataComponents.UNBREAKABLE, Unit.INSTANCE)), nl.hospimc.item.GearTier.LEGENDARY);
    /** Medication: replaces vanilla potions (see nl.hospimc.world.PotionBan). */
    public static final List<Item> MEDICATION = nl.hospimc.item.Medication.registerAll(ModItems::register);
    /** Currency drop: zombies drop these, the billing counter turns them into euros. */
    /** Christmas: patients wear it, De Kerstman always drops his. Only for show, no armor. */
    public static final Item KERSTMUTS = register("kerstmuts", p -> new KeyItem(p, "Wear it. No armor, no excuses."),
            new Item.Properties().stacksTo(1).equippable(net.minecraft.world.entity.EquipmentSlot.HEAD).rarity(Rarity.UNCOMMON));
    /** Only used for what De Kerstman throws. */
    public static final Item KERSTCADEAU = hidden("kerstcadeau", p -> new KeyItem(p, "It ticks. It does nothing on its own."));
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
    public static final Item KERSENPITKUSSEN = trinket("kersenpitkussen", Rarity.UNCOMMON, null, List.of(),
            nl.hospimc.item.TrinketItem.Perk.WARM, "No freezing, and Slowness wears off twice as fast", "Two minutes in the microwave. Smells like your grandmother's living room.");
    public static final Item OORDOPJES = trinket("oordopjes", Rarity.UNCOMMON, null, List.of(),
            nl.hospimc.item.TrinketItem.Perk.EARPLUGS, "25% less damage from explosions", "For creepers, MRI scanners and the snoring in room 12.");
    public static final Item KOFFIEKAART = trinket("koffiekaart", Rarity.RARE, null, List.of(
            bonus(net.minecraft.world.entity.ai.attributes.Attributes.BLOCK_BREAK_SPEED, 0.25, true, "+25% mining speed"),
            bonus(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED, 0.05, true, "+5% speed")),
            nl.hospimc.item.TrinketItem.Perk.NONE, null, "10-beurtenkaart from the cafetaria. Nine stamps. The machine is broken.");
    public static final Item POCKET_HARRISON = trinket("pocket_harrison", Rarity.RARE, null, List.of(
            bonus(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR, 2, false, "+2 armor"),
            bonus(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS, 1, false, "+1 armor toughness")),
            nl.hospimc.item.TrinketItem.Perk.NONE, null, "The pocket edition. Still doesn't fit in any pocket.");
    public static final Item ANTIGIF_AMPOULE = trinket("antigif_ampoule", Rarity.RARE, null, List.of(),
            nl.hospimc.item.TrinketItem.Perk.ANTIVENOM, "Poison and Wither hurt half as much and wear off twice as fast", "Works against snakes, spiders and the hospital cafeteria.");
    public static final Item PARKEERKAART_PERSONEEL = trinket("parkeerkaart_personeel", Rarity.RARE, null, List.of(),
            nl.hospimc.item.TrinketItem.Perk.PARKING_CARD, "The MUG ride costs half when you call it", "Eleven years on the waiting list. The car park is still full.");
    public static final Item GELUKSPIEPER = trinket("gelukspieper", Rarity.EPIC, null, List.of(
            bonus(net.minecraft.world.entity.ai.attributes.Attributes.LUCK, 1, false, "+1 luck")),
            nl.hospimc.item.TrinketItem.Perk.CALL_LOOT, "+25% loot chance from patients on calls", "It has never once gone off during a quiet night shift.");
    public static final Item REANIMATIE_ANNIE = trinket("reanimatie_annie", Rarity.EPIC, null, List.of(),
            nl.hospimc.item.TrinketItem.Perk.CHEAT_DEATH, "Cheat death: survive a killing blow with 3 ♥ (once per 5 minutes)", "Keychain of the CPR doll. 30 compressions, 2 breaths, 0 complaints.");
    public static final Item VERGETEN_WATTENSTAAFJE = trinket("vergeten_wattenstaafje", Rarity.EPIC, null, List.of(),
            nl.hospimc.item.TrinketItem.Perk.BOSS_DAMAGE, "+10% damage to call mini-bosses", "Found during a routine ear exam. It had been in there since 2009.");
    public static final Item TWEEDE_PAAR_HANDSCHOENEN = trinket("tweede_paar_handschoenen", Rarity.EPIC, null, List.of(),
            nl.hospimc.item.TrinketItem.Perk.DOUBLE_GLOVED, "Blocks one bad effect completely (once per 60 s)", "Never trust the first pair. You know where it has been.");
    public static final Item DECAANSRING = trinket("decaansring", Rarity.EPIC, nl.hospimc.item.GearTier.LEGENDARY, List.of(
            bonus(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE, 3, false, "+3 attack damage"),
            bonus(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH, 4, false, "+2 ♥ max health"),
            bonus(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED, 0.10, true, "+10% speed"),
            bonus(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR, 2, false, "+2 armor")),
            nl.hospimc.item.TrinketItem.Perk.NONE, null, "The Dean's signet ring. Only drops from Code Zwart calls. Nobody asks how you got it.");
    public static final Item TROUWRING_UIT_DE_BUIK = trinket("trouwring_uit_de_buik", Rarity.EPIC, nl.hospimc.item.GearTier.LEGENDARY, List.of(),
            nl.hospimc.item.TrinketItem.Perk.KILL_STREAK, "Every kill: heal ½ ♥ and +3% damage for 15 s (up to +15%)", "Lost during an appendectomy in 2014. The patient has beeped at airports ever since.");

    // ── Backpacks: worn in the backpack slot, opened with B. Drop (full) when you die ──
    public static final Item EASTPAK = register("eastpak", p -> new nl.hospimc.item.BackpackItem(p, 1,
            "Every first-year's Eastpak. Signed by the whole class, smells like the anatomy lab."), new Item.Properties().stacksTo(1));
    public static final Item ORGAANKOELBOX = register("orgaankoelbox", p -> new nl.hospimc.item.BackpackItem(p, 2,
            "Organ transport cooler. Currently holds two sandwiches and a kidney (not yours)."), new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
    public static final Item MUG_RUGZAK = register("mug_rugzak", p -> new nl.hospimc.item.BackpackItem(p, 3,
            "The MUG team's backpack: everything for a resuscitation in a ditch, plus snacks."), new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));

    // ── Blocks ──
    public static final Item RECEPTION_DESK = blockItem(ModBlocks.RECEPTION_DESK, Rarity.RARE);
    public static final Item SUPPLY_CRATE = crate(ModBlocks.SUPPLY_CRATE, Rarity.COMMON, "Mostly bandages. The good stuff was already signed out.");
    public static final Item RARE_SUPPLY_CRATE = crate(ModBlocks.RARE_SUPPLY_CRATE, Rarity.RARE, "Purchasing swears this was never ordered.");
    public static final Item LEGENDARY_SUPPLY_CRATE = nl.hospimc.item.GearTier.set(
            crate(ModBlocks.LEGENDARY_SUPPLY_CRATE, Rarity.EPIC, "Booked by the hospital director as \"office supplies\"."), nl.hospimc.item.GearTier.LEGENDARY);
    public static final Item STUDY_DESK = blockItem(ModBlocks.STUDY_DESK, Rarity.UNCOMMON);
    public static final Item SPOEDBORD = blockItem(ModBlocks.SPOEDBORD, Rarity.UNCOMMON);
    public static final Item AUTOPSY_TABLE = blockItem(ModBlocks.AUTOPSY_TABLE, Rarity.RARE);
    public static final Item PAAZ_COUCH = blockItem(ModBlocks.PAAZ_COUCH, Rarity.UNCOMMON);
    public static final Item NURSES_STATION = blockItem(ModBlocks.NURSES_STATION, Rarity.RARE);
    public static final Item IV_POLE = blockItem(ModBlocks.IV_POLE, Rarity.UNCOMMON);
    public static final Item ARCHIEFKAST = register("archiefkast", p -> new nl.hospimc.item.ArchiveItem(ModBlocks.ARCHIEFKAST, p),
            new Item.Properties().useBlockDescriptionPrefix().rarity(Rarity.RARE).stacksTo(1));
    public static final Item ENTRANCE_DOOR = door(ModBlocks.ENTRANCE_DOOR, "glass doors that slide open when you walk up", "The only thing in this hospital that happens automatically.");
    public static final Item SPOED_DOOR = door(ModBlocks.SPOED_DOOR, "both open together", "Hurry through, then wait four hours.");
    public static final Item HOSPITAL_DOOR = door(ModBlocks.HOSPITAL_DOOR, "both open together", "Wide enough for a bed. Tested with a student in it.");
    public static final Item WHITE_LINOLEUM = blockItem(ModBlocks.WHITE_LINOLEUM, Rarity.COMMON);
    public static final Item WHITE_LINOLEUM_STAIRS = blockItem(ModBlocks.WHITE_LINOLEUM_STAIRS, Rarity.COMMON);
    public static final Item WHITE_LINOLEUM_SLAB = blockItem(ModBlocks.WHITE_LINOLEUM_SLAB, Rarity.COMMON);
    public static final Item MINT_LINOLEUM = blockItem(ModBlocks.MINT_LINOLEUM, Rarity.COMMON);
    public static final Item MINT_LINOLEUM_STAIRS = blockItem(ModBlocks.MINT_LINOLEUM_STAIRS, Rarity.COMMON);
    public static final Item MINT_LINOLEUM_SLAB = blockItem(ModBlocks.MINT_LINOLEUM_SLAB, Rarity.COMMON);
    public static final Item LIGHT_BLUE_LINOLEUM = blockItem(ModBlocks.LIGHT_BLUE_LINOLEUM, Rarity.COMMON);
    public static final Item LIGHT_BLUE_LINOLEUM_STAIRS = blockItem(ModBlocks.LIGHT_BLUE_LINOLEUM_STAIRS, Rarity.COMMON);
    public static final Item LIGHT_BLUE_LINOLEUM_SLAB = blockItem(ModBlocks.LIGHT_BLUE_LINOLEUM_SLAB, Rarity.COMMON);
    public static final Item GRAY_LINOLEUM = blockItem(ModBlocks.GRAY_LINOLEUM, Rarity.COMMON);
    public static final Item GRAY_LINOLEUM_STAIRS = blockItem(ModBlocks.GRAY_LINOLEUM_STAIRS, Rarity.COMMON);
    public static final Item GRAY_LINOLEUM_SLAB = blockItem(ModBlocks.GRAY_LINOLEUM_SLAB, Rarity.COMMON);
    public static final Item KLEEDKAST = furniture(ModBlocks.KLEEDKAST, Rarity.UNCOMMON, "Smells like a double shift.",
            "Right-click: swap your armor and trinkets with the outfit inside", "Yours while your clothes are in it");
    public static final Item HOSPITAL_BED = furniture(ModBlocks.HOSPITAL_BED, Rarity.COMMON, "Goes up, goes down, never the way you want.",
            "Sleep and respawn in it, like any bed", "Counts as a bed for the ICU and the Emergency Department");
    public static final Item TL_LAMP = furniture(ModBlocks.TL_LAMP, Rarity.COMMON, "Makes everyone look ill. Handy for diagnoses.",
            "Hangs under a ceiling", "Bright enough to keep monsters from spawning", "Counts as a lantern for the Operating Room");
    public static final Item RMA_VAT = furniture(ModBlocks.RMA_VAT, Rarity.COMMON, "Risicohoudend medisch afval. Also: your third pair of leather boots.",
            "Right-click: throw items away, 27 slots", "Emptied at the next sunrise, until then you can take them back", "Refuses Legendary items and bags that aren't empty");
    public static final Item BOUWVERGUNNING = furniture(ModBlocks.BOUWVERGUNNING, Rarity.EPIC, "Objections can be filed until yesterday.",
            "Only for a UZ: adds an annex to your hospital", "Place it so that its area borders your hospital", "Buy it at your Reception Desk");
    public static final Item IRON_LUNG = furniture(ModBlocks.IRON_LUNG, Rarity.UNCOMMON, "Breathes for you. Still doesn't do your paperwork.",
            "Two blocks long", "Right-click: one breath");
    public static final Item TICKET_MACHINE = furniture(ModBlocks.TICKET_MACHINE, Rarity.COMMON, "The only fair thing in healthcare.",
            "The room block of the Waiting Room", "Right-click: the room's menu, visitors take a number", "Sneak + right-click with an empty hand: take a number yourself",
            "Knows whose turn it is when a Number Display hangs within 16 blocks");
    public static final Item NUMBER_DISPLAY = furniture(ModBlocks.NUMBER_DISPLAY, Rarity.COMMON, "Skips your number the moment you go to the toilet.",
            "Hangs on a wall", "Right-click: call the next number", "Sneak + right-click: start over");
    public static final Item MORGUE_DRAWER = furniture(ModBlocks.MORGUE_DRAWER, Rarity.UNCOMMON, "Room temperature: ideal.", "Right-click: 9 slots, for whatever you don't want to explain", "Sneak + right-click: leave it open, or shut it");
    public static final Item WAITING_PATIENT = furniture(ModBlocks.WAITING_PATIENT, Rarity.UNCOMMON, "Average waiting time: yes.", "Decoration. Don't feed.");
    public static final Item HAND_GEL = furniture(ModBlocks.HAND_GEL, Rarity.COMMON, "Kills 99.9% of germs. The other 0.1% runs the hospital.", "Right-click: wash your hands");
    public static final Item BRISTOL_CHART = furniture(ModBlocks.BRISTOL_CHART, Rarity.COMMON, "Hang it where people eat.", "Hangs on a wall", "Right-click: next type");
    public static final Item BLACKBOARD = furniture(ModBlocks.BLACKBOARD, Rarity.COMMON, "The formula stays. Nobody dares to wipe it.", "Hangs on a wall", "Right-click: next drawing", "Boards side by side join into a bigger one", "The Lecture Hall needs one");
    public static final Item SYLLABUS = furniture(ModBlocks.SYLLABUS, Rarity.COMMON, "Bought in September. Opened in January.", "Right-click: study, briefly");
    public static final Item KOT_BELLS = furniture(ModBlocks.KOT_BELLS, Rarity.COMMON, "Eight names, three of which still live there.", "Hangs on a wall", "Right-click: everyone in the hospital hears it");
    public static final Item BEER_CRATE = furniture(ModBlocks.BEER_CRATE, Rarity.COMMON, "Two are missing. Nobody knows anything.", "Decoration. Also a chair, a table and a bed frame.");
    public static final Item PIZZA_BOX = furniture(ModBlocks.PIZZA_BOX, Rarity.COMMON, "The good news: there's a slice left. The bad news: 2019.", "Decoration. Don't.");
    public static final Item ARMCHAIR = furniture(ModBlocks.ARMCHAIR, Rarity.COMMON, "Comes with a doily and a faint smell of soup.", "Right-click: sit down");
    public static final Item BINGO_REGULAR = furniture(ModBlocks.BINGO_REGULAR, Rarity.UNCOMMON, "Hasn't missed a Thursday since 1997.", "Decoration. Don't touch her card.");
    public static final Item ROLLATOR = furniture(ModBlocks.ROLLATOR, Rarity.COMMON, "0 to 1 km/h in nine seconds.", "Decoration");
    public static final Item WHEELCHAIR = furniture(ModBlocks.WHEELCHAIR, Rarity.COMMON, "The good one is always on another ward.", "Right-click: sit down");
    public static final Item BINGO_DRUM = furniture(ModBlocks.BINGO_DRUM, Rarity.UNCOMMON, "The most exciting thing on the ward since the fire drill.", "Right-click: draw a number", "Sneak + right-click: start over");
    public static final Item VENDING_MACHINE = furniture(ModBlocks.VENDING_MACHINE, Rarity.UNCOMMON, "Has eaten more euros than the Mutualiteit.", "Right-click: insert €1", "Sometimes something falls out");
    public static final Item MAGAZINE_TABLE = furniture(ModBlocks.MAGAZINE_TABLE, Rarity.COMMON, "The newest one is from 2009.", "For the Waiting Room", "Right-click: read the news");
    public static final Item PRIVACY_CURTAIN = furniture(ModBlocks.PRIVACY_CURTAIN, Rarity.COMMON, "Stops everything, except sound.", "For the Emergency Department, two blocks tall", "Right-click: open or close, a whole row at once", "You can walk through it");
    public static final Item LIGHTBOX = furniture(ModBlocks.LIGHTBOX, Rarity.COMMON, "Hold it up to the light and nod slowly.", "For Radiology, hangs on a wall", "Right-click: hang up another X-ray", "Sneak + right-click: light off");
    public static final Item MICROSCOPE = furniture(ModBlocks.MICROSCOPE, Rarity.COMMON, "Makes small problems bigger.", "For the Lab", "Right-click: look at the sample");
    public static final Item MEDICINE_FRIDGE = furniture(ModBlocks.MEDICINE_FRIDGE, Rarity.COMMON, "2 to 8 °C. Not for your lunch.", "The Pharmacy needs one", "Right-click: 54 slots, for medication only", "Sneak + right-click: leave the door open, or shut it");
    public static final Item MICROWAVE = furniture(ModBlocks.MICROWAVE, Rarity.COMMON, "\"Whoever heats fish in here will be found.\"", "For the Cafeteria", "Right-click with food: heats one piece in 10 seconds, without fuel", "Right-click again: take it out");
    public static final Item TEACHING_SKELETON = furniture(ModBlocks.TEACHING_SKELETON, Rarity.COMMON, "He used to be a student. He used to be on time.", "For the Lecture Hall, two blocks tall", "Right-click with a hat: he wears it for you", "Rattles when you walk by, unless you sneak");
    public static final Item ORGAN_SCALE = furniture(ModBlocks.ORGAN_SCALE, Rarity.COMMON, "Please remove your lunch first.", "For the Morgue", "Right-click: weighs what you hold, in grams of liver");
    public static final Item INKBLOT_PAINTING = furniture(ModBlocks.INKBLOT_PAINTING, Rarity.COMMON, "There are no wrong answers. We do write them down.", "For the PAAZ, hangs on a wall", "Right-click: what do you see?", "Sneak + right-click: another blot");
    public static final Item HOSPITAL_CLOCK = furniture(ModBlocks.HOSPITAL_CLOCK, Rarity.COMMON, "Your shift ended five minutes ago.", "Hangs on a wall, in any room", "Shows the time of the game");
    public static final Item TV = furniture(ModBlocks.TV, Rarity.COMMON, "Three patients, one remote, no batteries.", "For the Waiting Room, hangs on a wall, 2 wide", "Right-click: next channel", "Sneak + right-click: on or off");
    public static final Item CT_SCANNER = furniture(ModBlocks.CT_SCANNER, Rarity.UNCOMMON, "\"Hold your breath.\" Until when? \"Yes.\"", "For Radiology, 2 wide, 3 deep and 2 high", "Right-click: scan, and get a finding");
    public static final Item COMPUTER = furniture(ModBlocks.COMPUTER, Rarity.COMMON, "Windows XP. It controls the oxygen.", "For any desk", "Right-click: on or off");
    public static final Item OFFICE_DESK = furniture(ModBlocks.OFFICE_DESK, Rarity.COMMON, "The bottom drawer has been locked since the merger.", "For any room, 2 wide", "Put a computer on it");
    public static final Item ROLLING_CHAIR = furniture(ModBlocks.ROLLING_CHAIR, Rarity.COMMON, "The only transport that's always on time.", "For any desk", "Right-click: sit down", "Sneak + right-click: give it a push");
    public static final Item VENTILATOR = furniture(ModBlocks.VENTILATOR, Rarity.UNCOMMON, "Breathes along. Never complains about the shift.", "For the ICU, 2 high", "Right-click: on or off");
    public static final Item SURGICAL_LAMP = furniture(ModBlocks.SURGICAL_LAMP, Rarity.COMMON, "Adjusted 40 times per operation. Never right.", "For the Operating Room, hangs under a ceiling", "Right-click: on or off", "Counts as a lamp for the Operating Room when it's on");
    public static final Item CRASH_TROLLEY = furniture(ModBlocks.CRASH_TROLLEY, Rarity.UNCOMMON, "Everything you need, in the other drawer.", "For the Emergency Department", "Right-click: \"CLEAR!\" and 18 slots", "Sneak + right-click: leave the drawer open, or shut it");
    public static final Item APRON_RACK = furniture(ModBlocks.APRON_RACK, Rarity.COMMON, "Ten kilos each. Wash at 0 degrees, never.", "For Radiology, 2 high", "Decoration, against radiation");
    public static final Item CENTRIFUGE = furniture(ModBlocks.CENTRIFUGE, Rarity.COMMON, "Rattles when you forget the balance tube. You will.", "For the Lab", "Right-click: spin for 5 seconds");
    public static final Item PILL_CART = furniture(ModBlocks.PILL_CART, Rarity.COMMON, "Seven cups, eight patients, good luck.", "For the Ward", "Right-click: 27 slots, for medication only", "Sneak + right-click: leave the drawer open, or shut it");
    public static final Item TRAY_RACK = furniture(ModBlocks.TRAY_RACK, Rarity.COMMON, "It's always fish.", "For the Cafeteria, 2 high", "Right-click: today's menu");
    public static final Item PRINTER = furniture(ModBlocks.PRINTER, Rarity.COMMON, "Paper jam in tray 2. It has no tray 2.", "For the Facturation department", "Right-click: try to print");
    public static final Item AQUARIUM = furniture(ModBlocks.AQUARIUM, Rarity.UNCOMMON, "One fish. Nobody knows who feeds it.", "For the Reception, 2 wide and 2 high", "Right-click: say hello");
    public static final Item SINK = furniture(ModBlocks.SINK, Rarity.COMMON, "The poster has 34 steps. You do two.", "For any room", "Right-click: wash your hands");
    public static final Item PLASTIC_PLANT = furniture(ModBlocks.PLASTIC_PLANT, Rarity.COMMON, "Needs water anyway.", "For any room, 2 high", "Right-click: water it");
    public static final Item HOSPITAL_SIGN = register("hospital_sign", p -> new nl.hospimc.item.HospitalSignItem(ModBlocks.HOSPITAL_SIGN, p),
            new Item.Properties().useBlockDescriptionPrefix());
    public static final Item MEDICINE_CABINET = blockItem(ModBlocks.MEDICINE_CABINET, Rarity.UNCOMMON);
    public static final Item WAITING_BENCH = furniture(ModBlocks.RECEPTION_BENCH, Rarity.COMMON, "Designed by someone who never had to wait.",
            "Right-click: sit down", "Counts as a seat for every room that needs stairs");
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
     * "Gear" tab: every instrument (weapon) and wearable, so the main tab keeps the loot, blocks and key items.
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
    public enum GearType { ARMOR, WEAPON, THROWABLE, TRINKET, BACKPACK }

    public static GearType gearType(Item item) {
        if (item instanceof nl.hospimc.item.TrinketItem) return GearType.TRINKET;
        if (item instanceof nl.hospimc.item.BackpackItem) return GearType.BACKPACK;
        if (item instanceof nl.hospimc.item.DeBoronItem || item instanceof nl.hospimc.item.BadgeItem
                || item instanceof nl.hospimc.item.ScissorsItem) return GearType.THROWABLE;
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

    /** Weapons (sword stats), throwables and anything you can wear. Read lazily, after components are bound. */
    public static boolean isGear(Item item) {
        var c = item.components();
        return c.has(DataComponents.WEAPON) || c.has(DataComponents.EQUIPPABLE)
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

    private static GearText SCRUBS_LINES() { return GearText.of("anyone", "Pyjamas you may wear to work.", "Full Scrubs set:", " XP items within 6 blocks fly to you"); }
    private static GearText SURGICAL_LINES() { return GearText.of("anyone", "Anyone can wear this. Please don't operate."); }
    /** Badge, coat and clogs. extra: lines for one piece only. */
    private static GearText coatSet(String... extra) {
        List<String> lines = new ArrayList<>(List.of("Full White Coat set (badge, coat, clogs):", " +10% XP when studying"));
        lines.addAll(List.of(extra));
        return new GearText(lines, "anyone", "Look busy, walk fast, carry paper. Nobody will stop you.");
    }
    private static GearText OVERUREN_LINES() { return GearText.of("ASO, HAIO, ANIOS or higher", "Your shift ended four hours ago.", "Full Overuren set:", " +2 ♥ max health", " Weapon abilities recharge 25% faster"); }
    // Every class set reads the same: which set, its stats, its special, who may wear it and a joke.
    private static GearText SURGEON_LINES() { return classSet("Chirurg", "Surgeon set", "+6 ♥ max health, Strength I, Haste II, 40% less knockback", "On hit: Bleeding I for 3s. Hitting a bleeding monster: +1.5 ♥", "Often wrong, never in doubt."); }
    private static GearText CONSULTANT_LINES() { return classSet("Internist", "Medicine consultant set", "+3 ♥ max health, Resistance I, 40% less knockback", "Stops Poison, Bleeding and Infection within 2s", "Rounds until two, then a differential of 37 items."); }
    private static GearText HUISARTS_LINES() { return classSet("Huisarts", "Huisarts set", "+8 ♥ max health, Resistance I, Strength I, Speed II, Jump Boost I", "No fall damage, +3 damage from behind", "Take a paracetamol and come back in two weeks."); }
    private static GearText ANESTHESIA_LINES() { return classSet("Anesthesist", "Anesthesia set", "+4 ♥ max health, Resistance I", "Stops Slowness and Weakness within 2s", "The crossword is part of the uniform."); }
    private static GearText RADIOLOGY_LINES() { return classSet("Radioloog", "Lead apron set", "+6 ♥ max health, Resistance I, Speed I, Night Vision", "X-ray beams and ultrasound: +1 damage", "Hasn't seen daylight since residency."); }

    private static GearText classSet(String wearer, String set, String stats, String special, String joke) {
        return GearText.of(wearer, joke, "Full " + set + ":", " " + stats, " " + special);
    }

    private static ArmorMaterial material(int dur, int h, int c, int l, int b, int ench, float tough, String tag, String asset) {
        return new ArmorMaterial(dur, Map.of(ArmorType.HELMET, h, ArmorType.CHESTPLATE, c, ArmorType.LEGGINGS, l, ArmorType.BOOTS, b, ArmorType.BODY, c),
                ench, SoundEvents.ARMOR_EQUIP_LEATHER, tough, 0f, TagKey.create(Registries.ITEM, HospiMC.id(tag)),
                ResourceKey.create(EquipmentAssets.ROOT_ID, HospiMC.id(asset)));
    }

    private static Item armor(String name, ArmorMaterial mat, ArmorType type, Rarity rarity, GearText text) {
        return register(name, p -> new ArmorPiece(p, text), armorProps(mat, type, rarity));
    }

    /** Durability comes from the tier, not from the material. */
    private static Item.Properties armorProps(ArmorMaterial mat, ArmorType type, Rarity rarity) {
        return new Item.Properties().humanoidArmor(mat, type).rarity(rarity)
                .durability(type.getDurability(nl.hospimc.item.GearTier.of(rarity).armorDurability));
    }

    /** A piece of a specialist or huisarts set: Legendary, never breaks. */
    private static Item classArmor(String name, ArmorMaterial mat, ArmorType type, GearText text) {
        return nl.hospimc.item.GearTier.set(register(name, p -> new ArmorPiece(p, text), new Item.Properties().humanoidArmor(mat, type)
                .rarity(Rarity.EPIC).component(DataComponents.UNBREAKABLE, Unit.INSTANCE)), nl.hospimc.item.GearTier.LEGENDARY);
    }

    /** Armor that belongs to no set and no class. The bonus is an attribute on the item (null for none). */
    private static Item oddArmor(String name, ArmorMaterial mat, ArmorType type, Rarity rarity, GearText text,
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

    /** Jab damage and seconds per jab of a spear: the vanilla ones only do 3 to 5 per jab, too little next to our other weapons. */
    private static net.minecraft.world.item.component.ItemAttributeModifiers jab(double damage, float seconds) {
        var add = net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE;
        return net.minecraft.world.item.component.ItemAttributeModifiers.builder()
                .add(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE, new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                        Item.BASE_ATTACK_DAMAGE_ID, damage - 1, add), net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND)
                .add(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED, new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                        Item.BASE_ATTACK_SPEED_ID, 1 / seconds - 4, add), net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND)
                .build();
    }

    /** Durability by tier. Common and Uncommon instruments are repaired with iron, Rare and Epic ones with Sterile Steel. */
    private static Item.Properties breakable(Item.Properties sword, Rarity rarity) {
        boolean basic = rarity == Rarity.COMMON || rarity == Rarity.UNCOMMON;
        return sword.rarity(rarity).durability(nl.hospimc.item.GearTier.of(rarity).weaponDurability)
                .repairable(repairs(basic ? "repairs_basic_instruments" : "repairs_instruments"));
    }

    /** Damage per hit, hits per second and extra reach in blocks of a weapon with a longer arm than a sword. */
    private static net.minecraft.world.item.component.ItemAttributeModifiers longArm(double damage, double speed, double reach) {
        return jab(damage, (float) (1 / speed)).withModifierAdded(net.minecraft.world.entity.ai.attributes.Attributes.ENTITY_INTERACTION_RANGE,
                new net.minecraft.world.entity.ai.attributes.AttributeModifier(HospiMC.id("weapon_reach"), reach,
                        net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE), net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND);
    }

    /** A Legendary class weapon: never breaks. */
    private static Item ultimate(String name, Function<Item.Properties, Item> factory, ToolMaterial mat, float dmg, float speed) {
        return legendary(name, factory, new Item.Properties().sword(mat, dmg, speed));
    }

    private static Item legendary(String name, Function<Item.Properties, Item> factory, Item.Properties sword) {
        return nl.hospimc.item.GearTier.set(register(name, factory, sword.rarity(Rarity.EPIC)
                .component(DataComponents.UNBREAKABLE, Unit.INSTANCE)), nl.hospimc.item.GearTier.LEGENDARY);
    }

    /** The six huisarts weapons: a throw with one of them makes the others wait too. */
    public static java.util.List<Item> huisartsWeapons() { return java.util.List.of(RECTAL_THERMOMETER, DOCTORS_BAG, PRESCRIPTION_PAD, COFFEE_THERMOS, PRESCRIPTION_PEN, PRAKTIJK_PC); }

    /** The six radioloog weapons, which share one recharge. */
    public static java.util.List<Item> radiologyWeapons() { return java.util.List.of(CONTRAST_INJECTOR, XRAY_GUN, ULTRASOUND_PROBE, PACS_MOUSE, MRI_MAGNET, GAMMA_KNIFE); }

    private static TagKey<Item> repairs(String tag) { return TagKey.create(Registries.ITEM, HospiMC.id(tag)); }

    private static Item blockItem(Block block, Rarity rarity) {
        return register(BuiltInRegistries.BLOCK.getKey(block).getPath(), p -> new BlockItem(block, p),
                new Item.Properties().useBlockDescriptionPrefix().rarity(rarity));
    }

    private static Item furniture(Block block, Rarity rarity, String joke, String... does) {
        return register(BuiltInRegistries.BLOCK.getKey(block).getPath(), p -> new nl.hospimc.item.FurnitureItem(block, p, joke, does),
                new Item.Properties().useBlockDescriptionPrefix().rarity(rarity));
    }

    private static Item crate(Block block, Rarity rarity, String joke) {
        return register(BuiltInRegistries.BLOCK.getKey(block).getPath(), p -> new nl.hospimc.item.SupplyCrateItem(block, p, joke),
                new Item.Properties().useBlockDescriptionPrefix().rarity(rarity));
    }

    private static Item door(Block block, String how, String joke) {
        return register(BuiltInRegistries.BLOCK.getKey(block).getPath(), p -> new nl.hospimc.item.HospitalDoorItem(block, p, how, joke),
                new Item.Properties().useBlockDescriptionPrefix());
    }

    public static void init() {}
}
