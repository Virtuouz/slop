package io.github.virtuouz.slop.bosses.client.wound;

import static io.github.virtuouz.slop.bosses.client.attack.Paint.ease;

import io.github.virtuouz.slop.bosses.wound.WoundLook;
import net.minecraft.util.Mth;

/**
 * How a Wound and its fist stand at a moment. The fist comes out slowly and is drawn back, its
 * fingers shutting one after the other, falls fast, is stuck, and goes home wrist first.
 *
 * @param open how wide the tear is, of its widest
 * @param reach how far the fist has come out, of its way to the struck place
 * @param raise how far the arm is lifted from that way, in degrees
 * @param curl of the fingers: 0 straight, 1 at ease, 2 a fist
 * @param bend of the wrist in degrees, less than 0 when it is drawn back
 * @param shut how much of the ring is still open, from 1 to 0
 * @param closing 0 until the tear begins to close, 1 when nothing is left of it
 */
public record WoundPose(
        double open,
        double reach,
        double raise,
        double curl,
        double bend,
        double shut,
        double closing) {
    /**
     * The wrist of a stuck fist stays drawn back, so that its four fingers are seen from before.
     */
    static final double STUCK = -32;

    // Shares of the warning: when it stands open, when the fist comes, and when it is drawn back.
    private static final double STANDS = 0.67;
    private static final double COMES = 0.4;
    private static final double DRAWN = 0.76;

    private static final double POISED = 0.36;
    private static final double RAISED = 30;

    /**
     * @param age in ticks
     * @param letsGo the age at which the fist goes home
     * @param worn how much of a standing hand is brought down already, from 0 to 1
     */
    public static WoundPose at(WoundLook look, int stays, double age, double letsGo, double worn) {
        WoundPose before = held(look, stays, Math.min(age, letsGo), worn);
        double since = age - letsGo;
        if (since <= 0) {
            return before;
        }
        double back = before.reach > 0 ? look.backTicks() : 0;
        double way = ease(since, 0, Math.max(1, back));
        double lift = Math.sin(Math.PI * Math.min(1, since / Math.max(1, back)));
        return new WoundPose(
                before.open,
                before.reach * (1 - way),
                before.raise * (1 - way) + 14 * lift,
                Mth.lerp(ease(since, 0, back * 0.7), before.curl, 0.9),
                before.bend * (1 - way) + 30 * lift,
                before.shut,
                Math.clamp((age - closesAt(look, stays, letsGo)) / look.closeTicks(), 0, 1));
    }

    /** The age at which the tear begins to close: when the fist is all but home. */
    static double closesAt(WoundLook look, int stays, double letsGo) {
        boolean out = held(look, stays, letsGo, 0).reach > 0;
        return letsGo + (out ? look.backTicks() * 0.85 : 0);
    }

    private static WoundPose held(WoundLook look, int stays, double age, double worn) {
        double warn = look.warnTicks();
        double open =
                0.21 * ease(age, 0, 2)
                        + 0.37 * ease(age, warn * 0.15, warn * STANDS)
                        + 0.42 * ease(age, warn * STANDS, warn + 1);
        double shut = age >= warn ? 0 : 0.88 * Math.pow(1 - age / warn, 0.67);
        if (look.fist().size() == 0) {
            return new WoundPose(open, 0, 0, 0, 0, shut, 0);
        }
        double fall = Math.clamp(warn * 0.13, 3, 5);
        double comes = ease(age, warn * COMES, warn * DRAWN);
        double drawn = ease(age, warn * DRAWN, warn - fall);
        double down = Math.clamp((age - warn + fall) / fall, 0, 1);
        down = down * down * (1.6 - 0.6 * down);
        // Out of the ground there is nowhere to be raised: only the knuckles show.
        double poised = look.flat() ? 0.05 : POISED;
        double raised = look.flat() ? 0 : RAISED;
        double reach = poised * comes - poised * 0.2 * drawn;
        double raise = raised * (0.8 * comes + 0.2 * drawn);
        double curl = Mth.lerp(ease(age, warn * 0.5, warn * 0.85), 0.8, 2);
        double bend = -20 * comes - 8 * drawn;
        double since = age - warn;
        double shock = since < 0 ? 0 : Math.exp(-since / 4) * Math.sin(since * 1.3);
        if (look.fist().opens()) {
            // It opens like a flower and sways, and shuts the more, the more it has been hit.
            double opens = ease(since, 8, 34);
            curl = Mth.lerp(opens, curl, Mth.lerp(worn, 0.3, 1.7));
            return new WoundPose(
                    open,
                    Mth.lerp(down, reach, 1) + 0.02 * shock,
                    opens * 3.5 * Math.sin(since * 0.045),
                    curl,
                    Mth.lerp(down, bend, 0) + opens * (6 + 7 * Math.sin(since * 0.045 - 0.9)),
                    shut,
                    0);
        }
        // Before it goes home its grip loosens.
        curl -= 0.5 * ease(since, stays * 0.6, stays);
        return new WoundPose(
                open,
                Mth.lerp(down, reach, 1) - 0.03 * Math.abs(shock),
                raise * (1 - down) + 2 * shock,
                curl,
                Mth.lerp(down, bend, STUCK) - 5 * shock,
                shut,
                0);
    }
}
