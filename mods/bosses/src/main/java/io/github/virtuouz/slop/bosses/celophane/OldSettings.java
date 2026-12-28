package io.github.virtuouz.slop.bosses.celophane;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import io.github.virtuouz.slop.bosses.config.DoomSettings;
import io.github.virtuouz.slop.bosses.config.LightningSettings;
import java.util.Map;
import java.util.Optional;
import org.jetbrains.annotations.Nullable;

/**
 * Her numbers were in {@code config/slop_bosses.json} before she had a file of her own. That config
 * held every number, changed or not, so what a server's owner changed is what differs from the
 * defaults of {@link DoomSettings} and {@link LightningSettings}. Only that is laid over her file.
 */
final class OldSettings {
    private OldSettings() {}

    /** What was changed, as a change to her file. */
    static JsonObject changed(Optional<DoomSettings> doom, Optional<LightningSettings> lightning) {
        JsonObject changed = new JsonObject();
        difference(
                all(doom.orElse(DoomSettings.DEFAULT), lightning.orElse(LightningSettings.DEFAULT)),
                all(DoomSettings.DEFAULT, LightningSettings.DEFAULT),
                changed);
        return changed;
    }

    /** All of them, as a change to her file. Nothing of those that aren't given. */
    static JsonObject all(@Nullable DoomSettings doom, @Nullable LightningSettings lightning) {
        JsonObject file = new JsonObject();
        if (doom != null) {
            put(file, "attacks.doom.cooldown_seconds", doom.pauseSeconds());
            String own = "attacks.doom.settings.";
            put(file, own + "hits_per_hand", doom.hitsPerHand());
            put(file, own + "one_hand_strength", doom.oneHandStrength());
            put(file, own + "warning_seconds", doom.warningSeconds());
            put(file, own + "height", doom.height());
            put(file, own + "distance", doom.distance());
            // From one beam to the next, and to the first one.
            put(file, "attacks.face_beam.off", doom.beamSeconds() == 0);
            put(file, "attacks.face_beam.cooldown_seconds", doom.beamSeconds());
            put(file, "attacks.face_beam.first_after_seconds", doom.beamSeconds());
        }
        if (lightning != null) {
            String own = "attacks.lightning.settings.";
            put(file, own + "warning_seconds", lightning.warningSeconds());
            put(file, own + "width", lightning.width());
            put(file, own + "damage", lightning.damage());
            put(file, own + "gap_seconds", lightning.gapSeconds());
            put(file, own + "lead", lightning.lead());
            put(file, "attacks.lightning.off", lightning.pauseSeconds() == 0);
            put(file, "first_pause_seconds", lightning.pauseSeconds());
            // Her phases counted from 0 there. Her file has the first two.
            int rows = lightning.volley() > 1 ? lightning.volleyPhase() + 1 : Integer.MAX_VALUE;
            phase(file, 1, rows <= 1, lightning);
            phase(file, 2, rows <= 2, lightning);
            if (rows > 2 && rows < Integer.MAX_VALUE) {
                phase(file, rows, true, lightning);
            }
        }
        return file;
    }

    /** The same for one boss in a test, which knows only these two and does nothing else. */
    static JsonObject alone(@Nullable DoomSettings doom, @Nullable LightningSettings lightning) {
        JsonObject file = all(doom, lightning);
        if (doom != null || lightning != null) {
            put(file, "attacks." + CelophaneAttacks.FISTS + ".off", true);
        }
        return file;
    }

    private static void phase(JsonObject file, int phase, boolean rows, LightningSettings old) {
        put(
                file,
                "phases." + phase + ".pause_seconds",
                rows ? old.volleyPauseSeconds() : old.pauseSeconds());
        put(
                file,
                "phases." + phase + ".attacks.lightning.settings.strikes",
                rows ? old.volley() : 1);
    }

    private static void difference(JsonObject now, JsonObject usual, JsonObject into) {
        for (Map.Entry<String, JsonElement> entry : now.entrySet()) {
            JsonElement before = usual.get(entry.getKey());
            if (entry.getValue().equals(before)) {
                continue;
            }
            if (entry.getValue().isJsonObject() && before != null) {
                JsonObject inner = new JsonObject();
                difference(entry.getValue().getAsJsonObject(), before.getAsJsonObject(), inner);
                into.add(entry.getKey(), inner);
            } else {
                into.add(entry.getKey(), entry.getValue());
            }
        }
    }

    private static void put(JsonObject file, String path, Object value) {
        String[] names = path.split("\\.");
        JsonObject in = file;
        for (int i = 0; i < names.length - 1; i++) {
            if (!in.has(names[i])) {
                in.add(names[i], new JsonObject());
            }
            in = in.getAsJsonObject(names[i]);
        }
        in.add(
                names[names.length - 1],
                value instanceof Boolean flag
                        ? new JsonPrimitive(flag)
                        : new JsonPrimitive((Number) value));
    }
}
