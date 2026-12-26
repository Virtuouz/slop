package io.github.virtuouz.slop.bosses.celophane;

import io.github.virtuouz.slop.bosses.entity.PartSpec;
import io.github.virtuouz.slop.bosses.entity.WeakPose;
import java.util.List;

/**
 * The hitboxes of Celophane's further forms, measured on their models ({@code
 * art/scripts/celophane_rig.mjs}). Her own box, which covers what hangs below her waist, and the
 * places of her raised hands ({@link DoomHands}) fit all of them.
 *
 * @param look the name of the look, among those of her kind
 * @param parts as she stands
 * @param weak as she lies bowed
 */
public record CelophaneForm(String look, List<PartSpec> parts, WeakPose weak) {
    private static final int BOW_TICKS = 50;

    /** The second: the gown has come off her as light, and half her face is the night sky. */
    public static final CelophaneForm VEIL =
            new CelophaneForm(
                    "veil",
                    List.of(
                            new PartSpec("torso", 0, 18, 0, 5, 12),
                            new PartSpec("head", 0, 31.5, 0, 4.5F, 5.5F),
                            new PartSpec("hand_right", 8.1, 30.3, 4.9, 3, 3.2F),
                            new PartSpec("hand_left", -12.1, 22, 2.8, 3.4F, 3)),
                    bowed(
                            5.3F,
                            new PartSpec("torso", 0, 0.5, 5.5, 5, 3),
                            new PartSpec("head", 0, 1, 11.8, 4.5F, 5.7F),
                            new PartSpec("hand_right", 5.8, 0, 11.5, 3, 3),
                            new PartSpec("hand_left", -6.2, 0, 10.7, 3, 3)));

    /** The third: a body of stars, its face in two halves, a disc of stars round her waist. */
    public static final CelophaneForm COSMOS =
            new CelophaneForm(
                    "cosmos",
                    List.of(
                            new PartSpec("torso", 0, 18, 0, 5, 12),
                            new PartSpec("head", 0, 31.4, 0.9, 5.4F, 6),
                            new PartSpec("hand_right", 9, 30.5, 5.2, 3.4F, 4),
                            new PartSpec("hand_left", -13.1, 24, 4, 4, 3)),
                    bowed(
                            4.7F,
                            new PartSpec("torso", 0, 0.5, 6, 5, 3),
                            new PartSpec("head", 0, 1, 12.6, 5.4F, 6.2F),
                            new PartSpec("hand_right", 6.2, 0, 13, 4, 3),
                            new PartSpec("hand_left", -6.4, 0, 11.8, 4, 3)));

    /** The two of them, in the order she takes them on. */
    public static final List<CelophaneForm> ALL = List.of(VEIL, COSMOS);

    /** The look of the arm that comes out of a crack while she fights in this form. */
    public String arm() {
        return "arm_" + look;
    }

    private static WeakPose bowed(float height, PartSpec... parts) {
        return new WeakPose(List.of(parts), true, BOW_TICKS, BOW_TICKS).withHeight(height);
    }
}
