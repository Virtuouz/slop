package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.biomes.atmosphere.AtmosphereSettings;
import io.github.virtuouz.slop.biomes.data.Location.Spot;
import io.github.virtuouz.slop.biomes.layer.Layer;
import io.github.virtuouz.slop.biomes.review.Nearest;
import io.github.virtuouz.slop.biomes.review.Search;
import io.github.virtuouz.slop.biomes.review.Spots;
import io.github.virtuouz.slop.biomes.review.Survey;
import io.github.virtuouz.slop.biomes.world.OwnBiome;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The step {@code biome <id> [name]} of {@link BossShots}: finds the nearest land of one of Slop
 * Biomes' biomes by the map, draws the map around it, and takes pictures from fixed spots: {@code
 * <name>_middle}, {@code _border}, {@code _above} and {@code _night}. The same seed and files give
 * the same spots. Append {@code night_views} after the name for border and overhead views at night.
 * The script waits until they are taken.
 */
final class BiomeShots {
    private static final Logger LOGGER = LoggerFactory.getLogger("biome-shots");

    /** The map is this many points across, each {@link #MAP_STEP} blocks. */
    private static final int MAP_SIDE = 512;

    private static final int MAP_STEP = 8;
    private static final int WITHIN = 32_768;
    private static final int CHUNKS_SEEN = 12;
    // A picture waits for the chunks this far around the camera, a bit less than it sees.
    private static final int CHUNKS_NEEDED = 10;

    // From 4 blocks up, the ground 20 degrees down is a bit farther than this.
    private static final double CLEAR = 10;

    // After a move: at least this long, then until the land is there and drawn, then a moment more.
    private static final int LEAST_TICKS = 40;
    private static final int STILL_TICKS = 100;
    private static final int MOST_TICKS = 6000;

    private enum View {
        MIDDLE,
        BORDER,
        ABOVE,
        BORDER_NIGHT,
        ABOVE_NIGHT,
        NIGHT
    }

    /** What is known of the land before any of it is made. */
    private record Plan(Holder<Biome> biome, ServerLevel level, Spots.Land land, int height) {}

    private static CompletableFuture<Plan> planning;
    private static Plan plan;
    private static String name;
    private static View view;
    private static boolean allViews;
    // False while the player has been moved near the spot, to make the land there.
    private static boolean aimed;
    private static int since;
    private static int drawn;

    private BiomeShots() {}

    static boolean busy() {
        return planning != null;
    }

    static boolean run(Minecraft game, MinecraftServer server, String line) {
        if (line.equals("biome_client on") || line.equals("biome_client off")) {
            AtmosphereSettings.setEnabled(line.endsWith(" on"));
            LOGGER.info("Extra biome effects enabled: {}", AtmosphereSettings.enabled());
            return true;
        }
        if (!line.startsWith("biome ")) {
            return false;
        }
        String[] parts = line.split(" ");
        ResourceLocation id = ResourceLocation.parse(parts[1]);
        allViews = parts.length > 3 && parts[3].equals("night_views");
        name = parts.length > 2 ? parts[2] : id.getPath().replace('/', '_');
        game.options.hideGui = true;
        game.options.cloudStatus().set(CloudStatus.OFF);
        // Guessing what is hidden behind hills leaves holes in a view from far off.
        game.smartCull = false;
        game.options.renderDistance().set(CHUNKS_SEEN);
        // Or the server goes on sending only as many chunks as before.
        game.options.broadcastOptions();
        File folder = new File(System.getProperty("slop.shots.folder"), "screenshots");
        planning = new CompletableFuture<>();
        plan = null;
        CompletableFuture<Plan> answer = planning;
        server.execute(() -> {
            try {
                Holder<Biome> biome =
                        server.registryAccess()
                                .registryOrThrow(Registries.BIOME)
                                .getHolderOrThrow(ResourceKey.create(Registries.BIOME, id));
                Spot spot = spot(biome);
                ServerLevel level = level(server, biome);
                Layer layer = Layer.of(level.getChunkSource().randomState().sampler());
                // Takes seconds, which the game shouldn't stand still for.
                CompletableFuture.supplyAsync(
                                () -> plan(level, layer, biome, spot, folder.toPath()))
                        .whenComplete((made, e) -> {
                            if (e == null) {
                                answer.complete(made);
                            } else {
                                answer.completeExceptionally(e);
                            }
                        });
            } catch (RuntimeException e) {
                answer.completeExceptionally(e);
            }
        });
        return true;
    }

    private static Spot spot(Holder<Biome> biome) {
        OwnBiome own =
                OwnBiome.of(biome.value())
                        .orElseThrow(() -> new IllegalStateException("Not a biome from files"));
        return own.location().dimensions().entrySet().stream()
                // The Overworld if it is there.
                .sorted((a, b) ->
                        Boolean.compare(
                                !a.getKey().equals("minecraft:overworld"),
                                !b.getKey().equals("minecraft:overworld")))
                .map(java.util.Map.Entry::getValue)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("It has no location"));
    }

    private static ServerLevel level(MinecraftServer server, Holder<Biome> biome) {
        for (ServerLevel level : server.getAllLevels()) {
            Layer layer = Layer.of(level.getChunkSource().randomState().sampler());
            if (layer != null && layer.biomes().contains(biome)) {
                return level;
            }
        }
        throw new IllegalStateException("No dimension of this world gives it land");
    }

    private static Plan plan(
            ServerLevel level, Layer layer, Holder<Biome> biome, Spot spot, Path folder) {
        Nearest.Found found = Nearest.find(layer, biome, spot, 0, 0, WITHIN, () -> true);
        if (found == null) {
            throw new IllegalStateException("None within " + WITHIN + " blocks of 0, 0");
        }
        Search.Is is =
                (x, z) -> {
                    int quartX = QuartPos.fromBlock(x);
                    int quartY = QuartPos.fromBlock(found.y());
                    int quartZ = QuartPos.fromBlock(z);
                    return layer.at(quartX, quartY, quartZ, layer.usual(quartX, quartY, quartZ))
                            == biome;
                };
        Spots.Land land = Spots.of(is, new Search.Point(found.x(), found.z()));
        Survey survey = Survey.of(layer, land.middle().x(), land.middle().z(), MAP_SIDE, MAP_STEP);
        Path map = folder.resolve(name + "_map.png");
        try {
            survey.draw(map);
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        survey.found().stream()
                .filter(one -> one.biome() == biome)
                .forEach(one ->
                        LOGGER.info(
                                "{}: {} of this map, {} of the land it may take",
                                name,
                                Survey.percent(one.ofAll()),
                                Survey.percent(one.ofItsLand())));
        LOGGER.info(
                "{}: the middle is at {} {}, the border at {}, the map is {}",
                name,
                land.middle().x(),
                land.middle().z(),
                land.edge(),
                map);
        return new Plan(biome, level, land, found.y());
    }

    static void tick(Minecraft game, MinecraftServer server) {
        if (planning == null) {
            return;
        }
        if (plan == null) {
            if (!planning.isDone()) {
                return;
            }
            if (planning.isCompletedExceptionally()) {
                planning.exceptionally(e -> {
                    LOGGER.error("{}: no pictures", name, e);
                    return null;
                });
                planning = null;
                return;
            }
            plan = planning.join();
            start(server, View.MIDDLE);
            return;
        }
        since++;
        int missing = missing(game);
        boolean there = missing == 0 && game.levelRenderer.hasRenderedAllSections();
        drawn = there ? drawn + 1 : 0;
        if ((since < LEAST_TICKS || drawn < STILL_TICKS) && since < MOST_TICKS) {
            return;
        }
        if (since >= MOST_TICKS) {
            LOGGER.warn(
                    "{}: {} chunks around {} haven't come, taken as it is", name, missing, view);
        }
        if (!aimed) {
            aimed = true;
            since = 0;
            drawn = 0;
            server.execute(() -> aim(server));
            return;
        }
        Screenshot.grab(
                new File(System.getProperty("slop.shots.folder")),
                name + "_" + view.name().toLowerCase(java.util.Locale.ROOT) + ".png",
                game.getMainRenderTarget(),
                message -> {});
        if (view == View.NIGHT) {
            server.execute(() -> time(server, 6000));
            planning = null;
        } else if (view == View.ABOVE && !allViews) {
            start(server, View.NIGHT);
        } else {
            start(server, View.values()[view.ordinal() + 1]);
        }
    }

    /** How many chunks around the camera haven't reached the player's game yet. */
    private static int missing(Minecraft game) {
        if (game.level == null
                || game.player == null
                || !game.level.dimension().equals(plan.level().dimension())) {
            return Integer.MAX_VALUE;
        }
        ChunkPos middle = game.player.chunkPosition();
        int missing = 0;
        for (int x = -CHUNKS_NEEDED; x <= CHUNKS_NEEDED; x++) {
            for (int z = -CHUNKS_NEEDED; z <= CHUNKS_NEEDED; z++) {
                if (x * x + z * z <= CHUNKS_NEEDED * CHUNKS_NEEDED
                        && !game.level.getChunkSource().hasChunk(middle.x + x, middle.z + z)) {
                    missing++;
                }
            }
        }
        return missing;
    }

    /** Moves high over the spot, where the land can be made and looked at. */
    private static void start(MinecraftServer server, View next) {
        view = next;
        aimed = false;
        since = 0;
        drawn = 0;
        server.execute(() -> {
            time(server, next.ordinal() >= View.BORDER_NIGHT.ordinal() ? 18000 : 6000);
            Search.Point at = target();
            Integer floor = Nearest.floor(plan.level(), at.x(), at.z(), plan.height());
            move(server, at.x(), (floor == null ? 100 : floor) + 30, at.z(), 0, 30);
        });
    }

    private static void time(MinecraftServer server, int time) {
        server.getAllLevels().forEach(level -> level.setDayTime(time));
        server.overworld().setWeatherParameters(100_000, 0, false, false);
    }

    private static Search.Point target() {
        Search.Point edge = plan.land().edge();
        return (view == View.BORDER || view == View.BORDER_NIGHT) && edge != null
                ? edge
                : plan.land().middle();
    }

    /** Now that the land is there, the camera goes to where it sees it well. */
    private static void aim(MinecraftServer server) {
        Search.Point middle = plan.land().middle();
        Search.Point edge = plan.land().edge();
        switch (view) {
            case BORDER, BORDER_NIGHT -> {
                if (edge == null) {
                    move(
                            server,
                            middle.x(),
                            ground(middle.x(), middle.z()) + 12,
                            middle.z(),
                            0,
                            15);
                    return;
                }
                // Looks from inside across the border.
                double length = Math.max(1, edge.distance(middle.x(), middle.z()));
                double outX = (edge.x() - middle.x()) / length;
                double outZ = (edge.z() - middle.z()) / length;
                int x = (int) Math.round(edge.x() - 40 * outX);
                int z = (int) Math.round(edge.z() - 40 * outZ);
                float yaw = (float) Math.toDegrees(Mth.atan2(-outX, outZ));
                if (plan.level().dimensionType().hasCeiling()) {
                    // No room to look down from: a clear spot there that looks about the same way.
                    openView(server, new Search.Point(x, z), 48, yaw);
                    return;
                }
                move(
                        server,
                        x,
                        Math.max(ground(x, z), ground(edge.x(), edge.z())) + 22,
                        z,
                        yaw,
                        25);
            }
            case ABOVE, ABOVE_NIGHT -> {
                int y = ground(middle.x(), middle.z());
                if (plan.level().dimensionType().hasCeiling()) {
                    int under = openAbove(middle.x(), y, middle.z(), 40);
                    move(server, middle.x(), under, middle.z(), 0, 60);
                } else {
                    move(server, middle.x(), y + 110, middle.z() - 75, 0, 55);
                }
            }
            case MIDDLE, NIGHT -> openView(server, middle, 16, null);
        }
    }

    /** Of the floors with room above, the one nearest to a height, as the blocks are now. */
    private static int floorUnderRoof(ServerLevel level, int x, int z, int wanted) {
        int top = level.getMinBuildHeight() + level.dimensionType().logicalHeight() - 2;
        // Without any floor, over the middle of the lakes.
        int best = Integer.MAX_VALUE;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, 0, z);
        for (int y = level.getMinBuildHeight() + 1; y <= top; y++) {
            if (!level.getBlockState(pos.setY(y - 1)).isAir()
                    && level.getBlockState(pos.setY(y)).isAir()
                    && level.getBlockState(pos.setY(y + 1)).isAir()
                    && Math.abs(y - wanted) < Math.abs((long) best - wanted)) {
                best = y;
            }
        }
        return best == Integer.MAX_VALUE ? wanted : best;
    }

    /** As high above a floor as there is air, under a roof. */
    private static int openAbove(int x, int floor, int z, int most) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, floor, z);
        while (pos.getY() < floor + most && plan.level().isEmptyBlock(pos.above(2))) {
            pos.move(0, 1, 0);
        }
        return pos.getY();
    }

    /** The top of the ground at a column, without the leaves, once the land is made. */
    private static int ground(int x, int z) {
        ServerLevel level = plan.level();
        level.getChunk(x >> 4, z >> 4);
        if (level.dimensionType().hasCeiling()) {
            return floorUnderRoof(level, x, z, Nearest.wanted(level, plan.height()));
        }
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
    }

    /**
     * Stands a little above the ground near a point, where one sees farthest, so that no trunk or
     * rock is in the way.
     *
     * @param spread how far from the point it may stand
     * @param facing about where to look, or null for anywhere
     */
    private static void openView(
            MinecraftServer server, Search.Point at, int spread, @Nullable Float facing) {
        ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
        float[] yaws =
                facing != null
                        ? new float[] {facing, facing - 45, facing + 45}
                        : new float[] {0, 45, 90, 135, 180, 225, 270, 315};
        double farthest = -Double.MAX_VALUE;
        // Above the point, should every spot near it be inside of something.
        Vec3 best = new Vec3(at.x() + 0.5, ground(at.x(), at.z()) + 4, at.z() + 0.5);
        float towards = yaws[0];
        for (int dx = -spread; dx <= spread; dx += 8) {
            for (int dz = -spread; dz <= spread; dz += 8) {
                int x = at.x() + dx;
                int z = at.z() + dz;
                int ground = ground(x, z);
                Integer land = Nearest.floor(plan.level(), x, z, plan.height());
                if (!plan.level().dimensionType().hasCeiling()
                        && land != null
                        && ground > land + 6) {
                    // On top of a tree.
                    continue;
                }
                // Lower where there is little room, as in the caves of the Nether.
                Vec3 eye = new Vec3(x + 0.5, ground + 4, z + 0.5);
                if (!plan.level().isEmptyBlock(BlockPos.containing(eye))) {
                    eye = new Vec3(x + 0.5, ground + 1.5, z + 0.5);
                }
                if (!plan.level().isEmptyBlock(BlockPos.containing(eye))) {
                    continue;
                }
                for (float yaw : yaws) {
                    double seen =
                            Math.min(
                                    seen(player, eye, yaw, 0),
                                    Math.min(
                                            seen(player, eye, yaw - 25, 0),
                                            seen(player, eye, yaw + 25, 0)));
                    double near = clear(player, eye, yaw);
                    if (near < CLEAR) {
                        seen -= 5 * (CLEAR - near);
                    }
                    // A little for standing near the point.
                    seen -= 0.1 * Math.hypot(dx, dz);
                    if (seen > farthest) {
                        farthest = seen;
                        best = eye;
                        towards = yaw;
                    }
                }
            }
        }
        double eyes = player.getAttributeValue(Attributes.SCALE) * 1.62;
        move(server, best.x, best.y - eyes, best.z, towards, 8);
    }

    /** How near the nearest thing is anywhere in the picture, such as a branch across it. */
    private static double clear(ServerPlayer player, Vec3 eye, float yaw) {
        double near = CLEAR;
        for (int aside = -40; aside <= 40; aside += 10) {
            for (int down = -20; down <= 20; down += 5) {
                near = Math.min(near, seen(player, eye, yaw + aside, down));
            }
        }
        return near;
    }

    private static double seen(ServerPlayer player, Vec3 eye, float yaw, float pitch) {
        Vec3 end = eye.add(Vec3.directionFromRotation(pitch, yaw).scale(40));
        return plan.level()
                .clip(
                        new ClipContext(
                                eye, end, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player))
                .getLocation()
                .distanceTo(eye);
    }

    private static void move(
            MinecraftServer server, double x, double y, double z, float yaw, float pitch) {
        ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
        // Flies, and nothing hides the view or draws a hand into it.
        player.setGameMode(GameType.SPECTATOR);
        player.teleportTo(plan.level(), x, y, z, yaw, pitch);
        LOGGER.info(
                "{}: {} from {}", name, view, BlockPos.containing(x, y + 1.62, z).toShortString());
    }
}
