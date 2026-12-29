package io.github.virtuouz.slop.bosses.reset;

import com.google.gson.JsonParseException;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import io.github.virtuouz.slop.bosses.SlopBosses;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

/**
 * {@code /slop_bosses reset}, for admins (level 3). A reset only starts after a preview that counts
 * what would go, and a confirmation by whoever asked for it, within a minute.
 */
final class ResetCommand {
    private static final int CONFIRM_TICKS = 20 * 60;
    private static final int LISTED = 8;

    private record Asked(ArenaReset.Preview preview, int until) {}

    /** By who asked: a player, the console or a command block. */
    private static final Map<String, Asked> asked = new HashMap<>();

    private ResetCommand() {}

    static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) ->
                dispatcher.register(
                        Commands.literal("slop_bosses")
                                .requires(
                                        source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                                .then(command())));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> asked.clear());
    }

    private static LiteralArgumentBuilder<CommandSourceStack> command() {
        var area =
                Commands.argument("area", ResourceLocationArgument.id())
                        .suggests((context, builder) ->
                                SharedSuggestionProvider.suggestResource(
                                        ArenaAreas.names(), builder))
                        .executes(context -> preview(context, null));
        for (ResetMode mode : new ResetMode[] {ResetMode.RECORDED, ResetMode.EVERYTHING}) {
            area.then(
                    Commands.literal(mode.getSerializedName())
                            .executes(context -> preview(context, mode)));
        }
        return Commands.literal("reset")
                // More than the mod's other commands need, and more than command blocks have.
                .requires(source -> source.hasPermission(Commands.LEVEL_ADMINS))
                .then(Commands.literal("preview").then(area))
                .then(Commands.literal("confirm").executes(context -> confirm(context.getSource())))
                .then(Commands.literal("cancel").executes(context -> cancel(context.getSource())))
                .then(Commands.literal("status").executes(context -> status(context.getSource())));
    }

    private static String asker(CommandSourceStack source) {
        return source.getEntity() == null
                ? source.getTextName()
                : source.getEntity().getStringUUID();
    }

    private static int preview(CommandContext<CommandSourceStack> context, ResetMode mode) {
        CommandSourceStack source = context.getSource();
        ResourceLocation id = ResourceLocationArgument.getId(context, "area");
        String asker = asker(source);
        asked.remove(asker);
        try {
            ArenaArea area = ArenaAreas.get(id);
            ServerLevel level = source.getServer().getLevel(area.dimension());
            if (level == null) {
                throw new JsonParseException(
                        "there is no dimension " + area.dimension().location());
            }
            ArenaReset.Preview preview =
                    ArenaReset.preview(level, area, mode, done -> counted(source, asker, done));
            // Only the latest preview can be confirmed.
            asked.put(asker, new Asked(preview, Integer.MAX_VALUE));
        } catch (JsonParseException e) {
            return refuse(source, e.getMessage());
        }
        say(source, "counting", "Counting what a reset of %s would remove...", id);
        return 1;
    }

    private static void counted(
            CommandSourceStack source, String asker, ArenaReset.Preview preview) {
        Asked latest = asked.get(asker);
        if (latest == null || latest.preview() != preview) {
            return;
        }
        asked.put(asker, new Asked(preview, source.getServer().getTickCount() + CONFIRM_TICKS));
        ResetReport report = preview.report();
        SlopBosses.LOGGER.info("Preview for {}: {}", source.getTextName(), report);
        say(
                source,
                "preview",
                "%s, mode %s, in %s loaded chunks (%s not loaded stay as they are):",
                report.area(),
                report.mode().getSerializedName(),
                report.chunks(),
                report.notLoaded());
        describe(source, report);
        say(
                source,
                "confirm",
                "Nothing was removed yet. This deletes for good: run /slop_bosses reset confirm"
                        + " within 60 seconds to do it.");
    }

    private static void describe(CommandSourceStack source, ResetReport report) {
        say(
                source,
                "counts",
                "%s blocks, %s entities, %s containers with %s item stacks to drop",
                report.blockCount(),
                report.entityCount(),
                report.containers(),
                report.stacks());
        list(source, report.blocks());
        list(source, report.entities());
    }

    private static void list(CommandSourceStack source, Map<ResourceLocation, Long> counts) {
        if (counts.isEmpty()) {
            return;
        }
        String most =
                counts.entrySet().stream()
                        .sorted(Map.Entry.comparingByValue(Comparator.reverseOrder()))
                        .limit(LISTED)
                        .map(entry -> entry.getValue() + " " + entry.getKey())
                        .collect(Collectors.joining(", "));
        say(
                source,
                "list",
                "  %s%s",
                most,
                counts.size() > LISTED ? ", and others (all in the log)" : "");
    }

    private static int confirm(CommandSourceStack source) {
        Asked latest = asked.get(asker(source));
        if (latest == null
                || !latest.preview().counted()
                || source.getServer().getTickCount() > latest.until()) {
            return refuse(
                    source, "there is nothing to confirm. Run a preview and wait for its count");
        }
        var refused = latest.preview().start(ArenaReset.centre(latest.preview().area()));
        if (refused.isPresent()) {
            return refuse(source, refused.get());
        }
        asked.remove(asker(source));
        say(source, "started", "The reset has started.");
        return 1;
    }

    /** In the dimension of the command, or else wherever one runs. */
    private static ServerLevel running(CommandSourceStack source) {
        if (ArenaReset.isRunning(source.getLevel())) {
            return source.getLevel();
        }
        for (ServerLevel level : source.getServer().getAllLevels()) {
            if (ArenaReset.isRunning(level)) {
                return level;
            }
        }
        return null;
    }

    private static int cancel(CommandSourceStack source) {
        boolean previewed = asked.remove(asker(source)) != null;
        ServerLevel level = running(source);
        if (level != null) {
            ArenaReset.cancel(level);
            say(
                    source,
                    "cancelled",
                    "Reset stopped. Anything already deleted is permanently lost.");
            return 1;
        }
        if (previewed) {
            say(source, "forgotten", "The preview was dropped.");
            return 1;
        }
        return refuse(source, "no reset is running");
    }

    private static int status(CommandSourceStack source) {
        ServerLevel level = running(source);
        if (level == null) {
            return refuse(source, "no reset is running");
        }
        ResetReport report = ArenaReset.progress(level).orElseThrow();
        say(
                source,
                "running",
                "Resetting %s in %s chunks, %s ticks so far. Removed:",
                report.area(),
                report.chunks(),
                report.ticks());
        describe(source, report);
        return 1;
    }

    private static void say(
            CommandSourceStack source, String key, String fallback, Object... values) {
        Object[] texts = new Object[values.length];
        for (int i = 0; i < values.length; i++) {
            texts[i] = String.valueOf(values[i]);
        }
        source.sendSuccess(
                () ->
                        Component.translatableWithFallback(
                                "commands.slop_bosses.reset." + key, fallback, texts),
                false);
    }

    private static int refuse(CommandSourceStack source, String reason) {
        source.sendFailure(
                Component.translatableWithFallback(
                        "commands.slop_bosses.reset.refused", "Refused: %s", reason));
        return 0;
    }
}
