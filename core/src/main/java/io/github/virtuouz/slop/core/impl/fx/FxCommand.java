package io.github.virtuouz.slop.core.impl.fx;

import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import io.github.virtuouz.slop.core.api.fx.Fx;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * {@code /slop effect}: plays an effect to try it out, on mobs or at a place, and changes or ends
 * what it began. The server doesn't know the files: a name nobody has shows nothing, and the log of
 * a player's game says so.
 */
public final class FxCommand {
    /** An effect at a place that is not ended is remembered this long. */
    private static final int REMEMBERED = 20 * 60 * 10;

    private static final List<Fx.Handle> BEGUN = new ArrayList<>();

    private FxCommand() {}

    public static LiteralArgumentBuilder<CommandSourceStack> create() {
        var id = Commands.argument("effect", ResourceLocationArgument.id());
        id.executes(context -> at(context, context.getSource().getPosition(), 1));
        id.then(
                Commands.literal("on")
                        .then(
                                Commands.argument("holder", EntityArgument.entities())
                                        .executes(context -> on(context, 1))
                                        .then(
                                                Commands.argument(
                                                                "strength",
                                                                FloatArgumentType.floatArg(0, 4))
                                                        .executes(context ->
                                                                on(
                                                                        context,
                                                                        FloatArgumentType.getFloat(
                                                                                context,
                                                                                "strength"))))));
        id.then(
                Commands.literal("at")
                        .then(
                                Commands.argument("place", Vec3Argument.vec3())
                                        .executes(context ->
                                                at(
                                                        context,
                                                        Vec3Argument.getVec3(context, "place"),
                                                        1))
                                        .then(
                                                Commands.argument(
                                                                "strength",
                                                                FloatArgumentType.floatArg(0, 4))
                                                        .executes(context ->
                                                                at(
                                                                        context,
                                                                        Vec3Argument.getVec3(
                                                                                context, "place"),
                                                                        FloatArgumentType.getFloat(
                                                                                context,
                                                                                "strength"))))));
        return Commands.literal("effect")
                .then(
                        Commands.literal("stress")
                                .executes(context -> stress(context, false))
                                .then(
                                        Commands.literal("stop")
                                                .executes(context -> stress(context, true))))
                .then(Commands.literal("play").then(id))
                .then(
                        Commands.literal("set")
                                .then(
                                        Commands.argument("value", StringArgumentType.word())
                                                .then(
                                                        Commands.argument(
                                                                        "number",
                                                                        FloatArgumentType
                                                                                .floatArg())
                                                                .executes(FxCommand::set))))
                .then(
                        Commands.literal("strength")
                                .then(
                                        Commands.argument(
                                                        "strength",
                                                        FloatArgumentType.floatArg(0, 4))
                                                .executes(context ->
                                                        each(
                                                                context,
                                                                handle ->
                                                                        handle.strength(
                                                                                FloatArgumentType
                                                                                        .getFloat(
                                                                                                context,
                                                                                                "strength"))))))
                .then(Commands.literal("end").executes(context -> each(context, Fx.Handle::end)))
                .then(Commands.literal("stop").executes(context -> each(context, Fx.Handle::stop)));
    }

    private static int stress(CommandContext<CommandSourceStack> context, boolean stop)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var player = context.getSource().getPlayerOrException();
        if (!ServerPlayNetworking.canSend(player, StressRequest.TYPE)) {
            context.getSource()
                    .sendFailure(
                            Component.literal(
                                    "Effects stress needs Slop Core 0.86.0 or later on the client."));
            return 0;
        }
        ServerPlayNetworking.send(player, new StressRequest(stop));
        return 1;
    }

    private static int on(CommandContext<CommandSourceStack> context, float strength)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ResourceLocation effect = ResourceLocationArgument.getId(context, "effect");
        int count = 0;
        for (Entity holder : EntityArgument.getEntities(context, "holder")) {
            BEGUN.add(Fx.attach(holder, effect).strength(strength));
            count++;
        }
        return said(context, count);
    }

    private static int at(CommandContext<CommandSourceStack> context, Vec3 place, float strength) {
        ResourceLocation effect = ResourceLocationArgument.getId(context, "effect");
        CommandSourceStack source = context.getSource();
        BlockPos floor = BlockPos.containing(place.add(0, -.01, 0));
        var chunk =
                source.getLevel()
                        .getChunkSource()
                        .getChunkNow(floor.getX() >> 4, floor.getZ() >> 4);
        BEGUN.add(
                Fx.play(
                        source.getLevel(),
                        effect,
                        place,
                        source.getRotation().y,
                        REMEMBERED,
                        strength,
                        chunk == null
                                ? net.minecraft.world.level.block.Blocks.AIR.defaultBlockState()
                                : chunk.getBlockState(floor)));
        return said(context, 1);
    }

    private static int set(CommandContext<CommandSourceStack> context) {
        String value = StringArgumentType.getString(context, "value");
        float number = FloatArgumentType.getFloat(context, "number");
        return each(context, handle -> handle.set(value, number));
    }

    private static int each(
            CommandContext<CommandSourceStack> context,
            java.util.function.Consumer<Fx.Handle> change) {
        BEGUN.removeIf(handle -> !handle.live());
        List<Fx.Handle> all = List.copyOf(BEGUN);
        all.forEach(change);
        BEGUN.removeIf(handle -> !handle.live());
        return said(context, all.size());
    }

    private static int said(CommandContext<CommandSourceStack> context, int count) {
        context.getSource()
                .sendSuccess(
                        () ->
                                Component.translatableWithFallback(
                                        "commands.slop_core.effect", "%s effects", count),
                        false);
        return count;
    }
}
