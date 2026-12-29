package io.github.virtuouz.slop.bosses.giant;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.SlopBosses;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.Nullable;

/**
 * The giant's numbers, from {@code data/slop_bosses/giant/celophane.json}.
 *
 * @param moves how many ticks each part of each move takes, by the names in {@link GiantMove}
 * @param fist damage to whoever is under her fist or her arm
 * @param shock damage to whoever stands on the ground near it, how far that goes, and how hard it
 *     throws
 * @param sweep damage of her fingers, and how hard they throw
 */
public record GiantNumbers(
        Map<String, Map<String, Integer>> moves, Blow fist, Blow shock, Blow sweep) {
    public static final ResourceLocation FILE = SlopBosses.id("celophane");

    /** What a hit does. */
    public record Blow(float damage, float reach, float thrown) {
        static final Codec<Blow> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Codec.floatRange(0, 10_000)
                                                .fieldOf("damage")
                                                .forGetter(Blow::damage),
                                        Codec.floatRange(0, 64)
                                                .optionalFieldOf("reach", 0F)
                                                .forGetter(Blow::reach),
                                        Codec.floatRange(0, 4)
                                                .optionalFieldOf("throw", 0F)
                                                .forGetter(Blow::thrown))
                                .apply(i, Blow::new));
    }

    static final Codec<GiantNumbers> CODEC =
            RecordCodecBuilder.<GiantNumbers>create(i ->
                            i.group(
                                            Codec.unboundedMap(
                                                            Codec.STRING,
                                                            Codec.unboundedMap(
                                                                    Codec.STRING,
                                                                    Codec.intRange(1, 6000)))
                                                    .fieldOf("moves")
                                                    .forGetter(GiantNumbers::moves),
                                            Blow.CODEC
                                                    .fieldOf("fist")
                                                    .forGetter(GiantNumbers::fist),
                                            Blow.CODEC
                                                    .fieldOf("shock")
                                                    .forGetter(GiantNumbers::shock),
                                            Blow.CODEC
                                                    .fieldOf("sweep")
                                                    .forGetter(GiantNumbers::sweep))
                                    .apply(i, GiantNumbers::new))
                    .validate(GiantNumbers::complete);

    @Nullable private static volatile GiantNumbers loaded;

    private static DataResult<GiantNumbers> complete(GiantNumbers numbers) {
        for (GiantMove move : GiantMove.values()) {
            Map<String, Integer> parts = numbers.moves.getOrDefault(move.id(), Map.of());
            if (!move.parts().isEmpty() && !parts.keySet().equals(Set.copyOf(move.parts()))) {
                return DataResult.error(
                        () -> "The move " + move.id() + " has the parts " + move.parts());
            }
        }
        return DataResult.success(numbers);
    }

    /** The ticks of a move's parts, in their order. */
    public int[] lengths(GiantMove move) {
        List<String> parts = move.parts();
        int[] lengths = new int[parts.size()];
        for (int i = 0; i < lengths.length; i++) {
            lengths[i] = moves.get(move.id()).get(parts.get(i));
        }
        return lengths;
    }

    /** Null only if a data pack broke the file, which the log then says. */
    @Nullable
    public static GiantNumbers get() {
        return loaded;
    }

    static void register() {
        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(new Files());
    }

    private static final class Files extends SimpleJsonResourceReloadListener
            implements IdentifiableResourceReloadListener {
        Files() {
            super(new Gson(), "giant");
        }

        @Override
        public ResourceLocation getFabricId() {
            return SlopBosses.id("giant");
        }

        @Override
        protected void apply(
                Map<ResourceLocation, JsonElement> found,
                ResourceManager manager,
                ProfilerFiller profiler) {
            JsonElement json = found.get(FILE);
            if (json != null) {
                // With a broken file she keeps the numbers she had.
                CODEC.parse(JsonOps.INSTANCE, json)
                        .ifSuccess(numbers -> loaded = numbers)
                        .ifError(error ->
                                SlopBosses.LOGGER.error(
                                        "The giant's numbers can't be loaded: {}",
                                        error.message()));
            }
        }
    }
}
