package io.github.virtuouz.slop.core.client.fx;

import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.core.impl.fx.FloorClip.Point;
import io.github.virtuouz.slop.core.impl.fx.RubblePlan;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.Vec3;

/** Lift the inside lip of each exposed face. The skirts hide the seam with the real floor. */
final class RubbleLayer implements GroundMark {
    private final RubblePlan plan;
    private final List<Tile> tiles = new ArrayList<>();
    private float retire = Float.POSITIVE_INFINITY;
    private Vec3 origin, left;
    private int allowance;

    int reserve(FxDraw d, int remaining) {
        allowance = Math.min(remaining, plan.pieces() >> d.level);
        if (allowance == 0) retire(d, true);
        return remaining - allowance;
    }

    RubbleLayer(RubblePlan plan) {
        this.plan = plan;
    }

    public void retire(FxDraw d, boolean now) {
        retire = Math.min(retire, d.in.get("age") + (now ? 0 : 6));
    }

    public boolean active(FxDraw d) {
        return d.in.get("age") < Math.min(retire, plan.duration());
    }

    private record Tile(
            Ground.Face face,
            double distance,
            double height,
            double priority,
            TextureAtlasSprite sprite,
            int tint,
            double push,
            Corner[] corners) {}

    private record Corner(double x, double z, double rise, float u, float v) {}

    private static Point corner(double x, double z) {
        return new Point(x, z, 0, 0, 0, 1);
    }

    private void sample(FxDraw d) {
        origin = d.at.at();
        left = d.at.point(1, 0, 0).subtract(origin);
        tiles.clear();
        Ground ground = new Ground();
        ground.begin(d);
        double r = Math.clamp(plan.radius().at(d.in), 0, 8);
        double x = origin.x, z = origin.z;
        ground.project(
                List.of(
                        corner(x - r, z - r),
                        corner(x + r, z - r),
                        corner(x + r, z + r),
                        corner(x - r, z + r)),
                (face, a, b, c, e) -> {
                    var bounds = face.bounds();
                    if (face.water()
                            || face.state().hasBlockEntity()
                            || !face.state().getFluidState().isEmpty()
                            || Math.abs(face.y() - origin.y) > 1.01) return;
                    double dx = (bounds.x() + bounds.endX()) * .5 - x;
                    double dz = (bounds.z() + bounds.endZ()) * .5 - z;
                    double distance = Math.hypot(dx, dz);
                    if (plan.throwSide() > 0 && Math.abs(dx * left.x + dz * left.z) > 1.38) return;
                    double noise = .5 + .5 * Math.sin(dx * 39.7 + dz * 17.1);
                    if (distance < plan.hollow() || distance > r * (.83 + .17 * noise)) return;
                    var game = Minecraft.getInstance();
                    var model = game.getBlockRenderer().getBlockModel(face.state());
                    var top =
                            model.getQuads(
                                    face.state(),
                                    net.minecraft.core.Direction.UP,
                                    net.minecraft.util.RandomSource.create(face.pos().asLong()));
                    var sprite =
                            top.isEmpty() ? model.getParticleIcon() : top.getFirst().getSprite();
                    int tint =
                            top.isEmpty() || !top.getFirst().isTinted()
                                    ? -1
                                    : game.getBlockColors()
                                            .getColor(
                                                    face.state(),
                                                    d.world,
                                                    face.pos(),
                                                    top.getFirst().getTintIndex());
                    tiles.add(
                            new Tile(
                                    face,
                                    distance,
                                    (.59 + .41 * noise) * (1 - .69 * distance / r),
                                    distance - .7 * noise,
                                    sprite,
                                    tint,
                                    plan.throwSide() * Math.signum(dx * left.x + dz * left.z),
                                    new Corner[8]));
                });
        tiles.sort(Comparator.comparingDouble(Tile::priority));
        if (tiles.size() > plan.pieces()) tiles.subList(plan.pieces(), tiles.size()).clear();
        for (Tile tile : tiles) {
            for (int i = 0; i < 8; i++) tile.corners[i] = corner(tile, i);
        }
    }

    public void draw(FxDraw d) {
        if (!active(d)) return;
        if (!d.at.at().equals(origin)) sample(d);
        float age = d.in.get("age");
        double lift = Math.clamp(plan.lift().at(d.in), 0, 1F) * Math.min(1, (retire - age) / 6);
        var out = d.buffers.getBuffer(RenderType.entityTranslucent(InventoryMenu.BLOCK_ATLAS));
        for (int i = 0; i < Math.min(tiles.size(), allowance); i++) {
            Tile t = tiles.get(i);
            var pos = t.face.pos();
            double h =
                    lift
                            * t.height
                            * plan.rise(
                                    age
                                            + (Math.max(0, age - 10) * .46 - 1.1)
                                                    * (t.distance - t.priority),
                                    t.distance);
            if (h < .007
                    || d.world.getBlockState(pos) != t.face.state()
                    || !d.world.getBlockState(pos.above()).isAir()) continue;
            int light = LevelRenderer.getLightColor(d.world, pos.above());
            // Keep the contact shadow inside the sampled surface, even on stair treads.
            if (d.level == 0) shadow(d, out, t, h, light);
            for (int j = 0; j < 4; j++) vertex(d, out, t, j, h, 1, light);
            for (int j = 0; j < 4; j++) {
                vertex(d, out, t, j, 0, .15, light);
                vertex(d, out, t, j + 1, 0, .15, light);
                vertex(d, out, t, j + 1, h, .56, light);
                vertex(d, out, t, j, h, .56, light);
            }
        }
    }

    private static void shadow(FxDraw d, VertexConsumer out, Tile t, double h, int light) {
        var b = t.face.bounds();
        int alpha = (int) (122 * Math.clamp(d.alpha * h * 5, 0, 1));
        for (int i = 0; i < 4; i++) {
            double x = (i & 2) == 0 ? b.x() : b.endX();
            double z = ((i + 1) & 2) == 0 ? b.z() : b.endZ();
            out.addVertex(
                            (float) (x - d.eye.x),
                            (float) (t.face.y() + .003 - d.eye.y),
                            (float) (z - d.eye.z))
                    .setColor(18, 22, 30, alpha)
                    .setUv(t.sprite.getU(.5F), t.sprite.getV(.5F))
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light)
                    .setNormal(0, 1, 0);
        }
        d.vertices += 4;
    }

    private Corner corner(Tile t, int i) {
        var b = t.face.bounds();
        // Leave the fissures exposed between neighbouring fragments.
        double inset = .12 + .09 * (1 - t.height) - (i >= 4 ? .065 : 0);
        double x = b.x() + (b.endX() - b.x()) * ((i & 2) == 0 ? inset : 1 - inset);
        double z = b.z() + (b.endZ() - b.z()) * (((i + 1) & 2) == 0 ? inset : 1 - inset);
        double slope = Math.clamp(t.distance - Math.hypot(x - origin.x, z - origin.z), -.7, .7);
        var pos = t.face.pos();
        return new Corner(
                x,
                z,
                1 + plan.tilt() * slope,
                t.sprite.getU((float) (x - pos.getX())),
                t.sprite.getV((float) (z - pos.getZ())));
    }

    private void vertex(
            FxDraw d, VertexConsumer out, Tile t, int i, double h, double shade, int light) {
        Corner point = t.corners[(i & 3) + (h == 0 ? 4 : 0)];
        double push = h * t.push;
        double y = t.face.y() + h * point.rise;
        out.addVertex(
                        (float) (point.x + push * left.x - d.eye.x),
                        (float) (y - d.eye.y),
                        (float) (point.z + push * left.z - d.eye.z))
                .setColor(
                        (int) ((t.tint >> 16 & 255) * shade),
                        (int) ((t.tint >> 8 & 255) * shade),
                        (int) ((t.tint & 255) * shade),
                        (int) (255 * Math.clamp(d.alpha, 0, 1)))
                .setUv(point.u, shade == 1 ? point.v : t.sprite.getV(h == 0 ? .8F : .25F))
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(0, 1, 0);
        d.vertices++;
    }
}
