package io.github.virtuouz.slop.weapons.client;

import static io.github.virtuouz.slop.weapons.client.SpellMesh.UP;

import io.github.virtuouz.slop.core.client.look.Facets;
import io.github.virtuouz.slop.weapons.impl.SpellRelease;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** World-space releases. All movement is in game ticks, including when the server slows down. */
final class SpellVisuals {
    private static final List<SpellVisuals> ACTIVE = new ArrayList<>();
    private final ClientLevel level;
    private final SpellRelease cue;
    private final EchoBlade echo;
    private final long start;
    private Vec3 impact;

    private SpellVisuals(ClientLevel level, SpellRelease cue) {
        this.level = level;
        this.cue = cue;
        start = level.getGameTime();
        impact = cue.center();
        echo =
                cue.kind() == SpellRelease.Kind.ECHO
                        ? new EchoBlade(cue, level.getEntity(cue.owner()))
                        : null;
    }

    static void register() {
        ClientPlayNetworking.registerGlobalReceiver(
                SpellRelease.TYPE,
                (cue, context) -> {
                    var level = context.client().level;
                    if (level == null) return;
                    // Jaws that are still shut just hold on for longer.
                    if (cue.kind() == SpellRelease.Kind.BITE)
                        ACTIVE.removeIf(
                                v -> v.cue.kind() == cue.kind() && v.cue.target() == cue.target());
                    ACTIVE.add(new SpellVisuals(level, cue));
                });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ACTIVE.clear());
        ClientTickEvents.END_WORLD_TICK.register(level ->
                ACTIVE.removeIf(v ->
                        v.level != level
                                || level.getGameTime() - v.start
                                        >= v.cue.ticks() + (v.echo == null ? 0 : 5)));
        // Teeth are solid, so they go among the entities.
        WorldRenderEvents.AFTER_ENTITIES.register(context -> {
            Facets facets = null;
            float partial = context.tickCounter().getGameTimeDeltaPartialTick(false);
            for (SpellVisuals v : ACTIVE) {
                if (v.level != context.world() || v.cue.kind() != SpellRelease.Kind.BITE) continue;
                Entity victim = v.level.getEntity(v.cue.target());
                if (victim == null || !victim.isAlive()) continue;
                if (facets == null) facets = new Facets(context);
                double age = (v.level.getGameTime() - v.start) + (double) partial;
                JawBite.draw(facets, v.level, victim, age, v.cue.ticks(), partial);
            }
        });
        WorldRenderEvents.LAST.register(context -> {
            if (ACTIVE.stream().allMatch(v -> v.cue.kind() == SpellRelease.Kind.BITE)) return;
            float partial = context.tickCounter().getGameTimeDeltaPartialTick(false);
            try (SpellMesh mesh = new SpellMesh(context)) {
                for (SpellVisuals v : ACTIVE) {
                    if (v.level == context.world()) v.draw(mesh, partial);
                }
            }
        });
    }

    static boolean released(double x, double y, double z) {
        for (SpellVisuals visual : ACTIVE) {
            if (visual.cue.kind() == SpellRelease.Kind.LIGHT) {
                for (Vec3 point : visual.cue.points()) {
                    if (point.distanceToSqr(x, y, z) < 0.01) return true;
                }
            }
        }
        return false;
    }

    private void draw(SpellMesh mesh, float partial) {
        if (cue.kind() == SpellRelease.Kind.BITE) return;
        double age = (level.getGameTime() - start) + (double) partial;
        Entity victim = level.getEntity(cue.target());
        if (echo != null) {
            if (victim != null) {
                Vec3 at = victim.getPosition(partial).add(0, victim.getBbHeight() * 0.5, 0);
                echo.draw(mesh, at, age - cue.ticks());
            }
        } else if (cue.kind() == SpellRelease.Kind.LIGHT) {
            if (victim != null && age < 3) {
                impact = victim.getPosition(partial).add(0, victim.getBbHeight() * 0.5, 0);
            }
            light(mesh, age);
        } else {
            fire(mesh, age);
        }
    }

    private void light(SpellMesh mesh, double age) {
        Vec3 side = cue.forward().cross(UP);
        Vec3 hit = impact.subtract(cue.forward().scale(0.35));
        for (int i = 0; i < cue.points().size(); i++) {
            Vec3 from = cue.points().get(i);
            Vec3 outward =
                    side.scale(i < 2 ? -1 : 1).add(0, i % 2 == 0 ? -0.8 : 0.8, 0).normalize();
            double t = Math.min(1, age / 3);
            Vec3 way = hit.subtract(from).normalize();
            if (age < 3) {
                Vec3 at = from.lerp(hit, t).add(outward.scale(0.35 * Math.sin(t * Math.PI)));
                mesh.wake(from.lerp(at, 0.25), at, 0.048, 0xbb89ff, 0.86);
                mesh.crystal(
                        at,
                        UP.lerp(way, t).normalize(),
                        0.09 + 0.18 * t,
                        0.06,
                        0x8528ec,
                        0xf3ecff,
                        1);
            } else {
                double split = (age - 3) / 6;
                for (int j = 0; j < mesh.detail; j++) {
                    Vec3 path = outward.yRot(j * 1.1f).add(0, j == 1 ? 0.32 : -0.1, 0).normalize();
                    Vec3 at = hit.add(path.scale((0.88 - 0.13 * j) * Math.sqrt(split)));
                    mesh.wake(hit, at, 0.048, 0xa765ff, 0.85 * (1 - split));
                    mesh.crystal(
                            at,
                            path,
                            (0.35 - j * 0.07) * (1 - split),
                            0.075 * (1 - split),
                            0x8f50ef,
                            0xf2fbff,
                            1 - split * split);
                }
            }
        }
    }

    private void fire(SpellMesh mesh, double age) {
        Vec3 at = cue.center();
        Vec3 side = cue.forward().cross(UP);
        double fed = Math.sqrt(cue.fed());
        if (age < 3) {
            Vec3 plane = at.subtract(cue.forward().scale(0.46));
            for (int i = 0; i < 4; i++) {
                Vec3 arm = side.scale(i < 2 ? -1 : 1);
                Vec3 up = UP.scale(i % 2 == 0 ? -1 : 1);
                Vec3 edge = arm.scale(0.75).add(up);
                Vec3 middle = plane.add(edge.scale(0.12 + age * (0.05 + 0.09 * fed)));
                mesh.crystal(
                        middle,
                        arm.subtract(up).normalize(),
                        0.22 + 0.09 * fed,
                        0.065,
                        0xd52b11,
                        0xffefa4,
                        1);
            }
        }
        if (age < 1) return;
        int count = 2 + mesh.detail * 2 + (int) (fed * 4);
        double t = (age - 1) / 8;
        double travel = Math.sin(Math.min(1, t * 1.25) * Math.PI / 2);
        for (int i = 0; i < count + cue.points().size(); i++) {
            boolean struck = i >= count;
            Vec3 direction =
                    struck
                            ? cue.points().get(i - count).subtract(at).normalize()
                            : Vec3.directionFromRotation(
                                    i % 2 == 0 ? -19 : 11, 360f * i / count + 14);
            double fade = 1 - t * t * t;
            double size = Math.min(cue.radius() * travel * 0.6, (0.18 + 0.72 * fed) * fade);
            Vec3 end = at.add(direction.scale(cue.radius() * travel));
            Vec3 ridge = end.subtract(direction.scale(size));
            Vec3 wake = at.lerp(ridge, t * t);
            mesh.wake(wake, ridge, size * 0.36, 0xff390d, fade * 0.8);
            mesh.wake(wake, ridge, size * 0.08, 0xffbb54, fade);
            if (struck && t > 0.36) {
                // The split in the rune repeats briefly on each enemy caught by the burst.
                Vec3 point = cue.points().get(i - count);
                Vec3 front = mesh.camera.subtract(point).normalize();
                Vec3 mark = point.add(front.scale(0.42));
                Vec3 split = front.cross(UP).scale(0.18 * t);
                mesh.crystal(
                        mark.add(split),
                        UP.add(split).normalize(),
                        0.29 * fade,
                        0.055,
                        0xeb3512,
                        0xffda5e,
                        fade);
                mesh.crystal(
                        mark.subtract(split),
                        UP.subtract(split).normalize(),
                        0.29 * fade,
                        0.055,
                        0xeb3512,
                        0xffda5e,
                        fade);
            }
            mesh.crystal(
                    ridge,
                    direction,
                    size,
                    size * 0.18,
                    0xca2117,
                    struck ? 0xfff6ce : 0xffb029,
                    fade);
        }
    }
}
