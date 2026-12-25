package io.github.virtuouz.slop.weapons.impl.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import io.github.virtuouz.slop.weapons.api.score.PowerCurve;

/** {@code data/<pack>/slop_weapons/power_curve/default.json}. */
final class CurveData {
    private CurveData() {}

    private static final Codec<PowerCurve.Point> POINT =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Codec.DOUBLE
                                            .fieldOf("score")
                                            .forGetter(PowerCurve.Point::score),
                                    Codec.DOUBLE
                                            .fieldOf("budget")
                                            .forGetter(PowerCurve.Point::budget))
                            .apply(i, PowerCurve.Point::new));

    static final Codec<PowerCurve> CODEC =
            DataCodecs.strict(
                    POINT.listOf()
                            .fieldOf("points")
                            .codec()
                            .comapFlatMap(
                                    points -> {
                                        try {
                                            return DataResult.success(new PowerCurve(points));
                                        } catch (IllegalArgumentException e) {
                                            return DataResult.error(e::getMessage);
                                        }
                                    },
                                    PowerCurve::points),
                    "points");
}
