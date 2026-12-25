package io.github.virtuouz.slop.core.impl;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.virtuouz.slop.core.api.memory.Fact;
import io.github.virtuouz.slop.core.api.memory.Facts;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * {@code /slop facts list|set|clear} for the world, and {@code /slop facts player <players> ...}
 * for players' own records.
 */
final class FactCommand {
    private FactCommand() {}

    /** Whose records a command is about. */
    @FunctionalInterface
    private interface Of {
        List<Record> get(CommandContext<CommandSourceStack> context) throws CommandSyntaxException;
    }

    private record Record(String name, Facts facts) {}

    static LiteralArgumentBuilder<CommandSourceStack> create() {
        LiteralArgumentBuilder<CommandSourceStack> facts = Commands.literal("facts");
        Of world =
                context ->
                        List.of(new Record("world", Facts.world(context.getSource().getServer())));
        actions(world).forEach(facts::then);
        Of players =
                context -> {
                    Collection<GameProfile> profiles =
                            GameProfileArgument.getGameProfiles(context, "players");
                    return profiles.stream()
                            .map(profile ->
                                    new Record(
                                            profile.getName(),
                                            Facts.player(
                                                    context.getSource().getServer(),
                                                    profile.getId())))
                            .toList();
                };
        RequiredArgumentBuilder<CommandSourceStack, GameProfileArgument.Result> who =
                Commands.argument("players", GameProfileArgument.gameProfile());
        actions(players).forEach(who::then);
        return facts.then(Commands.literal("player").then(who));
    }

    private static List<LiteralArgumentBuilder<CommandSourceStack>> actions(Of of) {
        return List.of(
                Commands.literal("list").executes(context -> list(context, of)),
                Commands.literal("set")
                        .then(
                                fact(of).executes(context -> set(context, of, 1))
                                        .then(
                                                Commands.argument(
                                                                "count",
                                                                LongArgumentType.longArg(1))
                                                        .executes(context ->
                                                                set(
                                                                        context,
                                                                        of,
                                                                        LongArgumentType.getLong(
                                                                                context,
                                                                                "count"))))),
                Commands.literal("clear").then(fact(of).executes(context -> set(context, of, 0))));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, ResourceLocation> fact(Of of) {
        return Commands.argument("fact", ResourceLocationArgument.id())
                .suggests((context, builder) ->
                        SharedSuggestionProvider.suggestResource(
                                Facts.world(context.getSource().getServer()).all().keySet(),
                                builder));
    }

    private static int list(CommandContext<CommandSourceStack> context, Of of)
            throws CommandSyntaxException {
        int found = 0;
        for (Record record : of.get(context)) {
            Map<ResourceLocation, Fact> facts = record.facts().all();
            send(context, "list", "%s: %s facts", record.name(), facts.size());
            facts.forEach((id, fact) ->
                    send(
                            context,
                            "entry",
                            "%s: %s times, first at tick %s, last at tick %s",
                            id.toString(),
                            fact.count(),
                            fact.first(),
                            fact.last()));
            found += facts.size();
        }
        return found;
    }

    private static int set(CommandContext<CommandSourceStack> context, Of of, long count)
            throws CommandSyntaxException {
        ResourceLocation id = ResourceLocationArgument.getId(context, "fact");
        List<Record> records = of.get(context);
        for (Record record : records) {
            record.facts().set(id, count);
            if (count > 0) {
                send(context, "set", "%s: %s is now %s", record.name(), id.toString(), count);
            } else {
                send(context, "clear", "%s: forgot %s", record.name(), id.toString());
            }
        }
        return records.size();
    }

    private static void send(
            CommandContext<CommandSourceStack> context,
            String key,
            String fallback,
            Object... values) {
        // The fallback text is what players without the mod see.
        context.getSource()
                .sendSuccess(
                        () ->
                                Component.translatableWithFallback(
                                        "commands.slop_core.facts." + key, fallback, values),
                        false);
    }
}
