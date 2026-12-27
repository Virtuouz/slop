package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.combat.impl.move.Target;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Where somebody was when the attacker saw them. A stub: it always answers with this very tick. The
 * help against delay, up to four ticks and only for creatures that aren't bosses, belongs here.
 */
public final class Past {
    /** Further than this in a tick is no walking but a jump through space. */
    private static final double WARP = 4;

    private Past() {}

    public static Target target(Entity attacker, Entity target) {
        AABB now = target.getBoundingBox();
        Vec3 back = new Vec3(target.xo, target.yo, target.zo).subtract(target.position());
        return new Target(target.getId(), back.length() > WARP ? now : now.move(back), now);
    }
}
