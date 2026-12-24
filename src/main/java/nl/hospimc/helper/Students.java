package nl.hospimc.helper;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import nl.hospimc.HospiMC;
import nl.hospimc.career.Career;
import nl.hospimc.registry.ModItems;
import nl.hospimc.world.Advancements;
import nl.hospimc.world.Calls;
import nl.hospimc.world.Claims;
import nl.hospimc.world.DayLength;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The Stagiair: a student who follows you on every call and carries a second bag of loot. Free, because students don't get paid.
 * Sign their internship papers once at the Spoedbord (from ASO/HAIO/ANIOS) and they come along until you send them away.
 *
 * They don't fight. Now and then the sight of blood is too much and they faint, bag and all, and stay down until somebody
 * picks them up; that also happens when you die. If they are knocked out for real, the bag lies on the ground and the faculty
 * sends nobody else that day.
 *
 * Who is out with you, and everything in the bag, is saved on you ({@link #OUT}), so nothing is lost by logging off or a restart.
 */
public final class Students {
    /** Rank tier of ASO, HAIO and ANIOS. */
    public static final int MIN_TIER = 4;
    private static final int ROWS = 2, SIZE = ROWS * 9;
    private static final double REACH = 5, LOST = 48;

    /** A student away from the hospital: health, the call's triage colour, where they lie (if they fainted) and the bag. */
    private record Out(float health, int triage, Optional<GlobalPos> lying, List<ItemStack> bag) {
        static final Codec<Out> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.FLOAT.fieldOf("health").forGetter(Out::health),
                Codec.INT.fieldOf("triage").forGetter(Out::triage),
                GlobalPos.CODEC.optionalFieldOf("lying").forGetter(Out::lying),
                ItemStack.OPTIONAL_CODEC.listOf().fieldOf("bag").forGetter(Out::bag)).apply(i, Out::new));
    }

    private static final AttachmentType<Boolean> SIGNED = AttachmentRegistry.create(HospiMC.id("student_signed"), b -> b.persistent(Codec.BOOL).copyOnDeath());
    /** The in-game day on which this player's student was knocked out. */
    private static final AttachmentType<Long> DAY_OFF = AttachmentRegistry.create(HospiMC.id("student_day_off"), b -> b.persistent(Codec.LONG).copyOnDeath());
    private static final AttachmentType<Out> OUT = AttachmentRegistry.create(HospiMC.id("student_out"), b -> b.persistent(Out.CODEC).copyOnDeath());

    private static final class Shift {
        final UUID player;
        final int triage;
        final SimpleContainer bag;
        float health = -1;
        GlobalPos lying;
        HelperEntity entity;
        boolean over;

        Shift(UUID player, int triage) {
            this.player = player;
            this.triage = triage;
            this.bag = new SimpleContainer(SIZE) {
                @Override public void setChanged() {
                    super.setChanged();
                    save(Shift.this);
                }

                @Override public boolean stillValid(Player p) {
                    return !over && lying == null && entity != null && entity.isAlive() && entity.level() == p.level() && entity.distanceToSqr(p) < 64;
                }
            };
        }
    }

    private static final Map<UUID, Shift> SHIFTS = new HashMap<>();
    private static MinecraftServer server;

    private Students() {}

    public static void init() {
        ServerPlayerEvents.JOIN.register(p -> {
            Out out = p.getAttached(OUT);
            if (out == null || SHIFTS.containsKey(p.getUUID())) return;
            Shift s = new Shift(p.getUUID(), out.triage);
            // Before the bag is filled: every change to it is saved again, with all of this.
            s.health = out.health;
            s.lying = out.lying.orElse(null);
            for (int i = 0; i < SIZE && i < out.bag.size(); i++) s.bag.getItems().set(i, out.bag.get(i).copy());
            SHIFTS.put(p.getUUID(), s);
        });
        ServerPlayerEvents.LEAVE.register(p -> {
            Shift s = SHIFTS.remove(p.getUUID());
            if (s == null) return;
            remember(s);
            write(p, s);
            s.over = true;
            if (s.entity != null) s.entity.discard();
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((e, source) -> {
            if (!(e instanceof ServerPlayer p)) return;
            Shift s = SHIFTS.get(p.getUUID());
            if (s != null && s.lying == null && s.entity != null && s.entity.isAlive()) s.entity.collapse();
        });
    }

    public static void setServer(MinecraftServer s) { server = s; }

    public static void clear() { SHIFTS.clear(); }

    // ── saving ──

    private static void remember(Shift s) {
        if (s.entity == null || !s.entity.isAlive()) return;
        s.health = s.entity.getHealth();
        if (s.lying != null) s.lying = GlobalPos.of(s.entity.level().dimension(), s.entity.blockPosition());
    }

    private static void save(Shift s) {
        ServerPlayer p = online(s.player);
        if (p != null && !s.over) write(p, s);
    }

    private static void write(ServerPlayer p, Shift s) {
        List<ItemStack> bag = new ArrayList<>();
        for (int i = 0; i < SIZE; i++) bag.add(s.bag.getItem(i).copy());
        p.setAttached(OUT, new Out(s.health, s.triage, Optional.ofNullable(s.lying), bag));
    }

    private static ServerPlayer online(UUID id) { return server == null || id == null ? null : server.getPlayerList().getPlayer(id); }

    // ── the papers, at the Spoedbord ──

    public static boolean signed(ServerPlayer p) { return p.getAttachedOrElse(SIGNED, false); }

    public static boolean isOut(ServerPlayer p) { return SHIFTS.containsKey(p.getUUID()); }

    private static boolean dayOff(ServerPlayer p) {
        Long day = p.getAttached(DAY_OFF);
        return day != null && server != null && day == DayLength.dayNumber(server.overworld());
    }

    /** Where p's student fainted, as text; null if they are on their feet (or not out). */
    public static String lyingAt(ServerPlayer p) {
        Shift s = SHIFTS.get(p.getUUID());
        if (s == null || s.lying == null) return null;
        var pos = s.lying.pos();
        return "X " + pos.getX() + ", Y " + pos.getY() + ", Z " + pos.getZ() + dimension(s.lying);
    }

    private static String dimension(GlobalPos at) {
        return at.dimension() == Level.NETHER ? " in the Nether" : at.dimension() == Level.END ? " in the End" : "";
    }

    /** Why p can't take a student along, or null. */
    public static String blocker(ServerPlayer p) {
        if (Career.rank(p).tier < MIN_TIER) return "Only an ASO, HAIO, ANIOS or higher may supervise students.";
        if (dayOff(p)) return "Yours is recovering. The faculty sends a new one tomorrow.";
        return null;
    }

    /** Signs p's student up for every call from now on, or sends them away again. */
    public static void toggle(ServerPlayer p) {
        if (isOut(p)) return;
        HelperType t = HelperType.STAGIAIR;
        if (signed(p)) {
            p.removeAttached(SIGNED);
            p.sendSystemMessage(Component.literal("👋 Your Stagiair stays home from now on. \"Does this still count as attendance?\"").withStyle(ChatFormatting.YELLOW));
            return;
        }
        String why = blocker(p);
        if (why != null) {
            p.sendOverlayMessage(Component.literal(why).withStyle(ChatFormatting.RED));
            return;
        }
        p.setAttached(SIGNED, true);
        p.level().playSound(null, p.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.PLAYERS, 1f, 1.3f);
        p.sendSystemMessage(Component.literal("🎒 You signed the internship papers. Your " + t.displayName + " comes along on every call and carries "
                + SIZE + " extra stacks. Right-click them to open the bag.").withStyle(ChatFormatting.GREEN));
    }

    /** Leaves a student who fainted somewhere out of reach to the faculty. The bag is gone. */
    public static void giveUp(ServerPlayer p) {
        Shift s = SHIFTS.get(p.getUUID());
        if (s == null || s.lying == null) return;
        s.bag.clearContent();
        end(s, p);
        p.sendSystemMessage(Component.literal("📋 The faculty collected your Stagiair. The bag was not on the form.").withStyle(ChatFormatting.YELLOW));
    }

    // ── the call ──

    /** These players are on a call from now on: whoever signed for a student takes them along. */
    public static void start(Iterable<UUID> players, int triage) {
        for (UUID id : players) {
            ServerPlayer p = online(id);
            // One who is still out from the last call stays the one: walking along, or lying somewhere.
            if (p == null || !signed(p) || SHIFTS.containsKey(id) || Career.rank(p).tier < MIN_TIER) continue;
            if (dayOff(p)) {
                p.sendSystemMessage(Component.literal("🎒 No Stagiair today: yours is still recovering.").withStyle(ChatFormatting.GRAY));
                continue;
            }
            Shift s = new Shift(id, triage);
            SHIFTS.put(id, s);
            write(p, s);
        }
    }

    /** p is home and off the call: a student who is with them hands over the bag and goes to class. */
    public static void home(ServerPlayer p) {
        Shift s = SHIFTS.get(p.getUUID());
        if (s == null || s.lying != null || !p.isAlive() || Calls.onCall(p)) return;
        UUID h = Claims.hospitalOf(p);
        if (h != null && !Calls.isHome(p, h)) return;
        List<ItemStack> bag = s.bag.removeAllItems();
        end(s, p);
        bag.sort((a, b) -> Boolean.compare(b.is(ModItems.ERELOONNOTA), a.is(ModItems.ERELOONNOTA)));   // the invoices are filed from your inventory
        boolean dropped = false;
        for (ItemStack stack : bag) {
            dropped |= !giveAll(p, stack);
        }
        p.sendSystemMessage(Component.literal("👋 Stagiair: " + (bag.isEmpty() ? "\"Nothing to carry today. Can I go to class?\""
                : "\"Here's your bag. It was VERY heavy.\"" + (dropped ? " (What didn't fit is at your feet.)" : ""))).withStyle(HelperType.STAGIAIR.color));
    }

    /** Drops what doesn't fit, also when part of the stack did (Inventory.add says true then). Returns whether all of it fit. */
    private static boolean giveAll(ServerPlayer p, ItemStack stack) {
        p.getInventory().add(stack);
        if (stack.isEmpty()) return true;
        p.drop(stack, false, Prediction.SERVER_ONLY);
        return false;
    }

    private static void end(Shift s, ServerPlayer p) {
        s.over = true;
        SHIFTS.remove(s.player);
        p.removeAttached(OUT);
        Helpers.sendOff(s.entity);
        s.entity = null;
    }

    /** An operator reset p's career: they keep what's in the bag, like the rest of their items. */
    public static void forget(ServerPlayer p) {
        Shift s = SHIFTS.get(p.getUUID());
        if (s != null) {
            List<ItemStack> bag = s.bag.removeAllItems();
            end(s, p);
            for (ItemStack stack : bag) giveAll(p, stack);
        }
        p.removeAttached(SIGNED);
        p.removeAttached(DAY_OFF);
    }

    /** Knocked out for real: the bag is on the ground for whoever wants it. */
    static void onDeath(HelperEntity e) {
        Shift s = e.employerId() == null ? null : SHIFTS.get(e.employerId());
        if (s == null || s.entity != e || !(e.level() instanceof ServerLevel level)) return;
        for (ItemStack stack : s.bag.removeAllItems()) e.spawnAtLocation(level, stack);
        s.over = true;
        SHIFTS.remove(s.player);
        ServerPlayer p = online(s.player);
        if (p == null) return;
        p.removeAttached(OUT);
        p.setAttached(DAY_OFF, DayLength.dayNumber(level.getServer().overworld()));
        p.sendSystemMessage(Component.literal("☠ Your Stagiair was knocked out at X " + e.getBlockX() + ", Z " + e.getBlockZ()
                + ". The bag is lying there, and the faculty won't send another one today.").withStyle(ChatFormatting.RED));
    }

    public static void tick(MinecraftServer srv) {
        if (SHIFTS.isEmpty()) return;
        int t = srv.getTickCount();
        for (Shift s : List.copyOf(SHIFTS.values())) {
            ServerPlayer p = online(s.player);
            if (p == null) continue;
            remember(s);
            if (t % 100 == 0) write(p, s);
            if (t % 10 != 0) continue;
            if (s.lying != null) {
                lying(srv, s, p, t);
                continue;
            }
            if (!p.isAlive() || p.isSpectator()) continue;
            home(p);
            if (s.over) continue;
            if (s.entity == null || s.entity.isRemoved() || s.entity.level() != p.level() || s.entity.distanceToSqr(p) >= LOST * LOST) {
                if (s.entity != null && !s.entity.isRemoved()) s.entity.discard();
                boolean first = s.health < 0;
                s.entity = Helpers.place(p, Claims.hospitalOf(p), HelperType.STAGIAIR, s.triage, s.health);
                if (first && s.entity != null) s.entity.say(p);
            }
            if (s.entity != null) pickUpLoot(s, p);
        }
    }

    /** They stay where they fell. Their chunk may unload, so the entity comes back as soon as something ticks there again. */
    private static void lying(MinecraftServer srv, Shift s, ServerPlayer p, int t) {
        if (s.entity == null || s.entity.isRemoved()) {
            ServerLevel level = srv.getLevel(s.lying.dimension());
            if (level != null && level.isPositionEntityTicking(s.lying.pos())) {
                s.entity = Helpers.place(level, s.lying.pos(), p, Claims.hospitalOf(p), HelperType.STAGIAIR, s.triage, s.health);
                if (s.entity != null) s.entity.lieDown();
            }
        }
        if (t % 100 != 0 || !p.isAlive()) return;
        boolean here = p.level().dimension() == s.lying.dimension();
        if (here && p.blockPosition().distSqr(s.lying.pos()) < 36) return;
        p.sendOverlayMessage(Component.literal("💫 Your Stagiair is still lying on the ground (" + (here ? Calls.distanceText(p, s.lying.pos())
                : s.lying.dimension() == Level.OVERWORLD ? "in the overworld" : dimension(s.lying).strip()) + ")").withStyle(HelperType.STAGIAIR.color));
    }

    /** What doesn't fit in your own pockets goes in the bag. Not what a player threw away on purpose. */
    private static void pickUpLoot(Shift s, ServerPlayer p) {
        if (p.getInventory().getFreeSlot() >= 0) return;
        for (ItemEntity item : s.entity.level().getEntitiesOfClass(ItemEntity.class, s.entity.getBoundingBox().inflate(REACH),
                i -> i.isAlive() && !i.hasPickUpDelay() && !(i.getOwner() instanceof Player))) {
            ItemStack stack = item.getItem();
            if (p.getInventory().getSlotWithRemainingSpace(stack) >= 0 || !s.bag.canAddItem(stack)) continue;
            int before = stack.getCount();
            ItemStack left = s.bag.addItem(stack.copy());
            s.entity.take(item, before - left.getCount());
            if (left.isEmpty()) item.discard();
            else item.setItem(left);
        }
    }

    // ── fainting ──

    /** A call patient died: the student may have been too close to it. */
    public static void patientDied(Entity patient) {
        for (Shift s : SHIFTS.values())
            if (s.entity != null && s.entity.isAlive() && s.entity.level() == patient.level() && s.entity.distanceToSqr(patient) < 36) s.entity.seeBlood();
    }

    static void fainted(HelperEntity e) {
        Shift s = SHIFTS.get(e.employerId());
        if (s == null || s.entity != e) return;
        s.lying = GlobalPos.of(e.level().dimension(), e.blockPosition());
        save(s);
        ServerPlayer p = online(s.player);
        if (p == null) return;
        if (p.isAlive()) p.sendOverlayMessage(Component.literal("💫 Your Stagiair saw blood and fainted. Right-click to pick them up!").withStyle(HelperType.STAGIAIR.color));
        else p.sendSystemMessage(Component.literal("💫 Your Stagiair saw you go down and fainted on the spot, bag and all. Go and pick them up before somebody else finds it.").withStyle(ChatFormatting.YELLOW));
    }

    static void pickedUp(HelperEntity e, ServerPlayer by) {
        Shift s = SHIFTS.get(e.employerId());
        if (s == null || s.entity != e) return;
        s.lying = null;
        save(s);
        Advancements.grant(by, "student_fainted");
    }

    static void openBag(HelperEntity e, ServerPlayer p) {
        Shift s = SHIFTS.get(e.employerId());
        if (s == null || s.entity != e) return;
        p.openMenu(new SimpleMenuProvider((id, inv, who) -> new ChestMenu(MenuType.GENERIC_9x2, id, inv, s.bag, ROWS), Component.literal("Your Stagiair's bag")));
    }

    /** How many of this item p's student carries. */
    public static int countItem(ServerPlayer p, Item item) {
        Shift s = SHIFTS.get(p.getUUID());
        return s == null ? 0 : s.bag.countItem(item);
    }
}
