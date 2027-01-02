package io.github.virtuouz.slop.combat.client;

import io.github.virtuouz.slop.combat.impl.net.RushMessage;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Render-only playback. Never move a collision box or change the position acknowledged to the
 * server.
 */
public final class ShieldFrames {
    private static final WeakHashMap<Entity, ShieldFrames> paths = new WeakHashMap<>();
    private final Vec3[] points = new Vec3[41];
    private final double start;
    private final boolean knight;
    private int first = 41, last;

    private ShieldFrames(double start, boolean knight) {
        this.start = start;
        this.knight = knight;
    }

    static void register() {
        ClientPlayNetworking.registerGlobalReceiver(
                RushMessage.TYPE,
                (m, context) -> {
                    var self = context.player();
                    var level = self.level();
                    var rider = level.getEntity(m.knight());
                    var body = level.getEntity(m.entity());
                    if (rider == null || body == null || m.step() < 1 || m.step() > 40) return;
                    if (body == rider) WallEdge.score(body, m.from(), m.to());
                    int step = m.step();
                    var clock = paths.get(rider);
                    if (clock == null || step <= clock.last || self.tickCount - clock.start > 45) {
                        double now =
                                self.tickCount
                                        + Minecraft.getInstance()
                                                .getTimer()
                                                .getGameTimeDeltaPartialTick(true);
                        // Allow one tick of packet jitter before playing the first segment.
                        clock = new ShieldFrames(now - step + 2, true);
                        paths.put(rider, clock);
                    }
                    var path = paths.get(body);
                    if (path == null || path.start != clock.start) {
                        path = new ShieldFrames(clock.start, false);
                        paths.put(body, path);
                    }
                    if (path.points[step - 1] == null) path.points[step - 1] = m.from();
                    path.points[step] = m.to();
                    path.first = Math.min(path.first, step - 1);
                    path.last = step;
                });
    }

    // Vanilla receives the whole downward impulse in one tick. Limit only the
    // rendered descent. The following camera reads the same offset in this frame.
    private static final WeakHashMap<Entity, Drop> drops = new WeakHashMap<>();

    private record Drop(double at, double height, double speed) {}

    public static void drop(Entity body, double tempo) {
        double now =
                body.tickCount
                        + (double)
                                Minecraft.getInstance()
                                        .getTimer()
                                        .getGameTimeDeltaPartialTick(true);
        drops.put(body, new Drop(now, body.getY(), tempo * .56));
    }

    static float carry(Entity entity, float partial) {
        var path = paths.get(entity);
        var self = Minecraft.getInstance().player;
        if (path == null || path.knight || path.last - path.first < 2 || self == null) return 0;
        double t = self.tickCount + (double) partial - path.start;
        return (float) Math.clamp(Math.min(t - path.first, path.last + 3 - t) / 2, 0, 1);
    }

    public static Vec3 offset(Entity entity, float partial) {
        var path = paths.get(entity);
        var self = Minecraft.getInstance().player;
        var drop = drops.get(entity);
        if (drop != null) {
            double age = entity.tickCount + (double) partial - drop.at;
            if (age > 6 || age < 0 || path != null) drops.remove(entity);
            else if (entity != self
                    || !Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
                double y = entity.yOld + (entity.getY() - entity.yOld) * partial;
                double height = drop.height - drop.speed * Math.max(0, age - .65);
                return new Vec3(0, Math.clamp(height - y, 0, .85), 0);
            }
        }
        if (path == null || self == null || path.last == 0) return Vec3.ZERO;
        double time = self.tickCount + (double) partial - path.start;
        // Vanilla remote entities lag by several ticks. Rejoin after their lerp catches up.
        double blend = Math.clamp(time - path.last - (path.knight ? 0 : 4), 0, 1);
        if (blend >= 1 || time < -2) {
            paths.remove(entity);
            return Vec3.ZERO;
        }
        double t = Math.clamp(time, path.first, path.last);
        int n = Math.min((int) t, path.last - 1);
        var desired = path.points[n].lerp(path.points[n + 1], t - n);
        var original =
                new Vec3(entity.xOld, entity.yOld, entity.zOld).lerp(entity.position(), partial);
        if (desired.distanceToSqr(original) > 25) return Vec3.ZERO;
        return desired.subtract(original).scale(1 - blend);
    }
}
