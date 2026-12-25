package io.github.virtuouz.slop.bosses.possession;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code /slop_bosses possess <player> [seconds] [alone]}, for operators, to try it out. Without a
 * caster only the time ends it. {@code alone} does it also to someone who has nobody near.
 */
final class PossessCommand {
    private PossessCommand() {}

    static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) ->
                dispatcher.register(
                        Commands.literal("slop_bosses")
                                .requires(
                                        source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                                .then(
                                        Commands.literal("possess")
                                                .then(
                                                        Commands.argument(
                                                                        "player",
                                                                        EntityArgument.player())
                                                                .executes(context ->
                                                                        run(context, 0, false))
                                                                .then(
                                                                        Commands.argument(
                                                                                        "seconds",
                                                                                        DoubleArgumentType
                                                                                                .doubleArg(
                                                                                                        1,
                                                                                                        600))
                                                                                .executes(context ->
                                                                                        run(
                                                                                                context,
                                                                                                seconds(
                                                                                                        context),
                                                                                                false))
                                                                                .then(
                                                                                        Commands
                                                                                                .literal(
                                                                                                        "alone")
                                                                                                .executes(
                                                                                                        context ->
                                                                                                                run(
                                                                                                                        context,
                                                                                                                        seconds(
                                                                                                                                context),
                                                                                                                        true))))))));
    }

    private static double seconds(CommandContext<CommandSourceStack> context) {
        return DoubleArgumentType.getDouble(context, "seconds");
    }

    private static int run(
            CommandContext<CommandSourceStack> context, double seconds, boolean alone)
            throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = EntityArgument.getPlayer(context, "player");
        PossessionType type = PossessionTypes.get(PossessionTypes.DEFAULT);
        if (seconds > 0) {
            type = type.withSeconds(seconds);
        }
        Possessions.Result result = Possessions.possess(player, null, type, alone);
        String key =
                "commands.slop_bosses.possess." + result.name().toLowerCase(java.util.Locale.ROOT);
        String text =
                switch (result) {
                    case POSSESSED -> "%s is possessed";
                    case ALONE -> "%s has nobody near and so can't be possessed";
                    case ALREADY -> "%s is already possessed";
                    case PROTECTED -> "%s was freed a moment ago";
                    case NOT_POSSIBLE -> "%s can't be possessed now";
                };
        Component message = Component.translatableWithFallback(key, text, player.getDisplayName());
        if (result != Possessions.Result.POSSESSED) {
            source.sendFailure(message);
            return 0;
        }
        source.sendSuccess(() -> message, true);
        return 1;
    }
}
