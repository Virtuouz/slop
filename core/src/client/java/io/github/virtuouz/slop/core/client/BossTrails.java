package io.github.virtuouz.slop.core.client;

import java.util.function.DoubleFunction;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** A boss renderer can ask the combat renderer for a sweep of any style. */
public final class BossTrails {
    private BossTrails() {}

    /** World positions on the attacking edge, in blocks. */
    public record Edge(Vec3 inside, Vec3 tip) {}

    @FunctionalInterface
    public interface Renderer {
        void draw(
                ResourceLocation style,
                double now,
                double hit,
                DoubleFunction<Edge> edge,
                MultiBufferSource buffers);
    }

    private static Renderer renderer = (style, now, hit, edge, buffers) -> {};

    public static void provide(Renderer drawing) {
        renderer = drawing;
    }

    /** Times are ticks from the start of this move. Sample only while its weapon is out. */
    public static void draw(
            ResourceLocation style,
            double now,
            double hit,
            DoubleFunction<Edge> edge,
            MultiBufferSource buffers) {
        renderer.draw(style, now, hit, edge, buffers);
    }
}
