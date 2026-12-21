package nl.hospimc.world;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.server.level.ServerPlayer;
import nl.hospimc.HospiMC;

/** Per-player display preferences, saved with the player and kept on death. */
public final class Prefs {
    public static final AttachmentType<Boolean> HUD_OFF = AttachmentRegistry.create(HospiMC.id("hud_off"), b -> b.persistent(Codec.BOOL).copyOnDeath());
    public static final AttachmentType<Boolean> AREA_MESSAGES_OFF = AttachmentRegistry.create(HospiMC.id("area_messages_off"), b -> b.persistent(Codec.BOOL).copyOnDeath());

    private Prefs() {}

    public static void init() {}

    public static boolean off(ServerPlayer p, AttachmentType<Boolean> t) { return Boolean.TRUE.equals(p.getAttached(t)); }

    /** Flips the preference; returns true if the feature is now on. */
    public static boolean toggle(ServerPlayer p, AttachmentType<Boolean> t) {
        boolean nowOff = !off(p, t);
        if (nowOff) p.setAttached(t, true); else p.removeAttached(t);
        return !nowOff;
    }
}
