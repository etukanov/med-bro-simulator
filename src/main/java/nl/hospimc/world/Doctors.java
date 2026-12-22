package nl.hospimc.world;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import nl.hospimc.registry.ModBlocks;
import nl.hospimc.registry.ModItems;

import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Department doctors: NPCs that come with a working department and stand next to its block.
 * <ul>
 *   <li>Spoedarts (Emergency Department), at the Spoedbord: hands out specialised calls.</li>
 *   <li>Radiologisch technoloog (Radiology), at the MRI scanner: reveals each call's mini-boss; call mobs show through walls.</li>
 *   <li>Klinisch bioloog (Lab), at the lab bench: turns 6 Blood Samples into a Casusverslag; lab results on every extraction.</li>
 *   <li>Anatoom-patholoog (Pathology), at the autopsy table: autopsies of members who die on a call recover half their loot.</li>
 *   <li>Psychiater (PAAZ), at the couch: paid sessions, see {@link Paaz}.</li>
 * </ul>
 * They don't move, can't be hurt, and leave when their department stops working or their block is broken.
 * A hospital has at most one of each (so at most five), however many room blocks or boards it places.
 * They are free with the department and don't count against the hospital's staff cap.
 * They move in when their department reaches level II (and its room block works).
 */
public final class Doctors {
    public enum Role {
        SPOEDARTS("Spoedarts", Rooms.Room.EMERGENCY, ChatFormatting.RED, () -> ModItems.SCRUB_TOP, () -> ModItems.SCRUB_CAP,
                "\"Another fall from a bike. Helmet? What helmet?\"",
                "\"Triage says Groen. The patient says it's the worst pain of his life.\"",
                "\"I haven't slept since Tuesday. What day is it?\"",
                "\"Bring back the loot, not just the patient's opinion on Google.\"",
                "\"If you die out there, I'm not doing the paperwork.\""),
        RADIOLOGISCH_TECHNOLOOG("Radiologisch technoloog", Rooms.Room.RADIOLOGY, ChatFormatting.AQUA, () -> ModItems.WHITE_COAT, null,
                "\"I'm not allowed to say what I see. But maybe sit down first.\"",
                "\"Breathe in. Hold it. Hold it. Hold it... oh right, breathe.\"",
                "\"Any metal on you? The MRI still has the last guy's keys.\"",
                "\"No, I'm not the radioloog. He's in the dark somewhere. Follow the sighing.\"",
                "\"You moved. Again from the start.\""),
        KLINISCH_BIOLOOG("Klinisch bioloog", Rooms.Room.LAB, ChatFormatting.LIGHT_PURPLE, () -> ModItems.WHITE_COAT, null,
                "\"Hemolysed. Again. Who drew this?\"",
                "\"Your CRP is high. So is mine, I've been here since six.\"",
                "\"Results in 20 minutes. Lab minutes, that is.\"",
                "\"Yes, I can add a test. No, not on yesterday's tube.\"",
                "\"Bring me 6 Blood Samples and I'll write you a Casusverslag.\""),
        ANATOOM_PATHOLOOG("Anatoom-patholoog", Rooms.Room.PATHOLOGY, ChatFormatting.DARK_GRAY, () -> ModItems.SURGEON_GOWN, null,
                "\"My patients never complain.\"",
                "\"Cause of death: greed. You went back for one more Ereloonnota.\"",
                "\"Knows everything, does everything, but always one day too late.\"",
                "\"Lunch? Sure, I'll eat right here.\"",
                "\"Die on a call and I'll get your loot back. Most of it. Some of it.\""),
        PSYCHIATER("Psychiater", Rooms.Room.PAAZ, ChatFormatting.LIGHT_PURPLE, () -> ModItems.CONSULTANT_JACKET, () -> ModItems.CONSULTANT_GLASSES,
                "\"En hoe voelt u zich daarbij?\"");

        public final String displayName;
        public final Rooms.Room room;
        public final ChatFormatting color;
        final Supplier<Item> chest, head;
        final String[] lines;

        Role(String displayName, Rooms.Room room, ChatFormatting color, Supplier<Item> chest, Supplier<Item> head, String... lines) {
            this.displayName = displayName;
            this.room = room;
            this.color = color;
            this.chest = chest;
            this.head = head;
            this.lines = lines;
        }

        /** Saved on the NPC, so it must not change: the Radiologisch technoloog was called radioloog before. */
        public String tag() { return "hospimc_doctor_" + (this == RADIOLOGISCH_TECHNOLOOG ? "radioloog" : name().toLowerCase(java.util.Locale.ROOT)); }

        public static Role forRoom(Rooms.Room room) {
            for (Role r : values()) if (r.room == room && r != SPOEDARTS) return r;
            return null;
        }

        public static Role of(Entity e) {
            for (Role r : values()) if (e.entityTags().contains(r.tag())) return r;
            return null;
        }
    }

    public static final String TAG = "hospimc_doctor";
    private static final String ANCHOR_TAG = "hospimc_anchor_";
    private static final String OWNER_TAG = "hospimc_docof_";
    public static final int BLOOD_PER_REPORT = 6;

    private Doctors() {}

    public static void init() {
        UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            Role role = Role.of(entity);
            if (role == null) return InteractionResult.PASS;
            if (player instanceof ServerPlayer sp && hand == InteractionHand.MAIN_HAND) talk(sp, entity, role);
            return InteractionResult.SUCCESS;
        });
        // The autopsy: recover half the call loot of a member who dies on a call, before it hits the floor.
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
            if (entity instanceof ServerPlayer p) autopsy(p);
            return true;
        });
    }

    // ── spawning ──

    /** Room blocks call this every 5 seconds: their doctor shows up when the department works, and leaves when it doesn't. */
    public static void atRoom(ServerLevel level, BlockPos pos, Rooms.Room room, UUID owner) {
        Role role = Role.forRoom(room);
        if (role == null) return;
        boolean on = owner != null && Rooms.working(owner, room) >= 2;
        ensure(level, pos, role, on, null);
    }

    /** The Spoedbord calls this when it is opened: the Spoedarts reports for duty if the Emergency Department works. */
    public static void atBoard(ServerLevel level, BlockPos pos, UUID hospital, ServerPlayer viewer) {
        ensure(level, pos, Role.SPOEDARTS, Calls.hasSpoedarts(hospital), viewer);
    }

    private static List<Mob> near(ServerLevel level, BlockPos pos, Role role) {
        return level.getEntitiesOfClass(Mob.class, new AABB(pos).inflate(6), m -> m.entityTags().contains(role.tag()) && pos.equals(anchorOf(m)));
    }

    private static void ensure(ServerLevel level, BlockPos pos, Role role, boolean on, ServerPlayer viewer) {
        if (!level.isLoaded(pos)) return;
        List<Mob> there = near(level, pos, role);
        if (!on) {
            there.forEach(Entity::discard);
            return;
        }
        if (!there.isEmpty()) {
            // worlds from before a role was renamed: give the NPC its new name
            for (Mob m : there) if (m.getCustomName() == null || !m.getCustomName().getString().equals(role.displayName)) m.setCustomName(Component.literal(role.displayName).withStyle(role.color));
            if (viewer != null) say(viewer, role, role.lines[level.getRandom().nextInt(role.lines.length)]);
            return;
        }
        // One of each per hospital: a second lab bench or Spoedbord doesn't hire a second doctor.
        UUID owner0 = Claims.ownerAt(level, pos);
        if (owner0 == null) return;
        String ofTag = OWNER_TAG + owner0;
        for (Entity e : level.getAllEntities()) if (e.entityTags().contains(role.tag()) && e.entityTags().contains(ofTag) && e.isAlive()) return;
        BlockPos spot = Spawning.surfaceNear(level, pos, 1, 2);
        if (spot == null) spot = pos.above();
        Mob doc = Spawning.spawn(level, EntityTypes.VILLAGER, spot, role.displayName, 20, TAG);
        if (doc == null) return;
        doc.addTag(role.tag());
        doc.addTag(ofTag);
        doc.addTag(ANCHOR_TAG + pos.getX() + "_" + pos.getY() + "_" + pos.getZ());
        doc.setNoAi(true);
        doc.setPermanentlyInvulnerable(true);
        doc.setPersistenceRequired();
        doc.setCustomName(Component.literal(role.displayName).withStyle(role.color));
        if (role.chest != null) doc.setItemSlot(EquipmentSlot.CHEST, new ItemStack(role.chest.get()));
        if (role.head != null) doc.setItemSlot(EquipmentSlot.HEAD, new ItemStack(role.head.get()));
        level.playSound(null, spot, SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 1f, 1f);
        UUID owner = Claims.ownerAt(level, pos);
        Component msg = Component.literal("🩺 A " + role.displayName + " reports for duty at the " + (role == Role.SPOEDARTS ? "Spoedbord: specialised calls unlocked!" : role.room.displayName + "!")).withStyle(ChatFormatting.GREEN);
        if (owner != null) for (ServerPlayer p : level.players()) if (Claims.isMember(p, owner)) p.sendSystemMessage(msg);
    }

    /** The hospital is gone for good: its doctors leave. Those in unloaded chunks leave when their room block ticks again. */
    static void removeAll(ServerLevel level, UUID owner) {
        List<Entity> gone = new java.util.ArrayList<>();
        for (Entity e : level.getAllEntities()) if (e.entityTags().contains(OWNER_TAG + owner)) gone.add(e);
        gone.forEach(Entity::discard);
    }

    /** Removes the doctor that belongs to the block at pos. */
    public static void removeAt(ServerLevel level, BlockPos pos) {
        for (Role r : Role.values()) near(level, pos, r).forEach(Entity::discard);
    }

    /** The block a doctor belongs to, or null. */
    public static BlockPos anchorOf(Entity e) {
        for (String t : e.entityTags()) if (t.startsWith(ANCHOR_TAG)) {
            String[] xyz = t.substring(ANCHOR_TAG.length()).split("_");
            try { return new BlockPos(Integer.parseInt(xyz[0]), Integer.parseInt(xyz[1]), Integer.parseInt(xyz[2])); }
            catch (RuntimeException ex) { return null; }
        }
        return null;
    }

    private static void say(ServerPlayer p, Role role, String text) {
        p.sendOverlayMessage(Component.literal("🩺 " + role.displayName + ": " + text).withStyle(role.color));
    }

    // ── talking ──

    private static void talk(ServerPlayer p, Entity doc, Role role) {
        BlockPos anchor = anchorOf(doc);
        UUID owner = anchor == null ? null : Claims.ownerAt(p.level(), anchor);
        if (owner == null || !Claims.isMember(p, owner)) {
            say(p, role, "\"Are you even employed here?\"");
            return;
        }
        switch (role) {
            case SPOEDARTS -> {
                if (anchor == null || !p.level().getBlockState(anchor).is(ModBlocks.SPOEDBORD)) { doc.discard(); return; }
                nl.hospimc.block.SpoedbordBlock.open(p, anchor);
            }
            case RADIOLOGISCH_TECHNOLOOG -> {
                String s = Calls.statusLine(p);
                say(p, role, s != null ? "\"Scan of your current call: " + s + ". The radioloog will read it. Eventually.\""
                        : role.lines[p.getRandom().nextInt(role.lines.length)] + " (I put the mini-boss on every call on the Spoedbord.)");
            }
            case KLINISCH_BIOLOOG -> {
                int have = nl.hospimc.career.Career.countItem(p, ModItems.BLOOD_SAMPLE);
                int reports = have / BLOOD_PER_REPORT;
                if (reports == 0) {
                    say(p, role, "\"Bring me " + BLOOD_PER_REPORT + " Blood Samples and I'll write you a Casusverslag. You have " + have + ".\"");
                    return;
                }
                nl.hospimc.career.Career.removeItem(p, ModItems.BLOOD_SAMPLE, reports * BLOOD_PER_REPORT);
                nl.hospimc.career.Career.give(p, new ItemStack(ModItems.CASUSVERSLAG, reports));
                p.level().playSound(null, p.blockPosition(), SoundEvents.BREWING_STAND_BREW, SoundSource.PLAYERS, 1f, 1.2f);
                say(p, role, "\"Analysed " + reports * BLOOD_PER_REPORT + " samples. Only " + (1 + p.getRandom().nextInt(reports * 2 + 1))
                        + " were hemolysed. Here: " + reports + " Casusverslag" + (reports > 1 ? "en" : "") + ".\"");
            }
            case ANATOOM_PATHOLOOG -> say(p, role, role.lines[p.getRandom().nextInt(role.lines.length)]);
            case PSYCHIATER -> {
                if (!(p.level().getBlockState(anchor).getBlock() instanceof nl.hospimc.block.RoomBlock couch)) { doc.discard(); return; }
                couch.openMenu(p, owner, anchor);
                say(p, role, role.lines[0]);
            }
        }
    }

    // ── autopsy ──

    private static void autopsy(ServerPlayer p) {
        if (p.isSpectator() || p.isCreative()) return;
        UUID h = Claims.hospitalOf(p);
        int lvl = h == null ? 0 : Rooms.working(h, Rooms.Room.PATHOLOGY);
        if (lvl == 0 || !Calls.onCall(p)) return;
        // Level I: an intern (a quarter); II: the Anatoom-patholoog (half); III: everything.
        int pct = switch (lvl) { case 1 -> 25; case 2 -> 50; default -> 100; };
        int notas = nl.hospimc.career.Career.countItem(p, ModItems.ERELOONNOTA) * pct / 100;
        int reports = nl.hospimc.career.Career.countItem(p, ModItems.CASUSVERSLAG) * pct / 100;
        if (notas + reports == 0) return;
        nl.hospimc.career.Career.removeItem(p, ModItems.ERELOONNOTA, notas);
        nl.hospimc.career.Career.removeItem(p, ModItems.CASUSVERSLAG, reports);
        if (notas > 0) Rooms.deliver(h, new ItemStack(ModItems.ERELOONNOTA, notas));
        if (reports > 0) Rooms.deliver(h, new ItemStack(ModItems.CASUSVERSLAG, reports));
        p.sendSystemMessage(Component.literal((lvl == 1 ? "⚰ Intern pathology: \"Uh, autopsy done? I think?" : "⚰ Anatoom-patholoog: \"Autopsy done.") + " Cause of death: greed. I recovered " + notas + " Ereloonnota's and "
                + reports + " Casusverslagen from your pockets; they're in the desk storage." + (pct < 100 ? " The rest is still out there." : "") + "\"").withStyle(ChatFormatting.DARK_GRAY));
    }
}
