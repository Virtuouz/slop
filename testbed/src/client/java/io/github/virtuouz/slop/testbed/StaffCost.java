package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.core.api.fx.Fx;
import io.github.virtuouz.slop.core.client.fx.FxStats;
import io.github.virtuouz.slop.core.client.look.Facets;
import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.api.SpellShape;
import io.github.virtuouz.slop.magic.client.SpellPainters.Frame;
import io.github.virtuouz.slop.magic.client.paint.TrialLight;
import java.util.Arrays;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/** Time active staff painters including submission of vertices, without waiting for the GPU. */
final class StaffCost {
    private static final long[][] TIMES = new long[3][60];
    private static int frame;

    private StaffCost() {}

    private static long last = -1;
    private static int tick;

    // Repeat the same eight-block paths as the geometry sample. One in three
    // casters has a beam and another releases a blast once in the 20-tick window.
    private static void ground(WorldRenderContext context, Vec3 origin, Vec3 way) {
        var world = context.world();
        if (last == world.getGameTime() || tick >= 126) return;
        last = world.getGameTime();
        int group = tick / 42, age = tick++ % 42;
        int count = group == 0 ? 1 : group == 1 ? 5 : 20;
        if (age == 0) FxStats.reset();
        if (age == 20) SlopMagic.LOGGER.info("Staff ground {} {}", count, FxStats.report());
        if (age >= 20) return;
        for (int i = 0; i < count; i++) {
            Vec3 at = origin.add((i % 5 - 2) * .6, 0, 0);
            if (i % 3 == 0 && age < 10 && age % 2 == 0 || i % 3 == 2 && age == 0) {
                for (int n = 0; n < 5; n++)
                    Fx.play(
                            world,
                            SlopMagic.id("path_light"),
                            at.add(way.scale((n + .5) / 5)),
                            0,
                            true,
                            1,
                            null,
                            Map.of());
            }
            if (i % 3 == 2 && age == 0)
                Fx.play(world, SlopMagic.id("rupture"), at.add(way), 0, true, 1, null, Map.of());
        }
    }

    static void draw(WorldRenderContext context) {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        Vec3 origin = player.getEyePosition(), way = player.getLookAngle().scale(8);
        if (frame >= 90) {
            ground(context, origin, way);
            return;
        }
        int n = frame++;
        for (int j = 0; j < 3; j++) {
            int slot = (n + j) % 3, count = slot == 0 ? 1 : slot == 1 ? 5 : 20;
            long start = System.nanoTime();
            for (int i = 0; i < count; i++) {
                String kind =
                        switch ((n + i) % 3) {
                            case 0 -> "staff_beam";
                            case 1 -> "small_doom";
                            default -> "splinters";
                        };
                var shape =
                        new SpellShape(
                                i,
                                SlopMagic.id(kind),
                                kind.equals("staff_beam") ? origin : origin.add(way),
                                way,
                                0,
                                1,
                                0,
                                1,
                                0,
                                0,
                                10);
                var view =
                        new SpellShape.View(
                                shape,
                                player.getId(),
                                0xffddff,
                                SpellShape.Side.FRIEND,
                                Optional.empty());
                double age =
                        switch (kind) {
                            case "staff_beam" -> 16;
                            case "small_doom" -> 45;
                            default -> 1.5;
                        };
                var f =
                        new Frame(
                                view, context.camera(), context.world(), .5f, age, 5, false, false);
                var b = new Facets(context);
                switch (kind) {
                    case "staff_beam" -> TrialLight.beam(b, f);
                    case "small_doom" -> TrialLight.doom(b, f);
                    default -> {
                        TrialLight.splinters(b, f);
                        TrialLight.blast(b, f);
                    }
                }
            }
            long elapsed = System.nanoTime() - start;
            if (n >= 30) TIMES[slot][n - 30] = elapsed;
            if (n == 89) {
                Arrays.sort(TIMES[slot]);
                SlopMagic.LOGGER.info(
                        "Staff paint {} median {} ms p95 {} ms",
                        count,
                        TIMES[slot][30] / 1e6,
                        TIMES[slot][56] / 1e6);
            }
        }
    }
}
