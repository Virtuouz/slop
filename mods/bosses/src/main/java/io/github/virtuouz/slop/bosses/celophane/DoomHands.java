package io.github.virtuouz.slop.bosses.celophane;

import io.github.virtuouz.slop.bosses.attack.Targets;
import io.github.virtuouz.slop.bosses.entity.Boss;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/**
 * Her two hands: the boxes that are shot at, and the bones of her model that show what the shots
 * did. The bones are those of {@code art/scripts/celophane_doom.mjs}.
 */
final class DoomHands {
    static final int LEFT = 0;
    static final int RIGHT = 1;
    static final String[] SIDES = {"left", "right"};

    /** The boxes that are shot at, in the order of the sides. */
    static final List<String> PARTS = List.of(part(LEFT), part(RIGHT));

    /** The stages of damage her model has: whole, four of cracks, and broken. */
    private static final int BROKEN = 5;

    /** The star on her ring that goes out as the hole opens. */
    static final String STAR = "doom_star";

    // Where the raised hands are: right, up and ahead of her feet, as parts are placed. With one
    // hand down she leans, and the other is elsewhere.
    private static final Vec3[] BOTH = {new Vec3(-8.6, 35.5, 5.5), new Vec3(9, 35.5, 6)};
    private static final Vec3[] ALONE = {new Vec3(-10.3, 34.5, 6), new Vec3(10.6, 34.5, 6.5)};
    private static final float WIDTH = 6;
    private static final float HEIGHT = 7;

    /** As fast as they rise in the animation. */
    private static final double SPEED = 0.45;

    private DoomHands() {}

    static String part(int side) {
        return "hand_" + SIDES[side];
    }

    /** Moves the boxes to where the hands are now. A hand that is down has its own box again. */
    static void place(Boss boss, Targets hands) {
        for (int side = LEFT; side <= RIGHT; side++) {
            if (hands.isDown(side)) {
                boss.sizePart(part(side), 0, 0);
                boss.resetPart(part(side), SPEED);
            } else {
                boss.sizePart(part(side), WIDTH, HEIGHT);
                boss.movePart(part(side), hands.isDown(1 - side) ? ALONE[side] : BOTH[side], SPEED);
            }
        }
    }

    static void release(Boss boss) {
        for (int side = LEFT; side <= RIGHT; side++) {
            boss.sizePart(part(side), 0, 0);
            boss.resetPart(part(side), SPEED);
        }
    }

    /** Both whole again, and the star back in its ring. */
    static void restore(Boss boss) {
        show(boss, LEFT, 0);
        show(boss, RIGHT, 0);
        boss.hideBone(STAR, false);
    }

    static int stage(int hits, int needed) {
        if (hits <= 0) {
            return 0;
        }
        return hits >= needed ? BROKEN : Math.clamp((hits * BROKEN + needed - 1) / needed, 1, 4);
    }

    /** Shows one hand as it is after so many of the model's stages. */
    static void show(Boss boss, int side, int stage) {
        String n = SIDES[side];
        boss.hideBone("light_" + n, stage > 0);
        for (int hits = 1; hits < BROKEN; hits++) {
            boss.hideBone("extra_hurt" + hits + "_" + n, stage != hits);
            boss.hideBone("extra_hurt" + hits + "_" + n + "_arm", stage != hits);
            boss.hideBone("extra_light" + hits + "_" + n, stage != hits);
        }
        chip(boss, "extra_chip4_" + n, stage >= 2 && stage < BROKEN, "finger4_" + n + "_tip");
        chip(boss, "extra_chip2_" + n, stage >= 3 && stage < BROKEN, "finger2_" + n + "_tip");
        chip(boss, "extra_chip1_" + n, stage == 4, "finger1_" + n + "_mid", "thumb_" + n + "_tip");
        boolean broken = stage >= BROKEN;
        for (int finger = 1; finger <= 4; finger++) {
            boss.hideBone("finger" + finger + "_" + n, broken);
        }
        boss.hideBone("thumb_" + n, broken);
        boss.hideBone("knuckles_" + n + "_fine", broken);
        boss.hideBone("hand_" + n + "_skin", broken);
        boss.hideBone("extra_broken_" + n, !broken);
        boss.hideBone("extra_broken_" + n + "_arm", !broken);
    }

    private static void chip(Boss boss, String edge, boolean off, String... pieces) {
        boss.hideBone(edge, !off);
        for (String piece : pieces) {
            boss.hideBone(piece, off);
        }
    }
}
