package io.github.virtuouz.slop.bosses.beam;

/** When each phase starts, in ticks from the firing. */
public record BeamClock(int silence, int line, int column, int fade, int fire, int end) {
    static int ticks(double seconds) {
        return (int) Math.round(seconds * 20);
    }

    public static BeamClock of(BeamDefinition definition) {
        var t = definition.timing();
        int silence = ticks(t.charge());
        int line = silence + ticks(t.silence());
        int column = line + ticks(t.line());
        int fade = column + Math.max(1, ticks(t.column()));
        int fire = fade + ticks(t.fade());
        int burnt = fade + ticks(t.fireDelay()) + ticks(t.fire());
        return new BeamClock(silence, line, column, fade, fire, Math.max(fire, burnt));
    }

    public BeamPhase phase(double age) {
        if (age < silence) {
            return BeamPhase.CHARGE;
        }
        if (age < line) {
            return BeamPhase.SILENCE;
        }
        if (age < column) {
            return BeamPhase.LINE;
        }
        if (age < fade) {
            return BeamPhase.COLUMN;
        }
        return age < fire ? BeamPhase.FADE : BeamPhase.FIRE;
    }

    /** How many ticks the column stands. */
    public int columnTicks() {
        return fade - column;
    }
}
