package io.github.virtuouz.slop.graves.client;

import io.github.virtuouz.slop.graves.impl.Messages;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;

/** The graves this player sees, as far as their game was told. For drawing them. */
public final class SeenGraves {
    /** How long an end is remembered, in ticks: longer than any picture of it. */
    private static final int ENDING = 100;

    /**
     * @param at the level's game time when this game heard of it
     */
    public record Seen(Messages.Standing told, long at) {
        /** The part of its time that is left, from 1 to 0. */
        public double left(long now) {
            long gone = told.running() ? Math.max(0, now - at) : 0;
            return Math.max(0, told.left() - gone) / (double) Math.max(1, told.whole());
        }
    }

    /**
     * @param at this game's own time when it heard of it, see {@link #ticks}
     */
    public record Ending(Messages.Ended told, long at) {}

    private static final Map<Integer, Seen> STANDING = new HashMap<>();
    private static final List<Ending> ENDINGS = new ArrayList<>();
    private static long ticks;

    private SeenGraves() {}

    public static boolean is(int entity) {
        return STANDING.containsKey(entity);
    }

    static void standing(Messages.Standing told, long now) {
        STANDING.put(told.entity(), new Seen(told, now));
    }

    /** This game's own time, which only stops while it is paused. */
    static long ticks() {
        return ticks;
    }

    static void tick(Minecraft client) {
        if (!client.isPaused()) {
            ticks++;
            ENDINGS.removeIf(one -> ticks - one.at() > ENDING);
        }
    }

    static void ended(Messages.Ended told) {
        ENDINGS.add(new Ending(told, ticks));
    }

    static void gone(int entity) {
        STANDING.remove(entity);
    }

    static void clear() {
        STANDING.clear();
        ENDINGS.clear();
    }

    /** Each names the entity that says where it stands. */
    public static Collection<Seen> standing() {
        return STANDING.values();
    }

    /** Those that popped or were saved just now. */
    public static List<Ending> endings() {
        return ENDINGS;
    }
}
