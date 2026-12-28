package nl.hospimc.world;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import nl.hospimc.block.FurnitureBlock;
import nl.hospimc.block.RoomBlock;
import nl.hospimc.registry.ModBlocks;
import nl.hospimc.registry.ModItems;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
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
 *   <li>Apotheker (Pharmacy), at the medicine cabinet: opens the shop, heals members within {@link #HEAL_RANGE} blocks.</li>
 *   <li>Boekhouder (Facturation), behind the billing counter: opens the shop. No bonus, only disapproval.</li>
 * </ul>
 * They don't move (they do turn, see {@link StaffGaze}), can't be hurt, and leave when their department stops working or their block is broken.
 * A hospital has at most one of each (so at most seven), however many room blocks or boards it places.
 * They are free with the department. What they wear and hold: {@link StaffLook}.
 * They move in when their department reaches level II (and its room block works).
 */
public final class Doctors {
    public enum Role {
        SPOEDARTS("Spoedarts", Rooms.Room.EMERGENCY, ChatFormatting.RED, () -> ModItems.COFFEE,
                "\"Another fall from a bike. Helmet? What helmet?\"",
                "\"Triage says Groen. The patient says it's the worst pain of his life.\"",
                "\"I haven't slept since Tuesday. What day is it?\"",
                "\"Bring back the loot, not just the patient's opinion on Google.\"",
                "\"If you die out there, I'm not doing the paperwork.\""),
        RADIOLOGISCH_TECHNOLOOG("Radiologisch technoloog", Rooms.Room.RADIOLOGY, ChatFormatting.AQUA, () -> ModItems.CONTRAST_INJECTOR,
                "\"I'm not allowed to say what I see. But maybe sit down first.\"",
                "\"Breathe in. Hold it. Hold it. Hold it... oh right, breathe.\"",
                "\"Any metal on you? The MRI still has the last guy's keys.\"",
                "\"No, I'm not the radioloog. He's in the dark somewhere. Follow the sighing.\"",
                "\"You moved. Again from the start.\""),
        KLINISCH_BIOLOOG("Klinisch bioloog", Rooms.Room.LAB, ChatFormatting.LIGHT_PURPLE, () -> ModItems.BLOOD_SAMPLE,
                "\"Hemolysed. Again. Who drew this?\"",
                "\"Your CRP is high. So is mine, I've been here since six.\"",
                "\"Results in 20 minutes. Lab minutes, that is.\"",
                "\"Yes, I can add a test. No, not on yesterday's tube.\"",
                "\"Bring me 6 Blood Samples and I'll write you a Casusverslag.\""),
        ANATOOM_PATHOLOOG("Anatoom-patholoog", Rooms.Room.PATHOLOGY, ChatFormatting.DARK_GRAY, () -> ModItems.BONE_SAW,
                "\"My patients never complain.\"",
                "\"Cause of death: greed. You went back for one more Ereloonnota.\"",
                "\"Knows everything, does everything, but always one day too late.\"",
                "\"Lunch? Sure, I'll eat right here.\"",
                "\"Die on a call and I'll get your loot back. Most of it. Some of it.\""),
        PSYCHIATER("Psychiater", Rooms.Room.PAAZ, ChatFormatting.LIGHT_PURPLE, () -> ModItems.PATIENT_FILE,
                "\"En hoe voelt u zich daarbij?\""),
        APOTHEKER("Apotheker", Rooms.Room.PHARMACY, ChatFormatting.GREEN, () -> ModItems.PILL_STRIP,
                "\"One tablet, three times a day. Not three tablets, one time a day. We talked about this.\"",
                "\"I can't read this prescription. Nobody can. Here, take these.\"",
                "\"The brand name costs triple. Same pill, nicer box.\"",
                "\"Out of stock. Everything is out of stock. Welcome to Belgium.\"",
                "\"Dafalgan? For a severed arm? ...Bruistablet or regular?\"",
                "\"Do you have your klevertje with you? No? Then it's full price, dokter.\""),
        BOEKHOUDER("Boekhouder", Rooms.Room.FACTURATIE, ChatFormatting.GOLD, () -> Items.STICK,   // looks like a stamp, see StaffLook
                "\"That's not reimbursed.\"",
                "\"Computer says no.\"",
                "\"Wrong form. The right form? Also wrong.\"",
                "\"One klevertje is upside down. I have to start over.\"",
                "\"You billed a consultation of 26 hours. On one day. Respect.\"",
                "\"I need this in triplicate. And then I need it to go away.\"");

        public final String displayName;
        public final Rooms.Room room;
        public final ChatFormatting color;
        final Supplier<Item> held;
        final String[] lines;

        Role(String displayName, Rooms.Room room, ChatFormatting color, Supplier<Item> held, String... lines) {
            this.displayName = displayName;
            this.room = room;
            this.color = color;
            this.held = held;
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
    public static final int BLOOD_PER_REPORT = 6, HEAL_RANGE = 6;

    private Doctors() {}

    public static void init() {
        StaffGaze.init();
        StaffNoise.init();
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
        // that high because older versions put them on the roof
        return level.getEntitiesOfClass(Mob.class, new AABB(pos).inflate(6, 16, 6), m -> m.entityTags().contains(role.tag()) && pos.equals(anchorOf(m)));
    }

    private static void ensure(ServerLevel level, BlockPos pos, Role role, boolean on, ServerPlayer viewer) {
        if (!level.isLoaded(pos)) return;
        if (EventStrike.isOut(Claims.ownerAt(level, pos), role)) on = false;
        List<Mob> there = near(level, pos, role);
        if (!on) {
            there.forEach(Entity::discard);
            return;
        }
        if (!there.isEmpty()) {
            // worlds from before a role was renamed: give the NPC its new name
            for (Mob m : there) if (m.getCustomName() == null || !m.getCustomName().getString().equals(role.displayName)) m.setCustomName(Component.literal(role.displayName).withStyle(role.color));
            // worlds from before staff appeared indoors: fetch the NPC from the roof
            for (Mob m : there) if (m.getY() - pos.getY() >= 2) {
                BlockPos inside = standNear(level, pos);
                if (inside != null) m.snapTo(inside.getX() + 0.5, inside.getY(), inside.getZ() + 0.5);
            }
            if (role == Role.BOEKHOUDER) for (Mob m : there) {   // the place behind the counter came free, or got built over
                BlockPos better = atCounter(level, pos);
                if (better == null && !(open(level, m.blockPosition()) && canStand(level, m.blockPosition()))) better = standNear(level, pos);
                if (better != null && !better.equals(m.blockPosition())) m.snapTo(better.getX() + 0.5, better.getY(), better.getZ() + 0.5, m.getYRot(), 0);   // StaffGaze turns them
            }
            if (viewer != null) say(viewer, role, role.lines[level.getRandom().nextInt(role.lines.length)]);
            return;
        }
        // One of each per hospital: a second lab bench or Spoedbord doesn't hire a second doctor.
        UUID owner0 = Claims.ownerAt(level, pos);
        if (owner0 == null) return;
        String ofTag = OWNER_TAG + owner0;
        List<Entity> left = new java.util.ArrayList<>();
        for (Entity e : level.getAllEntities()) {
            if (!e.entityTags().contains(role.tag()) || !e.entityTags().contains(ofTag) || !e.isAlive()) continue;
            BlockPos at = anchorOf(e);
            if (at != null && owner0.equals(Claims.ownerAt(level, at))) return;
            left.add(e);   // still at the old address after the hospital moved
        }
        left.forEach(Entity::discard);
        BlockPos spot = role == Role.SPOEDARTS ? nl.hospimc.block.SpoedbordBlock.besideFront(level, pos)
                : role == Role.BOEKHOUDER ? atCounter(level, pos) : null;
        if (spot == null) spot = standNear(level, pos);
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
        StaffLook.apply(doc);
        if (!doc.isSilent()) level.playSound(null, spot, SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 1f, 1f);
        UUID owner = Claims.ownerAt(level, pos);
        Component msg = Component.literal("🩺 A " + role.displayName + " reports for duty at the " + (role == Role.SPOEDARTS ? "Spoedbord: specialised calls unlocked!" : role.room.displayName + "!")).withStyle(ChatFormatting.GREEN);
        if (owner != null) for (ServerPlayer p : level.players()) if (Claims.isMember(p, owner)) p.sendSystemMessage(msg);
    }

    /** Behind the billing counter (its front looks at the customers), else beside it. Null if those are all blocked. */
    private static BlockPos atCounter(ServerLevel level, BlockPos counter) {
        BlockState s = level.getBlockState(counter);
        if (!(s.getBlock() instanceof RoomBlock)) return null;
        Direction front = s.getValue(FurnitureBlock.FACING);
        for (Direction d : List.of(front.getOpposite(), front.getClockWise(), front.getCounterClockWise())) {
            BlockPos at = counter.relative(d);
            if (open(level, at) && canStand(level, at)) return at;
        }
        return null;
    }

    /**
     * The closest floor to stand on in the same room as the block at pos: it searches through open air only, so never behind
     * a wall or on the roof. Not right in front of a room block if there's another place, or you can't click it. Null if walled in.
     */
    static BlockPos standNear(ServerLevel level, BlockPos pos) {
        Set<BlockPos> seen = new HashSet<>(Set.of(pos));
        ArrayDeque<BlockPos> todo = new ArrayDeque<>(seen);
        BlockPos inTheWay = null;
        while (!todo.isEmpty()) {
            BlockPos at = todo.poll();
            if (!at.equals(pos) && canStand(level, at)) {
                if (!blocksRoomBlock(level, at)) return at;
                if (inTheWay == null) inTheWay = at;
            }
            for (Direction d : Direction.values()) {
                BlockPos next = at.relative(d);
                int dy = next.getY() - pos.getY();
                if (dy < -3 || dy > 1 || next.distManhattan(pos) > 5 || !open(level, next) || !seen.add(next)) continue;
                todo.add(next);
            }
        }
        return inTheWay;
    }

    static boolean canStand(ServerLevel level, BlockPos at) {
        BlockState floor = level.getBlockState(at.below());
        return open(level, at.above()) && level.getFluidState(at).isEmpty()
                && floor.isFaceSturdy(level, at.below(), Direction.UP) && !(floor.getBlock() instanceof FurnitureBlock);   // not on the patient
    }

    /** Nothing in the way here, except maybe a carpet. */
    static boolean open(ServerLevel level, BlockPos at) {
        VoxelShape shape = level.getBlockState(at).getCollisionShape(level, at);
        return shape.isEmpty() || shape.max(Direction.Axis.Y) < 0.1;
    }

    private static boolean blocksRoomBlock(ServerLevel level, BlockPos at) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockState s = level.getBlockState(at.relative(d));
            if (s.getBlock() instanceof RoomBlock && s.getValue(FurnitureBlock.FACING) == d.getOpposite()) return true;
        }
        return false;
    }

    /** Everyone who is on duty in this hospital now. */
    static List<Mob> onDuty(ServerLevel level, UUID owner) {
        List<Mob> staff = new java.util.ArrayList<>();
        for (Entity e : level.getAllEntities()) if (e instanceof Mob m && m.isAlive() && Role.of(m) != null && m.entityTags().contains(OWNER_TAG + owner) && anchorOf(m) != null) staff.add(m);
        return staff;
    }

    /** Back at work after a strike, if the department still works. */
    static void comeBack(ServerLevel level, BlockPos anchor, Role role, UUID owner) {
        if (!level.isLoaded(anchor)) return;   // their room block calls them back
        BlockState s = level.getBlockState(anchor);
        if (role == Role.SPOEDARTS ? s.is(ModBlocks.SPOEDBORD) && Calls.hasSpoedarts(owner) : s.getBlock() instanceof RoomBlock && Rooms.working(owner, role.room) >= 2) ensure(level, anchor, role, true, null);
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

    /** The hospital a doctor works for now, or null. */
    static UUID hospitalOf(Entity e) {
        BlockPos at = anchorOf(e);
        return at == null ? null : Claims.ownerAt(e.level(), at);
    }

    private static void say(ServerPlayer p, Role role, String text) {
        p.sendOverlayMessage(Component.literal("🩺 " + role.displayName + ": " + text).withStyle(role.color));
    }

    // ── talking ──

    private static void talk(ServerPlayer p, Entity doc, Role role) {
        BlockPos anchor = anchorOf(doc);
        UUID owner = anchor == null ? null : Claims.ownerAt(p.level(), anchor);
        if (owner == null) {   // the hospital moved away or closed
            say(p, role, "\"Wait, they moved? Nobody tells me anything.\"");
            doc.discard();
            return;
        }
        if (!Claims.isMember(p, owner)) {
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
            case APOTHEKER, BOEKHOUDER -> {
                if (!(p.level().getBlockState(anchor).getBlock() instanceof nl.hospimc.block.RoomBlock shop)) { doc.discard(); return; }
                shop.openMenu(p, owner, anchor);
                say(p, role, role.lines[p.getRandom().nextInt(role.lines.length)]);
            }
        }
    }

    /** The Apotheker: Regeneration II for members nearby. Called every 2 seconds. */
    static void heal(ServerLevel level, Entity apotheker) {
        BlockPos anchor = anchorOf(apotheker);
        UUID owner = anchor == null ? null : Claims.ownerAt(level, anchor);
        if (owner == null || Rooms.working(owner, Rooms.Room.PHARMACY) < 2) return;
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, apotheker.getBoundingBox().inflate(HEAL_RANGE), p -> Claims.isMember(p, owner)))
            p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, 1, true, true, true));
    }

    // ── autopsy ──

    private static void autopsy(ServerPlayer p) {
        if (p.isSpectator() || p.isCreative()) return;
        UUID h = Claims.hospitalOf(p);
        int lvl = h == null ? 0 : Rooms.working(h, Rooms.Room.PATHOLOGY);
        if (lvl == 0 || !Calls.isOut(p)) return;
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
