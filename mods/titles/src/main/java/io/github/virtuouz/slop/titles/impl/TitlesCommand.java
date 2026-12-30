package io.github.virtuouz.slop.titles.impl;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import io.github.virtuouz.slop.titles.api.Importance;
import io.github.virtuouz.slop.titles.api.TitleCard;
import java.util.Collection;
import java.util.Optional;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code /slop_titles card <players> <card>} shows a card of a data pack, and {@code /slop_titles
 * show <players> <style> <name> [<line>]} one made up on the spot.
 */
public final class TitlesCommand {
    private static final DynamicCommandExceptionType NO_CARD =
            new DynamicCommandExceptionType(id ->
                    Component.translatableWithFallback(
                            "commands.slop_titles.no_card",
                            "Unknown title card (%s)",
                            id.toString()));

    private TitlesCommand() {}

    static final String LINE = "line";

    public static void register(
            CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext registries) {
        dispatcher.register(
                literal("slop_titles")
                        .requires(source -> source.hasPermission(2))
                        .then(
                                literal("card")
                                        .then(
                                                argument("players", EntityArgument.players())
                                                        .then(
                                                                argument(
                                                                                "card",
                                                                                ResourceLocationArgument
                                                                                        .id())
                                                                        .suggests(
                                                                                (context,
                                                                                        builder) ->
                                                                                        SharedSuggestionProvider
                                                                                                .suggestResource(
                                                                                                        ServerTitles
                                                                                                                .cards()
                                                                                                                .keySet(),
                                                                                                        builder))
                                                                        .executes(
                                                                                TitlesCommand
                                                                                        ::card))))
                        .then(
                                literal("show")
                                        .then(
                                                argument("players", EntityArgument.players())
                                                        .then(
                                                                argument(
                                                                                "style",
                                                                                ResourceLocationArgument
                                                                                        .id())
                                                                        .then(
                                                                                argument(
                                                                                                "name",
                                                                                                StringArgumentType
                                                                                                        .string())
                                                                                        .executes(
                                                                                                TitlesCommand
                                                                                                        ::show)
                                                                                        .then(
                                                                                                argument(
                                                                                                                LINE,
                                                                                                                StringArgumentType
                                                                                                                        .greedyString())
                                                                                                        .executes(
                                                                                                                TitlesCommand
                                                                                                                        ::showWithLine)))))));
    }

    private static int card(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        ResourceLocation id = ResourceLocationArgument.getId(context, "card");
        Collection<ServerPlayer> players = EntityArgument.getPlayers(context, "players");
        for (ServerPlayer player : players) {
            if (!ServerTitles.show(player, id)) {
                throw NO_CARD.create(id);
            }
        }
        return players.size();
    }

    private static int show(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        return show(context, Optional.empty());
    }

    private static int showWithLine(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        return show(
                context,
                Optional.of(Component.literal(StringArgumentType.getString(context, LINE))));
    }

    private static int show(CommandContext<CommandSourceStack> context, Optional<Component> line)
            throws CommandSyntaxException {
        Collection<ServerPlayer> players = EntityArgument.getPlayers(context, "players");
        TitleCard card =
                new TitleCard(
                        Component.literal(StringArgumentType.getString(context, "name")),
                        line,
                        ResourceLocationArgument.getId(context, "style"),
                        Importance.GRAND,
                        Optional.empty());
        players.forEach(player -> ServerTitles.show(player, card));
        return players.size();
    }
}
