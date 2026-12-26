package io.github.virtuouz.slop.bosses.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.bosses.entity.BossKind;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.bosses.entity.Look;
import io.github.virtuouz.slop.bosses.follower.FollowerKind;
import io.github.virtuouz.slop.bosses.follower.FollowerKinds;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

/**
 * Writes what the wiki has to know and only the code says to {@code wiki/facts/bosses.json}: the
 * bosses, their followers, how their models are shown, and the config with its defaults. The wiki
 * is built without Java, so the file is committed.
 */
class WikiFactsTest {
    // Tests run in build/run/test.
    private static final Path FILE = Path.of("../../../../../wiki/facts/bosses.json");

    @Test
    void wikiFactsAreUpToDate() throws IOException {
        String now =
                new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(facts())
                        + "\n";
        String before = Files.exists(FILE) ? Files.readString(FILE) : "";
        if (!now.equals(before)) {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, now);
        }
        assertEquals(before, now, "wiki/facts/bosses.json was old. It is new now: commit it");
    }

    private static JsonObject facts() {
        JsonObject bosses = new JsonObject();
        for (BossKind kind : Bosses.kinds()) {
            // That one is only for trying things out.
            if (!kind.name().equals("placeholder")) {
                JsonObject one = new JsonObject();
                one.add("looks", looks(kind.looks()));
                if (kind.name().equals("morwenna_beast")) {
                    // Its numbers can't be set in the config.
                    one.add(
                            "settings",
                            BossSettings.codec(BossConfig.MORWENNA_BEAST)
                                    .encodeStart(JsonOps.INSTANCE, BossConfig.MORWENNA_BEAST)
                                    .getOrThrow());
                }
                bosses.add(kind.name(), one);
            }
        }
        JsonObject followers = new JsonObject();
        for (FollowerKind kind : FollowerKinds.kinds()) {
            if (!kind.boss().equals("placeholder")) {
                JsonObject one = new JsonObject();
                one.addProperty("boss", kind.boss());
                one.add("looks", looks(kind.looks()));
                followers.add(kind.name(), one);
            }
        }
        JsonObject facts = new JsonObject();
        facts.add("bosses", bosses);
        facts.add("followers", followers);
        facts.add(
                "config",
                BossConfig.CODEC.encodeStart(JsonOps.INSTANCE, BossConfig.DEFAULT).getOrThrow());
        return facts;
    }

    private static JsonObject looks(Map<String, Look> looks) {
        JsonObject all = new JsonObject();
        new TreeMap<>(looks)
                .forEach((name, look) -> {
                    JsonObject one = new JsonObject();
                    one.addProperty("model", look.model());
                    one.addProperty("texture", look.texture());
                    one.addProperty("animations", look.animations());
                    one.addProperty("viewer_skin", look.viewerSkin());
                    one.addProperty("scale", look.drawScale());
                    JsonArray stages = new JsonArray();
                    for (Look.StageBones bones : look.stageBones()) {
                        JsonObject rule = new JsonObject();
                        rule.addProperty("bones", bones.prefix());
                        rule.addProperty("first", bones.first());
                        if (bones.last() != Integer.MAX_VALUE) {
                            rule.addProperty("last", bones.last());
                        }
                        stages.add(rule);
                    }
                    one.add("stages", stages);
                    JsonArray dying = new JsonArray();
                    look.deathStages().forEach(dying::add);
                    one.add("dying", dying);
                    all.add(name, one);
                });
        return all;
    }
}
