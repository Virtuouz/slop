package io.github.virtuouz.slop.core.api.loot;

import io.github.virtuouz.slop.core.api.gear.GearSource;
import io.github.virtuouz.slop.core.api.gear.score.GearScore;
import io.github.virtuouz.slop.core.api.gear.score.ScoreRange;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/**
 * A drop as a wish, not an item. Whoever answers it decides what the fields allow.
 *
 * @param score how good the item is as a whole. Empty for what is usual where it comes from
 * @param type only this type of item
 * @param pool only items from this loot pool
 * @param named this named item
 * @param source where the item is found, which may decide how good it can be. Empty if the asker
 *     doesn't say; what fits the score is then up to whoever answers
 */
public record LootRequest(
        Optional<ScoreRange> score,
        Optional<ResourceLocation> type,
        Optional<ResourceLocation> pool,
        Optional<ResourceLocation> named,
        Optional<GearSource> source) {
    /** From nowhere in particular. */
    public LootRequest(
            ScoreRange score,
            Optional<ResourceLocation> type,
            Optional<ResourceLocation> pool,
            Optional<ResourceLocation> named) {
        this(Optional.of(score), type, pool, named, Optional.empty());
    }

    /** What is asked for, or what is usual at its source. */
    public ScoreRange range() {
        return score.orElseGet(() -> GearScore.usual(source.orElse(GearSource.CHEST)));
    }
}
