package io.github.virtuouz.slop.poi.review;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import io.github.virtuouz.slop.poi.SlopPoi;
import io.github.virtuouz.slop.poi.planner.Recipe;
import io.github.virtuouz.slop.poi.planner.Review;
import io.github.virtuouz.slop.poi.planner.data.Weighted;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import io.github.virtuouz.slop.poi.site.Refusals;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import java.util.function.IntSupplier;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/** {@code /slop_poi}, the review tools for operators. */
public final class PoiCommands {
    /** A grid's sides, in places. */
    static final int SIDE = 5;

    /** Free blocks between two places of a grid, and before the first one. */
    private static final int GAP = 8;

    private static final int MOST_LISTED = 20;

    /** Plans per place that {@code check} tries, unless told otherwise, and at most. */
    private static final int CHECKED = 200;

    private static final int MOST_CHECKED = 5000;

    /** Draws the seeds nobody typed. Tests put their own here, to know what they get. */
    static IntSupplier drawnSeeds = () -> ThreadLocalRandom.current().nextInt(1_000_000);

    private PoiCommands() {}

    public static void register() {
        Jobs.register();
        Answers.register();
        CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) ->
                dispatcher.register(
                        literal(SlopPoi.MOD_ID)
                                .requires(source -> source.hasPermission(2))
                                .then(literal("place").then(place()))
                                .then(literal("grid").then(grid()))
                                .then(
                                        literal("explain")
                                                .executes(c -> Answers.here(c.getSource()))
                                                .then(explain()))
                                .then(
                                        literal("check")
                                                .executes(c -> check(c, CHECKED))
                                                .then(
                                                        argument(
                                                                        "plans",
                                                                        IntegerArgumentType.integer(
                                                                                1, MOST_CHECKED))
                                                                .executes(c ->
                                                                        check(
                                                                                c,
                                                                                IntegerArgumentType
                                                                                        .getInteger(
                                                                                                c,
                                                                                                "plans")))))
                                .then(literal("sites").executes(PoiCommands::sites))
                                .then(literal("confirm").executes(PoiCommands::confirm))
                                .then(literal("cancel").executes(PoiCommands::cancel))));
    }

    private static int sites(CommandContext<CommandSourceStack> context) {
        List<String> lines = Refusals.lines();
        if (lines.isEmpty()) {
            context.getSource()
                    .sendSuccess(() -> Component.literal("No land was looked at yet."), false);
        }
        lines.forEach(
                line -> context.getSource().sendSuccess(() -> Component.literal(line), false));
        return lines.size();
    }

    private static ArgumentBuilder<CommandSourceStack, ?> place() {
        return poi().executes(c -> place(c, randomSeed(c.getSource()), false))
                .then(
                        argument("seed", LongArgumentType.longArg())
                                .executes(c -> place(c, seed(c), false))
                                .then(
                                        style().executes(c -> place(c, seed(c), true))
                                                .then(
                                                        history()
                                                                .executes(c ->
                                                                        place(c, seed(c), true)))));
    }

    private static ArgumentBuilder<CommandSourceStack, ?> explain() {
        return poi().then(
                        argument("seed", LongArgumentType.longArg())
                                .executes(c -> explain(c, false))
                                .then(
                                        style().executes(c -> explain(c, true))
                                                .then(history().executes(c -> explain(c, true)))));
    }

    private static int explain(CommandContext<CommandSourceStack> context, boolean chosen) {
        CommandSourceStack source = context.getSource();
        Recipe recipe = recipe(context);
        if (recipe != null && chosen) {
            recipe = narrowed(context, recipe);
        }
        if (recipe == null || !fits(context, recipe, mostHeight(source))) {
            return 0;
        }
        return Answers.seed(source, recipe, seed(context), mostHeight(source));
    }

    private static int check(CommandContext<CommandSourceStack> context, int plans) {
        return Answers.check(context.getSource(), plans);
    }

    private static ArgumentBuilder<CommandSourceStack, ?> grid() {
        return poi().executes(PoiCommands::grid)
                .then(
                        style().executes(PoiCommands::grid)
                                .then(history().executes(PoiCommands::grid)));
    }

    static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, ?> poi() {
        return argument("poi", ResourceLocationArgument.id())
                .suggests((c, builder) ->
                        SharedSuggestionProvider.suggest(
                                SlopPoi.catalog().recipes().keySet(), builder));
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, ?>
            style() {
        return argument("style", ResourceLocationArgument.id())
                .suggests(choices(recipe -> recipe.poi().styles()));
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, ?>
            history() {
        return argument("history", ResourceLocationArgument.id())
                .suggests(choices(recipe -> recipe.poi().histories()));
    }

    /** Those of the place that is already typed. */
    private static SuggestionProvider<CommandSourceStack> choices(
            Function<Recipe, List<Weighted>> list) {
        return (context, builder) -> {
            Optional<Recipe> recipe =
                    SlopPoi.catalog()
                            .recipe(ResourceLocationArgument.getId(context, "poi").toString());
            return SharedSuggestionProvider.suggest(
                    recipe.map(found -> list.apply(found).stream().map(Weighted::id).toList())
                            .orElse(List.of()),
                    builder);
        };
    }

    private static long seed(CommandContext<CommandSourceStack> context) {
        return LongArgumentType.getLong(context, "seed");
    }

    /** Short enough to be read and typed again, and with the way in facing the sender. */
    private static long randomSeed(CommandSourceStack source) {
        return Review.facing(drawnSeeds.getAsInt(), towards(ahead(source)));
    }

    /** The place named in the command, or null after saying what there is instead. */
    @Nullable
    static Recipe recipe(CommandContext<CommandSourceStack> context) {
        String id = ResourceLocationArgument.getId(context, "poi").toString();
        Optional<Recipe> recipe = SlopPoi.catalog().recipe(id);
        if (recipe.isEmpty()) {
            fail(
                    context,
                    SlopPoi.catalog().recipes().isEmpty()
                            ? "There is no place "
                                    + id
                                    + ": no data pack has any that can be built."
                            : "There is no place "
                                    + id
                                    + ". There are: "
                                    + listed(SlopPoi.catalog().recipes().keySet()));
        }
        return recipe.orElse(null);
    }

    /**
     * The recipe narrowed to the style and history the command names, if it names them; null after
     * saying what is wrong with them.
     */
    @Nullable
    private static Recipe narrowed(CommandContext<CommandSourceStack> context, Recipe recipe) {
        String[] chosen = new String[2];
        String[] names = {"style", "history"};
        List<List<Weighted>> choices = List.of(recipe.poi().styles(), recipe.poi().histories());
        for (int i = 0; i < names.length; i++) {
            String name = names[i];
            if (context.getNodes().stream().noneMatch(n -> n.getNode().getName().equals(name))) {
                continue;
            }
            String id = ResourceLocationArgument.getId(context, name).toString();
            List<String> there = choices.get(i).stream().map(Weighted::id).toList();
            if (!there.contains(id)) {
                fail(
                        context,
                        id
                                + " is no "
                                + name
                                + " of "
                                + recipe.id()
                                + ". It has: "
                                + listed(there));
                return null;
            }
            chosen[i] = id;
        }
        return Review.only(recipe, chosen[0], chosen[1]);
    }

    private static String listed(Collection<String> ids) {
        return ids.size() <= MOST_LISTED
                ? String.join(", ", ids)
                : String.join(", ", ids.stream().limit(MOST_LISTED).toList()) + " and more";
    }

    static int fail(CommandContext<CommandSourceStack> context, String why) {
        context.getSource().sendFailure(Component.literal(why));
        return 0;
    }

    /** The side the sender looks to. */
    static Direction ahead(CommandSourceStack source) {
        return Direction.fromYRot(source.getRotation().y);
    }

    /** The side a place's way in faces, which is back to the sender. */
    static Facing towards(Direction ahead) {
        return Facing.valueOf(ahead.getOpposite().getName().toUpperCase(java.util.Locale.ROOT));
    }

    /**
     * The corner with the lowest x and z of a site that starts {@code away} blocks ahead and whose
     * middle is {@code aside} blocks to the right, with its floor under the sender's feet.
     */
    private static BlockPos corner(
            CommandSourceStack source, int away, int aside, int width, int length) {
        Direction ahead = ahead(source);
        Direction right = ahead.getClockWise();
        boolean alongX = ahead.getAxis() == Direction.Axis.X;
        int deep = alongX ? width : length;
        BlockPos middle =
                BlockPos.containing(source.getPosition())
                        .below()
                        .relative(ahead, away + deep / 2)
                        .relative(right, aside);
        return middle.offset(-width / 2, 0, -length / 2);
    }

    /** Whether there is height enough for the place above the sender's feet. */
    private static boolean fits(
            CommandContext<CommandSourceStack> context, Recipe recipe, int mostHeight) {
        if (mostHeight >= recipe.poi().size().height().min()) {
            return true;
        }
        fail(context, recipe.id() + " needs more height than there is above you.");
        return false;
    }

    private static int mostHeight(CommandSourceStack source) {
        return source.getLevel().getMaxBuildHeight()
                - BlockPos.containing(source.getPosition()).getY();
    }

    private static boolean busy(CommandContext<CommandSourceStack> context) {
        BuildJob job = Jobs.current();
        // A question that the same sender no longer wants answered doesn't block them.
        if (job == null
                || job.state() == BuildJob.State.ASKING && job.ownedBy(context.getSource())) {
            return false;
        }
        fail(context, "Places are still being built. /slop_poi cancel stops that.");
        return true;
    }

    private static int place(
            CommandContext<CommandSourceStack> context, long seed, boolean chosen) {
        CommandSourceStack source = context.getSource();
        Recipe recipe = recipe(context);
        if (recipe != null && chosen) {
            recipe = narrowed(context, recipe);
        }
        if (recipe == null || busy(context) || !fits(context, recipe, mostHeight(source))) {
            return 0;
        }
        var site = Review.site(recipe, seed, mostHeight(source));
        BuildJob.Spot spot =
                new BuildJob.Spot(
                        recipe,
                        seed,
                        corner(source, GAP, 0, site.width(), site.length()),
                        mostHeight(source));
        Jobs.start(new BuildJob(source, List.of(spot)));
        String id = recipe.id();
        source.sendSuccess(
                () -> Component.literal("Placing " + id + " with seed " + seed + " ahead of you."),
                true);
        return 1;
    }

    private static int grid(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        Recipe recipe = recipe(context);
        if (recipe != null) {
            recipe = narrowed(context, recipe);
        }
        if (recipe == null || busy(context) || !fits(context, recipe, mostHeight(source))) {
            return 0;
        }
        Direction ahead = ahead(source);
        boolean alongX = ahead.getAxis() == Direction.Axis.X;
        // Room for the widest and longest the place can be, so that none touch.
        int width = Math.min(recipe.poi().size().width().max(), Review.widest(recipe));
        int length = Math.min(recipe.poi().size().length().max(), Review.widest(recipe));
        if (recipe.assembly().isPresent()) {
            // Whole places of parts are turned to their front.
            width = Math.max(width, length);
            length = width;
        }
        int deep = (alongX ? width : length) + GAP;
        int across = (alongX ? length : width) + GAP;
        long first = randomSeed(source);
        List<BuildJob.Spot> spots = new ArrayList<>();
        for (int row = 0; row < SIDE; row++) {
            for (int column = 0; column < SIDE; column++) {
                // In steps of the four sides, so that every way in faces the sender.
                long seed = first + (long) spots.size() * Facing.values().length;
                var site = Review.site(recipe, seed, mostHeight(source));
                BlockPos cell =
                        corner(
                                source,
                                GAP + row * deep,
                                (column - SIDE / 2) * across,
                                width,
                                length);
                spots.add(
                        new BuildJob.Spot(
                                recipe,
                                seed,
                                cell.offset(
                                        (width - site.width()) / 2,
                                        0,
                                        (length - site.length()) / 2),
                                mostHeight(source)));
            }
        }
        Jobs.start(new BuildJob(source, spots));
        String id = recipe.id();
        source.sendSuccess(
                () ->
                        Component.literal(
                                "Planning "
                                        + spots.size()
                                        + " places of "
                                        + id
                                        + " ahead of you; they are built one after another."),
                true);
        return spots.size();
    }

    private static int confirm(CommandContext<CommandSourceStack> context) {
        BuildJob job = Jobs.current();
        if (job == null
                || job.state() != BuildJob.State.ASKING
                || !job.ownedBy(context.getSource())) {
            return fail(context, "There is nothing of yours to confirm.");
        }
        job.confirm();
        context.getSource().sendSuccess(() -> Component.literal("Building."), true);
        return 1;
    }

    private static int cancel(CommandContext<CommandSourceStack> context) {
        if (Jobs.current() == null) {
            return fail(context, "Nothing is being built.");
        }
        Jobs.stop();
        context.getSource()
                .sendSuccess(
                        () ->
                                Component.literal(
                                        "Construction stopped. Existing blocks remain in place."),
                        true);
        return 1;
    }
}
