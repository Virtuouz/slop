package io.github.virtuouz.slop.bosses.shatter;

import com.google.gson.JsonParseException;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import io.github.virtuouz.slop.bosses.reset.ArenaRules;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

/**
 * {@code /slop_bosses island}, for admins (level 3): to try the breaking, and to mend. What is
 * broken by command comes back by itself after a time, too.
 */
final class BreakCommand {
    private static final int SECONDS = 120;

    private BreakCommand() {}

    static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) ->
                dispatcher.register(
                        Commands.literal("slop_bosses")
                                .requires(
                                        source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                                .then(
                                        Commands.literal("island")
                                                .requires(source ->
                                                        source.hasPermission(Commands.LEVEL_ADMINS))
                                                .then(
                                                        Commands.literal("preview")
                                                                .then(
                                                                        part().executes(
                                                                                        BreakCommand
                                                                                                ::preview)))
                                                .then(
                                                        Commands.literal("break")
                                                                .then(
                                                                        part().executes(context ->
                                                                                        breakOff(
                                                                                                context,
                                                                                                SECONDS))
                                                                                .then(
                                                                                        Commands
                                                                                                .argument(
                                                                                                        "seconds",
                                                                                                        IntegerArgumentType
                                                                                                                .integer(
                                                                                                                        1,
                                                                                                                        3600))
                                                                                                .executes(
                                                                                                        context ->
                                                                                                                breakOff(
                                                                                                                        context,
                                                                                                                        IntegerArgumentType
                                                                                                                                .getInteger(
                                                                                                                                        context,
                                                                                                                                        "seconds"))))))
                                                .then(
                                                        Commands.literal("restore")
                                                                .executes(context ->
                                                                        restore(
                                                                                context
                                                                                        .getSource())))
                                                .then(
                                                        Commands.literal("give_up")
                                                                .then(
                                                                        part().executes(context ->
                                                                                        giveUp(
                                                                                                context,
                                                                                                false))
                                                                                .then(
                                                                                        Commands
                                                                                                .literal(
                                                                                                        "confirm")
                                                                                                .executes(
                                                                                                        context ->
                                                                                                                giveUp(
                                                                                                                        context,
                                                                                                                        true)))))
                                                .then(
                                                        Commands.literal("status")
                                                                .executes(context ->
                                                                        status(
                                                                                context
                                                                                        .getSource()))))));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, ResourceLocation> part() {
        return Commands.argument("part", ResourceLocationArgument.id())
                .suggests((context, builder) ->
                        SharedSuggestionProvider.suggestResource(IslandBreaks.names(), builder));
    }

    /** The dimension a part is in, wherever the command was typed. */
    private static ServerLevel level(CommandSourceStack source, ResourceLocation part) {
        var area = ArenaRules.now(source.getLevel(), BreakShapes.get(part).area()).area();
        ServerLevel level = source.getServer().getLevel(area.dimension());
        if (level == null) {
            throw new JsonParseException("there is no dimension " + area.dimension().location());
        }
        return level;
    }

    private static int preview(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ResourceLocation part = ResourceLocationArgument.getId(context, "part");
        try {
            IslandBreaks.preview(
                    level(source, part),
                    part,
                    report ->
                            say(
                                    source,
                                    "preview",
                                    report.shape(),
                                    report.blocks(),
                                    report.holders(),
                                    report.entities()));
        } catch (JsonParseException e) {
            return refuse(source, e.getMessage());
        }
        say(source, "counting", part);
        return 1;
    }

    private static int breakOff(CommandContext<CommandSourceStack> context, int seconds) {
        CommandSourceStack source = context.getSource();
        ResourceLocation part = ResourceLocationArgument.getId(context, "part");
        try {
            ServerLevel level = level(source, part);
            var refused = IslandBreaks.breakOff(level, part, null, false);
            if (refused.isPresent()) {
                return refuse(source, refused.get());
            }
            IslandBreaks.keep(level, BreakShapes.get(part).warningTicks() + seconds * 20);
        } catch (JsonParseException e) {
            return refuse(source, e.getMessage());
        }
        say(source, "breaking", part, seconds);
        return 1;
    }

    /** Says first what would be lost. */
    private static int giveUp(CommandContext<CommandSourceStack> context, boolean confirmed) {
        CommandSourceStack source = context.getSource();
        ResourceLocation part = ResourceLocationArgument.getId(context, "part");
        try {
            ServerLevel level = level(source, part);
            if (confirmed) {
                say(source, "gave_up", part, IslandBreaks.giveUp(level, part).getFileName());
                return 1;
            }
            for (IslandBreaks.Unknown unknown : IslandBreaks.unknown(level)) {
                if (unknown.shape().equals(part)) {
                    say(
                            source,
                            "give_up",
                            part,
                            unknown.chunks(),
                            String.join(", ", unknown.names()),
                            "/slop_bosses island give_up " + part + " confirm");
                    return 1;
                }
            }
            return refuse(source, "nothing of " + part + " waits for a mod");
        } catch (JsonParseException e) {
            return refuse(source, e.getMessage());
        }
    }

    private static int restore(CommandSourceStack source) {
        int restored = 0;
        for (ServerLevel level : source.getServer().getAllLevels()) {
            restored += IslandBreaks.restore(level) ? 1 : 0;
        }
        if (restored == 0) {
            return refuse(source, "nothing is broken");
        }
        say(source, "restoring");
        return 1;
    }

    private static int status(CommandSourceStack source) {
        int count = 0;
        for (ServerLevel level : source.getServer().getAllLevels()) {
            List<IslandBreaks.Report> reports = IslandBreaks.status(level);
            for (IslandBreaks.Report report : reports) {
                say(
                        source,
                        "status",
                        report.shape(),
                        report.stage(),
                        report.blocks(),
                        report.changed(),
                        String.format(Locale.ROOT, "%.1f", report.longestNanos() / 1e6));
            }
            for (IslandBreaks.Unknown unknown : IslandBreaks.unknown(level)) {
                say(
                        source,
                        "waits",
                        unknown.shape(),
                        unknown.chunks(),
                        String.join(", ", unknown.names()));
            }
            count += reports.size();
        }
        if (count == 0) {
            say(source, "whole");
        }
        return count;
    }

    private static void say(CommandSourceStack source, String key, Object... values) {
        Object[] texts = new Object[values.length];
        for (int i = 0; i < values.length; i++) {
            texts[i] = String.valueOf(values[i]);
        }
        source.sendSuccess(
                () -> Component.translatable("commands.slop_bosses.island." + key, texts), false);
    }

    private static int refuse(CommandSourceStack source, String reason) {
        source.sendFailure(Component.translatable("commands.slop_bosses.island.refused", reason));
        return 0;
    }
}
