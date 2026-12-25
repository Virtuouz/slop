package io.github.virtuouz.slop.combat.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class RollConfigTest {
    @Test
    void onlyThePriceOfARollChanges() {
        RollConfig usual = RollConfig.DEFAULT;
        assertEquals(usual, usual.costing(1));
        RollConfig dear = usual.costing(1.3);
        assertEquals(32.5, dear.cost());
        assertEquals(usual.distance(), dear.distance());
        assertEquals(usual.seconds(), dear.seconds());
        assertEquals(usual.protectionSeconds(), dear.protectionSeconds());
        assertEquals(usual.restSeconds(), dear.restSeconds());
    }
}
