package io.github.virtuouz.slop.combat.client.effect;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class ChainSpanTest {
    @Test
    void contactBendsTheLinksButKeepsBothRenderedSockets() {
        var vertices = new ArrayList<Vec3>();
        var out =
                new VertexConsumer() {
                    public VertexConsumer addVertex(float x, float y, float z) {
                        vertices.add(new Vec3(x, y, z));
                        return this;
                    }

                    public VertexConsumer setColor(int r, int g, int b, int a) {
                        return this;
                    }

                    public VertexConsumer setUv(float u, float v) {
                        return this;
                    }

                    public VertexConsumer setUv1(int u, int v) {
                        return this;
                    }

                    public VertexConsumer setUv2(int u, int v) {
                        return this;
                    }

                    public VertexConsumer setNormal(float x, float y, float z) {
                        return this;
                    }
                };
        var hand = new Vec3(1, 2, 3);
        var eye = new Vec3(3, 2, 3);
        Chains.span(out, new PoseStack().last(), hand, eye, 2, .5, new Vec3(0, .4, 0));
        assertEquals(20 * 12, vertices.size());
        assertEquals(.009, vertices.getFirst().distanceTo(hand), 1e-6);
        assertEquals(.009, vertices.get(19 * 12 + 5).distanceTo(eye), 1e-6);
        assertEquals(2.4, vertices.get(10 * 12).y, .01);
    }
}
