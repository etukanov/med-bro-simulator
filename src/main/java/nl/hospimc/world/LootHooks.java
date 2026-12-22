package nl.hospimc.world;

import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootTable;
import nl.hospimc.registry.ModItems;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Spreads the resources through the world: structure chests, supply crates (and mob drops, see PvpRules). */
public final class LootHooks {
    private LootHooks() {}

    public static void init() {
        LootTableEvents.MODIFY_DROPS.register((table, ctx, drops) -> {
            Optional<ResourceKey<LootTable>> key = table.unwrapKey();
            if (key.isEmpty()) return;
            String path = key.get().identifier().getPath();
            if (!path.startsWith("chests/")) return;
            addChestLoot(path, ctx.getRandom(), drops);
        });
    }

    private static void chance(List<ItemStack> out, RandomSource r, float chance, Item item, int min, int max) {
        if (r.nextFloat() < chance) out.add(new ItemStack(item, min + r.nextInt(max - min + 1)));
    }

    /** Better structures carry better loot. Village and dungeon chests are the "common" tier. */
    private static void addChestLoot(String path, RandomSource r, List<ItemStack> out) {
        boolean rare = path.contains("ancient_city") || path.contains("end_city") || path.contains("bastion")
                || path.contains("woodland_mansion") || path.contains("trial_chambers") || path.contains("stronghold");
        boolean medium = path.contains("desert_pyramid") || path.contains("jungle_temple") || path.contains("pillager")
                || path.contains("shipwreck") || path.contains("buried_treasure") || path.contains("igloo")
                || path.contains("nether_bridge") || path.contains("ruined_portal");

        chance(out, r, 0.6f, ModItems.BANDAGE, 1, 4);
        chance(out, r, 0.45f, ModItems.PILL_STRIP, 1, 3);
        chance(out, r, 0.35f, ModItems.ECTS, 1, 3);
        chance(out, r, 0.20f, ModItems.TEXTBOOK, 1, 1);
        chance(out, r, 0.06f, ModItems.WHITE_COAT, 1, 1);
        if (medium || rare) {
            chance(out, r, 0.5f, ModItems.TEXTBOOK, 1, 2);
            chance(out, r, 0.3f, ModItems.ADRENALINE, 1, 1);
            chance(out, r, 0.15f, ModItems.WHITE_COAT, 1, 1);
            chance(out, r, 0.08f, ModItems.TRAINING_POSITION, 1, 1);
        }
        if (rare) {
            chance(out, r, 0.6f, ModItems.ECTS, 2, 5);
            chance(out, r, 0.25f, ModItems.TRAINING_POSITION, 1, 1);
            chance(out, r, 0.12f, ModItems.RIZIV_NUMBER, 1, 1);
            chance(out, r, 0.03f, ModItems.DE_BORON, 1, 1);   // very rare: the only copy in the stronghold library
        }
    }

    /** What's inside a supply-drop crate: always worth the trip, sometimes jackpot. */
    public static List<ItemStack> rollSupplyCrate(RandomSource r) {
        List<ItemStack> out = new ArrayList<>();
        out.add(new ItemStack(ModItems.BANDAGE, 2 + r.nextInt(4)));
        out.add(new ItemStack(ModItems.ECTS, 2 + r.nextInt(4)));
        chance(out, r, 0.7f, ModItems.PILL_STRIP, 1, 3);
        chance(out, r, 0.6f, ModItems.TEXTBOOK, 1, 3);
        chance(out, r, 0.4f, ModItems.ADRENALINE, 1, 2);
        chance(out, r, 0.25f, ModItems.WHITE_COAT, 1, 1);
        chance(out, r, 0.20f, ModItems.TRAINING_POSITION, 1, 1);
        chance(out, r, 0.07f, ModItems.RIZIV_NUMBER, 1, 1);
        chance(out, r, 0.04f, ModItems.DE_BORON, 1, 1);
        if (r.nextFloat() < 0.12f) out.add(new ItemStack(nl.hospimc.gear.Gear.rollOddArmor(r, 2)));
        return out;
    }
}
