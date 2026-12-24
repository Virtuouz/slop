package io.github.virtuouz.slop.bosses.entity;

import io.github.virtuouz.slop.bosses.config.BossConfig;
import io.github.virtuouz.slop.bosses.config.BossSettings;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.world.BossEvent;
import net.minecraft.world.phys.Vec3;

/**
 * Everything that tells one boss from another. Numbers to tune are in the config.
 *
 * @param name its ID, and the name of its files
 * @param width of its own box at scale 1, which is what moves and collides
 * @param rooted stays in its place: it can't be moved, and turns slowly or not at all
 * @param turnDegrees how far a rooted boss turns in a tick; unused for one that walks
 * @param drawnWidth how much room its model takes, which is when the game draws it
 * @param looks by name, with "" for the usual one, and those of further models in its arena
 * @param footing how far round it the ground should be solid where it arrives
 * @param weakParts where parts go in the weak state, by name, as the model kneels or bows: right,
 *     up and ahead as in {@link PartSpec}
 */
public record BossKind(
        String name,
        float width,
        float height,
        float eyeHeight,
        boolean rooted,
        float turnDegrees,
        boolean fireImmune,
        BossEvent.BossBarColor barColor,
        float drawnWidth,
        float drawnHeight,
        List<PartSpec> parts,
        Map<String, Look> looks,
        float footing,
        Map<String, Vec3> weakParts,
        Function<BossConfig.Numbers, BossSettings> numbers,
        Supplier<BossBehavior> behavior) {

    public BossSettings settings() {
        return numbers.apply(BossConfig.get().bosses());
    }
}
