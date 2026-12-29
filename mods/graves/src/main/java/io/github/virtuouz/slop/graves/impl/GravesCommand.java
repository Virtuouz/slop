package io.github.virtuouz.slop.graves.impl;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.virtuouz.slop.graves.SlopGraves;
import io.github.virtuouz.slop.graves.api.Grave;
import io.github.virtuouz.slop.graves.api.Graves;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * {@code /graves} is the menu of deaths in the chat, for players without the mod. Operators can
 * list the graves of any player, and hand one back to them.
 *
 * <p>A grave is named by its number in the whole list, the newest first, or by its ID.
 */
public final class GravesCommand {
    // Three lines a grave: the page and its title fit into the open chat.
    static final int PAGE = 5;

    private GravesCommand() {}

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) ->
                dispatcher.register(
                        Commands.literal("graves")
                                .executes(context -> own(context, 1))
                                .then(
                                        Commands.literal("page")
                                                .then(
                                                        Commands.argument(
                                                                        "page",
                                                                        IntegerArgumentType.integer(
                                                                                1))
                                                                .executes(context ->
                                                                        own(
                                                                                context,
                                                                                page(context)))))
                                .then(
                                        Commands.literal("compass")
                                                .then(
                                                        Commands.argument(
                                                                        "grave",
                                                                        StringArgumentType.word())
                                                                .executes(GravesCommand::compass)))
                                .then(
                                        Commands.literal("list")
                                                .requires(GravesCommand::operator)
                                                .then(
                                                        Commands.argument(
                                                                        "player",
                                                                        StringArgumentType.word())
                                                                .suggests((context, builder) ->
                                                                        SharedSuggestionProvider
                                                                                .suggest(
                                                                                        context.getSource()
                                                                                                .getOnlinePlayerNames(),
                                                                                        builder))
                                                                .executes(
                                                                        context -> list(context, 1))
                                                                .then(
                                                                        Commands.argument(
                                                                                        "page",
                                                                                        IntegerArgumentType
                                                                                                .integer(
                                                                                                        1))
                                                                                .executes(context ->
                                                                                        list(
                                                                                                context,
                                                                                                page(
                                                                                                        context))))))
                                .then(
                                        Commands.literal("give")
                                                .requires(GravesCommand::operator)
                                                .then(
                                                        Commands.argument(
                                                                        "player",
                                                                        EntityArgument.player())
                                                                .then(
                                                                        Commands.argument(
                                                                                        "grave",
                                                                                        StringArgumentType
                                                                                                .word())
                                                                                .executes(
                                                                                        GravesCommand
                                                                                                ::give))))));
    }

    private static boolean operator(CommandSourceStack source) {
        return source.hasPermission(Commands.LEVEL_GAMEMASTERS);
    }

    private static int page(CommandContext<CommandSourceStack> context) {
        return IntegerArgumentType.getInteger(context, "page");
    }

    private static int own(CommandContext<CommandSourceStack> context, int page)
            throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        List<Grave> graves = Graves.of(player.server, player.getUUID());
        if (graves.isEmpty()) {
            say(context, Words.text("commands.slop_graves.none", "You have left no graves."));
            return 0;
        }
        show(context, graves, page, null);
        return graves.size();
    }

    private static int list(CommandContext<CommandSourceStack> context, int page) {
        String name = StringArgumentType.getString(context, "player");
        List<Grave> graves =
                owner(context.getSource().getServer(), name)
                        .map(id -> Graves.of(context.getSource().getServer(), id))
                        .orElse(List.of());
        if (graves.isEmpty()) {
            say(context, Words.text("commands.slop_graves.none_of", "%s has no graves.", name));
        } else {
            show(context, graves, page, name);
        }
        return graves.size();
    }

    /** Somebody who plays, else whoever left a grave under this name, as they may be away. */
    private static Optional<UUID> owner(MinecraftServer server, String name) {
        ServerPlayer online = server.getPlayerList().getPlayerByName(name);
        if (online != null) {
            return Optional.of(online.getUUID());
        }
        return GraveStore.of(server).all().stream()
                .filter(grave -> grave.ownerName().equalsIgnoreCase(name))
                .max(Comparator.comparingLong(GraveRecord::diedAt))
                .map(GraveRecord::owner);
    }

    /**
     * @param of the name of the player an operator looks at, or null for one's own
     */
    private static void show(
            CommandContext<CommandSourceStack> context, List<Grave> graves, int page, String of) {
        int pages = (graves.size() + PAGE - 1) / PAGE;
        int shown = Math.min(page, pages);
        say(
                context,
                (of == null
                                ? Words.text(
                                        "commands.slop_graves.title",
                                        "Your graves, the newest first (%s of %s):",
                                        shown,
                                        pages)
                                : Words.text(
                                        "commands.slop_graves.title_of",
                                        "Graves of %s, the newest first (%s of %s):",
                                        of,
                                        shown,
                                        pages))
                        .withStyle(ChatFormatting.WHITE));
        for (int i = (shown - 1) * PAGE; i < Math.min(graves.size(), shown * PAGE); i++) {
            say(context, line(context.getSource(), graves.get(i), i + 1, of));
        }
        if (shown < pages) {
            String next =
                    of == null
                            ? "/graves page " + (shown + 1)
                            : "/graves list " + of + " " + (shown + 1);
            say(context, button("commands.slop_graves.older", "Older graves", next, false));
        }
    }

    private static Component line(CommandSourceStack source, Grave grave, int number, String of) {
        BlockPos at = BlockPos.containing(grave.position());
        MutableComponent line =
                Component.literal(number + ". ")
                        .append(grave.cause().copy())
                        .append("\n   ")
                        .append(
                                Words.text(
                                                "commands.slop_graves.place",
                                                "In %s at %s %s %s",
                                                CompassItem.dimension(grave.level()),
                                                at.getX(),
                                                at.getY(),
                                                at.getZ())
                                        .withStyle(ChatFormatting.GRAY));
        ServerPlayer asker = source.getPlayer();
        if (of == null
                && grave.state() != Grave.State.SAVED
                && asker != null
                && asker.level().dimension() == grave.level()) {
            Vec3 pos = grave.position();
            line.append(
                    Words.text(
                                    "commands.slop_graves.away",
                                    ", %s blocks away",
                                    Math.round(Math.sqrt(asker.distanceToSqr(pos))))
                            .withStyle(ChatFormatting.GRAY));
        }
        line.append("\n   ");
        switch (grave.state()) {
            case STANDING ->
                    line.append(
                            Words.text(
                                            "commands.slop_graves.left",
                                            "%s left",
                                            time(grave.secondsLeft()))
                                    .withStyle(ChatFormatting.AQUA));
            case DUE ->
                    line.append(
                            Words.text(
                                            "commands.slop_graves.due",
                                            "Time’s up. The grave will drop its contents when someone approaches.")
                                    .withStyle(ChatFormatting.RED));
            case SAVED ->
                    line.append(
                            Words.text(
                                            "commands.slop_graves.saved",
                                            "Saved. The merchant keeps it until it is bought back.")
                                    .withStyle(ChatFormatting.GOLD));
        }
        if (of != null) {
            line.append(" ")
                    .append(
                            button(
                                    "commands.slop_graves.give",
                                    "Give back",
                                    "/graves give " + of + " " + grave.id(),
                                    // An operator reads it once more before it is done.
                                    true));
        } else if (grave.state() != Grave.State.SAVED) {
            line.append(" ")
                    .append(
                            button(
                                    "commands.slop_graves.compass",
                                    "Compass",
                                    "/graves compass " + grave.id(),
                                    false));
        }
        return line;
    }

    private static MutableComponent button(
            String key, String english, String command, boolean suggest) {
        ClickEvent click =
                new ClickEvent(
                        suggest ? ClickEvent.Action.SUGGEST_COMMAND : ClickEvent.Action.RUN_COMMAND,
                        command);
        return ComponentUtils.wrapInSquareBrackets(Words.text(key, english))
                .withStyle(style -> style.withColor(ChatFormatting.GREEN).withClickEvent(click));
    }

    static String time(int seconds) {
        int minutes = seconds / 60;
        return minutes + (seconds % 60 < 10 ? ":0" : ":") + seconds % 60;
    }

    private static int compass(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        if (Menu.compassTooSoon(player)) {
            return 0;
        }
        Optional<UUID> grave =
                find(context, player.getUUID(), StringArgumentType.getString(context, "grave"));
        MenuMessages.Note note =
                grave.map(id -> Menu.compass(player, id)).orElse(MenuMessages.Note.REFUSED);
        switch (note) {
            case GIVEN ->
                    say(
                            context,
                            Words.text(
                                    "commands.slop_graves.compass_given",
                                    "You have a new compass. The old one no longer works."));
            case WAITS ->
                    say(
                            context,
                            Words.text(
                                    "commands.slop_graves.compass_waits",
                                    "The new compass waits until you have room for it."));
            default -> {
                context.getSource()
                        .sendFailure(
                                Words.text(
                                        "commands.slop_graves.no_compass",
                                        "You don’t have a matching grave for this compass."));
                return 0;
            }
        }
        return 1;
    }

    private static int give(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, "player");
        String named = StringArgumentType.getString(context, "grave");
        Optional<UUID> grave = find(context, player.getUUID(), named);
        Graves.Given given =
                grave.map(id -> Graves.give(player, id)).orElse(Graves.Given.NOT_POSSIBLE);
        String name = player.getScoreboardName();
        Component said =
                switch (given) {
                    case ALL ->
                            Words.text(
                                    "commands.slop_graves.gave_all",
                                    "Returned everything in the grave to %s.",
                                    name);
                    case PART ->
                            Words.text(
                                    "commands.slop_graves.gave_part",
                                    "Gave %s what fit. The rest stays in the grave.",
                                    name);
                    case NOTHING ->
                            Words.text(
                                    "commands.slop_graves.gave_nothing",
                                    "Nothing fits into the inventory of %s.",
                                    name);
                    case NOT_POSSIBLE ->
                            Words.text(
                                    "commands.slop_graves.gave_not",
                                    "No matching grave can be returned to %s right now.",
                                    name);
                };
        if (given == Graves.Given.ALL || given == Graves.Given.PART) {
            SlopGraves.LOGGER.info(
                    "{} gave {} the grave {} back.",
                    context.getSource().getTextName(),
                    name,
                    grave.get());
            context.getSource().sendSuccess(() -> said, true);
            return 1;
        }
        context.getSource().sendFailure(said);
        return 0;
    }

    /** A grave of this player, by number or ID. Another's ID finds nothing. */
    private static Optional<UUID> find(
            CommandContext<CommandSourceStack> context, UUID owner, String named) {
        List<Grave> graves = Graves.of(context.getSource().getServer(), owner);
        if (named.matches("[0-9]{1,6}")) {
            int at = Integer.parseInt(named) - 1;
            return at >= 0 && at < graves.size()
                    ? Optional.of(graves.get(at).id())
                    : Optional.empty();
        }
        return graves.stream().map(Grave::id).filter(id -> id.toString().equals(named)).findFirst();
    }

    private static void say(CommandContext<CommandSourceStack> context, Component text) {
        context.getSource().sendSuccess(() -> text, false);
    }
}
