package io.github.virtuouz.slop.bosses.entity;

import net.minecraft.world.phys.Vec3;

/**
 * Which pose a boss with {@link Steps} holds now, and where it is drawn. The server and each
 * player's game count for themselves, from the same synced data and the same clock.
 */
public final class Stance {
    // Blocks per second below which it stands.
    private static final double STANDS = 0.5;
    // Farther than this from where it is, it isn't drawn: it has come up elsewhere.
    private static final double ASTRAY = 4;

    private final Steps steps;
    private String clip = "";
    private int serial;
    private int age;
    private double second;
    private long cut;
    private double speed;
    private Vec3 last = Vec3.ZERO;

    private Vec3 place = Vec3.ZERO;
    private float bodyYaw;
    private float headYaw;
    private float pitch;

    Stance(Steps steps) {
        this.steps = steps;
    }

    /** The clip of which it shows a pose. */
    public String clip() {
        return clip;
    }

    /** The time of that pose in the clip. */
    public double second() {
        return second;
    }

    /** For what plays on top of its pose: the tick of it to show, so many ticks after it began. */
    public double step(String name, double ticks) {
        return steps.second(name, (long) ticks) * 20;
    }

    /** Whether it is also drawn in steps where it goes, and not only posed. */
    public boolean stepsAcross() {
        return steps.place();
    }

    public Vec3 place() {
        return place;
    }

    public float bodyYaw() {
        return bodyYaw;
    }

    public float headYaw() {
        return headYaw;
    }

    public float pitch() {
        return pitch;
    }

    void tick(Boss boss) {
        double moved = boss.position().subtract(last).horizontalDistance() * 20 / boss.getScale();
        last = boss.position();
        // Not where it comes up elsewhere.
        speed += ((moved > 30 ? 0 : moved) - speed) * 0.4;

        long clock = boss.level().getGameTime();
        long held = steps.cut(clock);
        boolean turns = held != cut;
        cut = held;

        String next = next(boss, turns);
        boolean begins =
                !next.equals(clip)
                        || !boss.animation().isEmpty() && boss.animationSerial() != serial;
        serial = boss.animationSerial();
        age = begins ? 0 : age + 1;
        clip = next;

        double before = second;
        second = second(clock);
        if (!steps.place()) {
            place = boss.position();
        }
        if (begins
                || turns
                || second != before
                || boss.position().distanceToSqr(place) > ASTRAY * ASTRAY) {
            place = boss.position();
            bodyYaw = boss.yBodyRot;
            headYaw = boss.getYHeadRot();
            pitch = boss.getXRot();
        }
    }

    private String next(Boss boss, boolean turns) {
        if (boss.isDying()) {
            return "death";
        }
        if (!boss.animation().isEmpty()) {
            return boss.animation();
        }
        if (!boss.loop().isEmpty()) {
            return boss.loop();
        }
        if (boss.isWeak()) {
            Steps.Clip start = steps.clips().get("weak_start");
            boolean falls =
                    clip.equals("weak_start") ? age + 1 < start.ticks() : !clip.equals("weak");
            return start != null && falls ? "weak_start" : "weak";
        }
        boolean goes = clip.equals("idle") || clip.equals("walk") || clip.equals("run");
        // On its way it takes up another gait only with a new pose.
        if (goes && !turns) {
            return clip;
        }
        Look look = boss.wornLook();
        double walk = Look.speed(look.walkSpeeds(), boss.stage());
        double run = Look.speed(look.runSpeeds(), boss.stage());
        return speed < STANDS ? "idle" : speed > (walk + run) / 2 ? "run" : "walk";
    }

    private double second(long clock) {
        Steps.Clip timing = steps.clips().get(clip);
        return steps.second(clip, timing != null && timing.loop() ? clock : age);
    }

    /**
     * Where a place that belongs to the body is drawn: from right, up and ahead of where it is
     * shown to the same of where it is.
     */
    public Vec3 drawn(Boss boss, Vec3 offset) {
        double scale = boss.getScale();
        Vec3 shown = across(bodyYaw, offset).scale(scale).add(place).subtract(boss.position());
        Vec3 ahead = Vec3.directionFromRotation(0, boss.yBodyRot);
        return new Vec3(
                        shown.x * -ahead.z + shown.z * ahead.x,
                        shown.y,
                        shown.x * ahead.x + shown.z * ahead.z)
                .scale(1 / scale);
    }

    private static Vec3 across(float yaw, Vec3 offset) {
        Vec3 ahead = Vec3.directionFromRotation(0, yaw);
        return new Vec3(
                ahead.x * offset.z - ahead.z * offset.x,
                offset.y,
                ahead.z * offset.z + ahead.x * offset.x);
    }
}
