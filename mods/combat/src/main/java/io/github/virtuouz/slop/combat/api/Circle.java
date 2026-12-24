package io.github.virtuouz.slop.combat.api;

import static io.github.virtuouz.slop.combat.impl.data.DataCodecs.number;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.combat.SlopCombat;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A flat circle around the attacker or a spot in front: a spin or a slam. It ignores the pitch.
 *
 * @param radius blocks
 * @param offset how far in front of the attacker the middle lies
 * @param height how thick it is in blocks, around the eyes
 */
public record Circle(double radius, double offset, double height) implements HitShape {
    public static final ResourceLocation TYPE =
            ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "circle");

    static final MapCodec<Circle> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    number("radius", 0.1, 16)
                                            .fieldOf("radius")
                                            .forGetter(Circle::radius),
                                    number("offset", 0, 16)
                                            .optionalFieldOf("offset", 0.0)
                                            .forGetter(Circle::offset),
                                    number("height", 0.1, 16)
                                            .optionalFieldOf("height", 3.0)
                                            .forGetter(Circle::height))
                            .apply(i, Circle::new));

    @Override
    public ResourceLocation type() {
        return TYPE;
    }

    @Override
    public boolean hits(Vec3 origin, float yRot, float xRot, AABB box) {
        double yaw = Math.toRadians(yRot);
        double x = origin.x - Math.sin(yaw) * offset;
        double z = origin.z + Math.cos(yaw) * offset;
        return Math.hypot(
                                Math.clamp(x, box.minX, box.maxX) - x,
                                Math.clamp(z, box.minZ, box.maxZ) - z)
                        <= radius
                && box.maxY >= origin.y - height / 2
                && box.minY <= origin.y + height / 2;
    }

    @Override
    public double range() {
        return offset + radius;
    }

    @Override
    public Circle longer(double blocks) {
        return new Circle(radius + blocks, offset, height);
    }
}
