package io.github.virtuouz.slop.combat.client.pose;

import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.Stance;
import io.github.virtuouz.slop.combat.impl.weapon.Wounds;
import net.minecraft.world.entity.player.Player;
import org.joml.Quaternionf;
import org.joml.Vector3f;

final class AxePose {
    private static final float PIXEL = .9375F / 16;

    private static Limb carry(Limb arm, Vector3f travel) {
        return new Limb(new Vector3f(arm.at()).add(travel), arm.turn(), arm.bend());
    }

    private static Limb plant(Limb leg, float sink, float amount) {
        var hip = new Vector3f(leg.at()).add(0, sink, 0);
        var ankle = leg.point(new Vector3f(0, 10.8F, 0));
        var pole = leg.turn().transform(new Vector3f(0, 0, -1));
        // Use the current ankle each frame. An orbit's stepping foot is never locked to tick zero.
        var bent = Limb.reach(hip, ankle, 10.8F, 6, false, pole, 0);
        return leg.mix(bent, Math.min(1, amount * 4));
    }

    static Stance.Solved wound(Player player, Stance.Solved clean, float partial) {
        float w = Wounds.weight(player, partial);
        if (w <= 0) return clean;
        var delta = Wounds.offset(w, 0);
        var shift = new Vector3f(0, (float) -delta.y, (float) -delta.z).div(PIXEL);
        float sink = .07F * w / PIXEL;
        return new Stance.Solved(
                new Vector3f(clean.neck()).add(shift),
                new Quaternionf(clean.chest()).rotateLocalX((float) Math.toRadians(13 * w)),
                clean.waist(),
                new Quaternionf(clean.head())
                        .rotateLocalX(.18F * w - .16F * Wounds.recoil(player, partial)),
                carry(clean.main(), shift),
                carry(clean.other(), shift),
                plant(clean.mainLeg(), sink, w),
                plant(clean.otherLeg(), sink, w),
                new Vector3f(clean.hips()).add(0, sink, 0),
                clean.followed());
    }
}
