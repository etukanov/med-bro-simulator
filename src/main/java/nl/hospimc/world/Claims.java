package nl.hospimc.world;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import nl.hospimc.Config;
import nl.hospimc.HospiMC;
import nl.hospimc.career.Career;
import nl.hospimc.career.Rank;
import nl.hospimc.registry.ModBlocks;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Bases: one reception desk per player. Stored on the overworld so it survives restarts.
 * The claim radius grows with the owner's career tier.
 */
public final class Claims {
    private static final Codec<Map<UUID, GlobalPos>> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, GlobalPos.CODEC);
    public static final AttachmentType<Map<UUID, GlobalPos>> DATA = AttachmentRegistry.create(
            HospiMC.id("claims"), b -> b.persistent(CODEC).initializer(Map::of));

    /** Cached career tier of owners (also offline ones), so claim sizes stay right while they are away. */
    private static final Codec<Map<UUID, Integer>> TIER_CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.INT);
    public static final AttachmentType<Map<UUID, Integer>> TIERS = AttachmentRegistry.create(
            HospiMC.id("claim_tiers"), b -> b.persistent(TIER_CODEC).initializer(Map::of));

    private static MinecraftServer server;

    private Claims() {}

    public static void init() {}

    public static void setServer(MinecraftServer s) { server = s; }

    private static Map<UUID, GlobalPos> all() {
        if (server == null) return Map.of();
        Map<UUID, GlobalPos> m = server.overworld().getAttached(DATA);
        return m == null ? Map.of() : m;
    }

    private static void save(Map<UUID, GlobalPos> m) {
        server.overworld().setAttached(DATA, Map.copyOf(m));
    }

    public static GlobalPos coreOf(UUID owner) { return all().get(owner); }

    /** Every hospital's reception desk, by owner (read-only). Used by the minimap. */
    public static Map<UUID, GlobalPos> cores() { return all(); }

    public static int tierOf(UUID owner) {
        if (server != null) {
            ServerPlayer p = server.getPlayerList().getPlayer(owner);
            if (p != null) return Career.rank(p).tier;
            Map<UUID, Integer> t = server.overworld().getAttached(TIERS);
            if (t != null && t.containsKey(owner)) return t.get(owner);
        }
        return 0;
    }

    public static void rememberTier(ServerPlayer p) {
        if (server == null) return;
        Map<UUID, Integer> t = new HashMap<>(server.overworld().getAttachedOrElse(TIERS, Map.of()));
        t.put(p.getUUID(), Career.rank(p).tier);
        server.overworld().setAttached(TIERS, Map.copyOf(t));
    }

    public static int radius(UUID owner) {
        return Config.get().claimBaseRadius + Hospital.tier(owner).extraRadius
                + (Rooms.active(owner, Rooms.Room.WAITING_ROOM) ? 4 : 0);
    }

    /** The hospital a player belongs to: their own, else the first teammate's. Null if none. */
    public static UUID hospitalOf(ServerPlayer p) {
        if (all().containsKey(p.getUUID())) return p.getUUID();
        for (UUID owner : all().keySet()) if (isMember(p, owner)) return owner;
        return null;
    }

    public static int radiusForTier(int tier) {
        return Config.get().claimBaseRadius + Config.get().claimRadiusPerTier * tier;
    }

    public static void add(UUID owner, GlobalPos pos) {
        Map<UUID, GlobalPos> m = new HashMap<>(all());
        m.put(owner, pos);
        save(m);
    }

    public static void removeAt(GlobalPos pos) {
        Map<UUID, GlobalPos> m = new HashMap<>(all());
        if (m.values().removeIf(p -> p.equals(pos))) save(m);
    }

    /** Owner of the claim that covers this position, or null. Claims are square columns (full height). */
    public static UUID ownerAt(Level level, BlockPos pos) {
        for (Map.Entry<UUID, GlobalPos> e : all().entrySet()) {
            GlobalPos c = e.getValue();
            if (!c.dimension().equals(level.dimension())) continue;
            int r = radius(e.getKey());
            if (Math.abs(c.pos().getX() - pos.getX()) <= r && Math.abs(c.pos().getZ() - pos.getZ()) <= r) return e.getKey();
        }
        return null;
    }

    /** Owner of the desk at exactly this position, or null. */
    public static UUID ownerOfCore(Level level, BlockPos pos) {
        GlobalPos g = GlobalPos.of(level.dimension(), pos);
        for (Map.Entry<UUID, GlobalPos> e : all().entrySet()) if (e.getValue().equals(g)) return e.getKey();
        return null;
    }

    /** A claim at pos (with the given radius) would overlap someone else's claim. */
    public static UUID overlaps(Level level, BlockPos pos, int radius, UUID self) {
        for (Map.Entry<UUID, GlobalPos> e : all().entrySet()) {
            if (e.getKey().equals(self)) continue;
            GlobalPos c = e.getValue();
            if (!c.dimension().equals(level.dimension())) continue;
            int r = radius(e.getKey()) + radius + 1;
            if (Math.abs(c.pos().getX() - pos.getX()) <= r && Math.abs(c.pos().getZ() - pos.getZ()) <= r) return e.getKey();
        }
        return null;
    }

    /** Owner, or a teammate of the owner (vanilla /team), counts as a member of the base. */
    public static boolean isMember(ServerPlayer p, UUID owner) {
        if (p.getUUID().equals(owner)) return true;
        ServerPlayer o = server.getPlayerList().getPlayer(owner);
        if (o != null) return o.isAlliedTo(p);
        // Owner offline: fall back to the scoreboard team by name.
        var team = p.getTeam();
        if (team == null) return false;
        var profile = server.services().nameToIdCache().get(owner);
        return profile.isPresent() && team.getPlayers().contains(profile.get().name());
    }

    /** True if a player may build/break/use blocks at pos. */
    public static boolean mayEdit(Player player, Level level, BlockPos pos) {
        if (!Config.get().protectBases || !(player instanceof ServerPlayer sp)) return true;
        if (sp.isCreative() && sp.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)) return true;
        UUID owner = ownerAt(level, pos);
        return owner == null || isMember(sp, owner);
    }

    public static boolean isInOwnClaim(ServerPlayer p) {
        UUID owner = ownerAt(p.level(), p.blockPosition());
        return p.getUUID().equals(owner);
    }

    /** Every 2 seconds: members inside their base get regeneration; the owner also gets resistance. */
    public static void tick(MinecraftServer s) {
        if (s.getTickCount() % 40 != 0) return;
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            UUID owner = ownerAt(p.level(), p.blockPosition());
            if (owner == null || !isMember(p, owner)) continue;
            int regen = Rooms.active(owner, Rooms.Room.OPERATING_ROOM) ? 1 : 0;
            p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, regen, true, false, true));
            if (owner.equals(p.getUUID())) p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 60, 0, true, false, true));
        }
    }

    /** Removes claims whose desk no longer exists (e.g. after a /fill). */
    public static void validate(ServerLevel level) {
        Map<UUID, GlobalPos> m = new HashMap<>(all());
        boolean changed = m.entrySet().removeIf(e -> e.getValue().dimension().equals(level.dimension())
                && level.isLoaded(e.getValue().pos())
                && !level.getBlockState(e.getValue().pos()).is(ModBlocks.RECEPTION_DESK));
        if (changed) save(m);
    }

    public static String baseName(UUID owner) {
        return Hospital.name(owner);
    }

    public static String ownerName(UUID owner) {
        if (server == null) return "?";
        ServerPlayer p = server.getPlayerList().getPlayer(owner);
        if (p != null) return p.getPlainTextName();
        return server.services().nameToIdCache().get(owner).map(n -> n.name()).orElse("unknown");
    }
}
