package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.core.client.look.Facets;
import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.api.SpellShape;
import io.github.virtuouz.slop.magic.client.SpellPainters.Frame;
import io.github.virtuouz.slop.magic.client.paint.TrialLight;
import java.util.Arrays;
import java.util.Optional;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/** First hit, all shells in phase. Measure submissions separately from terrain. */
final class BubbleCost {
    private static int frame;
    private static final long[][] TIMES = new long[3][60];

    static void draw(WorldRenderContext context) {
        Vec3 base = Minecraft.getInstance().player.position().add(0, 0, 4);
        int n = frame++;
        if (n >= 90) return;
        for (int j = 0; j < 3; j++) {
            int slot = (n + j) % 3, count = slot == 0 ? 1 : slot == 1 ? 5 : 20;
            long start = System.nanoTime();
            for (int i = 0; i < count; i++) {
                Vec3 at = base.add((i % 5 - 2) * 2, 0, i / 5 * 2);
                double age = (n % 15) / 3.;
                paint(context, at, age, "bubble");
                paint(context, at.add(0, 1, 0), age, "counter");
            }
            long elapsed = System.nanoTime() - start;
            if (n >= 30) TIMES[slot][n - 30] = elapsed;
            if (n == 89) {
                Arrays.sort(TIMES[slot]);
                SlopMagic.LOGGER.info(
                        "Bubble paint {} median {} ms p95 {} ms",
                        count,
                        TIMES[slot][30] / 1e6,
                        TIMES[slot][56] / 1e6);
            }
        }
    }

    private static void paint(WorldRenderContext context, Vec3 at, double age, String kind) {
        var shape =
                new SpellShape(
                        1, SlopMagic.id(kind), at, new Vec3(0, 0, -1), 0, 1.14f, 0, 1, 2, 0, 12);
        var view = new SpellShape.View(shape, 1, 0, SpellShape.Side.FRIEND, Optional.empty());
        var f =
                new Frame(
                        view, context.camera(), context.world(), .5f, age, 12 - age, false, false);
        var b = new Facets(context);
        if (kind.equals("counter")) TrialLight.counter(b, f);
        else TrialLight.bubble(b, f);
    }
}
