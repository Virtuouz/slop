package io.github.virtuouz.slop.vigils.obol;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.List;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code /obol accept}, {@code /obol refuse} and {@code /obol asks <on|off>}, for everybody: the
 * same as the keys and the window, also for those who have no coin.
 */
final class ObolCommand {
    private ObolCommand() {}

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                Commands.literal("obol")
                        .then(
                                Commands.literal("accept")
                                        .executes(context -> answer(context.getSource(), true)))
                        .then(
                                Commands.literal("refuse")
                                        .executes(context -> answer(context.getSource(), false)))
                        .then(
                                Commands.literal("asks")
                                        .then(
                                                Commands.literal("on")
                                                        .executes(context ->
                                                                asks(context.getSource(), true)))
                                        .then(
                                                Commands.literal("off")
                                                        .executes(context ->
                                                                asks(
                                                                        context.getSource(),
                                                                        false)))));
    }

    /** The first who has asked. */
    private static int answer(CommandSourceStack source, boolean yes)
            throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        List<UUID> askers = Asks.askers(player.getUUID());
        if (askers.isEmpty()) {
            source.sendFailure(Component.translatable("commands.slop_vigils.obol.nobody"));
            return 0;
        }
        Asks.answer(player, askers.getFirst(), yes);
        return 1;
    }

    private static int asks(CommandSourceStack source, boolean on) throws CommandSyntaxException {
        Asks.setAskable(source.getPlayerOrException(), on);
        source.sendSuccess(
                () -> Component.translatable("commands.slop_vigils.obol." + (on ? "on" : "off")),
                false);
        return 1;
    }
}
