package io.github.virtuouz.slop.bosses.morwenna;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Her numbers were in {@code config/slop_bosses.json} before she had a file of her own. That config
 * held every number, changed or not, so what a server's owner changed is what differs from {@link
 * MorwennaConfig#DEFAULT}. Only that is laid over her file.
 */
final class OldSettings {
    private OldSettings() {}

    /** What was changed, as a change to her file. */
    static JsonObject changed(Optional<MorwennaConfig> old) {
        JsonObject file = new JsonObject();
        old.ifPresent(config -> carry(json(config), json(MorwennaConfig.DEFAULT), "", file));
        return file;
    }

    /** All of them, as a change to her file. */
    static JsonObject all(MorwennaConfig config) {
        JsonObject file = new JsonObject();
        carry(json(config), new JsonObject(), "", file);
        return file;
    }

    private static JsonObject json(MorwennaConfig config) {
        return MorwennaConfig.CODEC
                .encodeStart(JsonOps.INSTANCE, config)
                .getOrThrow()
                .getAsJsonObject();
    }

    private static void carry(JsonObject now, JsonObject usual, String path, JsonObject file) {
        for (Map.Entry<String, JsonElement> entry : now.entrySet()) {
            String at = path + entry.getKey();
            JsonElement before = usual.get(entry.getKey());
            if (entry.getValue().isJsonObject()) {
                carry(
                        entry.getValue().getAsJsonObject(),
                        before == null ? new JsonObject() : before.getAsJsonObject(),
                        at + ".",
                        file);
            } else if (!entry.getValue().equals(before)) {
                JsonElement value = entry.getValue();
                if (at.equals("dance.range")) {
                    JsonArray range = new JsonArray();
                    range.add(0);
                    range.add(value);
                    value = range;
                }
                for (String to : places(at)) {
                    put(file, to, value);
                }
            }
        }
    }

    /**
     * Where a number is now, or nowhere if there is no such thing any more. The rings that end the
     * dance and answer a crowd were made of its pillars, so what these did to someone is said for
     * the rings too.
     */
    private static List<String> places(String old) {
        return switch (old) {
            case "dance.first_seconds" -> List.of("first_pause_seconds");
            case "dance.pause_seconds" -> List.of("phases.1.pause_seconds");
            case "dance.range" -> List.of("attacks.dance.range");
            case "teleport.pause_seconds" -> List.of("attacks.teleport.cooldown_seconds");
            case "dance.ring_radius", "dance.ring_pillars", "teleport.answer_radius" -> List.of();
            case "teleport.answer_pause_seconds" -> List.of("attacks.answer.cooldown_seconds");
            default -> {
                int dot = old.indexOf('.');
                String group = old.substring(0, dot);
                String name = old.substring(dot + 1);
                if (group.equals("nuns")) {
                    yield List.of("boss.nuns." + name);
                }
                if (name.startsWith("close_")) {
                    yield List.of("boss." + name);
                }
                String own = "attacks." + group + ".settings." + name;
                yield switch (name) {
                    case "pillar.damage", "pillar.fire_seconds", "pillar.fire_resistant_share" -> {
                        String rings = ".settings.rings." + name.substring("pillar.".length());
                        yield List.of(own, "attacks.dance" + rings, "attacks.answer" + rings);
                    }
                    default -> List.of(own);
                };
            }
        };
    }

    private static void put(JsonObject file, String path, JsonElement value) {
        String[] names = path.split("\\.");
        JsonObject in = file;
        for (int i = 0; i < names.length - 1; i++) {
            if (!in.has(names[i])) {
                in.add(names[i], new JsonObject());
            }
            in = in.getAsJsonObject(names[i]);
        }
        in.add(names[names.length - 1], value);
    }
}
