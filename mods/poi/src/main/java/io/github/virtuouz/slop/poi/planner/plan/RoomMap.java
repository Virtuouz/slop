package io.github.virtuouz.slop.poi.planner.plan;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;

/** Which spots there are and how they connect, before any wall. */
public record RoomMap(List<Spot> spots, List<Connection> connections, int entrance, int goal) {
    /** No spots. The entrance and goal of such a map name nothing. */
    public static final RoomMap EMPTY = new RoomMap(List.of(), List.of(), -1, -1);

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
        SECRET,
        SHORTCUT;

        static final Codec<Mark> CODEC = Names.of(Mark.class);
    }

    /**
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
                                    Codec.INT.fieldOf("entrance").forGetter(RoomMap::entrance),
                                    Codec.INT.fieldOf("goal").forGetter(RoomMap::goal))
                            .apply(instance, RoomMap::new));
}
