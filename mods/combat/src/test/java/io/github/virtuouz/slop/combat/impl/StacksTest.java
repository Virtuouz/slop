package io.github.virtuouz.slop.combat.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.combat.api.FullCombo;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class StacksTest {
    private static final ResourceLocation COLOSSUS = ResourceLocation.parse("test:colossus");
    private static final ResourceLocation OTHER = ResourceLocation.parse("test:other");
    private static final FullCombo REWARD = new FullCombo(0.04, 5, 7);

    @Test
    void theyAddUpToTheMost() {
        Stacks stacks = new Stacks();
        assertEquals(1, stacks.factor(COLOSSUS, 0));
        for (int i = 1; i <= 7; i++) {
            stacks.add(COLOSSUS, REWARD, 0);
            assertEquals(1 + 0.04 * Math.min(i, 5), stacks.factor(COLOSSUS, 0), 1.0E-9);
        }
    }

    @Test
    void theyAllRunOutTogether() {
        Stacks stacks = new Stacks();
        stacks.add(COLOSSUS, REWARD, 0);
        stacks.add(COLOSSUS, REWARD, 100);
        assertEquals(2, stacks.count(COLOSSUS, 239));
        assertEquals(0, stacks.count(COLOSSUS, 240));
        // And the next one starts anew.
        stacks.add(COLOSSUS, REWARD, 240);
        assertEquals(1, stacks.count(COLOSSUS, 240));
    }

    @Test
    void theyBelongToOneKindOfWeapon() {
        Stacks stacks = new Stacks();
        stacks.add(COLOSSUS, REWARD, 0);
        assertEquals(1, stacks.factor(OTHER, 1));
        assertEquals(1, stacks.count(COLOSSUS, 1));
        stacks.add(OTHER, REWARD, 2);
        assertEquals(1, stacks.count(OTHER, 2));
        assertEquals(0, stacks.count(COLOSSUS, 2));
        assertTrue(stacks.clear().isPresent());
        assertEquals(0, stacks.count(OTHER, 2));
        assertTrue(stacks.clear().isEmpty());
    }

    @Test
    void aComboIsFullOnceWhateverComesLate() {
        Stacks.Run run = new Stacks.Run(3);
        assertFalse(run.hit(0));
        assertFalse(run.hit(2));
        assertFalse(run.hit(2));
        assertTrue(run.hit(1));
        assertFalse(run.hit(1));
    }
}
