package nl.hospimc.world;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.levelgen.Heightmap;

/** Small helpers for the mod's event mobs (night-shift patients, examiners). */
public final class Spawning {
    private Spawning() {}

    /** A free surface spot roughly `min..max` blocks away from center, or null. */
    public static BlockPos surfaceNear(ServerLevel level, BlockPos center, int min, int max) {
        var r = level.getRandom();
        for (int i = 0; i < 10; i++) {
            double a = r.nextDouble() * Math.PI * 2;
            int d = min + r.nextInt(Math.max(1, max - min + 1));
            int x = center.getX() + (int) Math.round(Math.cos(a) * d);
            int z = center.getZ() + (int) Math.round(Math.sin(a) * d);
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
            if (Math.abs(top.getY() - center.getY()) > 12) continue;
            if (!level.getBlockState(top.below()).getFluidState().isEmpty()) continue;
            if (!level.getBlockState(top).isAir() || !level.getBlockState(top.above()).isAir()) continue;
            return top;
        }
        return null;
    }

    public static <T extends Mob> T spawn(ServerLevel level, EntityType<T> type, BlockPos pos, String name, double health, String tag) {
        T mob = type.create(level, EntitySpawnReason.EVENT);
        if (mob == null) return null;
        mob.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.EVENT, null);
        AttributeInstance hp = mob.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) hp.setBaseValue(health);
        mob.setHealth((float) health);
        mob.setCustomName(Component.literal(name));
        mob.setCustomNameVisible(true);
        for (EquipmentSlot s : EquipmentSlot.values()) mob.setDropChance(s, 0f);
        mob.addTag(tag);
        level.addFreshEntity(mob);
        return mob;
    }
}
