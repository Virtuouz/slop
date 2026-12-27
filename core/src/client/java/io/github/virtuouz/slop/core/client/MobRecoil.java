package io.github.virtuouz.slop.core.client;

import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** A reaction layered on a rig with a torso and separate head and arms. Angles in radians. */
public record MobRecoil(
        float side, float back, float down, float head, float shoulder, float arms, float hips) {
    @FunctionalInterface
    public interface Source {
        @Nullable
        MobRecoil pose(LivingEntity mob, float partialTick);
    }

    private static Source source = (mob, partialTick) -> null;

    public static void provide(Source value) {
        source = value;
    }

    public static @Nullable MobRecoil of(LivingEntity mob, float partialTick) {
        return source.pose(mob, partialTick);
    }

    /** In GeckoLib's axes. Keep the root and the legs in the walking animation. */
    public @Nullable Vector3f turn(String name) {
        return switch (name) {
            case "head" ->
                    new Vector3f(.51F * down - .21F * back, -.47F * side, -.23F * side).mul(head);
            case "top", "torso", "chest" ->
                    new Vector3f(.38F * down - .28F * back, -.32F * side, -.30F * side)
                            .mul(shoulder);
            case "arm_right",
                    "right_arm",
                    "arm_left",
                    "left_arm",
                    "ember_arms",
                    "chain_arms",
                    "veil_arms" ->
                    new Vector3f(.52F * back - .36F * down, .18F * side, .63F * side).mul(arms);
            case "abdomen" -> new Vector3f(-.22F * down, .2F * side, 0).mul(hips);
            case "hips" -> new Vector3f(0, -.08F * side * hips, 0);
            default -> null;
        };
    }
}
