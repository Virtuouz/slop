package io.github.virtuouz.slop.combat.impl.move;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import io.github.virtuouz.slop.combat.impl.move.Profile.Condition;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/** An empty list denotes the original scalar binding. Only object bindings redirect playback. */
public record Carry(ResourceLocation animation, List<Row> rows) {
    public record Row(List<Condition> when, String pose) {
        static final Codec<Row> CODEC =
                Codecs.record(
                        b ->
                                b.group(
                                                Condition.CODEC
                                                        .listOf()
                                                        .optionalFieldOf("when", List.of())
                                                        .forGetter(Row::when),
                                                Codecs.NAME.fieldOf("pose").forGetter(Row::pose))
                                        .apply(b, Row::new),
                        Row::problem);

        private String problem() {
            var facts = EnumSet.noneOf(Condition.class);
            for (var condition : when) {
                if (!facts.add(condition)) return "duplicate stance condition " + condition;
                switch (condition) {
                    case STANDING,
                            KNEELING,
                            PRONE,
                            AIRBORNE,
                            STRUCK_STANDING,
                            STRUCK_KNEELING,
                            STRUCK_PRONE,
                            STRUCK_AIRBORNE,
                            HURT,
                            BLOCKED,
                            WALL,
                            WEAPON_STOP,
                            PERFECT,
                            WHIFF,
                            HELD,
                            AIR_READY,
                            ROLL,
                            PERFECT_DODGE -> {
                        return "not a stance condition: " + condition;
                    }
                    default -> {}
                }
            }
            imply(facts);
            for (var group :
                    List.of(
                            Set.of(Condition.AIR, Condition.SUPPORTED),
                                    Set.of(Condition.AIR, Condition.WADING, Condition.SWIMMING),
                            Set.of(Condition.MOVED, Condition.STOPPED),
                                    Set.of(Condition.RISING, Condition.FALLING),
                            Set.of(Condition.IDLE, Condition.FORWARD, Condition.BACK),
                                    Set.of(Condition.IDLE, Condition.LEFT, Condition.RIGHT)))
                if (group.stream().filter(facts::contains).count() > 1)
                    return "impossible stance " + when;
            return null;
        }

        private static void imply(Set<Condition> facts) {
            if (facts.contains(Condition.PLUNGE)) facts.add(Condition.FALLING);
            if (facts.contains(Condition.RISING)
                    || facts.contains(Condition.FALLING)
                    || facts.contains(Condition.HOP)) facts.add(Condition.AIR);
            if (facts.contains(Condition.LANDED_HOP) || facts.contains(Condition.LANDED_SPRINT))
                facts.add(Condition.LANDED);
            if (facts.contains(Condition.LANDED) || facts.contains(Condition.SLIDE))
                facts.add(Condition.SUPPORTED);
            if (facts.contains(Condition.SLIDE)) facts.add(Condition.CROUCH);
        }
    }

    public static final Codec<List<Row>> ROWS =
            Row.CODEC
                    .listOf(1, 64)
                    .validate(rows -> {
                        if (!rows.getLast().when.isEmpty())
                            return DataResult.error(() -> "stance needs unconditional last row");
                        for (int i = 0; i < rows.size(); i++) {
                            var row = rows.get(i);
                            var facts = EnumSet.noneOf(Condition.class);
                            facts.addAll(row.when);
                            Row.imply(facts);
                            for (int j = 0; j < i; j++)
                                if (facts.containsAll(rows.get(j).when))
                                    return DataResult.error(() -> "unreachable stance " + row.pose);
                        }
                        return DataResult.success(rows);
                    });

    static Codec<Carry> codec(Codec<ResourceLocation> id) {
        Codec<Carry> object =
                Codecs.record(
                        b ->
                                b.group(
                                                id.fieldOf("animation").forGetter(Carry::animation),
                                                ROWS.fieldOf("rows").forGetter(Carry::rows))
                                        .apply(b, Carry::new),
                        v -> null);
        return Codec.either(id, object)
                .xmap(
                        value -> value.map(name -> new Carry(name, List.of()), v -> v),
                        value ->
                                value.rows.isEmpty()
                                        ? Either.left(value.animation)
                                        : Either.right(value));
    }

    public static String select(List<Row> rows, Set<Condition> facts) {
        for (var row : rows) if (facts.containsAll(row.when)) return row.pose;
        throw new IllegalArgumentException("missing default stance");
    }
}
