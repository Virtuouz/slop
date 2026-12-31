package io.github.virtuouz.slop.combat.impl.move;

import com.mojang.serialization.Codec;
import java.util.Optional;
import net.minecraft.world.phys.Vec3;

/** A solid box in grip space, in blocks at the calibrated base length. */
public record Volume(Vec3 min, Vec3 max, double power, Optional<Slam> slam) {
    private static final Codec<Double> POWER = Codecs.field("power", 0, 1);
    static final Codec<Volume> CODEC =
            Codecs.record(
                    b ->
                            b.group(
                                            Vec3.CODEC.fieldOf("min").forGetter(Volume::min),
                                            Vec3.CODEC.fieldOf("max").forGetter(Volume::max),
                                            POWER.optionalFieldOf("power", 1.0)
                                                    .forGetter(Volume::power),
                                            Slam.CODEC
                                                    .optionalFieldOf("slam")
                                                    .forGetter(Volume::slam))
                                    .apply(b, Volume::new),
                    v ->
                            v.min.x < v.max.x
                                            && v.min.y < v.max.y
                                            && v.min.z < v.max.z
                                            && Double.isFinite(v.min.length() + v.max.length())
                                    ? null
                                    : "expected finite, ordered box corners");

    /** World dimensions. Power is relative to the blow, independent of direct contact. */
    public record Slam(double radius, double height, double power) {
        static final Codec<Slam> CODEC =
                Codecs.record(
                        b ->
                                b.group(
                                                Codec.DOUBLE
                                                        .fieldOf("radius")
                                                        .forGetter(Slam::radius),
                                                Codec.DOUBLE
                                                        .fieldOf("height")
                                                        .forGetter(Slam::height),
                                                POWER.fieldOf("power").forGetter(Slam::power))
                                        .apply(b, Slam::new),
                        s ->
                                s.radius > 0 && s.height > 0 && Double.isFinite(s.radius + s.height)
                                        ? null
                                        : "expected positive finite slam dimensions");
    }
}
