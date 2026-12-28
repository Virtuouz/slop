package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.combat.impl.Steps;
import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;

/** Who else is around a body. */
@FunctionalInterface
public interface Crowd {
    /**
     * @param landing whether the body wants to come down here. A step goes through its own pets,
     *     but nobody lands in one
     * @return the boxes of those who touch the area
     */
    List<AABB> near(AABB area, boolean landing);

    /** Everybody in its world. */
    static Crowd of(LivingEntity body) {
        return (area, landing) ->
                body
                        .level()
                        .getEntities(
                                body,
                                area,
                                other ->
                                        landing
                                                ? Steps.stands(body, other)
                                                : Steps.inTheWay(body, other))
                        .stream()
                        .map(Entity::getBoundingBox)
                        .toList();
    }
}
