package io.github.virtuouz.slop.vigils;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;
import io.github.virtuouz.slop.core.api.event.WorldEvents;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;

/**
 * {@code config/slop_vigils.json}.
 *
 * @param travelSeconds how long leaving takes
 * @param combatTravelSeconds the same in a fight
 * @param combatSeconds how long after a blow a player still counts as in a fight
 * @param hitSetbackSeconds how much of it a hit takes back
 * @param restMinutes between two journeys, while the server runs
 * @param restingSeconds how long a player kneels until a fire knows them
 * @param needsResting without it everybody may travel to every public fire
 * @param stayWithin how far a traveler may be driven from where they knelt down, in blocks
 * @param arriveWithin how far from the fire safe ground is looked for, in blocks
 * @param landSeconds how long a traveler waits for land that isn't loaded
 * @param onlyOwnerBreaks whether a fire can only be taken by whoever placed it
 * @param coin what is about the Ferryman's Obol
 * @param outDuring the events of Slop Events that put out the fires of their dimension
 * @param embers what is about embers
 * @param fromBosses how many campfires lie in each bag of a boss of Slop Bosses
 */
public record VigilsConfig(
        double travelSeconds,
        double combatTravelSeconds,
        double combatSeconds,
        double hitSetbackSeconds,
        double restMinutes,
        double restingSeconds,
        boolean needsResting,
        double stayWithin,
        int arriveWithin,
        double landSeconds,
        boolean onlyOwnerBreaks,
        Coin coin,
        List<ResourceLocation> outDuring,
        Embers embers,
        int fromBosses) {
    /**
     * @param free whether everybody gets one at their first rest
     * @param ingots how much silver one costs at an anvil, next to an ender pearl; 0 for no recipe
     * @param askSeconds how long somebody has to answer
     * @param askAgainSeconds how long the same player can't be asked again without a yes
     */
    public record Coin(boolean free, int ingots, double askSeconds, double askAgainSeconds) {
        static final Coin DEFAULT = new Coin(true, 4, 30, 120);
        static final Codec<Coin> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Settings.setting("free", Codec.BOOL, DEFAULT.free)
                                                .forGetter(Coin::free),
                                        Settings.setting(
                                                        "ingots",
                                                        Codec.intRange(0, 64),
                                                        DEFAULT.ingots)
                                                .forGetter(Coin::ingots),
                                        seconds("ask_seconds", 5, DEFAULT.askSeconds)
                                                .forGetter(Coin::askSeconds),
                                        seconds("ask_again_seconds", 0, DEFAULT.askAgainSeconds)
                                                .forGetter(Coin::askAgainSeconds))
                                .apply(i, Coin::new));
    }

    public static final VigilsConfig DEFAULT =
            new VigilsConfig(
                    8,
                    16,
                    10,
                    2,
                    5,
                    3,
                    true,
                    3,
                    3,
                    20,
                    true,
                    Coin.DEFAULT,
                    List.of(WorldEvents.BLOOD_MOON),
                    Embers.DEFAULT,
                    1);

    public static final Codec<VigilsConfig> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    seconds("travel_seconds", 0.5, DEFAULT.travelSeconds)
                                            .forGetter(VigilsConfig::travelSeconds),
                                    seconds(
                                                    "combat_travel_seconds",
                                                    0.5,
                                                    DEFAULT.combatTravelSeconds)
                                            .forGetter(VigilsConfig::combatTravelSeconds),
                                    seconds("combat_seconds", 0, DEFAULT.combatSeconds)
                                            .forGetter(VigilsConfig::combatSeconds),
                                    seconds("hit_setback_seconds", 0, DEFAULT.hitSetbackSeconds)
                                            .forGetter(VigilsConfig::hitSetbackSeconds),
                                    Settings.setting(
                                                    "rest_minutes",
                                                    Codec.doubleRange(0, 1440),
                                                    DEFAULT.restMinutes)
                                            .forGetter(VigilsConfig::restMinutes),
                                    seconds("resting_seconds", 0, DEFAULT.restingSeconds)
                                            .forGetter(VigilsConfig::restingSeconds),
                                    Settings.setting(
                                                    "needs_resting",
                                                    Codec.BOOL,
                                                    DEFAULT.needsResting)
                                            .forGetter(VigilsConfig::needsResting),
                                    Settings.setting(
                                                    "stay_within",
                                                    Codec.doubleRange(0.5, 16),
                                                    DEFAULT.stayWithin)
                                            .forGetter(VigilsConfig::stayWithin),
                                    Settings.setting(
                                                    "arrive_within",
                                                    Codec.intRange(1, 6),
                                                    DEFAULT.arriveWithin)
                                            .forGetter(VigilsConfig::arriveWithin),
                                    seconds("land_seconds", 0, DEFAULT.landSeconds)
                                            .forGetter(VigilsConfig::landSeconds),
                                    Settings.setting(
                                                    "only_owner_breaks",
                                                    Codec.BOOL,
                                                    DEFAULT.onlyOwnerBreaks)
                                            .forGetter(VigilsConfig::onlyOwnerBreaks),
                                    Settings.setting("coin", Coin.CODEC, DEFAULT.coin)
                                            .forGetter(VigilsConfig::coin),
                                    Settings.setting(
                                                    "out_during",
                                                    ResourceLocation.CODEC.listOf(),
                                                    DEFAULT.outDuring)
                                            .forGetter(VigilsConfig::outDuring),
                                    Settings.setting("embers", Embers.CODEC, DEFAULT.embers)
                                            .forGetter(VigilsConfig::embers),
                                    Settings.setting(
                                                    "from_bosses",
                                                    Codec.intRange(0, 64),
                                                    DEFAULT.fromBosses)
                                            .forGetter(VigilsConfig::fromBosses))
                            .apply(i, VigilsConfig::new));

    /**
     * @param minutes until an ember goes out, while the server runs. 0 for never
     * @param invite whether an ember of the owner lets its user into a private fire
     * @param chests loot tables that may hold an ember of a distant fire
     */
    public record Embers(double minutes, boolean invite, List<ResourceLocation> chests) {
        static final Embers DEFAULT =
                new Embers(
                        60,
                        true,
                        Stream.of(
                                        "minecraft:chests/simple_dungeon",
                                        "minecraft:chests/abandoned_mineshaft",
                                        "minecraft:chests/stronghold_corridor",
                                        "minecraft:chests/pillager_outpost",
                                        "minecraft:chests/nether_bridge",
                                        "minecraft:chests/end_city_treasure",
                                        "slop_poi:chests/chapel",
                                        "slop_poi:chests/study",
                                        "slop_poi:chests/valuables")
                                .map(ResourceLocation::parse)
                                .toList());

        static final Codec<Embers> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Settings.setting(
                                                        "minutes",
                                                        Codec.doubleRange(0, 100_000),
                                                        DEFAULT.minutes)
                                                .forGetter(Embers::minutes),
                                        Settings.setting("invite", Codec.BOOL, DEFAULT.invite)
                                                .forGetter(Embers::invite),
                                        Settings.setting(
                                                        "chests",
                                                        ResourceLocation.CODEC.listOf(),
                                                        DEFAULT.chests)
                                                .forGetter(Embers::chests))
                                .apply(i, Embers::new));
    }

    private static MapCodec<Double> seconds(String name, double least, double usual) {
        return Settings.setting(name, Codec.doubleRange(least, 600), usual);
    }

    /** The same with other rules for embers. */
    public VigilsConfig with(Embers others) {
        return new VigilsConfig(
                travelSeconds,
                combatTravelSeconds,
                combatSeconds,
                hitSetbackSeconds,
                restMinutes,
                restingSeconds,
                needsResting,
                stayWithin,
                arriveWithin,
                landSeconds,
                onlyOwnerBreaks,
                coin,
                outDuring,
                others,
                fromBosses);
    }

    /** How long leaving takes now. */
    public double travelSeconds(boolean fighting) {
        return fighting ? combatTravelSeconds : travelSeconds;
    }
}
