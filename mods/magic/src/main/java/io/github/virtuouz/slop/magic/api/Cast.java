package io.github.virtuouz.slop.magic.api;

import java.util.Optional;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * One spell being cast, as an action sees it.
 *
 * @param level where it was cast. What a spell leaves running ends when the caster leaves it
 * @param color of the spell, without transparency
 * @param from where something would start to fly: the caster's eyes, or where an action before this
 *     one struck
 * @param look the way it would fly, one block long
 * @param place where it acts: the place the caster aimed at, where it struck, or else their feet
 * @param target on whom it acts, if an action around this one found somebody
 */
public record Cast(
        ServerPlayer caster,
        ServerLevel level,
        ResourceLocation spell,
        int color,
        Source source,
        Grown grown,
        Vec3 from,
        Vec3 look,
        Vec3 place,
        Optional<LivingEntity> target) {
    /** The same against somebody. */
    public Cast on(LivingEntity other) {
        return new Cast(
                caster, level, spell, color, source, grown, from, look, place, Optional.of(other));
    }

    /** The same from a place on, without a target. */
    public Cast at(Vec3 there) {
        return new Cast(
                caster, level, spell, color, source, grown, there, look, there, Optional.empty());
    }

    /** The same, but going another way. */
    public Cast towards(Vec3 way) {
        return new Cast(caster, level, spell, color, source, grown, from, way, place, target);
    }

    /** The way it looks over the ground, one block long. */
    public Vec3 ahead() {
        return ahead(look, caster.getYRot());
    }

    /**
     * @param yaw decides if somebody looks straight up or down
     */
    public static Vec3 ahead(Vec3 look, float yaw) {
        Vec3 flat = look.multiply(1, 0, 1);
        if (flat.lengthSqr() > 1.0E-4) {
            return flat.normalize();
        }
        double angle = Math.toRadians(yaw);
        return new Vec3(-Math.sin(angle), 0, Math.cos(angle));
    }

    /** So many blows as damage. */
    public float damage(double blows) {
        return (float) (grown.of(Grows.DAMAGE, blows) * source.blow());
    }

    public DustParticleOptions dust(float size) {
        return new DustParticleOptions(Vec3.fromRGB24(color).toVector3f(), size);
    }
}
