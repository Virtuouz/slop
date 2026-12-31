package io.github.virtuouz.slop.testbed;

/** Independent stage cues. A chord uses world endpoints, a field or cage uses a centre. */
record CourtLight(
        String kind,
        double t,
        double duration,
        double[] at,
        double radius,
        double[] to,
        double width,
        int spokes,
        double yaw,
        long seed,
        double period) {
    void validate() {
        if (!(duration > 0)
                || at == null
                || at.length != 3
                || !switch (kind) {
                    case "cage" -> radius > 0;
                    case "field" -> radius > 0 && spokes >= 0 && period >= 0;
                    case "chord" ->
                            width > 0
                                    && to != null
                                    && to.length == 3
                                    && !Scene.point(at).equals(Scene.point(to));
                    default -> false;
                }) throw new IllegalArgumentException("Bad " + kind + " light at " + t);
    }

    double phase(double time) {
        return (time - t) / duration;
    }

    double pulse(double time) {
        return period == 0 ? 0 : 0.5 - 0.5 * Math.cos(2 * Math.PI * (time - t) / period);
    }
}
