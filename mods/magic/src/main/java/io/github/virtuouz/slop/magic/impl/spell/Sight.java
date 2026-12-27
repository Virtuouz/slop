package io.github.virtuouz.slop.magic.impl.spell;

import io.github.virtuouz.slop.core.api.gear.effect.Effects;
import io.github.virtuouz.slop.magic.api.Cast;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** The first body along a ray, including one the caster is standing in. */
record Sight(Vec3 end, @Nullable Entity hit) {
    @Nullable
    static LivingEntity body(Entity entity) {
        return entity instanceof LivingEntity living
                ? living
                : entity instanceof EnderDragonPart part ? part.parentMob : null;
    }

    static boolean mayHit(Cast cast, Entity entity) {
        LivingEntity target = body(entity);
        return target != null
                && target.isAlive()
                && entity.canBeHitByProjectile()
                && Effects.mayHarm(cast.caster(), target);
    }

    static Sight along(Cast cast, Vec3 from, Vec3 look, double range) {
        Vec3 to = from.add(look.scale(range));
        if (!cast.level().isLoaded(BlockPos.containing(to))) return new Sight(from, null);
        Vec3 end =
                cast.level()
                        .clip(
                                new ClipContext(
                                        from,
                                        to,
                                        ClipContext.Block.COLLIDER,
                                        ClipContext.Fluid.NONE,
                                        cast.caster()))
                        .getLocation();
        Entity first = null;
        for (Entity entity :
                cast.level()
                        .getEntities(
                                cast.caster(),
                                new AABB(from, end).inflate(1),
                                e ->
                                        e.getRootVehicle() != cast.caster().getRootVehicle()
                                                && (e instanceof Wick || mayHit(cast, e)))) {
            AABB box = entity.getBoundingBox();
            if (box.contains(from)) return new Sight(from, entity);
            var hit = box.clip(from, end);
            if (hit.isPresent()) {
                end = hit.get();
                first = entity;
            }
        }
        return new Sight(end, first);
    }
}
