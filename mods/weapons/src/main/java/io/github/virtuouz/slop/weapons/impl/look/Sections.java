package io.github.virtuouz.slop.weapons.impl.look;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;
import org.joml.Vector3f;

/** Cut axis-aligned box faces at common Y stations before bending. */
public final class Sections {
    private Sections() {}

    public static List<BoxMesh.Quad> map(
            BoxMesh.Quad face, float[] seams, UnaryOperator<Vector3f> warp) {
        var v = face.vertices();
        int i = v.get(0).point().y == v.get(1).point().y ? 1 : 0;
        var a = v.get(i);
        var b = v.get(i + 1);
        var c = v.get(i + 2);
        var d = v.get((i + 3) % 4);
        var out = new ArrayList<BoxMesh.Quad>();
        float span = b.point().y - a.point().y;
        var left = a;
        var right = d;
        if (span != 0)
            for (int j = 0; j < seams.length; j++) {
                float y = seams[span > 0 ? j : seams.length - 1 - j];
                float f = (y - a.point().y) / span;
                if (f <= 0 || f >= 1) continue;
                var l = mix(a, b, f, y);
                var r = mix(d, c, f, y);
                out.add(part(left, l, r, right, face, warp));
                left = l;
                right = r;
            }
        out.add(part(left, b, c, right, face, warp));
        return out;
    }

    private static BoxMesh.Vertex mix(BoxMesh.Vertex a, BoxMesh.Vertex b, float f, float y) {
        var p = new Vector3f(a.point()).lerp(b.point(), f);
        p.y = y;
        return new BoxMesh.Vertex(p, a.u() + f * (b.u() - a.u()), a.v() + f * (b.v() - a.v()));
    }

    private static BoxMesh.Quad part(
            BoxMesh.Vertex a,
            BoxMesh.Vertex b,
            BoxMesh.Vertex c,
            BoxMesh.Vertex d,
            BoxMesh.Quad source,
            UnaryOperator<Vector3f> warp) {
        var points =
                List.of(a, b, c, d).stream()
                        .map(v ->
                                new BoxMesh.Vertex(
                                        warp.apply(new Vector3f(v.point())), v.u(), v.v()))
                        .toList();
        var origin = points.getFirst().point();
        var normal =
                new Vector3f(points.get(1).point())
                        .sub(origin)
                        .cross(new Vector3f(points.get(3).point()).sub(origin))
                        .normalize();
        if (normal.dot(source.normal()) < 0) normal.negate();
        return new BoxMesh.Quad(normal, points, source.glow());
    }
}
