package io.github.virtuouz.slop.bosses.entity;

import io.github.virtuouz.slop.bosses.config.BossConfig;
import io.github.virtuouz.slop.bosses.config.BossSettings;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.world.BossEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Everything that tells one boss from another. Numbers to tune are in the config.
 *
 * @param name its ID, and the name of its files
 * @param width of its own box at scale 1, which is what moves and collides
 * @param rooted stays in its place: it can't be moved, and turns slowly or not at all
 * @param turnDegrees how far a rooted boss turns in a tick; unused for one that walks
 * @param drawnWidth how much room its model takes, which is when the game draws it
 * @param looks by name, with "" for the usual one, and those of further models in its arena
 * @param footing how far round it the ground should be solid where it arrives
 * @param weak how it is in its weak state
 * @param farewellTicks how long its {@code farewell} animation takes, shown before {@code death}
 *     once it is defeated; 0 for none
 * @param ownDeath its {@code death} animation is all there is to see: no puff of smoke as it goes
 * @param egg the colors of its spawn egg, or null for a boss without one
 * @param forms other bodies it can change into during a fight, by name. A landmark of its attacks
 *     does so, or {@link Boss#changeForm}
 */
public record BossKind(
        String name,
        float width,
        float height,
        float eyeHeight,
        boolean rooted,
        float turnDegrees,
        boolean fireImmune,
        BossEvent.BossBarColor barColor,
        float drawnWidth,
        float drawnHeight,
        List<PartSpec> parts,
        Map<String, Look> looks,
        float footing,
        WeakPose weak,
        int farewellTicks,
        Function<BossConfig.Numbers, BossSettings> numbers,
        Supplier<BossBehavior> behavior,
        boolean ownDeath,
        @Nullable Egg egg,
        Map<String, BossForm> forms) {

    /** The two colors of a spawn egg: its shell and its spots. */
    public record Egg(int shell, int spots) {}

    /** With the puff of smoke at the end of its death, as any mob has. */
    public BossKind(
            String name,
            float width,
            float height,
            float eyeHeight,
            boolean rooted,
            float turnDegrees,
            boolean fireImmune,
            BossEvent.BossBarColor barColor,
            float drawnWidth,
            float drawnHeight,
            List<PartSpec> parts,
            Map<String, Look> looks,
            float footing,
            WeakPose weak,
            int farewellTicks,
            Function<BossConfig.Numbers, BossSettings> numbers,
            Supplier<BossBehavior> behavior) {
        this(
                name,
                width,
                height,
                eyeHeight,
                rooted,
                turnDegrees,
                fireImmune,
                barColor,
                drawnWidth,
                drawnHeight,
                parts,
                looks,
                footing,
                weak,
                farewellTicks,
                numbers,
                behavior,
                false,
                null,
                Map.of());
    }

    /** The same kind, whose death goes without the puff. */
    public BossKind withOwnDeath() {
        return new BossKind(
                name,
                width,
                height,
                eyeHeight,
                rooted,
                turnDegrees,
                fireImmune,
                barColor,
                drawnWidth,
                drawnHeight,
                parts,
                looks,
                footing,
                weak,
                farewellTicks,
                numbers,
                behavior,
                true,
                egg,
                forms);
    }

    /** The same kind, with a spawn egg of these colors in the creative tab. */
    public BossKind withEgg(int shell, int spots) {
        return new BossKind(
                name,
                width,
                height,
                eyeHeight,
                rooted,
                turnDegrees,
                fireImmune,
                barColor,
                drawnWidth,
                drawnHeight,
                parts,
                looks,
                footing,
                weak,
                farewellTicks,
                numbers,
                behavior,
                ownDeath,
                new Egg(shell, spots),
                forms);
    }

    /** The same kind, which can change into these. */
    public BossKind withForms(Map<String, BossForm> others) {
        return new BossKind(
                name,
                width,
                height,
                eyeHeight,
                rooted,
                turnDegrees,
                fireImmune,
                barColor,
                drawnWidth,
                drawnHeight,
                parts,
                looks,
                footing,
                weak,
                farewellTicks,
                numbers,
                behavior,
                ownDeath,
                egg,
                others);
    }

    /** The same boss with the body of this form, or itself for one it doesn't have. */
    BossKind in(String form) {
        BossForm other = forms.get(form);
        return other == null
                ? this
                : new BossKind(
                        name,
                        other.width(),
                        other.height(),
                        other.eyeHeight(),
                        other.rooted(),
                        turnDegrees,
                        fireImmune,
                        barColor,
                        other.drawnWidth(),
                        other.drawnHeight(),
                        other.parts(),
                        looks,
                        footing,
                        other.weak(),
                        farewellTicks,
                        numbers,
                        other.behavior() == null ? behavior : other.behavior(),
                        ownDeath,
                        egg,
                        forms);
    }

    public BossSettings settings() {
        return numbers.apply(BossConfig.get().bosses());
    }
}
