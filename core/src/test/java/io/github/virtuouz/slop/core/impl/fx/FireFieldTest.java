package io.github.virtuouz.slop.core.impl.fx;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import io.github.virtuouz.slop.core.api.fx.FxFile;
import io.github.virtuouz.slop.core.api.fx.FxMistake;
import java.util.Arrays;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class FireFieldTest {
    private static FireField field(String options) throws FxMistake {
        var file =
                FxFile.read(
                        "test:fire",
                        JsonParser.parseString(
                                "{\"layers\":[{\"kind\":\"slop_core:fire\"" + options + "}]}"));
        return new FireField((FirePlan) file.layers().getFirst().plan(), 42);
    }

    @Test
    void badSettings() {
        assertThrows(FxMistake.class, () -> field(",\"pixel\":0"));
        assertThrows(FxMistake.class, () -> field(",\"drag\":1.1"));
        assertThrows(FxMistake.class, () -> field(",\"burn\":0"));
        assertThrows(FxMistake.class, () -> field(",\"flmae\":0"));
    }

    @Test
    void afterReleaseOnlyTheWorldMatters() throws FxMistake {
        FireField moving = field(""), still = field("");
        for (int t = 0; t < 7; t++) {
            Vec3 p = new Vec3(15000000 + t, 0, 0);
            moving.tick(p, p, 0, true);
            Vec3 q = new Vec3(15000000, 0, 0);
            still.tick(q, q, 0, true);
            assertEquals(still.parcels[0].x, moving.parcels[0].x);
            assertEquals(still.parcels[0].y, moving.parcels[0].y);
            assertEquals(still.parcels[0].z, moving.parcels[0].z);
        }
        assertTrue(moving.parcels[0].y > 0);
    }

    @Test
    void lineAndFastTravelFillTheSpaceButTeleportDoesNot() throws FxMistake {
        FireField fire = field(",\"sparks\":false,\"smoke\":0");
        fire.tick(Vec3.ZERO, new Vec3(0, 3, 0), 0, true);
        assertTrue(Arrays.stream(fire.parcels, 0, fire.count).anyMatch(p -> p.y > 2));
        fire.tick(Vec3.ZERO, Vec3.ZERO, 0, true);
        fire.tick(new Vec3(5, 0, 0), new Vec3(5, 0, 0), 0, true);
        for (int i = 0; i < 5; i++) {
            int block = i;
            assertTrue(
                    Arrays.stream(fire.parcels, 0, fire.count)
                            .anyMatch(p -> p.x >= block && p.x < block + 1));
        }
        fire.tick(new Vec3(20, 0, 0), new Vec3(20, 0, 0), 0, true);
        assertFalse(Arrays.stream(fire.parcels, 0, fire.count).anyMatch(p -> p.x > 7 && p.x < 19));
    }

    private static boolean paint(HeatPicture picture, FireField field, float partial) {
        return picture.paint(
                field,
                partial,
                name -> 0,
                new Vec3(0, 0, 10),
                new Vector3f(1, 0, 0),
                new Vector3f(0, 1, 0),
                new Vector3f(0, 0, -1),
                1,
                1);
    }

    @Test
    void drawingExtraFramesOrSkippingThemDoesNotChangeThePicture() throws FxMistake {
        FireField fast = field(""), slow = field("");
        HeatPicture a = new HeatPicture(0), b = new HeatPicture(0);
        for (int t = 0; t < 40; t++) {
            Vec3 p = new Vec3(Math.sin(.4 * t) * 3, 0, Math.cos(.4 * t) * 3);
            fast.tick(p, p, 0, true);
            slow.tick(p, p, 0, true);
            for (int i = 0; i < 4; i++) paint(a, fast, i * .25F);
        }
        assertTrue(paint(a, fast, .87F));
        assertTrue(paint(b, slow, .87F));
        assertTrue(Arrays.stream(a.cover).anyMatch(pixel -> pixel >>> 24 > 200));
        assertArrayEquals(a.cover, b.cover);
        assertArrayEquals(a.light, b.light);
        assertArrayEquals(a.depth, b.depth);
    }

    @Test
    void capsAndCooling() throws FxMistake {
        FireField fire = field(",\"burn\":40");
        for (int level = 0; level <= 2; level++) {
            HeatPicture image = new HeatPicture(level);
            assertEquals(96 >> level, image.size);
            for (int i = 0; i < 200; i++) {
                Vec3 p = new Vec3(i % 2 * 5, 0, 0);
                fire.tick(p, p.add(0, 20, 0), level, true);
                assertTrue(fire.count <= 192 >> level);
            }
            assertTrue(paint(image, fire, .5F));
        }
        for (int i = 0; i < 120; i++) fire.tick(Vec3.ZERO, Vec3.ZERO, 2, false);
        assertEquals(0, fire.count);
        assertFalse(paint(new HeatPicture(2), fire, 0));
    }

    @Test
    void longTrailsSpendTilesInsteadOfStretchingPixels() throws FxMistake {
        FireField fire = field(",\"pixel\":0.05");
        HeatPicture image = new HeatPicture(0);
        for (int t = 0; t < 19; t++) {
            Vec3 at = new Vec3(t * .8 - 7, 0, 0);
            fire.tick(at, at, 0, true);
            assertTrue(paint(image, fire, .9F));
            assertEquals(.05F, image.pixel);
        }
        int left = 100, right = -100;
        for (int i = 0; i < image.tiles; i++) {
            if (!image.occupied[i]) continue;
            left = Math.min(left, image.tileX[i]);
            right = Math.max(right, image.tileX[i]);
            for (int j = 0; j < image.tiles; j++) {
                if (image.tileX[j] == image.tileX[i] + 1 && image.tileY[j] == image.tileY[i]) {
                    assertEquals(image.depth[i * 4 + 1], image.depth[j * 4]);
                    assertEquals(image.depth[i * 4 + 3], image.depth[j * 4 + 2]);
                }
            }
        }
        assertTrue((right - left) * HeatPicture.TILE > image.size);
    }

    @Test
    void fullAtlasKeepsTheNewEndAtEveryLevel() throws FxMistake {
        FireField fire = field(",\"pixel\":0.02");
        for (int t = 0; t < 18; t++) {
            Vec3 at = new Vec3(t - 9, 0, 0);
            fire.tick(at, at, 0, true);
        }
        for (int level = 0; level <= 2; level++) {
            HeatPicture image = new HeatPicture(level);
            assertTrue(paint(image, fire, .99F));
            assertEquals(.02F, image.pixel);
            assertEquals(
                    image.size * image.size, image.tiles * HeatPicture.TILE * HeatPicture.TILE);
            assertTrue(
                    Arrays.stream(image.tileX).max().orElseThrow() * image.pixel * HeatPicture.TILE
                            > 7.5F);
            assertTrue(Arrays.stream(image.cover).anyMatch(pixel -> pixel >>> 24 > 200));
        }
    }

    @Test
    void oneTickOfSmokeCoversItsSweepAndFades() throws FxMistake {
        FireField fire = field(",\"sparks\":false,\"swirl\":0,\"rise\":0");
        Vec3 start = new Vec3(-2, 0, 0), end = new Vec3(2, 0, 0);
        fire.tick(start, start, 0, false);
        fire.tick(end, end, 0, true);
        for (int i = 0; i < 15; i++) fire.tick(end, end, 0, false);
        HeatPicture image = new HeatPicture(0);
        assertTrue(paint(image, fire, .5F));
        // The heat is gone. The cloud still reaches across the middle of the sweep.
        for (int block = -2; block < 2; block++) {
            boolean visible = false;
            for (int k = 0; k < image.tiles; k++) {
                float x = (image.tileX[k] + .5F) * HeatPicture.TILE * image.pixel;
                if (x >= block && x < block + 1 && image.occupied[k]) visible = true;
            }
            assertTrue(visible);
        }
        for (int i = 0; i < 16; i++) fire.tick(end, end, 0, false);
        assertFalse(paint(image, fire, .5F));
    }
}
