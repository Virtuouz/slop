package io.github.virtuouz.slop.combat.impl.move;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.impl.data.Loaded;
import java.util.List;
import net.minecraft.nbt.NbtOps;
import org.junit.jupiter.api.Test;

class MoveDataTest {
    @Test
    void anUnreadableFileMustNotTravelAsVersionOne() {
        for (String json : List.of("{}", "{\"version\":1}", "{\"version\":2}", "{\"version\":3}")) {
            var loaded =
                    Loaded.codec(Profile.CODEC)
                            .parse(JsonOps.INSTANCE, JsonParser.parseString(json))
                            .getOrThrow();
            var wire = MoveData.SYNC.encodeStart(NbtOps.INSTANCE, loaded).getOrThrow();
            var received = MoveData.SYNC.parse(NbtOps.INSTANCE, wire).getOrThrow();
            assertEquals(loaded, received);
            if (json.equals("{}") || json.contains("1"))
                assertEquals(Profile.LEGACY, received.value().orElseThrow());
            else assertTrue(received.value().isEmpty() && !received.error().isBlank());
        }
    }
}
