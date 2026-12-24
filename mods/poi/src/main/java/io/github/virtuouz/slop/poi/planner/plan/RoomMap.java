package io.github.virtuouz.slop.poi.planner.plan;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;

/**
 * Which spots there are and how they connect, before any wall.
 *
 * @param spots each at the position of its id
 * @param route the spots of the main route, from the entrance to the goal
 */
public record RoomMap(List<Spot> spots, List<Connection> connections, List<Integer> route) {
    public static final RoomMap EMPTY = new RoomMap(List.of(), List.of(), List.of());

    public RoomMap {
        spots = List.copyOf(spots);
        connections = List.copyOf(connections);
        route = List.copyOf(route);
    }

    public int entrance() {
        return route.get(0);
    }

    public int goal() {
        return route.get(route.size() - 1);
    }

    /**
     * @param room the room type, empty until one is chosen
     */
    public record Spot(int id, Optional<String> room) {
        static final Codec<Spot> CODEC =
                RecordCodecBuilder.create(instance ->
                        instance.group(
                                        Codec.INT.fieldOf("id").forGetter(Spot::id),
                                        Codec.STRING.optionalFieldOf("room").forGetter(Spot::room))
                                .apply(instance, Spot::new));
    }

    public enum Mark {
        OPEN,
        LOCKED,
        /** Hidden. */
        SECRET,
        /** Opens only from {@code from}, and from then on works both ways. */
        SHORTCUT;

        static final Codec<Mark> CODEC = Names.of(Mark.class);
    }

    /**
     * @param from the side nearer the entrance, or for a shortcut the deeper side it opens from
     * @param key the spot with the key to a locked connection
     */
    public record Connection(int from, int to, Mark mark, Optional<Integer> key) {
        static final Codec<Connection> CODEC =
                RecordCodecBuilder.create(instance ->
                        instance.group(
                                        Codec.INT.fieldOf("from").forGetter(Connection::from),
                                        Codec.INT.fieldOf("to").forGetter(Connection::to),
                                        Mark.CODEC.fieldOf("mark").forGetter(Connection::mark),
                                        Codec.INT.optionalFieldOf("key").forGetter(Connection::key))
                                .apply(instance, Connection::new));
    }

    static final Codec<RoomMap> CODEC =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                                    Spot.CODEC.listOf().fieldOf("spots").forGetter(RoomMap::spots),
                                    Connection.CODEC
                                            .listOf()
                                            .fieldOf("connections")
                                            .forGetter(RoomMap::connections),
                                    Codec.INT.listOf().fieldOf("route").forGetter(RoomMap::route))
                            .apply(instance, RoomMap::new));
}
