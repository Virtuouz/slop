package io.github.virtuouz.slop.events;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import com.mojang.brigadier.CommandDispatcher;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

final class EventCommands {
    private EventCommands() {}

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var root = literal("slop_events").requires(source -> source.hasPermission(2));
        root.then(
                literal("director")
                        .executes(context -> {
                            var source = context.getSource();
                            for (var line : EventBook.of(source.getServer()).director.report())
                                source.sendSuccess(() -> Component.literal(line), false);
                            return 1;
                        }));
        root.then(
                literal("list")
                        .executes(context -> {
                            var source = context.getSource();
                            var book = EventBook.of(source.getServer());
                            for (var id : book.definitions.keySet()) {
                                var run = book.running.get(id);
                                String line =
                                        run != null
                                                ? run.status()
                                                : id
                                                        + (SlopEvents.CONFIG
                                                                        .get()
                                                                        .disabled()
                                                                        .contains(id)
                                                                ? " (disabled)"
                                                                : "");
                                var last = book.lastFailures.get(id);
                                source.sendSuccess(
                                        () ->
                                                Component.literal(
                                                        last == null ? line : line + " / " + last),
                                        false);
                            }
                            book.problems.forEach((id, why) ->
                                    source.sendFailure(Component.literal(id + " / " + why)));
                            return book.definitions.size();
                        }));
        for (String verb : List.of("start", "stop", "skip", "why")) {
            root.then(
                    literal(verb)
                            .then(
                                    argument("event", ResourceLocationArgument.id())
                                            .suggests((context, builder) ->
                                                    SharedSuggestionProvider.suggestResource(
                                                            EventBook.of(
                                                                            context.getSource()
                                                                                    .getServer())
                                                                    .definitions
                                                                    .keySet(),
                                                            builder))
                                            .executes(context ->
                                                    execute(
                                                            context.getSource(),
                                                            verb,
                                                            ResourceLocationArgument.getId(
                                                                    context, "event")))));
        }
        dispatcher.register(root);
        // For everybody: whether the Borrowed Face may come with one's own.
        var face = literal("borrowed_face");
        for (boolean keep : List.of(true, false))
            face.then(
                    literal(keep ? "keep" : "lend")
                            .executes(context -> {
                                var player = context.getSource().getPlayerOrException();
                                Faces.keep(context.getSource().getServer(), player.getUUID(), keep);
                                context.getSource()
                                        .sendSuccess(
                                                () ->
                                                        Component.literal(
                                                                keep
                                                                        ? "Encounters can no longer use your skin."
                                                                        : "Your face may be borrowed."),
                                                false);
                                return 1;
                            }));
        dispatcher.register(face);
    }

    private static int execute(CommandSourceStack source, String verb, ResourceLocation id) {
        var book = EventBook.of(source.getServer());
        var player = source.getPlayer();
        if (verb.equals("why") || verb.equals("start")) {
            var why = verb.equals("why") ? book.reason(id, player) : book.blocked(id, player);
            if (why != null) {
                source.sendFailure(Component.literal(id + " / " + why));
                return 0;
            }
            if (verb.equals("start")) book.start(id, player);
        } else {
            var run = book.running.get(id);
            if (run == null) {
                source.sendFailure(Component.literal("Not running: " + id));
                return 0;
            }
            if (verb.equals("stop")) book.stop(run, false);
            else book.skip(run);
        }
        source.sendSuccess(
                () -> Component.literal(verb.equals("why") ? id + " can start" : verb + " " + id),
                true);
        return 1;
    }
}
