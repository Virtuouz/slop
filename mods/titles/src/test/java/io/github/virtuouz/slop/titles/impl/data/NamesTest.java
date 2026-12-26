package io.github.virtuouz.slop.titles.impl.data;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class NamesTest {
    @Test
    void anEpithetIsTheSecondLine() {
        assertArrayEquals(
                new String[] {"Morwenna", "Bride of the Black Sun"},
                Names.split("Morwenna, Bride of the Black Sun"));
        assertArrayEquals(
                new String[] {"\u6697", "\u592a\u967d"}, Names.split("\u6697\u3001\u592a\u967d"));
        assertArrayEquals(new String[] {"Wither"}, Names.split("Wither"));
        assertArrayEquals(new String[] {"Odd,"}, Names.split("Odd,"));
    }

    @Test
    void anIdBecomesAName() {
        assertEquals(
                "Woodland Mansion",
                Names.fromId(ResourceLocation.parse("test:big/woodland_mansion")));
    }
}
