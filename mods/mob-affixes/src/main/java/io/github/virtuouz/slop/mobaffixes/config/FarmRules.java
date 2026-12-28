package io.github.virtuouz.slop.mobaffixes.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;
import java.util.List;
import java.util.Locale;
import net.minecraft.world.entity.MobSpawnType;

/**
 * What stops mob farms from earning tier rewards.
 *
 * @param radius how near kills are to count as at the same spot, in blocks
 * @param minutes how long a kill counts
 * @param freeKills how many kills at one spot earn in full
 * @param fadingKills over how many more the chance falls to nothing
 * @param exemptSpawns mobs that came this way always earn and never count
 */
public record FarmRules(
        boolean enabled,
        double radius,
        double minutes,
        int freeKills,
        int fadingKills,
        List<MobSpawnType> exemptSpawns) {
    public static final FarmRules DEFAULT =
            new FarmRules(
                    true, 32, 10, 40, 40, List.of(MobSpawnType.STRUCTURE, MobSpawnType.TRIGGERED));

    private static final Codec<MobSpawnType> SPAWN =
            Codec.STRING.comapFlatMap(FarmRules::spawn, FarmRules::name);

    static final Codec<FarmRules> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting("enabled", Codec.BOOL, DEFAULT.enabled)
                                            .forGetter(FarmRules::enabled),
                                    Settings.setting("radius", Numbers.NOT_NEGATIVE, DEFAULT.radius)
                                            .forGetter(FarmRules::radius),
                                    Settings.setting(
                                                    "minutes",
                                                    Numbers.NOT_NEGATIVE,
                                                    DEFAULT.minutes)
                                            .forGetter(FarmRules::minutes),
                                    Settings.setting(
                                                    "free_kills",
                                                    Codec.intRange(0, 10_000),
                                                    DEFAULT.freeKills)
                                            .forGetter(FarmRules::freeKills),
                                    Settings.setting(
                                                    "fading_kills",
                                                    Codec.intRange(0, 10_000),
                                                    DEFAULT.fadingKills)
                                            .forGetter(FarmRules::fadingKills),
                                    Settings.setting(
                                                    "exempt_spawns",
                                                    SPAWN.listOf(),
                                                    DEFAULT.exemptSpawns)
                                            .forGetter(FarmRules::exemptSpawns))
                            .apply(i, FarmRules::new));

    /** The chance that a kill earns, after this many others at its spot. */
    public double chance(int before) {
        return before < freeKills
                ? 1
                : Math.max(0, 1 - (before - freeKills + 1.0) / (fadingKills + 1));
    }

    private static DataResult<MobSpawnType> spawn(String name) {
        for (MobSpawnType reason : MobSpawnType.values()) {
            if (name(reason).equals(name)) {
                return DataResult.success(reason);
            }
        }
        return DataResult.error(() -> "exempt_spawns: no way to spawn is called " + name);
    }

    private static String name(MobSpawnType reason) {
        return reason.name().toLowerCase(Locale.ROOT);
    }
}
