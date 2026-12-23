package io.github.virtuouz.slop.mobaffixes.mob;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;

/**
 * What is saved on a mob. A mob that rolled nothing has {@link #NONE}, so it never rolls again.
 *
 * @param givenName the name a player gave it, which its keywords are added to
 * @param summoned called by another mob, or split from one, so it gives no bonus rewards
 */
public record MobAffixes(
        Tier tier, List<Keyword> keywords, Optional<Component> givenName, boolean summoned) {
    public static final MobAffixes NONE =
            new MobAffixes(Tier.NONE, List.of(), Optional.empty(), false);

    // A keyword that no longer exists is dropped, so an update can't break a saved mob.
    private static final Codec<List<Keyword>> KEYWORDS =
            Codec.STRING
                    .listOf()
                    .xmap(
                            ids ->
                                    ids.stream()
                                            .map(Keywords::get)
                                            .flatMap(Optional::stream)
                                            .toList(),
                            keywords -> keywords.stream().map(Keyword::id).toList());

    public static final Codec<MobAffixes> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Tier.CODEC.fieldOf("tier").forGetter(MobAffixes::tier),
                                    KEYWORDS.optionalFieldOf("keywords", List.of())
                                            .forGetter(MobAffixes::keywords),
                                    ComponentSerialization.CODEC
                                            .optionalFieldOf("given_name")
                                            .forGetter(MobAffixes::givenName),
                                    Codec.BOOL
                                            .optionalFieldOf("summoned", false)
                                            .forGetter(MobAffixes::summoned))
                            .apply(i, MobAffixes::new));

    public MobAffixes {
        keywords = List.copyOf(keywords);
    }

    public boolean has(Keyword keyword) {
        return keywords.contains(keyword);
    }

    public MobAffixes withGivenName(Optional<Component> name) {
        return new MobAffixes(tier, keywords, name, summoned);
    }

    public MobAffixes withKeywords(List<Keyword> newKeywords) {
        return new MobAffixes(tier, newKeywords, givenName, summoned);
    }
}
