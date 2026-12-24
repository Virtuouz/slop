package io.github.virtuouz.slop.bosses.field;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import java.util.stream.StreamSupport;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** {@code /slop_bosses field}, for operators to try a field. */
final class ForceFieldCommand {
    private ForceFieldCommand() {}

    static void register() {
        CommandRegistrationCallback.EVENT.register(
                (dispatcher, access, environment) -> register(dispatcher));
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                Commands.literal("slop_bosses")
                        .requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(
                                Commands.literal("field")
                                        .then(place())
                                        .then(
                                                Commands.literal("end")
                                                        .executes(context ->
                                                                end(context.getSource())))));
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> place() {
        return Commands.literal("place")
                .then(
                        Commands.argument("field", ResourceLocationArgument.id())
                                .suggests((context, builder) ->
                                        SharedSuggestionProvider.suggestResource(
                                                StreamSupport.stream(
                                                        FieldTypes.ids().spliterator(), false),
                                                builder))
                                .executes(context ->
                                        place(context, context.getSource().getPosition(), 0))
                                .then(
                                        Commands.argument("pos", Vec3Argument.vec3())
                                                .executes(context ->
                                                        place(
                                                                context,
                                                                Vec3Argument.getVec3(
                                                                        context, "pos"),
                                                                0))
                                                .then(
                                                        Commands.argument(
                                                                        "seconds",
                                                                        IntegerArgumentType.integer(
                                                                                1, 3600))
                                                                .executes(context ->
                                                                        place(
                                                                                context,
                                                                                Vec3Argument
                                                                                        .getVec3(
                                                                                                context,
                                                                                                "pos"),
                                                                                IntegerArgumentType
                                                                                        .getInteger(
                                                                                                context,
                                                                                                "seconds"))))));
    }

    private static int place(CommandContext<CommandSourceStack> context, Vec3 at, int seconds) {
        CommandSourceStack source = context.getSource();
        ResourceLocation id = ResourceLocationArgument.getId(context, "field");
        FieldType type = FieldTypes.get(id).orElse(null);
        if (type == null) {
            source.sendFailure(
                    Component.translatableWithFallback(
                            "commands.slop_bosses.field.unknown",
                            "There is no force field called %s",
                            id.toString()));
            return 0;
        }
        ForceFields.start(
                source.getLevel(), at, type, null, seconds > 0 ? seconds * 20 : type.duration());
        source.sendSuccess(
                () ->
                        Component.translatableWithFallback(
                                "commands.slop_bosses.field.placed",
                                "Placed the force field %s",
                                id.toString()),
                true);
        return 1;
    }

    private static int end(CommandSourceStack source) {
        int ended = ForceFields.endAll(source.getLevel());
        source.sendSuccess(
                () ->
                        Component.translatableWithFallback(
                                "commands.slop_bosses.field.ended", "Ended %s force fields", ended),
                true);
        return ended;
    }
}
