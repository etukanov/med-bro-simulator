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

    /** Last known career rank (Rank id) by lower-case player name, so the Members tab can show offline colleagues too. */
    private static final Codec<Map<String, String>> RANK_CODEC = Codec.unboundedMap(Codec.STRING, Codec.STRING);
    public static final AttachmentType<Map<String, String>> KNOWN_RANKS = AttachmentRegistry.create(
            HospiMC.id("known_ranks"), b -> b.persistent(RANK_CODEC).initializer(Map::of));

    /**
     * Hospital id → its Hoofdgeneesheer. A hospital's id (the "owner" key in every other hospital map, archive, NPC tag
     * and packed desk) is the UUID of the player who founded it and never changes. An entry exists only when that isn't
     * the owner: after a handover, or when a player whose UUID is already taken as an id opens a new praktijk.
     */
    private static final Codec<Map<UUID, UUID>> OWNER_CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, UUIDUtil.STRING_CODEC);
    public static final AttachmentType<Map<UUID, UUID>> OWNERS = AttachmentRegistry.create(
            HospiMC.id("hospital_owners"), b -> b.persistent(OWNER_CODEC).initializer(Map::of));

    private static MinecraftServer server;

    private Claims() {}

    public static void init() {
        net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents.JOIN.register(Claims::rememberRank);
    }

    /** Saves p's current rank for the Members tab (only writes when it changed). */
    public static void rememberRank(ServerPlayer p) {
        if (server == null) return;
        String key = p.getPlainTextName().toLowerCase(java.util.Locale.ROOT), rank = Career.rank(p).name();
        Map<String, String> m = server.overworld().getAttachedOrElse(KNOWN_RANKS, Map.of());
        if (rank.equals(m.get(key))) return;
        Map<String, String> n = new HashMap<>(m);
        n.put(key, rank);
        server.overworld().setAttached(KNOWN_RANKS, Map.copyOf(n));
    }

    /** Last known rank id of a player by name, or null. */
    public static String knownRank(String name) {
        if (server == null) return null;
        return server.overworld().getAttachedOrElse(KNOWN_RANKS, Map.of()).get(name.toLowerCase(java.util.Locale.ROOT));
    }

    /**
     * Hospital membership: owner → the members they invited (/medbro hospital invite). The owner is not in the list.
     * An entry exists from the moment the praktijk is opened, so a packed-up hospital keeps its members.
     */
    private static final Codec<Map<UUID, java.util.List<UUID>>> MEMBER_CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, UUIDUtil.STRING_CODEC.listOf());
    public static final AttachmentType<Map<UUID, java.util.List<UUID>>> MEMBERS = AttachmentRegistry.create(
            HospiMC.id("hospital_members"), b -> b.persistent(MEMBER_CODEC).initializer(Map::of));

    private static Map<UUID, java.util.List<UUID>> memberMap() {
        if (server == null) return Map.of();
        return server.overworld().getAttachedOrElse(MEMBERS, Map.of());
    }

    private static void saveMembers(Map<UUID, java.util.List<UUID>> m) {
        Map<UUID, java.util.List<UUID>> copy = new HashMap<>();
        m.forEach((k, v) -> copy.put(k, java.util.List.copyOf(v)));
        server.overworld().setAttached(MEMBERS, Map.copyOf(copy));
    }

    private static Map<UUID, UUID> owners() {
        return server == null ? Map.of() : server.overworld().getAttachedOrElse(OWNERS, Map.of());
    }

    private static void setOwner(UUID hospital, UUID owner) {
        Map<UUID, UUID> m = new HashMap<>(owners());
        if (hospital.equals(owner)) m.remove(hospital);
        else m.put(hospital, owner);
        server.overworld().setAttached(OWNERS, Map.copyOf(m));
    }

    /** True if there is a hospital with this id (desk placed or packed up). */
    public static boolean exists(UUID hospital) {
        return memberMap().containsKey(hospital) || all().containsKey(hospital);
    }

    /** The Hoofdgeneesheer of a hospital. */
    public static UUID ownerOf(UUID hospital) {
        return hospital == null ? null : owners().getOrDefault(hospital, hospital);
    }

    /** The id of the hospital this player owns, or null. */
    public static UUID ownedBy(UUID player) {
        for (Map.Entry<UUID, UUID> e : owners().entrySet()) if (e.getValue().equals(player)) return e.getKey();
        return exists(player) && ownerOf(player).equals(player) ? player : null;
    }

    /** The id a new hospital of this player gets: their own UUID, unless a hospital they handed over still uses it. */
    public static UUID newHospitalId(UUID player) {
        return exists(player) ? UUID.randomUUID() : player;
    }

    /** True if this player owns a hospital (desk placed or packed up). */
    public static boolean ownsHospital(UUID player) {
        return ownedBy(player) != null;
    }

    /**
     * Makes someone else the Hoofdgeneesheer. The old owner stays on as Ziekenhuismanager. The hospital keeps its id, so
     * its tier, rooms, archives, calls and packed desk all come along.
     */
    public static void handOver(UUID hospital, UUID to) {
        UUID from = ownerOf(hospital);
        if (from.equals(to)) return;
        removeMember(hospital, to);
        setOwner(hospital, to);
        addMember(hospital, from);
        setManager(hospital, from, true);
        ServerPlayer p = server.getPlayerList().getPlayer(to);
        if (p != null) {
            rememberRank(p);
            rememberTier(p);
        }
    }

    /** The invited members of a hospital (owner excluded). */
    public static java.util.List<UUID> members(UUID owner) {
        return memberMap().getOrDefault(owner, java.util.List.of());
    }

    /** Registers a new hospital (no members yet), or does nothing if it exists. */
    public static void found(UUID hospital, UUID owner) {
        if (memberMap().containsKey(hospital)) return;
        Map<UUID, java.util.List<UUID>> m = new HashMap<>(memberMap());
        m.put(hospital, java.util.List.of());
        saveMembers(m);
        setOwner(hospital, owner);
    }

    /** The hospital is gone for good: its desk is nobody's, the area is unprotected and everyone is out of a job. */
    static void forget(UUID owner) {
        for (UUID id : everyone(owner)) nl.hospimc.helper.Helpers.leftHospital(id);
        Map<UUID, GlobalPos> cores = new HashMap<>(all());
        if (cores.remove(owner) != null) save(cores);
        Map<UUID, java.util.List<UUID>> m = new HashMap<>(memberMap());
        if (m.remove(owner) != null) saveMembers(m);
        Map<UUID, java.util.List<UUID>> managers = new HashMap<>(server.overworld().getAttachedOrElse(MANAGERS, Map.of()));
        if (managers.remove(owner) != null) server.overworld().setAttached(MANAGERS, Map.copyOf(managers));
        setOwner(owner, owner);   // drops the entry of a hospital that was handed over
    }

    /** Adds a member to owner's hospital. */
    public static void addMember(UUID owner, UUID member) {
        Map<UUID, java.util.List<UUID>> m = new HashMap<>(memberMap());
        java.util.List<UUID> l = new java.util.ArrayList<>(m.getOrDefault(owner, java.util.List.of()));
        if (!l.contains(member)) l.add(member);
        m.put(owner, l);
        saveMembers(m);
    }

    /** Removes a member from owner's hospital. Returns false if they weren't one. */
    public static boolean removeMember(UUID owner, UUID member) {
        Map<UUID, java.util.List<UUID>> m = new HashMap<>(memberMap());
        java.util.List<UUID> l = new java.util.ArrayList<>(m.getOrDefault(owner, java.util.List.of()));
        if (!l.remove(member)) return false;
        m.put(owner, l);
        saveMembers(m);
        setManager(owner, member, false);   // whoever comes back later starts as Arts again
        return true;
    }

    // ── roles ──

    /** Owner → the members who are Ziekenhuismanager. The owner is Hoofdgeneesheer and everyone else is Arts, so those aren't saved. */
    public static final AttachmentType<Map<UUID, java.util.List<UUID>>> MANAGERS = AttachmentRegistry.create(
            HospiMC.id("hospital_managers"), b -> b.persistent(MEMBER_CODEC).initializer(Map::of));

    /** This player's role in owner's hospital, or null if they don't work there. */
    public static Role role(UUID owner, UUID player) {
        if (owner == null || player == null || server == null) return null;
        if (ownerOf(owner).equals(player)) return Role.HOOFDGENEESHEER;
        if (!members(owner).contains(player)) return null;
        return server.overworld().getAttachedOrElse(MANAGERS, Map.of()).getOrDefault(owner, java.util.List.of()).contains(player)
                ? Role.ZIEKENHUISMANAGER : Role.ARTS;
    }

    /** May this player buy upgrades and invite people for owner's hospital? */
    public static boolean manages(UUID owner, UUID player) {
        Role r = role(owner, player);
        return r != null && r.manages();
    }

    /** Makes a member Ziekenhuismanager, or Arts again. */
    public static void setManager(UUID owner, UUID member, boolean manager) {
        Map<UUID, java.util.List<UUID>> m = new HashMap<>(server.overworld().getAttachedOrElse(MANAGERS, Map.of()));
        java.util.List<UUID> l = new java.util.ArrayList<>(m.getOrDefault(owner, java.util.List.of()));
        if (manager == l.contains(member)) return;
        if (manager) l.add(member);
        else l.remove(member);
        if (l.isEmpty()) m.remove(owner);
        else m.put(owner, java.util.List.copyOf(l));
        server.overworld().setAttached(MANAGERS, Map.copyOf(m));
    }

    /** Why p may not do something that takes a Ziekenhuismanager, or null if they may. what: "buy upgrades". */
    public static String managerBlocker(ServerPlayer p, UUID owner, String what) {
        return manages(owner, p.getUUID()) ? null : "You need to be Ziekenhuismanager or Hoofdgeneesheer to " + what + ". Ask " + ownerName(owner) + " for the role.";
    }

    /** Why p may not do something only the owner may, or null if they may. */
    public static String ownerBlocker(ServerPlayer p, UUID owner, String what) {
        return p.getUUID().equals(ownerOf(owner)) ? null : "Only the Hoofdgeneesheer (" + ownerName(owner) + ") can " + what + ".";
    }

    /** Everyone in the hospital, online or not: the owner first, then the managers, then the Artsen, each A-Z. */
    public static java.util.List<UUID> everyone(UUID owner) {
        java.util.List<UUID> out = new java.util.ArrayList<>();
        if (server == null || owner == null) return out;
        out.addAll(members(owner));
        out.sort(java.util.Comparator.comparing((UUID m) -> role(owner, m)).reversed()
                .thenComparing(Claims::playerName, String.CASE_INSENSITIVE_ORDER));
        out.addFirst(ownerOf(owner));
        return out;
    }

    /**
     * One-time upgrade for worlds from before invites: hospitals without a member list get the owner's vanilla
     * /team mates as members, so nobody is locked out of their own hospital.
     */
    private static void migrateTeams() {
        Map<UUID, java.util.List<UUID>> m = new HashMap<>(memberMap());
        boolean changed = false;
        for (UUID owner : all().keySet()) {
            if (m.containsKey(owner)) continue;
            java.util.List<UUID> list = new java.util.ArrayList<>();
            var team = server.getScoreboard().getPlayersTeam(ownerName(owner));
            if (team != null) for (String name : team.getPlayers()) {
                var prof = server.services().nameToIdCache().get(name);
                if (prof.isPresent() && !prof.get().id().equals(owner)) list.add(prof.get().id());
            }
            m.put(owner, list);
            changed = true;
        }
        if (changed) saveMembers(m);
    }

    public static void setServer(MinecraftServer s) {
        server = s;
        if (s != null) try { migrateTeams(); } catch (RuntimeException e) { HospiMC.LOGGER.warn("Couldn't migrate hospital teams", e); }
    }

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

    /** The career tier of a hospital's owner, remembered while they are offline. */
    public static int tierOf(UUID hospital) {
        UUID owner = ownerOf(hospital);
        if (server != null && owner != null) {
            ServerPlayer p = server.getPlayerList().getPlayer(owner);
            if (p != null) return Career.rank(p).tier;
            Map<UUID, Integer> t = server.overworld().getAttached(TIERS);
            if (t != null && t.containsKey(owner)) return t.get(owner);
            // They never had a desk of their own (the hospital was handed to them while they were offline).
            Rank known = Rank.byId(knownRank(playerName(owner)));
            if (known != null) return known.tier;
        }
        return 0;
    }

    public static void rememberTier(ServerPlayer p) {
        if (server == null) return;
        Map<UUID, Integer> t = new HashMap<>(server.overworld().getAttachedOrElse(TIERS, Map.of()));
        t.put(p.getUUID(), Career.rank(p).tier);
        server.overworld().setAttached(TIERS, Map.copyOf(t));
    }

    /** The square around the desk, without annexes: half its side. Grows with the tier and the Waiting Room. */
    public static int radius(UUID owner) {
        return Config.get().claimBaseRadius + Hospital.tier(owner).extraRadius
                + 4 * Rooms.working(owner, Rooms.Room.WAITING_ROOM);
    }

    /** All the grounds of a hospital: the square around the desk first, then its connected annexes. Empty while the desk is packed up. */
    public static java.util.List<Area> areas(UUID hospital) {
        GlobalPos core = hospital == null ? null : coreOf(hospital);
        return core == null ? java.util.List.of() : areasAt(hospital, core.dimension(), core.pos());
    }

    /** The grounds this hospital has, or would have, with its desk at pos. */
    public static java.util.List<Area> areasAt(UUID hospital, net.minecraft.resources.ResourceKey<Level> dim, BlockPos pos) {
        java.util.List<Area> out = new java.util.ArrayList<>();
        out.add(Area.around(pos, radius(hospital)));
        Annexes.connect(hospital, dim, out);
        return out;
    }

    /** "89×89", or "89×89 + 2 annexes". */
    public static String sizeText(UUID hospital) {
        int side = 2 * radius(hospital) + 1, annexes = areas(hospital).size() - 1;
        return side + "×" + side + (annexes > 0 ? " + " + annexes + (annexes == 1 ? " annex" : " annexes") : "");
    }

    /** The hospital a player belongs to: their own, else the one that invited them. Null if none. */
    public static UUID hospitalOf(ServerPlayer p) {
        return hospitalOf(p.getUUID());
    }

    public static UUID hospitalOf(UUID player) {
        UUID own = ownedBy(player);
        if (own != null) return own;
        for (Map.Entry<UUID, java.util.List<UUID>> e : memberMap().entrySet()) if (e.getValue().contains(player)) return e.getKey();
        return null;
    }

    /** Both players work in the same hospital (used to make colleagues allies for heals, buffs and friendly fire). */
    public static boolean colleagues(UUID a, UUID b) {
        if (server == null || a.equals(b)) return false;
        UUID h = hospitalOf(a);
        return h != null && h.equals(hospitalOf(b));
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

    /** Owner of the claim that covers this position, or null. Claims are square columns (full height), one around the desk and one per annex. */
    public static UUID ownerAt(Level level, BlockPos pos) {
        for (Map.Entry<UUID, GlobalPos> e : all().entrySet()) {
            GlobalPos c = e.getValue();
            if (!c.dimension().equals(level.dimension())) continue;
            int r = radius(e.getKey());
            if (Math.abs(c.pos().getX() - pos.getX()) <= r && Math.abs(c.pos().getZ() - pos.getZ()) <= r) return e.getKey();
        }
        // Then the annexes: where a hospital grew over somebody's annex, the square around the desk wins.
        for (UUID hospital : Annexes.all().keySet()) {
            GlobalPos c = coreOf(hospital);
            if (c == null || !c.dimension().equals(level.dimension())) continue;
            for (Area a : areas(hospital)) if (a.contains(pos.getX(), pos.getZ())) return hospital;
        }
        return null;
    }

    /** Owner of the desk at exactly this position, or null. */
    public static UUID ownerOfCore(Level level, BlockPos pos) {
        GlobalPos g = GlobalPos.of(level.dimension(), pos);
        for (Map.Entry<UUID, GlobalPos> e : all().entrySet()) if (e.getValue().equals(g)) return e.getKey();
        return null;
    }

    /** The hospital whose grounds these areas would overlap or touch, or null. */
    public static UUID overlaps(Level level, java.util.List<Area> grounds, UUID self) {
        for (Map.Entry<UUID, GlobalPos> e : all().entrySet()) {
            if (e.getKey().equals(self) || !e.getValue().dimension().equals(level.dimension())) continue;
            for (Area theirs : areas(e.getKey())) for (Area a : grounds) if (a.tooClose(theirs)) return e.getKey();
        }
        return null;
    }

    /** The owner, or a member they invited (/medbro hospital invite), counts as a member of the base. */
    public static boolean isMember(ServerPlayer p, UUID owner) {
        if (owner == null) return false;
        return p.getUUID().equals(ownerOf(owner)) || members(owner).contains(p.getUUID());
    }

    /** True if a player may build/break/use blocks at pos. */
    public static boolean mayEdit(Player player, Level level, BlockPos pos) {
        if (!Config.get().protectBases || !(player instanceof ServerPlayer sp)) return true;
        if (sp.isCreative() && sp.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)) return true;
        UUID owner = ownerAt(level, pos);
        return owner == null || isMember(sp, owner);
    }

    /** Inside some hospital's border, with base protection on, or in a Code Zwart building that isn't cleared: nothing may blow up or burn down here. */
    public static boolean isProtected(Level level, BlockPos pos) {
        return Config.get().protectBases && ownerAt(level, pos) != null || level instanceof ServerLevel sl && SiteLock.isSealed(sl, pos);
    }

    public static boolean isInOwnClaim(ServerPlayer p) {
        UUID owner = ownerAt(p.level(), p.blockPosition());
        return owner != null && p.getUUID().equals(ownerOf(owner));
    }

    /** Every 2 seconds: members inside their base get regeneration; the owner also gets resistance. */
    public static void tick(MinecraftServer s) {
        if (s.getTickCount() % 40 != 0) return;
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            UUID owner = ownerAt(p.level(), p.blockPosition());
            if (owner == null || !isMember(p, owner)) continue;
            int or = Rooms.working(owner, Rooms.Room.OPERATING_ROOM);
            int regen = Math.min(2, or);
            p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, regen, true, false, true));
            if (ownerOf(owner).equals(p.getUUID()) || or >= 2) p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 60, 0, true, false, true));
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

    /** The name of a hospital's owner. For anyone else use {@link #playerName}. */
    public static String ownerName(UUID hospital) {
        return playerName(ownerOf(hospital));
    }

    /** A player's name, online or not. */
    public static String playerName(UUID player) {
        if (server == null) return "?";
        ServerPlayer p = server.getPlayerList().getPlayer(player);
        if (p != null) return p.getPlainTextName();
        return server.services().nameToIdCache().get(player).map(n -> n.name()).orElse("unknown");
    }
}
