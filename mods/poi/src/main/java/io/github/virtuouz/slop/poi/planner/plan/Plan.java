package io.github.virtuouz.slop.poi.planner.plan;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;

/**
 * Everything about one place, ready to be saved and built. The codec writes {@link #VERSION} into
 * it, and reads only that version.
 *
 * @param grounds what a place of several buildings has besides them
 */
public record Plan(
        String poi,
        Theme theme,
        long seed,
        RoomMap map,
        List<Volume> volumes,
        List<Room> rooms,
        List<Door> doors,
        List<Stairs> stairs,
        List<Opening> openings,
        List<Marker> markers,
        Optional<Damage> damage,
        Optional<Grounds> grounds) {
    public Plan(
            String poi,
            Theme theme,
            long seed,
            RoomMap map,
            List<Volume> volumes,
            List<Room> rooms,
            List<Door> doors,
            List<Stairs> stairs,
            List<Opening> openings,
            List<Marker> markers,
            Optional<Damage> damage) {
        this(
                poi,
                theme,
                seed,
                map,
                volumes,
                rooms,
                doors,
                stairs,
                openings,
                markers,
                damage,
                Optional.empty());
    }

    public Plan(
            String poi,
            Theme theme,
            long seed,
            RoomMap map,
            List<Volume> volumes,
            List<Room> rooms,
            List<Door> doors,
            List<Stairs> stairs,
            List<Opening> openings,
            List<Marker> markers) {
        this(
                poi,
                theme,
                seed,
                map,
                volumes,
                rooms,
                doors,
                stairs,
                openings,
                markers,
                Optional.empty());
    }

    /** Raised whenever an older plan can't be read as it is. */
    public static final int VERSION = 2;

    private static final Codec<Plan> CONTENT =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                                    Codec.STRING.fieldOf("poi").forGetter(Plan::poi),
                                    Theme.CODEC.fieldOf("theme").forGetter(Plan::theme),
                                    Codec.LONG.fieldOf("seed").forGetter(Plan::seed),
                                    RoomMap.CODEC.fieldOf("map").forGetter(Plan::map),
                                    Volume.CODEC
                                            .listOf()
                                            .fieldOf("volumes")
                                            .forGetter(Plan::volumes),
                                    Room.CODEC.listOf().fieldOf("rooms").forGetter(Plan::rooms),
                                    Door.CODEC.listOf().fieldOf("doors").forGetter(Plan::doors),
                                    Stairs.CODEC.listOf().fieldOf("stairs").forGetter(Plan::stairs),
                                    Opening.CODEC
                                            .listOf()
                                            .fieldOf("openings")
                                            .forGetter(Plan::openings),
                                    Marker.LIST_CODEC.fieldOf("markers").forGetter(Plan::markers),
                                    Damage.CODEC.optionalFieldOf("damage").forGetter(Plan::damage),
                                    Grounds.CODEC
                                            .optionalFieldOf("grounds")
                                            .forGetter(Plan::grounds))
                            .apply(instance, Plan::new));

    private record Saved(int version, Plan plan) {}

    public static final Codec<Plan> CODEC =
            RecordCodecBuilder.<Saved>create(instance ->
                            instance.group(
                                            Codec.INT.fieldOf("version").forGetter(Saved::version),
                                            Codec.lazyInitialized(() -> CONTENT)
                                                    .fieldOf("plan")
                                                    .forGetter(Saved::plan))
                                    .apply(instance, Saved::new))
                    .flatXmap(
                            saved ->
                                    saved.version == VERSION
                                            ? DataResult.success(saved.plan)
                                            : DataResult.error(() ->
                                                    "plan version "
                                                            + saved.version
                                                            + ", only "
                                                            + VERSION
                                                            + " can be read"),
                            plan -> DataResult.success(new Saved(VERSION, plan)));
}
