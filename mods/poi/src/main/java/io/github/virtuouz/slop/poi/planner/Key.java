package io.github.virtuouz.slop.poi.planner;

import io.github.virtuouz.slop.poi.planner.plan.Damage;
import io.github.virtuouz.slop.poi.planner.plan.Door;
import io.github.virtuouz.slop.poi.planner.plan.Grounds;
import io.github.virtuouz.slop.poi.planner.plan.Marker;
import io.github.virtuouz.slop.poi.planner.plan.Opening;
import io.github.virtuouz.slop.poi.planner.plan.Room;
import io.github.virtuouz.slop.poi.planner.plan.RoomMap;
import io.github.virtuouz.slop.poi.planner.plan.SpotFacts;
import io.github.virtuouz.slop.poi.planner.plan.Stairs;
import io.github.virtuouz.slop.poi.planner.plan.Theme;
import io.github.virtuouz.slop.poi.planner.plan.Volume;
import java.util.List;
import java.util.Optional;

/**
 * The name and type of something one step hands to another. A new step can make keys of its own.
 * The ones here are the parts of the finished plan.
 */
@SuppressWarnings("unused") // T only types what is stored under the key
public record Key<T>(String name) {
    public static final Key<Optional<Damage>> DAMAGE = new Key<>("damage");

    /** Only a place of several buildings has it, see {@link StepContext#grounds}. */
    public static final Key<Optional<Grounds>> GROUNDS = new Key<>("grounds");

    public static final Key<Theme> THEME = new Key<>("theme");
    public static final Key<RoomMap> ROOM_MAP = new Key<>("room_map");
    public static final Key<List<SpotFacts>> SPOT_FACTS = new Key<>("spot_facts");
    public static final Key<List<Volume>> VOLUMES = new Key<>("volumes");
    public static final Key<List<Room>> ROOMS = new Key<>("rooms");
    public static final Key<List<Door>> DOORS = new Key<>("doors");
    public static final Key<List<Stairs>> STAIRS = new Key<>("stairs");
    public static final Key<List<Opening>> OPENINGS = new Key<>("openings");
    public static final Key<List<Marker>> MARKERS = new Key<>("markers");
}
