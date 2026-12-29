package io.github.virtuouz.slop.core.api.fx;

/**
 * How long an effect comes, stays and goes, in ticks.
 *
 * @param hold -1 to stay until it is ended
 */
public record Life(float start, float hold, float end) {
    /** The age at which it starts to go: by itself, or because it was told to at {@code ended}. */
    public float goesAt(float ended) {
        float byItself = hold < 0 ? Float.POSITIVE_INFINITY : start + hold;
        return Float.isNaN(ended) ? byItself : Math.min(ended, byItself);
    }

    /** 0 to 1 while it comes. */
    public float coming(float age) {
        return start <= 0 ? 1 : Math.clamp(age / start, 0, 1);
    }

    /** 0 to 1 while it goes. */
    public float going(float age, float ended) {
        float from = goesAt(ended);
        if (age <= from) {
            return 0;
        }
        return end <= 0 ? 1 : Math.clamp((age - from) / end, 0, 1);
    }

    /**
     * How much of it is there, 0 to 1. Ended while it still came, it goes from where it had got to.
     *
     * @param ended the age at which it was told to end, or NaN
     */
    public float level(float age, float ended) {
        float from = goesAt(ended);
        return coming(Math.min(age, from)) * (1 - going(age, ended));
    }

    /** 1 to 0 over the time it stays; 1 if that has no end. */
    public float left(float age) {
        return hold <= 0 ? 1 : 1 - Math.clamp((age - start) / hold, 0, 1);
    }

    public boolean over(float age, float ended) {
        return age >= goesAt(ended) + end;
    }

    static Life read(FxParams p) throws FxMistake {
        float start = p.number("start", 0, 0, 72000);
        float hold = p.number("hold", -1, -1, 72000);
        float end = p.number("end", 10, 0, 72000);
        if (hold < 0 && hold != -1) {
            throw p.mistake("hold", "ticks, or -1 to stay until it is ended");
        }
        p.done();
        return new Life(start, hold, end);
    }
}
