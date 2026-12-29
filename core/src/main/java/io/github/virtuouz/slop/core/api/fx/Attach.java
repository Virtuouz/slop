package io.github.virtuouz.slop.core.api.fx;

import org.jetbrains.annotations.Nullable;

/**
 * Where a layer hangs: a point of one of the effect's two targets.
 *
 * @param second on the second target instead of the first
 * @param bone a bone of the holder's model, or empty
 * @param part what of the holder without a bone
 * @param offset left, up and forward in blocks
 * @param turn pitch, yaw and roll in degrees
 * @param late ticks by which its turning is followed late and softly; its place is followed at once
 * @param otherwise used when the bone can't be found
 * @param ground whether the point drops to the ground. Not built yet
 */
public record Attach(
        boolean second,
        String bone,
        Part part,
        float[] offset,
        float[] turn,
        float late,
        @Nullable Attach otherwise,
        boolean ground) {
    public enum Part {
        FEET,
        MIDDLE,
        EYES
    }

    /** The first target itself. */
    public static final Attach PLAIN =
            new Attach(false, "", Part.FEET, new float[3], new float[3], 0, null, false);

    static Attach read(FxParams p) throws FxMistake {
        boolean second = p.word("on", "first", "first", "second").equals("second");
        String bone = p.text("bone", "");
        Part part = Part.valueOf(p.word("part", "feet", "feet", "middle", "eyes").toUpperCase());
        float[] offset = p.numbers("offset", 0, 0, 0);
        float[] turn = p.numbers("turn", 0, 0, 0);
        float late = p.number("late", 0, 0, 40);
        boolean ground = p.flag("ground", false);
        FxParams other = p.part("else");
        if (other != null && bone.isEmpty()) {
            throw p.mistake("else", "is only for when a bone is named");
        }
        p.done();
        return new Attach(
                second, bone, part, offset, turn, late, other == null ? null : read(other), ground);
    }
}
