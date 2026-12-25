package io.github.virtuouz.slop.bosses.attack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.entity.Entity;

/**
 * One pass of something that hurts, such as a ring of fire on its way outward. It hits each victim
 * once, or again after a while, however many ticks it touches them.
 */
public final class Pass {
    private final int again;
    private final Map<UUID, Integer> last = new HashMap<>();

    /** Hits each once. */
    public Pass() {
        this(0);
    }

    /**
     * @param again ticks until it hits the same one again, or 0 for never
     */
    public Pass(int again) {
        this.again = again;
    }

    /** Whether it hits them now. If so, they are hit. */
    public boolean hits(Entity victim, int tick) {
        Integer before = last.get(victim.getUUID());
        if (before != null && (again <= 0 || tick - before < again)) {
            return false;
        }
        last.put(victim.getUUID(), tick);
        return true;
    }
}
