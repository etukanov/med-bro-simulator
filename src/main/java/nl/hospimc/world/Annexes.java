package nl.hospimc.world;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import nl.hospimc.Config;
import nl.hospimc.HospiMC;
import nl.hospimc.career.Career;
import nl.hospimc.career.Wallet;
import nl.hospimc.registry.ModBlocks;
import nl.hospimc.registry.ModItems;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Annexes: a UZ buys a Bouwvergunning (building permit) and places it, and the square around it joins the hospital's
 * grounds. That square has to border the grounds; an annex may border another annex. One that lost its connection
 * (the annex in between is gone, or the desk moved away) does nothing until it is connected again.
 */
public final class Annexes {
    private static final Codec<Map<UUID, List<GlobalPos>>> POST_CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, GlobalPos.CODEC.listOf());
    /** Hospital id → its placed permits. */
    public static final AttachmentType<Map<UUID, List<GlobalPos>>> POSTS = AttachmentRegistry.create(
            HospiMC.id("hospital_annexes"), b -> b.persistent(POST_CODEC).initializer(Map::of));
    /** Hospital id → how many permits it bought. That many can stand at once, so a spare block is worth nothing. */
    public static final AttachmentType<Map<UUID, Integer>> BOUGHT = AttachmentRegistry.create(
            HospiMC.id("hospital_permits"), b -> b.persistent(Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.INT)).initializer(Map::of));

    private static MinecraftServer server;

    private Annexes() {}

    /** Makes sure the attachment types are registered. */
    public static void init() {}

    public static void setServer(MinecraftServer s) { server = s; }

    static Map<UUID, List<GlobalPos>> all() { return server == null ? Map.of() : server.overworld().getAttachedOrElse(POSTS, Map.of()); }

    /** The placed permits of a hospital, connected or not. */
    public static List<GlobalPos> posts(UUID hospital) { return hospital == null ? List.of() : all().getOrDefault(hospital, List.of()); }

    private static void setPosts(UUID hospital, List<GlobalPos> posts) {
        Map<UUID, List<GlobalPos>> m = new HashMap<>(all());
        if (posts.isEmpty()) m.remove(hospital);
        else m.put(hospital, List.copyOf(posts));
        server.overworld().setAttached(POSTS, Map.copyOf(m));
    }

    public static int bought(UUID hospital) {
        return server == null || hospital == null ? 0 : server.overworld().getAttachedOrElse(BOUGHT, Map.of()).getOrDefault(hospital, 0);
    }

    private static void setBought(UUID hospital, int n) {
        Map<UUID, Integer> m = new HashMap<>(server.overworld().getAttachedOrElse(BOUGHT, Map.of()));
        if (n <= 0) m.remove(hospital);
        else m.put(hospital, n);
        server.overworld().setAttached(BOUGHT, Map.copyOf(m));
    }

    public static int max() { return Math.max(0, Config.get().annexMax); }

    public static int radius() { return Math.max(1, Config.get().annexRadius); }

    /** "65×65" */
    public static String size() { return (2 * radius() + 1) + "×" + (2 * radius() + 1); }

    /** Euros for the next permit when a hospital has bought this many: every one costs €1.000 more than the last. */
    public static int price(int bought) { return 5000 + 1000 * bought; }

    /** Adds the annexes that are connected to these grounds, directly or through each other. */
    static void connect(UUID hospital, ResourceKey<Level> dim, List<Area> grounds) {
        List<Area> left = new ArrayList<>();
        for (GlobalPos p : posts(hospital)) if (p.dimension().equals(dim)) left.add(Area.around(p.pos(), radius()));
        boolean more = true;
        while (more && !left.isEmpty()) more = left.removeIf(a -> {
            for (Area g : grounds) if (a.borders(g)) return grounds.add(a);
            return false;
        });
    }

    // ── buying ──

    /** Why p can't buy the next permit, or null. No role and euro check when p is null. */
    public static String buyBlocker(ServerPlayer p, UUID hospital) {
        if (Hospital.tier(hospital) != Hospital.Tier.UZ) return "Only a UZ gets a building permit.";
        String role = p == null ? null : Claims.managerBlocker(p, hospital, "buy a building permit");
        if (role != null) return role;
        if (bought(hospital) >= max()) return "The gemeente says " + max() + " annexes is enough.";
        int euros = price(bought(hospital));
        if (p != null && Kas.available(p, hospital) < euros) return "Costs " + Wallet.format(euros) + " (" + Kas.shortText(p, hospital) + ").";
        return null;
    }

    /** Buys the next permit; the block goes into the desk storage. */
    public static boolean buy(ServerPlayer p, UUID hospital) {
        String why = buyBlocker(p, hospital);
        if (why != null) {
            p.sendOverlayMessage(Component.literal(why).withStyle(ChatFormatting.RED));
            return false;
        }
        if (!Kas.spend(p, hospital, price(bought(hospital)))) return false;
        setBought(hospital, bought(hospital) + 1);
        Rooms.deliver(hospital, new ItemStack(ModItems.BOUWVERGUNNING));
        HospitalSettings.tellMembers(hospital, Component.literal("🏗 " + p.getPlainTextName() + " bought Bouwvergunning " + bought(hospital) + "/" + max()
                + ". It's in the desk storage: place it at the edge of your border.").withStyle(ChatFormatting.GREEN));
        return true;
    }

    /** A bought permit is neither placed, nor in the storage, nor in p's pockets. */
    public static boolean missing(ServerPlayer p, UUID hospital, Container storage) {
        return storage != null && bought(hospital) > posts(hospital).size() + Rooms.count(storage, ModItems.BOUWVERGUNNING) + Career.countItem(p, ModItems.BOUWVERGUNNING);
    }

    // ── placing and breaking ──

    /** Why p can't place a permit here, or null. */
    public static String placeBlocker(ServerPlayer p, ServerLevel level, BlockPos pos) {
        UUID h = Claims.hospitalOf(p);
        if (h == null) return "You need a hospital before you can expand one.";
        if (Hospital.tier(h) != Hospital.Tier.UZ) return "Only a UZ gets a building permit. " + Hospital.name(h) + " isn't one yet.";
        String role = Claims.managerBlocker(p, h, "build an annex");
        if (role != null) return role;
        GlobalPos core = Claims.coreOf(h);
        if (core == null) return "Unpack your Reception Desk first.";
        if (!core.dimension().equals(level.dimension())) return "Your hospital isn't in this dimension.";
        int placed = posts(h).size();
        if (placed >= max()) return "The gemeente says " + max() + " annexes is enough.";
        if (placed >= bought(h) && !p.isCreative()) return "This permit isn't in your hospital's name. Buy one at your Reception Desk.";
        List<Area> grounds = Claims.areas(h);
        Area area = Area.around(pos, radius());
        int far = grounds.stream().mapToInt(area::distance).min().orElse(0);
        if (far > 0) return "An annex must border your hospital. Place it " + far + (far == 1 ? " block" : " blocks") + " closer.";
        if (area.blocksOutside(grounds) == 0) return "All of this is yours already. Place it closer to the edge.";
        UUID clash = Claims.overlaps(level, List.of(area), h);
        if (clash != null) return "Too close to " + Claims.baseName(clash) + ". They filed an objection.";
        return null;
    }

    /** A permit was placed (placeBlocker said yes): its annex opens. */
    public static void place(ServerPlayer p, ServerLevel level, BlockPos pos) {
        UUID h = Claims.hospitalOf(p);
        int extra = Area.around(pos, radius()).blocksOutside(Claims.areas(h));
        List<GlobalPos> posts = new ArrayList<>(posts(h));
        posts.add(GlobalPos.of(level.dimension(), pos.immutable()));
        setPosts(h, posts);
        if (bought(h) < posts.size()) setBought(h, posts.size());   // from the creative inventory
        level.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1f, 1.2f);
        HospitalSettings.tellMembers(h, Component.literal("🏗 " + p.getPlainTextName() + " opened an annex at " + pos.toShortString() + ": " + extra
                + " m² of extra hospital (" + posts.size() + "/" + max() + ").").withStyle(ChatFormatting.GREEN));
        Border.show(p, h);
    }

    /** The hospital this placed permit belongs to, or null. */
    public static UUID ownerOfPost(Level level, BlockPos pos) {
        GlobalPos at = GlobalPos.of(level.dimension(), pos);
        for (Map.Entry<UUID, List<GlobalPos>> e : all().entrySet()) if (e.getValue().contains(at)) return e.getKey();
        return null;
    }

    /** Is the annex of this permit part of the hospital's grounds right now? */
    public static boolean connected(UUID hospital, BlockPos post) { return Claims.areas(hospital).contains(Area.around(post, radius())); }

    /** The permit at pos is gone, and its annex with it. */
    public static void removed(Level level, BlockPos pos) {
        UUID h = ownerOfPost(level, pos);
        if (h == null) return;
        int before = Claims.areas(h).size();
        boolean counted = connected(h, pos);
        List<GlobalPos> posts = new ArrayList<>(posts(h));
        posts.remove(GlobalPos.of(level.dimension(), pos));
        setPosts(h, posts);
        int cutOff = before - Claims.areas(h).size() - (counted ? 1 : 0);
        HospitalSettings.tellMembers(h, Component.literal("🏗 The Bouwvergunning at " + pos.toShortString() + " is gone, and so is its annex."
                + (cutOff > 0 ? " " + (cutOff == 1 ? "Another annex" : cutOff + " other annexes") + " behind it lost the connection and is no longer protected!" : ""))
                .withStyle(cutOff > 0 ? ChatFormatting.RED : ChatFormatting.GOLD));
    }

    /** Every 5 seconds: forget permits that vanished without being broken (e.g. a /fill). */
    public static void tick(MinecraftServer s) {
        if (s.getTickCount() % 100 != 0) return;
        for (List<GlobalPos> posts : List.copyOf(all().values())) for (GlobalPos p : posts) {
            ServerLevel level = s.getLevel(p.dimension());
            if (level != null && level.isLoaded(p.pos()) && !level.getBlockState(p.pos()).is(ModBlocks.BOUWVERGUNNING)) removed(level, p.pos());
        }
    }

    /** The hospital is gone for good. */
    static void forget(UUID hospital) {
        setPosts(hospital, List.of());
        setBought(hospital, 0);
    }
}
