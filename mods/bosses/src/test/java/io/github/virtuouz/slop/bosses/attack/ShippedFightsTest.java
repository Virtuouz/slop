package io.github.virtuouz.slop.bosses.attack;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.beast.BeastAttacks;
import io.github.virtuouz.slop.bosses.bula.BulaAttacks;
import io.github.virtuouz.slop.bosses.called.CalledMobs;
import io.github.virtuouz.slop.bosses.celophane.CelophaneAttacks;
import io.github.virtuouz.slop.bosses.morwenna.MorwennaAttacks;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The files for bosses that come with the mod, and the kinds they are made of. */
class ShippedFightsTest {
    private static final List<String> FIGHTS =
            List.of("aveline", "bula", "celophane", "morwenna", "morwenna_beast", "placeholder");

    /** Those whose attacks take their clips from a file. */
    private static final List<String> CLIPS = List.of("bula");

    private static final int PHASES = 3;

    @BeforeAll
    static void register() {
        MoveAttack.register();
        BulaAttacks.register();
        CelophaneAttacks.register();
        MorwennaAttacks.register();
        BeastAttacks.register();
        CalledMobs.registerAttack();
    }

    private static JsonObject json(String path) {
        try (InputStream in = ShippedFightsTest.class.getResourceAsStream(path)) {
            assertNotNull(in, path + " is missing");
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                    .getAsJsonObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static JsonObject file(String fight) {
        return json("/data/slop_bosses/boss_fight/" + fight + ".json");
    }

    @Test
    void theyAreRight() {
        for (String fight : FIGHTS) {
            FightReader reader = reader(SlopBosses.id(fight));
            FightLayers.Stack stack =
                    FightLayers.read(List.of(new FightLayers.Layer(fight, file(fight))), reader);
            assertEquals(List.of(), stack.mistakes());
        }
    }

    private static FightReader reader(ResourceLocation fight) {
        return new FightReader(fight, PHASES, AttackKinds::get, BossNumbers.of(fight));
    }

    /** Whoever wants to change something has to find it there. */
    @Test
    void theyNameEverySetting() {
        for (String fight : FIGHTS) {
            JsonObject attacks = file(fight).getAsJsonObject("attacks");
            for (Map.Entry<String, JsonElement> entry : attacks.entrySet()) {
                JsonObject attack = entry.getValue().getAsJsonObject();
                ResourceLocation id =
                        attack.has("kind")
                                ? ResourceLocation.parse(attack.get("kind").getAsString())
                                : SlopBosses.id(fight + "/" + entry.getKey());
                assertEquals(
                        settings(AttackKinds.get(id)).getAsJsonObject().keySet(),
                        attack.getAsJsonObject("settings").keySet(),
                        fight + " " + entry.getKey());
            }
            Codec<?> numbers = BossNumbers.of(SlopBosses.id(fight));
            if (numbers != null) {
                assertEquals(
                        usual(numbers).getAsJsonObject().keySet(),
                        file(fight).getAsJsonObject("boss").keySet(),
                        fight);
            }
        }
    }

    /** All of a kind's settings, by writing down what it reads from nothing. */
    private static JsonElement settings(AttackKind<?> kind) {
        return usual(kind.settings());
    }

    private static <S> JsonElement usual(Codec<S> codec) {
        S usual = codec.parse(JsonOps.INSTANCE, new JsonObject()).getOrThrow();
        return codec.encodeStart(JsonOps.INSTANCE, usual).getOrThrow();
    }

    /** Every attack that kills says what it was. */
    @Test
    void theyHaveDeathMessages() {
        JsonObject lang = json("/assets/slop_bosses/lang/en_us.json");
        assertFalse(AttackKinds.all().isEmpty());
        for (AttackKind<?> kind : AttackKinds.all()) {
            for (ResourceLocation type : kind.damage()) {
                String path =
                        "/data/" + type.getNamespace() + "/damage_type/" + type.getPath() + ".json";
                String message = "death.attack." + json(path).get("message_id").getAsString();
                assertTrue(lang.has(message), kind.id() + " needs " + message);
                assertTrue(lang.has(message + ".player"), kind.id() + " needs one with a player");
            }
        }
    }

    /** The clips are as long as the animations, and each blow falls within its own. */
    @Test
    void theirClipsAreThoseOfTheModel() {
        for (String model : CLIPS) {
            JsonObject clips = json("/assets/slop_bosses/clips/" + model + ".json");
            JsonObject animations =
                    json("/assets/slop_bosses/animations/entity/" + model + ".animation.json")
                            .getAsJsonObject("animations");
            for (String name : clips.keySet()) {
                Clip clip = Clip.of(model, name);
                double seconds =
                        animations.getAsJsonObject(name).get("animation_length").getAsDouble();
                assertEquals(seconds * 20, clip.ticks(), 0.51, name);
                assertTrue(clip.moment() <= clip.ticks(), name);
            }
        }
    }
}
