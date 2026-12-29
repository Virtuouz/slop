package io.github.virtuouz.slop.bosses.beast;

import io.github.virtuouz.slop.bosses.attack.Clip;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/**
 * The clips of her moves, by the seconds that their script has in {@code TIMES}. All that depends
 * on how her animations are made is here.
 */
final class BeastClips {
    private static final String FILE =
            "/assets/slop_bosses/animations/entity/morwenna_beast.animation.json";

    /** A clip waits while the last pose blends into it, so its blow falls that much later. */
    private static final int BLEND = 4;

    /**
     * From the first moment of a swipe's blow until the blade is before her, with the tick that a
     * clip takes to a player's game. The slash is drawn then.
     */
    private static final int THERE = 2;

    static final Clip RIGHT = blended("swipe_right", 1.1, 0.55);
    static final Clip LEFT = blended("swipe_left", 1.1, 0.55);
    static final Clip BOTH = blended("swipe_both", 1.3, 0.65);

    /** These begin where a swipe with the other scythe ended. */
    static final Clip RIGHT_AFTER_LEFT = blended("swipe_right_follow", 0.9, 0.35);

    static final Clip LEFT_AFTER_RIGHT = blended("swipe_left_follow", 0.9, 0.35);
    static final Clip BOTH_AFTER_RIGHT = blended("swipe_both_follow", 1.1, 0.45);
    static final Clip BOTH_AFTER_LEFT =
            has("swipe_both_follow_left")
                    ? blended("swipe_both_follow_left", 1.1, 0.45)
                    : BOTH_AFTER_RIGHT;

    /** After a blow, the next clip may begin. */
    static final int NEXT = 4;

    /** Its last pose is held, under the ground, until she is out of the world. */
    static final Clip DIVE = blended("dive", 1.2, 0);

    static final int DIVE_TICKS = 20;

    // These begin at once, as nobody has seen her before.
    static final Clip RISE = new Clip("rise", 32, 0);
    static final Clip UPPERCUT = new Clip("uppercut", 24, 3);
    static final Clip POOL_SWIPE = new Clip("pool_swipe", 26, 6);
    static final Clip DASH = new Clip("portal_dash", 22, 3);

    /** She flies for so long of it. */
    static final int DASH_TICKS = 12;

    static final Clip VOLLEY = blended("volley", 2.2, 1.2);

    private BeastClips() {}

    /** The tick of a clip at which its blow lands, or -1 for a clip without one. */
    static int blow(String name) {
        for (Clip clip :
                new Clip[] {
                    RIGHT,
                    LEFT,
                    BOTH,
                    RIGHT_AFTER_LEFT,
                    LEFT_AFTER_RIGHT,
                    BOTH_AFTER_RIGHT,
                    BOTH_AFTER_LEFT,
                    UPPERCUT,
                    POOL_SWIPE,
                    DASH
                }) {
            if (clip.name().equals(name) && clip.moment() > 0) {
                return clip.moment();
            }
        }
        return -1;
    }

    private static Clip blended(String name, double seconds, double blow) {
        return new Clip(
                name,
                (int) Math.round(seconds * 20) + BLEND,
                blow == 0 ? 0 : (int) Math.round(blow * 20) + BLEND + THERE);
    }

    private static boolean has(String name) {
        try (InputStream in = BeastClips.class.getResourceAsStream(FILE)) {
            return in != null
                    && new String(in.readAllBytes(), StandardCharsets.UTF_8)
                            .contains('"' + name + '"');
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
