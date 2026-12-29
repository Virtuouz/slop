package io.github.virtuouz.slop.bosses.celophane;

import io.github.virtuouz.slop.bosses.entity.ArmAim;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Look;
import java.util.Map;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** The body and flinch clocks of Celophane. A shot can play over a hand still falling. */
final class HandBoxes {
    @Nullable private HandRig model;
    private HandPose pose = new HandPose();
    private String body = "";
    private String over = "";
    private int serial;
    private int start;
    private int hit;
    private int blend;
    private float pace = 1;

    Map<String, Vec3> tick(Boss boss) {
        Look look = boss.kind().looks().get(boss.look());
        if (look == null || boss.look().startsWith("arm")) {
            return Map.of();
        }
        HandRig rig = HandRig.of(look.model());
        if (model != rig) {
            model = rig;
            pose = new HandPose();
            body = "";
        }
        int tick = boss.tickCount;
        String animation = boss.animation();
        boolean fresh = serial != boss.animationSerial();
        serial = boss.animationSerial();
        boolean shot = Look.isHandHit(animation);
        boolean once = !shot && rig.clips.containsKey(animation);
        String next = once ? animation : boss.loop();
        if (!once
                && boss.loop().startsWith("doom")
                && Look.finishesDuringDoom(body)
                && tick - start < rig.clips.get(body).ticks()) {
            next = body;
        }
        if (next.isEmpty() && boss.isWeak()) {
            next = "weak";
        }
        if (next.equals("weak")
                && !body.equals("weak")
                && (!body.equals("weak_start") || tick - start < rig.clips.get(body).ticks())) {
            next = "weak_start";
        }
        if (!rig.clips.containsKey(next)) {
            next = "idle";
        }
        boolean restart = once && fresh;
        boolean lightning = next.startsWith("lightning_");
        if (!next.equals(body) || restart) {
            blend = lightning ? Look.blendTicks(body, next) : 0;
            body = next;
            start = tick;
            pace = once ? boss.animationPace() : 1;
        }
        HandRig.Clip clip = rig.clips.get(body);
        double time = Math.max(0, tick - start - blend) * pace;
        if (!once && !body.equals("weak_start")) {
            time %= clip.ticks();
        }

        String overlay = overlay(boss, rig, shot, lightning);
        if (!overlay.equals(over) || shot && fresh) {
            hit = tick;
            over = overlay;
        }
        HandPose.Frame frame = new HandPose.Frame(clip, time, rig.clips.get(over), tick - hit);
        return pose.palms(
                rig,
                frame,
                tick,
                restart,
                blend,
                lightning,
                ArmAim.place(boss, boss.aimSeen(false, 1), look.drawScale(), 1),
                ArmAim.place(boss, boss.aimSeen(true, 1), look.drawScale(), 1));
    }

    private String overlay(Boss boss, HandRig rig, boolean shot, boolean lightning) {
        String animation = boss.animation();
        String overlay = "";
        if (shot) {
            overlay = animation;
        } else if (animation.isEmpty() || lightning) {
            String hurt =
                    boss.loop().startsWith("doom")
                            ? "doom_hurt"
                            : lightning ? "lightning_hurt" : boss.isWeak() ? "weak_hurt" : "hurt";
            if (boss.isFlinching()
                    || over.equals(hurt) && boss.tickCount - hit < rig.clips.get(hurt).ticks()) {
                overlay = hurt;
            }
        }
        return overlay;
    }
}
