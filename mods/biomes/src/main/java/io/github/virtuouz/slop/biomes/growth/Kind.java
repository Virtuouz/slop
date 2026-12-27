package io.github.virtuouz.slop.biomes.growth;

import io.github.virtuouz.slop.biomes.data.Stand;
import io.github.virtuouz.slop.biomes.data.Thing;
import io.github.virtuouz.slop.biomes.growth.shape.Dice;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;
import org.jetbrains.annotations.Nullable;

/**
 * A thing of one biome, ready to be placed.
 *
 * @param id of its file
 * @param room how many blocks around its middle are its own
 */
public record Kind(
        String id, Thing thing, Stand stand, Palette palette, double room, int reach, long salt) {
    /** The most room that a thing can have. Others look for it no farther. */
    static final double MOST_ROOM = 16;

    /**
     * @param missing told about each block that can't be used
     * @return null if nothing would be left of it
     */
    public static @Nullable Kind of(String id, Thing thing, Stand stand, Consumer<String> missing) {
        Palette palette = new Palette(thing, missing);
        if (palette.empty()) {
            return null;
        }
        return new Kind(
                id,
                thing,
                stand,
                palette,
                Math.min(MOST_ROOM, stand.room().orElseGet(() -> needs(thing))),
                thing.reach(),
                salt(id));
    }

    /** Crowns may touch, and leaves may reach over a rock. What is solid keeps its distance. */
    private static double needs(Thing thing) {
        if (thing.patch().isPresent()) {
            return 0;
        }
        if (thing.trunk().isPresent()) {
            Thing.Trunk trunk = thing.trunk().get();
            if (trunk.shape() == Thing.TrunkShape.FALLEN) {
                return trunk.height().max() / 2;
            }
            // The thin ends of roots may cross.
            double roots = thing.roots().map(r -> r.length().max() / 2).orElse(1.0);
            double foot = trunk.width().max() / 2 + roots;
            double crown = thing.crown().map(c -> c.size().max() * 0.55).orElse(0.0);
            return Math.max(foot, crown);
        }
        if (thing.pool().isPresent()) {
            // Trees may stand on its bank.
            return thing.pool().get().size().max() + 1;
        }
        return thing.reach() * 0.8;
    }

    /**
     * How far its solid parts can reach on the ground. Room is less, as the ends of roots may
     * cross.
     */
    double footing() {
        if (thing.patch().isPresent()) {
            return 0;
        }
        return thing.trunk().map(trunk -> trunk.footing(thing.roots())).orElse((double) reach);
    }

    /** FNV-1a. The same in every version of Java. */
    private static long salt(String id) {
        long hash = 0xCBF29CE484222325L;
        for (byte b : id.getBytes(StandardCharsets.UTF_8)) {
            hash = (hash ^ (b & 0xFF)) * 0x100000001B3L;
        }
        return Dice.mix(hash);
    }

    /** Whether several chunks write it together. */
    boolean large() {
        return reach > Thing.NEAR;
    }
}
