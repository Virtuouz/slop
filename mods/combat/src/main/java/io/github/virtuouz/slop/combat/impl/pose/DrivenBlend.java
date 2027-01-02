package io.github.virtuouz.slop.combat.impl.pose;

import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Carry forward the last displayed velocity while joining a driven joint to a fall. */
public record DrivenBlend(Vector3f at, Quaternionf rotation) {
    public DrivenBlend release(
            DrivenBlend previous, float interval, DrivenBlend goal, float ticks, float duration) {
        float t = Math.clamp(ticks / duration, 0, 1);
        float w = t * t * (3 - 2 * t);
        var v = new Vector3f(at).sub(previous.at).div(Math.max(.05f, interval));
        if (v.length() > .55f) v.normalize(.55f);
        var p = new Vector3f(at).lerp(goal.at, w).fma(ticks * (1 - t) * (1 - t), v);
        return new DrivenBlend(p, new Quaternionf(rotation).slerp(goal.rotation, w));
    }
}
