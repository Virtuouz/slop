package io.github.virtuouz.slop.weapons.client;

import static io.github.virtuouz.slop.weapons.client.SpellMesh.UP;

import io.github.virtuouz.slop.weapons.impl.SpellRelease;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Replay the blade's path in a plane through the victim, with its flat side visible. */
final class EchoBlade {
    private final List<BakedQuad> faces;
    private final List<Vec3> swing;
    private final double scale;
    private final Vec3 sweep;
    private final Vec3 forward;

    EchoBlade(SpellRelease cue, Entity owner) {
        Minecraft game = Minecraft.getInstance();
        var model = game.getItemRenderer().getModel(cue.weapon(), game.level, null, 0);
        faces = model.getQuads(null, null, RandomSource.create(0));
        scale = Math.clamp(model.getTransforms().thirdPersonRightHand.scale.x * 1.45, 0.85, 2.45);
        swing = HandTrace.swing(owner, cue);
        forward = cue.forward();
        Vec3 right = forward.cross(UP);
        double change = swing.isEmpty() ? 0 : swing.getLast().subtract(swing.getFirst()).dot(right);
        double hand = Math.abs(change) > 0.1 ? Math.signum(change) : cue.left() ? 1 : -1;
        sweep = right.scale(hand * 0.8).add(forward.scale(0.6));
    }

    private double angle(Vec3 blade) {
        return Math.atan2(blade.y, Math.max(0.1, blade.dot(forward)));
    }

    private Vec3 sample(double t) {
        if (swing.size() < 2) return forward;
        double sample = t * (swing.size() - 1);
        int index = (int) sample;
        return swing.get(index)
                .lerp(swing.get(Math.min(index + 1, swing.size() - 1)), sample - index);
    }

    void draw(SpellMesh mesh, Vec3 at, double relative) {
        Vec3 eye = mesh.camera.subtract(at);
        double distance = eye.horizontalDistance();
        if (distance < 0.35) return;
        Vec3 towards = eye.multiply(1, 0, 1).normalize();
        // Turn the flat of the ghost toward an observer looking down its length.
        Vec3 across = sweep.subtract(towards.scale(0.82 * sweep.dot(towards))).normalize();
        double broken = Math.clamp(relative / 5, 0, 1);
        double t = Math.clamp(1 + relative / 10, 0, 1);
        Vec3 pose = sample(t);
        Vec3 impact = sample(1);
        double tilt =
                Math.clamp(0.62 * (angle(pose) - angle(impact)) + 0.85 - 1.23 * t, -1.25, 1.28)
                        - broken * 0.63;
        Vec3 blade = across.scale(Math.cos(tilt)).add(UP.scale(Math.sin(tilt)));
        Vec3 back = UP.scale(Math.cos(tilt)).subtract(across.scale(Math.sin(tilt)));
        Vec3 normal = blade.cross(back);
        double arc = 1 - t * t;
        double span = Math.min(1, distance / 3);
        double cut = pose.subtract(impact).dot(sweep);
        Vec3 center =
                at.subtract(forward.scale(span * (0.16 + 0.52 * arc)))
                        .add(towards.scale(0.22 * span))
                        .add(sweep.scale(span * (0.25 * cut - 0.32 * arc + 0.65 * broken)))
                        .add(0, 0.68 * arc - 0.46 * broken * span, 0);
        double opacity = (1 - broken * broken) * 0.49;
        // Leave room for the enemy even at the end of a greatsword lunge.
        double unit = Math.min(scale, distance * (0.53 - 0.14 * arc)) * (1 - 0.35 * broken);
        if (distance < 1.5) {
            // At arm's length the victim's head can hide the whole wind-up. Cut across
            // the near shoulder and pass into the body as the blade breaks.
            double close = Math.min(1, (1.5 - distance) / 0.6);
            double depth = Math.max(0.18, distance - 0.43);
            Vec3 shoulder =
                    mesh.camera
                            .subtract(towards.scale(depth + broken * 0.35))
                            .add(across.scale((0.35 * arc - 0.12 - broken * 0.45) * depth))
                            .add(0, (0.40 * arc - 0.31 - broken * 0.55) * depth, 0);
            center = center.lerp(shoulder, close);
            unit += close * (Math.min(unit, depth * 0.60) - unit);
        }
        Vec3[] corners = new Vec3[4];
        double drift = broken * broken;
        Vec3[] pieces = new Vec3[2 * (3 + mesh.detail) + 1];
        for (int band = 0; band < pieces.length; band++) {
            pieces[band] =
                    center.add(back.scale(drift * Math.sin(band * 2.4) * 0.65 * span))
                            .add(blade.scale(drift * (band / (3.0 + mesh.detail) - 1) * span))
                            .add(0, drift * (0.7 + Math.cos(band * 1.8) * 0.5) * span, 0);
        }
        for (BakedQuad quad : faces) {
            int[] vertices = quad.getVertices();
            // Each diagonal band breaks away as a whole, including the sides of its pixels.
            int band = (int) ((coord(vertices, 0) + coord(vertices, 1)) * (3 + mesh.detail));
            band = Math.clamp(band, 0, pieces.length - 1);
            Vec3 origin = pieces[band];
            for (int i = 0; i < 4; i++) {
                int offset = i * vertices.length / 4;
                double x = coord(vertices, offset) - 0.5;
                double y = coord(vertices, offset + 1) - 0.5;
                double z = coord(vertices, offset + 2) - 0.5;
                corners[i] =
                        origin.add(blade.scale((x + y) * unit / Math.sqrt(2)))
                                .add(back.scale((y - x) * unit / Math.sqrt(2)))
                                .add(normal.scale(z * unit));
            }
            int rgb = quad.getTintIndex();
            int value = ((rgb >> 16 & 255) + 2 * (rgb >> 8 & 255) + (rgb & 255)) / 4;
            int color =
                    (80 + value * 2 / 3) << 16 | (124 + value / 2) << 8 | (175 + value * 80 / 255);
            mesh.quad(corners[0], corners[1], corners[2], corners[3], color, opacity);
        }
    }

    private static float coord(int[] vertices, int index) {
        return Float.intBitsToFloat(vertices[index]);
    }
}
