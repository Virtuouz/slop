package io.github.virtuouz.slop.testbed;

import static io.github.virtuouz.slop.testbed.SocketKit.Part.*;
import static io.github.virtuouz.slop.testbed.SocketKit.Socket.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Set;
import org.junit.jupiter.api.Test;

class SocketKitTest {
    @Test
    void singleOwnerThroughWhiteEdit() {
        for (int frame = 975; frame < 1385; frame++) {
            var kit = SocketKit.lead(frame).mounts();
            assertEquals(BACK, kit.get(CASE));
            assertEquals(frame < 1115 ? LEFT : RIGHT, kit.get(frame < 1115 ? OBLONG : AMBER));
            assertEquals(frame < 1115 ? RIGHT : LEFT, kit.get(CYAN));
            assertEquals(3, kit.size());
        }
    }

    @Test
    void fittingsStayIndependent() {
        for (var kit : SocketKit.values()) {
            assertEquals(kit.mounts().size(), Set.copyOf(kit.mounts().values()).size());
        }
        assertEquals(HIP, SocketKit.WHEEL.mounts().get(WARM));
        assertEquals(FOREARM, SocketKit.DUELLIST.mounts().get(BRACER));
    }
}
