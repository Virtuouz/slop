package io.github.virtuouz.slop.weapons.impl.look;

import io.github.virtuouz.slop.weapons.impl.look.WeaponGeometry.Box;
import io.github.virtuouz.slop.weapons.impl.look.WeaponGeometry.Part;
import io.github.virtuouz.slop.weapons.impl.look.WeaponGeometry.Whole;
import java.util.ArrayList;
import java.util.List;
import org.joml.Vector3f;

/** Bedrock box UV. Split faces at flush overlaps and light boundaries, never by color. */
public final class BoxMesh {
    public record Quad(Vector3f normal, List<Vertex> vertices, boolean glow) {}

    public record Vertex(Vector3f point, float u, float v) {}

    private final List<Quad> quads = new ArrayList<>();
    private final List<Box> boxes = new ArrayList<>();
    private final Part part;
    private final boolean solid;
    private final int[] mask;

    private BoxMesh(Whole whole, Part part) {
        this.part = part;
        // A resource pack may cut windows into the skin. Keep exact clipping in that case.
        solid = solid(whole.handle()) && solid(whole.head());
        mask = part.mask().map(WeaponLook.Image::argb).orElse(null);
        boxes.addAll(whole.handle().boxes());
        boxes.addAll(whole.head().boxes());
    }

    private static boolean solid(Part part) {
        var image = part.image();
        for (var box : part.boxes()) {
            int w = Math.round(box.high().x - box.low().x);
            int h = Math.round(box.high().y - box.low().y);
            int d = Math.round(box.high().z - box.low().z);
            for (int row = 0; row < d + h; row++) {
                int start = (box.v() + row) * image.width() + box.u() + (row < d ? d : 0);
                int end = start + 2 * (row < d ? w : w + d);
                for (int i = start; i < end; i++) if ((image.argb()[i] >>> 24) < 128) return false;
            }
        }
        return true;
    }

    public static List<Quad> of(Whole whole, Part part) {
        BoxMesh mesh = new BoxMesh(whole, part);
        for (Box box : part.boxes()) mesh.add(box);
        return List.copyOf(mesh.quads);
    }

    // Signed axes, numbered from one. U runs right, V runs down.
    private void add(Box box) {
        int w = Math.round(box.high().x - box.low().x), d = Math.round(box.high().z - box.low().z);
        face(box, 1, -3, -2, 0, d);
        face(box, -3, -1, -2, d, d);
        face(box, -1, 3, -2, d + w, d);
        face(box, 3, 1, -2, 2 * d + w, d);
        face(box, 2, -1, -3, d, 0);
        face(box, -2, -1, -3, d + w, 0);
    }

    private static int axis(int a) {
        return Math.abs(a) - 1;
    }

    private static float end(Box box, int a) {
        return (a > 0 ? box.high() : box.low()).get(axis(a));
    }

    private static float offset(Box box, int a, float p) {
        return Math.signum(a) * (p - end(box, -a));
    }

    private record Rect(float left, float top, float right, float bottom) {
        void subtract(Rect cut, List<Rect> out) {
            float l = Math.max(left, cut.left),
                    t = Math.max(top, cut.top),
                    r = Math.min(right, cut.right),
                    b = Math.min(bottom, cut.bottom);
            if (l >= r || t >= b) {
                out.add(this);
                return;
            }
            if (left < l) out.add(new Rect(left, top, l, bottom));
            if (right > r) out.add(new Rect(r, top, right, bottom));
            if (top < t) out.add(new Rect(l, top, r, t));
            if (bottom > b) out.add(new Rect(l, b, r, bottom));
        }
    }

    private void face(Box box, int n, int u, int v, int x, int y) {
        float plane = end(box, n);
        List<Rect> open =
                List.of(
                        new Rect(
                                0,
                                0,
                                Math.round(offset(box, u, end(box, u))),
                                Math.round(offset(box, v, end(box, v)))));
        var full = open;
        boolean flush = false;
        boolean earlier = true;
        for (Box other : boxes) {
            if (other == box) {
                earlier = false;
                continue;
            }
            // For flush outer faces the later box owns the shared patch.
            float beyond = (end(other, n) - plane) * Math.signum(n);
            if (beyond < 0
                    || (beyond == 0 && earlier)
                    || (end(other, -n) - plane) * Math.signum(n) > 0) continue;
            Rect cut =
                    new Rect(
                            offset(box, u, end(other, -u)),
                            offset(box, v, end(other, -v)),
                            offset(box, u, end(other, u)),
                            offset(box, v, end(other, v)));
            if (beyond == 0
                    && cut.left < full.getFirst().right
                    && cut.top < full.getFirst().bottom
                    && cut.right > 0
                    && cut.bottom > 0) flush = true;
            List<Rect> next = new ArrayList<>();
            for (Rect rect : open) rect.subtract(cut, next);
            if (next.isEmpty()) return;
            open = next;
        }
        Vector3f normal = new Vector3f().setComponent(axis(n), Math.signum(n));
        Vector3f origin =
                new Vector3f()
                        .setComponent(axis(n), plane)
                        .setComponent(axis(u), end(box, -u))
                        .setComponent(axis(v), end(box, -v));
        Face face =
                new Face(
                        normal,
                        origin,
                        new Vector3f().setComponent(axis(u), Math.signum(u)),
                        new Vector3f().setComponent(axis(v), Math.signum(v)),
                        box.u() + x,
                        box.v() + y);
        // A solid crossing this plane hides the extra area. Flush patches must still
        // be cut out so only one surface owns each pixel.
        for (Rect rect : flush || !solid ? open : full) emit(face, rect);
    }

    private record Face(
            Vector3f normal, Vector3f origin, Vector3f right, Vector3f down, int x, int y) {
        Vertex at(float u, float v, WeaponLook.Image image) {
            return new Vertex(
                    new Vector3f(origin).fma(u, right).fma(v, down),
                    (x + u) / image.width(),
                    (y + v) * image.width() / image.argb().length);
        }
    }

    private boolean lit(Face f, int u, int v) {
        return (mask[(v + f.y) * part.image().width() + u + f.x] >>> 24) >= 128;
    }

    private void emit(Face face, Rect r) {
        boolean glow = mask != null && lit(face, (int) r.left, (int) r.top);
        if (mask != null) {
            for (int v = (int) r.top; v < r.bottom; v++)
                for (int u = (int) r.left; u < r.right; u++) {
                    if (lit(face, u, v) == glow) continue;
                    // Bisect at texel boundaries to bound recursion even on a checkerboard.
                    if (v > r.top) {
                        int split = ((int) r.top + (int) Math.ceil(r.bottom)) / 2;
                        emit(face, new Rect(r.left, r.top, r.right, split));
                        emit(face, new Rect(r.left, split, r.right, r.bottom));
                    } else {
                        int split = ((int) r.left + (int) Math.ceil(r.right)) / 2;
                        emit(face, new Rect(r.left, r.top, split, r.bottom));
                        emit(face, new Rect(split, r.top, r.right, r.bottom));
                    }
                    return;
                }
        }
        var image = part.image();
        var corners =
                List.of(
                        face.at(r.left, r.top, image),
                        face.at(r.right, r.top, image),
                        face.at(r.right, r.bottom, image),
                        face.at(r.left, r.bottom, image));
        if (new Vector3f(face.right).cross(face.down).dot(face.normal) < 0)
            corners = corners.reversed();
        quads.add(new Quad(face.normal, corners, glow));
    }
}
