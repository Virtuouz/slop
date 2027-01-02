package io.github.virtuouz.slop.combat.impl.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.combat.api.Moves;
import io.github.virtuouz.slop.combat.api.StepWay;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/** A shield partner uses the same graph and ability identifiers as a moveset. */
public record ShieldPartner(Counter counter, Punish punish, Moves blows, ResourceLocation ability) {
    public record Punish(double damage, Optional<ResourceLocation> state) {
        static final Codec<Punish> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Codec.doubleRange(1, 5)
                                                .fieldOf("damage")
                                                .forGetter(Punish::damage),
                                        ResourceLocation.CODEC
                                                .optionalFieldOf("state")
                                                .forGetter(Punish::state))
                                .apply(i, Punish::new));
    }

    public record Blow(
            double reach, double angle, double damage, double stagger, int count, int interval) {
        static final Codec<Blow> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Codec.doubleRange(.1, 6)
                                                .fieldOf("reach")
                                                .forGetter(Blow::reach),
                                        Codec.doubleRange(1, 360)
                                                .fieldOf("angle")
                                                .forGetter(Blow::angle),
                                        Codec.doubleRange(0, 5)
                                                .fieldOf("damage")
                                                .forGetter(Blow::damage),
                                        Codec.doubleRange(0, 100)
                                                .fieldOf("stagger")
                                                .forGetter(Blow::stagger),
                                        Codec.intRange(1, 4)
                                                .optionalFieldOf("count", 1)
                                                .forGetter(Blow::count),
                                        Codec.intRange(1, 10)
                                                .optionalFieldOf("interval", 3)
                                                .forGetter(Blow::interval))
                                .apply(i, Blow::new));
    }

    public record Counter(Blow front, Blow side, Blow back) {
        static final Codec<Counter> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Blow.CODEC.fieldOf("front").forGetter(Counter::front),
                                        Blow.CODEC.fieldOf("side").forGetter(Counter::side),
                                        Blow.CODEC.fieldOf("back").forGetter(Counter::back))
                                .apply(i, Counter::new));

        public Blow by(StepWay way) {
            return switch (way) {
                case LEFT, RIGHT -> side;
                case BACK -> back;
                default -> front;
            };
        }
    }

    public static final Codec<ShieldPartner> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Counter.CODEC
                                            .fieldOf("counter")
                                            .forGetter(ShieldPartner::counter),
                                    Punish.CODEC.fieldOf("punish").forGetter(ShieldPartner::punish),
                                    Moves.CODEC.fieldOf("blows").forGetter(ShieldPartner::blows),
                                    ResourceLocation.CODEC
                                            .fieldOf("ability")
                                            .forGetter(ShieldPartner::ability))
                            .apply(i, ShieldPartner::new));
}
