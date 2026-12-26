package io.github.virtuouz.slop.combat.impl.pose;

import org.joml.Vector3f;

/**
 * Two arms on one weapon. Where both forearms and the shaft between the fists point is known, and
 * so is the way from the one elbow to the other, which are each an upper arm away from their
 * shoulder. In what comes from the main hand's side first.
 *
 * @param mainUpper where the main hand's upper arm points
 * @param otherUpper where the other one does
 * @param main where the fists are then
 * @param gap how much is missing for the other hand to be on the shaft
 */
record BothArms(
        Vector3f mainUpper, Vector3f otherUpper, Vector3f main, Vector3f other, float gap) {
    // How much the elbows go to where neither arm folds too far, in pixels.
    private static final float UNFOLDS = 4;
    private static final int ROUNDS = 6;
    private static final float MEET = 0.5F;

    /**
     * @param hand where the main hand was drawn
     * @param shaft how the two hold it
     */
    static BothArms of(
            Vector3f mainRoot,
            Vector3f otherRoot,
            Vector3f mainForearm,
            Vector3f otherForearm,
            Vector3f hand,
            Shaft shaft,
            Vector3f blade) {
        Vector3f mainEnd = new Vector3f(mainRoot).fma(Skeleton.LOWER, mainForearm);
        Vector3f otherEnd = new Vector3f(otherRoot).fma(Skeleton.LOWER, otherForearm);
        Vector3f wanted =
                new Vector3f(hand)
                        .sub(mainEnd)
                        .fma(UNFOLDS, mainForearm)
                        .fma(UNFOLDS, otherForearm);
        Vector3f mainRound = new Vector3f();
        Vector3f otherRound = new Vector3f();
        Vector3f mainUpper = new Vector3f();
        Vector3f otherUpper = new Vector3f();
        float upper = Skeleton.ELBOW;
        float gap = 0;
        // Elbows are round, by how much depends on how far they bend.
        for (int i = 0; i < ROUNDS; i++) {
            Vector3f from = new Vector3f(mainEnd).add(mainRound);
            Vector3f to = new Vector3f(otherEnd).add(otherRound);
            Vector3f half = shaft.reach(from, blade, to, 1.98F * upper, 1).sub(to).div(2);
            gap = Math.max(0, half.length() - upper) * 2;
            float left = (float) Math.sqrt(Math.max(0, upper * upper - half.lengthSquared()));
            // Where the elbows meet, the way between them says nothing.
            float says = half.dot(wanted) / (half.lengthSquared() + MEET);
            Vector3f both = new Vector3f(wanted).fma(-says, half).normalize(left);
            mainUpper.set(both).sub(half).normalize();
            otherUpper.set(both).add(half).normalize();
            mainRound.lerp(Bend.round(mainUpper, mainForearm), 0.6F);
            otherRound.lerp(Bend.round(otherUpper, otherForearm), 0.6F);
        }
        return new BothArms(
                mainUpper,
                otherUpper,
                mainEnd.add(mainRound).fma(upper, mainUpper),
                otherEnd.add(otherRound).fma(upper, otherUpper),
                gap);
    }
}
