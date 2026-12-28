package io.github.virtuouz.slop.biomes.review;

import io.github.virtuouz.slop.biomes.SlopBiomes;
import io.github.virtuouz.slop.biomes.data.Location.Range;
import io.github.virtuouz.slop.biomes.data.Location.Spot;
import io.github.virtuouz.slop.biomes.layer.Layer;
import io.github.virtuouz.slop.biomes.world.OwnBiome;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import org.jetbrains.annotations.Nullable;

/**
 * {@code /slop_biomes nearest}: where one of ours is, by the map alone. It searches on a thread of
 * its own, as the game's {@code /locate} holds up the world.
 */
public final class Nearest {
    /** How far it looks if nothing else is asked for, in blocks. */
    static final int USUAL_WITHIN = 16_384;

    static final int LARGEST_WITHIN = 65_536;

    /** How far apart the points are, in blocks. An area is many times as large. */
    private static final int STEP = 32;

    /** A point only counts if it has the biome this far around too, not only at its border. */
    private static final int INSIDE = 12;

    /** Where the game's biomes under the ground are, for those of ours that take their place. */
    private static final int[] CAVE_HEIGHTS = {40, 0, -32, -52};

    private static final AtomicBoolean SEARCHING = new AtomicBoolean();

    private Nearest() {}

    /** A place in one of ours, by the map. The height is where the biome is, not the ground. */
    public record Found(int x, int y, int z) {}

    /**
     * @param spot what its file says for this dimension
     * @return null if it isn't so near
     */
    public static @Nullable Found find(
            Layer layer,
            Holder<Biome> biome,
            Spot spot,
            int x,
            int z,
            int within,
            BooleanSupplier goOn) {
        int[] heights = heights(layer, biome, spot);
        Search.Point point =
                Search.nearest(
                        (atX, atZ) -> height(layer, biome, heights, atX, atZ) != null,
                        x,
                        z,
                        within,
                        STEP,
                        goOn);
        return point == null
                ? null
                : new Found(
                        point.x(), height(layer, biome, heights, point.x(), point.z()), point.z());
    }

    /** The first of the heights at which the biome is at this point and around it. */
    private static @Nullable Integer height(
            Layer layer, Holder<Biome> biome, int[] heights, int x, int z) {
        for (int y : heights) {
            if (isAt(layer, biome, x, y, z)
                    && isAt(layer, biome, x + INSIDE, y, z)
                    && isAt(layer, biome, x - INSIDE, y, z)
                    && isAt(layer, biome, x, y, z + INSIDE)
                    && isAt(layer, biome, x, y, z - INSIDE)) {
                return y;
            }
        }
        return null;
    }

    private static boolean isAt(Layer layer, Holder<Biome> biome, int x, int y, int z) {
        int quartX = QuartPos.fromBlock(x);
        int quartY = QuartPos.fromBlock(y);
        int quartZ = QuartPos.fromBlock(z);
        return layer.at(quartX, quartY, quartZ, layer.usual(quartX, quartY, quartZ)) == biome;
    }

    /** At which heights to look. Most biomes show from the top of the world. */
    static int[] heights(Layer layer, Holder<Biome> biome, Spot spot) {
        int top = QuartPos.toBlock(layer.top());
        Range range = spot.height();
        if (!range.equals(Range.ANY)) {
            double low = Math.max(-64, range.min());
            double high = Math.min(top, range.max());
            return new int[] {(int) ((low + high) / 2)};
        }
        boolean cave =
                layer.kinds().stream().anyMatch(kind -> isCave(kind) && layer.takes(biome, kind));
        if (!cave) {
            return new int[] {top};
        }
        int[] heights = new int[CAVE_HEIGHTS.length + 1];
        heights[0] = top;
        System.arraycopy(CAVE_HEIGHTS, 0, heights, 1, CAVE_HEIGHTS.length);
        return heights;
    }

    private static boolean isCave(Holder<Biome> biome) {
        return biome.is(Biomes.LUSH_CAVES)
                || biome.is(Biomes.DRIPSTONE_CAVES)
                || biome.is(Biomes.DEEP_DARK);
    }

    /**
     * At which height to look for a floor. Under a roof that is just above the lakes, not the
     * highest ledge.
     *
     * @param found where the biome was found
     */
    public static int wanted(ServerLevel level, int found) {
        return level.dimensionType().hasCeiling()
                ? level.getChunkSource().getGenerator().getSeaLevel() + 8
                : found;
    }

    /**
     * Where one can stand there, without making any land. Of all floors with room above, the one
     * nearest to the wanted height, under the Nether's roof. Never one of lava.
     *
     * @return the height of the feet, or null if there is no floor
     */
    public static @Nullable Integer floor(ServerLevel level, int x, int z, int wanted) {
        NoiseColumn column =
                level.getChunkSource()
                        .getGenerator()
                        .getBaseColumn(x, z, level, level.getChunkSource().randomState());
        int top = level.getMinBuildHeight() + level.dimensionType().logicalHeight() - 2;
        Integer best = null;
        for (int y = level.getMinBuildHeight() + 1; y <= top; y++) {
            if (!column.getBlock(y - 1).isAir()
                    && !column.getBlock(y - 1).getFluidState().is(FluidTags.LAVA)
                    && column.getBlock(y).isAir()
                    && column.getBlock(y + 1).isAir()
                    && (best == null || Math.abs(y - wanted) < Math.abs(best - wanted))) {
                best = y;
            }
        }
        return best;
    }

    static int search(CommandSourceStack source, ResourceLocation id, int within) {
        ServerLevel level = source.getLevel();
        MinecraftServer server = source.getServer();
        String dimension = level.dimension().location().toString();
        Holder<Biome> biome =
                server.registryAccess()
                        .registryOrThrow(Registries.BIOME)
                        .getHolder(ResourceKey.create(Registries.BIOME, id))
                        .orElse(null);
        OwnBiome own = biome == null ? null : OwnBiome.of(biome.value()).orElse(null);
        if (own == null) {
            source.sendFailure(
                    Component.literal(
                            id
                                    + " is no biome from files. For any other biome use /locate"
                                    + " biome."));
            return 0;
        }
        Layer layer = Layer.of(level.getChunkSource().randomState().sampler());
        Spot spot = own.location().dimensions().get(dimension);
        if (layer == null || !layer.biomes().contains(biome)) {
            String where =
                    spot == null && !own.location().dimensions().isEmpty()
                            ? " Its file has it in "
                                    + String.join(
                                            ", ",
                                            own.location().dimensions().keySet().stream()
                                                    .sorted()
                                                    .toList())
                                    + ": use /execute in <dimension> run ..."
                            : " /slop_biomes list says why.";
            source.sendFailure(
                    Component.literal(
                            id + " doesn't come to new land in " + dimension + "." + where));
            return 0;
        }
        if (!SEARCHING.compareAndSet(false, true)) {
            source.sendFailure(Component.literal("Another search is still running."));
            return 0;
        }
        BlockPos from = BlockPos.containing(source.getPosition());
        source.sendSuccess(() -> Component.literal("Searching for " + id + " ..."), false);
        Thread.ofPlatform()
                .daemon()
                .name("Slop Biomes search")
                .start(() -> {
                    try {
                        Component answer = answer(level, layer, biome, spot, from, within);
                        server.execute(() -> source.sendSuccess(() -> answer, false));
                    } catch (RuntimeException e) {
                        SlopBiomes.LOGGER.error("Could not search for {}", id, e);
                        server.execute(() ->
                                source.sendFailure(
                                        Component.literal("The search failed, see the log.")));
                    } finally {
                        SEARCHING.set(false);
                    }
                });
        return 1;
    }

    private static Component answer(
            ServerLevel level,
            Layer layer,
            Holder<Biome> biome,
            Spot spot,
            BlockPos from,
            int within) {
        Found found =
                find(
                        layer,
                        biome,
                        spot,
                        from.getX(),
                        from.getZ(),
                        within,
                        level.getServer()::isRunning);
        String id = Survey.name(biome);
        if (found == null) {
            return Component.literal(
                    id
                            + " is not within "
                            + within
                            + " blocks of you."
                            + (within < LARGEST_WITHIN
                                    ? " To look farther: /slop_biomes nearest "
                                            + id
                                            + " "
                                            + LARGEST_WITHIN
                                    : ""));
        }
        Integer floor = floor(level, found.x(), found.z(), wanted(level, found.y()));
        int y = floor == null ? Math.min(found.y(), 100) : floor;
        long away = Math.round(Math.hypot(found.x() - from.getX(), found.z() - from.getZ()));
        String teleport =
                "/execute in "
                        + level.dimension().location()
                        + " run tp @s "
                        + found.x()
                        + " "
                        + y
                        + " "
                        + found.z();
        return Component.literal(
                        id
                                + " is at "
                                + found.x()
                                + " "
                                + y
                                + " "
                                + found.z()
                                + ", "
                                + away
                                + " blocks away. ")
                .append(
                        Component.literal("[Teleport]")
                                .withStyle(style ->
                                        style.withColor(ChatFormatting.GREEN)
                                                .withClickEvent(
                                                        new ClickEvent(
                                                                ClickEvent.Action.RUN_COMMAND,
                                                                teleport))
                                                .withHoverEvent(
                                                        new HoverEvent(
                                                                HoverEvent.Action.SHOW_TEXT,
                                                                Component.literal(teleport)))));
    }
}
