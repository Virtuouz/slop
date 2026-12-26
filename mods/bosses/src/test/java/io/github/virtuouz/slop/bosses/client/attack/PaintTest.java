package io.github.virtuouz.slop.bosses.client.attack;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PaintTest {
    /** As the game does it: only the last kind that was asked for can be drawn with. */
    private static final class Buffers implements MultiBufferSource {
        final Map<RenderType, Integer> corners = new HashMap<>();
        int changes;
        private Sheet open;

        @Override
        public VertexConsumer getBuffer(RenderType type) {
            if (open == null || open.type != type) {
                changes++;
                if (open != null) {
                    open.ended = true;
                }
                open = new Sheet(type);
            }
            return open;
        }

        private final class Sheet implements VertexConsumer {
            final RenderType type;
            boolean ended;

            Sheet(RenderType type) {
                this.type = type;
            }

            @Override
            public VertexConsumer addVertex(float x, float y, float z) {
                assertFalse(ended, "drawn with a brush that the game has ended");
                corners.merge(type, 1, Integer::sum);
                return this;
            }

            @Override
            public VertexConsumer setColor(int red, int green, int blue, int alpha) {
                return this;
            }

            @Override
            public VertexConsumer setUv(float u, float v) {
                return this;
            }

            @Override
            public VertexConsumer setUv1(int u, int v) {
                return this;
            }

            @Override
            public VertexConsumer setUv2(int u, int v) {
                return this;
            }

            @Override
            public VertexConsumer setNormal(float x, float y, float z) {
                return this;
            }
        }
    }

    @BeforeAll
    static void start() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static Paint paint(Buffers buffers) {
        return new Paint(buffers, new PoseStack().last(), null, Vec3.ZERO, new Vec3(0, 2, 8));
    }

    @Test
    void severalBrushesCanBeUsedInTurn() {
        Buffers buffers = new Buffers();
        Paint paint = paint(buffers);
        Paint.Brush body = paint.covering("one");
        Paint.Brush light = paint.glowing("two");
        for (int i = 0; i < 3; i++) {
            body.sprite(Vec3.ZERO, 1, -1);
            light.sprite(Vec3.ZERO, 1, -1);
        }
        assertEquals(6, buffers.changes);
        // Light is drawn from both sides.
        assertEquals(3 * 4 + 3 * 8, buffers.corners.values().stream().mapToInt(n -> n).sum());
    }

    @Test
    void oneAfterTheOtherChangesOnce() {
        Buffers buffers = new Buffers();
        Paint paint = paint(buffers);
        for (String picture : new String[] {"one", "two"}) {
            for (int i = 0; i < 50; i++) {
                paint.covering(picture).sprite(Vec3.ZERO, 1, -1);
            }
        }
        assertEquals(2, buffers.changes);
    }
}
