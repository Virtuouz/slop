package io.github.virtuouz.slop.combat.impl.weapon;

import com.google.gson.JsonParser;
import io.github.virtuouz.slop.combat.impl.move.Run;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;

/** Shipped clock tables are shared by prediction and authority, like the weapon rules. */
final class LinkWindows {
    private static final Map<ResourceLocation, Map<String, WeaponRule.Window>> CACHE =
            new ConcurrentHashMap<>();

    static WeaponRule.Window get(Run run) {
        var table = CACHE.computeIfAbsent(run.plan().id(), LinkWindows::read);
        return table.getOrDefault(run.node(), table.get("*"));
    }

    static Map<String, WeaponRule.Window> read(ResourceLocation graph) {
        String path =
                "/assets/"
                        + graph.getNamespace()
                        + "/slop_combat/windows/"
                        + graph.getPath()
                        + ".json";
        try (var stream = LinkWindows.class.getResourceAsStream(path)) {
            if (stream == null) return Map.of();
            var rows = new HashMap<String, WeaponRule.Window>();
            var json =
                    JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
            json.getAsJsonObject()
                    .entrySet()
                    .forEach(entry -> {
                        var row = entry.getValue().getAsJsonObject();
                        rows.put(
                                entry.getKey(),
                                new WeaponRule.Window(
                                        row.get("lead").getAsDouble(),
                                        row.get("buffer").getAsDouble(),
                                        row.get("late").getAsDouble()));
                    });
            return Map.copyOf(rows);
        } catch (IOException | RuntimeException ex) {
            throw new IllegalArgumentException("Invalid link window in " + path, ex);
        }
    }
}
