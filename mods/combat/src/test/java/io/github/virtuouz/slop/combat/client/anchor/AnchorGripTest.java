package io.github.virtuouz.slop.combat.client.anchor;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.combat.client.pose.GloveEnd;
import java.lang.reflect.Proxy;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

final class AnchorGripTest {
    @Test
    void secondWindupKeepsLinksInFrontOfTheBar() {
        Vector3f vertex = new Vector3f();
        var out =
                (VertexConsumer)
                        Proxy.newProxyInstance(
                                VertexConsumer.class.getClassLoader(),
                                new Class<?>[] {VertexConsumer.class},
                                (proxy, method, args) -> {
                                    vertex.set((float) args[0], (float) args[1], (float) args[2]);
                                    return proxy;
                                });
        var grip = new GloveEnd(out, new Vector3f(0, 1, 0), new Vector3f(0, -1, 0));
        grip.addVertex(.07f, 1.74f, 0);
        assertEquals(new Vector3f(.07f, 1, 0), vertex);
        grip.addVertex(.07f, -.28f, 0);
        assertEquals(new Vector3f(.07f, -.28f, 0), vertex);
    }
}
