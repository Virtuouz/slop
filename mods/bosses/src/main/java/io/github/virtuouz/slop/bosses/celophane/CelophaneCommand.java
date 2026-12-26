package io.github.virtuouz.slop.bosses.celophane;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import io.github.virtuouz.slop.bosses.entity.Boss;
import java.util.Comparator;
import java.util.function.BiPredicate;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** {@code /slop_bosses doom} and {@code lightning}, for operators: to try and to picture her. */
final class CelophaneCommand {
    private CelophaneCommand() {}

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
                                                                                        fight.doom()
                                                                                                .start(
                                                                                                        boss))))
                                                .then(
                                                        Commands.literal("stop")
                                                                .executes(context ->
                                                                        run(
                                                                                context,
                                                                                (fight, boss) -> {
                                                                                    fight.doom()
                                                                                            .cancel(
                                                                                                    boss);
                                                                                    return true;
                                                                                })))
                                                .then(
                                                        Commands.literal("beam")
                                                                .executes(context ->
                                                                        run(
                                                                                context,
                                                                                (fight, boss) ->
                                                                                        fight.doom()
                                                                                                .fire(
                                                                                                        boss))))
                                                .then(hit("left", DoomHands.LEFT))
                                                .then(hit("right", DoomHands.RIGHT)))
                                .then(
                                        Commands.literal("lightning")
                                                .then(
                                                        Commands.argument(
                                                                        "position",
                                                                        Vec3Argument.vec3())
                                                                .executes(context ->
                                                                        lightning(context, 1))
                                                                .then(
                                                                        Commands.argument(
                                                                                        "strikes",
                                                                                        IntegerArgumentType
                                                                                                .integer(
                                                                                                        1,
                                                                                                        20))
                                                                                .executes(context ->
                                                                                        lightning(
                                                                                                context,
                                                                                                IntegerArgumentType
                                                                                                        .getInteger(
                                                                                                                context,
                                                                                                                "strikes"))))))));
    }

    private static int lightning(CommandContext<CommandSourceStack> context, int strikes) {
        Vec3 at = Vec3Argument.getVec3(context, "position");
        return run(
                context,
                (fight, boss) -> {
                    fight.lightning().ask(at, strikes);
                    return true;
                });
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> hit(
            String name, int side) {
        return Commands.literal(name)
                .executes(context ->
                        run(
                                context,
                                (fight, boss) -> {
                                    fight.doom().strike(boss, side);
                                    return true;
                                }));
    }

    private static int run(
            CommandContext<CommandSourceStack> context, BiPredicate<CelophaneFight, Boss> what) {
        CommandSourceStack source = context.getSource();
        Boss boss =
                source
                        .getLevel()
                        .getEntitiesOfClass(
                                Boss.class,
                                AABB.ofSize(source.getPosition(), 320, 320, 320),
                                found -> found.behavior() instanceof CelophaneFight)
                        .stream()
                        .min(
                                Comparator.comparingDouble(
                                        found -> found.distanceToSqr(source.getPosition())))
                        .orElse(null);
        if (boss == null || !what.test((CelophaneFight) boss.behavior(), boss)) {
            source.sendFailure(Component.translatable("commands.slop_bosses.doom.none"));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("commands.slop_bosses.doom.done"), false);
        return 1;
    }
}
