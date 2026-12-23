package nl.hospimc.world;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.entity.Entity;
import nl.hospimc.HospiMC;

import java.util.Locale;

/**
 * The call bosses with a look of their own. On the server they stay the vanilla mob they always were; which look and which
 * pose is sent to the client, which draws them with client/boss/* (shapes: assets/hospimc/boss_shapes.txt, textures:
 * tools/boss_looks.py). What each one does in a fight: {@link BossMoves}.
 */
public enum BossLook {
    HYPOCHONDRIAC("The Hypochondriac"),
    DRUNK_STUDENT("Drunk Student at the ER"),
    CHIEF_RESIDENT("The Chief Resident"),
    ANGRY_MOTHER("The Patient's Angry Mother"),
    HEAD_NURSE_GODELIEVE("Head Nurse Godelieve"),
    BIG_PHARMA_REP("Big Pharma Rep"),
    MEDICAL_DIRECTOR("The Medical Director"),
    PROFESSOR_BOULPAEP("Professor Boulpaep"),
    PROFESSOR_BORON("Professor Boron"),
    MAGERE_HEIN("Magere Hein");

    /** The pose of a boss that is busy with its signature attack. */
    public enum Cast { NONE, SNEEZE, RAISE, THROW, SPREAD, CHARGE, FALLEN }

    /** Neither is saved: a boss that loads again gets its look back from its name, and starts its attack over. */
    private static final AttachmentType<String> LOOK = AttachmentRegistry.create(HospiMC.id("boss_look"),
            b -> b.syncWith(ByteBufCodecs.STRING_UTF8, AttachmentSyncPredicate.all()));
    /** The pose, and the game time it started: time * 16 + pose. */
    private static final AttachmentType<Long> CAST = AttachmentRegistry.create(HospiMC.id("boss_cast"),
            b -> b.syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.all()));

    /** The boss's name in {@link Calls}. */
    public final String bossName;

    BossLook(String bossName) { this.bossName = bossName; }

    public static void init() {}   // loads the class, so the attachments are known before anyone joins

    public String id() { return name().toLowerCase(Locale.ROOT); }

    /** The look that belongs to a boss's name, or null. */
    static BossLook named(String bossName) {
        for (BossLook l : values()) if (l.bossName.equals(bossName)) return l;
        return null;
    }

    public static BossLook of(Entity e) {
        String id = e.getAttached(LOOK);
        if (id == null) return null;
        for (BossLook l : values()) if (l.id().equals(id)) return l;
        return null;
    }

    void applyTo(Entity e) { e.setAttached(LOOK, id()); }

    static void setCast(Entity e, Cast cast) {
        if (cast == Cast.NONE) e.removeAttached(CAST);
        else e.setAttached(CAST, e.level().getGameTime() * 16 + cast.ordinal());
    }

    public static Cast cast(Entity e) {
        Long c = e.getAttached(CAST);
        return c == null ? Cast.NONE : Cast.values()[(int) (c % 16)];
    }

    public static long castStart(Entity e) { return e.getAttachedOrElse(CAST, 0L) / 16; }
}
