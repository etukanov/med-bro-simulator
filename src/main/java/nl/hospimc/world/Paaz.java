package nl.hospimc.world;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.util.EventResult;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import nl.hospimc.Config;
import nl.hospimc.HospiMC;
import nl.hospimc.block.PaazCouchBlock;
import nl.hospimc.career.Wallet;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * The PAAZ (Psychiatrische Afdeling van een Algemeen Ziekenhuis), where the patients are the doctors.
 * Level I: lie on the couch to clear burnout. Level II: the Psychiater's sessions, a random diagnosis (a small buff for
 * {@link #MINUTES} minutes). Level III: Second opinion, you choose the diagnosis.
 */
public final class Paaz {
    public static final int SESSION_EUROS = 50, MINUTES = 10;
    private static final int COUCH_TICKS = 20 * 5;

    /** Deliberately small buffs: at level III everybody can always take their favourite. */
    public enum Diagnosis {
        WERKVERSLAVING("Werkverslaving", "Workaholic: Haste I", "You answered your DECT during the session. Twice.", () -> MobEffects.HASTE, () -> Items.CLOCK),
        VLUCHTGEDRAG("Vluchtgedrag", "Avoidance: Speed I", "You're always gone when the paperwork arrives.", () -> MobEffects.SPEED, () -> Items.FEATHER),
        SLAAPTEKORT("Chronisch slaaptekort", "Sleep deprivation: Night Vision", "Your pupils haven't closed since your first wachtdienst.", () -> MobEffects.NIGHT_VISION, () -> Items.ENDER_EYE),
        OLIFANTENHUID("Olifantenhuid", "Thick skin: 2 extra hearts, until they're gone", "No Google review can hurt you any more.", () -> MobEffects.ABSORPTION, () -> Items.LEATHER),
        HOOGMOED("Hoogmoedswaanzin", "Delusions of grandeur: Jump Boost I", "You feel above everyone. Mostly the interns.", () -> MobEffects.JUMP_BOOST, () -> Items.RABBIT_FOOT);

        public final String displayName, effect, joke;
        private final Supplier<Holder<MobEffect>> buff;
        private final Supplier<Item> icon;

        Diagnosis(String displayName, String effect, String joke, Supplier<Holder<MobEffect>> buff, Supplier<Item> icon) {
            this.displayName = displayName;
            this.effect = effect;
            this.joke = joke;
            this.buff = buff;
            this.icon = icon;
        }

        public Item icon() { return icon.get(); }
    }

    /**
     * Until when the current diagnosis lasts, in the player's own play time: like the buff itself, it stands still while
     * they're offline. Not kept on death, just like the buff.
     */
    public static final AttachmentType<Long> DIAGNOSED_UNTIL = AttachmentRegistry.create(HospiMC.id("diagnosed_until_playtime"), b -> b.persistent(Codec.LONG));

    /** Who is on a couch, and since when (game time). */
    private static final Map<UUID, Long> LYING = new HashMap<>();

    private Paaz() {}

    public static void init() {
        // The couch isn't a bed: it only counts as one for the player lying on it, by day too, and never skips the night.
        // These run on the client as well, so they only look at the block.
        EntitySleepEvents.ALLOW_BED.register((entity, pos, state, vanilla) ->
                state.getBlock() instanceof PaazCouchBlock ? EventResult.ALLOW : EventResult.PASS);
        EntitySleepEvents.MODIFY_SLEEPING_DIRECTION.register((entity, pos, dir) -> {
            var state = entity.level().getBlockState(pos);
            return state.getBlock() instanceof PaazCouchBlock ? state.getValue(PaazCouchBlock.FACING) : dir;
        });
        EntitySleepEvents.ALLOW_RESETTING_TIME.register(p -> p.getSleepingPos().map(pos -> !isCouch(p.level(), pos)).orElse(true));
    }

    public static void clear() { LYING.clear(); }

    public static boolean isCouch(BlockGetter level, BlockPos pos) { return level.getBlockState(pos).getBlock() instanceof PaazCouchBlock; }

    private static void psychiater(ServerPlayer p, String text) {
        p.sendSystemMessage(Component.literal("🛋 Psychiater: ").withStyle(Doctors.Role.PSYCHIATER.color).append(Component.literal(text).withStyle(ChatFormatting.GRAY)));
    }

    // ── level I: the couch ──

    /** Why p can't lie down on this couch now, or null. */
    public static String couchBlocker(ServerPlayer p, UUID owner, BlockPos pos) {
        if (Rooms.working(owner, Rooms.Room.PAAZ) < 1) return "The PAAZ isn't working yet: check what the couch needs nearby.";
        if (!Config.get().burnoutEnabled) return "Burnout is switched off on this server. Nothing to cry about.";
        if (Burnout.get(p) <= 0) return "You have no burnout. Come back after a few calls.";
        if (p.isPassenger() || p.isSleeping()) return "Get up first.";
        for (ServerPlayer o : p.level().players()) if (o != p && o.getSleepingPos().filter(pos::equals).isPresent()) return o.getPlainTextName() + " is already crying on this couch.";
        return null;
    }

    public static void lieDown(ServerPlayer p, UUID owner, BlockPos pos) {
        String why = couchBlocker(p, owner, pos);
        if (why != null) {
            p.sendOverlayMessage(Component.literal(why).withStyle(ChatFormatting.RED));
            return;
        }
        p.setPos(pos.getX() + 0.5, pos.getY() + PaazCouchBlock.SEAT_HEIGHT + 0.125, pos.getZ() + 0.5);
        p.setSleepingPos(pos);
        p.setPose(Pose.SLEEPING);
        p.setDeltaMovement(0, 0, 0);
        LYING.put(p.getUUID(), p.level().getGameTime());
        p.level().playSound(null, pos, SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.BLOCKS, 1f, 0.7f);
        p.sendOverlayMessage(Component.literal("🛋 Tell me about your supervisor...").withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    public static void tick(MinecraftServer server) {
        for (Iterator<Map.Entry<UUID, Long>> it = LYING.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Long> e = it.next();
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            if (p == null || !p.isSleeping() || p.getSleepingPos().filter(pos -> isCouch(p.level(), pos)).isEmpty()) {
                it.remove();
                if (p != null) p.sendOverlayMessage(Component.literal("🛋 You got up too early. The burnout stays.").withStyle(ChatFormatting.GOLD));
                continue;
            }
            if (p.level().getGameTime() - e.getValue() < COUCH_TICKS) continue;
            it.remove();
            p.stopSleepInBed(false, true);
            Burnout.set(p, 0);
            Advancements.grant(p, "couch");
            p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6f, 1.4f);
            p.sendSystemMessage(Component.literal("🛋 Burnout cleared. You cried a bit, but nobody will write it in your file.").withStyle(ChatFormatting.GREEN));
        }
    }

    // ── levels II and III: the sessions ──

    private static long playTime(ServerPlayer p) { return p.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME)); }

    private static long ticksLeft(ServerPlayer p) {
        Long until = p.getAttached(DIAGNOSED_UNTIL);
        return until == null ? 0 : Math.max(0, until - playTime(p));
    }

    /** Why p can't have a session now, or null. choice: they want to pick the diagnosis themselves. */
    public static String sessionBlocker(ServerPlayer p, UUID owner, boolean choice) {
        int level = Rooms.working(owner, Rooms.Room.PAAZ);
        if (level < 2) return "The Psychiater moves in when the PAAZ is level II and working.";
        if (choice && level < 3) return "Second opinion: choosing your own diagnosis needs PAAZ level III.";
        long left = ticksLeft(p);
        if (left > 0) return "One diagnosis at a time: yours lasts " + (int) Math.ceil(left / 1200.0) + " more min.";
        if (Wallet.balance(p) < SESSION_EUROS) return "A session costs " + Wallet.format(SESSION_EUROS) + " (you have " + Wallet.format(Wallet.balance(p)) + ").";
        return null;
    }

    /** One paid session. wanted = null: whatever the Psychiater comes up with. */
    public static void session(ServerPlayer p, UUID owner, Diagnosis wanted) {
        String why = sessionBlocker(p, owner, wanted != null);
        if (why != null) {
            p.sendOverlayMessage(Component.literal(why).withStyle(ChatFormatting.RED));
            return;
        }
        if (!Wallet.spend(p, SESSION_EUROS)) return;
        Diagnosis d = wanted != null ? wanted : Diagnosis.values()[p.getRandom().nextInt(Diagnosis.values().length)];
        int ticks = MINUTES * 60 * 20;
        p.addEffect(new MobEffectInstance(d.buff.get(), ticks, 0, false, false, true));
        p.setAttached(DIAGNOSED_UNTIL, playTime(p) + ticks);
        if (!StaffNoise.quiet(owner)) p.level().playSound(null, p.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 1f, 0.8f);
        psychiater(p, "\"En hoe voelt u zich daarbij?\"");
        p.sendSystemMessage(Component.literal("📋 " + (wanted != null ? "Second opinion" : "Diagnosis") + ": " + d.displayName).withStyle(ChatFormatting.LIGHT_PURPLE)
                .append(Component.literal(" (" + d.effect + ", " + MINUTES + " min). " + d.joke).withStyle(ChatFormatting.GRAY)));
    }
}
