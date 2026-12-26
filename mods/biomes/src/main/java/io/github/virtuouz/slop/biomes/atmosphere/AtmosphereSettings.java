package io.github.virtuouz.slop.biomes.atmosphere;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.virtuouz.slop.biomes.SlopBiomes;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Read only by the player's game. The picture tool can switch it without writing the file. */
public final class AtmosphereSettings {
    private static boolean enabled = true;

    private AtmosphereSettings() {}

    public static boolean enabled() {
        return enabled;
    }

    public static void setEnabled(boolean value) {
        enabled = value;
    }

    public static boolean load(Path path) {
        try {
            if (!Files.exists(path)) {
                Files.createDirectories(path.getParent());
                Files.writeString(path, "{\n  \"enabled\": true\n}\n");
                return true;
            }
            JsonObject file = JsonParser.parseString(Files.readString(path)).getAsJsonObject();
            return !file.has("enabled") || file.get("enabled").getAsBoolean();
        } catch (IOException | RuntimeException e) {
            SlopBiomes.LOGGER.warn(
                    "Could not read or write {}, leaving the extra effects off", path, e);
            return false;
        }
    }
}
