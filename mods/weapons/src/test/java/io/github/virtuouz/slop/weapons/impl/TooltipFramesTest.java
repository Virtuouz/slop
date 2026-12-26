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
        assertEquals(List.of(), TooltipFrames.of(Optional.empty(), Optional.empty()));
    }

    @Test
    void aRolledWeaponWearsItsRarity() {
        assertEquals(ids("rarity/epic"), TooltipFrames.of(Optional.empty(), EPIC));
    }

    @Test
    void aNamedWeaponWearsItsOwnOrTheGrandestThereIs() {
        assertEquals(
                ids("named/gravemaker", "rarity/legendary", "rarity/epic"),
                TooltipFrames.of(HAMMER, EPIC));
        assertEquals(
                ids("named/gravemaker", "rarity/legendary"),
                TooltipFrames.of(HAMMER, Optional.of(id("legendary"))));
    }

    @Test
    void aPacksOwnRarityAndNamedWeaponKeepTheirNamespace() {
        Optional<ResourceLocation> rarity = Optional.of(ResourceLocation.parse("pack:cursed"));
        Optional<ResourceLocation> named = Optional.of(ResourceLocation.parse("pack:spoon"));

        assertEquals(
                List.of(
                        ResourceLocation.parse("pack:named/spoon"),
                        id("rarity/legendary"),
                        ResourceLocation.parse("pack:rarity/cursed")),
                TooltipFrames.of(named, rarity));
    }

    @Test
    void onlyLegendaryAndTheNamedWeaponMove() throws IOException {
        for (String still : List.of("common", "uncommon", "rare", "epic")) {
            assertEquals(1, frames("rarity/" + still), still);
        }
        assertTrue(frames("rarity/legendary") > 1);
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
