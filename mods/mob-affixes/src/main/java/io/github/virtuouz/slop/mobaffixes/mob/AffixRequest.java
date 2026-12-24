package io.github.virtuouz.slop.mobaffixes.mob;

import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword.Kind;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BinaryOperator;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;

/**
 * The words after {@code /affix spawn <entity>}: keyword IDs, and at most one tier name. Without a
 * tier it is worked out from the keywords. With only a tier, the keywords are left to be rolled.
 */
public record AffixRequest(Tier tier, List<Keyword> keywords) {

    public static final class InvalidRequestException extends Exception {
        private static final long serialVersionUID = 1L;

        private InvalidRequestException(String message) {
            super(message);
        }
    }

    public static AffixRequest parse(ResourceLocation mob, String words)
            throws InvalidRequestException {
        Tier tier = null;
        List<Keyword> keywords = new ArrayList<>();
        for (String word : split(words)) {
            Optional<Tier> namedTier = tier(word);
            if (namedTier.isPresent()) {
                if (tier != null) {
                    throw new InvalidRequestException("Only one tier can be given");
                }
                tier = namedTier.get();
                continue;
            }
            Keyword keyword =
                    Keywords.get(word)
                            .orElseThrow(() ->
                                    new InvalidRequestException(
                                            "There is no keyword or tier called " + word));
            if (!keyword.worksOn(mob)) {
                throw new InvalidRequestException(word + " can't be used on " + mob);
            }
            for (Keyword other : keywords) {
                if (Keywords.conflict(keyword, other)) {
                    throw new InvalidRequestException(
                            word + " can't be combined with " + other.id());
                }
                if (keyword.kind().isMiniboss() && keyword.kind() == other.kind()) {
                    throw new InvalidRequestException(
                            "A miniboss has one prefix and one ending, not both "
                                    + other.id()
                                    + " and "
                                    + word);
                }
            }
            keywords.add(keyword);
        }
        if (tier == null) {
            tier = infer(keywords);
        }
        if (tier.isMiniboss() && keywords.stream().anyMatch(k -> k.kind() == Kind.ABILITY)) {
            throw new InvalidRequestException("Minibosses have no lesser abilities");
        }
        return new AffixRequest(tier, keywords);
    }

    private static Tier infer(List<Keyword> keywords) throws InvalidRequestException {
        long miniboss = keywords.stream().filter(k -> k.kind().isMiniboss()).count();
        long normal = keywords.size() - miniboss;
        if (miniboss == 1) {
            throw new InvalidRequestException(
                    "A miniboss needs one miniboss prefix and one ending. Add a tier to skip this.");
        }
        if (miniboss == 2) {
            if (normal > 3) {
                throw new InvalidRequestException(
                        "A miniboss has at most 3 normal keywords. Add a tier to skip this.");
            }
            return normal == 3 ? Tier.NETHER_STAR : Tier.NETHERITE;
        }
        // Counts upgrades: the keywords and ability slots of Leather to Diamond add up to 1 to 4.
        Tier counted =
                switch ((int) normal) {
                    case 0 ->
                            throw new InvalidRequestException(
                                    "Give at least one keyword or a tier");
                    case 1 -> Tier.LEATHER;
                    case 2 -> Tier.GOLD;
                    case 3 -> Tier.IRON;
                    case 4 -> Tier.DIAMOND;
                    default ->
                            throw new InvalidRequestException(
                                    "No tier has "
                                            + normal
                                            + " keywords. Add a tier to skip this.");
                };
        // An ability asks for at least the tier that rolls it.
        return keywords.stream()
                .map(Keyword::abilityTier)
                .filter(Objects::nonNull)
                .reduce(counted, BinaryOperator.maxBy(Comparator.naturalOrder()));
    }

    /** What could follow the words typed so far. */
    public static Stream<String> suggestions(ResourceLocation mob, String words) {
        List<String> typed = split(words);
        List<Keyword> chosen = typed.stream().map(Keywords::get).flatMap(Optional::stream).toList();
        Stream<String> keywords =
                Keywords.all().stream()
                        .filter(k -> k.worksOn(mob))
                        .filter(k -> chosen.stream().noneMatch(c -> clash(k, c)))
                        .map(Keyword::id);
        Stream<String> tiers =
                typed.stream().anyMatch(word -> tier(word).isPresent())
                        ? Stream.empty()
                        : Arrays.stream(Tier.values())
                                .filter(t -> t != Tier.NONE)
                                .map(Tier::getSerializedName);
        return Stream.concat(keywords, tiers);
    }

    private static boolean clash(Keyword a, Keyword b) {
        return Keywords.conflict(a, b)
                || a.kind() == b.kind()
                        && (a.kind() == Kind.MINIBOSS_PREFIX || a.kind() == Kind.MINIBOSS_ENDING);
    }

    private static List<String> split(String words) {
        return Arrays.stream(words.trim().split("\\s+")).filter(w -> !w.isEmpty()).toList();
    }

    private static Optional<Tier> tier(String word) {
        return Arrays.stream(Tier.values())
                .filter(t -> t != Tier.NONE && t.getSerializedName().equals(word))
                .findFirst();
    }
}
