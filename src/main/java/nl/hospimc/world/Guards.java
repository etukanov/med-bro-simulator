package nl.hospimc.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Registry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import nl.hospimc.Config;
import nl.hospimc.HospiMC;
import nl.hospimc.career.Wallet;
import nl.hospimc.command.HospitalCommand;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Bewakingsagenten: hired once at the Reception Desk (kas first), they patrol inside the hospital's border and fight monsters
 * and outsiders there. One who dies is back the next in-game day. An outsider gets a warning first, and
 * {@link #GRACE_TICKS} to leave; whoever hurts staff or a guard doesn't. Players with an open invite are left alone.
 * What counts is the saved list of contracts; the {@link GuardEntity} comes and goes with the chunk of the desk.
 */
public final class Guards {
    /** What the first, second and third guard cost. */
    private static final int[] PRICES = {500, 1500, 4000};
    private static final List<String> NAMES = List.of("Ronny", "Freddy", "Marina", "Kevin", "Nancy", "Rudy");
    public static final int GRACE_TICKS = 200;
    /** How long an outsider who left, or who stopped hitting people, is still remembered. */
    private static final int REMEMBER_TICKS = 1200;

    /** backOn: the in-game day they are back at work, after they died. */
    public record Guard(String name, long backOn) {
        static final Codec<Guard> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("name").forGetter(Guard::name), Codec.LONG.fieldOf("back_on").forGetter(Guard::backOn)).apply(i, Guard::new));

        public String title() { return "Bewakingsagent " + name; }
    }

    private static final Codec<Map<UUID, List<Guard>>> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Guard.CODEC.listOf());
    public static final AttachmentType<Map<UUID, List<Guard>>> DATA = AttachmentRegistry.create(
            HospiMC.id("hospital_guards"), b -> b.persistent(CODEC).initializer(Map::of));

    private static final ResourceKey<EntityType<?>> KEY = ResourceKey.create(Registries.ENTITY_TYPE, HospiMC.id("guard"));
    public static final EntityType<GuardEntity> GUARD = Registry.register(BuiltInRegistries.ENTITY_TYPE, KEY,
            EntityType.Builder.of(GuardEntity::new, MobCategory.MISC).sized(0.6f, 1.95f).eyeHeight(1.7f).clientTrackingRange(10).noSave().noSummon().noLootTable().build(KEY));

    private static final class Outsider {
        /** Server ticks. warned: 0 = no guard has seen them yet. */
        long seen, warned, violentUntil;
    }

    /** "hospital name" → the guard walking around now. */
    private static final Map<String, GuardEntity> ON_DUTY = new HashMap<>();
    /** "hospital player" → what the guards know about them. */
    private static final Map<String, Outsider> OUTSIDERS = new HashMap<>();
    private static MinecraftServer server;

    private Guards() {}

    public static void init() {
        FabricDefaultAttributeRegistry.register(GUARD, GuardEntity.attributes());
        ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, taken, blocked) -> {
            if (!(source.getEntity() instanceof ServerPlayer p) || victim == p || !(victim.level() instanceof ServerLevel level)) return;
            UUID h = victim instanceof GuardEntity g ? g.hospital() : victim instanceof ServerPlayer v ? Claims.ownerAt(level, v.blockPosition()) : null;
            if (h == null || Claims.isMember(p, h) || victim instanceof ServerPlayer v && !Claims.isMember(v, h)) return;
            outsider(h, p).violentUntil = server.getTickCount() + REMEMBER_TICKS;
        });
    }

    public static void setServer(MinecraftServer s) { server = s; }

    public static void clear() {
        ON_DUTY.clear();
        OUTSIDERS.clear();
    }

    // ── contracts ──

    public static List<Guard> of(UUID hospital) {
        return server == null || hospital == null ? List.of() : server.overworld().getAttachedOrElse(DATA, Map.of()).getOrDefault(hospital, List.of());
    }

    private static void save(UUID hospital, List<Guard> guards) {
        Map<UUID, List<Guard>> m = new HashMap<>(server.overworld().getAttachedOrElse(DATA, Map.of()));
        if (guards.isEmpty()) m.remove(hospital);
        else m.put(hospital, List.copyOf(guards));
        server.overworld().setAttached(DATA, Map.copyOf(m));
    }

    public static int maxSlots() { return PRICES.length; }

    /** The hospital needs to be at least this big for guard number slot (from 0). */
    public static Hospital.Tier tierFor(int slot) {
        return slot == 0 ? Hospital.Tier.PRAKTIJK : slot == 1 ? Hospital.Tier.REGIONAAL : Hospital.Tier.UZ;
    }

    public static int price(int slot) { return PRICES[slot]; }

    public static boolean working(Guard g) { return server != null && g.backOn <= DayLength.dayNumber(server.overworld()); }

    /** Why p can't hire one more guard, or null. */
    public static String hireBlocker(ServerPlayer p, UUID hospital) {
        String role = Claims.managerBlocker(p, hospital, "hire guards");
        if (role != null) return role;
        int slot = of(hospital).size();
        if (slot >= PRICES.length) return "Three guards is the maximum. This is a hospital, not Zaventem.";
        if (Hospital.tier(hospital).ordinal() < tierFor(slot).ordinal()) return "Your hospital must be a " + tierFor(slot).prefix + " for guard number " + (slot + 1) + ".";
        if (Kas.available(p, hospital) < price(slot)) return "Costs " + Wallet.format(price(slot)) + " (" + Kas.shortText(p, hospital) + ").";
        return null;
    }

    public static boolean hire(ServerPlayer p, UUID hospital) {
        String why = hireBlocker(p, hospital);
        List<Guard> guards = new ArrayList<>(of(hospital));
        if (why != null || !Kas.spend(p, hospital, price(guards.size()))) {
            p.sendOverlayMessage(Component.literal(why == null ? "Not enough euros." : why).withStyle(ChatFormatting.RED));
            return false;
        }
        List<String> free = new ArrayList<>(NAMES);
        for (Guard g : guards) free.remove(g.name);
        Guard g = new Guard(free.get(p.getRandom().nextInt(free.size())), 0);
        guards.add(g);
        save(hospital, guards);
        p.level().playSound(null, p.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.PLAYERS, 1f, 0.7f);
        HospitalSettings.tellMembers(hospital, Component.literal("🔦 " + p.getPlainTextName() + " hired " + g.title() + ". Ten years at the Delhaize car park, zero smiles.").withStyle(ChatFormatting.GREEN));
        return true;
    }

    public static String fireBlocker(ServerPlayer p, UUID hospital) { return Claims.managerBlocker(p, hospital, "fire guards"); }

    /** Ends a contract. No refund. */
    public static void fire(ServerPlayer p, UUID hospital, String name) {
        String why = fireBlocker(p, hospital);
        if (why != null) {
            p.sendOverlayMessage(Component.literal(why).withStyle(ChatFormatting.RED));
            return;
        }
        List<Guard> guards = new ArrayList<>(of(hospital));
        if (!guards.removeIf(g -> g.name.equals(name))) return;
        save(hospital, guards);
        sendHome(hospital, name);
        HospitalSettings.tellMembers(hospital, Component.literal("🔦 " + p.getPlainTextName() + " fired Bewakingsagent " + name + ". They keep the flashlight.").withStyle(ChatFormatting.YELLOW));
    }

    private static String key(UUID hospital, Object who) { return hospital + " " + who; }

    private static void sendHome(UUID hospital, String name) {
        GuardEntity e = ON_DUTY.remove(key(hospital, name));
        if (e != null) e.discard();
    }

    /** The hospital is gone for good, and so are its guards. */
    static void forget(UUID hospital) {
        for (Guard g : of(hospital)) sendHome(hospital, g.name);
        save(hospital, List.of());
        OUTSIDERS.keySet().removeIf(k -> k.startsWith(hospital + " "));
    }

    static void onDeath(GuardEntity e) {
        UUID h = e.hospital();
        if (h == null || ON_DUTY.get(key(h, e.guardName())) != e) return;
        ON_DUTY.remove(key(h, e.guardName()));
        long tomorrow = DayLength.dayNumber(server.overworld()) + 1;
        save(h, of(h).stream().map(g -> g.name.equals(e.guardName()) ? new Guard(g.name, tomorrow) : g).toList());
        HospitalSettings.tellMembers(h, Component.literal("💀 Bewakingsagent " + e.guardName() + " went down on the job. Back tomorrow, with a doctor's note.").withStyle(ChatFormatting.RED));
    }

    // ── outsiders ──

    private static Outsider outsider(UUID hospital, ServerPlayer p) {
        Outsider o = OUTSIDERS.computeIfAbsent(key(hospital, p.getUUID()), k -> new Outsider());
        o.seen = server.getTickCount();
        return o;
    }

    /** An outsider the guards have to keep an eye on: not staff, not someone with an open invite, and PvP is on. */
    static boolean unwelcome(UUID hospital, ServerPlayer p) {
        return p.isAlive() && !p.isCreative() && !p.isSpectator() && Config.get().pvpEnabled && !Claims.isMember(p, hospital)
                && (violent(hospital, p) || !HospitalCommand.hasInvite(p.getUUID(), hospital) && !HospitalSettings.on(hospital, HospitalSettings.Switch.VISITING_HOURS));
    }

    /** This player hurt a guard, or staff inside the hospital, in the last minute. */
    static boolean violent(UUID hospital, ServerPlayer p) {
        Outsider o = OUTSIDERS.get(key(hospital, p.getUUID()));
        return o != null && server.getTickCount() < o.violentUntil;
    }

    /** May the guards attack this outsider now? */
    static boolean wanted(UUID hospital, ServerPlayer p) {
        if (!unwelcome(hospital, p)) return false;
        Outsider o = OUTSIDERS.get(key(hospital, p.getUUID()));
        return violent(hospital, p) || o != null && o.warned > 0 && server.getTickCount() - o.warned >= GRACE_TICKS;
    }

    /** A guard sees this outsider. True if that is the first time, so they should say something. */
    static boolean firstWarning(UUID hospital, ServerPlayer p) {
        Outsider o = outsider(hospital, p);
        if (o.warned > 0) return false;
        o.warned = Math.max(1, server.getTickCount());
        return true;
    }

    // ── every tick ──

    public static void tick(MinecraftServer s) {
        if (s.getTickCount() % 20 != 0) return;
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {   // still inside: still remembered
            UUID h = Claims.ownerAt(p.level(), p.blockPosition());
            Outsider o = h == null ? null : OUTSIDERS.get(key(h, p.getUUID()));
            if (o != null) o.seen = s.getTickCount();
        }
        OUTSIDERS.values().removeIf(o -> s.getTickCount() - o.seen > REMEMBER_TICKS && s.getTickCount() >= o.violentUntil);
        for (UUID h : s.overworld().getAttachedOrElse(DATA, Map.of()).keySet()) {
            GlobalPos core = Claims.coreOf(h);
            ServerLevel level = core == null ? null : s.getLevel(core.dimension());
            for (Guard g : of(h)) {
                GuardEntity e = ON_DUTY.get(key(h, g.name));
                if (level == null) sendHome(h, g.name);   // the desk is packed up
                else if ((e == null || e.isRemoved() || e.level() != level) && working(g) && level.isPositionEntityTicking(core.pos())) {
                    sendHome(h, g.name);
                    e = spawn(level, h, g, core.pos());
                    if (e != null) ON_DUTY.put(key(h, g.name), e);
                }
            }
        }
    }

    private static GuardEntity spawn(ServerLevel level, UUID hospital, Guard g, BlockPos desk) {
        BlockPos spot = spotNear(level, desk);
        GuardEntity e = spot == null ? null : GUARD.create(level, EntitySpawnReason.EVENT);
        if (e == null) return null;   // walled in: try again in a second
        e.snapTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        e.report(hospital, g.name, Hospital.tier(hospital));
        level.addFreshEntity(e);
        return e;
    }

    /** Somewhere to stand on the same floor as the desk, as close to it as possible. */
    static BlockPos spotNear(ServerLevel level, BlockPos desk) {
        for (BlockPos p : BlockPos.withinManhattan(desk, 6)) {   // closest first
            if (Math.abs(p.getY() - desk.getY()) > 1 || p.distManhattan(desk) < 2 || !level.getBlockState(p.below()).isFaceSturdy(level, p.below(), net.minecraft.core.Direction.UP)) continue;
            if (level.noCollision(GUARD.getDimensions().makeBoundingBox(p.getX() + 0.5, p.getY(), p.getZ() + 0.5)) && level.getFluidState(p).isEmpty()) return p.immutable();
        }
        return null;
    }

    /** Is this spot inside the hospital's border, or at most margin blocks outside it? */
    static boolean inside(UUID hospital, LivingEntity e, int margin) {
        GlobalPos c = Claims.coreOf(hospital);
        if (c == null || !c.dimension().equals(e.level().dimension())) return false;
        int r = Claims.radius(hospital) + margin;
        return Math.abs(c.pos().getX() - e.getBlockX()) <= r && Math.abs(c.pos().getZ() - e.getBlockZ()) <= r;
    }

    /** Is there one of this hospital's guards in this box? The entrance opens for them too. */
    public static boolean guardIn(ServerLevel level, UUID hospital, net.minecraft.world.phys.AABB box) {
        return hospital != null && !level.getEntitiesOfClass(GuardEntity.class, box, g -> g.isAlive() && hospital.equals(g.hospital())).isEmpty();
    }
}
