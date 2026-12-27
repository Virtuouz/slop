package io.github.virtuouz.slop.combat.impl.move.hit;

import io.github.virtuouz.slop.combat.impl.move.Field;
import io.github.virtuouz.slop.combat.impl.move.Fighter;
import io.github.virtuouz.slop.combat.impl.move.Target;
import io.github.virtuouz.slop.combat.impl.move.travel.Past;
import java.util.List;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** The world around a fighter in this tick. */
public record WorldField(Fighter fighter) implements Field {
    @Override
    public List<Target> near(AABB box) {
        LivingEntity body = fighter.body();
        // Somebody fast may have been in the box and be out of it by now.
        return body.level().getEntities(body, box.inflate(4), fighter::aims).stream()
                .map(target -> Past.target(body, target))
                .filter(target -> target.from().minmax(target.to()).intersects(box))
                .toList();
    }

    @Override
    public boolean clear(Vec3 from, Vec3 to) {
        LivingEntity body = fighter.body();
        return body.level()
                        .clip(
                                new ClipContext(
                                        from,
                                        to,
                                        ClipContext.Block.COLLIDER,
                                        ClipContext.Fluid.NONE,
                                        body))
                        .getType()
                == HitResult.Type.MISS;
    }

    @Override
    public double eyes() {
        return fighter.body().getEyeHeight();
    }
}
