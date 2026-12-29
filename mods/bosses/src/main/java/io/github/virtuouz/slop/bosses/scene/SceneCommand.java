package io.github.virtuouz.slop.bosses.scene;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.context.CommandContext;
import io.github.virtuouz.slop.core.api.scene.SceneDefinition;
import io.github.virtuouz.slop.core.api.scene.SceneRun;
import io.github.virtuouz.slop.core.api.scene.Scenes;
import java.util.Comparator;
import java.util.Optional;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** {@code /slop_bosses scene}, for operators: to build and test scenes. */
public final class SceneCommand {
    private SceneCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var play =
                Commands.literal("play")
                        .then(
                                Commands.argument("scene", ResourceLocationArgument.id())
                                        .suggests((context, builder) ->
                                                SharedSuggestionProvider.suggestResource(
                                                        Scenes.definitions().keySet(), builder))
                                        .executes(context ->
                                                play(context, context.getSource().getPosition()))
                                        .then(
                                                Commands.argument("pos", Vec3Argument.vec3())
                                                        .executes(context ->
                                                                play(
                                                                        context,
                                                                        Vec3Argument.getVec3(
                                                                                context, "pos")))));
        var jump =
                Commands.literal("jump")
                        .then(
                                Commands.argument("seconds", DoubleArgumentType.doubleArg(0, 3600))
                                        .executes(SceneCommand::jump));
        var scene =
                Commands.literal("scene")
                        .requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(play)
                        .then(Commands.literal("stop").executes(SceneCommand::stop))
                        .then(jump);
        // Joins the mod's command; the permission is this node's own.
        dispatcher.register(
                Commands.literal("slop_bosses")
                        .requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(scene));
    }

    private static int play(CommandContext<CommandSourceStack> context, Vec3 at) {
        CommandSourceStack source = context.getSource();
        ResourceLocation id = ResourceLocationArgument.getId(context, "scene");
        if (!Scenes.definitions().containsKey(id)) {
            source.sendFailure(
                    Component.translatableWithFallback(
                            "commands.slop_bosses.scene.unknown",
                            "There is no scene %s",
                            id.toString()));
            return 0;
        }
        if (Scenes.play(source.getLevel(), id, at).isEmpty()) {
            source.sendFailure(
                    Component.translatableWithFallback(
                            "commands.slop_bosses.scene.busy",
                            "Another scene is running here or a progression requirement hasn’t been met"));
            return 0;
        }
        source.sendSuccess(
                () ->
                        Component.translatableWithFallback(
                                "commands.slop_bosses.scene.playing", "Playing %s", id.toString()),
                true);
        return 1;
    }

    private static Optional<SceneRun> nearest(CommandSourceStack source) {
        Optional<SceneRun> nearest =
                Scenes.running(source.getLevel()).stream()
                        .min(
                                Comparator.comparingDouble(
                                        run -> run.origin().distanceToSqr(source.getPosition())));
        if (nearest.isEmpty()) {
            source.sendFailure(
                    Component.translatableWithFallback(
                            "commands.slop_bosses.scene.none", "No scene plays here"));
        }
        return nearest;
    }

    private static int stop(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        Optional<SceneRun> run = nearest(source);
        run.ifPresent(found -> {
            Scenes.stop(source.getLevel(), found);
            source.sendSuccess(
                    () ->
                            Component.translatableWithFallback(
                                    "commands.slop_bosses.scene.stopped",
                                    "Stopped %s",
                                    found.id().toString()),
                    true);
        });
        return run.isPresent() ? 1 : 0;
    }

    private static int jump(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        Optional<SceneRun> run = nearest(source);
        double seconds = DoubleArgumentType.getDouble(context, "seconds");
        run.ifPresent(found -> {
            Scenes.jump(found, SceneDefinition.ticks(seconds));
            source.sendSuccess(
                    () ->
                            Component.translatableWithFallback(
                                    "commands.slop_bosses.scene.jumped",
                                    "%s is at second %s",
                                    found.id().toString(),
                                    found.clock() / 20.0),
                    true);
        });
        return run.isPresent() ? 1 : 0;
    }
}
