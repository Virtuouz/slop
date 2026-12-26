package io.github.virtuouz.slop.bosses.entity;

import java.util.List;
import java.util.function.Supplier;
import org.jetbrains.annotations.Nullable;

/**
 * Another body of the same boss, which it changes into in the middle of its fight. The parameters
 * are those of its {@link BossKind}.
 *
 * @param look the name of the look it wears, among those of its kind
 * @param behavior how it moves and fights in this form, or null for that of its kind
 */
public record BossForm(
        String look,
        float width,
        float height,
        float eyeHeight,
        boolean rooted,
        float drawnWidth,
        float drawnHeight,
        List<PartSpec> parts,
        WeakPose weak,
        @Nullable Supplier<BossBehavior> behavior) {}
