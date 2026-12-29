package nl.hospimc.world;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import nl.hospimc.HospiMC;
import nl.hospimc.career.Career;
import nl.hospimc.registry.ModEffects;
import nl.hospimc.registry.ModItems;

/**
 * The finale, started and stopped by an admin (/medbro admin pandemic start|stop).
 * An infection spreads between players and from hostile mobs. Everyone races to make the vaccine at a desk with a Lab;
 * the first to do it is announced and gets a big XP bonus.
 */
public final class Pandemic {
    /** Saved on the overworld: 0 = off, 1 = running, 2 = running and the cure has been found. */
    public static final AttachmentType<Integer> STATE = AttachmentRegistry.create(
            HospiMC.id("pandemic"), b -> b.persistent(Codec.INT).initializer(() -> 0));

    private static final int INFECTION_TICKS = 20 * 60 * 20;
    private static final int IMMUNITY_TICKS = 20 * 60 * 20;
    private static MinecraftServer server;

    private Pandemic() {}

    public static void init() {}

    public static void setServer(MinecraftServer s) { server = s; }

    private static int state() { return server == null ? 0 : server.overworld().getAttachedOrElse(STATE, 0); }

    public static boolean active() { return state() > 0; }

    public static void start(MinecraftServer s) {
        s.overworld().setAttached(STATE, 1);
        s.getPlayerList().broadcastSystemMessage(Component.literal("☣ PANDEMIC! A new infection is spreading across the land.").withStyle(ChatFormatting.DARK_GREEN, ChatFormatting.BOLD), false);
        s.getPlayerList().broadcastSystemMessage(Component.literal("Keep your distance, avoid the infected and race to develop the vaccine: right-click the Lab Bench of a hospital with a working Lab.").withStyle(ChatFormatting.GREEN), false);
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            p.level().playSound(null, p.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.AMBIENT, 1f, 0.5f);
        }
        // Patient zero: one random player starts infected.
        var players = s.getPlayerList().getPlayers();
        if (!players.isEmpty()) infect(players.get(s.overworld().getRandom().nextInt(players.size())));
    }

    public static void stop(MinecraftServer s) {
        s.overworld().setAttached(STATE, 0);
        for (ServerPlayer p : s.getPlayerList().getPlayers()) p.removeEffect(ModEffects.INFECTION);
        s.getPlayerList().broadcastSystemMessage(Component.literal("✅ The pandemic is over. Well done, doctors!").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), false);
    }

    public static boolean infect(LivingEntity e) {
        if (e.hasEffect(ModEffects.IMMUNITY) || e.hasEffect(ModEffects.INFECTION) || ArmorSets.wearsCovidSuit(e)) return false;
        if (e instanceof Player pl && (pl.isCreative() || pl.isSpectator())) return false;
        if (!e.addEffect(new MobEffectInstance(ModEffects.INFECTION, INFECTION_TICKS, 0))) return false;   // a second pair of gloves
        if (e instanceof ServerPlayer p) p.sendOverlayMessage(Component.literal("☣ You have been infected!").withStyle(ChatFormatting.DARK_GREEN));
        return true;
    }

    public static void tick(MinecraftServer s) {
        if (!active() || s.getTickCount() % 40 != 0) return;
        var r = s.overworld().getRandom();
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            if (!p.hasEffect(ModEffects.INFECTION)) {
                // Background exposure outside your own base.
                if (!Claims.isInOwnClaim(p) && r.nextFloat() < 0.004f) infect(p);
                continue;
            }
            p.level().sendParticles(ParticleTypes.SNEEZE, p.getX(), p.getY() + 1.6, p.getZ(), 3, 0.2, 0.1, 0.2, 0.02);
            for (ServerPlayer o : p.level().getEntitiesOfClass(ServerPlayer.class, p.getBoundingBox().inflate(3), x -> x != p)) {
                if (r.nextFloat() < 0.3f && infect(o)) {
                    o.sendSystemMessage(Component.literal("☣ " + p.getPlainTextName() + " coughed on you!").withStyle(ChatFormatting.DARK_GREEN));
                }
            }
        }
    }

    /** Hostile mobs can pass the infection on during a pandemic. */
    public static void onDamage(LivingEntity victim, net.minecraft.world.damagesource.DamageSource source) {
        if (active() && victim instanceof ServerPlayer && source.getEntity() instanceof Enemy && victim.getRandom().nextFloat() < 0.25f) {
            infect(victim);
        }
    }

    /** Desk menu: brew vaccines from the hospital's shared storage (needs a Lab). Vaccines go into the storage. */
    public static boolean brewFromStorage(ServerPlayer p, java.util.UUID owner, net.minecraft.world.Container storage) {
        if (!active()) return fail(p, "There is no pandemic right now.");
        if (Rooms.working(owner, Rooms.Room.LAB) < 1) return fail(p, "This hospital needs a working Lab to develop the vaccine.");
        if (Rooms.count(storage, ModItems.BLOOD_SAMPLE) < 3 || Rooms.count(storage, ModItems.TEXTBOOK) < 2
                || Rooms.count(storage, ModItems.ADRENALINE) < 1 || Rooms.count(storage, ModItems.ECTS) < 4) {
            return fail(p, "Put 3× Blood Sample, 2× Medical Textbook, 1× Adrenaline Shot and 4× ECTS Credit in the storage.");
        }
        Rooms.remove(storage, ModItems.BLOOD_SAMPLE, 3);
        Rooms.remove(storage, ModItems.TEXTBOOK, 2);
        Rooms.remove(storage, ModItems.ADRENALINE, 1);
        Rooms.remove(storage, ModItems.ECTS, 4);
        ItemStack rest = ((net.minecraft.world.SimpleContainer) storage).addItem(new ItemStack(ModItems.VACCINE, 3));
        if (!rest.isEmpty()) Career.give(p, rest);
        if (state() == 1) {
            server.overworld().setAttached(STATE, 2);
            Career.set(p, Career.get(p).addXp(300));
            server.getPlayerList().broadcastSystemMessage(Component.literal("💉 " + p.getPlainTextName() + " developed the first vaccine! (+300 XP)")
                    .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD), false);
        }
        p.sendOverlayMessage(Component.literal("💉 3 vaccines are in the desk storage.").withStyle(ChatFormatting.GREEN));
        return true;
    }

    public static void vaccinate(ServerPlayer p) {
        p.removeEffect(ModEffects.INFECTION);
        p.addEffect(new MobEffectInstance(ModEffects.IMMUNITY, IMMUNITY_TICKS, 0));
        p.sendOverlayMessage(Component.literal("💉 Vaccinated: immune for 20 minutes.").withStyle(ChatFormatting.AQUA));
    }

    private static boolean fail(ServerPlayer p, String msg) {
        p.sendOverlayMessage(Component.literal(msg).withStyle(ChatFormatting.RED));
        return false;
    }
}
