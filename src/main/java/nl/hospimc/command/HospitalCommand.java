package nl.hospimc.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import nl.hospimc.career.Rank;
import nl.hospimc.registry.ModItems;
import nl.hospimc.ui.Dossier;
import nl.hospimc.world.Claims;
import nl.hospimc.world.Hospital;
import nl.hospimc.world.Role;
import nl.hospimc.world.Rooms;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * /medbro hospital ...: who works in your hospital.
 * <pre>
 * /medbro hospital                 open the hospital menu (same as the U key)
 * /medbro hospital info            name, and who has which role
 * /medbro hospital invite <player> owner and managers: invite an online player (valid 5 minutes)
 * /medbro hospital accept|decline  answer an invite
 * /medbro hospital kick <player>   remove a member, online or offline (managers: only Artsen)
 * /medbro hospital role <player> manager|arts   owner only: hand out a role
 * /medbro hospital handover <player>   owner only: make a colleague the new owner, online or offline
 * /medbro hospital pay <euros>    everyone: put euros from your wallet in the hospital kas
 * /medbro hospital leave           members: quit your hospital
 * </pre>
 */
public final class HospitalCommand {
    private HospitalCommand() {}

    private record Invite(UUID owner, UUID from, long expires) {}

    private static final Map<UUID, Invite> INVITES = new HashMap<>();
    private static final long INVITE_MS = 5 * 60 * 1000;

    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("hospital")
                .executes(HospitalCommand::open)
                .then(Commands.literal("info").executes(HospitalCommand::info))
                .then(Commands.literal("invite").then(Commands.argument("player", EntityArgument.player()).executes(HospitalCommand::invite)))
                .then(Commands.literal("accept").executes(HospitalCommand::accept))
                .then(Commands.literal("decline").executes(HospitalCommand::decline))
                .then(Commands.literal("kick").then(Commands.argument("player", GameProfileArgument.gameProfile()).executes(HospitalCommand::kick)))
                .then(Commands.literal("role").then(Commands.argument("player", GameProfileArgument.gameProfile())
                        .then(Commands.literal("manager").executes(c -> role(c, true)))
                        .then(Commands.literal("arts").executes(c -> role(c, false)))))
                .then(Commands.literal("handover").then(Commands.argument("player", GameProfileArgument.gameProfile()).executes(HospitalCommand::handOver)))
                .then(Commands.literal("pay").then(Commands.argument("euros", net.minecraft.commands.arguments.IntegerArgument.integer(1)).executes(HospitalCommand::pay)))
                .then(Commands.literal("leave").executes(HospitalCommand::leave));
    }

    private static int open(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        if (!nl.hospimc.ui.Dossier.openHospital(p)) return info(c);
        return 1;
    }

    private static int fail(CommandContext<CommandSourceStack> c, String msg) {
        c.getSource().sendFailure(Component.literal(msg));
        return 0;
    }

    private static int pay(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        UUID h = Claims.hospitalOf(p);
        int euros = net.minecraft.commands.arguments.IntegerArgument.getInteger(c, "euros");
        String why = nl.hospimc.world.Kas.depositBlocker(p, h, euros);
        if (why != null) return fail(c, why);
        return nl.hospimc.world.Kas.deposit(p, h, euros) ? 1 : 0;
    }

    private static int info(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        UUID h = Claims.hospitalOf(p);
        if (h == null) return fail(c, "You don't work in a hospital. Ask an owner for an invite (any tier), or open your own praktijk at a Reception Desk from tier 5 (specialist or huisarts).");
        List<UUID> all = Claims.everyone(h);
        c.getSource().sendSuccess(() -> Component.literal("🏥 " + Hospital.name(h)).withStyle(ChatFormatting.AQUA)
                .append(Component.literal("  Hoofdgeneesheer: " + Claims.ownerName(h)).withStyle(ChatFormatting.GOLD)), false);
        if (all.size() == 1) c.getSource().sendSuccess(() -> Component.literal("No members yet. Invite one: /medbro hospital invite <player>").withStyle(ChatFormatting.GRAY), false);
        for (Role r : List.of(Role.ZIEKENHUISMANAGER, Role.ARTS)) {
            String names = String.join(", ", all.stream().filter(m -> Claims.role(h, m) == r).map(Claims::playerName).toList());
            if (!names.isEmpty()) c.getSource().sendSuccess(() -> Component.literal(r.displayName + ": " + names).withStyle(ChatFormatting.GRAY), false);
        }
        return all.size();
    }

    private static int invite(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        return invite(c.getSource().getPlayerOrException(), EntityArgument.getPlayer(c, "player")) ? 1 : 0;
    }

    private static boolean no(ServerPlayer p, String msg) {
        p.sendSystemMessage(Component.literal(msg).withStyle(ChatFormatting.RED));
        return false;
    }

    /** True if target has an open invite from this hospital. */
    public static boolean hasInvite(UUID target, UUID owner) {
        Invite inv = INVITES.get(target);
        return inv != null && inv.owner.equals(owner) && inv.expires >= System.currentTimeMillis();
    }

    /** Invites belong to one world: forget them when the server stops. */
    public static void clear() { INVITES.clear(); }

    /** The hospital is gone for good: its open invites are void. */
    static void forget(UUID owner) { INVITES.values().removeIf(i -> i.owner.equals(owner)); }

    /** Sends an invite with Accept/Decline buttons (the command and the Members tab). Tells p what went wrong if it can't. */
    public static boolean invite(ServerPlayer p, ServerPlayer target) {
        UUID h = Claims.hospitalOf(p);
        if (h == null) return no(p, "You don't have a hospital yet. From tier 5 (specialist or huisarts), right-click a Reception Desk to open your praktijk.");
        String why = Claims.managerBlocker(p, h, "invite people");
        if (why != null) return no(p, why);
        if (target == p) return no(p, "You already work here. Every day. Even weekends.");
        UUID theirs = Claims.hospitalOf(target);
        if (h.equals(theirs)) return no(p, target.getPlainTextName() + " already works here.");
        if (theirs != null) return no(p, target.getPlainTextName() + " works at " + Hospital.name(theirs) + ". They have to /medbro hospital leave first.");
        INVITES.put(target.getUUID(), new Invite(h, p.getUUID(), System.currentTimeMillis() + INVITE_MS));
        String name = Hospital.name(h);
        target.sendSystemMessage(Component.literal("📨 " + p.getPlainTextName() + " invites you to work at " + name + ". ").withStyle(ChatFormatting.AQUA)
                .append(button("[Accept]", "/medbro hospital accept", ChatFormatting.GREEN, "Join " + name))
                .append(Component.literal(" "))
                .append(button("[Decline]", "/medbro hospital decline", ChatFormatting.RED, "Politely refuse (they will be crushed)")));
        target.sendSystemMessage(Component.literal("(The invite is valid for 5 minutes. Contract terms: unpaid overtime.)").withStyle(ChatFormatting.DARK_GRAY));
        p.sendSystemMessage(Component.literal("📨 Invite sent to " + target.getPlainTextName() + ".").withStyle(ChatFormatting.GREEN));
        return true;
    }

    private static Component button(String label, String command, ChatFormatting color, String hover) {
        return Component.literal(label).withStyle(s -> s.withColor(color).withBold(true)
                .withClickEvent(new ClickEvent.RunCommand(command))
                .withHoverEvent(new HoverEvent.ShowText(Component.literal(hover))));
    }

    private static Invite takeInvite(ServerPlayer p) {
        Invite inv = INVITES.remove(p.getUUID());
        if (inv == null || inv.expires < System.currentTimeMillis()) return null;
        return inv;
    }

    private static int accept(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        Invite inv = takeInvite(p);
        if (inv == null) return fail(c, "You have no (valid) invite. Ask for a new one.");
        UUID theirs = Claims.hospitalOf(p);
        if (theirs != null) return fail(c, "You already work at " + Hospital.name(theirs) + ". Leave it first: /medbro hospital leave");
        if (!Claims.exists(inv.owner)) return fail(c, "That hospital doesn't exist any more.");
        if (!Claims.manages(inv.owner, inv.from)) return fail(c, Claims.playerName(inv.from) + " can't invite people to " + Hospital.name(inv.owner) + " any more. Ask for a new invite.");
        Claims.addMember(inv.owner, p.getUUID());
        Claims.rememberRank(p);
        Component msg = Component.literal("🎉 " + p.getPlainTextName() + " now works at " + Hospital.name(inv.owner) + ". Welcome to the team, collega!")
                .withStyle(ChatFormatting.GREEN);
        for (ServerPlayer o : c.getSource().getServer().getPlayerList().getPlayers()) if (Claims.isMember(o, inv.owner)) o.sendSystemMessage(msg);
        return 1;
    }

    private static int decline(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        Invite inv = takeInvite(p);
        if (inv == null) return fail(c, "You have no invite to decline.");
        ServerPlayer from = c.getSource().getServer().getPlayerList().getPlayer(inv.from);
        if (from != null) from.sendSystemMessage(Component.literal(p.getPlainTextName() + " declined your invite. They chose dermatology.").withStyle(ChatFormatting.GRAY));
        c.getSource().sendSuccess(() -> Component.literal("Invite declined.").withStyle(ChatFormatting.GRAY), false);
        return 1;
    }

    private static int kick(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        Collection<NameAndId> targets = GameProfileArgument.getGameProfiles(c, "player");
        int n = 0;
        for (NameAndId t : targets) if (kick(p, t.id(), t.name())) n++;
        return n;
    }

    /** Why p can't fire who from their hospital, or null if they can. */
    public static String kickBlocker(ServerPlayer p, UUID who, String name) {
        UUID h = Claims.hospitalOf(p);
        if (h == null) return "You don't work in a hospital.";
        Role mine = Claims.role(h, p.getUUID()), theirs = Claims.role(h, who);
        if (!mine.manages()) return Claims.managerBlocker(p, h, "fire people");
        if (who.equals(p.getUUID())) return mine == Role.HOOFDGENEESHEER ? "You can't kick yourself out of your own praktijk."
                : "You can't fire yourself. To quit: /medbro hospital leave";
        if (theirs == null) return name + " doesn't work here.";
        if (theirs == Role.HOOFDGENEESHEER) return "You can't fire the Hoofdgeneesheer. Nice try, though.";
        return mine.mayFire(theirs) ? null : Claims.ownerBlocker(p, h, "fire a " + theirs.displayName);
    }

    /** Removes a member from p's hospital and tells both of them. */
    public static boolean kick(ServerPlayer p, UUID who, String name) {
        String why = kickBlocker(p, who, name);
        if (why != null) return no(p, why);
        UUID h = Claims.hospitalOf(p);
        Claims.removeMember(h, who);
        nl.hospimc.helper.Helpers.leftHospital(who);
        p.sendSystemMessage(Component.literal("👋 " + name + " no longer works at " + Hospital.name(h) + ".").withStyle(ChatFormatting.GOLD));
        ServerPlayer kicked = p.level().getServer().getPlayerList().getPlayer(who);
        if (kicked != null) kicked.sendSystemMessage(Component.literal("📄 " + Hospital.name(h) + " has let you go. Your locker has been emptied into the hallway.").withStyle(ChatFormatting.RED));
        return true;
    }

    private static int role(CommandContext<CommandSourceStack> c, boolean manager) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        int n = 0;
        for (NameAndId t : GameProfileArgument.getGameProfiles(c, "player")) if (setManager(p, t.id(), t.name(), manager)) n++;
        return n;
    }

    /** Makes a member Ziekenhuismanager or Arts, and tells the whole hospital. */
    public static boolean setManager(ServerPlayer p, UUID who, String name, boolean manager) {
        UUID h = Claims.hospitalOf(p);
        if (h == null) return no(p, "You don't work in a hospital.");
        String why = Claims.ownerBlocker(p, h, "hand out roles");
        if (why != null) return no(p, why);
        Role now = Claims.role(h, who), next = manager ? Role.ZIEKENHUISMANAGER : Role.ARTS;
        if (now == null) return no(p, name + " doesn't work here.");
        if (now == Role.HOOFDGENEESHEER) return no(p, "You are the Hoofdgeneesheer. Somebody has to be.");
        if (now == next) return no(p, name + " already is " + next.displayName + ".");
        Claims.setManager(h, who, manager);
        Component msg = manager
                ? Component.literal("💼 " + name + " is now Ziekenhuismanager of " + Hospital.name(h) + ". The stethoscope has been swapped for a spreadsheet.").withStyle(ChatFormatting.GOLD)
                : Component.literal("🩺 " + name + " is Arts again at " + Hospital.name(h) + ". Back to seeing patients.").withStyle(ChatFormatting.GOLD);
        for (ServerPlayer o : p.level().getServer().getPlayerList().getPlayers()) if (Claims.isMember(o, h)) o.sendSystemMessage(msg);
        return true;
    }

    // ── handing over the hospital ──

    /** One player from a player argument (a name, or a selector that matches one player). */
    private static NameAndId one(CommandContext<CommandSourceStack> c, String arg) throws CommandSyntaxException {
        Collection<NameAndId> found = GameProfileArgument.getGameProfiles(c, arg);
        if (found.size() != 1) throw EntityArgument.ERROR_NOT_SINGLE_PLAYER.create();
        return found.iterator().next();
    }

    private static int handOver(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        NameAndId to = one(c, "player");
        return askHandOver(c.getSource().getPlayerOrException(), to.id(), to.name(), () -> { }) ? 1 : 0;
    }

    /** Why p can't make who the owner of their hospital, or null if they can. */
    public static String handOverBlocker(ServerPlayer p, UUID who, String name) {
        UUID h = Claims.hospitalOf(p);
        if (h == null) return "You don't work in a hospital.";
        String why = Claims.ownerBlocker(p, h, "hand over the hospital");
        if (why != null) return why;
        if (who.equals(p.getUUID())) return "You already are the Hoofdgeneesheer. Nice try, tax office.";
        return Claims.role(h, who) == null ? name + " doesn't work here. Invite them first: /medbro hospital invite " + name : null;
    }

    /** The owner wants to pass their hospital on: asks if they're sure, then does it. after runs once it's done. */
    public static boolean askHandOver(ServerPlayer p, UUID who, String name, Runnable after) {
        String why = handOverBlocker(p, who, name);
        if (why != null) return no(p, why);
        UUID h = Claims.hospitalOf(p);
        List<Component> lines = new ArrayList<>(List.of(
                Component.literal(name + " becomes the Hoofdgeneesheer of " + Hospital.name(h) + ".").withStyle(ChatFormatting.GOLD),
                Component.literal("You stay on as Ziekenhuismanager. Only " + name + " can give it back.").withStyle(ChatFormatting.RED),
                Component.literal("Tier, rooms, storage, the kas and members all stay.")));
        lines.addAll(rankNote(p.level().getServer(), who, name));
        Dossier.ask(p, ModItems.RECEPTION_DESK, "You sure you want to hand your hospital over to " + name + "?", lines, "Hand over the keys", false, () -> {
            String now = handOverBlocker(p, who, name);
            if (now != null) no(p, now);
            else if (h.equals(Claims.hospitalOf(p))) handOver(p.level().getServer(), h, who, name);
            after.run();
        });
        return true;
    }

    /** /medbro admin handover <owner> <new owner>: for a hospital whose owner is gone. The new owner may also be someone without a hospital. */
    public static int adminHandOver(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        NameAndId from = one(c, "owner"), to = one(c, "newowner");
        MinecraftServer server = c.getSource().getServer();
        UUID h = Claims.ownedBy(from.id());
        if (h == null) {
            UUID works = Claims.hospitalOf(from.id());
            return fail(c, from.name() + " doesn't own a hospital." + (works == null ? "" : " They work at " + Hospital.name(works) + ", owned by " + Claims.ownerName(works) + "."));
        }
        String why = adminBlocker(h, from, to);
        if (why != null) return fail(c, why);
        Runnable yes = () -> {
            String now = adminBlocker(h, from, to);
            if (now != null) { c.getSource().sendFailure(Component.literal(now)); return; }
            handOver(server, h, to.id(), to.name());
            c.getSource().sendSuccess(() -> Component.literal("🔑 " + Hospital.name(h) + " went from " + from.name() + " to " + to.name() + "."), true);
        };
        ServerPlayer op = c.getSource().getPlayer();
        if (op == null) { yes.run(); return 1; }   // the server console has no screen to ask on
        List<Component> lines = new ArrayList<>(List.of(
                Component.literal(to.name() + " becomes the Hoofdgeneesheer of " + Hospital.name(h) + ".").withStyle(ChatFormatting.GOLD),
                Component.literal(from.name() + " stays on as Ziekenhuismanager.").withStyle(ChatFormatting.RED),
                Component.literal("Tier, rooms, storage, the kas and members all stay.")));
        if (Claims.role(h, to.id()) == null) lines.add(Component.literal(to.name() + " doesn't work there yet, and joins right away."));
        lines.addAll(rankNote(server, to.id(), to.name()));
        Dossier.ask(op, ModItems.RECEPTION_DESK, "You sure you want to give " + from.name() + "'s hospital to " + to.name() + "?", lines, "Hand it over", false, yes);
        return 1;
    }

    private static String adminBlocker(UUID h, NameAndId from, NameAndId to) {
        if (!from.id().equals(Claims.ownerOf(h)) || !Claims.exists(h)) return from.name() + " doesn't own that hospital any more.";
        if (to.id().equals(from.id())) return to.name() + " already is the Hoofdgeneesheer.";
        UUID works = Claims.hospitalOf(to.id());
        return works == null || works.equals(h) ? null : to.name() + " works at " + Hospital.name(works) + ". They have to /medbro hospital leave first.";
    }

    /** A warning line when the new owner's rank is below tier 5. It doesn't stop the handover: the hospital keeps all it has. */
    private static List<Component> rankNote(MinecraftServer server, UUID who, String name) {
        Rank rank = Dossier.rankOf(server.getPlayerList().getPlayer(who), name);
        if (rank == null || rank.tier >= Rooms.LEVEL3_RANK_TIER) return List.of();
        return List.of(Component.literal(name + " is only tier " + rank.tier + " (" + rank.displayName + "). That's allowed, but level III rooms need a huisarts or specialist online.").withStyle(ChatFormatting.YELLOW));
    }

    private static void handOver(MinecraftServer server, UUID h, UUID to, String name) {
        String old = Claims.ownerName(h);
        Claims.handOver(h, to);
        Component msg = Component.literal("🔑 " + old + " handed " + Hospital.name(h) + " over to " + name + ", the new Hoofdgeneesheer. " + old + " stays on as Ziekenhuismanager.")
                .withStyle(ChatFormatting.GOLD);
        for (ServerPlayer o : server.getPlayerList().getPlayers()) if (Claims.isMember(o, h)) o.sendSystemMessage(msg);
        ServerPlayer boss = server.getPlayerList().getPlayer(to);
        if (boss != null) boss.sendSystemMessage(Component.literal("The hospital is yours now: press U. So are the parking complaints.").withStyle(ChatFormatting.GREEN));
    }

    private static int leave(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        return leave(c.getSource().getPlayerOrException()) ? 1 : 0;
    }

    /** p quits the hospital they were invited to. */
    public static boolean leave(ServerPlayer p) {
        UUID h = Claims.hospitalOf(p);
        if (h == null) return no(p, "You don't work in a hospital.");
        if (Claims.ownerOf(h).equals(p.getUUID())) return no(p, "You own " + Hospital.name(h) + ". A captain doesn't leave the ship. Hand it over first: /medbro hospital handover <player> (or break the desk to move it).");
        Claims.removeMember(h, p.getUUID());
        nl.hospimc.helper.Helpers.leftHospital(p.getUUID());
        Component msg = Component.literal("🚪 " + p.getPlainTextName() + " handed in their badge at " + Hospital.name(h) + ".").withStyle(ChatFormatting.GOLD);
        for (ServerPlayer o : p.level().getServer().getPlayerList().getPlayers()) if (o == p || Claims.isMember(o, h)) o.sendSystemMessage(msg);
        return true;
    }
}
