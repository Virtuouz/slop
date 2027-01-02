package io.github.virtuouz.slop.poi.review;

import io.github.virtuouz.slop.poi.SlopPoi;
import io.github.virtuouz.slop.poi.planner.Planner;
import io.github.virtuouz.slop.poi.planner.Recipe;
import io.github.virtuouz.slop.poi.planner.Review;
import io.github.virtuouz.slop.poi.planner.Site;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.site.Relief;
import io.github.virtuouz.slop.poi.site.SiteFinder;
import io.github.virtuouz.slop.poi.world.Building;
import io.github.virtuouz.slop.poi.world.PoiWorld;
import io.github.virtuouz.slop.poi.world.SavedPlace;
import io.github.virtuouz.slop.poi.world.outside.OutsideBuilder;
import io.github.virtuouz.slop.poi.world.outside.Setting;
import io.github.virtuouz.slop.poi.world.outside.Surveyor;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.stream.Stream;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.Nullable;

/**
 * Places being put into the running world, a little in every tick. They are planned on a worker
 * thread, then every chunk is loaded without waiting for it and looked at for built-up ground, and
 * only then is anything changed: one chunk of one place per tick, cleared above the floor and
 * built.
 *
 * <p>Nothing of a job is saved. Stopped halfway it leaves the chunks it has built.
 */
final class BuildJob {
    private static final TicketType<ChunkPos> TICKET =
            TicketType.create("slop_poi_review", Comparator.comparingLong(ChunkPos::toLong));

    /** Chunks looked at per tick; building does one. */
    private static final int LOOKS = 4;

    /** How long a question about built-up ground waits for its answer. */
    private static final int ASKING = 20 * 60;

    /** Cleared around a site and above it, for what a builder adds outside the plan's boxes. */
    private static final int MARGIN = 2;

    private static final int ABOVE = 8;

    /**
     * One place to build.
     *
     * @param origin the floor block at the site's corner with the lowest x and z
     */
    record Spot(Recipe recipe, long seed, BlockPos origin, int mostHeight) {
        Site site() {
            return Review.site(recipe, seed, mostHeight);
        }
    }

    /** A planned spot: what to clear, what to build, or why there is no plan. */
    private record Planned(
            Spot spot, @Nullable SavedPlace place, @Nullable BoundingBox area, String reason) {}

    private record Step(Planned planned, ChunkPos chunk) {}

    enum State {
        PLANNING,
        LOOKING,
        ASKING,
        BUILDING,
        DONE
    }

    private final CommandSourceStack source;
    private final ServerLevel level;
    @Nullable private final UUID player;
    private final CompletableFuture<List<Planned>> planning;
    private final List<Planned> planned = new ArrayList<>();
    private final List<Step> steps = new ArrayList<>();
    private State state = State.PLANNING;
    private int next;
    private Building building;
    private int waited;
    private int builtUp;
    @Nullable private BlockPos firstBuiltUp;
    @Nullable private ChunkPos held;

    BuildJob(CommandSourceStack source, List<Spot> spots) {
        this.source = source;
        this.level = source.getLevel();
        this.player = source.getPlayer() == null ? null : source.getPlayer().getUUID();
        Planner planner = PoiWorld.planner();
        int top = level.getMaxBuildHeight();
        var chunks = level.getChunkSource();
        // As world generation measures it: what the generator foretells, not what was since built.
        Function<BlockPos, Surveyor.Land> land =
                origin -> Surveyor.of(chunks.getGenerator(), level, chunks.randomState(), origin);
        BiFunction<Spot, Site, Optional<Relief>> relief =
                (spot, site) ->
                        spot.recipe()
                                .assembly()
                                .map(parts ->
                                        SiteFinder.around(
                                                new SiteFinder.Request(
                                                        chunks.getGenerator(),
                                                        level,
                                                        chunks.randomState(),
                                                        new ChunkPos(
                                                                spot.origin()
                                                                        .offset(
                                                                                site.width() / 2,
                                                                                0,
                                                                                site.length() / 2)),
                                                        level.getSeed(),
                                                        level.registryAccess(),
                                                        null),
                                                spot.recipe(),
                                                site,
                                                spot.origin()));
        String dimension = level.dimension().location().toString();
        var biomes = chunks.getGenerator().getBiomeSource();
        var random = chunks.randomState();
        Function<Spot, Site> sites =
                spot -> {
                    Site flat = spot.site();
                    BlockPos middle = spot.origin().offset(flat.width() / 2, 1, flat.length() / 2);
                    return new Site(
                            flat.kind(),
                            flat.width(),
                            flat.length(),
                            flat.height(),
                            flat.entrance(),
                            flat.ground(),
                            dimension,
                            SiteFinder.climate(biomes, random, middle));
                };
        this.planning =
                CompletableFuture.supplyAsync(
                        () ->
                                spots.stream()
                                        .map(spot ->
                                                plan(
                                                        planner,
                                                        spot,
                                                        sites.apply(spot),
                                                        top,
                                                        land,
                                                        relief))
                                        .toList(),
                        net.minecraft.Util.backgroundExecutor());
    }

    private static Planned plan(
            Planner planner,
            Spot spot,
            Site site,
            int top,
            Function<BlockPos, Surveyor.Land> land,
            BiFunction<Spot, Site, Optional<Relief>> relief) {
        Planner.Result result;
        try {
            result = planner.plan(spot.recipe(), site, spot.seed());
        } catch (RuntimeException e) {
            SlopPoi.LOGGER.error("Could not plan {} seed {}", spot.recipe().id(), spot.seed(), e);
            return new Planned(spot, null, null, e.toString());
        }
        if (result.plan().isEmpty()) {
            return new Planned(spot, null, null, result.reason());
        }
        Plan plan = result.plan().get();
        SavedPlace place =
                new SavedPlace(
                        spot.origin(),
                        plan,
                        spot.recipe().styles().get(plan.theme().style()),
                        spot.recipe().histories().get(plan.theme().history()),
                        Optional.of(
                                Surveyor.survey(
                                        land.apply(spot.origin()),
                                        spot.recipe(),
                                        site,
                                        plan,
                                        relief.apply(spot, site),
                                        (x, z) -> true)));
        BlockPos origin = spot.origin();
        BoundingBox area =
                BoundingBox.fromCorners(
                        origin.offset(-MARGIN, 0, -MARGIN),
                        origin.offset(
                                site.width() - 1 + MARGIN,
                                site.height() + ABOVE,
                                site.length() - 1 + MARGIN));
        BoundingBox outline = Outline.of(place);
        BoundingBox inWorld =
                new BoundingBox(
                        Math.min(area.minX(), outline.minX()),
                        Math.min(area.minY(), outline.minY()),
                        Math.min(area.minZ(), outline.minZ()),
                        Math.max(area.maxX(), outline.maxX()),
                        Math.min(Math.max(area.maxY(), outline.maxY()), top - 1),
                        Math.max(area.maxZ(), outline.maxZ()));
        return new Planned(spot, place, inWorld, "");
    }

    State state() {
        return state;
    }

    /**
     * Whether the next tick can't get anywhere: the planning isn't done, or the chunk asked for
     * isn't there. Both take real time on other threads, however many ticks go by.
     */
    boolean waiting() {
        return switch (state) {
            case PLANNING -> !planning.isDone();
            case LOOKING, BUILDING -> held != null && !around(held);
            case ASKING, DONE -> false;
        };
    }

    /** For a message about a job that doesn't move. */
    @Override
    public String toString() {
        return state + ", step " + next + " of " + steps.size() + ", chunk " + held;
    }

    boolean ownedBy(CommandSourceStack other) {
        UUID uuid = other.getPlayer() == null ? null : other.getPlayer().getUUID();
        return java.util.Objects.equals(player, uuid);
    }

    /** Goes on despite what stands there. */
    void confirm() {
        next = 0;
        state = State.BUILDING;
    }

    /** Stops where it is. */
    void cancel() {
        release();
        planning.cancel(false);
        state = State.DONE;
    }

    void tick() {
        if (player != null && level.getServer().getPlayerList().getPlayer(player) == null) {
            SlopPoi.LOGGER.info("Stopped placing: the player who asked for it left");
            cancel();
            return;
        }
        switch (state) {
            case PLANNING -> planned();
            case LOOKING -> look();
            case ASKING -> {
                if (++waited > ASKING) {
                    say("Nothing was built: /slop_poi confirm came too late.");
                    cancel();
                }
            }
            case BUILDING -> build();
            case DONE -> {}
        }
    }

    private void planned() {
        if (!planning.isDone()) {
            return;
        }
        planned.addAll(planning.join());
        for (Planned one : planned) {
            if (one.place() == null) {
                continue;
            }
            // The path and a way down may lead out of what is cleared.
            Set<ChunkPos> reached = new LinkedHashSet<>();
            Stream.concat(Stream.of(one.area()), OutsideBuilder.reach(one.place()).stream())
                    .forEach(box ->
                            ChunkPos.rangeClosed(
                                            new ChunkPos(box.minX() >> 4, box.minZ() >> 4),
                                            new ChunkPos(box.maxX() >> 4, box.maxZ() >> 4))
                                    .forEach(reached::add));
            reached.forEach(chunk -> steps.add(new Step(one, chunk)));
        }
        boolean unloaded =
                steps.stream()
                        .anyMatch(step ->
                                level.getChunkSource().getChunkNow(step.chunk().x, step.chunk().z)
                                        == null);
        if (unloaded) {
            say("The ground there isn't loaded yet. It is loaded first, which can take a while.");
        }
        state = State.LOOKING;
    }

    private void look() {
        for (int i = 0; i < LOOKS && next < steps.size(); i++) {
            Step step = steps.get(next);
            if (!loaded(step.chunk())) {
                return;
            }
            Planned one = step.planned();
            Stream.concat(Stream.of(one.area()), OutsideBuilder.reach(one.place()).stream())
                    .forEach(box ->
                            forColumns(
                                    box,
                                    step.chunk(),
                                    pos -> {
                                        if (BuiltUp.is(level.getBlockState(pos))) {
                                            builtUp++;
                                            if (firstBuiltUp == null) {
                                                firstBuiltUp = pos.immutable();
                                            }
                                        }
                                    }));
            release();
            next++;
        }
        if (next < steps.size()) {
            return;
        }
        if (builtUp > 0) {
            state = State.ASKING;
            say(
                    builtUp
                            + " blocks here look built, such as "
                            + level.getBlockState(firstBuiltUp).getBlock().getName().getString()
                            + " at "
                            + firstBuiltUp.toShortString()
                            + ". Nothing has been changed. /slop_poi confirm builds over them,"
                            + " /slop_poi cancel doesn't.");
        } else {
            confirm();
        }
    }

    private void build() {
        if (next < steps.size()) {
            Step step = steps.get(next);
            if (!loaded(step.chunk())) {
                return;
            }
            Planned one = step.planned();
            BoundingBox area = one.area();
            int floor = one.place().origin().getY();
            // The land over a place with a stair down stays as well.
            boolean shaped =
                    one.place().plan().grounds().isPresent()
                            || one.place().setting().flatMap(Setting::up).isPresent();
            BlockState air = Blocks.AIR.defaultBlockState();
            // Above the floor only: the ground stays, and the builder draws its own floors.
            forColumns(
                    area,
                    step.chunk(),
                    pos -> {
                        // Around a place of parts the land is shaped instead, without a clean edge.
                        if (!shaped && pos.getY() > floor && !level.getBlockState(pos).isAir()) {
                            level.setBlock(pos, air, 2 | 16);
                        }
                    });
            try {
                if (next == 0 || steps.get(next - 1).planned() != one) {
                    building = null;
                }
                if (building == null) {
                    building = new Building(one.place());
                }
                building.chunk(
                        level,
                        new BoundingBox(
                                step.chunk().getMinBlockX(),
                                level.getMinBuildHeight(),
                                step.chunk().getMinBlockZ(),
                                step.chunk().getMaxBlockX(),
                                level.getMaxBuildHeight() - 1,
                                step.chunk().getMaxBlockZ()));
            } catch (RuntimeException e) {
                SlopPoi.LOGGER.error(
                        "Could not build {} seed {}",
                        one.spot().recipe().id(),
                        one.spot().seed(),
                        e);
            }
            // Remembered as soon as any of it stands.
            if (next == 0 || steps.get(next - 1).planned() != one) {
                Placed.of(level).add(one.place());
            }
            release();
            next++;
        }
        if (next >= steps.size()) {
            state = State.DONE;
            report();
        }
    }

    private void report() {
        List<Planned> failed = planned.stream().filter(one -> one.place() == null).toList();
        if (planned.size() == 1) {
            Planned one = planned.get(0);
            Spot spot = one.spot();
            if (one.place() == null) {
                say(
                        "No plan for "
                                + spot.recipe().id()
                                + " with seed "
                                + spot.seed()
                                + ": "
                                + one.reason()
                                + ". /slop_poi explain "
                                + spot.recipe().id()
                                + " "
                                + spot.seed()
                                + " says more.");
            } else {
                Plan plan = one.place().plan();
                say(
                        "Placed "
                                + plan.poi()
                                + " with seed "
                                + spot.seed()
                                + " ("
                                + plan.theme().style()
                                + ", "
                                + plan.theme().history()
                                + ") at "
                                + spot.origin().toShortString()
                                + ".");
            }
            return;
        }
        say(
                "Built "
                        + (planned.size() - failed.size())
                        + " of "
                        + planned.size()
                        + " places, seeds "
                        + planned.get(0).spot().seed()
                        + " to "
                        + planned.get(planned.size() - 1).spot().seed()
                        + " in steps of "
                        + (planned.get(1).spot().seed() - planned.get(0).spot().seed())
                        + ", row by row from the near left.");
        failed.stream()
                .limit(5)
                .forEach(one -> say("No plan for seed " + one.spot().seed() + ": " + one.reason()));
    }

    void say(String text) {
        source.sendSuccess(() -> Component.literal(text), false);
    }

    /** Whether the chunk and those around it are there. Asks for them if not. */
    private boolean loaded(ChunkPos chunk) {
        if (held == null) {
            held = chunk;
            level.getChunkSource().addRegionTicket(TICKET, chunk, 1, chunk);
        }
        return around(chunk);
    }

    private boolean around(ChunkPos chunk) {
        for (int x = chunk.x - 1; x <= chunk.x + 1; x++) {
            for (int z = chunk.z - 1; z <= chunk.z + 1; z++) {
                if (level.getChunkSource().getChunkNow(x, z) == null) {
                    return false;
                }
            }
        }
        return true;
    }

    private void release() {
        if (held != null) {
            level.getChunkSource().removeRegionTicket(TICKET, held, 1, held);
            held = null;
        }
    }

    /** Every block of the area inside the chunk. */
    private static void forColumns(
            BoundingBox area, ChunkPos chunk, java.util.function.Consumer<BlockPos> block) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = Math.max(area.minX(), chunk.getMinBlockX());
                x <= Math.min(area.maxX(), chunk.getMaxBlockX());
                x++) {
            for (int z = Math.max(area.minZ(), chunk.getMinBlockZ());
                    z <= Math.min(area.maxZ(), chunk.getMaxBlockZ());
                    z++) {
                for (int y = area.minY(); y <= area.maxY(); y++) {
                    block.accept(pos.set(x, y, z));
                }
            }
        }
    }
}
