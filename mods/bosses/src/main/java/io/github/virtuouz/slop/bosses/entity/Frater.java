package io.github.virtuouz.slop.bosses.entity;

/**
 * What Frater 474 needs to be shown as modeled. His attacks are still to come.
 *
 * <p>A shadow brother's stage is the number of blows he has taken, up to 3. Its models leave out or
 * add bones by it, and {@code idle}, {@code walk} and {@code hurt} have an animation for each.
 */
final class Frater extends BossBehavior {
    static final Look BROTHER =
            Look.of("frater_brother")
                    .stages(
                            Look.StageBones.until("whole_1_", 0),
                            Look.StageBones.until("whole_2_", 1),
                            Look.StageBones.until("whole_3_", 2),
                            Look.StageBones.from("torn_1_", 1),
                            Look.StageBones.from("torn_2_", 2),
                            Look.StageBones.from("torn_3_", 3),
                            Look.StageBones.until("veil_full", 0),
                            new Look.StageBones("veil_mid", 1, 2),
                            Look.StageBones.from("veil_last", 3));
    static final Look MIRROR =
            Look.viewerSkin("frater_mirror")
                    .stages(
                            Look.StageBones.from("over_torn_1_", 1),
                            Look.StageBones.from("over_torn_2_", 2),
                            Look.StageBones.from("over_torn_3_", 3));

    /** His late phase is the model's stage 1: the cloth is lifted and the ring is out. */
    @Override
    public void phaseChanged(Boss boss, int phase) {
        boss.setStage(1);
    }
}
