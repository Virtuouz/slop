package io.github.virtuouz.slop.fortune.impl;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import io.github.virtuouz.slop.fortune.SlopFortune;
import java.util.Map;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;

/** The odds from data packs. */
public final class FilesGameTest implements FabricGameTest {
    private static JsonElement json(String text) {
        return JsonParser.parseString(text);
    }

    private static Map<ResourceLocation, JsonElement> files(boolean mistake) {
        return Map.of(
                SlopFortune.id("finds"),
                json(
                        """
                        {"finds": [{"from": 0, "to": 5, "chance": 1}%s]}
                        """
                                .formatted(!mistake ? "" : ", {\"from\": 9}")),
                SlopFortune.id("mobs"),
                json(
                        """
                        {"spawns": ["natural"%s], "usual_score": 100, "scores": {"100": {"iron": 5}}}
                        """
                                .formatted(!mistake ? "" : ", \"nowhere\"")),
                SlopFortune.id("rooms/test"),
                json(
                        """
                        {"minecraft:chests/test": 5%s}
                        """
                                .formatted(!mistake ? "" : ", \"minecraft:other\": \"much\"")),
                SlopFortune.id("ladders/test"),
                json(
                        """
                        {"items": ["minecraft:iron_sword"%s]}
                        """
                                .formatted(!mistake ? "" : ", \"No Item\"")));
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aFileWithAMistakeIsLeftOutWhole(GameTestHelper helper) {
        FortuneFiles.Loaded good = FortuneFiles.read(files(false));
        helper.assertTrue(
                good.finds().steps().size() == 1
                        && good.mobs().spawns().size() == 1
                        && good.rooms().size() == 1
                        && good.ladders().containsKey(Items.IRON_SWORD),
                "Not read: " + good);
        FortuneFiles.Loaded bad = FortuneFiles.read(files(true));
        helper.assertTrue(bad.finds().steps().isEmpty(), "Half of the finds: " + bad.finds());
        helper.assertTrue(bad.mobs().spawns().isEmpty(), "Half of the mobs: " + bad.mobs());
        helper.assertTrue(bad.rooms().isEmpty(), "Half of the rooms: " + bad.rooms());
        helper.assertTrue(bad.ladders().isEmpty(), "Half of a ladder: " + bad.ladders());
        helper.succeed();
    }
}
