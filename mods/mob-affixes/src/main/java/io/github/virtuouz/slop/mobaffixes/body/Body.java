package io.github.virtuouz.slop.mobaffixes.body;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * The shape and movement of a boss that one standing box can't hold. The mob's own box stays what
 * moves and collides. The parts only take hits, so none of them can get stuck.
 */
public abstract class Body {
    final List<Interaction> parts = new ArrayList<>();
    // Where it was when the parts were last placed.
    Vec3 placedAt;
    float placedYaw;
    // What players with the mod were last told, and whether that is out of date.
    BodyPose told;
    boolean untold = true;

    /** The mob has the body now. Change attributes only with transient modifiers. */
    protected void attach(Mob mob) {}

    /** It loses it again, or is gone. */
    protected void detach(Mob mob) {}

    /**
     * Every tick: movement.
     *
     * @return whether the parts have to be placed again although the mob didn't move or turn
     */
    protected boolean tick(Mob mob) {
        return false;
    }

    /** The parts, always as many and in the same order. */
    protected abstract List<Slot> layout(Mob mob);

    /** How far players with the mod draw the model under the feet, in blocks. */
    protected float sink() {
        return 0;
    }

    /** How far the bone {@code lift} is lowered, in blocks. */
    protected float drop() {
        return 0;
    }

    /** Points along the back from front to rear, seen from the mob's position, for the model. */
    protected List<Vec3> path(Mob mob) {
        return List.of();
    }

    /** A point of the body's own frame: right and ahead as it faces, up from its feet. */
    protected static Vec3 point(Mob mob, double right, double up, double ahead) {
        Vec3 front = Vec3.directionFromRotation(0, mob.yBodyRot);
        return mob.position().add(front.scale(ahead)).add(-front.z * right, up, front.x * right);
    }
}
