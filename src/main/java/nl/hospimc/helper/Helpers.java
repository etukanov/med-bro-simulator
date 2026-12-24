package nl.hospimc.helper;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import nl.hospimc.HospiMC;
import nl.hospimc.career.Wallet;
import nl.hospimc.world.Calls;
import nl.hospimc.world.Claims;
import nl.hospimc.world.Hospital;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Hired helpers for small teams. You book and pay one at the Spoedbord, they come along on your next call, and they leave when
 * you're home. One per player, one call only; if they die, the money is gone. With {@link #MAX_TEAM} colleagues at most: when
 * one more shows up in the zone, all helpers go home and everyone gets their euros back. Helpers don't count as colleagues.
 *
 * What you paid is saved on you until the helper has earned it, so a server restart (which cancels calls) gives it back.
 */
public final class Helpers {
    /** The biggest team that may bring helpers. */
    public static final int MAX_TEAM = 2;
    /** Helpers catch up by themselves, unless they were left somewhere that doesn't tick: from this far they are brought over. */
    private static final double LOST = 48;

    private static final ResourceKey<EntityType<?>> KEY = ResourceKey.create(Registries.ENTITY_TYPE, HospiMC.id("helper"));
    public static final EntityType<HelperEntity> HELPER = Registry.register(BuiltInRegistries.ENTITY_TYPE, KEY,
            EntityType.Builder.of(HelperEntity::new, MobCategory.MISC).sized(0.6f, 1.95f).eyeHeight(1.7f).clientTrackingRange(10).noSave().noSummon().noLootTable().build(KEY));

    /** Euros paid for a helper who hasn't finished (or started) their call yet. */
    private static final AttachmentType<Integer> PAID = AttachmentRegistry.create(HospiMC.id("helper_paid"), b -> b.persistent(Codec.INT).copyOnDeath());

    /** A helper on a call. The entity comes and goes with the chunks; this is what counts. */
    private static final class Shift {
        final UUID hospital;
        final HelperType type;
        final int triage;
        float health = -1;
        HelperEntity entity;

        Shift(UUID hospital, HelperType type, int triage) {
            this.hospital = hospital;
            this.type = type;
            this.triage = triage;
        }
    }

    private static final Map<UUID, HelperType> BOOKED = new HashMap<>();
    private static final Map<UUID, Shift> SHIFTS = new HashMap<>();
    /** Players whose helper earned the money while they were offline. */
    private static final Set<UUID> EARNED_OFFLINE = new HashSet<>();
    private static MinecraftServer server;

    private Helpers() {}

    public static void init() {
        FabricDefaultAttributeRegistry.register(HELPER, HelperEntity.attributes());
        ServerPlayerEvents.JOIN.register(p -> {
            UUID id = p.getUUID();
            if (EARNED_OFFLINE.remove(id)) p.removeAttached(PAID);
            else if (p.hasAttached(PAID) && !SHIFTS.containsKey(id) && !BOOKED.containsKey(id)) refund(p, "Your helper's call was cancelled.");
        });
    }

    public static void setServer(MinecraftServer s) { server = s; }

    public static void clear() {
        BOOKED.clear();
        SHIFTS.clear();
        EARNED_OFFLINE.clear();
    }

    // ── booking, at the Spoedbord ──

    public static HelperType booked(ServerPlayer p) { return BOOKED.get(p.getUUID()); }

    public static HelperType working(ServerPlayer p) {
        Shift s = SHIFTS.get(p.getUUID());
        return s == null ? null : s.type;
    }

    /** Why p can't book this helper right now, or null. */
    public static String blocker(ServerPlayer p, HelperType type) {
        UUID h = Claims.hospitalOf(p);
        if (h == null || Claims.coreOf(h) == null) return "You need a hospital first.";
        if (!Calls.isHome(p, h)) return "Helpers are hired at the Spoedbord inside your own hospital.";
        if (Calls.hasCall(h) || Calls.onCall(p)) return "You can't hire during a call.";
        if (BOOKED.containsKey(p.getUUID())) return "One helper per player. Click the one you booked to cancel.";
        if (Hospital.tier(h).ordinal() < type.minTier.ordinal()) return "Your hospital must be a " + type.minTier.prefix + " or bigger.";
        long here = p.level().players().stream().filter(o -> Claims.isMember(o, h) && o.distanceToSqr(p) <= 16 * 16).count();
        if (here > MAX_TEAM) return "Enough hands, no budget for interns.";
        if (Wallet.balance(p) < type.euros) return "You need " + Wallet.format(type.euros) + " and have " + Wallet.format(Wallet.balance(p)) + ".";
        return null;
    }

    /** Books and pays the helper, or cancels them (with the euros back) if they were booked already. */
    public static void toggle(ServerPlayer p, HelperType type) {
        if (type == BOOKED.get(p.getUUID())) {
            BOOKED.remove(p.getUUID());
            refund(p, type.displayName + " cancelled.");
            return;
        }
        String why = blocker(p, type);
        if (why != null || !Wallet.spend(p, type.euros)) {
            p.sendOverlayMessage(Component.literal(why == null ? "Not enough euros." : why).withStyle(ChatFormatting.RED));
            return;
        }
        p.setAttached(PAID, type.euros);
        BOOKED.put(p.getUUID(), type);
        p.level().playSound(null, p.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.PLAYERS, 1f, 1f);
        p.sendSystemMessage(Component.literal("🤝 " + type.displayName + " booked for your next call (" + Wallet.format(type.euros) + ").").withStyle(ChatFormatting.GREEN));
    }

    /** player doesn't work in the hospital any more, so there is no call to bring a booked helper to. Offline players get it back when they join. */
    public static void leftHospital(UUID player) {
        HelperType type = BOOKED.remove(player);
        ServerPlayer p = online(player);
        if (type != null && p != null) refund(p, "You don't work here any more, so your " + type.displayName + " is cancelled.");
    }

    private static void refund(ServerPlayer p, String why) {
        int euros = p.getAttachedOrElse(PAID, 0);
        p.removeAttached(PAID);
        if (euros <= 0) return;
        Wallet.add(p, euros);
        p.sendSystemMessage(Component.literal("👋 " + why + " You get " + Wallet.format(euros) + " back.").withStyle(ChatFormatting.YELLOW));
    }

    private static void earned(UUID player) {
        ServerPlayer p = online(player);
        if (p != null) p.removeAttached(PAID);
        else EARNED_OFFLINE.add(player);
    }

    private static ServerPlayer online(UUID id) { return server == null ? null : server.getPlayerList().getPlayer(id); }

    // ── the call ──

    /** These players are on the call from now on: whoever booked a helper gets them. */
    public static void start(UUID hospital, Collection<UUID> players, int triage) {
        for (UUID id : players) {
            HelperType type = BOOKED.remove(id);
            if (type == null) continue;
            SHIFTS.put(id, new Shift(hospital, type, triage));
        }
    }

    /** Too many real colleagues: all helpers of this call walk off, with a refund. */
    public static void enoughHands(UUID hospital) {
        for (Map.Entry<UUID, Shift> e : List.copyOf(SHIFTS.entrySet())) {
            if (!e.getValue().hospital.equals(hospital)) continue;
            SHIFTS.remove(e.getKey());
            sendOff(e.getValue());
            // Offline: they still have PAID and no shift, so they get it back when they join.
            ServerPlayer p = online(e.getKey());
            if (p != null) refund(p, "Enough hands, so your " + e.getValue().type.displayName + " goes home.");
        }
    }

    /** p's part of the call is over (home, or dead). The helper has earned their money. */
    public static void finish(UUID player, String message) {
        Shift s = SHIFTS.remove(player);
        if (s == null) return;
        sendOff(s);
        earned(player);
        ServerPlayer p = online(player);
        if (p != null) p.sendSystemMessage(Component.literal("👋 " + s.type.displayName + ": " + message).withStyle(s.type.color));
    }

    /** The call is over for everyone. */
    public static void callEnded(UUID hospital) {
        for (Map.Entry<UUID, Shift> e : List.copyOf(SHIFTS.entrySet()))
            if (e.getValue().hospital.equals(hospital)) finish(e.getKey(), "\"Call over? Then I'm off. Invoice is paid, thanks.\"");
    }

    /** An operator reset p's career: no helper, no refund. */
    public static void forget(ServerPlayer p) {
        BOOKED.remove(p.getUUID());
        Shift s = SHIFTS.remove(p.getUUID());
        if (s != null) sendOff(s);
        p.removeAttached(PAID);
    }

    private static void sendOff(Shift s) {
        sendOff(s.entity);
        s.entity = null;
    }

    static void sendOff(HelperEntity e) {
        if (e == null || e.isRemoved()) return;
        // Where nothing ticks (loaded, but too far from any player) they would never finish walking off.
        if (e.level() instanceof ServerLevel l && l.isPositionEntityTicking(e.blockPosition())) e.leave();
        else e.discard();
    }

    static void onDeath(HelperEntity e) {
        UUID id = e.employerId();
        Shift s = id == null ? null : SHIFTS.get(id);
        if (s == null || s.entity != e) return;
        SHIFTS.remove(id);
        earned(id);
        ServerPlayer p = online(id);
        if (p == null) return;
        p.sendSystemMessage(Component.literal("☠ Your " + s.type.displayName + " went down. The " + Wallet.format(s.type.euros)
                + " is gone, and HR would like a word.").withStyle(ChatFormatting.RED));
        nl.hospimc.world.Advancements.grant(p, "helper_lost");
    }

    public static void tick(MinecraftServer srv) {
        for (Map.Entry<UUID, Shift> en : List.copyOf(SHIFTS.entrySet())) {
            Shift s = en.getValue();
            ServerPlayer p = srv.getPlayerList().getPlayer(en.getKey());
            if (s.entity != null && s.entity.isAlive()) s.health = s.entity.getHealth();
            if (p == null) {   // logged off: the helper waits with them
                if (s.entity != null) s.entity.discard();
                s.entity = null;
                continue;
            }
            if (!p.isAlive() || p.isSpectator()) continue;
            if (s.entity != null && !s.entity.isRemoved() && s.entity.level() == p.level() && s.entity.distanceToSqr(p) < LOST * LOST) continue;
            if (srv.getTickCount() % 10 != 0) continue;
            if (s.entity != null && !s.entity.isRemoved()) s.entity.discard();
            s.entity = spawn(p, s);
        }
    }

    /** A free spot next to p that p can see, so a helper never ends up in the cave below or behind a wall. Null if there is none. */
    static BlockPos spotBeside(ServerLevel level, ServerPlayer p) {
        for (int i = 0; i < 8; i++) {
            BlockPos spot = Calls.spotNear(level, p.blockPosition(), 2, 4);
            if (spot == null) return null;
            Vec3 head = new Vec3(spot.getX() + 0.5, spot.getY() + 1.7, spot.getZ() + 0.5);
            if (level.clip(new ClipContext(head, p.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS) return spot;
        }
        return null;
    }

    private static HelperEntity spawn(ServerPlayer p, Shift s) {
        boolean first = s.health < 0;
        HelperEntity e = place(p, s.hospital, s.type, s.triage, s.health);
        if (first && e != null) {
            e.say(p);
            nl.hospimc.world.Advancements.grant(p, "helper");
        }
        return e;
    }

    /** Puts a helper next to p; null when there's no place for one right now. */
    static HelperEntity place(ServerPlayer p, UUID hospital, HelperType type, int triage, float health) {
        ServerLevel level = p.level();
        BlockPos spot = spotBeside(level, p);
        if (spot == null) {
            if (!p.onGround()) return null;   // flying or falling: try again in a moment
            spot = p.blockPosition();
        }
        return place(level, spot, p, hospital, type, triage, health);
    }

    static HelperEntity place(ServerLevel level, BlockPos spot, ServerPlayer p, UUID hospital, HelperType type, int triage, float health) {
        HelperEntity e = HELPER.create(level, EntitySpawnReason.EVENT);
        if (e == null) return null;
        e.snapTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        e.hire(p, hospital, type, triage, health);
        level.addFreshEntity(e);
        return e;
    }

    // ── for the call and loot rules ──

    /** The player a kill belongs to: the killer, or on call mobs also the employer of the helper who did it. */
    public static ServerPlayer killer(DamageSource source, Entity victim) {
        if (source.getEntity() instanceof ServerPlayer p) return p;
        return source.getEntity() instanceof HelperEntity h && h.employerId() != null && victim.entityTags().contains(Calls.TAG) ? online(h.employerId()) : null;
    }

    /** True while an Ambulancier has this mini-boss's attention. */
    public static boolean holds(Mob boss) { return boss.getTarget() instanceof HelperEntity h && h.holds(boss); }

    /** A call patient died: any Co-assistent close by may faint. */
    public static void patientDied(Entity patient) {
        for (Shift s : SHIFTS.values())
            if (s.entity != null && s.entity.isAlive() && s.entity.level() == patient.level() && s.entity.distanceToSqr(patient) < 36) s.entity.seeBlood();
    }
}
