package io.github.virtuouz.slop.magic.impl.data;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.magic.impl.spell.BuiltIn;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;

/** The files of this mod, read without the game. */
final class Shipped {
    // Tests run in build/run/test.
    private static final Path DATA =
            Path.of("../../../src/main/resources/data/slop_magic/slop_magic");
    private static boolean ready;

    private Shipped() {}

    /** Call it before any codec is named: some of them need the game's registries. */
    static synchronized void prepare() {
        if (!ready) {
            SharedConstants.tryDetectVersion();
            Bootstrap.bootStrap();
            BuiltIn.registerTypes();
            ready = true;
        }
    }

    static <T> DataResult<T> read(Codec<T> codec, String json) {
        return codec.parse(JsonOps.INSTANCE, JsonParser.parseString(json));
    }

    static <T> Map<String, T> all(String folder, Codec<T> codec) throws IOException {
        Map<String, T> found = new TreeMap<>();
        try (Stream<Path> files = Files.list(DATA.resolve(folder))) {
            for (Path file : files.toList()) {
                String name = file.getFileName().toString().replace(".json", "");
                found.put(name, read(codec, Files.readString(file)).getOrThrow());
            }
        }
        return found;
    }
}
