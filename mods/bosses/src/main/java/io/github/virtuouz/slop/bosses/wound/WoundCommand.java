package io.github.virtuouz.slop.bosses.wound;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * {@code /slop_bosses wound <name> [<place> [<yaw> [<skin> [<size> [<seconds>]]]]]}, for operators:
 * shows a Wound and its fist. It hurts nobody.
 */
final class WoundCommand {
    private WoundCommand() {}

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                literal("slop_bosses")
                        .requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(literal("wound").then(name())));
    }

    private static ArgumentBuilder<CommandSourceStack, ?> name() {
        var seconds =
                argument("seconds", DoubleArgumentType.doubleArg(0, 600))
                        .executes(context -> show(context, 5));
        var size =
                argument("size", DoubleArgumentType.doubleArg(0.1, 10))
                        .executes(context -> show(context, 4))
                        .then(seconds);
        var skin =
                argument("skin", StringArgumentType.word())
                        .suggests((context, builder) ->
                                SharedSuggestionProvider.suggest(Wounds.SKINS, builder))
                        .executes(context -> show(context, 3))
                        .then(size);
        var yaw =
                argument("yaw", FloatArgumentType.floatArg(-360, 360))
                        .executes(context -> show(context, 2))
                        .then(skin);
        var place =
                argument("place", Vec3Argument.vec3())
                        .executes(context -> show(context, 1))
                        .then(yaw);
        return argument("wound", ResourceLocationArgument.id())
                .suggests((context, builder) ->
                        SharedSuggestionProvider.suggestResource(Wounds.names(), builder))
                .executes(context -> show(context, 0))
                .then(place);
    }

    /**
     * @param given how many of the arguments after the name there are
     */
    private static int show(CommandContext<CommandSourceStack> context, int given) {
        CommandSourceStack source = context.getSource();
        ResourceLocation id = ResourceLocationArgument.getId(context, "wound");
        String skin = given >= 3 ? StringArgumentType.getString(context, "skin") : Wounds.PORCELAIN;
        WoundLook look = Wounds.look(id).orElse(null);
        if (look == null || !Wounds.SKINS.contains(skin)) {
            source.sendFailure(
                    Component.translatableWithFallback(
                            "commands.slop_bosses.wound.unknown",
                            "There is no %s",
                            look == null ? id.toString() : skin));
            return 0;
        }
        double size = given >= 4 ? DoubleArgumentType.getDouble(context, "size") : 1;
        double seconds = given >= 5 ? DoubleArgumentType.getDouble(context, "seconds") : 2;
        Wounds.open(
                source.getLevel(),
                null,
                look.sized(size),
                given >= 1 ? Vec3Argument.getVec3(context, "place") : source.getPosition(),
                new Wounds.Spot(
                        given >= 2
                                ? FloatArgumentType.getFloat(context, "yaw")
                                : source.getRotation().y,
                        skin,
                        false,
                        (int) Math.round(seconds * 20),
                        0,
                        source.getLevel().random.nextInt(10000)));
        source.sendSuccess(
                () ->
                        Component.translatableWithFallback(
                                "commands.slop_bosses.wound.done", "%s opens", id.toString()),
                false);
        return 1;
    }
}
