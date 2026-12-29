package io.github.virtuouz.slop.core.client.fx;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Where the bones of mobs' models are, for effects that hang on them. The core knows no model: a
 * mod whose renderer has bones gives them here while it draws, for the names that are {@link
 * #wanted}.
 */
public final class FxBones {
    /** A bone not drawn for so many pictures is taken as gone. */
    private static final int STALE = 200;

    private record Seen(Vector3f at, Quaternionf turn, int picture) {}

    private static final Map<Integer, Set<String>> WANTED = new HashMap<>();
    private static final Map<Integer, Map<String, Seen>> SEEN = new HashMap<>();
    private static int picture;

    private FxBones() {}

    /** The bones of this mob some effect asks for. Mostly none: ask before doing any work. */
    public static Set<String> wanted(Entity entity) {
        return WANTED.getOrDefault(entity.getId(), Set.of());
    }

    /**
     * @param place the bone's pivot and turning, counted from where the mob is drawn, along the
     *     world's directions. Its own directions must be left, up and forward of the model; any
     *     scale in it is dropped
     */
    public static void put(Entity entity, String bone, Matrix4f place) {
        Quaternionf turn = place.getNormalizedRotation(new Quaternionf());
        SEEN.computeIfAbsent(entity.getId(), id -> new HashMap<>())
                .put(bone, new Seen(place.getTranslation(new Vector3f()), turn, picture));
    }

    static void want(int entity, Set<String> bones) {
        if (!bones.isEmpty()) {
            WANTED.merge(
                    entity,
                    bones,
                    (a, b) -> {
                        Set<String> both = new HashSet<>(a);
                        both.addAll(b);
                        return Set.copyOf(both);
                    });
        }
    }

    /** Before the effects of a tick ask again. What nobody asked for last time is dropped. */
    static void forgetWanted() {
        SEEN.keySet().retainAll(WANTED.keySet());
        WANTED.clear();
    }

    static void clear() {
        WANTED.clear();
        SEEN.clear();
    }

    static void nextPicture() {
        picture++;
    }

    /** Where a bone was when its mob was last drawn, in the world; null if it has none such. */
    @Nullable
    static Frame get(Entity entity, String bone, float partialTick) {
        Seen seen = SEEN.getOrDefault(entity.getId(), Map.of()).get(bone);
        if (seen == null || picture - seen.picture > STALE) {
            return null;
        }
        return new Frame(
                entity.getPosition(partialTick).add(seen.at.x, seen.at.y, seen.at.z),
                new Quaternionf(seen.turn));
    }
}
