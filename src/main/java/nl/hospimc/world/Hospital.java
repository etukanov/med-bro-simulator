package nl.hospimc.world;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import nl.hospimc.HospiMC;
import nl.hospimc.registry.ModItems;
import nl.hospimc.world.Rooms.Cost;
import nl.hospimc.world.Rooms.Room;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/** Hospital tiers (Praktijk → UZ) and hospital names. */
public final class Hospital {
    public enum Tier {
        PRAKTIJK("Praktijk", 0, 0, 0),
        KLINIEK("Kliniek", 6, 1000, 0, new Cost(() -> ModItems.ECTS, 12), new Cost(() -> ModItems.PATIENT_FILE, 4)),
        REGIONAAL("Regionaal Ziekenhuis", 12, 4000, 0, new Cost(() -> ModItems.ECTS, 24), new Cost(() -> ModItems.TEXTBOOK, 8),
                new Cost(() -> ModItems.PATIENT_FILE, 8)),
        /** "We merged with three other hospitals and now nobody knows who's in charge." Needs a tier-7 member. */
        ZIEKENHUISNETWERK("Ziekenhuisnetwerk", 16, 12000, 7, new Cost(() -> ModItems.ECTS, 32), new Cost(() -> ModItems.TEXTBOOK, 12),
                new Cost(() -> ModItems.PATIENT_FILE, 16), new Cost(() -> ModItems.CIRCUIT_BOARD, 4)),
        /** The top tier: only with a Professor in the house. */
        UZ("UZ", 20, 30000, 8, new Cost(() -> ModItems.RIZIV_NUMBER, 1), new Cost(() -> ModItems.PATIENT_FILE, 24),
                new Cost(() -> ModItems.ECTS, 48), new Cost(() -> ModItems.TEXTBOOK, 16));

        public final String prefix;
        public final int extraRadius;
        /** Euros, from the hospital kas first and then the wallet of the one who clicks "upgrade". */
        public final int euros;
        /** Minimum career rank tier of a member (online, or the owner): 7 = Diensthoofd / Kringvoorzitter level, 8 = Professor. */
        public final int minRankTier;
        public final Cost[] costs;

        /** Everything is paid in euros (+ items from the desk storage); there is no hospital XP. */
        Tier(String prefix, int extraRadius, int euros, int minRankTier, Cost... costs) {
            this.prefix = prefix;
            this.extraRadius = extraRadius;
            this.euros = euros;
            this.minRankTier = minRankTier;
            this.costs = costs;
        }

        public Tier next() { return ordinal() + 1 < values().length ? values()[ordinal() + 1] : null; }

        public String costText() {
            String items = Rooms.costText(costs);
            return euros > 0 ? nl.hospimc.career.Wallet.format(euros) + (items.isEmpty() ? "" : ", " + items) : items;
        }

        /** Rooms of earlier tiers must be expanded before this tier: this level (0 = just working). */
        public int roomLevelNeeded(int roomMinTier) {
            if (this == UZ && roomMinTier == 0) return 3;
            return ordinal() >= 2 && roomMinTier <= ordinal() - 2 ? 2 : 0;
        }
    }

    /** Hired staff existed up to 1.2.0. Their bonuses are part of the rooms now; the ones still around in old worlds go home in tick(). */
    public static final String STAFF_TAG = "hospimc_staff";
    private static final String OWNER_TAG = "hospimc_owner_";

    private static final Codec<Map<UUID, Integer>> INT_MAP = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.INT);
    private static final Codec<Map<UUID, String>> STR_MAP = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.STRING);
    /** Before the Ziekenhuisnetwerk existed, tiers were saved as numbers (3 was UZ). Read once, then saved by name in TIER_IDS. */
    public static final AttachmentType<Map<UUID, Integer>> TIERS = AttachmentRegistry.create(HospiMC.id("hospital_tier"), b -> b.persistent(INT_MAP).initializer(Map::of));
    public static final AttachmentType<Map<UUID, String>> TIER_IDS = AttachmentRegistry.create(HospiMC.id("hospital_tier_id"), b -> b.persistent(STR_MAP).initializer(Map::of));
    private static final Tier[] LEGACY_TIERS = {Tier.PRAKTIJK, Tier.KLINIEK, Tier.REGIONAAL, Tier.UZ};
    public static final AttachmentType<Map<UUID, String>> NAMES = AttachmentRegistry.create(HospiMC.id("hospital_name"), b -> b.persistent(STR_MAP).initializer(Map::of));

    private static MinecraftServer server;

    private Hospital() {}

    public static void setServer(MinecraftServer s) { server = s; }

    /** Loads this class at startup. Without it the saved tiers and names aren't registered yet when a world loads, and get dropped. */
    public static void init() {}

    private static <T> Map<UUID, T> get(AttachmentType<Map<UUID, T>> type) {
        if (server == null) return Map.of();
        return server.overworld().getAttachedOrElse(type, Map.of());
    }

    private static <T> void put(AttachmentType<Map<UUID, T>> type, UUID owner, T value) {
        Map<UUID, T> m = new HashMap<>(get(type));
        m.put(owner, value);
        server.overworld().setAttached(type, Map.copyOf(m));
    }

    // ── tiers and names ──

    public static Tier tier(UUID owner) {
        if (owner == null) return Tier.PRAKTIJK;
        String id = get(TIER_IDS).get(owner);
        if (id != null) for (Tier t : Tier.values()) if (t.name().equals(id)) return t;
        int t = get(TIERS).getOrDefault(owner, 0);
        return LEGACY_TIERS[Math.max(0, Math.min(t, LEGACY_TIERS.length - 1))];
    }

    /** The highest career rank tier in the hospital: the payer, online members and the owner (remembered while offline). */
    public static int topMemberTier(UUID owner, ServerPlayer payer) {
        if (owner == null || server == null) return 0;
        int best = Claims.tierOf(owner);
        if (payer != null && Claims.isMember(payer, owner)) best = Math.max(best, nl.hospimc.career.Career.rank(payer).tier);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (Claims.isMember(p, owner)) best = Math.max(best, nl.hospimc.career.Career.rank(p).tier);
        return best;
    }

    /** Why the hospital can't go up a tier, or null (no euro check). */
    public static String upgradeBlocker(UUID owner, Container storage) { return upgradeBlocker(null, owner, storage); }

    /** Why the hospital can't go up a tier, or null. p pays the euros (skipped when null). */
    public static String upgradeBlocker(ServerPlayer p, UUID owner, Container storage) {
        Tier cur = tier(owner), next = cur.next();
        if (next == null) return "Already a UZ: the top tier. There is no \"UZ Plus\". Yet.";
        String role = p == null ? null : Claims.managerBlocker(p, owner, "upgrade the hospital");
        if (role != null) return role;
        if (next.minRankTier > 0 && topMemberTier(owner, p) < next.minRankTier)
            return "A " + next.prefix + " needs a member of rank tier " + next.minRankTier + (next == Tier.UZ ? " (a Professor)" : " (Diensthoofd / Kringvoorzitter level)") + ".";
        List<String> missing = new ArrayList<>();
        for (Rooms.Room r : Rooms.Room.values())
            if (r.minTier <= cur.ordinal() && !Rooms.active(owner, r)) missing.add(r.displayName);
        if (!missing.isEmpty()) return "First build every room of this tier, working: " + String.join(", ", missing);
        List<String> low = new ArrayList<>();
        for (Rooms.Room r : Rooms.Room.values()) {
            int need = next.roomLevelNeeded(r.minTier);
            if (need > 0 && Rooms.level(owner, r) < need) low.add(r.displayName + " " + Rooms.roman(need));
        }
        if (!low.isEmpty()) return "First expand: " + String.join(", ", low) + ".";
        for (Cost c : next.costs) if (Rooms.count(storage, c.item().get()) < c.count()) return "Put " + Rooms.costText(next.costs) + " in the desk storage.";
        if (p != null && Kas.available(p, owner) < next.euros)
            return "Costs " + nl.hospimc.career.Wallet.format(next.euros) + " (" + Kas.shortText(p, owner) + ").";
        return null;
    }

    public static boolean upgrade(ServerPlayer p, UUID owner, Container storage) {
        String why = upgradeBlocker(p, owner, storage);
        if (why != null) {
            p.sendOverlayMessage(Component.literal(why).withStyle(ChatFormatting.RED));
            return false;
        }
        Tier next = tier(owner).next();
        if (!Kas.spend(p, owner, next.euros)) return false;
        for (Cost c : next.costs) Rooms.remove(storage, c.item().get(), c.count());
        put(TIER_IDS, owner, next.name());
        p.level().playSound(null, p.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1f, 1f);
        server.getPlayerList().broadcastSystemMessage(Component.literal("🏥 " + baseName(owner) + " grew into a " + next.prefix + ": " + name(owner) + "!")
                .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD), false);
        return true;
    }

    /** The name without the tier prefix: what the players chose, or the owner's name. */
    public static String baseName(UUID owner) {
        String n = get(NAMES).get(owner);
        return n != null ? n : Claims.ownerName(owner);
    }

    /** Full name with the tier as prefix, e.g. "Kliniek Sint-Jan". */
    public static String name(UUID owner) {
        return tier(owner).prefix + " " + baseName(owner);
    }

    /** Euros for a new hospital name (new signs, new letterhead, new website nobody visits). */
    public static final int RENAME_COST = 150;

    /** Why p can't give the hospital a new name, or null (no role or euro check when p is null). */
    public static String renameBlocker(UUID owner) { return renameBlocker(null, owner); }

    public static String renameBlocker(ServerPlayer p, UUID owner) {
        String role = p == null ? null : Claims.ownerBlocker(p, owner, "rename the hospital");
        if (role != null) return role;
        if (p != null && nl.hospimc.career.Wallet.balance(p) < RENAME_COST)
            return "A new name costs " + nl.hospimc.career.Wallet.format(RENAME_COST) + " (you have " + nl.hospimc.career.Wallet.format(nl.hospimc.career.Wallet.balance(p)) + "). Signs aren't free.";
        return null;
    }

    public static boolean renamePaid(ServerPlayer p, UUID owner, String name) {
        String why = renameBlocker(p, owner);
        if (why != null) {
            p.sendOverlayMessage(Component.literal(why).withStyle(ChatFormatting.RED));
            return false;
        }
        if (!nl.hospimc.career.Wallet.spend(p, RENAME_COST)) return false;
        rename(owner, name);
        Component msg = Component.literal("🏥 " + p.getPlainTextName() + " renamed the hospital to " + name(owner) + " (-" + nl.hospimc.career.Wallet.format(RENAME_COST) + ").").withStyle(ChatFormatting.GREEN);
        for (ServerPlayer o : server.getPlayerList().getPlayers()) if (Claims.isMember(o, owner)) o.sendSystemMessage(msg);
        return true;
    }

    public static void rename(UUID owner, String name) {
        String clean = name.strip();
        if (clean.length() > 32) clean = clean.substring(0, 32);
        if (!clean.isEmpty()) put(NAMES, owner, clean);
    }

    /**
     * Admin: wipes owner's hospital for good: desk binding, area, members, roles, tier, name, rooms, kas and its running call.
     * Every block and item stays where it is, the desk storage included; the desk is a fresh one again.
     */
    public static void reset(UUID owner) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (Claims.isMember(p, owner)) nl.hospimc.ui.Dossier.close(p);
        Calls.forget(owner);
        GlobalPos core = Claims.coreOf(owner);
        ServerLevel at = core == null ? null : server.getLevel(core.dimension());
        if (at != null) Receptionist.remove(at, core.pos());
        for (ServerLevel level : server.getAllLevels()) Doctors.removeAll(level, owner);
        Claims.forget(owner);
        Rooms.forget(owner);
        HospitalSettings.forget(owner);
        Kas.forget(owner);
        MugRide.forget(server, owner);
        drop(TIERS, owner);
        drop(TIER_IDS, owner);
        drop(NAMES, owner);
    }

    private static <T> void drop(AttachmentType<Map<UUID, T>> type, UUID owner) {
        Map<UUID, T> m = new HashMap<>(get(type));
        if (m.remove(owner) != null) server.overworld().setAttached(type, Map.copyOf(m));
    }

    private static UUID ownerTag(Entity e) {
        for (String t : e.entityTags()) if (t.startsWith(OWNER_TAG)) {
            try { return UUID.fromString(t.substring(OWNER_TAG.length())); } catch (IllegalArgumentException ex) { return null; }
        }
        return null;
    }

    private static final Map<UUID, Long> RADIOLOGY_WARNED = new HashMap<>();

    public static void clear() { RADIOLOGY_WARNED.clear(); }

    /** Radiology: intruders in a base with a working MRI scanner glow, and members are warned (once a minute per intruder). */
    private static void radiology(MinecraftServer s) {
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            if (p.isCreative() || p.isSpectator()) continue;
            UUID owner = Claims.ownerAt(p.level(), p.blockPosition());
            if (owner == null || Claims.isMember(p, owner) || !Rooms.active(owner, Rooms.Room.RADIOLOGY)) continue;
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.GLOWING, 60, 0, true, false));
            if (Rooms.level(owner, Rooms.Room.RADIOLOGY) >= 3 && !HospitalSettings.on(owner, HospitalSettings.Switch.RADIOLOGY_GLOW_ONLY)) {
                p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 0, true, false));
                p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0, true, false));
            }
            long now = s.getTickCount();
            Long last = RADIOLOGY_WARNED.get(p.getUUID());
            if (last != null && now - last < 1200) continue;
            RADIOLOGY_WARNED.put(p.getUUID(), now);
            Component msg = Component.literal("☢ Radiology Dept.: " + p.getName().getString() + " is inside " + name(owner) + "!").withStyle(ChatFormatting.RED);
            for (ServerPlayer o : s.getPlayerList().getPlayers()) if (Claims.isMember(o, owner)) o.sendSystemMessage(msg);
        }
    }

    /** Waiting Room II: "take a number first". Intruders in the base are slowed. */
    private static void waitingRoom(MinecraftServer s) {
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            if (p.isCreative() || p.isSpectator()) continue;
            UUID owner = Claims.ownerAt(p.level(), p.blockPosition());
            if (owner == null || Claims.isMember(p, owner) || Rooms.working(owner, Room.WAITING_ROOM) < 2
                    || HospitalSettings.on(owner, HospitalSettings.Switch.RADIOLOGY_GLOW_ONLY)) continue;
            if (!p.hasEffect(MobEffects.SLOWNESS)) p.sendOverlayMessage(Component.literal("🎫 Take a number and wait your turn. Now serving: 4. You have: 87.").withStyle(ChatFormatting.RED));
            p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 0, true, false));
        }
    }

    /** Every 2 seconds: what the rooms do to intruders and members, and staff hired before 1.3.0 goes home. */
    public static void tick(MinecraftServer s) {
        if (s.getTickCount() % 40 != 0) return;
        radiology(s);
        waitingRoom(s);
        for (ServerLevel level : s.getAllLevels()) {
            List<Entity> retired = new ArrayList<>(), pharmacists = new ArrayList<>();
            for (Entity e : level.getAllEntities()) {
                if (e.entityTags().contains(STAFF_TAG)) retired.add(e);
                else if (e.entityTags().contains(Doctors.Role.APOTHEKER.tag())) pharmacists.add(e);
            }
            for (Entity e : retired) {
                UUID owner = ownerTag(e);
                Component msg = Component.literal("👋 Your " + e.getName().getString() + " has left: hired staff no longer exists, their work is now part of your rooms at level II.").withStyle(ChatFormatting.YELLOW);
                if (owner != null) for (ServerPlayer p : s.getPlayerList().getPlayers()) if (Claims.isMember(p, owner)) p.sendSystemMessage(msg);
                e.discard();
            }
            for (Entity e : pharmacists) Doctors.heal(level, e);
        }
    }
}
