package io.github.virtuouz.slop.core.impl;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.virtuouz.slop.core.SlopCore;
import io.github.virtuouz.slop.core.api.gate.Gates;
import java.util.Collection;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/** {@code /slop gates list|open|close|reset|show}. */
final class GateCommand {
    private GateCommand() {}

    static LiteralArgumentBuilder<CommandSourceStack> create() {
        return Commands.literal("gates")
                .then(Commands.literal("list").executes(GateCommand::list))
                .then(change("open", true))
                .then(change("close", false))
                .then(change("reset", null))
                .then(
                        Commands.literal("show")
                                .then(
                                        gate().executes(context ->
                                                        show(
                                                                context,
                                                                java.util.List.of(
                                                                        context.getSource()
                                                                                .getPlayerOrException())))
                                                .then(
                                                        Commands.argument(
                                                                        "players",
                                                                        EntityArgument.players())
                                                                .executes(context ->
                                                                        show(
                                                                                context,
                                                                                EntityArgument
                                                                                        .getPlayers(
                                                                                                context,
                                                                                                "players"))))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> change(
            String word, @Nullable Boolean open) {
        return Commands.literal(word).then(gate().executes(context -> set(context, open)));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, ResourceLocation> gate() {
        return Commands.argument("gate", ResourceLocationArgument.id())
                .suggests((context, builder) ->
                        SharedSuggestionProvider.suggestResource(
                                known(context.getSource()), builder));
    }

    private static Set<ResourceLocation> known(CommandSourceStack source) {
        Set<ResourceLocation> known = new TreeSet<>(GateRules.loaded());
        known.addAll(GateStore.of(source.getServer()).all().keySet());
        return known;
    }

    private static int list(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        Set<ResourceLocation> known = known(source);
        send(source, "list", "%s gates", known.size());
        if (!SlopCore.CONFIG.get().gates()) {
            send(source, "off", "All gates are switched off in config/slop_core.json");
        }
        for (ResourceLocation id : known) {
            boolean open = Gates.check(source.getServer(), id).open();
            boolean held = GateStore.of(source.getServer()).get(id) != null;
            send(
                    source,
                    (open ? "open" : "closed") + (held ? "_held" : ""),
                    "%s: " + (open ? "open" : "closed") + (held ? ", by command" : ""),
                    id.toString());
        }
        for (ResourceLocation id : GateRules.broken()) {
            send(source, "broken", "%s: its file is broken, see the server log", id.toString());
        }
        return known.size();
    }

    private static int set(CommandContext<CommandSourceStack> context, @Nullable Boolean open) {
        CommandSourceStack source = context.getSource();
        ResourceLocation id = ResourceLocationArgument.getId(context, "gate");
        GateStore.of(source.getServer()).set(id, open);
        boolean now = Gates.check(source.getServer(), id).open();
        send(
                source,
                now ? "now_open" : "now_closed",
                "%s is " + (now ? "open" : "closed"),
                id.toString());
        return 1;
    }

    /** As those players would see it now: nothing if it is open for them. */
    private static int show(
            CommandContext<CommandSourceStack> context, Collection<ServerPlayer> players)
            throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ResourceLocation id = ResourceLocationArgument.getId(context, "gate");
        int closed = 0;
        for (ServerPlayer player : players) {
            Gates.Answer answer = Gates.check(source.getServer(), id, player.getUUID());
            Gates.tell(player, answer);
            if (!answer.open()) {
                closed++;
            }
        }
        send(source, "shown", "Closed for %s of %s", closed, players.size());
        return closed;
    }

    private static void send(
            CommandSourceStack source, String key, String fallback, Object... values) {
        // The fallback text is what players without the mod see.
        source.sendSuccess(
                () ->
                        Component.translatableWithFallback(
                                "commands.slop_core.gates." + key, fallback, values),
                false);
    }
}
