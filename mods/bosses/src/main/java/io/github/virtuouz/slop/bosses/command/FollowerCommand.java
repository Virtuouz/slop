package io.github.virtuouz.slop.bosses.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.github.virtuouz.slop.bosses.entity.Boss;
import java.util.function.BiPredicate;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/** {@code /slop_bosses followers}: those of the nearest boss. */
final class FollowerCommand {
    private FollowerCommand() {}

    static LiteralArgumentBuilder<CommandSourceStack> followers() {
        return Commands.literal("followers")
                .executes(context -> {
                    Boss boss = BossCommand.nearest(context.getSource());
                    return boss == null ? 0 : list(context.getSource(), boss);
                })
                .then(change("defeat", (boss, number) -> boss.followers().defeat(number)))
                .then(change("revive", (boss, number) -> boss.followers().reviveNow(number)));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> change(
            String word, BiPredicate<Boss, Integer> what) {
        return Commands.literal(word)
                .then(
                        Commands.argument("number", IntegerArgumentType.integer(1))
                                .executes(context -> {
                                    Boss boss = BossCommand.nearest(context.getSource());
                                    int number = IntegerArgumentType.getInteger(context, "number");
                                    if (boss == null || !what.test(boss, number)) {
                                        return 0;
                                    }
                                    return list(context.getSource(), boss);
                                }));
    }

    private static int list(CommandSourceStack source, Boss boss) {
        if (boss.followers().count() == 0) {
            source.sendFailure(
                    Component.translatableWithFallback(
                            "commands.slop_bosses.no_followers",
                            "%s has no followers",
                            boss.getDisplayName()));
            return 0;
        }
        boss.followers()
                .describe()
                .forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return boss.followers().count();
    }
}
