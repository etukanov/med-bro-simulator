package nl.hospimc.world;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import nl.hospimc.career.Career;
import nl.hospimc.career.Wallet;
import nl.hospimc.helper.VisitorEntity;
import nl.hospimc.registry.ModItems;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Staking: the department NPCs stand outside with signs. The rooms themselves keep working. A coffee each brings them back in; without it they
 * give up by themselves after five minutes.
 */
final class EventStrike extends RandomEvents.Event {
    private static final int XP = 10, KAS_EACH = 25, SLOGAN_SECONDS = 6;
    private static final String[] SLOGANS = {"MORE COFFEE!", "36 HOURS IS NOT A SHIFT", "HONK IF YOU'RE SICK", "WE WANT CHAIRS", "NO COFFEE, NO CARE", "MY BREAK WAS IN 2019", "THE PRINTER HATES US",
            "FREE THE PARKING", "OVERTIME IS A LIFESTYLE", "I STUDIED FOR THIS?", "WHAT DO WE WANT? SLEEP!", "ASK ME ABOUT MY PENSION"};

    private static final class Striker {
        final Doctors.Role role;
        final BlockPos anchor;
        VisitorEntity entity;
        boolean convinced, back;

        Striker(Doctors.Role role, BlockPos anchor) {
            this.role = role;
            this.anchor = anchor;
        }
    }

    private final List<Striker> strikers = new ArrayList<>();
    private final Set<ServerPlayer> helpers = new LinkedHashSet<>();

    EventStrike(Collection<UUID> hospitals) { super(RandomEvents.Kind.STAKING, hospitals); }

    static String blocker(UUID h) { return Doctors.onDuty(RandomEvents.overworld(), h).isEmpty() ? "Nobody works there who could go on strike (a level II room brings a colleague)." : null; }

    /** Is the person with this job outside with a sign? */
    static boolean isOut(UUID hospital, Doctors.Role role) {
        return hospital != null && RandomEvents.current() instanceof EventStrike e && e.hospitals.contains(hospital) && e.strikers.stream().anyMatch(s -> s.role == role && !s.back);
    }

    @Override
    boolean begin() {
        Set<Doctors.Role> seen = new HashSet<>();
        List<Mob> staff = Doctors.onDuty(level, hospital());
        BlockPos picket = null;
        for (Mob m : staff) {
            Doctors.Role role = Doctors.Role.of(m);
            if (!seen.add(role)) continue;
            Striker s = new Striker(role, Doctors.anchorOf(m));
            s.entity = person(role.name().toLowerCase(Locale.ROOT), Component.literal(role.displayName).withStyle(role.color));
            if (s.entity == null) return false;
            BlockPos at = m.blockPosition();
            if (picket == null) picket = Spreekuur.findSpawn(level, desk(), s.entity, at, true);   // one spot for all of them
            if (picket == null) return false;
            s.entity.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.OAK_SIGN));
            strikers.add(s);
            place(s.entity, at);
        }
        if (strikers.isEmpty()) return false;
        staff.forEach(Mob::discard);
        int i = 0;
        for (Striker s : strikers) s.entity.walkTo(beside(picket, i++));
        return true;
    }

    /** A place for the n-th striker, around the first one. */
    private BlockPos beside(BlockPos picket, int n) {
        for (int[] d : new int[][]{{0, 0}, {2, 0}, {-2, 0}, {0, 2}, {0, -2}, {2, 2}}) if (n-- == 0)
            for (int dy : new int[]{0, 1, -1}) if (Doctors.canStand(level, picket.offset(d[0], dy, d[1]))) return picket.offset(d[0], dy, d[1]);
        return picket;
    }

    @Override
    List<String> intro() {
        return List.of("Your staff is on strike and stands outside with signs. Their rooms keep working, just without the sarcasm.",
                "Give each of them a Hospital Coffee (right-click) and they go back in. All of them back: " + Wallet.format(KAS_EACH * strikers.size()) + " for the kas.");
    }

    @Override String subtitle() { return "What do we want? Coffee!"; }

    @Override
    String objective() {
        long out = strikers.stream().filter(s -> !s.convinced).count();
        return out == 0 ? "everybody is going back in" : out + (out == 1 ? " striker wants" : " strikers want") + " coffee";
    }

    @Override
    void second() {
        boolean change = level.getGameTime() / 20 % SLOGAN_SECONDS == 0;
        for (Striker s : strikers) {
            if (s.back) continue;
            if (s.convinced) {
                if (!s.entity.isAlive()) comeBack(s);
            } else if (change && s.entity.arrived()) {
                s.entity.setCustomName(Component.literal("📢 " + RandomEvents.pick(SLOGANS)).withStyle(s.role.color));
                if (!StaffNoise.quiet(hospital())) level.playSound(null, s.entity.blockPosition(), SoundEvents.VILLAGER_NO, SoundSource.NEUTRAL, 0.5f, 0.8f + level.getRandom().nextFloat() * 0.4f);
            }
        }
        if (strikers.stream().allMatch(s -> s.back)) RandomEvents.end(this);
    }

    private void comeBack(Striker s) {
        if (s.back) return;
        s.back = true;
        Doctors.comeBack(level, s.anchor, s.role, hospital());
    }

    @Override
    void click(ServerPlayer p, VisitorEntity who) {
        Striker s = strikers.stream().filter(x -> x.entity == who).findFirst().orElse(null);
        if (s == null || s.convinced) return;
        if (!Claims.isMember(p, hospital())) {
            RandomEvents.say(p, who, "You don't even work here. Are they hiring at yours?");
            return;
        }
        ItemStack held = p.getMainHandItem();
        if (!held.is(ModItems.COFFEE)) {
            RandomEvents.say(p, who, "No coffee, no care. A Hospital Coffee, in your hand, now.");
            return;
        }
        held.consume(1, p);
        s.convinced = true;
        helpers.add(p);
        MobRewards.pay(p, XP);
        who.setCustomName(Component.literal(s.role.displayName).withStyle(s.role.color));
        who.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.COFFEE));
        if (!StaffNoise.quiet(hospital())) level.playSound(null, who.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 1f, 1f);
        RandomEvents.say(p, who, "...Fine. But I'm drinking it slowly.");
        BlockPos home = Doctors.standNear(level, s.anchor);
        who.leave(home);
        if (!strikers.stream().allMatch(x -> x.convinced)) return;
        Kas.earn(hospital(), KAS_EACH * strikers.size());
        tell("The strike is over! Everybody goes back to work, slowly. +" + Wallet.format(KAS_EACH * strikers.size()) + " for the kas.", ChatFormatting.GREEN);
        RandomEvents.congratulate(this, helpers.stream().filter(h -> !h.hasDisconnected()).toList());   // it ends once they have walked in
    }

    /** They go in again, not away. */
    @Override
    void cleanUp() {
        for (Striker s : strikers) {
            if (s.entity.isAlive()) s.entity.discard();
            comeBack(s);
        }
    }

    @Override
    void timeUp() {
        if (strikers.stream().anyMatch(s -> !s.convinced)) tell("The strike is over. The union got a working group, and it meets in March.", ChatFormatting.GRAY);
    }
}
