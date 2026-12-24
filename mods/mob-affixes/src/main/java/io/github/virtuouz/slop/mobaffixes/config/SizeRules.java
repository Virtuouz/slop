package io.github.virtuouz.slop.mobaffixes.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.Map;

/**
 * How large mobs are, and how a miniboss makes room for itself.
 *
 * @param breakBlocksToSpawn whether a miniboss without room tears open what is in the way
 * @param blastResistanceLimit blocks that resist blasts this much or more are never torn open
 * @param looseBlocksPerSpawn the most blocks that go because what held them was torn open
 * @param mobs by entity ID, then by tier
 */
public record SizeRules(
        boolean breakBlocksToSpawn,
        double blastResistanceLimit,
        int looseBlocksPerSpawn,
        Map<String, Map<Tier, SizeSettings>> mobs) {
    // Obsidian's.
    static final SizeRules DEFAULT = new SizeRules(true, 1200, 256, SizeSettings.DEFAULTS);

    static final Codec<SizeRules> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting(
                                                    "break_blocks_to_spawn",
                                                    Codec.BOOL,
                                                    DEFAULT.breakBlocksToSpawn)
                                            .forGetter(SizeRules::breakBlocksToSpawn),
                                    Settings.setting(
                                                    "blast_resistance_limit",
                                                    Numbers.POSITIVE,
                                                    DEFAULT.blastResistanceLimit)
                                            .forGetter(SizeRules::blastResistanceLimit),
                                    Settings.setting(
                                                    "loose_blocks_per_spawn",
                                                    Codec.intRange(0, 10_000),
                                                    DEFAULT.looseBlocksPerSpawn)
                                            .forGetter(SizeRules::looseBlocksPerSpawn),
                                    Settings.setting("mobs", SizeSettings.ALL, DEFAULT.mobs)
                                            .forGetter(SizeRules::mobs))
                            .apply(i, SizeRules::new));
}
