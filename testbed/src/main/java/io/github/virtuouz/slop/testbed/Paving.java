package io.github.virtuouz.slop.testbed;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** One impact, sampled in ticks from contact. Positions are relative to the struck tile. */
record Paving(long seed) {
    record Stone(int column, int row, double x, double y, double z, double tilt, float size) {}

    record Dust(double x, double y, double z, float radius, int alpha) {}

    List<Stone> stones(double tick, boolean dressed) {
        List<Stone> out = new ArrayList<>();
        if (tick < 0 || tick >= 42) return out;
        Random random = new Random(seed);
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                double r = Math.hypot(x, z);
                if (r < 1 || r > 3 || r + random.nextDouble() > 3.35) continue;
                double age = tick + 1.85 - .22 * r;
                double peak = .63 + random.nextDouble() * .32;
                double lip = .14 + random.nextDouble() * .23;
                double turn = .12 + random.nextDouble() * .26;
                double settle = 32 + random.nextDouble() * 4;
                if (age <= 0) continue;
                // The first bounce leaves a crooked rim until the smoke thins.
                double bounce = Math.max(0, age * (8 - age) / 16);
                double rim = Math.clamp(age, 0, 1) * Math.clamp((settle + 5 - age) / 5, 0, 1);
                double lift = lip * rim + (peak - lip) * bounce;
                if (lift > 0) out.add(new Stone(x, z, x, -.5 + lift, z, turn * lift, 1));
            }
        }
        if (dressed) {
            for (int i = 0; i < 48; i++) {
                double angle = random.nextDouble() * Math.TAU;
                double start = random.nextDouble() * 1.6;
                double t = (tick - random.nextDouble() * 6) / (10 + random.nextDouble() * 12);
                double height = .45 + random.nextDouble() * 1.65;
                float size = .04f + random.nextFloat() * .085f;
                if (t <= 0 || t >= 1) continue;
                double dx = Math.cos(angle);
                double dz = Math.sin(angle);
                double radius = start + 1.85 * t;
                out.add(
                        new Stone(
                                (int) Math.round(dx * start),
                                (int) Math.round(dz * start),
                                dx * radius,
                                4 * height * t * (1 - t),
                                dz * radius,
                                angle + 9 * t,
                                size));
            }
        }
        return out;
    }

    List<Dust> dust(double tick) {
        List<Dust> out = new ArrayList<>();
        Random random = new Random(~seed);
        for (int i = 0; i < 230; i++) {
            double t = (tick - random.nextDouble() * 10) / (22 + random.nextDouble() * 10);
            if (t <= 0 || t >= 1) continue;
            double angle = i * 2.4;
            double radius = .3 + (i % 11) * .115 + .65 * t;
            out.add(
                    new Dust(
                            Math.cos(angle) * radius + 2.5 * t,
                            .13 + t * (.5 + i % 7 * .4),
                            Math.sin(angle) * radius,
                            (float) (.21 + .4 * t),
                            (int) (84 * Math.min(1, t * 9) * (1 - t) * (1 - t))));
        }
        return out;
    }
}
