package io.github.virtuouz.slop.vigils;

import com.mojang.brigadier.CommandDispatcher;
import io.github.virtuouz.slop.vigils.journey.Journeys;
import java.util.Collection;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** {@code /vigils rested <players>}: they may travel again at once. For operators. */
final class VigilsCommand {
    private VigilsCommand() {}

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                Commands.literal("vigils")
                        .requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(
                                Commands.literal("rested")
                                        .then(
                                                Commands.argument(
                                                                "players", EntityArgument.players())
                                                        .executes(context ->
                                                                rested(
                                                                        context.getSource(),
                                                                        EntityArgument.getPlayers(
                                                                                context,
                                                                                "players"))))));
    }

    private static int rested(CommandSourceStack source, Collection<ServerPlayer> players) {
        players.forEach(player -> Journeys.setRest(player, 0));
        source.sendSuccess(
                () -> Component.translatable("commands.slop_vigils.rested", players.size()), true);
        return players.size();
    }
}
