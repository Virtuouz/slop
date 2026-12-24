package io.github.virtuouz.slop.combat.api;

import static io.github.virtuouz.slop.combat.impl.data.DataCodecs.number;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.combat.SlopCombat;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A narrow strip straight along the look: a thrust.
 *
 * @param length blocks from the eyes. Nothing further away is hit
 * @param width how wide the strip is in blocks
 */
public record Line(double length, double width) implements HitShape {
    public static final ResourceLocation TYPE =
            ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "line");

    static final MapCodec<Line> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    number("length", 0.1, 16)
                                            .fieldOf("length")
                                            .forGetter(Line::length),
                                    number("width", 0, 8).fieldOf("width").forGetter(Line::width))
                            .apply(i, Line::new));

    @Override
    public ResourceLocation type() {
        return TYPE;
    }

    @Override
    public boolean hits(Vec3 origin, float yRot, float xRot, AABB box) {
        double x = Math.clamp(origin.x, box.minX, box.maxX);
        double y = Math.clamp(origin.y, box.minY, box.maxY);
        double z = Math.clamp(origin.z, box.minZ, box.maxZ);
        if (origin.distanceToSqr(x, y, z) > length * length) {
            return false;
        }
        AABB wide = box.inflate(width / 2);
        Vec3 end = origin.add(Vec3.directionFromRotation(xRot, yRot).scale(length));
        return wide.contains(origin) || wide.clip(origin, end).isPresent();
    }

    @Override
    public double range() {
        return length;
    }

    @Override
    public Line longer(double blocks) {
        return new Line(length + blocks, width);
    }
}
