package nl.hospimc.world;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import nl.hospimc.career.Career;
import nl.hospimc.registry.ModItems;

/**
 * Ordinary hostile mobs out in the world are worth a little: +1 XP each (+5 for a rare ★ one, +15 for a ★★ one) and, rarely,
 * an Ereloonnota. Their item drops (blood samples, bandages, klevertjes...) are in PvpRules.
 * Event mobs pay through their own event, and calls pay their own, higher XP: see {@link Calls}.
 * Night-shift patients who are still around after dawn have no event left to pay for them, so they count as ordinary mobs.
 */
public final class MobRewards {
    public static final int XP = 1, RARE_XP = 5, TOUGH_XP = 15;

    private MobRewards() {}

    public static void init() {
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (!(entity instanceof Enemy) || !(source.getEntity() instanceof ServerPlayer p) || !(entity.level() instanceof ServerLevel level)) return;
            var tags = entity.entityTags();
            if (tags.contains(Calls.TAG) || tags.contains(Rampenplan.TAG) || tags.contains(OnCall.TAG) || (tags.contains(NightShift.TAG) && NightShift.isActive()) || tags.contains(Exams.TAG)
                    || tags.contains(Hospital.STAFF_TAG)) return;
            pay(p, tags.contains(ThemedMobs.TOUGH) ? TOUGH_XP : tags.contains(ThemedMobs.RARE) ? RARE_XP : XP);
            if (level.getRandom().nextFloat() < 0.03f) Block.popResource(level, entity.blockPosition(), new ItemStack(ModItems.ERELOONNOTA));
        });
    }

    /** Career XP for a kill, with a short "+1 XP" above the hotbar. */
    static void pay(ServerPlayer p, int xp) {
        Career.set(p, Career.get(p).addXp(xp));
        p.sendOverlayMessage(Component.literal("+" + xp + " XP").withStyle(ChatFormatting.GREEN));
    }
}
