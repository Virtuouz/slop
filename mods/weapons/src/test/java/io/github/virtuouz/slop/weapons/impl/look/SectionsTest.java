package io.github.virtuouz.slop.weapons.impl.look;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class SectionsTest {
    private BoxMesh.Vertex v(int x, int y) {
        return new BoxMesh.Vertex(new Vector3f(x, y, 0), x, y / 8f);
    }

    @Test
    void continuousTextureAndEdgesThroughABend() {
        var face =
                new BoxMesh.Quad(
                        new Vector3f(0, 0, 1), List.of(v(0, 0), v(1, 0), v(1, 8), v(0, 8)), true);
        var parts =
                Sections.map(
                        face,
                        new float[] {0, 1, 2, 3, 4, 5, 6, 7, 8},
                        p -> p.add(0, 0, p.y * (8 - p.y) / 10));
        assertEquals(8, parts.size());
        for (int i = 1; i < 8; i++) {
            var prev = parts.get(i - 1).vertices();
            var next = parts.get(i).vertices();
            assertEquals(prev.get(1), next.get(0));
            assertEquals(prev.get(2), next.get(3));
            assertEquals(i / 8f, next.get(0).v());
            assertTrue(parts.get(i).glow());
        }
        assertEquals(1.6f, parts.get(4).vertices().get(0).point().z);
        assertEquals(new Vector3f(1, 8, 0), face.vertices().get(2).point());
    }
}
