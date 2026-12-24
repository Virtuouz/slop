package io.github.virtuouz.slop.bosses.beam;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** {@code /slop_bosses beam}: to fire a beam from one place at another. */
public final class BeamCommand {
    private BeamCommand() {}

    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("beam")
                .then(Commands.literal("stop").executes(context -> stop(context.getSource())))
                .then(
                        Commands.argument("beam", ResourceLocationArgument.id())
                                .suggests((context, builder) ->
                                        SharedSuggestionProvider.suggestResource(
                                                GreatBeams.definitions(), builder))
                                .then(
                                        Commands.argument("from", Vec3Argument.vec3())
                                                .then(at())
                                                .then(follow())));
    }

    private static com.mojang.brigadier.builder.ArgumentBuilder<CommandSourceStack, ?> at() {
        return Commands.argument("to", Vec3Argument.vec3())
                .executes(
                        context -> fire(context, BeamPath.at(Vec3Argument.getVec3(context, "to"))))
                .then(
                        Commands.argument("then", Vec3Argument.vec3())
                                .executes(context ->
                                        fire(
                                                context,
                                                BeamPath.sweep(
                                                        List.of(
                                                                Vec3Argument.getVec3(context, "to"),
                                                                Vec3Argument.getVec3(
                                                                        context, "then"))))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> follow() {
        return Commands.literal("follow")
                .then(
                        Commands.argument("target", EntityArgument.entity())
                                .executes(context -> follow(context, 4))
                                .then(
                                        Commands.argument("speed", DoubleArgumentType.doubleArg(0))
                                                .executes(context ->
                                                        follow(
                                                                context,
                                                                DoubleArgumentType.getDouble(
                                                                        context, "speed")))));
    }

    private static int follow(CommandContext<CommandSourceStack> context, double speed)
            throws CommandSyntaxException {
        return fire(context, BeamPath.follow(EntityArgument.getEntity(context, "target"), speed));
    }

    private static int fire(CommandContext<CommandSourceStack> context, BeamPath path) {
        CommandSourceStack source = context.getSource();
        ResourceLocation id = ResourceLocationArgument.getId(context, "beam");
        var from = Vec3Argument.getVec3(context, "from");
        if (GreatBeams.fire(source.getLevel(), id, BeamSource.at(from), path, null).isEmpty()) {
            source.sendFailure(
                    Component.translatableWithFallback(
                            "commands.slop_bosses.beam.unknown", "There is no beam %s", id));
            return 0;
        }
        source.sendSuccess(
                () ->
                        Component.translatableWithFallback(
                                "commands.slop_bosses.beam.fired", "Fired %s", id.toString()),
                true);
        return 1;
    }

    private static int stop(CommandSourceStack source) {
        List<BeamHandle> running = GreatBeams.running(source.getLevel());
        running.forEach(BeamHandle::cancel);
        source.sendSuccess(
                () ->
                        Component.translatableWithFallback(
                                "commands.slop_bosses.beam.stopped",
                                "Stopped %s beams",
                                running.size()),
                true);
        return running.size();
    }
}
