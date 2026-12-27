package io.github.virtuouz.slop.combat.impl.pose;

/** Two ticks to yield and seven to recover. Delay the arms and hips by up to a tick. */
public final class Recoil {
    private Recoil() {}

    public static float pulse(double age, double delay) {
        double t = age - delay;
        if (t <= 0 || t >= 9) return 0;
        double u = t < 2 ? t / 2 : (9 - t) / 7;
        return (float) (u * u * (3 - 2 * u));
    }
}
