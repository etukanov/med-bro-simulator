package nl.hospimc.world;

import com.mojang.math.Transformation;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The chimney of the Kerstwacht call, with two boots sticking out. Made of display entities instead of blocks, so it never
 * leaves anything behind in somebody's world.
 */
final class Chimney {
    private static final String TAG = "hospimc_chimney";
    /** Parts of chimneys that are standing; any other one is left over from a call that ended while it was unloaded, or from a crash. */
    private static final Set<UUID> LIVE = new HashSet<>();
    private static final List<Entity> STRAY = new ArrayList<>();
    private static final int HEIGHT = 3, SHOUT_EVERY = 20;
    private static final String[] SHOUTS = {
            "\"Ho ho... HELP!\"",
            "\"It's not my weight. This chimney SHRANK.\"",
            "\"My GP says statins. My GP can climb in here and get me.\"",
            "\"Is that a doctor? Do you have cookies?\"",
            "\"I have 400 million house calls tonight. What's YOUR excuse?\""};

    private final ServerLevel level;
    private final BlockPos pos;
    private final List<UUID> parts = new ArrayList<>(), legs = new ArrayList<>();
    private int seconds, shouts;

    static void init() {
        ServerEntityEvents.ENTITY_LOAD.register((e, level) -> {
            if (e instanceof Display && e.entityTags().contains(TAG) && !LIVE.contains(e.getUUID())) STRAY.add(e);
        });
    }

    /** Every tick. */
    static void tickStray() {
        STRAY.forEach(Entity::discard);
        STRAY.clear();
    }

    static void clear() {
        LIVE.clear();
        STRAY.clear();
    }

    Chimney(ServerLevel level, BlockPos pos) {
        this.level = level;
        this.pos = pos;
        // Two by two, one block into the ground for slopes, with a rim on top.
        for (int y = -1; y < HEIGHT; y++) for (int i = 0; i < 4; i++) part(Blocks.BRICKS.defaultBlockState(), i % 2 - 1, y, i / 2 - 1, 1, 1, 1);
        for (int i = 0; i < 4; i++) part(Blocks.STONE_BRICKS.defaultBlockState(), i % 2 * 1.2 - 1.2, HEIGHT, i / 2 * 1.2 - 1.2, 1.2f, 0.35f, 1.2f);
        for (int side = -1; side <= 1; side += 2) {
            double x = side * 0.32;
            leg(wool("red"), x - 0.2, HEIGHT + 0.3, -0.2, 0.4f, 0.75f, 0.4f);
            leg(wool("white"), x - 0.24, HEIGHT + 1.05, -0.24, 0.48f, 0.2f, 0.48f);
            leg(wool("black"), x - 0.2, HEIGHT + 1.25, -0.2, 0.4f, 0.4f, 0.4f);
            leg(wool("black"), x - 0.2, HEIGHT + 1.65, -0.2, 0.4f, 0.25f, 0.7f);
        }
    }

    private static BlockState wool(String color) {
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.withDefaultNamespace(color + "_wool")).defaultBlockState();
    }

    private void leg(BlockState block, double x, double y, double z, float w, float h, float d) { legs.add(part(block, x, y, z, w, h, d)); }

    /** A box of w x h x d, its corner at x, y, z from the middle of the chimney's foot. */
    private UUID part(BlockState block, double x, double y, double z, float w, float h, float d) {
        Display.BlockDisplay e = EntityTypes.BLOCK_DISPLAY.create(level, EntitySpawnReason.EVENT);
        CompoundTag tag = new CompoundTag();
        tag.store("block_state", BlockState.CODEC, block);
        // The offset goes in the transformation: then all parts stand on the same spot, and the legs turn around the middle.
        tag.store("transformation", Transformation.EXTENDED_CODEC, new Transformation(new Vector3f((float) x, (float) y - HEIGHT - 1, (float) z),
                new Quaternionf(), new Vector3f(w, h, d), new Quaternionf()));
        tag.putInt("teleport_duration", 4);
        tag.putFloat("view_range", 2f);
        e.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
        e.snapTo(pos.getX() + 0.5, pos.getY() + HEIGHT + 1, pos.getZ() + 0.5, 0, 0);   // up in the open air, or it would be drawn dark
        e.addTag(TAG);
        LIVE.add(e.getUUID());
        parts.add(e.getUUID());
        level.addFreshEntity(e);
        return e.getUUID();
    }

    /** Every second while the team is on its way or busy with the patients. */
    void tick(List<ServerPlayer> inZone) {
        float turn = (seconds % 2 == 0 ? 1 : -1) * (6 + level.getRandom().nextInt(12));   // he kicks
        for (UUID id : legs) if (level.getEntity(id) instanceof Entity e) e.setYRot(turn);
        if (inZone.isEmpty()) return;
        if (seconds++ % SHOUT_EVERY == 3 && shouts < SHOUTS.length) {
            Component line = Component.literal("🎅 From the chimney: " + SHOUTS[shouts++]).withStyle(ChatFormatting.RED);
            for (ServerPlayer p : inZone) p.sendSystemMessage(line);
            level.playSound(null, pos.above(HEIGHT), SoundEvents.VILLAGER_NO, SoundSource.HOSTILE, 3f, 0.6f);
        }
    }

    /** He's out. The chimney isn't. */
    void burst() {
        double x = pos.getX() + 0.5, y = pos.getY() + 1.5, z = pos.getZ() + 0.5;
        level.sendParticles(ParticleTypes.EXPLOSION, true, true, x, y, z, 6, 1, 1, 1, 0);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BRICKS.defaultBlockState()), true, true, x, y, z, 150, 0.8, 1, 0.8, 0.3);
        level.playSound(null, pos, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 3f, 0.8f);
        remove();
    }

    void remove() {
        for (UUID id : parts) {
            LIVE.remove(id);   // one that isn't loaded now goes as soon as it is
            Entity e = level.getEntity(id);
            if (e != null) e.discard();
        }
        parts.clear();
        legs.clear();
    }
}
