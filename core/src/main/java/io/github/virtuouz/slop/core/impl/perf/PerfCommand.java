package io.github.virtuouz.slop.core.impl.perf;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.github.virtuouz.slop.core.SlopCore;
import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/** {@code /slop perf start|stop|report}. */
public final class PerfCommand {
    /** Parts listed in chat. The file has them all. */
    private static final int SHOWN = 10;

    private PerfCommand() {}

    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("perf")
                .then(
                        Commands.literal("start")
                                .executes(context -> {
                                    Recorder.start(context.getSource().getServer());
                                    say(context.getSource(), "Measuring. See /slop perf report.");
                                    return 1;
                                }))
                .then(
                        Commands.literal("stop")
                                .executes(context -> {
                                    Recorder.stop();
                                    say(context.getSource(), "Stopped measuring.");
                                    return 1;
                                }))
                .then(
                        Commands.literal("report")
                                .executes(context -> report(context.getSource(), null))
                                .then(
                                        Commands.argument(
                                                        "earlier",
                                                        StringArgumentType.greedyString())
                                                .executes(context ->
                                                        report(
                                                                context.getSource(),
                                                                StringArgumentType.getString(
                                                                        context, "earlier")))));
    }

    /** The folder reports are written to, in the game's own. */
    public static Path folder() {
        return FabricLoader.getInstance().getGameDir().resolve("slop-perf");
    }

    private static int report(CommandSourceStack source, String earlier) {
        Snapshot shot = Recorder.snapshot();
        if (shot == null || shot.ticks() == 0) {
            source.sendFailure(Component.literal("Nothing measured. Use /slop perf start."));
            return 0;
        }
        summary(shot).forEach(line -> say(source, line));
        Table table = new Table();
        table.add("measured", shot);
        String name =
                LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"))
                        + ".tsv";
        try {
            // Only a name, so that the command reads nothing outside the folder.
            Table before =
                    earlier == null
                            ? null
                            : Table.read(folder().resolve(Path.of(earlier).getFileName()));
            table.write(folder().resolve(name), List.of("Minecraft server"), before);
            say(source, "Written to slop-perf/" + name);
        } catch (IOException | RuntimeException e) {
            SlopCore.LOGGER.error("Could not write the performance report", e);
            source.sendFailure(Component.literal("Could not write the file. See the server log."));
        }
        return 1;
    }

    /** The lines that fit in chat: the tick, then the parts that take the most. */
    public static List<String> summary(Snapshot shot) {
        List<String> lines = new ArrayList<>();
        long[] sorted = shot.tickNanos().clone();
        Arrays.sort(sorted);
        lines.add(
                String.format(
                        Locale.ROOT,
                        "%d ticks, tick ms: median %.1f, 95th %.1f, 99th %.1f, longest %.1f",
                        shot.ticks(),
                        Table.at(sorted, 0.5),
                        Table.at(sorted, 0.95),
                        Table.at(sorted, 0.99),
                        Table.at(sorted, 1)));
        shot.parts().stream()
                .sorted(Comparator.comparingLong(Snapshot.Part::serverNanos).reversed())
                .limit(SHOWN)
                .forEach(part ->
                        lines.add(
                                String.format(
                                        Locale.ROOT,
                                        "%.3f ms/tick  %s / %s",
                                        part.serverNanos() / 1e6 / Math.max(1, shot.ticks()),
                                        part.mod(),
                                        part.name())));
        return lines;
    }

    private static void say(CommandSourceStack source, String text) {
        source.sendSuccess(() -> Component.literal(text), false);
    }
}
