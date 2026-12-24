package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * A lesser ability of one mob, for Iron and Diamond. It is a keyword, so it is rolled, saved,
 * configured and spawned like one. Each mob lists its own in its file, such as {@link
 * CreeperAbilities#list}, and nothing else has to change.
 *
 * <p><b>An active ability</b> is a {@link Move}. {@link AbilityMoves} starts it when {@link
 * Move#suits} says so, its cooldown is over and the mob can see its target, then calls its hooks.
 * The move's name is the ability's ID and animation. Values are read with {@code
 * attack.get("damage")}, which is {@code <id>_damage} in the config.
 *
 * <pre>{@code
 * Ability.active(Tier.IRON, "creeper", new Spit(), 1.0, 10) // wind-up and cooldown in seconds
 *         .value("damage", 4)
 *         .value("range", 14)
 *         .testedAt(8) // how far the player stands in the balance test
 *         .build()
 * }</pre>
 *
 * <p><b>A passive ability</b> is a plain {@link Behavior}, with values read as {@code
 * values.get("name")}. An active ability may have one too, added with {@link Builder#with}.
 *
 * <pre>{@code
 * Ability.passive(Tier.DIAMOND, "creeper", "second_fuse", new SecondFuse())
 *         .value("health", 0.3)
 *         .build()
 * }</pre>
 *
 * <p>Undo in {@link Move#end} what a move changed on the mob. What the game saves with a mob, such
 * as having no gravity, stays after a crash, so prefer effects and transient modifiers.
 *
 * <p>For states and memory: {@link AbilityMoves#hold} keeps the mob standing with no ability, and
 * {@link Tally} counts hits and remembers, across restarts, what happens only once.
 *
 * <p>Ability lists are read while {@code Keywords} is loading, so nothing that runs then may use
 * {@code Keywords} or the config. That includes {@code SlopMobAffixes.id}, which loads the config:
 * keep an attachment type in a nested class of its own, so it is made on first use. Inside the
 * hooks all of this is fine.
 *
 * @param testDistance how far the player stands in the balance test, in blocks
 * @param harmless it does no damage of its own, so the balance test skips it
 */
record Ability(
        Keyword keyword,
        @Nullable Move move,
        @Nullable Behavior behavior,
        double testDistance,
        boolean harmless) {
    private static final double PAUSE_SECONDS = 3;
    private static final double OTHER_CHANCE = 0.25;

    /**
     * @param tier the tier that rolls it, Iron or Diamond
     * @param mob the vanilla mob it belongs to
     */
    static Builder active(
            Tier tier, String mob, Move move, double windUpSeconds, double cooldownSeconds) {
        Builder builder = new Builder(tier, mob, move.name(), move.name() + "_", move, null);
        return builder.value("windup_seconds", windUpSeconds)
                .value("cooldown_seconds", cooldownSeconds)
                .value("pause_seconds", PAUSE_SECONDS);
    }

    static Builder passive(Tier tier, String mob, String id, Behavior behavior) {
        return new Builder(tier, mob, id, "", null, behavior);
    }

    static final class Builder {
        private final Tier tier;
        private final String mob;
        private final String id;
        private final String prefix;
        private final Map<String, Double> values = new LinkedHashMap<>();
        @Nullable private final Move move;
        @Nullable private Behavior behavior;
        private Set<String> clashes = Set.of();
        private double testDistance = 5.5;
        private boolean harmless;
        private boolean keepsTarget;

        private Builder(
                Tier tier,
                String mob,
                String id,
                String prefix,
                @Nullable Move move,
                @Nullable Behavior behavior) {
            if (tier != Tier.IRON && tier != Tier.DIAMOND) {
                throw new IllegalArgumentException(id + " must be an Iron or Diamond ability");
            }
            this.tier = tier;
            this.mob = mob;
            this.id = id;
            this.prefix = prefix;
            this.move = move;
            this.behavior = behavior;
        }

        /** A number for the config. An active ability's names get its ID in front. */
        Builder value(String name, double defaultValue) {
            values.put(prefix + name, defaultValue);
            return this;
        }

        /** What an active ability does besides its move. */
        Builder with(Behavior passive) {
            behavior = passive;
            return this;
        }

        /** IDs of keywords that never share a mob with it. */
        Builder clashes(String... keywordIds) {
            clashes = Set.of(keywordIds);
            return this;
        }

        Builder testedAt(double blocks) {
            testDistance = blocks;
            return this;
        }

        Builder harmless() {
            harmless = true;
            return this;
        }

        /** Its range is not for aiming, so it stays with the mob's target. */
        Builder keepsTarget() {
            keepsTarget = true;
            return this;
        }

        Ability build() {
            // A ranged one is now and then aimed at another player in the fight.
            if (move != null && !keepsTarget && values.containsKey(prefix + "range")) {
                value("other_chance", OTHER_CHANCE);
            }
            Keyword keyword =
                    new Keyword(
                            id,
                            Keyword.Kind.ABILITY,
                            Arrays.stream(id.split("_"))
                                    .map(word ->
                                            Character.toUpperCase(word.charAt(0))
                                                    + word.substring(1))
                                    .collect(Collectors.joining(" ")),
                            Set.of(ResourceLocation.withDefaultNamespace(mob)),
                            Set.of(),
                            Set.of(),
                            values,
                            tier,
                            clashes);
            return new Ability(keyword, move, behavior, testDistance, harmless || move == null);
        }
    }
}
