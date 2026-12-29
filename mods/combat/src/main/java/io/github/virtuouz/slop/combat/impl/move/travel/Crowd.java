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

    /**
     * Somebody a step might go past.
     *
     * @param id the number of the entity
     * @param foe whether the body may hurt them. Nobody else is passed
     */
    record Body(int id, AABB box, boolean foe) {}

    /** Those in the way of a step who touch the area, each with what a pass has to know. */
    default List<Body> bodies(AABB area) {
        return List.of();
    }

    /** Everybody in its world. */
    static Crowd of(LivingEntity body) {
        return new Crowd() {
            @Override
            public List<AABB> near(AABB area, boolean landing) {
                return body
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

            @Override
            public List<Body> bodies(AABB area) {
                return body
                        .level()
                        .getEntities(body, area, other -> Steps.inTheWay(body, other))
                        .stream()
                        .map(other ->
                                new Body(
                                        other.getId(),
                                        other.getBoundingBox(),
                                        Steps.foe(body, other)))
                        .toList();
            }
        };
    }
}
