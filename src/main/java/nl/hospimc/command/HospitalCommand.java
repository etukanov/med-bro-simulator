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
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import nl.hospimc.world.Claims;
import nl.hospimc.world.Hospital;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * /medbro hospital ...: who works in your hospital.
 * <pre>
 * /medbro hospital                 open the hospital menu (same as the U key)
 * /medbro hospital info            name, owner, members
 * /medbro hospital invite <player> owner only: invite an online player (valid 5 minutes)
 * /medbro hospital accept|decline  answer an invite
 * /medbro hospital kick <player>   owner only: remove a member (online or offline)
 * /medbro hospital leave           members: quit your hospital
 * </pre>
 */
public final class HospitalCommand {
    private HospitalCommand() {}

    private record Invite(UUID owner, long expires) {}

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

    private static int info(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        UUID h = Claims.hospitalOf(p);
        if (h == null) return fail(c, "You don't work in a hospital. Ask an owner for an invite (any tier), or open your own praktijk at a Reception Desk from tier 5 (specialist or huisarts).");
        List<String> names = Claims.memberNames(h);
        c.getSource().sendSuccess(() -> Component.literal("🏥 " + Hospital.name(h)).withStyle(ChatFormatting.AQUA)
                .append(Component.literal("  owner: " + names.get(0)).withStyle(ChatFormatting.GOLD)), false);
        c.getSource().sendSuccess(() -> Component.literal(names.size() == 1 ? "No members yet. Invite one: /medbro hospital invite <player>"
                : "Members: " + String.join(", ", names.subList(1, names.size()))).withStyle(ChatFormatting.GRAY), false);
        return names.size();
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

    /** Sends an invite with Accept/Decline buttons (the command and the Members tab). Tells p what went wrong if it can't. */
    public static boolean invite(ServerPlayer p, ServerPlayer target) {
        UUID h = Claims.hospitalOf(p);
        if (h == null) return no(p, "You don't have a hospital yet. From tier 5 (specialist or huisarts), right-click a Reception Desk to open your praktijk.");
        if (!h.equals(p.getUUID())) return no(p, "Only " + Claims.ownerName(h) + " (the owner) can invite people.");
        if (target == p) return no(p, "You already work here. Every day. Even weekends.");
        UUID theirs = Claims.hospitalOf(target);
        if (h.equals(theirs)) return no(p, target.getPlainTextName() + " already works here.");
        if (theirs != null) return no(p, target.getPlainTextName() + " works at " + Hospital.name(theirs) + ". They have to /medbro hospital leave first.");
        INVITES.put(target.getUUID(), new Invite(h, System.currentTimeMillis() + INVITE_MS));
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
        if (inv == null) return fail(c, "You have no (valid) invite. Ask the owner to invite you again.");
        UUID theirs = Claims.hospitalOf(p);
        if (theirs != null) return fail(c, "You already work at " + Hospital.name(theirs) + ". Leave it first: /medbro hospital leave");
        if (!Claims.ownsHospital(inv.owner)) return fail(c, "That hospital doesn't exist any more.");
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
        ServerPlayer owner = c.getSource().getServer().getPlayerList().getPlayer(inv.owner);
        if (owner != null) owner.sendSystemMessage(Component.literal(p.getPlainTextName() + " declined your invite. They chose dermatology.").withStyle(ChatFormatting.GRAY));
        c.getSource().sendSuccess(() -> Component.literal("Invite declined.").withStyle(ChatFormatting.GRAY), false);
        return 1;
    }

    private static int kick(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        UUID h = Claims.hospitalOf(p);
        if (h == null || !h.equals(p.getUUID())) return fail(c, "Only a hospital owner can kick members.");
        Collection<NameAndId> targets = GameProfileArgument.getGameProfiles(c, "player");
        int n = 0;
        for (NameAndId t : targets) if (kick(p, t.id(), t.name())) n++;
        return n;
    }

    /** Removes a member from p's own hospital and tells both of them. */
    public static boolean kick(ServerPlayer p, UUID who, String name) {
        UUID h = p.getUUID();
        if (who.equals(h)) return no(p, "You can't kick yourself out of your own praktijk.");
        if (!Claims.removeMember(h, who)) return no(p, name + " doesn't work here.");
        p.sendSystemMessage(Component.literal("👋 " + name + " no longer works at " + Hospital.name(h) + ".").withStyle(ChatFormatting.GOLD));
        ServerPlayer kicked = p.level().getServer().getPlayerList().getPlayer(who);
        if (kicked != null) kicked.sendSystemMessage(Component.literal("📄 " + Hospital.name(h) + " has let you go. Your locker has been emptied into the hallway.").withStyle(ChatFormatting.RED));
        return true;
    }

    private static int leave(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        return leave(c.getSource().getPlayerOrException()) ? 1 : 0;
    }

    /** p quits the hospital they were invited to. */
    public static boolean leave(ServerPlayer p) {
        UUID h = Claims.hospitalOf(p);
        if (h == null) return no(p, "You don't work in a hospital.");
        if (h.equals(p.getUUID())) return no(p, "You own " + Hospital.name(h) + ". A captain doesn't leave the ship (break the desk to move it instead).");
        Claims.removeMember(h, p.getUUID());
        Component msg = Component.literal("🚪 " + p.getPlainTextName() + " handed in their badge at " + Hospital.name(h) + ".").withStyle(ChatFormatting.GOLD);
        for (ServerPlayer o : p.level().getServer().getPlayerList().getPlayers()) if (o == p || Claims.isMember(o, h)) o.sendSystemMessage(msg);
        return true;
    }
}
