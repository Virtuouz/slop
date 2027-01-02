package io.github.virtuouz.slop.combat.impl.weapon.dagger;

import org.joml.Vector3f;

public final class DaggerFall {
    private DaggerFall() {}

    /** Open the right tuck along the floor so the toe stays ahead of the folded knee. */
    public static Vector3f sole(Vector3f hip, Vector3f sole) {
        var delta = new Vector3f(sole).sub(hip);
        float reach = delta.length();
        if (reach >= 9) return sole;
        // Match the authored velocity at both ends of the transition.
        float u = Math.max(0, (reach - 7) / 2);
        float length = 8 + u * u;
        float flat = delta.x * delta.x + delta.z * delta.z;
        if (flat < .001f) return sole;
        float scale = (float) Math.sqrt((length * length - delta.y * delta.y) / flat);
        return new Vector3f(hip.x + delta.x * scale, sole.y, hip.z + delta.z * scale);
    }
}
