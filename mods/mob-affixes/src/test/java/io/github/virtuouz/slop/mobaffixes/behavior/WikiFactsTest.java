package io.github.virtuouz.slop.mobaffixes.behavior;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.github.virtuouz.slop.mobaffixes.config.AffixConfig;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import net.minecraft.SharedConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.Test;

/**
 * Writes what the wiki has to know and only the code says to {@code wiki/facts/mob-affixes.json}.
 * The wiki is built without Java, so the file is committed.
 */
class WikiFactsTest {
    // Tests run in build/run/test.
    private static final Path FILE = Path.of("../../../../../wiki/facts/mob-affixes.json");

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
        assertEquals(before, now, "wiki/facts/mob-affixes.json was old. It is new now: commit it");
    }

    private static JsonObject facts() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        Behaviors.register();
        JsonArray keywords = new JsonArray();
        for (Keyword keyword : Keywords.all()) {
            JsonObject one = new JsonObject();
            one.addProperty("id", keyword.id());
            one.addProperty("kind", keyword.kind().name().toLowerCase(Locale.ROOT));
            one.addProperty("text", keyword.text());
            one.add("mobs", names(keyword.mobs().stream().map(ResourceLocation::getPath).toList()));
            one.add(
                    "not_for",
                    names(keyword.unusableBy().stream().map(ResourceLocation::getPath).toList()));
            if (keyword.abilityTier() != null) {
                one.addProperty("tier", keyword.abilityTier().getSerializedName());
                one.addProperty("active", Abilities.activeNames().contains(keyword.id()));
            }
            one.add("clashes", names(List.copyOf(keyword.clashes())));
            if (!Behaviors.moveNames(keyword).isEmpty()) {
                JsonArray moves = new JsonArray();
                Behaviors.moveNames(keyword).forEach(moves::add);
                one.add("moves", moves);
                one.add("grown", grown(keyword));
            }
            keywords.add(one);
        }
        JsonObject facts = new JsonObject();
        facts.add("keywords", keywords);
        return facts;
    }

    /** What a boss's distances and warnings come to at its size, where that isn't the config's. */
    private static JsonObject grown(Keyword title) {
        AffixConfig config = AffixConfig.DEFAULT;
        ResourceLocation mob = title.mobs().iterator().next();
        JsonObject tiers = new JsonObject();
        for (Tier tier : List.of(Tier.NETHERITE, Tier.NETHER_STAR)) {
            double growth =
                    config.sizes().mobs().get(mob.toString()).get(tier).scale()
                            / Behaviors.designSize(title);
            Values values = new Values(title, growth);
            JsonObject changed = new JsonObject();
            for (String name : title.values().keySet().stream().sorted().toList()) {
                double usual = title.values().get(name);
                double now =
                        name.endsWith("_windup_seconds")
                                ? values.ticks(name) / 20.0
                                : values.get(name);
                if (title == Keywords.VOID_HERALD && name.endsWith("_windup_seconds")) {
                    now = VoidHeraldMoves.warning(tier, values, name) / 20.0;
                } else if (title == Keywords.VOID_HERALD && name.equals("swipe_damage")) {
                    now = VoidHeraldMoves.swipeDamage(tier, values);
                }
                if (title == Keywords.WALKING_CATACLYSM && name.equals("headbutt_windup_seconds")) {
                    now = CataclysmMoves.headbuttWarning(tier, values) / 20.0;
                }
                if (title == Keywords.WALKING_CATACLYSM && name.equals("headbutt_damage")) {
                    changed.addProperty(name, CataclysmMoves.headbuttDamage(tier, values));
                } else if (Math.abs(now - usual) > 0.01) {
                    changed.addProperty(name, Math.round(now * 100) / 100.0);
                }
            }
            tiers.add(tier.getSerializedName(), changed);
        }
        return tiers;
    }

    private static JsonArray names(List<String> list) {
        JsonArray array = new JsonArray();
        list.stream().sorted().forEach(array::add);
        return array;
    }
}
