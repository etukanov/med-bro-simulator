package nl.hospimc.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.item.Item;
import nl.hospimc.HospiMC;
import nl.hospimc.career.Career;
import nl.hospimc.career.Wallet;
import nl.hospimc.registry.ModItems;
import nl.hospimc.ui.Dossier;
import nl.hospimc.world.Claims;
import nl.hospimc.world.Hospital;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * The two operator commands for a fresh start. Neither can be undone, so both ask first: a pop-up in the game, or
 * the same command with "confirm" behind it (the only way on the server console).
 * <pre>
 * /medbro admin reset <player> [confirm]          their whole career (online players only: it's saved with the player)
 * /medbro admin resethospital <player> [confirm]  the hospital they own (the owner may be offline)
 * </pre>
 */
public final class ResetCommand {
    private ResetCommand() {}

    static LiteralArgumentBuilder<CommandSourceStack> playerNode() {
        return Commands.literal("reset").then(Commands.argument("player", EntityArgument.player())
                .executes(c -> askPlayer(c.getSource(), EntityArgument.getPlayer(c, "player")))
                .then(Commands.literal("confirm").executes(c -> resetPlayer(c.getSource(), EntityArgument.getPlayer(c, "player").getUUID()))));
    }

    static LiteralArgumentBuilder<CommandSourceStack> hospitalNode() {
        return Commands.literal("resethospital").then(Commands.argument("player", GameProfileArgument.gameProfile())
                .executes(c -> {
                    NameAndId who = one(c);
                    return who == null ? 0 : askHospital(c.getSource(), who);
                })
                .then(Commands.literal("confirm").executes(c -> {
                    NameAndId who = one(c);
                    return who == null ? 0 : resetHospital(c.getSource(), who);
                })));
    }

    private static int fail(CommandSourceStack s, String msg) {
        s.sendFailure(Component.literal(msg));
        return 0;
    }

    /** The one player that was named, or null (and says so) for a selector that matches several. */
    private static NameAndId one(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        Collection<NameAndId> all = GameProfileArgument.getGameProfiles(c, "player");
        if (all.size() == 1) return all.iterator().next();
        fail(c.getSource(), "One hospital at a time, please.");
        return null;
    }

    /** Pop-up for players, "type confirm" for the console and for games that can't show the pop-up. */
    private static int ask(CommandSourceStack s, String command, Item icon, String question, List<Component> details, String yesLabel, Runnable yes) {
        ServerPlayer op = s.getPlayer();
        if (op != null && Dossier.canAsk(op)) {
            Dossier.ask(op, icon, question, details, yesLabel, true, () -> {
                // They may have lost their operator rights while the question was open.
                if (op.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) yes.run();
            });
            return 1;
        }
        s.sendSuccess(() -> Component.literal("⚠ " + question).withStyle(ChatFormatting.GOLD), false);
        for (Component d : details) s.sendSuccess(() -> Component.literal(" • ").append(d), false);
        s.sendSuccess(() -> Component.literal("If you're sure: /medbro admin " + command + " confirm").withStyle(ChatFormatting.YELLOW), false);
        return 1;
    }

    // ── a player ──

    /** Also the admin menu's way in: s must be somebody who may use the command. */
    public static int askPlayer(CommandSourceStack s, ServerPlayer t) {
        String name = t.getPlainTextName();
        UUID id = t.getUUID();
        return ask(s, "reset " + name, ModItems.EXAM_PENCIL, "You sure you want to reset " + name + "?", List.of(
                Component.literal("Now: " + Career.rank(t).displayName + ", " + Career.get(t).xp() + " XP, " + Wallet.format(Wallet.balance(t)) + "."),
                Component.literal("Rank, XP, euros, kills, deaths, PhD, sub-specialties, burnout and advancements go back to zero. This can't be undone!").withStyle(ChatFormatting.RED),
                Component.literal("Their items and their hospital stay.").withStyle(ChatFormatting.GREEN)),
                "Back to med school", () -> resetPlayer(s, id));
    }

    private static int resetPlayer(CommandSourceStack s, UUID id) {
        ServerPlayer t = s.getServer().getPlayerList().getPlayer(id);
        if (t == null) return fail(s, "They just left. Try again when they're online.");
        Dossier.close(t);
        Career.reset(t);
        t.sendSystemMessage(Component.literal("🎒 Your diploma turned out to be a photocopy. You are a " + Career.rank(t).displayName + " again. Good luck with the entrance exam!")
                .withStyle(ChatFormatting.GOLD));
        HospiMC.LOGGER.info("{} reset the career of {}", s.getTextName(), t.getPlainTextName());
        s.sendSuccess(() -> Component.literal("Career of " + t.getPlainTextName() + " reset."), true);
        return 1;
    }

    // ── a hospital ──

    /** Why there's nothing to reset, or null. */
    private static String hospitalBlocker(NameAndId who) {
        if (Claims.ownsHospital(who.id())) return null;
        UUID works = Claims.hospitalOf(who.id());
        return who.name() + " doesn't own a hospital." + (works == null ? "" : " They work at " + Hospital.name(works) + ", which belongs to " + Claims.ownerName(works) + ".");
    }

    /** Also the admin menu's way in, like {@link #askPlayer}. */
    public static int askHospital(CommandSourceStack s, NameAndId who) {
        String why = hospitalBlocker(who);
        if (why != null) return fail(s, why);
        UUID h = Claims.ownedBy(who.id());
        int members = Claims.members(h).size();
        return ask(s, "resethospital " + who.name(), ModItems.RECEPTION_DESK, "You sure you want to remove " + Hospital.name(h) + "?", List.of(
                Component.literal("Owner: " + who.name() + ". Other members: " + members + "."),
                Component.literal("Tier, name, rooms, members and the euros in the kas are gone, and the area is no longer protected. This can't be undone!").withStyle(ChatFormatting.RED),
                Component.literal("The blocks and everything in storage stay.").withStyle(ChatFormatting.GREEN)),
                "Close it down", () -> {
                    // It may have been handed over while the question was open: only wipe the hospital that was named in it.
                    if (h.equals(Claims.ownedBy(who.id()))) resetHospital(s, who);
                    else fail(s, who.name() + " doesn't own that hospital any more.");
                });
    }

    private static int resetHospital(CommandSourceStack s, NameAndId who) {
        String why = hospitalBlocker(who);
        if (why != null) return fail(s, why);
        UUID h = Claims.ownedBy(who.id());
        String name = Hospital.name(h);
        List<ServerPlayer> staff = s.getServer().getPlayerList().getPlayers().stream().filter(p -> Claims.isMember(p, h)).toList();
        Hospital.reset(h);
        HospitalCommand.forget(h);
        for (ServerPlayer p : staff) p.sendSystemMessage(Component.literal("🏚 " + name + " was closed by the inspection. "
                + (p.getUUID().equals(who.id()) ? "You can open a new praktijk at a Reception Desk." : "You are free to join another hospital.")).withStyle(ChatFormatting.GOLD));
        HospiMC.LOGGER.info("{} removed the hospital {} of {}", s.getTextName(), name, who.name());
        s.sendSuccess(() -> Component.literal(name + " (owner: " + who.name() + ") removed."), true);
        return 1;
    }
}
