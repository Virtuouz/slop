package io.github.virtuouz.slop.core.impl.trait;

import static io.github.virtuouz.slop.core.api.gear.DataCodecs.number;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import java.util.List;
import java.util.Optional;

/**
 * What a metal does on a whole weapon, or as four pieces of armor. Less of it does as much less.
 *
 * @param charge what builds up and is lost again, if anything does
 * @param dealt changes the damage of the player's own hits
 * @param taken changes the damage the player takes
 * @param healing added to the factor on what heals the player, so -0.5 is half
 * @param rollCost added to the factor on a roll's stamina
 * @param moreRolls rolls that may follow at once. Parts of several pieces add up, and only whole
 *     ones count
 * @param store takes a part of each blow and gives it back later
 * @param shadow repeats the last blow
 */
public record Rule(
        Optional<Charge> charge,
        Change dealt,
        Change taken,
        double healing,
        double rollCost,
        double moreRolls,
        Optional<Store> store,
        Optional<Shadow> shadow) {
    public static final Rule NONE =
            new Rule(
                    Optional.empty(),
                    Change.NONE,
                    Change.NONE,
                    0,
                    0,
                    0,
                    Optional.empty(),
                    Optional.empty());

    /**
     * @param most how many whole swings or other events fill it
     * @param seconds how long it stays after it last grew
     * @param on what adds one
     * @param spent what takes one
     * @param lost what takes all
     */
    public record Charge(
            int most,
            double seconds,
            List<TraitEvent> on,
            List<TraitEvent> spent,
            List<TraitEvent> lost) {
        static final Codec<Charge> CODEC =
                DataCodecs.strict(
                        RecordCodecBuilder.create(i ->
                                i.group(
                                                Codec.intRange(1, 100)
                                                        .fieldOf("most")
                                                        .forGetter(Charge::most),
                                                number("seconds", 0.1, 60)
                                                        .fieldOf("seconds")
                                                        .forGetter(Charge::seconds),
                                                TraitEvent.CODEC
                                                        .listOf(1, 6)
                                                        .fieldOf("on")
                                                        .forGetter(Charge::on),
                                                TraitEvent.CODEC
                                                        .listOf()
                                                        .optionalFieldOf("spent", List.of())
                                                        .forGetter(Charge::spent),
                                                TraitEvent.CODEC
                                                        .listOf()
                                                        .optionalFieldOf("lost", List.of())
                                                        .forGetter(Charge::lost))
                                        .apply(i, Charge::new)),
                        "most",
                        "seconds",
                        "on",
                        "spent",
                        "lost");

        long ticks() {
            return Math.round(seconds * 20);
        }
    }

    /**
     * A change of a factor, where 0.1 is a tenth more. The three are added.
     *
     * @param charged at a full charge, and as much less at a smaller one
     * @param healthLost with no health left, and as much less with some
     */
    public record Change(double always, double charged, double healthLost) {
        static final Change NONE = new Change(0, 0, 0);
        static final Codec<Change> CODEC =
                DataCodecs.strict(
                        RecordCodecBuilder.create(i ->
                                i.group(
                                                number("always", -0.9, 2)
                                                        .optionalFieldOf("always", 0.0)
                                                        .forGetter(Change::always),
                                                number("charged", -0.9, 2)
                                                        .optionalFieldOf("charged", 0.0)
                                                        .forGetter(Change::charged),
                                                number("health_lost", -0.9, 2)
                                                        .optionalFieldOf("health_lost", 0.0)
                                                        .forGetter(Change::healthLost))
                                        .apply(i, Change::new)),
                        "always",
                        "charged",
                        "health_lost");

        double at(double charge, double lost) {
            return always + charged * charge + healthLost * lost;
        }
    }

    /**
     * It never holds more than one combo: of each blow only what the hardest hit victim was spared,
     * and it is released or lost as the combo ends.
     *
     * @param part of each blow that is kept back
     * @param returns how much of what was kept comes back, where 1 is all
     * @param most the most that is kept, in the damage of the hardest blow it came from
     * @param on what releases it
     * @param lost what takes it away
     */
    public record Store(
            double part, double returns, double most, TraitEvent on, List<TraitEvent> lost) {
        static final Codec<Store> CODEC =
                DataCodecs.strict(
                        RecordCodecBuilder.create(i ->
                                i.group(
                                                number("part", 0.01, 0.9)
                                                        .fieldOf("part")
                                                        .forGetter(Store::part),
                                                number("returns", 0, 2)
                                                        .fieldOf("returns")
                                                        .forGetter(Store::returns),
                                                number("most", 0.1, 5)
                                                        .fieldOf("most")
                                                        .forGetter(Store::most),
                                                TraitEvent.CODEC.fieldOf("on").forGetter(Store::on),
                                                TraitEvent.CODEC
                                                        .listOf()
                                                        .optionalFieldOf("lost", List.of())
                                                        .forGetter(Store::lost))
                                        .apply(i, Store::new)),
                        "part",
                        "returns",
                        "most",
                        "on",
                        "lost");
    }

    /**
     * @param damage part of the last blow's
     * @param seconds until it strikes
     * @param on what leaves it behind
     */
    public record Shadow(double damage, double seconds, TraitEvent on) {
        static final Codec<Shadow> CODEC =
                DataCodecs.strict(
                        RecordCodecBuilder.create(i ->
                                i.group(
                                                number("damage", 0.01, 1)
                                                        .fieldOf("damage")
                                                        .forGetter(Shadow::damage),
                                                number("seconds", 0.05, 5)
                                                        .fieldOf("seconds")
                                                        .forGetter(Shadow::seconds),
                                                TraitEvent.CODEC
                                                        .fieldOf("on")
                                                        .forGetter(Shadow::on))
                                        .apply(i, Shadow::new)),
                        "damage",
                        "seconds",
                        "on");
    }

    static final Codec<Rule> CODEC =
            DataCodecs.strict(
                    RecordCodecBuilder.<Rule>create(i ->
                                    i.group(
                                                    Charge.CODEC
                                                            .optionalFieldOf("charge")
                                                            .forGetter(Rule::charge),
                                                    Change.CODEC
                                                            .optionalFieldOf("dealt", Change.NONE)
                                                            .forGetter(Rule::dealt),
                                                    Change.CODEC
                                                            .optionalFieldOf("taken", Change.NONE)
                                                            .forGetter(Rule::taken),
                                                    number("healing", -1, 1)
                                                            .optionalFieldOf("healing", 0.0)
                                                            .forGetter(Rule::healing),
                                                    number("roll_cost", -0.9, 2)
                                                            .optionalFieldOf("roll_cost", 0.0)
                                                            .forGetter(Rule::rollCost),
                                                    number("more_rolls", 0, 1)
                                                            .optionalFieldOf("more_rolls", 0.0)
                                                            .forGetter(Rule::moreRolls),
                                                    Store.CODEC
                                                            .optionalFieldOf("store")
                                                            .forGetter(Rule::store),
                                                    Shadow.CODEC
                                                            .optionalFieldOf("shadow")
                                                            .forGetter(Rule::shadow))
                                            .apply(i, Rule::new))
                            .validate(Rule::check),
                    "charge",
                    "dealt",
                    "taken",
                    "healing",
                    "roll_cost",
                    "more_rolls",
                    "store",
                    "shadow");

    private static DataResult<Rule> check(Rule rule) {
        boolean charged = rule.dealt.charged != 0 || rule.taken.charged != 0;
        return charged && rule.charge.isEmpty()
                ? DataResult.error(() -> "charged: needs a charge")
                : DataResult.success(rule);
    }
}
