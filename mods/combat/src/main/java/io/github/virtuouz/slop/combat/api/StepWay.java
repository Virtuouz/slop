package io.github.virtuouz.slop.combat.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import java.util.Locale;
import net.minecraft.world.phys.Vec3;

/** Where to, as the player sees it. */
public enum StepWay {
    /** Without a direction. Not a word in data. */
    NONE(0, 0),
    FORWARD(1, 0),
    BACK(-1, 0),
    LEFT(0, 1),
    RIGHT(0, -1);

    public static final Codec<StepWay> CODEC =
            Codec.STRING.comapFlatMap(
                    name -> {
                        for (StepWay way : values()) {
                            if (way != NONE && way.key().equals(name)) {
                                return DataResult.success(way);
                            }
                        }
                        return DataResult.error(
                                () -> "must be forward, back, left or right, got \"" + name + "\"");
                    },
                    StepWay::key);

    private final int forward;
    private final int left;

    StepWay(int forward, int left) {
        this.forward = forward;
        this.left = left;
    }

    /** How it is written in data. */
    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The same way for whoever holds the weapon in the other hand. */
    public StepWay mirrored() {
        return switch (this) {
            case LEFT -> RIGHT;
            case RIGHT -> LEFT;
            default -> this;
        };
    }

    /** The direction in the world for someone who looks along {@code yRot}, one block long. */
    public Vec3 in(float yRot) {
        return direction(forward, left, yRot);
    }

    /** {@code forward} and {@code left} blocks for someone who looks along {@code yRot}. */
    public static Vec3 direction(double forward, double left, float yRot) {
        double yaw = Math.toRadians(yRot);
        return new Vec3(
                left * Math.cos(yaw) - forward * Math.sin(yaw),
                0,
                forward * Math.cos(yaw) + left * Math.sin(yaw));
    }
}
