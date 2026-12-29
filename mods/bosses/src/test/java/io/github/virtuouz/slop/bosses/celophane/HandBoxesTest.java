package io.github.virtuouz.slop.bosses.celophane;

import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.bosses.beast.Drawn;
import java.util.List;
import java.util.Map;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class HandBoxesTest {
    @Test
    void bothBoxCentersFollowThePalmsInEveryClip() {
        for (String model : List.of("celophane", "celophane_veil", "celophane_cosmos")) {
            Drawn drawn = new Drawn(model);
            HandRig rig = HandRig.of(model);
            for (String name : drawn.clips().stream().sorted().toList()) {
                String base = under(name);
                HandRig.Clip body = rig.clips.get(base);
                HandRig.Clip hit = base.equals(name) ? null : rig.clips.get(name);
                HandPose pose = new HandPose();
                double worst = 0;
                for (int step = 0; step <= Math.round(drawn.seconds(name) * 40); step++) {
                    double tick = step * 0.5;
                    HandPose.Frame frame = new HandPose.Frame(body, tick, hit, tick);
                    Map<String, Vec3> centers =
                            pose.palms(rig, frame, tick, false, 0, false, null, null);
                    for (String side : DoomHands.SIDES) {
                        String part = "hand_" + side;
                        Vector3d palm = drawn.palm(part, base, name, tick / 20);
                        double gap = centers.get(part).distanceTo(new Vec3(palm.x, palm.y, palm.z));
                        assertTrue(
                                gap <= 0.5,
                                model + " " + name + " " + part + " tick " + tick + " gap " + gap);
                        worst = Math.max(worst, gap);
                    }
                }
                assertTrue(worst < 0.0001, model + " " + name + " " + worst);
            }
        }
    }

    @Test
    void lightningFollowsAnOffCenterTarget() {
        String model = "celophane";
        Drawn drawn = new Drawn(model);
        HandRig rig = HandRig.of(model);
        Vector3f target = new Vector3f(320, 0, -640);
        for (String name : drawn.clips()) {
            if (!name.startsWith("lightning_")) {
                continue;
            }
            HandPose pose = new HandPose();
            for (int tick = 0; tick <= rig.clips.get(name).ticks(); tick++) {
                HandPose.Frame frame = new HandPose.Frame(rig.clips.get(name), tick, null, 0);
                Map<String, Vec3> centers =
                        pose.palms(rig, frame, tick, false, 0, true, target, target);
                for (String side : DoomHands.SIDES) {
                    Vector3d palm = drawn.aimedPalm(side, name, tick / 20.0, new Vector3d(target));
                    double gap =
                            centers.get("hand_" + side)
                                    .distanceTo(new Vec3(palm.x, palm.y, palm.z));
                    assertTrue(gap < 0.5, name + " " + side + " tick " + tick + " gap " + gap);
                }
            }
        }
    }

    private static String under(String name) {
        return switch (name) {
            case "doom_last_hit_left" -> "doom_limp_right";
            case "doom_last_hit_right" -> "doom_limp_left";
            case "doom_hit_left", "doom_hit_right", "doom_hurt" -> "doom";
            case "weak_hurt" -> "weak";
            case "hurt", "lightning_hurt" -> "idle";
            default -> name;
        };
    }
}
