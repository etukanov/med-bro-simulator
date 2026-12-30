package nl.hospimc.world;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import nl.hospimc.HospiMC;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The Code Zwart buildings ({@link Site}) are locked. A hospital gets in while it is on a call at that very building, and for good once it has
 * cleared one there. Everybody else is put back outside, and can't break, place or open anything in it either. When a call ends without
 * being cleared, whoever was on it has {@link #LEAVE_TICKS} to walk out. Creative and spectator mode go anywhere.
 *
 * <p>Being let in is not enough to break or place blocks: that has to wait until the hospital has cleared the building, and also after that nobody
 * does it while a call is going on there, see {@link #sealed}.
 */
public final class SiteLock {
    public static final int LEAVE_TICKS = 20 * 60 * 3;
    private static final int CHECK_TICKS = 5, LAST_SPOT_RANGE = 32;

    /** Hospital id → the buildings it has cleared, see {@link #key}. */
    private static final AttachmentType<Map<UUID, List<String>>> CLEARED = AttachmentRegistry.create(HospiMC.id("cleared_sites"),
            b -> b.persistent(Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.STRING.listOf())).initializer(Map::of));

    private record Outside(ResourceKey<Level> dim, Vec3 pos) {}
    /** A call that ended without being cleared: who may still be in there, and until when. */
    private record Leaving(Site site, Set<UUID> who, long until) {}

    /** Where every player was last seen outside a locked building, on their feet or in the water. */
    private static final Map<UUID, Outside> OUTSIDE = new HashMap<>();
    private static final List<Leaving> LEAVING = new ArrayList<>();

    private SiteLock() {}

    public static void init() {
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, be) -> !(player instanceof ServerPlayer p) || !deny(p, pos) && !stopsBreaking(p, pos));
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> player instanceof ServerPlayer p
                && (deny(p, hit.getBlockPos()) || deny(p, hit.getBlockPos().relative(hit.getDirection()))) ? InteractionResult.FAIL : InteractionResult.PASS);
    }

    public static void clear() {
        OUTSIDE.clear();
        LEAVING.clear();
    }

    /** The hospital is gone for good. */
    static void forget(MinecraftServer server, UUID hospital) {
        Map<UUID, List<String>> m = new HashMap<>(cleared(server));
        if (m.remove(hospital) != null) server.overworld().setAttached(CLEARED, Map.copyOf(m));
    }

    private static Map<UUID, List<String>> cleared(MinecraftServer server) { return server.overworld().getAttachedOrElse(CLEARED, Map.of()); }

    /** One building: its kind and its corner. */
    private static String key(Site site) { return site.kind.name().toLowerCase(java.util.Locale.ROOT) + " " + site.box.minX() + " " + site.box.minY() + " " + site.box.minZ(); }

    static boolean hasCleared(MinecraftServer server, UUID hospital, Site site) { return hospital != null && cleared(server).getOrDefault(hospital, List.of()).contains(key(site)); }

    /** The boss is down: from now on this hospital comes and goes as it likes. True if that is new. */
    static boolean unlock(Site site, UUID hospital) {
        MinecraftServer server = site.level.getServer();
        if (hasCleared(server, hospital, site)) return false;
        Map<UUID, List<String>> m = new HashMap<>(cleared(server));
        List<String> sites = new ArrayList<>(m.getOrDefault(hospital, List.of()));
        sites.add(key(site));
        m.put(hospital, List.copyOf(sites));
        server.overworld().setAttached(CLEARED, Map.copyOf(m));
        return true;
    }

    /** The call at this building is over: its team gets a moment to leave, unless the hospital has cleared it. */
    static void callOver(Site site, Set<UUID> party, UUID hospital) {
        if (hasCleared(site.level.getServer(), hospital, site)) return;
        LEAVING.add(new Leaving(site, new HashSet<>(party), site.level.getGameTime() + LEAVE_TICKS));
        for (UUID id : party) if (site.level.getServer().getPlayerList().getPlayer(id) instanceof ServerPlayer p && p.level() == site.level && site.closed().isInside(p.blockPosition()))
            p.sendSystemMessage(Component.literal("🔒 The building closes again in " + LEAVE_TICKS / 1200 + " minutes. Time to leave.").withStyle(ChatFormatting.YELLOW));
    }

    private static boolean mayEnter(ServerPlayer p, Site site) {
        if (p.isCreative() || p.isSpectator() || Calls.mayEnter(p, site) || hasCleared(p.level().getServer(), Claims.hospitalOf(p), site)) return true;
        for (Leaving l : LEAVING) if (l.site.sameAs(site) && l.who.contains(p.getUUID())) return true;
        return false;
    }

    /** The locked building pos is in, or null when p may be there. */
    private static Site lockedAt(ServerPlayer p, BlockPos pos) {
        Site site = Site.around(p.level(), pos);
        return site == null || !site.closed().isInside(pos) || mayEnter(p, site) ? null : site;
    }

    private static boolean deny(ServerPlayer p, BlockPos pos) {
        Site site = lockedAt(p, pos);
        if (site == null) return false;
        tell(p, site);
        return true;
    }

    // ── no digging, no building ──

    /** The building pos is in, or null when p may break and place blocks there. */
    private static Site sealed(ServerPlayer p, BlockPos pos) {
        if (p.isCreative()) return null;
        Site site = Site.around(p.level(), pos);
        if (site == null || !site.closed().isInside(pos)) return null;
        return Calls.busyAt(site) || !hasCleared(p.level().getServer(), Claims.hospitalOf(p), site) ? site : null;
    }

    /** Without a player, for explosions and fire: a call is going on here, or nobody has ever cleared it. */
    static boolean isSealed(ServerLevel level, BlockPos pos) {
        Site site = Site.around(level, pos);
        if (CallBuilding.isAt(level, pos)) return true;
        if (site == null || !site.closed().isInside(pos)) return false;
        String key = key(site);
        return Calls.busyAt(site) || cleared(level.getServer()).values().stream().noneMatch(l -> l.contains(key));
    }

    private static boolean stopsBreaking(ServerPlayer p, BlockPos pos) {
        if (rented(p, pos)) { tellRented(p); return true; }
        if (sealed(p, pos) == null) return false;
        tellSealed(p);
        return true;
    }

    /** Whether p can't use this item on that side of a block. The game on their own computer has already placed it, so they get the real inventory back. */
    public static boolean stopsBuilding(ServerPlayer p, BlockPos pos, Direction side, ItemStack stack) {
        boolean rented = rented(p, pos) || rented(p, pos.relative(side));
        if (!rented && sealed(p, pos) == null && sealed(p, pos.relative(side)) == null) return false;
        if ((stack.getItem() instanceof BlockItem || stack.getItem() instanceof BucketItem) && !stack.has(DataComponents.CONSUMABLE)) {
            if (rented) tellRented(p); else tellSealed(p);
            p.containerMenu.sendAllDataToRemote();
        }
        return true;
    }

    /** What was put up for a special call is gone again afterwards, so nobody takes it apart. */
    private static boolean rented(ServerPlayer p, BlockPos pos) { return !p.isCreative() && CallBuilding.isAt(p.level(), pos); }

    private static void tellRented(ServerPlayer p) {
        p.sendOverlayMessage(Component.literal("🚧 This is only here for the call. No breaking or building.").withStyle(ChatFormatting.RED));
    }

    private static void tellSealed(ServerPlayer p) {
        p.sendOverlayMessage(Component.literal("🚧 No breaking or building here until this Code Zwart is cleared.").withStyle(ChatFormatting.RED));
    }

    private static void tell(ServerPlayer p, Site site) {
        p.sendOverlayMessage(Component.literal("🔒 " + site.kind.displayName + " is locked. Clear a Code Zwart here first.").withStyle(ChatFormatting.RED));
    }

    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % CHECK_TICKS != 0) return;
        LEAVING.removeIf(l -> l.site.level.getGameTime() > l.until);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!p.isAlive()) continue;
            Site site = lockedAt(p, p.blockPosition());
            if (site != null) putOutside(p, site);
            else if (p.onGround() || p.isInWater()) OUTSIDE.put(p.getUUID(), new Outside(p.level().dimension(), p.position()));
        }
        OUTSIDE.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
    }

    private static void putOutside(ServerPlayer p, Site site) {
        ServerLevel level = p.level();
        Outside last = OUTSIDE.get(p.getUUID());
        BlockPos step = site.at(site.kind.doorstep);
        Vec3 to = last != null && last.dim == level.dimension() && last.pos.distanceToSqr(p.position()) < LAST_SPOT_RANGE * LAST_SPOT_RANGE && lockedAt(p, BlockPos.containing(last.pos)) == null
                ? last.pos : doorstep(level, step);
        p.stopRiding();
        if (p.isSleeping()) p.stopSleeping();
        p.teleportTo(level, to.x, to.y, to.z, Set.of(), p.getYRot(), p.getXRot(), true);
        p.setDeltaMovement(Vec3.ZERO);
        p.syncVelocity = true;
        p.resetFallDistance();
        level.playSound(null, p.blockPosition(), SoundEvents.CHEST_LOCKED, SoundSource.PLAYERS, 1f, 0.8f);
        tell(p, site);
    }

    /** In front of the door; higher up if a hill or a player has filled that spot. */
    private static Vec3 doorstep(ServerLevel level, BlockPos step) {
        BlockPos at = step;
        for (int i = 0; i < 24 && !(level.getBlockState(at).getCollisionShape(level, at).isEmpty() && level.getBlockState(at.above()).getCollisionShape(level, at.above()).isEmpty()); i++) at = at.above();
        return Vec3.atBottomCenterOf(at);
    }
}
