package io.github.virtuouz.slop.core.api.gear.score;

/** What one unit of an effect's strength costs in power points. */
@FunctionalInterface
public interface Price {
    double pointsPerUnit(double hitsPerSecond);

    /** The same price on every weapon, such as for one point of health. */
    static Price perUnit(double points) {
        Checks.positive("points", points);
        return hitsPerSecond -> points;
    }

    /**
     * For damage that every hit adds, the strength being the damage of one hit. A faster weapon
     * adds it more often, so each hit gets less.
     */
    static Price damagePerSecond() {
        return hitsPerSecond -> hitsPerSecond;
    }
}
