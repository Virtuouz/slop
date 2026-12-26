package io.github.virtuouz.slop.titles.impl.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class SelectionTest {
    private static ResourceLocation id(String id) {
        return ResourceLocation.parse(id);
    }

    private static <T> T read(Codec<T> codec, String json) {
        return codec.parse(JsonOps.INSTANCE, JsonParser.parseString(json.replace('\'', '"')))
                .getOrThrow();
    }

    private static Trigger trigger(String of, String more) {
        return read(
                Trigger.CODEC,
                "{'on': 't:biome', 'of': ['" + of + "'], 'card': {'style': 't:s'}" + more + "}");
    }

    @Test
    void theMostExactTriggerWins() {
        Map<ResourceLocation, Trigger> triggers =
                Map.of(
                        id("t:all"), trigger("*", ", 'priority': 9"),
                        id("t:mod"), trigger("m:*", ""),
                        id("t:tag"), trigger("#m:cold", ""),
                        id("t:one"), trigger("m:peak", ""),
                        id("t:but"), trigger("m:lake", ", 'except': ['m:lake']"));
        assertEquals("t:one", chosen(triggers, "m:peak", true));
        assertEquals("t:tag", chosen(triggers, "m:valley", true));
        assertEquals("t:mod", chosen(triggers, "m:lake", false));
        assertEquals("t:all", chosen(triggers, "n:lake", false));
        assertTrue(Trigger.select(triggers, id("t:other"), id("m:peak"), tag -> true).isEmpty());
    }

    private static String chosen(
            Map<ResourceLocation, Trigger> triggers, String biome, boolean cold) {
        return Trigger.select(triggers, id("t:biome"), id(biome), tag -> cold)
                .orElseThrow()
                .getKey()
                .toString();
    }

    @Test
    void aBarsNameBeatsItsEntity() {
        Map<ResourceLocation, BarFile> bars =
                Map.of(
                        id("t:usual"),
                                read(BarFile.CODEC, "{'entities': ['m:boss'], 'style': 't:s'}"),
                        id("t:second"),
                                read(BarFile.CODEC, "{'names': ['m.boss.second'], 'style': 't:s'}"),
                        id("t:any"), read(BarFile.CODEC, "{'names': ['m.*'], 'style': 't:s'}"));
        List<ResourceLocation> boss = List.of(id("m:boss"));
        assertEquals("t:usual", bar(bars, boss, "m.boss").orElseThrow());
        assertEquals("t:second", bar(bars, boss, "m.boss.second").orElseThrow());
        assertEquals("t:any", bar(bars, List.of(), "m.pet").orElseThrow());
        assertTrue(bar(bars, List.of(), "n.pet").isEmpty());
    }

    private static Optional<String> bar(
            Map<ResourceLocation, BarFile> bars, List<ResourceLocation> entities, String key) {
        return BarFile.select(bars, entities, List.of(key)).map(found -> found.getKey().toString());
    }
}
