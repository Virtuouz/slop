package io.github.virtuouz.slop.bosses.reset;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.core.api.config.Settings;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.util.StringRepresentable;

/** {@code config/slop_bosses_reset.json}. */
record ResetSettings(
        ResetMode mode, List<String> alwaysStays, double millisPerTick, int maxStacksPerTick) {
    private static final String NAME = "slop_bosses_reset";

    static final ResetSettings DEFAULT =
            new ResetSettings(
                    ResetMode.EVERYTHING,
                    List.of(
                            "minecraft:dragon_egg",
                            "minecraft:command_block",
                            "minecraft:chain_command_block",
                            "minecraft:repeating_command_block",
                            "minecraft:structure_block",
                            "minecraft:jigsaw",
                            "minecraft:barrier"),
                    3,
                    32);

    private static final Codec<List<String>> BLOCKS =
            Codec.STRING
                    .listOf()
                    .validate(names -> {
                        try {
                            BlockSet.parse(names, "always_stays");
                            return DataResult.success(names);
                        } catch (JsonParseException e) {
                            return DataResult.error(e::getMessage);
                        }
                    });

    private static final Codec<ResetSettings> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting(
                                                    "mode",
                                                    StringRepresentable.fromEnum(ResetMode::values),
                                                    DEFAULT.mode)
                                            .forGetter(ResetSettings::mode),
                                    Settings.setting("always_stays", BLOCKS, DEFAULT.alwaysStays)
                                            .forGetter(ResetSettings::alwaysStays),
                                    Settings.setting(
                                                    "millis_per_tick",
                                                    Codec.doubleRange(0.1, 40),
                                                    DEFAULT.millisPerTick)
                                            .forGetter(ResetSettings::millisPerTick),
                                    Settings.setting(
                                                    "max_stacks_per_tick",
                                                    Codec.intRange(1, 1024),
                                                    DEFAULT.maxStacksPerTick)
                                            .forGetter(ResetSettings::maxStacksPerTick))
                            .apply(i, ResetSettings::new));

    private static ConfigFile<ResetSettings> file;

    static void register() {
        file = ConfigFile.register(NAME, CODEC, DEFAULT);
    }

    static ResetSettings get() {
        return file.get();
    }

    /**
     * The file as it is now, for starting something that deletes. A config file with a mistake
     * would otherwise leave earlier values or the defaults in use.
     *
     * @throws JsonParseException if it has a mistake, also a setting that doesn't exist
     */
    static ResetSettings read() {
        Path path = FabricLoader.getInstance().getConfigDir().resolve(NAME + ".json");
        if (Files.exists(path)) {
            try {
                check(JsonParser.parseString(Files.readString(path)));
            } catch (IOException e) {
                throw new JsonParseException("could not read " + path.getFileName(), e);
            }
        }
        if (!file.load()) {
            throw new JsonParseException(NAME + ".json has a mistake, see the log");
        }
        return file.get();
    }

    static void check(JsonElement json) {
        CODEC.parse(JsonOps.INSTANCE, json)
                .getOrThrow(message -> new JsonParseException(NAME + ".json: " + message));
        JsonObject known =
                CODEC.encodeStart(JsonOps.INSTANCE, DEFAULT).getOrThrow().getAsJsonObject();
        for (String name : json.getAsJsonObject().keySet()) {
            if (!known.has(name)) {
                throw new JsonParseException(NAME + ".json: " + name + " is not a setting");
            }
        }
    }
}
