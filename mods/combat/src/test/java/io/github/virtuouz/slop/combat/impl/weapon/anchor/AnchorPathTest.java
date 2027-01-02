package io.github.virtuouz.slop.combat.impl.weapon.anchor;

import static org.junit.jupiter.api.Assertions.*;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

final class AnchorPathTest {
    @Test
    void pauseAndAcceleratedRecovery() {
        var path = new AnchorPath();
        var goal = new Vec3(1, 1, 10);
        var last = path.sample(0, 0, "flight", Vec3.ZERO, new Vec3(1, 1, 0), true);
        for (int i = 1; i <= 16; i++) {
            boolean swing = i <= 10;
            var head =
                    path.sample(
                            i <= 4 ? 0 : (i - 4) * .5,
                            i * .25,
                            swing ? "flight" : "guard",
                            Vec3.ZERO,
                            goal,
                            swing);
            assertTrue(head.distanceTo(last) <= (i <= 4 ? 0 : swing ? .225 : .1125));
            last = head;
        }
    }

    @Test
    void interruptedAndCompleteCasts() {
        String[] phases = {"guard", "load", "flight", "catch", "second", "landing", "guard"};
        Vec3[] goal = {
            new Vec3(-1.45, .12, -1.87),
            new Vec3(-2, 1, 0),
            new Vec3(-1, 2, 5),
            new Vec3(-1, .15, 2),
            new Vec3(2, 1, 5),
            new Vec3(1, .1, 2),
            new Vec3(-1.45, .12, -1.87)
        };
        for (int interrupt = -1; interrupt < phases.length; interrupt++) {
            AnchorPath path = new AnchorPath();
            Vec3 last = null, normal = null;
            for (int i = 0; i < phases.length * 48; i++) {
                int index = i / 48;
                if (index == interrupt && i % 48 >= 18) index = 0;
                boolean swing = index != 0;
                Vec3 head = path.sample(i * .25, phases[index], Vec3.ZERO, goal[index], swing);
                assertEquals(
                        head, path.sample(i * .25, phases[index], Vec3.ZERO, goal[index], swing));
                if (last != null) assertTrue(last.distanceTo(head) <= (swing ? .225001 : .112501));
                Vec3 direction = head.subtract(new Vec3(0, 1, 0)).normalize();
                Vec3 next = path.normal(direction);
                if (normal != null) assertTrue(next.dot(normal) >= 0);
                assertEquals(0, next.dot(direction), 1e-6);
                normal = next;
                last = head;
            }
            assertTrue(last.distanceTo(goal[0]) < .1);
        }
    }
}
