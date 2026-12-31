package io.github.virtuouz.slop.combat.client.pose;

import io.github.virtuouz.slop.combat.impl.move.travel.Tumble;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/** Fold across the direction of travel, skid on one shoulder and push back up. */
public final class FallPose {
    private static final Map<Player, FallPose> FALLS = new WeakHashMap<>();
    private final int start;
    private final int slide;
    private int landed = -1;

    private FallPose(Player player, Tumble.Release release) {
        start = player.tickCount;
        slide = Tumble.slide(release.velocity().horizontalDistance());
    }

    public static void start(Player player, Tumble.Release release) {
        FALLS.put(player, new FallPose(player, release));
    }

    public static void tick() {
        FALLS.entrySet()
                .removeIf(entry -> {
                    var player = entry.getKey();
                    var fall = entry.getValue();
                    if (player.onGround() && fall.landed < 0) fall.landed = player.tickCount;
                    return !player.isAlive()
                            || fall.landed >= 0
                                    && player.tickCount - fall.landed >= fall.slide + Tumble.RISE;
                });
    }

    record Pose(float tuck, float pitch, float bank) {}

    static @Nullable Pose of(Player player, float partial) {
        var fall = FALLS.get(player);
        if (fall == null) return null;
        float age = player.tickCount - fall.start + partial;
        float ground = fall.landed < 0 ? 0 : player.tickCount - fall.landed + partial;
        float hit = ease(ground / 4);
        float rise = ease((ground - fall.slide) / Tumble.RISE);
        float fold = ease(age / 5) * (1 - rise);
        float turn = 1 - (float) Math.exp(-age / 9);
        float side = player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        return new Pose(
                fold * (.76f - .48f * hit),
                -fold * (1.12f * turn - .34f * hit),
                side * fold * (1.31f * turn + .23f * hit));
    }

    private static float ease(float t) {
        t = Math.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
