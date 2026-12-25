package io.github.virtuouz.slop.bosses.client.beam;

import static io.github.virtuouz.slop.bosses.client.beam.Mesh.blend;
import static io.github.virtuouz.slop.bosses.client.beam.Mesh.color;

import com.mojang.blaze3d.systems.RenderSystem;
import io.github.virtuouz.slop.bosses.beam.BeamDefinition;
import io.github.virtuouz.slop.bosses.beam.BeamFootprint;
import java.util.Collection;
import java.util.function.ToDoubleFunction;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * Draws the beams: the warning on the ground, the light gathering, the line, the column and the
 * fire. Plain quads with small textures of its own. Nothing here flashes: all of it grows and
 * fades, and the game's setting against flashes dims it.
 */
final class BeamRenderer {
    static final float[] BLUE = {0.25F, 0.45F, 1F};
    static final float[] PINK = {1F, 0.35F, 0.82F};
    static final float[] WHITE = {1F, 1F, 1F};
    static final float[] PALE = {1F, 0.86F, 0.97F};
    static final float[] DARK = {0.16F, 0.0F, 0.22F};
    private static final float[] WARN = {1F, 0.16F, 0.62F};
    static final float[] VIOLET = {0.55F, 0.22F, 0.95F};

    static final float[] GOLD = {1F, 0.8F, 0.3F};

    private static final int SIDES = 16;
    private static final double PIECE = 4;

    private BeamRenderer() {}

    static void render(WorldRenderContext context, Collection<ClientBeam> beams) {
        BeamTextures.make();
        float partial = context.tickCounter().getGameTimeDeltaPartialTick(true);
        Mesh mesh = new Mesh(context.camera().getPosition(), context.gameRenderer().getDepthFar());
        var view = RenderSystem.getModelViewStack();
        view.pushMatrix();
        view.identity();
        view.mul(context.positionMatrix());
        RenderSystem.applyModelViewMatrix();
        RenderSystem.enableBlend();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        boolean soft = Minecraft.getInstance().options.hideLightningFlash().get();
        for (ClientBeam beam : beams) {
            if (beam.level == context.world()) {
                draw(mesh, beam, beam.age + partial, soft);
            }
        }
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        view.popMatrix();
        RenderSystem.applyModelViewMatrix();
    }

    private static void draw(Mesh mesh, ClientBeam beam, float age, boolean soft) {
        var clock = beam.clock;
        float column = age - clock.column();
        golden = beam.definition.colors() == BeamDefinition.Colors.GOLD;
        warning(mesh, beam, age, soft);
        boolean fromSky = beam.shape.sky().isPresent();
        if (fromSky && column > 0) {
            SkyBeamRenderer.cracks(mesh, beam, age, soft);
        }
        fire(mesh, beam, age, soft);
        Vec3 aim = beam.aim(age - beam.age);
        if (fromSky) {
            SkyBeamRenderer.draw(mesh, beam, age, aim, soft);
            return;
        }
        if (age >= clock.fire()) {
            return;
        }
        Vec3 start = beam.shape.start();
        Vec3 end = beam.shape.end(aim);
        double radius = beam.definition.radius();
        // Out of an opening it starts narrow, with a light no larger than lets the opening be seen.
        double mouth = beam.definition.sourceRadius().orElse(0.0);
        neck = mouth > 0 ? Math.min(1, mouth / radius) : Double.NaN;
        boolean narrow = mouth > 0;
        switch (beam.phase(age - beam.age)) {
            case CHARGE -> gathering(mesh, start, radius, mouth, age / clock.silence(), age, soft);
            case SILENCE -> held(mesh, start, narrow ? mouth : radius * 0.55, age, soft);
            case LINE -> {
                float share = (age - clock.line()) / 4;
                Vec3 reach = start.lerp(end, Math.min(1, share));
                tube(mesh, start, reach, 0.34, PINK, soft ? 0.5 : 0.75, age, true, 0);
                tube(mesh, start, reach, 0.14, WHITE, soft ? 0.8 : 1, age, false, 0);
                orb(mesh, start, narrow ? mouth * 0.6 : radius * 0.45, WHITE, PINK, age, soft);
            }
            case COLUMN -> {
                double open = radius * Math.min(1, (column + 1) / 4);
                // The light comes up over a moment, longer for who asked for no flashes.
                double light = Math.min(1, (column + 2) / (soft ? 16 : 4));
                column(mesh, start, end, open, light, age, soft);
                impact(mesh, beam, start, end, open, light, age);
                orb(
                        mesh,
                        start,
                        (narrow ? mouth * 0.55 : radius * 1.25) * Math.min(1, 0.5 + column / 8),
                        WHITE,
                        PINK,
                        age,
                        soft);
            }
            case FADE -> {
                double left = 1 - (age - clock.fade()) / Math.max(1, clock.fire() - clock.fade());
                column(mesh, start, end, radius * left * left, left * 0.8, age, soft);
                orb(mesh, start, (narrow ? mouth : radius * 1.25) * left, PALE, VIOLET, age, soft);
            }
            default -> {}
        }
    }

    // The column.

    private static void column(
            Mesh mesh, Vec3 start, Vec3 end, double radius, double light, float age, boolean soft) {
        double core = soft ? 0.72 : 1;
        float[] edge = golden ? VIOLET : BLUE;
        // Far sides first, then the heart, then the near sides: the shells lie around each other.
        shell(mesh, start, end, radius, edge, 0.85 * light, age * 0.02F, false);
        shell(mesh, start, end, radius * 0.82, PINK, 0.95 * light, age * 0.035F, false);
        solid(mesh, start, end, radius * 0.5, WHITE, core * light, age);
        tube(mesh, start, end, radius * 0.6, PALE, 0.9 * core * light, age, false, 1);
        shell(mesh, start, end, radius * 0.7, PALE, 0.6 * core * light, age * 0.05F, true);
        shell(mesh, start, end, radius * 0.84, PINK, 0.5 * light, age * 0.035F, true);
        shell(mesh, start, end, radius, edge, 0.55 * light, age * 0.02F, true);
        if (!soft) {
            tube(mesh, start, end, radius * 0.86, PINK, 0.3 * light, age * 1.3F, true, 3);
            tube(mesh, start, end, radius, edge, 0.22 * light, age * 0.7F, true, 2);
        }
        strands(mesh, start, end, radius, light * (soft ? 0.6 : 1), age);
        rings(mesh, start, end, radius, light * (soft ? 0.5 : 0.85), age);
    }

    /** The heart of the column, with nothing showing through it. */
    private static void solid(
            Mesh mesh, Vec3 start, Vec3 end, double radius, float[] rgb, double alpha, float age) {
        mesh.begin(BeamTextures.plain, false);
        sides(mesh, start, end, radius, rgb, alpha, age * 0.05F, 0, 0);
        mesh.end();
    }

    // Of the beam being drawn, as all drawing is on one thread.

    /** Its width at the start as a share of the full, or NaN. */
    private static double neck = Double.NaN;

    /** Whether it is violet and gold instead of blue. */
    private static boolean golden;

    /** How wide a part of the column is this far along, as a share of its radius. */
    private static double width(double along, double radius) {
        if (Double.isNaN(neck)) {
            return Math.min(1, 0.45 + along / 10);
        }
        double share = Math.min(1, along / Math.max(1, radius * 2.4));
        return neck + (1 - neck) * share;
    }

    /** Two directions across the line. */
    static Vec3[] across(Vec3 way) {
        Vec3 along = way.normalize();
        Vec3 side =
                Math.abs(along.y) > 0.99
                        ? new Vec3(1, 0, 0)
                        : along.cross(new Vec3(0, 1, 0)).normalize();
        return new Vec3[] {along, side, side.cross(along)};
    }

    private static void tube(
            Mesh mesh,
            Vec3 start,
            Vec3 end,
            double radius,
            float[] rgb,
            double alpha,
            float age,
            boolean glowing,
            int shift) {
        mesh.begin(BeamTextures.streaks, glowing);
        sides(mesh, start, end, radius, rgb, alpha, age * 0.05F, shift, 0);
        mesh.end();
    }

    /** One face of a tube only: those turned to the viewer, or those turned away. */
    private static void shell(
            Mesh mesh,
            Vec3 start,
            Vec3 end,
            double radius,
            float[] rgb,
            double alpha,
            float scroll,
            boolean near) {
        mesh.begin(BeamTextures.streaks, false);
        sides(mesh, start, end, radius, rgb, alpha, scroll, 0, near ? 1 : -1);
        mesh.end();
    }

    private static void sides(
            Mesh mesh,
            Vec3 start,
            Vec3 end,
            double radius,
            float[] rgb,
            double alpha,
            float scroll,
            int shift,
            int facing) {
        if (radius <= 0.01) {
            return;
        }
        Vec3 way = end.subtract(start);
        double length = way.length();
        Vec3[] axes = across(way);
        int pieces = (int) Math.ceil(length / PIECE);
        for (int side = 0; side < SIDES; side++) {
            double a = Math.PI * 2 * side / SIDES;
            double b = Math.PI * 2 * (side + 1) / SIDES;
            Vec3 one = axes[1].scale(Math.cos(a)).add(axes[2].scale(Math.sin(a)));
            Vec3 other = axes[1].scale(Math.cos(b)).add(axes[2].scale(Math.sin(b)));
            if (facing != 0) {
                Vec3 out = one.add(other).scale(0.5);
                // Seen from the nearest point of the line, is the camera outside this face?
                double along = Math.clamp(mesh.camera().subtract(start).dot(axes[0]), 0, length);
                Vec3 to = mesh.camera().subtract(start.add(axes[0].scale(along)));
                if (to.dot(out) > radius != facing > 0) {
                    continue;
                }
            }
            float u0 = (side + shift) / 4F;
            float u1 = (side + shift + 1) / 4F;
            for (int piece = 0; piece < pieces; piece++) {
                double s = length * piece / pieces;
                double t = length * (piece + 1) / pieces;
                // It starts narrow at the source and ends in thin air.
                double atS = radius * width(s, radius);
                double atT = radius * width(t, radius);
                int colorS = color(rgb, alpha * Math.min(1, (length - s) / 24));
                int colorT = color(rgb, alpha * Math.min(1, (length - t) / 24));
                Vec3 p = start.add(axes[0].scale(s));
                Vec3 q = start.add(axes[0].scale(t));
                float v = (float) (s / 24) - scroll;
                float w = (float) (t / 24) - scroll;
                mesh.vertex(p.add(one.scale(atS)), u0, v, colorS);
                mesh.vertex(q.add(one.scale(atT)), u0, w, colorT);
                mesh.vertex(q.add(other.scale(atT)), u1, w, colorT);
                mesh.vertex(p.add(other.scale(atS)), u1, v, colorS);
            }
        }
    }

    /** Ribbons of light wound round the column. */
    private static void strands(
            Mesh mesh, Vec3 start, Vec3 end, double radius, double light, float age) {
        if (radius <= 0.2) {
            return;
        }
        Vec3 way = end.subtract(start);
        double length = way.length();
        Vec3[] axes = across(way);
        mesh.begin(BeamTextures.plain, true);
        int pieces = (int) (length / 2);
        for (int strand = 0; strand < 3; strand++) {
            for (int piece = 0; piece < pieces; piece++) {
                Vec3[] corner = new Vec3[4];
                for (int end2 = 0; end2 < 2; end2++) {
                    double s = length * (piece + end2) / pieces;
                    double turn = s * 0.16 - age * 0.14 + strand * Math.PI * 2 / 3;
                    double wide = radius * width(s, radius);
                    Vec3 at = start.add(axes[0].scale(s));
                    for (int lip = 0; lip < 2; lip++) {
                        double angle = turn + lip * 0.13;
                        corner[end2 * 2 + lip] =
                                at.add(axes[1].scale(Math.cos(angle) * wide))
                                        .add(axes[2].scale(Math.sin(angle) * wide));
                    }
                }
                int shade =
                        color(
                                golden && strand == 0 ? GOLD : PALE,
                                0.4 * light * Math.min(1, (length - length * piece / pieces) / 24));
                mesh.vertex(corner[0], 0, 0, shade);
                mesh.vertex(corner[1], 0, 0, shade);
                mesh.vertex(corner[3], 0, 0, shade);
                mesh.vertex(corner[2], 0, 0, shade);
            }
        }
        mesh.end();
    }

    /** Bands of light that run outward, which gives the column its speed. */
    private static void rings(
            Mesh mesh, Vec3 start, Vec3 end, double radius, double light, float age) {
        if (radius <= 0.2) {
            return;
        }
        Vec3 way = end.subtract(start);
        double length = way.length();
        Vec3[] axes = across(way);
        mesh.begin(BeamTextures.plain, true);
        for (double s = (age * 1.1) % 22; s < length - 4; s += 22) {
            double wide = radius * width(s, radius);
            double fade = light * Math.min(1, (length - s) / 24) * Math.min(1, s / 8);
            for (int side = 0; side < SIDES; side++) {
                double a = Math.PI * 2 * side / SIDES;
                double b = Math.PI * 2 * (side + 1) / SIDES;
                Vec3 one = axes[1].scale(Math.cos(a)).add(axes[2].scale(Math.sin(a)));
                Vec3 other = axes[1].scale(Math.cos(b)).add(axes[2].scale(Math.sin(b)));
                Vec3 p = start.add(axes[0].scale(s));
                Vec3 q = start.add(axes[0].scale(s + 2.4));
                int shade = color(PINK, 0.4 * fade);
                mesh.vertex(p.add(one.scale(wide)), 0, 0, shade);
                mesh.vertex(q.add(one.scale(wide)), 0, 0, shade);
                mesh.vertex(q.add(other.scale(wide)), 0, 0, shade);
                mesh.vertex(p.add(other.scale(wide)), 0, 0, shade);
            }
        }
        mesh.end();
    }

    /** Where the column goes into the ground, light and sparks. */
    private static void impact(
            Mesh mesh,
            ClientBeam beam,
            Vec3 start,
            Vec3 end,
            double radius,
            double light,
            float age) {
        // From a little way out, so that whoever the light comes from doesn't count.
        Vec3 from = start.add(end.subtract(start).normalize().scale(beam.definition.radius()));
        var hit =
                beam.level.clip(
                        new ClipContext(
                                from,
                                end,
                                ClipContext.Block.COLLIDER,
                                ClipContext.Fluid.ANY,
                                CollisionContext.empty()));
        if (hit.getType() == HitResult.Type.MISS) {
            return;
        }
        Vec3 at = hit.getLocation();
        mesh.begin(BeamTextures.glow(), true);
        flat(mesh, at.add(0, 0.25, 0), radius * 1.6, color(PINK, 0.8 * light));
        flat(mesh, at.add(0, 0.3, 0), radius * 0.9, color(WHITE, 0.8 * light));
        mesh.end();
        mesh.begin(BeamTextures.plain, true);
        for (int i = 0; i < 70; i++) {
            double life = (age * (0.03 + 0.02 * random(i, 1)) + random(i, 2)) % 1;
            double turn = random(i, 3) * Math.PI * 2;
            double out = radius * (0.7 + 1.1 * life);
            Vec3 spark =
                    at.add(
                            Math.cos(turn) * out,
                            life * (3 + 9 * random(i, 4)),
                            Math.sin(turn) * out);
            billboard(
                    mesh,
                    spark,
                    0.28 * (1 - life),
                    color(
                            i % 3 == 0 ? WHITE : golden && i % 3 == 1 ? GOLD : PINK,
                            light * (1 - life)));
        }
        mesh.end();
    }

    // Before the column.

    /** Blue or violet, then pink, then white: motes fall into a light that grows. */
    private static void gathering(
            Mesh mesh,
            Vec3 start,
            double radius,
            double mouth,
            double share,
            float age,
            boolean soft) {
        float[] rgb =
                share < 0.5
                        ? blend(golden ? VIOLET : BLUE, PINK, share * 2 - 0.2)
                        : blend(PINK, WHITE, share * 2 - 1.1);
        double grown = 0.25 + 0.75 * share;
        double size = mouth > 0 ? mouth * (0.1 + 0.75 * share * share) : radius * 1.25 * grown;
        orb(mesh, start, size, blend(rgb, WHITE, 0.45), rgb, age, soft);
        // Motes fall in from as far as the light asks for.
        double reach = mouth > 0 ? mouth * 2 : radius;
        mesh.begin(BeamTextures.plain, true);
        int motes = (int) (90 + 170 * share);
        for (int i = 0; i < motes; i++) {
            double speed = 0.016 + 0.014 * random(i, 1);
            double life = (age * speed + random(i, 2)) % 1;
            Vec3 way = direction(i);
            double away = reach * (1.1 + 3.6 * (1 - life * life));
            Vec3 head = start.add(way.scale(away));
            Vec3 tail = start.add(way.scale(away + 0.6 + 2.2 * life));
            double thick = (0.2 + 0.2 * random(i, 3)) * (mouth > 0 ? 0.6 : 1);
            streak(mesh, head, tail, thick, color(golden && i % 4 == 0 ? GOLD : rgb, life * 1.6));
        }
        mesh.end();
    }

    /** The silence: nothing moves any more but one small, hard point. */
    private static void held(Mesh mesh, Vec3 start, double size, float age, boolean soft) {
        orb(mesh, start, size, WHITE, PALE, age, soft);
    }

    private static void orb(
            Mesh mesh,
            Vec3 at,
            double size,
            float[] heart,
            float[] around,
            float age,
            boolean soft) {
        if (size <= 0.05) {
            return;
        }
        double breathe = 1 + 0.04 * Math.sin(age * 0.25);
        mesh.begin(BeamTextures.glow(), false);
        billboard(mesh, at, size * 1.5 * breathe, color(around, 0.85));
        billboard(mesh, at, size * breathe, color(heart, soft ? 0.75 : 1));
        mesh.end();
        mesh.begin(BeamTextures.glow(), true);
        billboard(mesh, at, size * (soft ? 1.8 : 2.6), color(around, soft ? 0.2 : 0.4));
        mesh.end();
        // Four long rays, turning slowly.
        mesh.begin(BeamTextures.plain, true);
        Vec3[] axes = across(at.subtract(mesh.camera()));
        for (int i = 0; i < 4; i++) {
            double turn = age * 0.01 + i * Math.PI / 2 + 0.3;
            Vec3 way = axes[1].scale(Math.cos(turn)).add(axes[2].scale(Math.sin(turn)));
            streak(
                    mesh,
                    at,
                    at.add(way.scale(size * (soft ? 2.2 : 3.4))),
                    size * 0.12,
                    color(heart, 0.7));
        }
        mesh.end();
    }

    // On the ground.

    private static void warning(Mesh mesh, ClientBeam beam, float age, boolean soft) {
        var clock = beam.clock;
        if (age >= clock.fade() || beam.warning.isEmpty()) {
            return;
        }
        float column = age - clock.column();
        // It comes up over half a second and grows stronger until the beam comes.
        double shown = Math.min(1, age / 10);
        double near = Math.clamp(age / Math.max(1, clock.column()), 0, 1);
        double strength = shown * (0.75 + 0.25 * near) * (1 + 0.08 * Math.sin(age * 0.15));
        float scroll = age * 0.012F;

        // Light runs through the marked ground toward where the sweep begins, or toward the source
        // for a beam that doesn't sweep. It stands still for who asked for no flashes.
        Vec3 source = beam.shape.start();
        ToDoubleFunction<BeamFootprint.Cell> band =
                cell -> {
                    if (soft) {
                        return 0.3;
                    }
                    double along =
                            cell.first()
                                    + Math.hypot(
                                                    cell.x() + 0.5 - source.x,
                                                    cell.z() + 0.5 - source.z)
                                            * 0.6;
                    double wave = 0.5 + 0.5 * Math.sin((along + age * 0.8) * Math.PI * 2 / 18);
                    return wave * wave * wave;
                };

        mesh.begin(BeamTextures.plain, false);
        int dark = color(DARK, 0.68 * strength);
        for (GroundPiece piece : beam.warning) {
            if (piece.cell().last() >= column - 1) {
                fill(mesh, piece, 0.02, 0, dark);
            }
        }
        mesh.end();

        mesh.begin(BeamTextures.hatch, false);
        for (GroundPiece piece : beam.warning) {
            var cell = piece.cell();
            if (cell.last() < column - 1) {
                continue;
            }
            double lit = band.applyAsDouble(cell);
            float[] rgb = blend(blend(VIOLET, WARN, Math.min(1, lit * 2)), PALE, lit * lit);
            fill(mesh, piece, 0.03, scroll, color(rgb, (0.85 + 0.15 * lit) * strength));
        }
        mesh.end();

        if (beam.shape.sky().isPresent()) {
            SkyBeamRenderer.ground(mesh, beam, age, soft);
        }

        mesh.begin(BeamTextures.plain, false);
        int gold = color(GOLD, shown);
        int white = color(WHITE, shown);
        int low = color(WARN, 0.85 * strength);
        int high = color(VIOLET, 0);
        for (GroundPiece piece : beam.warning) {
            var cell = piece.cell();
            if (cell.last() < column - 1) {
                continue;
            }
            float[] e = piece.edges();
            for (int i = 0; i < e.length; i += 6) {
                double ax = cell.x() + e[i];
                double az = cell.z() + e[i + 1];
                double bx = cell.x() + e[i + 2];
                double bz = cell.z() + e[i + 3];
                double wx = e[i + 4];
                double wz = e[i + 5];
                double y = cell.y() + 0.045;
                // A broad gold border with a white line outermost.
                strip(mesh, ax, az, bx, bz, y, wx * 0.36, wz * 0.36, gold);
                strip(mesh, ax, az, bx, bz, y + 0.005, wx * 0.12, wz * 0.12, white);
                // A curtain along the border, to be seen from the side and from within.
                mesh.vertex(ax, y, az, 0, 0, gold);
                mesh.vertex(bx, y, bz, 0, 0, gold);
                mesh.vertex(bx, y + 0.45, bz, 0, 0, low);
                mesh.vertex(ax, y + 0.45, az, 0, 0, low);
                mesh.vertex(ax, y + 0.45, az, 0, 0, low);
                mesh.vertex(bx, y + 0.45, bz, 0, 0, low);
                mesh.vertex(bx, y + 2.4, bz, 0, 0, high);
                mesh.vertex(ax, y + 2.4, az, 0, 0, high);
            }
        }
        mesh.end();

        // Posts of light stand all over the marked ground, so that who stands in it sees them
        // around at the height of the eyes.
        mesh.begin(BeamTextures.plain, false);
        for (GroundPiece piece : beam.warning) {
            var cell = piece.cell();
            if (cell.last() < column - 1
                    || Math.floorMod(cell.x(), 3) != 0
                    || Math.floorMod(cell.z(), 3) != 0
                    || !cell.marks(cell.x() + 0.5, cell.z() + 0.5)) {
                continue;
            }
            double lit = band.applyAsDouble(cell);
            Vec3 foot = new Vec3(cell.x() + 0.5, cell.y(), cell.z() + 0.5);
            Vec3 side =
                    foot.subtract(mesh.camera())
                            .cross(new Vec3(0, 1, 0))
                            .normalize()
                            .scale(0.07 + 0.05 * lit);
            Vec3 top = foot.add(0, 1.7 + 1.1 * lit, 0);
            int bottom = color(blend(WARN, WHITE, lit), (0.75 + 0.25 * lit) * strength);
            mesh.vertex(foot.subtract(side), 0, 0, bottom);
            mesh.vertex(foot.add(side), 0, 0, bottom);
            mesh.vertex(top.add(side), 0, 0, high);
            mesh.vertex(top.subtract(side), 0, 0, high);
        }
        mesh.end();

        // Sparks rise from the marked ground, more of them the nearer the beam is.
        mesh.begin(BeamTextures.plain, true);
        for (GroundPiece piece : beam.warning) {
            var cell = piece.cell();
            int seed = cell.x() * 31 + cell.z() * 17;
            if (cell.last() < column - 1 || random(seed, 1) > 0.1 + 0.2 * near) {
                continue;
            }
            double life = (age * 0.025 + random(seed, 2)) % 1;
            double x = cell.x() + 0.2 + 0.6 * random(seed, 3);
            double z = cell.z() + 0.2 + 0.6 * random(seed, 4);
            if (cell.marks(x, z)) {
                double y = cell.y() + 2.6 * life;
                streak(
                        mesh,
                        new Vec3(x, y, z),
                        new Vec3(x, y + 0.35, z),
                        0.09,
                        color(PALE, shown * (1 - life)));
            }
        }
        mesh.end();
    }

    /** A flat strip inward from a border. */
    private static void strip(
            Mesh mesh,
            double ax,
            double az,
            double bx,
            double bz,
            double y,
            double wx,
            double wz,
            int color) {
        mesh.vertex(ax, y, az, 0, 0, color);
        mesh.vertex(bx, y, bz, 0, 0, color);
        mesh.vertex(bx + wx, y, bz + wz, 0, 0, color);
        mesh.vertex(ax + wx, y, az + wz, 0, 0, color);
    }

    static void fill(Mesh mesh, GroundPiece piece, double lift, float scroll, int color) {
        var cell = piece.cell();
        float[] q = piece.quads();
        double y = cell.y() + lift;
        for (int i = 0; i < q.length; i += 2) {
            double x = cell.x() + q[i];
            double z = cell.z() + q[i + 1];
            // One bar in two blocks, the same over every block's edge.
            float u = (Math.floorMod(cell.x(), 64) + q[i]) / 2 + scroll;
            float v = (Math.floorMod(cell.z(), 64) + q[i + 1]) / 2;
            mesh.vertex(x, y, z, u, v, color);
        }
    }

    private static void fire(Mesh mesh, ClientBeam beam, float age, boolean soft) {
        var clock = beam.clock;
        var timing = beam.definition.timing();
        double delay = timing.fireDelay() * 20;
        double lasts = timing.fire() * 20;
        float since = (float) (age - clock.column() - delay);
        if (since < 0 || lasts <= 0 || beam.burning.isEmpty()) {
            return;
        }
        mesh.begin(BeamTextures.plain, false);
        for (GroundPiece piece : beam.burning.values()) {
            double burnt = since - piece.cell().first();
            if (burnt >= 0 && burnt < lasts) {
                fill(mesh, piece, 0.025, 0, color(DARK, 0.45 * Math.min(1, (lasts - burnt) / 30)));
            }
        }
        mesh.end();
        float[] third = golden ? GOLD : BLUE;
        double few = golden ? 0.16 : 0.3;
        for (boolean glowing : new boolean[] {false, true}) {
            if (glowing && soft) {
                continue;
            }
            mesh.begin(BeamTextures.flame, glowing);
            for (GroundPiece piece : beam.burning.values()) {
                var cell = piece.cell();
                double burnt = since - cell.first();
                if (burnt < 0 || burnt >= lasts) {
                    continue;
                }
                int seed = cell.x() * 73856093 ^ cell.z() * 19349663;
                // Not every spot, so that it reads as fire and not as a carpet.
                if (random(seed, 7) < 0.42) {
                    continue;
                }
                double x = cell.x() + 0.15 + 0.7 * random(seed, 1);
                double z = cell.z() + 0.15 + 0.7 * random(seed, 2);
                if (!cell.marks(x, z)) {
                    continue;
                }
                double grown = Math.min(1, burnt / 8) * Math.min(1, (lasts - burnt) / 30);
                // Some tongues leap high above the rest.
                double leap = random(seed, 3);
                double tall = (0.6 + 2.2 * leap * leap * leap) * grown;
                double wide = 0.55 * (0.5 + 0.5 * grown);
                int frame = (int) (age / 3 + random(seed, 4) * 8) % BeamTextures.FLAMES;
                float top = (float) frame / BeamTextures.FLAMES;
                float bottom = (frame + 1F) / BeamTextures.FLAMES;
                double hue = random(seed, 8);
                float[] rgb = hue < few ? third : hue < 0.65 ? PINK : VIOLET;
                int shade = color(glowing ? PALE : rgb, (glowing ? 0.3 : 0.92) * grown);
                double size = glowing ? 0.5 : 1;
                for (int cross = 0; cross < 2; cross++) {
                    double dx = wide * size;
                    double dz = (cross == 0 ? wide : -wide) * size;
                    double y = cell.y() + 0.03;
                    double peak = y + tall * size;
                    mesh.vertex(x - dx, y, z - dz, 0, bottom, shade);
                    mesh.vertex(x + dx, y, z + dz, 1, bottom, shade);
                    mesh.vertex(x + dx, peak, z + dz, 1, top, shade);
                    mesh.vertex(x - dx, peak, z - dz, 0, top, shade);
                }
            }
            mesh.end();
        }
    }

    // Shapes.

    private static void flat(Mesh mesh, Vec3 at, double size, int color) {
        mesh.vertex(at.add(-size, 0, -size), 0, 0, color);
        mesh.vertex(at.add(-size, 0, size), 0, 1, color);
        mesh.vertex(at.add(size, 0, size), 1, 1, color);
        mesh.vertex(at.add(size, 0, -size), 1, 0, color);
    }

    static void billboard(Mesh mesh, Vec3 at, double size, int color) {
        Vec3[] axes = across(at.subtract(mesh.camera()));
        Vec3 right = axes[1].scale(size);
        Vec3 up = axes[2].scale(size);
        mesh.vertex(at.subtract(right).subtract(up), 0, 0, color);
        mesh.vertex(at.subtract(right).add(up), 0, 1, color);
        mesh.vertex(at.add(right).add(up), 1, 1, color);
        mesh.vertex(at.add(right).subtract(up), 1, 0, color);
    }

    /** A thin strip from a point to another, turned to the viewer. */
    static void streak(Mesh mesh, Vec3 head, Vec3 tail, double width, int color) {
        Vec3 side = tail.subtract(head).cross(head.subtract(mesh.camera()));
        if (side.lengthSqr() < 1e-8) {
            return;
        }
        side = side.normalize().scale(width / 2);
        int faint = color & 0xFFFFFF;
        mesh.vertex(head.add(side), 0, 0, color);
        mesh.vertex(head.subtract(side), 0, 0, color);
        mesh.vertex(tail.subtract(side), 0, 0, faint);
        mesh.vertex(tail.add(side), 0, 0, faint);
    }

    /** The same number from 0 to 1 for the same things. */
    static double random(int of, int which) {
        int h = of * 0x27d4eb2d + which * 0x165667b1;
        h ^= h >>> 15;
        h *= 0x2c1b3c6d;
        h ^= h >>> 13;
        return (h >>> 1) / (double) Integer.MAX_VALUE;
    }

    private static Vec3 direction(int i) {
        double up = random(i, 5) * 2 - 1;
        double turn = random(i, 6) * Math.PI * 2;
        double flat = Math.sqrt(1 - up * up);
        return new Vec3(Math.cos(turn) * flat, up, Math.sin(turn) * flat);
    }
}
