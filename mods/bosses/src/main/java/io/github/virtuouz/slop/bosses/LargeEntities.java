package io.github.virtuouz.slop.bosses;

import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.BossPart;
import java.util.Set;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

/**
 * A level's bosses and their parts. The game looks for entities only near the block their feet are
 * in: at most 2 blocks to the side and 4 up. Anything larger is missed by arrows, swords and the
 * crosshair further out, so these are looked at directly, as the game does with the dragon's parts.
 * See {@code LevelMixin}. A level implements this through that mixin.
 */
public interface LargeEntities {
    Set<Entity> slop_bosses$large();

    /** Called on both sides for every entity that enters a level. */
    static void add(Entity entity) {
        if (entity instanceof Boss || entity instanceof BossPart) {
            of(entity.level()).add(entity);
        }
    }

    static void remove(Entity entity) {
        if (entity instanceof Boss || entity instanceof BossPart) {
            of(entity.level()).remove(entity);
        }
    }

    private static Set<Entity> of(Level level) {
        return ((LargeEntities) level).slop_bosses$large();
    }
}
