package io.github.virtuouz.slop.downed.impl;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.virtuouz.slop.core.api.combat.Downed;
import io.github.virtuouz.slop.downed.SlopDowned;
import java.util.function.Predicate;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code /downed give_up} is for everyone, as players without the mod have no key for it. The rest
 * is for operators.
 */
public final class DownedCommand {
    private static final ResourceLocation CAUSE = SlopDowned.id("command");

    private DownedCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                Commands.literal("downed")
                        .then(
                                Commands.literal("give_up")
                                        .executes(context -> {
                                            ServerPlayer player =
                                                    context.getSource().getPlayerOrException();
                                            return tell(
                                                    context,
                                                    Downed.is(player) ? giveUp(player) : 0);
                                        }))
                        .then(
                                Commands.literal("down")
                                        .requires(DownedCommand::operator)
                                        .then(
                                                Commands.argument(
                                                                "players", EntityArgument.players())
                                                        .executes(context ->
                                                                each(
                                                                        context,
                                                                        DownedCommand::down))))
                        .then(
                                Commands.literal("up")
                                        .requires(DownedCommand::operator)
                                        .then(
                                                Commands.argument(
                                                                "players", EntityArgument.players())
                                                        .executes(context ->
                                                                each(
                                                                        context,
                                                                        DownedCommand::up)))));
    }

    private static boolean operator(CommandSourceStack source) {
        return source.hasPermission(Commands.LEVEL_GAMEMASTERS);
    }

    private static int giveUp(ServerPlayer player) {
        Downs.giveUp(player);
        return 1;
    }

    private static boolean down(ServerPlayer player) {
        if (!SlopDowned.CONFIG.get().enabled()
                || Downed.is(player)
                || !player.isAlive()
                || player.isCreative()
                || player.isSpectator()) {
            return false;
        }
        Downs.down(player, player.damageSources().generic());
        return true;
    }

    private static boolean up(ServerPlayer player) {
        float health = (float) SlopDowned.CONFIG.get().risenHealthPercent() / 100;
        return Downs.rise(player, CAUSE, player, health);
    }

    private static int each(
            CommandContext<CommandSourceStack> context, Predicate<ServerPlayer> does)
            throws CommandSyntaxException {
        int done = 0;
        for (ServerPlayer player : EntityArgument.getPlayers(context, "players")) {
            done += does.test(player) ? 1 : 0;
        }
        if (done > 0) {
            int count = done;
            context.getSource()
                    .sendSuccess(
                            () ->
                                    Component.translatableWithFallback(
                                            "commands.slop_downed.done", "Players: %s", count),
                            true);
        }
        return tell(context, done);
    }

    private static int tell(CommandContext<CommandSourceStack> context, int done) {
        if (done == 0) {
            context.getSource()
                    .sendFailure(
                            Component.translatableWithFallback(
                                    "commands.slop_downed.nobody", "That changes nothing"));
        }
        return done;
    }
}
