package io.github.virtuouz.slop.bosses.hole;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class HoleLookTest {
    @Test
    void nothingSaidIsDoomsAndThePlainOneStaysPlain() {
        assertEquals(1, HoleLook.DOOM.colors().accentAmount());
        assertEquals(0, HoleLook.DOOM_PLAIN.colors().accentAmount());
        assertEquals(HoleLook.DOOM, read(new JsonObject()));
        var plain = HoleLook.CODEC.encodeStart(JsonOps.INSTANCE, HoleLook.DOOM_PLAIN);
        assertEquals(HoleLook.DOOM_PLAIN, read(plain.getOrThrow().getAsJsonObject()));
    }

    private static HoleLook read(JsonObject settings) {
        return HoleLook.CODEC.parse(JsonOps.INSTANCE, settings).getOrThrow();
    }

    @Test
    void aimedSoThatTheViewerLooksOnTheDiskFromSoHigh() {
        for (Vec3 viewer :
                new Vec3[] {
                    new Vec3(10, -30, 5),
                    new Vec3(0, -30, 0),
                    new Vec3(-4, 0, 0),
                    new Vec3(0, 20, -20)
                }) {
            HoleLook look = HoleLook.DOOM.aimedAt(viewer, 9, 12);
            double sine = look.axis().dot(viewer.normalize());
            assertEquals(Math.sin(Math.toRadians(9)), sine, 1.0E-4, viewer.toString());
        }
    }
}
