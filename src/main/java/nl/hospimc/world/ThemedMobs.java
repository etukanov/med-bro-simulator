package nl.hospimc.world;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ConversionType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import nl.hospimc.HospiMC;
import nl.hospimc.item.GearTier;
import nl.hospimc.item.MedicalWeapon;
import nl.hospimc.registry.ModItems;

import java.util.List;
import java.util.Map;

/**
 * Gives hostile overworld mobs a hospital theme the moment they first load: a themed name (shown when
 * you look at them), hospital clothes on zombies and skeletons, and resource-pack skins for creepers,
 * spiders and witches. About 1 in 60 is a rare variant: bigger (if there is room), tougher, with a gold name, and it drops
 * Patient Files and sometimes a key item when a player kills it. Each mob is only rolled once.
 * The gold name always shows, also through walls (vanilla does that for always-visible names).
 *
 * <p>In the dark (at night, or underground) about 1 in 400 is a "Therapy-Resistant" ★★ one with a red name: five times the
 * health, hits and arrows that do double damage (explosions don't) and armor like a full iron set, for much better loot.
 * Patients of a call, a wachtdienst or a Rampenplan never are: those have their own difficulty.
 */
public final class ThemedMobs {
    public static final String RARE = "hospimc_rare";
    /** The ★★ ones. They don't carry RARE: their loot and XP are their own. */
    public static final String TOUGH = "hospimc_tough";
    private static final String STAR = "★ ", TOUGH_NAME = "★★ Therapy-Resistant ";
    private static final String ROLLED = "hospimc_rolled";
    private static final float RARE_CHANCE = 1f / 60f;
    private static final float RARE_SCALE = 1.3f;
    private static final float TOUGH_CHANCE = 1f / 400f;
    private static final float TOUGH_HEALTH = 5f, TOUGH_DAMAGE = 2f;
    private static final double TOUGH_ARMOR = 15;   // a full iron set
    private static final Identifier TOUGH_MODIFIER = HospiMC.id("therapy_resistant");
    /** True while an event (a call, a wachtdienst, a Rampenplan) puts one of its patients in the world. */
    private static boolean eventPatient;

    /** entity id → {normal name, rare name} */
    private static final Map<String, String[]> NAMES = Map.ofEntries(
            Map.entry("zombie", new String[]{"Delirious Patient", "Escaped Patient"}),
            Map.entry("zombie_villager", new String[]{"Confused Outpatient", "Patient Zero"}),
            Map.entry("husk", new String[]{"Dehydrated Patient", "Heatstroke Case"}),
            Map.entry("drowned", new String[]{"Near-Drowning Case", "Hypothermia Case"}),
            Map.entry("skeleton", new String[]{"Bone Density Case", "Anatomy Lab Skeleton"}),
            Map.entry("stray", new String[]{"Frostbite Case", "Frozen Cadaver"}),
            Map.entry("bogged", new String[]{"Swamp Fever Case", "Mouldy Specimen"}),
            Map.entry("creeper", new String[]{"Code Red", "Mass Casualty Event"}),
            Map.entry("spider", new String[]{"Lab Spider", "Escaped Lab Specimen"}),
            Map.entry("cave_spider", new String[]{"Venom Sample", "Antivenom Donor"}),
            Map.entry("witch", new String[]{"Quack Doctor", "Homeopath"}),
            Map.entry("enderman", new String[]{"Sleepwalker", "Night-Shift Ghost"}),
            Map.entry("slime", new String[]{"Mucus Sample", "Giant Phlegm"}),
            Map.entry("phantom", new String[]{"Insomniac", "36-Hour Shift"}),
            Map.entry("silverfish", new String[]{"Head Lice", "Super Lice"}),
            Map.entry("pillager", new String[]{"Pharma Rep", "Big Pharma"}),
            Map.entry("vindicator", new String[]{"Hospital Administrator", "Chief Financial Officer"}),
            Map.entry("evoker", new String[]{"Insurance Assessor", "Health Insurance CEO"}));

    private ThemedMobs() {}

    public static void init() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (!(entity instanceof Mob mob)) return;
            if (!(entity instanceof Enemy)) {
                if (mob.entityTags().contains(TOUGH)) cure(mob, null);   // a zombie villager that was cured after all
                return;
            }
            if (level.dimension() != Level.OVERWORLD) return;
            if (mob.entityTags().contains(TOUGH)) { keepTough(level, mob); return; }
            if (mob.entityTags().stream().anyMatch(t -> t.startsWith("hospimc_"))) return; // rolled, examiners, night shift
            mob.addTag(ROLLED);
            String[] names = NAMES.get(BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getPath());
            if (names == null || mob.hasCustomName()) return;
            float roll = mob.isBaby() ? 1f : level.getRandom().nextFloat();
            boolean rare = roll < RARE_CHANCE;
            if (!rare && roll < RARE_CHANCE + TOUGH_CHANCE && !eventPatient && inTheDark(level, mob)) {
                toughen(level, mob);
                Kerstwacht.maybeGiveHat(mob);
                return;
            }
            if (rare) {
                mob.addTag(RARE);
                mob.setCustomName(Component.literal(STAR + names[1]).withStyle(ChatFormatting.GOLD));
                mob.setCustomNameVisible(true);
                // Patients of an event fight in buildings, and doors are 2 high: those don't grow past that.
                if (fitsAt(level, mob, RARE_SCALE) && !(eventPatient && mob.getBbHeight() * RARE_SCALE > 2)) scale(mob, Attributes.SCALE, RARE_SCALE);
                scale(mob, Attributes.MAX_HEALTH, 2.0);
                mob.setHealth(mob.getMaxHealth());
            } else {
                mob.setCustomName(Component.literal(names[0]));
                mob.setCustomNameVisible(false);
            }
            dress(mob, rare);
            Kerstwacht.maybeGiveHat(mob);
        });

        // A slime that splits copies its tags and name to the small ones. Only the big one is a ★; keepTough does this for ★★.
        ServerLivingEntityEvents.MOB_CONVERSION.register((previous, converted, params) -> {
            if (params.type() == ConversionType.SPLIT_ON_DEATH && converted.entityTags().contains(RARE)) cure(converted, normalName(converted));
        });

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof Enemy && entity.entityTags().contains(TOUGH) && entity.level() instanceof ServerLevel level
                    && nl.hospimc.helper.Helpers.killer(source, entity) != null) toughLoot(level, entity.blockPosition());
        });

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (!entity.entityTags().contains(RARE) || !(entity.level() instanceof ServerLevel level)) return;
            if (nl.hospimc.helper.Helpers.killer(source, entity) == null) return;
            var r = level.getRandom();
            Block.popResource(level, entity.blockPosition(), new ItemStack(ModItems.PATIENT_FILE, 1 + r.nextInt(2)));
            float roll = r.nextFloat();
            if (roll < 0.05f) Block.popResource(level, entity.blockPosition(), new ItemStack(ModItems.RIZIV_NUMBER));
            else if (roll < 0.20f) Block.popResource(level, entity.blockPosition(), new ItemStack(ModItems.TRAINING_POSITION));
        });
    }

    private static void toughLoot(ServerLevel level, BlockPos pos) {
        var r = level.getRandom();
        Block.popResource(level, pos, new ItemStack(ModItems.PATIENT_FILE, 3 + r.nextInt(3)));
        if (r.nextFloat() < 0.40f) Block.popResource(level, pos, new ItemStack(ModItems.TRAINING_POSITION));
        if (r.nextFloat() < 0.20f) Block.popResource(level, pos, new ItemStack(ModItems.RIZIV_NUMBER));
        if (r.nextFloat() < 0.05f) {
            List<Item> epic = epicWeapons();
            Block.popResource(level, pos, new ItemStack(epic.get(r.nextInt(epic.size()))));
        }
    }

    /** Every Epic weapon of the mod, of any class. */
    static List<Item> epicWeapons() {
        return ModItems.ALL.stream().filter(i -> i instanceof MedicalWeapon && GearTier.of(i) == GearTier.EPIC).toList();
    }

    /** Adds a patient of an event to the world. It gets its hospital name and can be a ★ one, but never a ★★ one. */
    static void addEventPatient(ServerLevel level, Mob mob) {
        eventPatient = true;
        try {
            level.addFreshEntity(mob);
        } finally {
            eventPatient = false;
        }
    }

    /** How much harder this hit lands because a ★★ monster deals it: its own hits, arrows and potions, but no explosions. */
    public static float damageFactor(DamageSource source) {
        return source.getEntity() instanceof Mob mob && mob.entityTags().contains(TOUGH) && !source.is(DamageTypeTags.IS_EXPLOSION) ? TOUGH_DAMAGE : 1f;
    }

    /** At night, or underground where no daylight comes. */
    private static boolean inTheDark(ServerLevel level, Mob mob) {
        if (level.isDarkOutside()) return true;
        BlockPos pos = mob.blockPosition();
        var chunk = level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()));
        return chunk != null && pos.getY() < chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ())
                && level.getBrightness(LightLayer.SKY, pos) == 0;
    }

    private static void toughen(ServerLevel level, Mob mob) {
        String[] names = NAMES.get(BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getPath());
        mob.addTag(ROLLED);
        mob.addTag(TOUGH);
        mob.setCustomName(Component.literal(TOUGH_NAME + (names == null ? mob.getType().getDescription().getString() : names[1])).withStyle(ChatFormatting.RED));
        mob.setCustomNameVisible(true);
        if (fitsAt(level, mob, RARE_SCALE)) scale(mob, Attributes.SCALE, RARE_SCALE);
        dress(mob, true);
        // Modifiers, not base values: a slime's base health is set again from its size every time it loads.
        modify(mob, Attributes.MAX_HEALTH, TOUGH_HEALTH - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        modify(mob, Attributes.ARMOR, Math.max(0, TOUGH_ARMOR - mob.getAttributeBaseValue(Attributes.ARMOR) - wornArmor(mob)), AttributeModifier.Operation.ADD_VALUE);
        mob.setHealth(mob.getMaxHealth());
    }

    /**
     * A ★★ monster that (re)appears. From a saved world it still has everything. A zombie that turned into a drowned is a new
     * mob with only the tags and the name, so it gets its strength again. The small slimes of a big one are ordinary slimes.
     */
    private static void keepTough(ServerLevel level, Mob mob) {
        AttributeInstance hp = mob.getAttribute(Attributes.MAX_HEALTH);
        if (hp == null || hp.hasModifier(TOUGH_MODIFIER)) return;
        if (mob instanceof AbstractCubeMob && mob.entityTags().contains(ROLLED)) cure(mob, normalName(mob));
        else toughen(level, mob);
    }

    private static String normalName(Mob mob) {
        String[] names = NAMES.get(BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getPath());
        return names == null ? null : names[0];
    }

    /** Takes the ★ or ★★ off a mob that got it from the one it was made from. */
    private static void cure(Mob mob, String name) {
        mob.removeTag(RARE);
        mob.removeTag(TOUGH);
        mob.setCustomName(name == null ? null : Component.literal(name));
        mob.setCustomNameVisible(false);
    }

    private static void modify(Mob mob, Holder<Attribute> attr, double amount, AttributeModifier.Operation how) {
        AttributeInstance a = mob.getAttribute(attr);
        if (a != null) a.addOrReplacePermanentModifier(new AttributeModifier(TOUGH_MODIFIER, amount, how));
    }

    /** Armor points of the clothes it has on (the game only counts them from the next tick). */
    private static double wornArmor(Mob mob) {
        double[] sum = {0};
        for (EquipmentSlot slot : EquipmentSlot.VALUES) mob.getItemBySlot(slot).forEachModifier(slot, (attr, m) -> {
            if (attr.is(Attributes.ARMOR) && m.operation() == AttributeModifier.Operation.ADD_VALUE) sum[0] += m.amount();
        });
        return sum[0];
    }

    /**
     * Whether the mob has room to be this many times its size where it stands. The game picked the spot for its
     * normal size, so in a 2-block-high cave a bigger one would have its head in the ceiling and suffocate.
     */
    private static boolean fitsAt(ServerLevel level, Mob mob, float factor) {
        if (mob.isPassenger()) return false;
        AABB box = mob.getDimensions(mob.getPose()).scale(factor).makeBoundingBox(mob.position());
        // This runs while chunks load: asking for a neighbour that isn't there yet could hang the server.
        AABB around = box.inflate(1);
        for (int x = SectionPos.blockToSectionCoord(around.minX); x <= SectionPos.blockToSectionCoord(around.maxX); x++)
            for (int z = SectionPos.blockToSectionCoord(around.minZ); z <= SectionPos.blockToSectionCoord(around.maxZ); z++)
                if (level.getChunkSource().getChunkNow(x, z) == null) return false;
        return level.noCollision(mob, box);
    }

    private static void scale(Mob mob, Holder<Attribute> attr, double factor) {
        AttributeInstance a = mob.getAttribute(attr);
        if (a != null) a.setBaseValue(a.getBaseValue() * factor);
    }

    /** Patients wear gowns; rare ones are dressed as (fake) staff. Clothes never drop, except the rare gown. */
    private static void dress(Mob mob, boolean rare) {
        if (mob instanceof Zombie) {
            wear(mob, EquipmentSlot.CHEST, ModItems.PATIENT_GOWN, rare ? 0.25f : 0f);
            if (rare) wear(mob, EquipmentSlot.HEAD, ModItems.SURGICAL_CAP, 0f);
        } else if (mob instanceof AbstractSkeleton) {
            if (rare) {
                wear(mob, EquipmentSlot.HEAD, ModItems.SCRUB_CAP, 0f);
                wear(mob, EquipmentSlot.CHEST, ModItems.WHITE_COAT, 0f);
            } else if (mob.getRandom().nextBoolean()) {
                wear(mob, EquipmentSlot.CHEST, ModItems.PATIENT_GOWN, 0f);
            }
        }
    }

    private static void wear(Mob mob, EquipmentSlot slot, Item item, float dropChance) {
        if (!mob.getItemBySlot(slot).isEmpty()) return;
        mob.setItemSlot(slot, new ItemStack(item));
        mob.setDropChance(slot, dropChance);
    }
}
