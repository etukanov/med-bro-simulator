package nl.hospimc.world;

import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.phys.AABB;
import nl.hospimc.block.DeskBlockEntity;
import nl.hospimc.career.Career;
import nl.hospimc.career.Wallet;
import nl.hospimc.registry.ModBlocks;
import nl.hospimc.registry.ModItems;
import nl.hospimc.ui.Dossier;

import java.util.List;
import java.util.UUID;

/**
 * The Receptionist: a villager who stands behind every Reception Desk. Right-click them for the hospital upgrade
 * screen (same as right-clicking the desk). They can't be hurt, don't wander off and leave when the desk is broken.
 * The Hoofdgeneesheer picks their name and look in the Settings tab ({@link HospitalSettings}).
 */
public final class Receptionist {
    private Receptionist() {}

    public static final String TAG = "hospimc_receptionist";
    private static final String DESK_TAG = "hospimc_desk_";

    private static final String BADGE = "💁 ";

    /** The looks to choose from. texture = the file in textures/entity/staff, and their portrait in the menu. */
    public enum Look {
        CLASSIC("receptionist", "The Classic", "Blazer, scarf, and a headset on another call."),
        PATRICK("receptionist_patrick", "The Patrick", "Orange tie. Hair is on sick leave."),
        RETIRED("receptionist_retired", "Almost Retired", "14 more days. Not that anyone is counting."),
        STUDENT("receptionist_student", "The Jobstudent", "Earns €14 an hour, is worth €9."),
        NIGHT("receptionist_night", "The Night Shift", "Last saw daylight in October."),
        TENERIFE("receptionist_tenerife", "Back from Tenerife", "Still on holiday, mentally."),
        KERST("receptionist_kerst", "Christmas Party", "The party was three weeks ago.");

        public final String texture, displayName, joke;

        Look(String texture, String displayName, String joke) {
            this.texture = texture;
            this.displayName = displayName;
            this.joke = joke;
        }

        public static Look byName(String name) {
            for (Look l : values()) if (l.name().equals(name)) return l;
            return null;
        }
    }

    private static final String[] NAMES = {"Receptionist Ingrid", "Receptionist Martine", "Receptionist Chantal", "Receptionist Patrick", "Receptionist Nadia"};
    private static final String[] MEMBER_LINES = {
            "Goeiemorgen dokter! Uw koffie staat… nergens.",
            "Er staan 47 mensen in de wachtzaal. Fijne dag!",
            "De RIZIV heeft gebeld. Ik heb gezegd dat u in operatie was.",
            "Uw volgende afspraak is om 9u. Het is 9u45.",
            "Iemand heeft weer de printer kapot gemaakt."};
    private static final String[] KLEVERTJE_LINES = {
            "Eindelijk, iemand die zijn klevertjes wél bij heeft.",
            "Klevertje plakken, stempel erop, volgende!",
            "De mutualiteit betaalt terug. Ik schiet het wel voor.",
            "Deze plakt niet meer. Allez, voor deze keer."};
    private static final String[] STRANGER_LINES = {
            "Heeft u een afspraak? Nee? Neem een nummertje.",
            "Uw identiteitskaart en klevertje, alstublieft. …Nee, u mag niet binnen.",
            "De wachttijd is momenteel drie tot vijf werkdagen."};

    public static void init() {
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (!entity.entityTags().contains(TAG)) return InteractionResult.PASS;
            if (!(player instanceof ServerPlayer sp) || !(level instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
            BlockPos desk = deskOf(entity);
            UUID owner = desk == null ? null : Claims.ownerOfCore(sl, desk);
            if (desk == null || owner == null || !sl.getBlockState(desk).is(ModBlocks.RECEPTION_DESK)) {
                sp.sendOverlayMessage(Component.literal("\"Mijn balie is weg. Ik ga naar huis.\"").withStyle(ChatFormatting.GRAY));
                entity.discard();
                return InteractionResult.SUCCESS;
            }
            var random = sl.getRandom();
            if (!Claims.isMember(sp, owner)) {
                sp.sendOverlayMessage(Component.literal("\"" + STRANGER_LINES[random.nextInt(STRANGER_LINES.length)] + "\"").withStyle(ChatFormatting.RED));
                sp.sendSystemMessage(Component.literal("🚫 You are not part of " + Claims.baseName(owner) + ". Ask " + Claims.ownerName(owner)
                        + " for an invite (/medbro hospital invite " + sp.getPlainTextName() + ").").withStyle(ChatFormatting.RED));
                return InteractionResult.SUCCESS;
            }
            if (!entity.isSilent()) sl.playSound(null, entity.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 1f, 1.1f);
            if (sp.getMainHandItem().is(ModItems.KLEVERTJE)) { // klevertjes in hand: cash them in, also without Facturation
                sp.sendSystemMessage(Component.literal("\"" + KLEVERTJE_LINES[random.nextInt(KLEVERTJE_LINES.length)] + "\"").withStyle(ChatFormatting.AQUA));
                Shop.tradeKlevertjes(sp);
                return InteractionResult.SUCCESS;
            }
            String line = Career.countItem(sp, ModItems.KLEVERTJE) > 0
                    ? "Zijn dat klevertjes? Take them in your hand and give them to me: " + Wallet.format(Shop.KLEVERTJES.euros()) + " each."
                    : MEMBER_LINES[random.nextInt(MEMBER_LINES.length)];
            sp.sendOverlayMessage(Component.literal("\"" + line + "\"").withStyle(ChatFormatting.AQUA));
            if (!Dossier.open(sp, Dossier.Source.RECEPTION_DESK, desk, owner, "hospital") && sl.getBlockEntity(desk) instanceof DeskBlockEntity d) {
                sp.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inv, pl) -> new nl.hospimc.menu.DeskMenu(id, inv, d, owner),
                        Component.literal(Claims.baseName(owner))));
            }
            return InteractionResult.SUCCESS;
        });
    }

    private static BlockPos deskOf(Entity e) {
        for (String t : e.entityTags()) {
            if (!t.startsWith(DESK_TAG)) continue;
            String[] p = t.substring(DESK_TAG.length()).split("_");
            try {
                return new BlockPos(Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2]));
            } catch (RuntimeException ex) {
                return null;
            }
        }
        return null;
    }

    /** The hospital a receptionist works for, or null. */
    static UUID hospitalOf(Entity e) {
        BlockPos desk = deskOf(e);
        return desk == null ? null : Claims.ownerOfCore(e.level(), desk);
    }

    private static String deskTag(BlockPos desk) {
        return DESK_TAG + desk.getX() + "_" + desk.getY() + "_" + desk.getZ();
    }

    private static List<Entity> near(ServerLevel level, BlockPos desk) {
        String tag = deskTag(desk);
        return level.getEntities((Entity) null, new AABB(desk).inflate(8), e -> e.entityTags().contains(TAG) && e.entityTags().contains(tag));
    }

    /** Makes sure the desk has its receptionist, behind it if there is room (see {@link #spot}). */
    public static void ensure(ServerLevel level, BlockPos desk) {
        List<Entity> here = near(level, desk);
        if (!here.isEmpty()) {
            // Something stood behind the desk when they arrived, and it's gone now: take the proper place.
            Direction behind = behind(level, desk);
            Entity e = here.get(0);
            if (behind != null && !e.blockPosition().equals(desk.relative(behind)) && free(level, desk.relative(behind))) stand(e, desk.relative(behind), desk);
            return;
        }
        BlockPos spot = spot(level, desk);
        if (spot == null) return; // walled in: the desk still works on its own
        Villager v = Spawning.spawn(level, EntityTypes.VILLAGER, spot, randomName(level), 20, TAG);
        if (v == null) return;
        v.addTag(deskTag(desk));
        v.setNoAi(true);
        v.setPermanentlyInvulnerable(true);
        v.setPersistenceRequired();
        stand(v, spot, desk);
        StaffLook.apply(v);
    }

    private static Direction behind(ServerLevel level, BlockPos desk) {
        return level.getBlockEntity(desk) instanceof DeskBlockEntity d ? d.behind : null;
    }

    /** Behind the desk as seen by whoever placed it, else beside it, else in front of it. Null if every side is blocked. */
    private static BlockPos spot(ServerLevel level, BlockPos desk) {
        Direction b = behind(level, desk);
        if (b == null) b = Direction.NORTH; // desks from before the direction was remembered
        for (Direction d : List.of(b, b.getClockWise(), b.getCounterClockWise(), b.getOpposite()))
            if (free(level, desk.relative(d))) return desk.relative(d);
        return null;
    }

    private static boolean free(ServerLevel level, BlockPos p) {
        return level.getBlockState(p).isAir() && level.getBlockState(p.above()).isAir() && !level.getBlockState(p.below()).isAir();
    }

    /** Puts them on that spot, facing the desk (and the visitors on the other side). */
    private static void stand(Entity e, BlockPos spot, BlockPos desk) {
        float yaw = Direction.getApproximateNearest(desk.getX() - spot.getX(), 0, desk.getZ() - spot.getZ()).toYRot();
        e.snapTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, yaw, 0);
        e.setYHeadRot(yaw);
        e.setYBodyRot(yaw);
    }

    private static String randomName(ServerLevel level) { return NAMES[level.getRandom().nextInt(NAMES.length)]; }

    /**
     * Gives them the name and look the hospital chose, and returns the look. Without a choice they keep the name they
     * applied with, and only Patrick looks like Patrick.
     */
    static Look dress(Villager v) {
        String now = v.getName().getString().replace(BADGE, "");
        Look look = now.contains("Patrick") ? Look.PATRICK : Look.CLASSIC;
        BlockPos desk = deskOf(v);
        UUID hospital = desk == null ? null : Claims.ownerOfCore(v.level(), desk);
        if (hospital != null && v.level() instanceof ServerLevel level) {
            Look chosen = HospitalSettings.receptionistLook(hospital);
            String name = HospitalSettings.receptionistName(hospital);
            // A new name doesn't change the face.
            if (chosen == null && !name.isEmpty()) HospitalSettings.keepReceptionistLook(hospital, look);
            if (chosen != null) look = chosen;
            if (name.isEmpty()) name = List.of(NAMES).contains(now) ? now : randomName(level);
            now = name;
        }
        v.setCustomName(Component.literal(BADGE + now).withStyle(ChatFormatting.AQUA));
        return look;
    }

    /** The hospital's receptionist, if they are around (their chunk is loaded). */
    private static Villager of(MinecraftServer server, UUID hospital) {
        GlobalPos core = Claims.coreOf(hospital);
        ServerLevel level = core == null ? null : server.getLevel(core.dimension());
        if (level == null || !level.isLoaded(core.pos())) return null;
        for (Entity e : near(level, core.pos())) if (e instanceof Villager v) return v;
        return null;
    }

    /** The hospital chose another name or look: change it right away. If they aren't loaded, it happens when they are. */
    public static void refresh(MinecraftServer server, UUID hospital) {
        Villager v = of(server, hospital);
        if (v != null) StaffLook.apply(v);
    }

    /** The name on their badge now, or "" if there is no choice and nobody to ask. */
    public static String nameNow(MinecraftServer server, UUID hospital) {
        String chosen = HospitalSettings.receptionistName(hospital);
        Villager v = chosen.isEmpty() ? of(server, hospital) : null;
        return v == null ? chosen : v.getName().getString().replace(BADGE, "");
    }

    /** What they look like now, or null if there is no choice and nobody to look at. */
    public static Look lookNow(MinecraftServer server, UUID hospital) {
        Look chosen = HospitalSettings.receptionistLook(hospital);
        Villager v = chosen == null ? of(server, hospital) : null;
        return v == null ? chosen : dress(v);
    }

    /** The desk was broken: the receptionist goes home. */
    public static void remove(ServerLevel level, BlockPos desk) {
        for (Entity e : near(level, desk)) e.discard();
    }
}
