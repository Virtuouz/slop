package io.github.virtuouz.slop.bosses.command;

import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import io.github.virtuouz.slop.bosses.bula.BulaFight;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Bula;
import io.github.virtuouz.slop.bosses.entity.Bula.Instrument;
import java.util.Arrays;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import java.util.stream.Stream;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

/** {@code /slop_bosses bula}: the states of the nearest boss, if it is him. */
final class BulaCommand {
    private static final String ALL = "all";

    private BulaCommand() {}

    static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("bula")
                .then(
                        Commands.literal("peel")
                                .executes(context ->
                                        with(
                                                context,
                                                (boss, bula) -> {
                                                    bula.peel(boss);
                                                    return true;
                                                }))
                                .then(
                                        Commands.argument("share", FloatArgumentType.floatArg(0, 1))
                                                .executes(context -> peel(context, 0))
                                                .then(
                                                        Commands.argument(
                                                                        "seconds",
                                                                        FloatArgumentType.floatArg(
                                                                                0, 60))
                                                                .executes(context ->
                                                                        peel(
                                                                                context,
                                                                                FloatArgumentType
                                                                                        .getFloat(
                                                                                                context,
                                                                                                "seconds"))))))
                .then(cast())
                .then(instrument("wake", Bula::wake))
                .then(instrument("sleep", Bula::sleep));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> cast() {
        return Commands.literal("cast")
                .then(
                        Commands.argument("attack", StringArgumentType.word())
                                .suggests((context, builder) ->
                                        SharedSuggestionProvider.suggest(
                                                BulaFight.names(), builder))
                                .executes(context -> {
                                    String name = StringArgumentType.getString(context, "attack");
                                    return with(
                                            context, (boss, bula) -> bula.fight().cast(boss, name));
                                }));
    }

    private static int peel(CommandContext<CommandSourceStack> context, float seconds) {
        float share = FloatArgumentType.getFloat(context, "share");
        return with(
                context,
                (boss, bula) -> {
                    bula.peel(boss, share, Math.round(seconds * 20));
                    return true;
                });
    }

    private static LiteralArgumentBuilder<CommandSourceStack> instrument(
            String word, BiConsumer<Boss, Instrument> what) {
        return Commands.literal(word)
                .then(
                        Commands.argument("instrument", StringArgumentType.word())
                                .suggests((context, builder) ->
                                        SharedSuggestionProvider.suggest(
                                                Stream.concat(
                                                        Stream.of(ALL),
                                                        Arrays.stream(Instrument.values())
                                                                .map(Instrument::id)),
                                                builder))
                                .executes(context -> {
                                    String name =
                                            StringArgumentType.getString(context, "instrument");
                                    return with(
                                            context,
                                            (boss, bula) -> {
                                                if (name.equals(ALL)) {
                                                    for (Instrument one : Instrument.values()) {
                                                        what.accept(boss, one);
                                                    }
                                                    return true;
                                                }
                                                Instrument one = Instrument.of(name);
                                                if (one != null) {
                                                    what.accept(boss, one);
                                                }
                                                return one != null;
                                            });
                                }));
    }

    private static int with(
            CommandContext<CommandSourceStack> context, BiPredicate<Boss, Bula> what) {
        Boss boss = BossCommand.nearest(context.getSource());
        if (boss == null) {
            return 0;
        }
        if (!(boss.behavior() instanceof Bula bula) || !what.test(boss, bula)) {
            context.getSource()
                    .sendFailure(
                            Component.translatableWithFallback(
                                    "commands.slop_bosses.not_for_it",
                                    "%s can't do that",
                                    boss.getDisplayName()));
            return 0;
        }
        return 1;
    }
}
