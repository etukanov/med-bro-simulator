package nl.hospimc.command;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.arguments.IntegerArgument;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import nl.hospimc.Config;
import nl.hospimc.career.Career;
import nl.hospimc.career.CareerData;
import nl.hospimc.career.Rank;
import nl.hospimc.registry.ModItems;
import nl.hospimc.world.Claims;
import nl.hospimc.world.SupplyDrops;

import java.util.Comparator;
import java.util.List;

/**
 * /medbro            info: your class and XP, and your hospital
 * /medbro instrument get your rank's instruments again (cooldown)
 * /medbro top        leaderboard of online players
 * /medbro hud        toggle the rank bar
 * /medbro menu       Het Dossier (Y key); /medbro hospital ... the hospital menu (U key), invites and members
 (exams: Study Desk menu; upgrades, storage: Reception Desk menu; vaccines: Lab Bench)
 * /medbro admin      the admin menu (operators)
 * /medbro admin ...  setrank / addxp / reset / resethospital / handover / drop / pandemic / nightshift / event (operators)
 */
public final class CareerCommand {
    private CareerCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("medbro")
                .executes(c -> { Career.sendStatus(c.getSource().getPlayerOrException()); return 1; })
                .then(Commands.literal("instrument").executes(CareerCommand::reissue))
                .then(Commands.literal("top").executes(CareerCommand::top))
                .then(Commands.literal("messages").executes(c -> {
                    boolean on = nl.hospimc.world.Prefs.toggle(c.getSource().getPlayerOrException(), nl.hospimc.world.Prefs.AREA_MESSAGES_OFF);
                    c.getSource().sendSuccess(() -> Component.literal("Base enter/leave messages " + (on ? "on" : "off") + "."), false);
                    return 1;
                }))
                .then(Commands.literal("border").executes(c -> {
                    var p = c.getSource().getPlayerOrException();
                    java.util.UUID owner = nl.hospimc.world.Claims.ownerAt(p.level(), p.blockPosition());
                    if (owner == null) owner = nl.hospimc.world.Claims.hospitalOf(p);
                    if (owner == null || nl.hospimc.world.Claims.coreOf(owner) == null) {
                        c.getSource().sendFailure(Component.literal("You're not in a base and don't have a hospital yet."));
                        return 0;
                    }
                    nl.hospimc.world.Border.show(p, owner);
                    return 1;
                }))
                .then(Commands.literal("menu").executes(c -> {
                    var p = c.getSource().getPlayerOrException();
                    if (!nl.hospimc.ui.Dossier.openMedbro(p))
                        c.getSource().sendFailure(Component.literal("Your game can't show the menu: install the same version of the mod as the server."));
                    return 1;
                }))
                .then(HospitalCommand.node())
                .then(Commands.literal("guide").executes(c -> {
                    nl.hospimc.world.Guide.give(c.getSource().getPlayerOrException());
                    c.getSource().sendSuccess(() -> Component.literal("📖 Here is your Med-bro Survival Guide. Page 1 knows what you should do next."), false);
                    return 1;
                }))
                .then(Commands.literal("hud").executes(c -> {
                    boolean on = nl.hospimc.world.Hud.toggle(c.getSource().getPlayerOrException());
                    c.getSource().sendSuccess(() -> Component.literal("Career HUD " + (on ? "on" : "off") + "."), false);
                    return 1;
                }))
                .then(Commands.literal("admin")
                        .requires(Commands.hasPermission(new net.minecraft.server.permissions.PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER)))
                        .executes(c -> {
                            if (nl.hospimc.ui.AdminMenu.open(c.getSource().getPlayerOrException())) return 1;
                            c.getSource().sendFailure(Component.literal("Your game can't show the menu: install the same version of the mod as the server."));
                            return 0;
                        })
                        .then(Commands.literal("setrank")
                                .then(setRankNode()))
                        .then(Commands.literal("addxp")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("xp", IntegerArgument.integer())
                                                .executes(CareerCommand::addXp))))
                        .then(Commands.literal("addeuros")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("euros", IntegerArgument.integer())
                                                .executes(CareerCommand::addEuros))))
                        .then(ResetCommand.playerNode())
                        .then(ResetCommand.hospitalNode())
                        .then(Commands.literal("resetsubspecialty")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(c -> {
                                            var target = EntityArgument.getPlayer(c, "player");
                                            nl.hospimc.career.SubSpecialty.reset(target);
                                            c.getSource().sendSuccess(() -> Component.literal("Sub-specialties of " + target.getPlainTextName() + " forgotten."), true);
                                            return 1;
                                        })))
                        .then(Commands.literal("handover")
                                .then(Commands.argument("owner", net.minecraft.commands.arguments.GameProfileArgument.gameProfile())
                                        .then(Commands.argument("newowner", net.minecraft.commands.arguments.GameProfileArgument.gameProfile())
                                                .executes(HospitalCommand::adminHandOver))))
                        .then(Commands.literal("burnout")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("amount", IntegerArgument.integer(0, nl.hospimc.world.Burnout.MAX))
                                                .executes(c -> {
                                                    var target = EntityArgument.getPlayer(c, "player");
                                                    nl.hospimc.world.Burnout.set(target, IntegerArgument.getInteger(c, "amount"));
                                                    c.getSource().sendSuccess(() -> Component.literal("Burnout of " + target.getPlainTextName() + ": " + nl.hospimc.world.Burnout.statusText(target)), true);
                                                    return 1;
                                                }))))
                        .then(Commands.literal("pandemic")
                                .then(Commands.literal("start").executes(c -> { nl.hospimc.world.Pandemic.start(c.getSource().getServer()); return 1; }))
                                .then(Commands.literal("stop").executes(c -> { nl.hospimc.world.Pandemic.stop(c.getSource().getServer()); return 1; })))
                        .then(Commands.literal("nightshift")
                                .then(Commands.literal("start").executes(c -> { nl.hospimc.world.NightShift.start(c.getSource().getServer()); return 1; }))
                                .then(Commands.literal("end").executes(c -> { nl.hospimc.world.NightShift.end(c.getSource().getServer()); return 1; }))
                                .then(Commands.literal("respectlight")
                                        .executes(c -> {
                                            c.getSource().sendSuccess(() -> Component.literal(respectLightText()), false);
                                            return 1;
                                        })
                                        .then(Commands.literal("on").executes(c -> respectLight(c, true)))
                                        .then(Commands.literal("off").executes(c -> respectLight(c, false)))))
                        .then(Commands.literal("wachtdienst")
                                .then(Commands.literal("start").executes(c -> { nl.hospimc.world.OnCall.start(c.getSource().getServer(), null); return 1; }))
                                .then(Commands.literal("end").executes(c -> { nl.hospimc.world.OnCall.end(c.getSource().getServer()); return 1; })))
                        .then(nl.hospimc.world.RandomEvents.adminNode())
                        .then(Commands.literal("drop").executes(c -> {
                            int n = SupplyDrops.drop(c.getSource().getServer(), Config.get().supplyDropCount);
                            c.getSource().sendSuccess(() -> Component.literal(n + " supply crate(s) placed."), true);
                            return n;
                        }))));
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> promoteNode() {
        var node = Commands.literal("promote");
        for (Rank r : Rank.values()) {
            node.then(Commands.literal(r.id()).executes(c -> Career.promote(c.getSource().getPlayerOrException(), r, false) ? 1 : 0));
        }
        return node;
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, ?> setRankNode() {
        var node = Commands.argument("player", EntityArgument.player());
        for (Rank r : Rank.values()) {
            node.then(Commands.literal(r.id()).executes(c -> setRank(c, r)));
        }
        return node;
    }

    private static int reissue(CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        Career.sendInstrumentRecipes(p, Career.rank(p));
        return 1;
    }

    private static int top(CommandContext<CommandSourceStack> c) {
        List<ServerPlayer> players = c.getSource().getServer().getPlayerList().getPlayers().stream()
                .sorted(Comparator.comparingInt((ServerPlayer p) -> Career.rank(p).tier).thenComparingInt(p -> Career.get(p).xp()).reversed())
                .toList();
        c.getSource().sendSuccess(() -> Component.literal("━━━ Leaderboard ━━━").withStyle(ChatFormatting.DARK_AQUA), false);
        int i = 1;
        for (ServerPlayer p : players) {
            CareerData d = Career.get(p);
            int place = i++;
            c.getSource().sendSuccess(() -> Component.literal(place + ". " + p.getPlainTextName() + " ").append(Career.rankTag(d.rank()))
                    .append(Component.literal(" " + d.xp() + " XP, " + d.kills() + " kills").withStyle(ChatFormatting.GRAY)), false);
        }
        return players.size();
    }

    private static int setRank(CommandContext<CommandSourceStack> c, Rank r) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(c, "player");
        Career.promote(p, r, true);
        Claims.rememberTier(p);
        // promote() already tells every player in chat; only the console, RCON and command blocks need their own confirmation
        if (!c.getSource().isPlayer()) {
            c.getSource().sendSuccess(() -> Component.literal("Rank of " + p.getPlainTextName() + " set to " + r.displayName), false);
        }
        return 1;
    }

    private static int addXp(CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(c, "player");
        int xp = IntegerArgument.getInteger(c, "xp");
        Career.set(p, Career.get(p).addXp(xp));
        c.getSource().sendSuccess(() -> Component.literal(p.getPlainTextName() + " now has " + Career.get(p).xp() + " XP"), true);
        return 1;
    }

    private static int addEuros(CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(c, "player");
        int euros = IntegerArgument.getInteger(c, "euros");
        nl.hospimc.career.Wallet.add(p, euros);
        c.getSource().sendSuccess(() -> Component.literal(p.getPlainTextName() + " now has " + nl.hospimc.career.Wallet.format(nl.hospimc.career.Wallet.balance(p))
                + " (the RIZIV will want to know where that came from)"), true);
        return 1;
    }

    private static int respectLight(CommandContext<CommandSourceStack> c, boolean on) {
        boolean saved = Config.set("nightShiftRespectsLight", on);
        c.getSource().sendSuccess(() -> Component.literal(respectLightText()), true);
        if (!saved) c.getSource().sendFailure(Component.literal("This couldn't be saved in config/hospimc.json, so it only lasts until the server restarts."));
        return 1;
    }

    private static String respectLightText() {
        return Config.get().nightShiftRespectsLight
                ? "🔦 Night shift patients respect light: they only appear in the dark, but still walk through light to reach you."
                : "🌙 Night shift patients ignore light: they appear next to torches and lamps too.";
    }
}
