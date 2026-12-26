package io.github.virtuouz.slop.bosses.morwenna;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.pillar.Pillar;
import io.github.virtuouz.slop.bosses.pillar.PillarSpec;
import io.github.virtuouz.slop.bosses.pillar.Pillars;
import io.github.virtuouz.slop.core.api.config.Settings;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The dance of the flame pillars. She lifts her arms, then waves one hand after the other in a
 * steady beat, and each wave calls a pillar. Everything is counted in the server's ticks, and the
 * animation is started anew with each pair of waves, so that hand and pillar stay together when the
 * server lags. Rings of fire that spread from her end it, and she stands spent while they burn.
 */
final class DanceAttack extends FlameAttack<DanceAttack.Numbers> {
    /**
     * Distances are in blocks.
     *
     * @param beatSeconds from one wave of a hand to the next, and the warning of a pillar
     * @param fastBeatSeconds what the beat quickens to by the end of a dance, late in the fight
     * @param seconds how long the waves go on
     * @param recoverySeconds how long she stands spent after it
     * @param swayDegrees how far she turns toward each side, so that a pillar is on the waving
     *     hand's
     * @param pillar each wave's. Its warning is the beat
     * @param rings what both hands send out at the end
     */
    record Numbers(
            double beatSeconds,
            double fastBeatSeconds,
            double seconds,
            double recoverySeconds,
            double swayDegrees,
            PillarSpec pillar,
            FireRings rings) {
        private static final Numbers USUAL =
                new Numbers(0.8, 0.65, 10, 3, 20, DanceSettings.DEFAULT.pillar(), FireRings.USUAL);

        static final Codec<Numbers> CODEC = codec(USUAL);

        private static Codec<Numbers> codec(Numbers d) {
            Codec<Double> seconds = Codec.doubleRange(0, 600);
            // The animation is made for 0.8, and waves faster than this couldn't be read.
            Codec<Double> beat = Codec.doubleRange(0.4, 3);
            return RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting("beat_seconds", beat, d.beatSeconds)
                                            .forGetter(Numbers::beatSeconds),
                                    Settings.setting("fast_beat_seconds", beat, d.fastBeatSeconds)
                                            .forGetter(Numbers::fastBeatSeconds),
                                    Settings.setting("seconds", seconds, d.seconds)
                                            .forGetter(Numbers::seconds),
                                    Settings.setting("recovery_seconds", seconds, d.recoverySeconds)
                                            .forGetter(Numbers::recoverySeconds),
                                    Settings.setting(
                                                    "sway_degrees",
                                                    Codec.doubleRange(0, 90),
                                                    d.swayDegrees)
                                            .forGetter(Numbers::swayDegrees),
                                    Settings.setting("pillar", PillarSpec.codec(d.pillar), d.pillar)
                                            .forGetter(Numbers::pillar),
                                    Settings.setting("rings", FireRings.codec(d.rings), d.rings)
                                            .forGetter(Numbers::rings))
                            .apply(i, Numbers::new));
        }
    }

    private enum Step {
        LIFT,
        WAVES,
        LAST_WAVE,
        SPENT
    }

    private static final int LIFT_TICKS = 20;
    // Where someone is heading, no farther than this.
    private static final double LEAD = 8;
    // Someone this near the middle of another's circle needs none of their own.
    private static final double SAME = 0.6;
    // Free ground between a further pillar and any other, and how often a place for it is tried.
    private static final double LANE = 1.4;
    private static final int TRIES = 8;

    private Step step = Step.LIFT;
    // Ticks since the step began, or the pair of waves.
    private int since;
    private int pair;
    private int pairs;
    // Whose next pillar goes where they are heading, and not where they are.
    private final Set<UUID> ahead = new HashSet<>();
    private final List<Pillar> standing = new ArrayList<>();

    DanceAttack(Start<Numbers> start) {
        super(start);
    }

    @Override
    protected boolean begin() {
        pairs = (int) Math.max(1, Math.round(settings.seconds() / (2 * settings.beatSeconds())));
        startDancing();
        boss.play("dance_start", LIFT_TICKS);
        return true;
    }

    @Override
    protected void act() {
        if (isDancing()) {
            boss.followers().hold(2);
        }
        burnRings();
        since++;
        switch (step) {
            case LIFT -> {
                sway(MorwennaBehavior.fighters(boss), true);
                if (since >= LIFT_TICKS) {
                    startPair();
                }
            }
            case WAVES -> waves();
            case LAST_WAVE -> {
                if (since == RING_TICK + 1) {
                    sendRings(settings.rings());
                }
                if (since >= END_TICKS) {
                    stopDancing();
                    start(Step.SPENT);
                }
            }
            case SPENT -> {
                if (since > Math.max(1, ticks(settings.recoverySeconds()))) {
                    letGo();
                    if (ringsOver()) {
                        finish();
                    }
                }
            }
        }
    }

    private void start(Step next) {
        step = next;
        since = 0;
    }

    /** Two waves, and the loop of the animation from its start. */
    private void startPair() {
        double seconds = settings.beatSeconds();
        if (MorwennaBehavior.late(boss) && pairs > 1) {
            seconds = Mth.lerp((double) pair / (pairs - 1), seconds, settings.fastBeatSeconds());
        }
        int beat = Math.max(1, ticks(seconds));
        hers.setBeat(beat);
        start(Step.WAVES);
        // A little longer than the pair, so that it holds rather than drops if anything is late.
        boss.play("dance", 2 * beat + 4, (float) MorwennaBehavior.MADE_BEAT / beat);
    }

    private void waves() {
        List<ServerPlayer> fighters = MorwennaBehavior.fighters(boss);
        int beat = hers.beat();
        boolean left = since <= beat / 2 || since > beat / 2 + beat;
        sway(fighters, left);
        // The left hand is up half a beat in, the right one a beat later.
        if (since == beat / 2 || since == beat / 2 + beat) {
            wave(fighters);
        }
        if (since >= 2 * beat) {
            if (++pair < pairs) {
                startPair();
            } else {
                start(Step.LAST_WAVE);
                boss.play("dance_end", END_TICKS);
            }
        }
    }

    /** She turns a little aside, so that one of them is on the side of the waving hand. */
    private void sway(List<ServerPlayer> fighters, boolean left) {
        if (fighters.isEmpty()) {
            return;
        }
        double aside = settings.swayDegrees();
        // Turned to her right, the target is on her left.
        MorwennaBehavior.turn(
                boss,
                hers.next(fighters).position(),
                (float) (left ? aside : -aside),
                MorwennaBehavior.TURN);
    }

    /**
     * A pillar for each fighter. Late in the fight there is a further one near each, so that
     * stepping aside takes a look first.
     */
    private void wave(List<ServerPlayer> fighters) {
        if (fighters.isEmpty()) {
            return;
        }
        hers.turnPasses();
        List<Vec3> marked = new ArrayList<>();
        for (ServerPlayer player : fighters) {
            Vec3 at = aim(player);
            // Whoever stands with another is in the same circle. A second one would only burn
            // twice.
            if (nearest(marked, at) > SAME) {
                call(at);
                marked.add(at);
            }
        }
        if (!MorwennaBehavior.late(boss)) {
            return;
        }
        boolean alone = fighters.size() == 1;
        for (ServerPlayer player : fighters) {
            for (int i = 0; i < (alone ? 1 : TRIES); i++) {
                double angle = boss.getRandom().nextDouble() * Mth.TWO_PI;
                double away = 3 + 2 * boss.getRandom().nextDouble();
                Vec3 at = player.position().add(away * Math.cos(angle), 0, away * Math.sin(angle));
                if (alone || leavesAWay(at, marked)) {
                    call(at);
                    marked.add(at);
                    break;
                }
            }
        }
    }

    /** Whether someone can walk between this one and all that are marked now or still burn. */
    private boolean leavesAWay(Vec3 at, List<Vec3> marked) {
        double apart = settings.pillar().width() + LANE;
        return nearest(marked, at) >= apart
                && standing.stream()
                        .allMatch(pillar ->
                                pillar.isRemoved() || across(pillar.position(), at) >= apart);
    }

    private static double nearest(List<Vec3> places, Vec3 at) {
        return places.stream().mapToDouble(place -> across(place, at)).min().orElse(1.0E9);
    }

    private static double across(Vec3 one, Vec3 other) {
        return one.subtract(other).horizontalDistance();
    }

    private void call(Vec3 at) {
        Pillar pillar = Pillars.call(boss, at, settings.pillar().warned(hers.beat() / 20.0));
        if (pillar != null) {
            standing.removeIf(Pillar::isRemoved);
            standing.add(pillar);
            remember(pillar);
        }
    }

    /** In turn where someone is and where they are heading. */
    private Vec3 aim(ServerPlayer player) {
        boolean heading = ahead.contains(player.getUUID());
        if (!ahead.remove(player.getUUID())) {
            ahead.add(player.getUUID());
        }
        if (!heading) {
            return player.position();
        }
        Vec3 lead = hers.heading(player, hers.beat());
        if (lead.length() > LEAD) {
            lead = lead.normalize().scale(LEAD);
        }
        return player.position().add(lead);
    }
}
