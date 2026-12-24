package io.github.virtuouz.slop.mobaffixes.keyword;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * One prefix or suffix.
 *
 * @param text the English text. For a normal suffix this is the part after "of".
 * @param mobs the only mobs that can have it, or empty for any mob
 * @param unusableBy mobs it would do nothing for, or that the rules keep it off
 * @param values the default numbers, which the config can change
 * @param abilityTier the tier that rolls a lesser ability, or null for other keywords
 * @param clashes IDs of keywords it may not share a mob with
 */
public record Keyword(
        String id,
        Kind kind,
        String text,
        Set<ResourceLocation> mobs,
        Set<ResourceLocation> unusableBy,
        Set<Trait> traits,
        Map<String, Double> values,
        @Nullable Tier abilityTier,
        Set<String> clashes) {

    public enum Kind {
        PREFIX,
        SUFFIX,
        MINIBOSS_PREFIX,
        /** A miniboss suffix, or a title when it belongs to specific mobs. */
        MINIBOSS_ENDING,
        /** A lesser ability of one mob. It doesn't show in the name. */
        ABILITY;

        public boolean isMiniboss() {
            return this == MINIBOSS_PREFIX || this == MINIBOSS_ENDING;
        }
    }

    public enum Trait {
        /** Calls more mobs, so mobs that were themselves called can't have it. */
        SUMMONS,
        /** Does something when the mob dies. Not for called or split mobs either. */
        ON_DEATH,
        /** Only raises stats that are fixed for minibosses. */
        ONLY_FIXED_STATS
    }

    public Keyword {
        values = Collections.unmodifiableMap(new LinkedHashMap<>(values));
    }

    public boolean isSpecific() {
        return !mobs.isEmpty();
    }

    public boolean has(Trait trait) {
        return traits.contains(trait);
    }

    public boolean worksOn(ResourceLocation mob) {
        return (mobs.isEmpty() || mobs.contains(mob)) && !unusableBy.contains(mob);
    }

    /** Players without the mod see the fallback text. */
    public MutableComponent displayName() {
        return Component.translatableWithFallback(
                "keyword." + SlopMobAffixes.MOD_ID + "." + id, text);
    }
}
