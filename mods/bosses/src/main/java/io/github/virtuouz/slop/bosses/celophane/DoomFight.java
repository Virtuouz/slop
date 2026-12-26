package io.github.virtuouz.slop.bosses.celophane;

import io.github.virtuouz.slop.bosses.beam.BeamHandle;
import io.github.virtuouz.slop.bosses.config.DoomSettings;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.field.ForceField;
import io.github.virtuouz.slop.bosses.hole.BlackHole;
import org.jetbrains.annotations.Nullable;

/**
 * Celophane's Doom (#178) as the rest of the game sees it: what it is doing, and how to start, hit
 * and end it from a command or a test. Both {@link DoomAttack} and {@link RisingHandsAttack} let
 * her use {@link FaceBeamAttack} while the hole is open.
 */
public final class DoomFight {
    /** What Doom is doing. */
    public enum State {
        IDLE,
        /** The star has gone out or the Wounds are opening. */
        WARNING,
        CASTING
    }

    // How long the model's clips take. CelophaneTimesTest compares them.
    static final int RAISE_TICKS = 60;
    static final int HIT_TICKS = 26;
    static final int DOWN_TICKS = 44;
    static final int BROKEN_TICKS = 50;
    static final int BEAM_END_TICKS = 56;

    /** The one that goes on, or the last. */
    @Nullable private DoomCast attack;

    @Nullable private FaceBeamAttack beam;
    @Nullable private DoomSettings testSettings;
    private boolean changed;

    /** Other numbers than her file's, for this one boss. For tests. */
    public void setSettings(@Nullable DoomSettings settings) {
        testSettings = settings;
        changed = true;
    }

    @Nullable
    DoomSettings testSettings() {
        return testSettings;
    }

    /** Once after each {@link #setSettings}. */
    boolean takeChange() {
        boolean now = changed;
        changed = false;
        return now;
    }

    // What the attacks tell

    void begins(DoomCast doom) {
        attack = doom;
    }

    void beamBegins(FaceBeamAttack fired) {
        beam = fired;
    }

    void beamEnds() {
        beam = null;
    }

    /** Her face is open for a beam that isn't over. */
    boolean isBeaming() {
        return beam != null;
    }

    DoomCast attack() {
        return attack;
    }

    // What others ask

    public State state() {
        return attack == null ? State.IDLE : attack.state;
    }

    /** She is at it, so her hands are busy: nothing else of hers should use them. */
    public boolean casting() {
        return state() != State.IDLE;
    }

    /** The hits one hand has taken in this Doom, or in the last. */
    public int hits(int side) {
        return attack == null ? 0 : attack.hands.hits(side);
    }

    public boolean isDown(int side) {
        return attack != null && attack.hands.isDown(side);
    }

    @Nullable
    public ForceField field() {
        return attack == null ? null : attack.field;
    }

    @Nullable
    public BlackHole hole() {
        return attack == null ? null : attack.hole;
    }

    @Nullable
    public BeamHandle beam() {
        return beam == null ? null : beam.beam();
    }

    /**
     * Starts Doom now. Whatever else she does ends.
     *
     * @return false if she can't, or there is no ground for it to hang over
     */
    public boolean start(Boss boss) {
        return boss.attacks().castOver(CelophaneAttacks.DOOM) == null;
    }

    /**
     * Fires her face beam, never at someone in the grasp or close by them.
     *
     * @return false if there is no one to aim at
     */
    public boolean fire(Boss boss) {
        return boss.attacks().cast(CelophaneAttacks.FACE_BEAM) == null;
    }

    /** One hit on a raised hand, as from a shot. */
    public void strike(Boss boss, int side) {
        if (state() == State.CASTING) {
            attack.hands.strike(side);
        }
    }

    /** Ends Doom at once with her hands whole again, as if it had not been. */
    public void cancel(Boss boss) {
        if (casting()) {
            attack.hands.stop();
            boss.attacks().beginAfresh();
        }
    }
}
