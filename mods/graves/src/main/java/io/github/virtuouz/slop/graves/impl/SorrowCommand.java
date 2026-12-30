package io.github.virtuouz.slop.graves.impl;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import java.util.Comparator;
import java.util.function.BiConsumer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;

/**
 * {@code /slop_graves sorrow}: calls the merchant and shows what it can do, for operators. {@code
 * buy} is for everybody, and does what the screen does.
 */
final class SorrowCommand {
    private static final double REACH = 32;
    private static final SimpleCommandExceptionType NONE =
            new SimpleCommandExceptionType(Component.literal("Sorrow is too far away"));
    private static final SimpleCommandExceptionType NO_ROOM =
            new SimpleCommandExceptionType(Component.literal("Sorrow can't come here"));

    private SorrowCommand() {}

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                literal("slop_graves")
                        // What a game without the mod clicks in the chat.
                        .then(
                                literal("buy")
                                        .then(
                                                argument("grave", UuidArgument.uuid())
                                                        .then(
                                                                argument(
                                                                                "price",
                                                                                IntegerArgumentType
                                                                                        .integer(0))
                                                                        .executes(at -> buy(at)))))
                        .then(
                                literal("sorrow")
                                        .requires(source -> source.hasPermission(2))
                                        .then(literal("come").executes(at -> come(at.getSource())))
                                        .then(
                                                literal("deal")
                                                        .executes(at ->
                                                                with(
                                                                        at.getSource(),
                                                                        Sorrow::begin)))
                                        .then(
                                                literal("done")
                                                        .executes(at ->
                                                                with(at.getSource(), Sorrow::end)))
                                        .then(
                                                literal("trade")
                                                        .executes(at -> {
                                                            near(at.getSource()).traded();
                                                            return 1;
                                                        }))
                                        .then(
                                                literal("leave")
                                                        .executes(at -> {
                                                            near(at.getSource()).leave();
                                                            return 1;
                                                        }))));
    }

    private static int buy(CommandContext<CommandSourceStack> at) throws CommandSyntaxException {
        Deals.buy(
                at.getSource().getPlayerOrException(),
                UuidArgument.getUuid(at, "grave"),
                IntegerArgumentType.getInteger(at, "price"));
        return 1;
    }

    private static int come(CommandSourceStack source) throws CommandSyntaxException {
        Sorrow sorrow =
                Sorrow.come(
                        source.getLevel(),
                        source.getPosition(),
                        source.getRotation().y,
                        Deals::use);
        if (sorrow == null) {
            throw NO_ROOM.create();
        }
        return 1;
    }

    private static int with(CommandSourceStack source, BiConsumer<Sorrow, ServerPlayer> action)
            throws CommandSyntaxException {
        action.accept(near(source), source.getPlayerOrException());
        return 1;
    }

    private static Sorrow near(CommandSourceStack source) throws CommandSyntaxException {
        AABB around = AABB.ofSize(source.getPosition(), 2 * REACH, 2 * REACH, 2 * REACH);
        return source.getLevel().getEntitiesOfClass(Sorrow.class, around).stream()
                .min(Comparator.comparing(one -> one.distanceToSqr(source.getPosition())))
                .orElseThrow(NONE::create);
    }
}
