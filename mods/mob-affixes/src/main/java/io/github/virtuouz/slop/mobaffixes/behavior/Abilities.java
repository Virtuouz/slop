package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.jetbrains.annotations.Nullable;

/** Every lesser ability. See {@link Ability} for how to add one. */
public final class Abilities {
    private static final Map<Keyword, Ability> ALL = new LinkedHashMap<>();

    static {
        Stream.of(
                        CreeperAbilities.list(),
                        ZombieAbilities.list(),
                        SkeletonAbilities.list(),
                        SpiderAbilities.list(),
                        EndermanAbilities.list(),
                        WitchAbilities.list(),
                        EvokerAbilities.list())
                .flatMap(List::stream)
                .forEach(ability -> ALL.put(ability.keyword(), ability));
    }

    // Taken before tests can add any.
    private static final List<Ability> BUILT_IN = List.copyOf(ALL.values());

    private Abilities() {}

    /** For {@link Keywords}, which lists them with the rest. */
    public static List<Keyword> keywords() {
        return List.copyOf(ALL.keySet());
    }

    static void register() {
        BUILT_IN.forEach(Abilities::addBehavior);
    }

    /** For abilities that only tests have. */
    static void add(Ability ability) {
        Keywords.register(ability.keyword());
        ALL.put(ability.keyword(), ability);
        addBehavior(ability);
    }

    private static void addBehavior(Ability ability) {
        if (ability.behavior() != null) {
            Behaviors.add(ability.keyword(), ability.behavior());
        }
    }

    static @Nullable Ability get(Keyword keyword) {
        return ALL.get(keyword);
    }

    /** The names {@code /affix move} takes. */
    public static List<String> activeNames() {
        return ALL.values().stream()
                .filter(ability -> ability.move() != null)
                .map(ability -> ability.keyword().id())
                .toList();
    }

    /** Those that do damage, and how far the player stands in the balance test. */
    public static Map<Keyword, Double> damaging() {
        Map<Keyword, Double> result = new LinkedHashMap<>();
        ALL.values().stream()
                .filter(ability -> !ability.harmless())
                .forEach(ability -> result.put(ability.keyword(), ability.testDistance()));
        return result;
    }
}
