package io.github.virtuouz.slop.poi.locate;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import io.github.virtuouz.slop.poi.SlopPoi;
import java.time.Duration;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ResourceOrTagKeyArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.structure.Structure;

/** {@code /slop_poi locate <structure>}: {@code /locate structure} without stopping the server. */
public final class LocateCommand {
    private static final DynamicCommandExceptionType UNKNOWN =
            new DynamicCommandExceptionType(
                    id -> Component.translatableEscape("commands.locate.structure.invalid", id));

    private LocateCommand() {}

    public static void register() {
        Searches searches = Searches.create();
        CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> {
            var structure =
                    argument(
                                    "structure",
                                    ResourceOrTagKeyArgument.resourceOrTagKey(Registries.STRUCTURE))
                            .executes(context -> locate(context, searches));
            // The same first word as the other commands of this mod, which the game joins.
            dispatcher.register(
                    literal(SlopPoi.MOD_ID)
                            .requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                            .then(literal("locate").then(structure)));
        });
    }

    private static int locate(CommandContext<CommandSourceStack> context, Searches searches)
            throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        var wanted =
                ResourceOrTagKeyArgument.getResourceOrTagKey(
                        context, "structure", Registries.STRUCTURE, UNKNOWN);
        ServerLevel level = source.getLevel();
        Registry<Structure> registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        HolderSet<Structure> structures =
                wanted.unwrap()
                        .<java.util.Optional<? extends HolderSet<Structure>>>map(
                                key -> registry.getHolder(key).map(HolderSet::direct),
                                registry::getTag)
                        .orElseThrow(() -> UNKNOWN.create(wanted.asPrintable()));
        if (structures.stream().noneMatch(s -> Locate.isPlace(s.value()))) {
            source.sendFailure(
                    Component.literal(wanted.asPrintable() + " isn’t a Slop POI structure."));
            return 0;
        }
        BlockPos from = BlockPos.containing(source.getPosition());
        // Before the search, so that the answer can't come first.
        say(source, "Searching for " + wanted.asPrintable() + "...");
        ServerPlayer player = source.getPlayer();
        BooleanSupplier stillThere =
                player == null
                        ? () -> true
                        : () ->
                                source.getServer().getPlayerList().getPlayer(player.getUUID())
                                        != null;
        long began = System.nanoTime();
        boolean taken =
                searches.search(
                        source.getServer(),
                        // One search for each who asks: a new one replaces it.
                        player == null ? source.getTextName() : player.getUUID(),
                        stillThere,
                        () -> Locate.copy(level, structures, from),
                        Locate::search,
                        answer -> {
                            if (answer.found() == null) {
                                source.sendFailure(
                                        Component.literal(
                                                nothing(wanted.asPrintable(), answer.blocks())));
                                return;
                            }
                            net.minecraft.server.commands.LocateCommand.showLocateResult(
                                    source,
                                    wanted,
                                    from,
                                    answer.found(),
                                    "commands.locate.structure.success",
                                    false,
                                    Duration.ofNanos(System.nanoTime() - began));
                        },
                        () ->
                                source.sendFailure(
                                        Component.literal("Search failed. Check the server log.")));
        if (!taken) {
            source.sendFailure(
                    Component.literal("Too many searches are waiting. Try again later."));
            return 0;
        }
        return 1;
    }

    /** A search that never began to look was in a dimension where nothing places it. */
    private static String nothing(String wanted, int blocks) {
        return blocks == 0
                ? "Found no " + wanted + ": nothing places it in this dimension."
                : "Found no %s within %d rings, about %d blocks."
                        .formatted(wanted, Locate.RINGS, blocks);
    }

    private static void say(CommandSourceStack source, String text) {
        source.sendSuccess(() -> Component.literal(text), false);
    }
}
