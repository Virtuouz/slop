package io.github.virtuouz.slop.bosses.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import io.github.virtuouz.slop.bosses.attack.Attacks;
import io.github.virtuouz.slop.bosses.attack.Ending;
import io.github.virtuouz.slop.bosses.attack.FightRules;
import io.github.virtuouz.slop.bosses.entity.Boss;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

/**
 * {@code /slop_bosses attacks}: what the nearest boss could do now, why it did what it did last,
 * and where its numbers come from. Also {@code move}, which starts one.
 */
final class AttackCommand {
    static final String STOP = "stop";

    private AttackCommand() {}

    static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("attacks")
                .executes(context -> lines(context, Attacks::describe))
                .then(Commands.literal("why").executes(context -> lines(context, Attacks::why)))
                .then(
                        Commands.literal("show")
                                .then(
                                        Commands.argument("attack", StringArgumentType.word())
                                                .suggests((context, builder) ->
                                                        names(
                                                                context.getSource(),
                                                                builder,
                                                                FightRules.BOSS))
                                                .executes(AttackCommand::show)));
    }

    /**
     * The names the nearest boss knows, and one word more. No boss is no mistake while someone is
     * typing.
     */
    static CompletableFuture<Suggestions> names(
            CommandSourceStack source, SuggestionsBuilder builder, String more) {
        List<String> names = new ArrayList<>();
        Boss boss = BossCommand.nearestOrNull(source);
        if (boss != null && boss.attacks() != null) {
            names.addAll(boss.attacks().names());
            names.add(more);
        }
        return SharedSuggestionProvider.suggest(names, builder);
    }

    static int move(CommandSourceStack source, String name) {
        Boss boss = BossCommand.nearest(source);
        if (boss == null) {
            return 0;
        }
        Attacks attacks = boss.attacks();
        if (attacks == null || !name.equals(STOP) && !attacks.names().contains(name)) {
            return boss.behavior().perform(boss, name) ? 1 : 0;
        }
        if (name.equals(STOP)) {
            int stopped = attacks.running().size();
            attacks.breakOff(Ending.STOPPED);
            return stopped;
        }
        String problem = attacks.cast(name);
        if (problem != null) {
            source.sendFailure(
                    Component.translatableWithFallback(
                            "commands.slop_bosses.move.refused", "Not %s: %s", name, problem));
            return 0;
        }
        return 1;
    }

    private static int lines(
            CommandContext<CommandSourceStack> context, Function<Attacks, List<String>> what) {
        Attacks attacks = attacks(context.getSource());
        if (attacks == null) {
            return 0;
        }
        List<String> lines = what.apply(attacks);
        if (lines.isEmpty()) {
            context.getSource()
                    .sendFailure(
                            Component.translatableWithFallback(
                                    "commands.slop_bosses.attacks.not_yet",
                                    "It hasn't chosen an attack yet"));
        }
        return say(context.getSource(), lines);
    }

    private static int show(CommandContext<CommandSourceStack> context) {
        Attacks attacks = attacks(context.getSource());
        if (attacks == null) {
            return 0;
        }
        String name = StringArgumentType.getString(context, "attack");
        List<String> lines = attacks.settings(name);
        if (lines.isEmpty()) {
            context.getSource()
                    .sendFailure(
                            Component.translatableWithFallback(
                                    "commands.slop_bosses.attacks.usual",
                                    "No file says anything about %s",
                                    name));
        }
        return say(context.getSource(), lines);
    }

    private static int say(CommandSourceStack source, List<String> lines) {
        lines.forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return lines.size();
    }

    private static Attacks attacks(CommandSourceStack source) {
        Boss boss = BossCommand.nearest(source);
        if (boss == null) {
            return null;
        }
        if (boss.attacks() == null) {
            source.sendFailure(
                    Component.translatableWithFallback(
                            "commands.slop_bosses.attacks.none",
                            "%s has no file for its attacks",
                            boss.getDisplayName()));
        }
        return boss.attacks();
    }
}
