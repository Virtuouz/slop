package io.github.virtuouz.slop.weapons.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class TooltipFramesTest {
    private static final Optional<ResourceLocation> EPIC = Optional.of(id("epic"));
    private static final Optional<ResourceLocation> HAMMER = Optional.of(id("gravemaker"));

    @Test
    void anOrdinaryItemWearsNone() {
        for (int tier = 1; tier <= 5; tier++) {
            assertEquals(List.of(), TooltipFrames.of(Optional.empty(), Optional.empty(), tier));
        }
    }

    @Test
    void aRolledWeaponWearsItsRarity() {
        assertEquals(ids("rarity/epic"), TooltipFrames.of(Optional.empty(), EPIC, 4));
    }

    @Test
    void theTopTierComesBeforeTheRarityAndANameBeforeBoth() {
        assertEquals(ids("tier/5", "rarity/epic"), TooltipFrames.of(Optional.empty(), EPIC, 5));
        assertEquals(
                ids("named/gravemaker", "tier/5", "rarity/epic"),
                TooltipFrames.of(HAMMER, EPIC, 5));
        assertEquals(ids("named/gravemaker", "rarity/epic"), TooltipFrames.of(HAMMER, EPIC, 3));
    }

    @Test
    void aPacksOwnRarityAndNamedWeaponKeepTheirNamespace() {
        Optional<ResourceLocation> rarity = Optional.of(ResourceLocation.parse("pack:cursed"));
        Optional<ResourceLocation> named = Optional.of(ResourceLocation.parse("pack:spoon"));

        assertEquals(
                List.of(
                        ResourceLocation.parse("pack:named/spoon"),
                        ResourceLocation.parse("pack:rarity/cursed")),
                TooltipFrames.of(named, rarity, 1));
    }

    @Test
    void onlyTheTopTierAndTheNamedWeaponMove() throws IOException {
        for (String still : List.of("common", "uncommon", "rare", "epic", "legendary")) {
            assertEquals(1, frames("rarity/" + still), still);
        }
        assertTrue(frames("tier/5") > 1);
        assertTrue(frames("named/gravemaker") > 1);
    }

    private static int frames(String style) throws IOException {
        String file = "/assets/slop_weapons/tooltip_styles/" + style + ".json";
        try (InputStream in =
                        Objects.requireNonNull(
                                TooltipFramesTest.class.getResourceAsStream(file), file);
                Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            JsonObject art =
                    JsonParser.parseReader(reader)
                            .getAsJsonObject()
                            .getAsJsonObject("frame")
                            .getAsJsonObject("art");
            return art.has("frames") ? art.get("frames").getAsInt() : 1;
        }
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_weapons", path);
    }

    private static List<ResourceLocation> ids(String... paths) {
        return Arrays.stream(paths).map(TooltipFramesTest::id).toList();
    }
}
