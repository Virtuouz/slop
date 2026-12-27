package io.github.virtuouz.slop.weapons.impl.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;

/**
 * How good a weapon is for what it is made of, as factors on what a crafted one does. It is rolled
 * once, when the weapon is found, and nothing ever raises it. Players only see the numbers that
 * come out.
 *
 * @param damage on its whole power: the hit, and with it how strong its effects are
 * @param speed on its attack speed; the damage of a hit stays
 * @param reach on the whole reach, the player's own included
 * @param block on how well it blocks: what a block lets through and costs is divided by it
 * @param crafted whether a player made it. A found one can roll the same numbers. Saved only if
 *     true; weapons from before it was saved count as found
 */
public record Base(
        double damage,
        double speed,
        double reach,
        double durability,
        double block,
        boolean crafted) {
    /** Every crafted weapon. */
    public static final Base CRAFTED = new Base(1, 1, 1, 1, 1, true);

    /** A found one. */
    public Base(double damage, double speed, double reach, double durability, double block) {
        this(damage, speed, reach, durability, block, false);
    }

    public static final Codec<Base> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    factor("damage").forGetter(Base::damage),
                                    factor("speed").forGetter(Base::speed),
                                    factor("reach").forGetter(Base::reach),
                                    factor("durability").forGetter(Base::durability),
                                    factor("block").forGetter(Base::block),
                                    Codec.BOOL
                                            .optionalFieldOf("crafted", false)
                                            .forGetter(Base::crafted))
                            .apply(i, Base::new));

    private static MapCodec<Double> factor(String name) {
        return DataCodecs.number(name, 0.01, 100).optionalFieldOf(name, 1.0);
    }

    /**
     * What is left of it once a part is of another material: all of it, so 115% of iron becomes
     * 115% of netherite. This is the only place that decides it.
     */
    public Base refitted() {
        return this;
    }
}
