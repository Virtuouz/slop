package io.github.virtuouz.slop.combat.impl.body;

import io.github.virtuouz.slop.combat.impl.pose.OwnArm;
import org.joml.Vector3f;

/**
 * Both hands in one's own view, in blocks from the eyes: x to the right, y up and z back.
 *
 * @param blade where the main hand's weapon points
 * @param flat where its flat side faces
 */
public record OwnHands(OwnArm main, OwnArm other, Vector3f blade, Vector3f flat) {
    // From the hand to somewhere out of sight.
    private static final float LONG = 0.9F;

    /**
     * @param p a pose's numbers, see {@link BodyChannel}
     * @param side 1 for a right-handed player, -1 for a left-handed one
     * @param slim whether the arms are the narrow ones
     */
    public static OwnHands of(double[] p, int side, boolean slim) {
        return new OwnHands(
                arm(
                        p,
                        BodyChannel.VIEW_HAND,
                        BodyChannel.VIEW_ARM,
                        BodyChannel.VIEW_THUMB,
                        side,
                        side,
                        slim),
                arm(
                        p,
                        BodyChannel.VIEW_OTHER_HAND,
                        BodyChannel.VIEW_OTHER_ARM,
                        BodyChannel.VIEW_OTHER_THUMB,
                        side,
                        -side,
                        slim),
                Figure.pointing(p, BodyChannel.VIEW_BLADE).mul(side, 1, -1),
                Figure.vector(p, BodyChannel.VIEW_FLAT).mul(side, 1, -1));
    }

    private static OwnArm arm(
            double[] p,
            BodyChannel hand,
            BodyChannel along,
            BodyChannel thumb,
            int side,
            int which,
            boolean slim) {
        Vector3f fist = Figure.vector(p, hand).mul(side, 1, -1);
        Vector3f forearm = Figure.vector(p, along).mul(side, 1, -1).normalize();
        Vector3f up = Figure.vector(p, thumb).mul(side, 1, -1);
        return OwnArm.of(new Vector3f(fist).fma(-LONG, forearm), fist, up, which, slim);
    }
}
