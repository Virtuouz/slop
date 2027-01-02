package io.github.virtuouz.slop.combat.impl.weapon.chainaxe;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class CrowdTest {
    @Test
    void onlyOtherBodiesLoseForceUntilTheChainGoesIdle() {
        var chain = new Crowd();
        var first = UUID.randomUUID();
        var other = UUID.randomUUID();
        assertEquals(1, chain.bite(first, 12));
        assertEquals(1, chain.bite(first, 40));
        assertEquals(.55, chain.bite(other, 76));
        assertEquals(.55, chain.bite(other, 93));
        assertEquals(.55, chain.bite(UUID.randomUUID(), 110));
        assertEquals(1, chain.bite(first, 124));
        assertEquals(1, chain.bite(other, 185));
    }
}
