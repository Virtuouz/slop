package io.github.virtuouz.slop.poi.planner.plan;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;

/** One source for both the damage inside and what is seen on the outside. */
public record Damage(
        Pos source, Climate climate, boolean fire, double radius, List<Marker> againstWalls) {
    public Damage {
        againstWalls = List.copyOf(againstWalls);
    }

    public enum Climate {
        MILD,
        COLD,
        DESERT,
        NETHER
    }

    static final Codec<Damage> CODEC =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                                    Pos.CODEC.fieldOf("source").forGetter(Damage::source),
                                    Names.of(Climate.class)
                                            .fieldOf("climate")
                                            .forGetter(Damage::climate),
                                    Codec.BOOL.fieldOf("fire").forGetter(Damage::fire),
                                    Codec.DOUBLE.fieldOf("radius").forGetter(Damage::radius),
                                    Marker.LIST_CODEC
                                            .fieldOf("against_walls")
                                            .forGetter(Damage::againstWalls))
                            .apply(instance, Damage::new));

    /** Fire travels faster along the roof timbers. */
    public double roofReach(int x, int y, int z) {
        return reach(x, y, z) + (fire ? radius * 0.4 : 0);
    }

    /** Distance inside the edge. Fire fans out on its way up, a leak narrows on its way down. */
    public double reach(int x, int y, int z) {
        int rise = y - source.y();
        if (fire && rise < -1) {
            return Double.NEGATIVE_INFINITY;
        }
        double spread =
                fire
                        ? Math.min(radius, 1.8 + Math.max(0, rise) * 0.8)
                        : Math.max(1, radius + Math.min(0, rise) * 0.18);
        int dx = x - source.x();
        int dz = z - source.z();
        return spread - Math.sqrt(dx * dx + dz * dz);
    }
}
