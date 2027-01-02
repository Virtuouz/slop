package io.github.virtuouz.slop.combat.impl.move;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;

/** Piecewise linear contact response. Push and boss points still spend the blow's budget. */
public record Response(double speed, double push, double ticks, double points) {
    private static final Codec<Response> POINT =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Codecs.field("blocks_per_second", 0, 1000)
                                            .fieldOf("blocks_per_second")
                                            .forGetter(Response::speed),
                                    Codecs.field("push", 0, 10)
                                            .fieldOf("push")
                                            .forGetter(Response::push),
                                    Codecs.field("ticks", 0, 100)
                                            .fieldOf("ticks")
                                            .forGetter(Response::ticks),
                                    Codecs.field("boss_points", 0, 40)
                                            .fieldOf("boss_points")
                                            .forGetter(Response::points))
                            .apply(i, Response::new));
    static final Codec<List<Response>> CURVE =
            POINT.listOf()
                    .validate(rows -> {
                        double previous = -1;
                        for (var row : rows) {
                            if (row.speed <= previous)
                                return DataResult.error(() -> "Expected increasing contact speeds");
                            previous = row.speed;
                        }
                        return DataResult.success(rows);
                    });

    public static Response at(List<Response> rows, double speed) {
        Response a = rows.getFirst();
        if (speed <= a.speed) return a;
        for (int i = 1; i < rows.size(); i++) {
            Response b = rows.get(i);
            if (speed <= b.speed) {
                double f = (speed - a.speed) / (b.speed - a.speed);
                return new Response(
                        speed,
                        a.push + (b.push - a.push) * f,
                        a.ticks + (b.ticks - a.ticks) * f,
                        a.points + (b.points - a.points) * f);
            }
            a = b;
        }
        return a;
    }
}
