package io.github.virtuouz.slop.combat.impl.weapon;

import static org.junit.jupiter.api.Assertions.*;

import io.netty.buffer.Unpooled;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class CablesTest {
    @Test
    void bothBoundAndWorldSpansRoundTrip() {
        var point = new Vec3(1, 2, 3);
        var world = new Cables.Start("hand", Vec3.ZERO, point);
        assertEquals(new Cables.Start("hand", Vec3.ZERO, point, 0, 0, false), world);
        var bound = new Cables.Start("line", point, Vec3.ZERO, 257, 731, true);
        var buffer = Unpooled.buffer();
        try {
            Cables.Start.CODEC.encode(buffer, bound);
            Cables.Start.CODEC.encode(buffer, world);
            assertEquals(bound, Cables.Start.CODEC.decode(buffer));
            assertEquals(world, Cables.Start.CODEC.decode(buffer));
            assertFalse(buffer.isReadable());
        } finally {
            buffer.release();
        }
    }
}
