package io.github.virtuouz.slop.mobaffixes.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;

/** The highest tier that can spawn at each point of the server's progress. */
public record UnlockRules(Tier start, Tier netherEntered, Tier dragonKilled) {
    static final UnlockRules DEFAULT = new UnlockRules(Tier.IRON, Tier.NETHERITE, Tier.NETHER_STAR);

    static final Codec<UnlockRules> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting("world_start", Tier.CODEC, DEFAULT.start)
                                            .forGetter(UnlockRules::start),
                                    Settings.setting(
                                                    "nether_entered",
                                                    Tier.CODEC,
                                                    DEFAULT.netherEntered)
                                            .forGetter(UnlockRules::netherEntered),
                                    Settings.setting(
                                                    "ender_dragon_killed",
                                                    Tier.CODEC,
                                                    DEFAULT.dragonKilled)
                                            .forGetter(UnlockRules::dragonKilled))
                            .apply(i, UnlockRules::new));

    public Tier highest(boolean enteredNether, boolean killedDragon) {
        Tier highest = start;
        if (enteredNether && netherEntered.compareTo(highest) > 0) {
            highest = netherEntered;
        }
        if (killedDragon && dragonKilled.compareTo(highest) > 0) {
            highest = dragonKilled;
        }
        return highest;
    }
}
