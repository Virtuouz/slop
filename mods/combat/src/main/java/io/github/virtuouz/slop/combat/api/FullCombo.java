package io.github.virtuouz.slop.combat.api;

import static io.github.virtuouz.slop.combat.impl.data.DataCodecs.number;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.combat.impl.data.DataCodecs;

/**
 * What a light combo earns in which every attack hits an enemy, written as {@code full_combo} in
 * data.
 *
 * @param damage how much more the weapon's blows do for each stack, as a part of their damage
 * @param stacks how many there can be
 * @param seconds how long they all last after the last full combo
 */
public record FullCombo(double damage, int stacks, double seconds) {
    public static final Codec<FullCombo> CODEC =
            DataCodecs.strict(
                            RecordCodecBuilder.<FullCombo>mapCodec(i ->
                                    i.group(
                                                    number("damage", 0, 1)
                                                            .fieldOf("damage")
                                                            .forGetter(FullCombo::damage),
                                                    number("stacks", 1, 10)
                                                            .xmap(
                                                                    n -> (int) Math.round(n),
                                                                    Integer::doubleValue)
                                                            .fieldOf("stacks")
                                                            .forGetter(FullCombo::stacks),
                                                    number("seconds", 0.5, 60)
                                                            .fieldOf("seconds")
                                                            .forGetter(FullCombo::seconds))
                                            .apply(i, FullCombo::new)))
                    .codec();

    public int ticks() {
        return (int) Math.round(seconds * 20);
    }
}
