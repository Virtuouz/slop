package io.github.virtuouz.slop.mobaffixes.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;

/**
 * How large mobs get around.
 *
 * @param stepHeight the least that a mob over 2.5 blocks tall can step up, in blocks
 * @param trample whether Netherite and Nether Star bosses break leaves, plants and cobwebs that are
 *     in their way, while the mob griefing game rule is on
 * @param unreachableSeconds after this long without getting to its target or using a move, a titled
 *     boss is moved next to it. 0 turns it off.
 */
public record GiantRules(double stepHeight, boolean trample, double unreachableSeconds) {

    static final GiantRules DEFAULT = new GiantRules(1.1, true, 10);

    static final Codec<GiantRules> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting(
                                                    "step_height",
                                                    Codec.doubleRange(0, 10),
                                                    DEFAULT.stepHeight)
                                            .forGetter(GiantRules::stepHeight),
                                    Settings.setting("trample", Codec.BOOL, DEFAULT.trample)
                                            .forGetter(GiantRules::trample),
                                    Settings.setting(
                                                    "unreachable_seconds",
                                                    Numbers.NOT_NEGATIVE,
                                                    DEFAULT.unreachableSeconds)
                                            .forGetter(GiantRules::unreachableSeconds))
                            .apply(i, GiantRules::new));
}
