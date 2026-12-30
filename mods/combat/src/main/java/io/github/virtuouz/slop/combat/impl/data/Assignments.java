package io.github.virtuouz.slop.combat.impl.data;

import io.github.virtuouz.slop.combat.api.Movesets;
import java.util.Comparator;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;

/**
 * The lookup order. Entries that name the item come first: the highest priority wins, then an
 * item's ID over a tag. Only when none matches do entries that go by attributes guess, again by
 * priority. Equal entries are decided by their own ID, so server and player agree.
 */
public final class Assignments {
    private record Match(ResourceLocation id, WeaponEntry entry, boolean named, int exactness) {}

    private static final Comparator<Match> ORDER =
            Comparator.<Match, Boolean>comparing(Match::named)
                    .thenComparingInt(m -> m.entry().priority())
                    .thenComparingInt(Match::exactness)
                    .thenComparing(Match::id, Comparator.reverseOrder());

    private Assignments() {}

    /**
     * @param stats empty for an item without attack damage, which is never guessed
     * @param known whether a moveset exists. Entries for a missing one are passed over
     * @return the moveset's ID, or empty for vanilla behavior
     */
    public static Optional<ResourceLocation> choose(
            Map<ResourceLocation, WeaponEntry> entries,
            ResourceLocation item,
            Predicate<ResourceLocation> inTag,
            Optional<WeaponEntry.AttackStats> stats,
            Predicate<ResourceLocation> known) {
        return assignment(entries, item, inTag, stats, known).map(WeaponEntry::moveset);
    }

    static Optional<WeaponEntry> assignment(
            Map<ResourceLocation, WeaponEntry> entries,
            ResourceLocation item,
            Predicate<ResourceLocation> inTag,
            Optional<WeaponEntry.AttackStats> stats,
            Predicate<ResourceLocation> known) {
        return entries.entrySet().stream()
                .filter(e ->
                        e.getValue().moveset().equals(Movesets.NONE)
                                || known.test(e.getValue().moveset()))
                .flatMap(e -> match(e.getKey(), e.getValue(), item, inTag, stats).stream())
                .max(ORDER)
                .map(Match::entry)
                .filter(entry -> !entry.moveset().equals(Movesets.NONE));
    }

    private static Optional<Match> match(
            ResourceLocation id,
            WeaponEntry entry,
            ResourceLocation item,
            Predicate<ResourceLocation> inTag,
            Optional<WeaponEntry.AttackStats> stats) {
        if (entry.items().isPresent()) {
            return entry.items().get().stream()
                    .filter(ref -> ref.tag() ? inTag.test(ref.id()) : ref.id().equals(item))
                    .map(ref -> new Match(id, entry, true, ref.tag() ? 0 : 1))
                    .max(Comparator.comparingInt(Match::exactness));
        }
        return stats.filter(s -> entry.attributes().orElseThrow().matches(s))
                .map(s -> new Match(id, entry, false, 0));
    }
}
