package nl.hospimc.world;

import com.mojang.math.Transformation;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.BossEvent;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import nl.hospimc.HospiMC;
import nl.hospimc.worldgen.PlaceStructure;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * A building you explore without a call: the {@link Kot}, the {@link Rusthuis} and the {@link Wachtzaal}. {@link Places} keeps one of these for as long
 * as somebody is around. Nothing about it is saved: whether its boss is beaten shows in the building itself.
 */
abstract class Place extends Building {
    /** Its boss and everything it spawns that must not outlive a fight. */
    static final String BOSS_TAG = "hospimc_placeboss", TEXT_TAG = "hospimc_placetext";
    private static final double BAR_RANGE = 40;

    final PlaceStructure.Place kind;
    Mob boss;
    private ServerBossEvent bar;
    private final Set<UUID> texts = new HashSet<>();
    private final Vec3 origin, east, south;

    Place(PlaceStructure.Place kind, ServerLevel level, PoolElementStructurePiece piece) {
        super(level, piece, kind.id(), kind.ground);
        this.kind = kind;
        this.origin = Vec3.atBottomCenterOf(at(0, 0, 0));
        this.east = Vec3.atBottomCenterOf(at(1, 0, 0)).subtract(origin);
        this.south = Vec3.atBottomCenterOf(at(0, 0, 1)).subtract(origin);
    }

    // ── what each of them does ──

    /** Every tick while somebody is around. */
    abstract void tick(List<ServerPlayer> players, long now);

    /** p clicked one of its blocks. False: nothing special here. */
    abstract boolean use(ServerPlayer p, BlockPos pos, Block block, BlockHitResult hit);

    /** p hit one of its blocks. */
    void hit(ServerPlayer p, BlockPos pos, Block block) {}

    /** The boss hurt somebody. */
    void bossHit(ServerPlayer victim) {}

    abstract void won(List<ServerPlayer> players);

    /** Back to how it was drawn, as far as the fight changed it: when everybody left, and when the server stops. */
    void rest() {
        endFight();
        clearTexts();
    }

    // ── places ──

    /** Where something in the world is in the drawing. */
    Vec3 local(Vec3 v) {
        Vec3 d = v.subtract(origin);
        return new Vec3(d.dot(east) + 0.5, d.y, d.dot(south) + 0.5);
    }

    Vec3 world(double x, double y, double z) { return origin.add(east.scale(x - 0.5)).add(south.scale(z - 0.5)).add(0, y, 0); }

    /** A direction of the drawing, in the world. */
    Direction turned(Direction d) { return piece.getRotation().rotate(d); }

    /** Whether p is between these corners of the drawing (both included). */
    boolean isIn(Entity e, int x0, int y0, int z0, int x1, int y1, int z1) {
        Vec3 v = local(e.position());
        return v.x >= x0 && v.x < x1 + 1 && v.y >= y0 && v.y < y1 + 1 && v.z >= z0 && v.z < z1 + 1;
    }

    // ── the boss ──

    /** hp: for one player. Each colleague who came along adds a quarter. */
    void fight(String name, String quote, BlockPos where, double hp, double damage, Item held, ServerPlayer target, List<ServerPlayer> players, ChatFormatting color, BossEvent.BossBarColor barColor) {
        Mob m = Spawning.spawn(level, EntityTypes.HUSK, where, name, hp * (1 + 0.25 * Math.max(0, players.size() - 1)), BOSS_TAG);
        if (m == null) return;
        if (m instanceof Zombie z) z.setBaby(false);
        if (m.getVehicle() != null) m.getVehicle().discard();
        for (EquipmentSlot s : EquipmentSlot.values()) m.setItemSlot(s, ItemStack.EMPTY);
        m.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(held));
        m.setCanPickUpLoot(false);
        m.setPersistenceRequired();
        m.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(damage);
        m.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.5);
        m.setCustomName(Component.literal("☠ " + name).withStyle(color, ChatFormatting.BOLD));
        m.setTarget(target);
        BossMoves.start(m, name);
        boss = m;
        bar = new ServerBossEvent(UUID.randomUUID(), Component.literal("☠ " + name).withStyle(color), barColor, BossEvent.BossBarOverlay.NOTCHED_10);
        level.playSound(null, where, SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 2f, 1.2f);
        for (ServerPlayer p : players) Calls.title(p, Component.literal("☠ " + name).withStyle(color, ChatFormatting.BOLD), Component.literal(quote).withStyle(ChatFormatting.GRAY));
    }

    /** True while the fight goes on. */
    boolean tickBoss(List<ServerPlayer> players) {
        if (boss == null) return false;
        if (!boss.isAlive()) {
            boolean beaten = boss.isDeadOrDying();
            endFight();
            if (beaten) won(players);
            return false;
        }
        bar.setProgress(Math.clamp(boss.getHealth() / boss.getMaxHealth(), 0f, 1f));
        for (ServerPlayer p : players) {
            boolean near = p.distanceToSqr(boss) < BAR_RANGE * BAR_RANGE;
            if (near && !bar.getPlayers().contains(p)) bar.addPlayer(p);
            else if (!near) bar.removePlayer(p);
        }
        if (!(boss.getTarget() instanceof ServerPlayer t && t.isAlive()))
            players.stream().filter(p -> !p.isCreative() && p.distanceToSqr(boss) < 24 * 24).findFirst().ifPresent(boss::setTarget);
        return true;
    }

    void endFight() {
        if (bar != null) bar.removeAllPlayers();
        bar = null;
        if (boss != null && boss.isAlive()) {
            BossMoves.stop(boss);
            boss.discard();
        }
        boss = null;
    }

    /** What an earlier visit left behind, when the server stopped in the middle of it. */
    void sweep() {
        for (Entity e : level.getEntitiesOfClass(Entity.class, AABB.of(box).inflate(16), e -> e.entityTags().contains(BOSS_TAG) && e != boss && e.isAlive()
                || e.entityTags().contains(TEXT_TAG) && !texts.contains(e.getUUID()))) e.discard();
    }

    void reward(List<ServerPlayer> players, String advancement, int xp, String line) {
        for (ServerPlayer p : players) {
            Advancements.grant(p, advancement);
            MobRewards.pay(p, xp);
            p.sendSystemMessage(Component.literal(line).withStyle(ChatFormatting.GOLD));
        }
    }

    // ── its things ──

    /** A locked thing becomes a chest with loot. */
    void openChest(BlockPos pos, Direction facing, String table) {
        level.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing));
        fill(pos, table);
        level.playSound(null, pos, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 1f, 0.8f);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 20, 0.5, 0.4, 0.5, 0);
    }

    void fill(BlockPos pos, String table) {
        RandomizableContainer.setBlockEntityLootTable(level, level.getRandom(), pos, ResourceKey.create(Registries.LOOT_TABLE, HospiMC.id("chests/" + table)));
    }

    Mob mob(EntityType<? extends Mob> type, String name, BlockPos where, double hp, LivingEntity target) {
        Mob m = Spawning.spawn(level, type, where, name, hp, "hospimc_rolled");
        if (m == null) return null;
        m.setCustomNameVisible(false);
        m.setTarget(target);
        return m;
    }

    static void wear(Mob m, EquipmentSlot slot, Item item) {
        m.setItemSlot(slot, new ItemStack(item));
        m.setDropChance(slot, 0f);
    }

    void sound(BlockPos at, SoundEvent s, float volume, float pitch) { level.playSound(null, at, s, SoundSource.BLOCKS, volume, pitch); }

    static void tell(List<ServerPlayer> players, String line, ChatFormatting color) {
        for (ServerPlayer p : players) p.sendSystemMessage(Component.literal(line).withStyle(color));
    }

    /** Letters on a wall that looks south in the drawing. roll: how far they are turned around, in degrees. */
    void text(double x, double y, double z, float size, Component line, float roll) {
        CompoundTag tag = new CompoundTag();
        var ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        tag.store("text", ComponentSerialization.CODEC, ops, line);
        tag.putString("billboard", "fixed");
        tag.putInt("background", 0);
        tag.store("transformation", Transformation.EXTENDED_CODEC, new Transformation(new Vector3f(), new Quaternionf().rotateZ((float) Math.toRadians(roll)), new Vector3f(size), new Quaternionf()));
        display(EntityTypes.TEXT_DISPLAY, tag, world(x, y, z));
    }

    void display(EntityType<? extends Display> type, CompoundTag tag, Vec3 at) {
        Display d = type.create(level, EntitySpawnReason.EVENT);
        d.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
        d.snapTo(at.x, at.y, at.z, turned(Direction.SOUTH).toYRot(), 0);
        d.addTag(TEXT_TAG);
        texts.add(d.getUUID());
        level.addFreshEntity(d);
    }

    void clearTexts() {
        texts.clear();
        sweep();
    }
}
