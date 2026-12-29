package io.github.virtuouz.slop.combat.impl.effect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class FlinchesTest {
    private static final int PLAYER = 1;
    private static final int ZOMBIE = 2;
    private static final int HUSK = 3;

    private final Flinches flinches = new Flinches();
    private final List<String> shown = new ArrayList<>();

    private void hurt(int victim, double now, String name) {
        flinches.hold(PLAYER, victim, now, () -> shown.add(name));
    }

    @Test
    void theFlashAndTheCryWaitForTheBlade() {
        hurt(ZOMBIE, 10, "flash");
        assertTrue(flinches.with(ZOMBIE, () -> shown.add("cry")));
        flinches.met(PLAYER, ZOMBIE, 12.3);
        assertFalse(flinches.show(12.2));
        assertEquals(List.of(), shown);
        assertTrue(flinches.waits(ZOMBIE));
        assertTrue(flinches.show(12.3));
        assertEquals(List.of("flash", "cry"), shown);
        flinches.show(13);
        assertEquals(2, shown.size(), "only once");
        assertFalse(flinches.waits(ZOMBIE));
    }

    @Test
    void painThatNoBladeExplainsHardlyWaits() {
        hurt(ZOMBIE, 10, "thorns");
        flinches.met(PLAYER, HUSK, 12);
        flinches.show(10 + Flinches.PATIENCE);
        assertEquals(List.of("thorns"), shown);
    }

    @Test
    void whoIsntStruckCriesAtOnce() {
        hurt(ZOMBIE, 10, "flash");
        assertFalse(flinches.with(HUSK, () -> shown.add("cry")));
    }

    @Test
    void eachBlowHasItsOwnTime() {
        hurt(ZOMBIE, 10, "first");
        flinches.met(PLAYER, ZOMBIE, 12);
        hurt(ZOMBIE, 11, "second");
        hurt(HUSK, 11, "other");
        flinches.met(PLAYER, ZOMBIE, 13);
        flinches.met(PLAYER, HUSK, 12.5);
        flinches.show(12);
        assertEquals(List.of("first"), shown);
        flinches.show(12.5);
        assertEquals(List.of("first", "other"), shown);
        flinches.show(13);
        assertEquals(List.of("first", "other", "second"), shown);
    }
}
