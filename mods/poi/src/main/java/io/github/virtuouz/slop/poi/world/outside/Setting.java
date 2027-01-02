package io.github.virtuouz.slop.poi.world.outside;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.poi.site.Relief;
import java.util.List;
import java.util.Optional;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What the outside needs to know beyond the plan, measured once when the place is planned. Heights
 * are the plan's y of the first block above the ground; a floor on flat ground gives 1.
 *
 * @param purpose of the place
 * @param categories of the rooms, by spot
 * @param width of the site the ground covers, and so is {@code length}
 * @param ground for every column of the site, row by row along x; empty if flat
 * @param path the height a player walks at, block by block away from the way in
 * @param lined the blocks of the path, counted from 0, that are closed against water or lava
 * @param up the height of the land where a way down starts, for a place below ground
 * @param out the height of the land where the way out of a place below ground ends
 * @param edge the biome's top block for the cleared ground
 * @param around the road, the fence and the things around it
 * @param relief the land that is shaped around a place of parts
 */
public record Setting(
        String purpose,
        List<String> categories,
        int width,
        int length,
        List<Integer> ground,
        List<Integer> path,
        List<Integer> lined,
        Optional<Integer> up,
        Optional<BlockState> edge,
        Optional<Relief> relief,
        Surroundings around,
        Optional<Integer> out) {
    public Setting(
            String purpose,
            List<String> categories,
            int width,
            int length,
            List<Integer> ground,
            List<Integer> path,
            List<Integer> lined,
            Optional<Integer> up,
            Optional<BlockState> edge) {
        this(
                purpose,
                categories,
                width,
                length,
                ground,
                path,
                lined,
                up,
                edge,
                Optional.empty(),
                Surroundings.NONE,
                Optional.empty());
    }

    static final Setting NONE =
            new Setting(
                    "",
                    List.of(),
                    0,
                    0,
                    List.of(),
                    List.of(),
                    List.of(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Surroundings.NONE,
                    Optional.empty());

    public static final Codec<Setting> CODEC =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                                    Codec.STRING.fieldOf("purpose").forGetter(Setting::purpose),
                                    Codec.STRING
                                            .listOf()
                                            .fieldOf("categories")
                                            .forGetter(Setting::categories),
                                    Codec.INT.fieldOf("width").forGetter(Setting::width),
                                    Codec.INT.fieldOf("length").forGetter(Setting::length),
                                    Codec.INT.listOf().fieldOf("ground").forGetter(Setting::ground),
                                    Codec.INT.listOf().fieldOf("path").forGetter(Setting::path),
                                    Codec.INT.listOf().fieldOf("lined").forGetter(Setting::lined),
                                    Codec.INT.optionalFieldOf("up").forGetter(Setting::up),
                                    BlockState.CODEC
                                            .lenientOptionalFieldOf("edge")
                                            .forGetter(Setting::edge),
                                    Relief.CODEC
                                            .optionalFieldOf("relief")
                                            .forGetter(Setting::relief),
                                    Surroundings.CODEC
                                            .optionalFieldOf("around", Surroundings.NONE)
                                            .forGetter(Setting::around),
                                    Codec.INT.optionalFieldOf("out").forGetter(Setting::out))
                            .apply(instance, Setting::new));

    public Setting withEdge(Optional<BlockState> top) {
        return new Setting(
                purpose,
                categories,
                width,
                length,
                ground,
                path,
                lined,
                up,
                top,
                relief,
                around,
                out);
    }

    Setting withRelief(Optional<Relief> land) {
        return new Setting(
                purpose,
                categories,
                width,
                length,
                ground,
                path,
                lined,
                up,
                edge,
                land,
                around,
                out);
    }

    /** Of the column, or the nearest one of the site. */
    int groundAt(int x, int z) {
        if (ground.isEmpty()) {
            return 1;
        }
        int inX = Math.max(0, Math.min(width - 1, x));
        int inZ = Math.max(0, Math.min(length - 1, z));
        return ground.get(inZ * width + inX);
    }

    String category(int spot) {
        return spot < categories.size() ? categories.get(spot) : "";
    }
}
