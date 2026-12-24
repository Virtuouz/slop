package io.github.virtuouz.slop.tooltips.impl.style;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class SelectionTest {
    private static final ResourceLocation SWORD = id("netherite_sword");

    private static ResourceLocation id(String path) {
        return ResourceLocation.withDefaultNamespace(path);
    }

    private static Match match(String item, String tag, String rarity, String mod, int priority) {
        return new Match(
                item == null ? List.of() : List.of(id(item)),
                tag == null ? List.of() : List.of(id(tag)),
                rarity == null ? List.of() : List.of(rarity),
                mod == null ? List.of() : List.of(mod),
                priority);
    }

    private static Optional<ResourceLocation> select(Map<ResourceLocation, Match> styles) {
        return Selection.select(styles, SWORD, id("swords")::equals, "rare");
    }

    @Test
    void itemBeatsTagBeatsRarityBeatsMod() {
        Map<ResourceLocation, Match> styles = new HashMap<>();
        styles.put(id("default"), Match.NOTHING);
        assertEquals(Optional.empty(), select(styles));
        styles.put(id("mod"), match(null, null, null, "minecraft", 9));
        assertEquals(Optional.of(id("mod")), select(styles));
        styles.put(id("rarity"), match(null, null, "rare", null, 0));
        assertEquals(Optional.of(id("rarity")), select(styles));
        styles.put(id("tag"), match(null, "swords", null, null, 0));
        assertEquals(Optional.of(id("tag")), select(styles));
        styles.put(id("item"), match("netherite_sword", null, null, null, -1));
        assertEquals(Optional.of(id("item")), select(styles));
    }

    @Test
    void amongEqualsPriorityThenIdDecides() {
        Map<ResourceLocation, Match> styles = new HashMap<>();
        styles.put(id("b"), match(null, null, "rare", null, 0));
        styles.put(id("a"), match(null, null, "rare", null, 0));
        assertEquals(Optional.of(id("a")), select(styles));
        styles.put(id("c"), match(null, null, "rare", null, 1));
        assertEquals(Optional.of(id("c")), select(styles));
    }
}
