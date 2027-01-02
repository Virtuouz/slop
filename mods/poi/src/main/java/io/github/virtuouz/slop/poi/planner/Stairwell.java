package io.github.virtuouz.slop.poi.planner;

import io.github.virtuouz.slop.poi.planner.plan.Facing;
import io.github.virtuouz.slop.poi.planner.plan.Stairs;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * A ground plan that flights of stairs share. Stairwells are placed before any room, so that the
 * flights of a place stand on top of each other.
 */
final class Stairwell {
    /** Who holds a floor that a shaft only passes. */
    static final int SHAFT = -2;

    /** A flight between two storeys, counted from the lowest one. */
    record Flight(int connection, int lower, int upper) {}

    final List<Flight> flights = new ArrayList<>();

    /** The spot whose room holds the stairwell on each storey it reaches. */
    final Map<Integer, Integer> holder = new TreeMap<>();

    String kind = Stairs.LADDER;

    /** How many blocks wide a straight flight is. */
    int across = 1;

    /** The ground plan in blocks, both ends included, with the free blocks a straight one needs. */
    int x0;

    int z0;
    int x1;
    int z1;

    /** The side a straight flight or a ladder is entered from. */
    Facing facing = Facing.SOUTH;

    /** Whether a flight may join: no other flight between the same floors, and the same rooms. */
    boolean takes(Flight flight, int lowerSpot, int upperSpot) {
        for (Flight other : flights) {
            if (flight.lower() < other.upper() && other.lower() < flight.upper()) {
                return false;
            }
        }
        for (int floor = flight.lower(); floor <= flight.upper(); floor++) {
            Integer held = holder.get(floor);
            int wanted =
                    floor == flight.lower()
                            ? lowerSpot
                            : floor == flight.upper() ? upperSpot : SHAFT;
            if (held != null && held != wanted) {
                return false;
            }
        }
        return true;
    }

    void add(Flight flight, int lowerSpot, int upperSpot) {
        flights.add(flight);
        holder.put(flight.lower(), lowerSpot);
        holder.put(flight.upper(), upperSpot);
        for (int floor = flight.lower() + 1; floor < flight.upper(); floor++) {
            holder.put(floor, SHAFT);
        }
    }

    boolean passesFloors() {
        return flights.stream().anyMatch(flight -> flight.upper() - flight.lower() > 1);
    }

    /**
     * Whether a door may not open onto this block of the spot's room, because the stairs are there.
     * The free blocks at both ends of a straight flight stay open.
     */
    boolean blocks(int x, int z) {
        // The post a ladder may need behind it.
        if (kind.equals(Stairs.LADDER)
                && x == x0 - (facing == Facing.EAST ? 1 : facing == Facing.WEST ? -1 : 0)
                && z == z0 - (facing == Facing.SOUTH ? 1 : facing == Facing.NORTH ? -1 : 0)) {
            return true;
        }
        if (x < x0 || x > x1 || z < z0 || z > z1) {
            return false;
        }
        if (!kind.equals(Stairs.STRAIGHT)) {
            return true;
        }
        boolean alongX = facing == Facing.WEST || facing == Facing.EAST;
        int at = alongX ? x : z;
        return at != (alongX ? x0 : z0) && at != (alongX ? x1 : z1);
    }
}
