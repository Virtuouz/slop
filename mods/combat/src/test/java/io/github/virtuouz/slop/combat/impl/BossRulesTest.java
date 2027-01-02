package io.github.virtuouz.slop.combat.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

class BossRulesTest {
    @Test
    void unmarkedAndStrongCanNeverFinishAnArmoredOrBareBar() {
        var rules = BossRules.DEFAULT;
        for (int size = 60; size <= 100; size += 2) {
            for (String name : new String[] {"new", "affix:chain_drag"}) {
                var pool = new StaggerPool();
                for (int tick = 0; tick < 30; tick++) {
                    double gain = rules.gain(name, size, pool.points(), false);
                    assertTrue(pool.fill(tick, gain, size) < 0);
                }
                assertEquals(.9 * size, pool.points(), 1e-8);
                assertEquals(0, rules.gain(name, size, size - 1, false));
                double gain = rules.gain("affix:cleave", size, pool.points(), false);
                assertEquals(0, pool.fill(31, gain, size), 1e-8);
            }
        }
    }

    @Test
    void configurableClassesAndBrokenGuard() {
        String json =
                """
                {"quick":5,"strong":30,"ceiling":0.8,"attacks":{"jab":"quick","charge":"strong","slam":"knockdown"}}
                """;
        var rules =
                BossRules.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
        assertEquals(5, rules.gain("jab", 60, 0, false));
        assertEquals(5, rules.gain("affix:cleave", 60, 0, false));
        assertEquals(30, rules.gain("charge", 60, 0, false));
        assertEquals(60, rules.gain("slam", 60, 0, false));
        assertEquals(30, rules.gain("slam", 60, 0, true));
        assertEquals(8, rules.gain("jab", 60, 40, true));
    }
}
