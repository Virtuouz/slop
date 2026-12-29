package io.github.virtuouz.slop.weapons.impl.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;

/** Times in ticks. Each row on a body has room for two ticks, up to five rows. */
public record Brood(
        int solo,
        int paired,
        int first,
        int soloDelay,
        int pairDelay,
        int interval,
        int duration,
        double slow,
        double weakness,
        double stagger,
        double radius,
        double jump,
        double damage) {
    static final Codec<Brood> CODEC =
            DataCodecs.strict(
                    RecordCodecBuilder.create(i ->
                            i.group(
                                            Codec.intRange(1, 10)
                                                    .fieldOf("solo")
                                                    .forGetter(Brood::solo),
                                            Codec.intRange(2, 10)
                                                    .fieldOf("paired")
                                                    .forGetter(Brood::paired),
                                            Codec.intRange(1, 10)
                                                    .fieldOf("first")
                                                    .forGetter(Brood::first),
                                            Codec.intRange(1, 1200)
                                                    .fieldOf("solo_delay")
                                                    .forGetter(Brood::soloDelay),
                                            Codec.intRange(1, 1200)
                                                    .fieldOf("pair_delay")
                                                    .forGetter(Brood::pairDelay),
                                            Codec.intRange(1, 1200)
                                                    .fieldOf("interval")
                                                    .forGetter(Brood::interval),
                                            Codec.intRange(1, 1200)
                                                    .fieldOf("duration")
                                                    .forGetter(Brood::duration),
                                            DataCodecs.number("slow", 0.0, 1)
                                                    .fieldOf("slow")
                                                    .forGetter(Brood::slow),
                                            DataCodecs.number("weakness", 0.0, 1)
                                                    .fieldOf("weakness")
                                                    .forGetter(Brood::weakness),
                                            DataCodecs.number("stagger", 0.0, 1000)
                                                    .fieldOf("stagger")
                                                    .forGetter(Brood::stagger),
                                            DataCodecs.number("radius", 0.0, 32)
                                                    .fieldOf("radius")
                                                    .forGetter(Brood::radius),
                                            DataCodecs.number("jump", 0.0, 1)
                                                    .fieldOf("jump")
                                                    .forGetter(Brood::jump),
                                            DataCodecs.number("damage", 0.0, 100)
                                                    .fieldOf("damage")
                                                    .forGetter(Brood::damage))
                                    .apply(i, Brood::new)),
                    "solo",
                    "paired",
                    "first",
                    "solo_delay",
                    "pair_delay",
                    "interval",
                    "duration",
                    "slow",
                    "weakness",
                    "stagger",
                    "radius",
                    "jump",
                    "damage");
}
