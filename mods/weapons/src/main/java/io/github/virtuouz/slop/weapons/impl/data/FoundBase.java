package io.github.virtuouz.slop.weapons.impl.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import io.github.virtuouz.slop.core.api.gear.score.Range;
import net.minecraft.util.RandomSource;

/**
 * Between what the {@link Base} of a found weapon is rolled: {@code
 * data/slop_weapons/slop_weapons/found_base/<source>.json}, one for each {@link
 * io.github.virtuouz.slop.core.api.gear.GearSource} but {@code crafted}, which is always 1.
 */
public record FoundBase(Range damage, Range speed, Range reach, Range durability, Range block) {
    /** Without a file, as good as crafted. */
    public static final FoundBase NONE =
            new FoundBase(Range.ONE, Range.ONE, Range.ONE, Range.ONE, Range.ONE);

    static final Codec<FoundBase> CODEC =
            DataCodecs.strict(
                    RecordCodecBuilder.create(i ->
                            i.group(
                                            range("damage").forGetter(FoundBase::damage),
                                            range("speed").forGetter(FoundBase::speed),
                                            range("reach").forGetter(FoundBase::reach),
                                            range("durability").forGetter(FoundBase::durability),
                                            range("block").forGetter(FoundBase::block))
                                    .apply(i, FoundBase::new)),
                    "damage",
                    "speed",
                    "reach",
                    "durability",
                    "block");

    private static MapCodec<Range> range(String name) {
        return Range.codec(name, 0.1, 10).optionalFieldOf(name, Range.ONE);
    }

    /** What it is on average. */
    public Base middle() {
        return new Base(
                damage.at(0.5), speed.at(0.5), reach.at(0.5), durability.at(0.5), block.at(0.5));
    }

    /** Each number on its own. */
    public Base roll(RandomSource random) {
        return roll(damage, random);
    }

    /**
     * @param damage the part of this one's range that is asked for
     */
    public Base roll(Range damage, RandomSource random) {
        return new Base(
                damage.at(random.nextDouble()),
                speed.at(random.nextDouble()),
                reach.at(random.nextDouble()),
                durability.at(random.nextDouble()),
                block.at(random.nextDouble()));
    }
}
