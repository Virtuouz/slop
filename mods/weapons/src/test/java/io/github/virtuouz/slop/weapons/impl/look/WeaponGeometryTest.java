package io.github.virtuouz.slop.weapons.impl.look;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class WeaponGeometryTest {
    private static final WeaponLook.Files FILES = WeaponLookTest.SHIPPED;

    private static Optional<ResourceLocation> part(String name) {
        return Optional.of(ResourceLocation.parse("trial:" + name));
    }

    private static WeaponLook.Request request(boolean hammer) {
        return new WeaponLook.Request(
                hammer ? "great_hammer" : "ultra_greatsword",
                part(hammer ? "great_hammer_c" : "coulter"),
                part(hammer ? "great_haft" : "long_handle"),
                Optional.empty(),
                1);
    }

    @Test
    void textureFormsAreSideBySide() {
        var strip = new WeaponLook.Image(5, new int[] {1, 2, 3, 4, 5, 6, 7, 8, 9, 10});
        var selected = WeaponGeometry.column(strip, 1, 2, 3);
        assertEquals(3, selected.argb()[0]);
        assertEquals(8, selected.argb()[1]);
    }

    @Test
    void bothOrNeither() {
        var r = request(false);
        var missing = part("absent");
        for (var one :
                List.of(
                        new WeaponLook.Request(r.item(), missing, r.handle(), Optional.empty(), 1),
                        new WeaponLook.Request(r.item(), r.blade(), missing, Optional.empty(), 1),
                        new WeaponLook.Request(r.item(), r.blade(), r.handle(), part("overlay"), 1),
                        new WeaponLook.Request(
                                r.item(), r.blade(), r.handle(), Optional.empty(), 1, true))) {
            assertTrue(WeaponGeometry.compose(FILES, one, "metal", "metal").isEmpty());
        }
        var mixed = WeaponGeometry.compose(FILES, r, "arcane", "bone").orElseThrow();
        assertTrue(mixed.head().id().getPath().contains("/arcane/"));
        assertTrue(mixed.handle().id().getPath().contains("/bone/"));
        assertTrue(mixed.second().orElseThrow().y < mixed.grip().y);
        assertTrue(mixed.edge().tipX() > mixed.edge().tipY());
    }

    @Test
    void trialPartsAndCalibration() {
        for (boolean hammer : List.of(true, false))
            for (String family : List.of("metal", "bone", "arcane")) {
                var model =
                        WeaponGeometry.compose(FILES, request(hammer), family, family)
                                .orElseThrow();
                var shape = model.outline();
                assertFalse(shape.back().isEmpty());
                assertEquals(0, shape.gripX());
                assertEquals(0, shape.gripY());
                var facts = model.head().facts();
                var calibration =
                        JsonParser.parseString(
                                        FILES.text(
                                                        model.head()
                                                                .id()
                                                                .withPath(p ->
                                                                        p.substring(
                                                                                        0,
                                                                                        p
                                                                                                        .lastIndexOf(
                                                                                                                '/')
                                                                                                + 1)
                                                                                + "calibration.json"))
                                                .orElseThrow())
                                .getAsJsonObject();
                assertEquals(
                        calibration.get("base").getAsDouble(),
                        shape.length() * facts.width(),
                        .001);
                int count = 0;
                boolean glow = false;
                for (var part : List.of(model.handle(), model.head())) {
                    for (var section : part.facts().sections().entrySet()) {
                        var saved =
                                calibration
                                        .getAsJsonObject("sections")
                                        .getAsJsonArray(section.getKey());
                        int i = 0;
                        for (var p : section.getValue().points()) {
                            var at = saved.get(i++).getAsJsonArray();
                            var fromGrip = new Vector3f(p).sub(model.grip()).div(facts.density());
                            assertEquals(-fromGrip.z, at.get(0).getAsFloat(), .00051);
                            assertEquals(-fromGrip.x, at.get(1).getAsFloat(), .00051);
                            assertEquals(fromGrip.y, at.get(2).getAsFloat(), .00051);
                        }
                    }
                    var quads = BoxMesh.of(model, part);
                    count += quads.size();
                    glow |= quads.stream().anyMatch(BoxMesh.Quad::glow);
                    for (var q : quads) {
                        var corners = q.vertices();
                        var a = corners.getFirst().point();
                        var u = new Vector3f(corners.get(1).point()).sub(a);
                        var v = new Vector3f(corners.getLast().point()).sub(a);
                        assertTrue(u.cross(v).dot(q.normal()) > 0);
                        for (var vertex : corners) {
                            assertTrue(
                                    vertex.u() >= 0
                                            && vertex.u() <= 1
                                            && vertex.v() >= 0
                                            && vertex.v() <= 1);
                        }
                    }
                }
                assertEquals(family.equals("arcane") || hammer && family.equals("metal"), glow);
                assertTrue(count > 0);
            }
    }

    @Test
    void sharedFamilyFormsAndBadFacts() {
        var request = request(true);
        var handle = "trial:weapon_models/part/bone/great_haft";
        WeaponLook.Files shared =
                new WeaponLook.Files() {
                    private Optional<ResourceLocation> source(ResourceLocation file) {
                        if (file.toString().startsWith(handle))
                            return Optional.of(
                                    file.withPath(
                                            p -> p.replace("part/bone", "great_hammer/bone")));
                        if (file.getPath().contains("great_haft")) return Optional.empty();
                        return Optional.of(file);
                    }

                    public Optional<WeaponLook.Image> image(ResourceLocation file) {
                        return source(file).flatMap(FILES::image);
                    }

                    public Optional<String> text(ResourceLocation file) {
                        return source(file)
                                .flatMap(FILES::text)
                                .map(s -> s.replace("\"all\"", "\"f35_teeth\""));
                    }
                };
        assertTrue(WeaponGeometry.compose(shared, request, "bone", "bone").isEmpty());
        var ornate =
                new WeaponLook.Request(
                        request.item(), request.blade(), request.handle(), Optional.empty(), 3);
        var whole = WeaponGeometry.compose(shared, ornate, "bone", "bone").orElseThrow();
        assertEquals(handle, whole.handle().id().toString());
        assertTrue(WeaponGeometry.compose(shared, ornate, "bone", "metal").isEmpty());
        var broken =
                new WeaponLook.Files() {
                    public Optional<WeaponLook.Image> image(ResourceLocation file) {
                        return FILES.image(file);
                    }

                    public Optional<String> text(ResourceLocation file) {
                        return FILES.text(file).map(s -> s.replace("\"grip\"", "\"bad\""));
                    }
                };
        assertTrue(WeaponGeometry.compose(broken, request, "metal", "metal").isEmpty());
    }

    @Test
    void tintPreservesTransparentAndPaintedTexels() {
        var whole = WeaponGeometry.compose(FILES, request(true), "metal", "metal").orElseThrow();
        var head = whole.head();
        var colors = MaterialColors.of(0x800000);
        int[] painted = head.paint(colors);
        boolean changed = false;
        for (int i = 0; i < painted.length; i++) {
            int drawn = head.image().argb()[i];
            assertEquals((drawn >>> 24) == 0 ? 0 : colors.color(drawn), painted[i]);
            changed |= drawn != painted[i];
        }
        assertTrue(changed);
    }
}
