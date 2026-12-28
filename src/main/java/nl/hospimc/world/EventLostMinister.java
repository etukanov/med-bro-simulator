package nl.hospimc.world;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import nl.hospimc.career.Career;
import nl.hospimc.career.Wallet;
import nl.hospimc.helper.VisitorEntity;
import nl.hospimc.registry.ModItems;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Lost minister: a made-up minister got lost in the wild, and the first hospital to bring them in gets the reward. Every hospital with
 * somebody at home hears of it. Rivals can talk the minister into following them instead.
 */
final class EventLostMinister extends RandomEvents.Event {
    private static final int MIN = 120, MAX = 220, APPEAR = 64, LOST_AGAIN = 64;
    /** Seconds before somebody else can take over. */
    private static final int LOYAL = 10;
    private static final int KAS = 150, KAS_PER_TIER = 100, XP = 25, REPORTS = 2;
    private static final String NAME = "Minister Verdwaald";
    private static final String[] LINES = {"My driver said 'five minutes'. That was Thursday.", "Is there reception here? ...No, the phone kind.", "I once cut a ribbon near here. Or was that a hedge?",
            "Do these cows vote?", "I have a meeting about meetings at four.", "We should build something here. A committee, for example.", "Is it far? My shoes are ceremonial.", "I'm the Minister of Waiting Lists. You're number 40,312."};

    private BlockPos at;
    private VisitorEntity minister;
    private UUID escort;
    private long loyalUntil;

    EventLostMinister(Collection<UUID> hospitals) { super(RandomEvents.Kind.LOST_MINISTER, hospitals); }

    @Override
    boolean begin() {
        BlockPos core = desk();
        for (int i = 0; i < 16 && at == null; i++) {
            double angle = level.getRandom().nextDouble() * Math.PI * 2;
            int far = MIN + level.getRandom().nextInt(MAX - MIN);
            int x = core.getX() + (int) (Math.cos(angle) * far), z = core.getZ() + (int) (Math.sin(angle) * far);
            if (Claims.ownerAt(level, new BlockPos(x, 0, z)) != null || !level.getWorldBorder().isWithinBounds(new BlockPos(x, 0, z))) continue;
            level.getChunk(x >> 4, z >> 4);
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
            if (level.getBlockState(top.below()).getFluidState().isEmpty() && top.getY() > level.getMinY() + 1 && Doctors.canStand(level, top)) at = top;
        }
        return at != null;
    }

    @Override
    List<String> intro() {
        return List.of("The Minister of Waiting Lists went for a walk and is now lost near X " + at.getX() + ", Z " + at.getZ() + ".",
                "Right-click to make them follow you, and bring them to your hospital. The first hospital gets the reward: more than " + Wallet.format(KAS) + " for the kas.",
                hospitals.size() > 1 ? "Other hospitals heard it too. A minister follows whoever asked last." : "No other hospital is looking. Take your time, but not too much.");
    }

    @Override String subtitle() { return "Last seen with a map, upside down"; }

    @Override
    String objective() {
        ServerPlayer p = escort();
        return p != null ? "following " + p.getPlainTextName() : "lost near X " + at.getX() + ", Z " + at.getZ();
    }

    private ServerPlayer escort() { return escort == null ? null : level.getServer().getPlayerList().getPlayer(escort); }

    @Override
    void second() {
        if (minister == null || !minister.isAlive()) {
            // noSave: when everybody walks away and the chunk unloads, the minister waits here for the next one
            if (level.getNearestPlayer(at.getX(), at.getY(), at.getZ(), APPEAR, false) == null || !level.isPositionEntityTicking(at)) return;
            people.clear();
            minister = person("minister", Component.literal("🧭 " + NAME).withStyle(ChatFormatting.GOLD));
            if (minister == null) return;
            minister.addEffect(new MobEffectInstance(MobEffects.GLOWING, MobEffectInstance.INFINITE_DURATION, 0, false, false));
            place(minister, at);
        }
        at = minister.blockPosition();
        ServerPlayer p = escort();
        UUID h = p == null ? null : Claims.hospitalOf(p);
        if (escort != null && (p == null || !p.isAlive() || p.level() != level || h == null || !hospitals.contains(h) || minister.distanceTo(p) > LOST_AGAIN)) {
            escort = null;
            minister.getNavigation().stop();
            tell(NAME + " is lost again, near X " + at.getX() + ", Z " + at.getZ() + ".", ChatFormatting.GOLD);
            return;
        }
        if (level.getGameTime() / 20 % 12 == 0) for (ServerPlayer near : level.players()) if (near.distanceTo(minister) < 32) RandomEvents.say(near, minister, RandomEvents.pick(LINES));
        if (p == null) return;
        if (h.equals(Claims.ownerAt(level, at))) {
            arrived(p, h);
            return;
        }
        minister.follow(p);
    }

    @Override
    void click(ServerPlayer p, VisitorEntity who) {
        UUID h = Claims.hospitalOf(p);
        GlobalPos core = h == null ? null : Claims.coreOf(h);
        if (core == null || core.dimension() != level.dimension()) {
            RandomEvents.say(p, who, "You don't have a hospital? Then who do you complain about?");
            return;
        }
        if (Calls.hasCall(h) || Rampenplan.isRunning(h)) {
            RandomEvents.refuse(p, "Your hospital is busy with something else.");
            return;
        }
        if (p.getUUID().equals(escort)) {
            RandomEvents.say(p, who, RandomEvents.pick(LINES));
            return;
        }
        if (escort != null && level.getGameTime() < loyalUntil) {
            RandomEvents.say(p, who, "One moment, your colleague is still explaining the parking.");
            return;
        }
        ServerPlayer before = escort();
        hospitals.add(h);
        escort = p.getUUID();
        loyalUntil = level.getGameTime() + 20 * LOYAL;
        who.visit(h, "minister", who.getCustomName());   // the doors of this hospital open now
        level.playSound(null, who.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 1f, 0.8f);
        RandomEvents.say(p, who, "Finally, somebody who looks like they know the way.");
        if (before != null) RandomEvents.refuse(before, p.getPlainTextName() + " promised the minister a better sandwich.");
        tell(NAME + " follows " + p.getPlainTextName() + " (" + Hospital.name(h) + ").", ChatFormatting.GOLD);
    }

    private void arrived(ServerPlayer p, UUID h) {
        int euros = KAS + KAS_PER_TIER * Hospital.tier(h).ordinal();
        Kas.earn(h, euros);
        MobRewards.pay(p, XP);
        Career.give(p, new ItemStack(ModItems.CASUSVERSLAG, REPORTS));
        tell(p.getPlainTextName() + " brought " + NAME + " safely to " + Hospital.name(h) + ". +" + Wallet.format(euros) + " for their kas. The minister asked for a photo.", ChatFormatting.GREEN);
        RandomEvents.finish(this, List.of(p));
    }

    @Override void timeUp() { tell(NAME + " found the way home alone, and will never speak of this.", ChatFormatting.GRAY); }
}
