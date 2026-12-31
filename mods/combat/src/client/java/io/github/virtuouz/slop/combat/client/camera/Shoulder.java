package io.github.virtuouz.slop.combat.client.camera;

import io.github.virtuouz.slop.combat.client.ClientSteps;
import io.github.virtuouz.slop.combat.client.move.ClientRuns;
import net.minecraft.client.Camera;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Dampen a step before clipping, so even the lagging eye stays on this side of a wall. */
public final class Shoulder {
    private Vec3 anchor = Vec3.ZERO;
    private double last = -1;
    private double pull;
    private double close;
    private double framing;

    public float yawOffset() {
        return (float) ((-12 * close - 21 * framing) * zoom);
    }

    public float pitchOffset() {
        return (float) ((12 * close + .30 * pull + 10 * framing) * zoom);
    }

    private double zoom = 1;

    public Vec3 position(LocalPlayer player, Camera camera, float partial) {
        Vec3 eye = camera.getPosition();
        double now = (double) player.tickCount + partial;
        double dt = now - last;
        last = now;
        if (dt < 0 || dt > 2 || anchor.distanceToSqr(eye) > 9) {
            anchor = eye;
            zoom = 1;
            pull = 0;
            close = 0;
        } else {
            Vec3 mark = CombatCamera.mark();
            // See over the player's head when the last step closes to arm's length.
            double near = mark == null ? 0 : Math.clamp((6 - eye.distanceTo(mark)) / 3, 0, 1);
            close += (near - close) * (1 - Math.exp(-.28 * dt));
            double wanted = Math.clamp((CombatCamera.height() - 4) * .55, 0, 17);
            pull += (wanted - pull) * (1 - Math.exp(-.22 * dt));
            boolean moving = ClientRuns.of(player.getId()) != null || ClientSteps.moves(player);
            anchor = anchor.lerp(eye, 1 - Math.exp(-(moving ? .55 : 1.8) * dt));
        }
        Vec3 back = new Vec3(camera.getLookVector()).scale(-3.6);
        Vec3 right = new Vec3(camera.getLeftVector()).scale(-.95 - 1.1 * close);
        Vec3 up = new Vec3(camera.getUpVector()).scale(.38 + 1.1 * close);
        Vec3 offset = back.add(right).add(up);
        if (pull > .001) {
            // Pull horizontally so looking up never drives the camera into the floor.
            Vec3 away = new Vec3(back.x, 0, back.z).normalize();
            double lower = Math.min(1, pull / 6);
            offset = offset.add(away.scale(pull)).add(0, (-.75 - offset.y) * lower, 0);
        }
        MoveCamera move = CombatCamera.move();
        framing = move.blend();
        if (framing > 0) {
            offset =
                    offset.add(back.normalize().scale(move.back()))
                            .add(new Vec3(camera.getLeftVector()).scale(-3.4 * framing))
                            .add(0, move.rise(), 0);
        }
        offset = offset.add(anchor.subtract(eye));
        double limit = 1;
        // Sweep the near plane's corners and the centre along the whole diagonal.
        for (int i = 0; i <= 8; i++) {
            Vec3 start = i == 8 ? eye : eye.add(side(i, 1), side(i, 2), side(i, 4));
            HitResult hit =
                    player.level()
                            .clip(
                                    new ClipContext(
                                            start,
                                            start.add(offset),
                                            ClipContext.Block.COLLIDER,
                                            ClipContext.Fluid.NONE,
                                            player));
            if (hit.getType() != HitResult.Type.MISS) {
                limit =
                        Math.min(
                                limit,
                                Math.max(
                                        0,
                                        (start.distanceTo(hit.getLocation()) - .05)
                                                / offset.length()));
            }
        }
        zoom = Math.min(limit, zoom + Math.max(0, dt) * .15);
        return eye.add(offset.scale(zoom));
    }

    private static double side(int i, int bit) {
        return (i & bit) == 0 ? -.13 : .13;
    }
}
