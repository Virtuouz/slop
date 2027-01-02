package io.github.virtuouz.slop.core.client.fx;

import io.github.virtuouz.slop.core.impl.fx.FloorClip.Point;
import io.github.virtuouz.slop.core.impl.fx.FloorClip.Rect;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Top faces touched by one layer. A stationary impact asks for each column only once. */
final class Ground {
    static final double LIFT = .006;

    record Face(Rect bounds, double y, BlockPos pos, BlockState state, boolean water) {}

    interface Painter {
        void paint(Face face, Point a, Point b, Point c, Point d);
    }

    private final Map<Long, List<Face>> columns = new HashMap<>();
    private ClientLevel world;
    private Vec3 origin;

    void begin(FxDraw d) {
        Vec3 at = d.at.at();
        if (!at.equals(origin) || world != d.world) {
            columns.clear();
            origin = at;
            world = d.world;
        }
    }

    @Nullable
    static Frame drop(ClientLevel world, Frame frame) {
        Vec3 at = frame.at();
        for (Face face : sample(world, Mth.floor(at.x), Mth.floor(at.z), at.y, 0.13)) {
            if (face.bounds.contains(at.x, at.z))
                return new Frame(new Vec3(at.x, face.y + LIFT, at.z), frame.turn());
        }
        return null;
    }

    private List<Face> column(int x, int z) {
        long key = ChunkPos.asLong(x, z);
        List<Face> faces = columns.get(key);
        if (faces == null) {
            faces = sample(world, x, z, origin.y, 1.01);
            columns.put(key, faces);
        }
        return faces;
    }

    /** A band on an unbroken plane can be drawn without clipping each sector per frame. */
    @Nullable
    Face plane(float radius) {
        Face plane = null;
        for (int x = Mth.floor(origin.x - radius); x < origin.x + radius; x++) {
            for (int z = Mth.floor(origin.z - radius); z < origin.z + radius; z++) {
                var faces = column(x, z);
                if (faces.size() != 1) return null;
                Face face = faces.getFirst();
                var b = face.bounds;
                if (b.x() != x
                        || b.z() != z
                        || b.endX() != x + 1
                        || b.endZ() != z + 1
                        || plane != null && plane.y != face.y) return null;
                plane = face;
            }
        }
        return plane;
    }

    void project(List<Point> polygon, Painter painter) {
        double minX = Double.POSITIVE_INFINITY, minZ = minX;
        double maxX = Double.NEGATIVE_INFINITY, maxZ = maxX;
        for (Point point : polygon) {
            minX = Math.min(minX, point.x());
            maxX = Math.max(maxX, point.x());
            minZ = Math.min(minZ, point.z());
            maxZ = Math.max(maxZ, point.z());
        }
        if (!(minX >= origin.x - 16
                && maxX <= origin.x + 16
                && minZ >= origin.z - 16
                && maxZ <= origin.z + 16)) return;
        for (int x = Mth.floor(minX); x < maxX; x++) {
            for (int z = Mth.floor(minZ); z < maxZ; z++) {
                for (Face face : column(x, z)) {
                    List<Point> clipped = face.bounds.clip(polygon);
                    for (int j = 1; j + 1 < clipped.size(); j += 2) {
                        painter.paint(
                                face,
                                clipped.getFirst(),
                                clipped.get(j),
                                clipped.get(j + 1),
                                clipped.get(Math.min(j + 2, clipped.size() - 1)));
                    }
                }
            }
        }
    }

    private static List<Face> sample(ClientLevel world, int x, int z, double y, double up) {
        List<Face> faces = new ArrayList<>();
        for (int h = Mth.floor(y + up); h >= Mth.floor(y - 3); h--) {
            BlockPos pos = new BlockPos(x, h, z);
            BlockState state = world.getBlockState(pos);
            if (state.isAir()) continue;
            var shape =
                    state.is(Blocks.SNOW)
                            ? state.getShape(world, pos)
                            : state.getCollisionShape(world, pos);
            List<Face> tops = new ArrayList<>();
            shape.forAllBoxes((a, b, c, d, e, f) ->
                    tops.add(
                            new Face(
                                    new Rect(x + a, z + c, x + d, z + f),
                                    pos.getY() + e,
                                    pos,
                                    state,
                                    false)));
            var fluid = state.getFluidState();
            if (fluid.is(FluidTags.WATER)) {
                tops.add(
                        new Face(
                                new Rect(x, z, x + 1, z + 1),
                                h + fluid.getHeight(world, pos),
                                pos,
                                state,
                                true));
            }
            tops.sort(Comparator.comparingDouble(Face::y).reversed());
            for (Face top : tops) {
                if (top.y > y + up || top.y < y - 3) continue;
                List<Rect> rest = List.of(top.bounds);
                for (Face above : faces) {
                    List<Rect> next = new ArrayList<>();
                    for (Rect part : rest) part.subtract(above.bounds, next);
                    rest = next;
                    if (rest.isEmpty()) break;
                }
                for (Rect part : rest) faces.add(new Face(part, top.y, pos, state, top.water));
                if (top.bounds.contains(x, z)
                        && top.bounds.endX() >= x + 1
                        && top.bounds.endZ() >= z + 1) return faces;
            }
        }
        return faces;
    }
}
