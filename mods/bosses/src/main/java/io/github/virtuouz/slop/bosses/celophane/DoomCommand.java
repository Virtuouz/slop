package io.github.virtuouz.slop.bosses.celophane;

import com.mojang.brigadier.context.CommandContext;
import io.github.virtuouz.slop.bosses.entity.Boss;
import java.util.Comparator;
import java.util.function.BiPredicate;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;

/** {@code /slop_bosses doom}, for operators: to try and to picture Doom. */
final class DoomCommand {
    private DoomCommand() {}

    static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) ->
                dispatcher.register(
                        Commands.literal("slop_bosses")
                                .requires(
                                        source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                                .then(
                                        Commands.literal("doom")
                                                .then(
                                                        Commands.literal("start")
                                                                .executes(context ->
                                                                        run(
                                                                                context,
                                                                                (fight, boss) ->
                                                                                        fight.start(
                                                                                                boss))))
                                                .then(
                                                        Commands.literal("stop")
                                                                .executes(context ->
                                                                        run(
                                                                                context,
                                                                                (fight, boss) -> {
                                                                                    fight.cancel(
                                                                                            boss);
                                                                                    return true;
                                                                                })))
                                                .then(
                                                        Commands.literal("beam")
                                                                .executes(context ->
                                                                        run(
                                                                                context,
                                                                                (fight, boss) ->
                                                                                        fight.fire(
                                                                                                boss))))
                                                .then(hit("left", DoomHands.LEFT))
                                                .then(hit("right", DoomHands.RIGHT)))));
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> hit(
            String name, int side) {
        return Commands.literal(name)
                .executes(context ->
                        run(
                                context,
                                (fight, boss) -> {
                                    fight.strike(boss, side);
                                    return true;
                                }));
    }

    private static int run(
            CommandContext<CommandSourceStack> context, BiPredicate<DoomFight, Boss> what) {
        CommandSourceStack source = context.getSource();
        Boss boss =
                source
                        .getLevel()
                        .getEntitiesOfClass(
                                Boss.class,
                                AABB.ofSize(source.getPosition(), 320, 320, 320),
                                found -> found.behavior() instanceof DoomFight)
                        .stream()
                        .min(
                                Comparator.comparingDouble(
                                        found -> found.distanceToSqr(source.getPosition())))
                        .orElse(null);
        if (boss == null || !what.test((DoomFight) boss.behavior(), boss)) {
            source.sendFailure(Component.translatable("commands.slop_bosses.doom.none"));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("commands.slop_bosses.doom.done"), false);
        return 1;
    }
}
