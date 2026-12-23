package nl.hospimc.world;

import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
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
 * The Receptionist: a villager who stands next to every Reception Desk. Right-click her for the hospital upgrade
 * screen (same as right-clicking the desk). She can't be hurt, doesn't wander off and leaves when the desk is broken.
 */
public final class Receptionist {
    private Receptionist() {}

    public static final String TAG = "hospimc_receptionist";
    private static final String DESK_TAG = "hospimc_desk_";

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
            sl.playSound(null, entity.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 1f, 1.1f);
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

    private static String deskTag(BlockPos desk) {
        return DESK_TAG + desk.getX() + "_" + desk.getY() + "_" + desk.getZ();
    }

    private static List<Entity> near(ServerLevel level, BlockPos desk) {
        String tag = deskTag(desk);
        return level.getEntities((Entity) null, new AABB(desk).inflate(8), e -> e.entityTags().contains(TAG) && e.entityTags().contains(tag));
    }

    /** Makes sure the desk has its receptionist (spawns one on a free spot next to it). */
    public static void ensure(ServerLevel level, BlockPos desk) {
        if (!near(level, desk).isEmpty()) return;
        BlockPos spot = null;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos p = desk.relative(d);
            if (level.getBlockState(p).isAir() && level.getBlockState(p.above()).isAir() && !level.getBlockState(p.below()).isAir()) {
                spot = p;
                break;
            }
        }
        if (spot == null) return; // walled in: the desk still works on its own
        Villager v = Spawning.spawn(level, EntityTypes.VILLAGER, spot, NAMES[level.getRandom().nextInt(NAMES.length)], 20, TAG);
        if (v == null) return;
        v.addTag(deskTag(desk));
        v.setNoAi(true);
        v.setPermanentlyInvulnerable(true);
        v.setPersistenceRequired();
        v.setCustomName(Component.literal("💁 " + v.getCustomName().getString()).withStyle(ChatFormatting.AQUA));
        StaffLook.apply(v);
        v.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, net.minecraft.world.phys.Vec3.atCenterOf(desk));
    }

    /** The desk was broken: the receptionist goes home. */
    public static void remove(ServerLevel level, BlockPos desk) {
        for (Entity e : near(level, desk)) e.discard();
    }
}
