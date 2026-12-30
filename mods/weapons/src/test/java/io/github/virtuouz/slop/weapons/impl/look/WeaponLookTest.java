package io.github.virtuouz.slop.weapons.impl.look;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.core.api.look.Picture;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class WeaponLookTest {
    // Model inputs at 189dabded, before deep pictures. Include the small icon and hand position.
    @Test
    void shippedModels() {
        var images = new java.util.HashMap<ResourceLocation, Optional<WeaponLook.Image>>();
        WeaponLook.Files cached =
                new WeaponLook.Files() {
                    public Optional<WeaponLook.Image> image(ResourceLocation file) {
                        return images.computeIfAbsent(file, SHIPPED::image);
                    }

                    public Optional<String> text(ResourceLocation file) {
                        return SHIPPED.text(file);
                    }
                };
        var kinds = new java.util.ArrayList<>(FORGED);
        kinds.add(
                List.of(
                        "ultra_greatsword",
                        "coulter",
                        "ploughshare",
                        "tine",
                        "long_handle",
                        "short_haft"));
        kinds.add(
                List.of(
                        "short_bow",
                        "short_limbs",
                        "jaw_limbs",
                        "horn_limbs",
                        "sickle_limbs",
                        "wishbone_limbs",
                        "bow_grip"));
        kinds.add(
                List.of(
                        "long_bow",
                        "long_limbs",
                        "ribcage_limbs",
                        "harp_limbs",
                        "spine_limbs",
                        "gallows_limbs",
                        "bow_grip"));
        long hash = 1;
        for (var kind : kinds) {
            String item = kind.getFirst();
            boolean bow = item.endsWith("_bow");
            int split = kind.size() - (bow ? 1 : 2);
            var names =
                    switch (item) {
                        case "dagger" ->
                                List.of(
                                        "",
                                        "hungerseed0",
                                        "hungerseed1",
                                        "hungerseed2",
                                        "zergit",
                                        "zergit1",
                                        "zergit2");
                        case "hammer" -> List.of("", "gravemaker");
                        default -> List.of("");
                    };
            var blades = new java.util.ArrayList<>(kind.subList(1, split));
            if (List.of("hammer", "sword", "dagger").contains(item)) blades.add("missing_blade");
            for (String blade : blades) {
                for (String handle : kind.subList(split, kind.size())) {
                    for (String family : List.of("", "metal", "bone", "arcane")) {
                        for (String name : names) {
                            hash = forms(cached, hash, item, blade, handle, family, name);
                        }
                    }
                }
            }
        }
        assertEquals(2926984154629902504L, hash);
    }

    private static long forms(
            WeaponLook.Files files,
            long hash,
            String item,
            String blade,
            String handle,
            String family,
            String name) {
        var made = made(IRON, family);
        var head = Optional.of(id("slop_weapons:" + blade));
        var grip =
                Optional.of(
                        id(
                                "slop_weapons:"
                                        + (blade.equals("missing_blade")
                                                ? "missing_handle"
                                                : handle)));
        var named = Optional.of(name).filter(n -> !n.isEmpty()).map(n -> id("slop_weapons:" + n));
        for (int form = 1; form <= 5; form++) {
            var request = new WeaponLook.Request(item, head, grip, named, form);
            for (int draw = 0; draw <= (item.endsWith("_bow") ? 25 : 0); draw++) {
                hash = modelHash(hash, WeaponLook.compose(files, request, made, made, draw));
            }
            if (name.isEmpty()) {
                var loose = new WeaponLook.Request(item, head, grip, named, form, true);
                hash = modelHash(hash, WeaponLook.compose(files, loose, made, made));
            }
        }
        return hash;
    }

    private static long modelHash(long hash, WeaponLook.Result result) {
        assertEquals(4F, result.firstPerson(1, 4));
        hash = hash * 31 + Double.hashCode(result.gripX());
        hash = hash * 31 + Double.hashCode(result.gripY());
        for (Picture picture : List.of(result.picture(), result.icon())) {
            hash = hash * 31 + Arrays.hashCode(picture.colors());
            hash = hash * 31 + Arrays.hashCode(picture.depths());
            hash = hash * 31 + Arrays.hashCode(picture.glow());
        }
        return hash;
    }

    @Test
    void deepPicturesKeepTheirGripOutlineAndIcon() {
        var request =
                new WeaponLook.Request(
                        "ultra_greatsword",
                        Optional.empty(),
                        Optional.empty(),
                        Optional.empty(),
                        1);
        var old = WeaponLook.compose(SHIPPED, request, IRON);
        var deep =
                WeaponLook.compose(
                        new WeaponLook.Files() {
                            public Optional<WeaponLook.Image> image(ResourceLocation file) {
                                if (!file.getPath().endsWith("_depth.png"))
                                    return SHIPPED.image(file);
                                return SHIPPED.image(file)
                                        .map(image -> {
                                            int[] pixels = new int[image.argb().length];
                                            Arrays.fill(pixels, 0xFFC0C0C0);
                                            return new WeaponLook.Image(image.width(), pixels);
                                        });
                            }

                            public Optional<String> text(ResourceLocation file) {
                                return SHIPPED.text(file)
                                        .map(json -> json.replace("{", "{\"deep\":true,"));
                            }
                        },
                        request,
                        IRON);
        assertEquals(old.outline(), deep.outline());
        assertEquals(old.edge("metal", 1), deep.edge("metal", 1));
        assertArrayEquals(old.icon().depths(), deep.icon().depths());
        assertEquals(12, Arrays.stream(deep.picture().depths()).max().orElseThrow());
        // Gem overlays can already be nine pixels deep on an ordinary weapon.
        old.picture().depths()[0] = 9;
        assertEquals(4F, old.firstPerson(1, 4));
        assertEquals(1F, deep.firstPerson(1, 4));
        assertEquals(.5F, deep.firstPerson(1, .5F));
    }

    @Test
    void limbsStayOnTheirGripAndEveryFormDraws() {
        everyForm("short_bow", "short_limbs", 22, 10, 16);
        everyForm("short_bow", "jaw_limbs", 22, 15, 11);
        everyForm("short_bow", "horn_limbs", 22, 11, 15);
        everyForm("short_bow", "sickle_limbs", 22, 13, 13);
        everyForm("short_bow", "wishbone_limbs", 22, 12, 14);
        everyForm("long_bow", "long_limbs", 24, 7, 22);
        everyForm("long_bow", "ribcage_limbs", 24, 14, 16);
        everyForm("long_bow", "harp_limbs", 24, 17, 13);
        everyForm("long_bow", "spine_limbs", 24, 10, 20);
        everyForm("long_bow", "gallows_limbs", 24, 15, 15);
    }

    // The numbers are those in the files of the limbs.
    private static void everyForm(String item, String limbs, int gripX, int brace, int travel) {
        var pictures = new java.util.HashSet<Integer>();
        for (String family : List.of("metal", "bone", "arcane")) {
            var made = made(IRON, family);
            for (int form = 1; form <= 5; form++) {
                var request =
                        new WeaponLook.Request(
                                item,
                                Optional.of(ResourceLocation.parse("slop_weapons:" + limbs)),
                                Optional.of(ResourceLocation.parse("slop_weapons:bow_grip")),
                                Optional.empty(),
                                form);
                String which = limbs + family + form;
                var bow = WeaponLook.compose(SHIPPED, request, made, made);
                assertEquals(64, bow.picture().size());
                assertEquals(gripX, bow.gripX());
                assertEquals(32, bow.gripY());
                assertTrue(drawn(bow.icon()));
                assertTrue(pictures.add(Arrays.hashCode(bow.picture().colors())), which);
                assertEquals(family.equals("arcane"), glowing(bow.picture()) > 0);
                for (int draw : new int[] {1, travel + 1}) {
                    var bent = WeaponLook.compose(SHIPPED, request, made, made, draw).picture();
                    assertTrue(pictures.add(Arrays.hashCode(bent.colors())), which);
                    int nock = gripX + brace + draw - 1;
                    assertTrue(
                            bent.colors()[29 * 64 + nock - 1] != 0
                                    && bent.colors()[29 * 64 + nock + 3] == 0,
                            "Nock of " + which + " at " + draw);
                }
            }
        }
    }

    private static final WeaponLook.Files SHIPPED =
            new WeaponLook.Files() {
                @Override
                public Optional<WeaponLook.Image> image(ResourceLocation file) {
                    return open(file)
                            .map(stream -> {
                                try (stream) {
                                    BufferedImage image = ImageIO.read(stream);
                                    int width = image.getWidth();
                                    return new WeaponLook.Image(
                                            width,
                                            image.getRGB(
                                                    0,
                                                    0,
                                                    width,
                                                    image.getHeight(),
                                                    null,
                                                    0,
                                                    width));
                                } catch (IOException e) {
                                    throw new UncheckedIOException(e);
                                }
                            });
                }

                @Override
                public Optional<String> text(ResourceLocation file) {
                    return open(file)
                            .map(stream -> {
                                try (stream) {
                                    return new String(
                                            stream.readAllBytes(), StandardCharsets.UTF_8);
                                } catch (IOException e) {
                                    throw new UncheckedIOException(e);
                                }
                            });
                }

                private Optional<InputStream> open(ResourceLocation file) {
                    return Optional.ofNullable(
                            WeaponLookTest.class.getResourceAsStream(
                                    "/assets/" + file.getNamespace() + "/" + file.getPath()));
                }
            };

    @Test
    void strikingEdgeFindsTheLeadingCornersOfTheVisiblePixels() {
        int[] pixels = new int[256];
        pixels[11 * 16 + 4] = -1;
        pixels[6 * 16 + 9] = -1;
        pixels[1 * 16 + 14] = -1;
        var picture = new Picture(16, pixels, new int[256], new boolean[256]);
        var blade = new WeaponLook.Result(picture, picture, 4, 12);
        var edge = blade.edge("bone", 3).orElseThrow();
        assertEquals(2F / 16, edge.x());
        assertEquals(1F / 16, edge.y());
        assertEquals(7F / 16, edge.tipX());
        assertEquals(7F / 16, edge.tipY());
        assertEquals("bone", edge.family());
        assertEquals(3, edge.form());
    }

    private static final MaterialColors IRON = MaterialColors.of(0xB4B6C0);

    private static ResourceLocation id(String id) {
        return ResourceLocation.parse(id);
    }

    private static WeaponLook.Result look(String item, String blade, String handle, int form) {
        return WeaponLook.compose(
                SHIPPED,
                new WeaponLook.Request(
                        item,
                        Optional.ofNullable(blade).map(WeaponLookTest::id),
                        Optional.ofNullable(handle).map(WeaponLookTest::id),
                        Optional.empty(),
                        form),
                IRON);
    }

    private static boolean drawn(Picture picture) {
        return Arrays.stream(picture.colors()).anyMatch(color -> color != 0);
    }

    private static void assertSame(WeaponLook.Result expected, WeaponLook.Result actual) {
        Picture a = expected.picture();
        Picture b = actual.picture();
        assertTrue(Arrays.equals(a.colors(), b.colors()) && Arrays.equals(a.depths(), b.depths()));
    }

    @Test
    void theCoulterHasFiveFullSizeFormsInEachFamily() {
        String kind = "ultra_greatsword";
        assertSame(
                forged(kind, "coulter", "long_handle", "metal", IRON, 1),
                look(kind, null, null, 1));
        for (String handle : List.of("long_handle", "short_haft")) {
            var pictures = new java.util.HashSet<Integer>();
            for (String blade : List.of("coulter", "ploughshare", "tine")) {
                for (String family : List.of("metal", "bone", "arcane")) {
                    for (int form = 1; form <= 5; form++) {
                        var look = forged(kind, blade, handle, family, IRON, form);
                        assertEquals(64, look.picture().size());
                        assertTrue(drawn(look.icon()));
                        assertEquals(family.equals("arcane"), glowing(look.picture()) > 0);
                        assertTrue(
                                pictures.add(Arrays.hashCode(look.picture().colors())),
                                family + form);
                        var outline = look.outline().orElseThrow();
                        assertEquals(0.98, outline.length(), 0.05);
                        assertTrue(
                                outline.back().stream()
                                        .anyMatch(p -> p.along() > 0.7 && p.across() > 0.06));
                    }
                }
            }
        }
    }

    @Test
    void everyShippedPartHasItsOwnPictureAndGrowth() {
        var parts =
                List.of(
                        List.of(
                                "sword",
                                "straight_blade",
                                "cleaver_blade",
                                "short_grip",
                                "long_grip"),
                        List.of("dagger", "shiv_blade", "hook_blade", "short_grip", "long_grip"),
                        List.of("hammer", "maul_head", "grave_slab", "long_handle", "short_haft"));
        for (List<String> weapon : parts) {
            String item = weapon.get(0);
            Stream.concat(weapon.stream().skip(1), Stream.of("missing_blade", "missing_handle"))
                    .forEach(part ->
                            assertTrue(
                                    SHIPPED.image(file(item, part)).isPresent(),
                                    item + " " + part));
            for (String blade : weapon.subList(1, 3)) {
                assertTrue(SHIPPED.image(file(item, "growth/" + blade)).isPresent(), blade);
            }
        }
    }

    private static ResourceLocation file(String item, String name) {
        return id("slop_weapons:weapon_looks/" + item + "/" + name + ".png");
    }

    @Test
    void everyPictureIsSolidOrEmpty() throws IOException, URISyntaxException {
        Path looks =
                Path.of(
                        WeaponLookTest.class
                                .getResource("/assets/slop_weapons/weapon_looks")
                                .toURI());
        try (var files = java.nio.file.Files.walk(looks)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".png")).toList()) {
                BufferedImage image = ImageIO.read(file.toFile());
                for (int y = 0; y < image.getHeight(); y++) {
                    for (int x = 0; x < image.getWidth(); x++) {
                        int alpha = image.getRGB(x, y) >>> 24;
                        assertTrue(alpha == 0 || alpha == 255, file.toString());
                    }
                }
            }
        }
    }

    @Test
    void unknownPartsShowAsBlanks() {
        for (String item : List.of("sword", "dagger", "hammer")) {
            WeaponLook.Result unknown = look(item, "my_pack:saw", "my_pack:stick", 3);
            assertTrue(drawn(unknown.picture()) && drawn(unknown.icon()), item);
            assertSame(
                    look(item, "slop_weapons:missing_blade", "slop_weapons:missing_handle", 3),
                    unknown);
        }
    }

    @Test
    void aWeaponWithoutPartsLooksLikeItsPlainOne() {
        assertSame(
                look("hammer", "slop_weapons:maul_head", "slop_weapons:long_handle", 1),
                look("hammer", null, null, 1));
    }

    @Test
    void theMaterialGivesTheColor() {
        WeaponLook.Request request =
                new WeaponLook.Request(
                        "sword", Optional.empty(), Optional.empty(), Optional.empty(), 1);
        int[] iron = WeaponLook.compose(SHIPPED, request, IRON).picture().colors();
        int[] copper =
                WeaponLook.compose(SHIPPED, request, MaterialColors.of(0xD9825A))
                        .picture()
                        .colors();
        assertNotEquals(Arrays.hashCode(iron), Arrays.hashCode(copper));
    }

    @Test
    void everyFormOfEveryKindLooksDifferent() {
        for (List<String> kind : FORGED) {
            for (String family : List.of("metal", "arcane")) {
                for (int form = 2; form <= 5; form++) {
                    var before =
                            forged(kind.get(0), kind.get(1), kind.get(3), family, IRON, form - 1);
                    var after = forged(kind.get(0), kind.get(1), kind.get(3), family, IRON, form);
                    String name = kind.get(0) + " " + family + " " + form;
                    // In the smallest icon, too.
                    assertTrue(changed(before.icon(), after.icon()) >= 5, name);
                    assertTrue(changed(before.picture(), after.picture()) >= 20, name);
                }
            }
        }
        for (int form = 2; form <= 5; form++) {
            var before = look("sword", "slop_weapons:straight_blade", null, form - 1);
            var after = look("sword", "slop_weapons:straight_blade", null, form);
            assertTrue(changed(before.picture(), after.picture()) > 0, "bone " + form);
        }
    }

    private static long changed(Picture before, Picture after) {
        return IntStream.range(0, before.colors().length)
                .filter(i -> before.colors()[i] != after.colors()[i])
                .count();
    }

    @Test
    void aSinglePictureIsForAllForms() {
        // As resource packs drew them before there was one for each form.
        WeaponLook.Files single =
                new WeaponLook.Files() {
                    @Override
                    public Optional<WeaponLook.Image> image(ResourceLocation file) {
                        return SHIPPED.image(file)
                                .filter(image -> file.getPath().contains("/metal/"))
                                .map(image -> {
                                    int size = image.width() / 5;
                                    int[] first = new int[size * size];
                                    for (int i = 0; i < first.length; i++) {
                                        first[i] =
                                                image.argb()[i / size * image.width() + i % size];
                                    }
                                    return new WeaponLook.Image(size, first);
                                });
                    }

                    @Override
                    public Optional<String> text(ResourceLocation file) {
                        return SHIPPED.text(file);
                    }
                };
        WeaponLook.Made metal = made(IRON, "metal");
        var expected = forged("sword", "straight_blade", "short_grip", "metal", IRON, 1);
        for (int form = 1; form <= 5; form++) {
            WeaponLook.Request sword =
                    new WeaponLook.Request(
                            "sword",
                            Optional.of(id("slop_weapons:straight_blade")),
                            Optional.of(id("slop_weapons:short_grip")),
                            Optional.empty(),
                            form);
            assertSame(expected, WeaponLook.compose(single, sword, metal, metal));
        }
    }

    @Test
    void aShortHaftBringsTheHeadDown() {
        String maul = "slop_weapons:maul_head";
        assertEquals(
                top(look("hammer", maul, "slop_weapons:long_handle", 1).picture()) + 4,
                top(look("hammer", maul, "slop_weapons:short_haft", 1).picture()));
    }

    // The highest row with anything in it.
    private static int top(Picture picture) {
        int pixel = 0;
        while (picture.colors()[pixel] == 0) {
            pixel++;
        }
        return pixel / picture.size();
    }

    @Test
    void eachPartTakesTheColorOfItsOwnMaterial() {
        MaterialColors red = MaterialColors.of(0xFF0000);
        MaterialColors blue = MaterialColors.of(0x0000FF);
        WeaponLook.Request request =
                new WeaponLook.Request(
                        "hammer",
                        Optional.of(id("slop_weapons:maul_head")),
                        Optional.of(id("slop_weapons:long_handle")),
                        Optional.empty(),
                        1);
        int[] mixed =
                WeaponLook.compose(SHIPPED, request, made(red, ""), made(blue, ""))
                        .picture()
                        .colors();
        int[] allRed = WeaponLook.compose(SHIPPED, request, red).picture().colors();
        int[] allBlue = WeaponLook.compose(SHIPPED, request, blue).picture().colors();
        int head = 0;
        int handle = 0;
        for (int i = 0; i < mixed.length; i++) {
            assertTrue(mixed[i] == allRed[i] || mixed[i] == allBlue[i], "pixel " + i);
            if (allRed[i] != allBlue[i]) {
                head += mixed[i] == allRed[i] ? 1 : 0;
                handle += mixed[i] == allBlue[i] ? 1 : 0;
            }
        }
        assertTrue(head > 20 && handle > 10, head + " and " + handle);
    }

    // Every kind in metal and arcane: its two heads and its two handles.
    private static final List<List<String>> FORGED =
            List.of(
                    List.of("dagger", "shiv_blade", "hook_blade", "short_grip", "long_grip"),
                    List.of("sword", "straight_blade", "cleaver_blade", "short_grip", "long_grip"),
                    List.of("sickle", "scythe_blade", "reaping_hook", "short_grip", "long_grip"),
                    List.of("hatchet", "axe_head", "twin_axe", "short_grip", "long_grip"),
                    List.of("mace", "maul_head", "grave_slab", "short_grip", "long_grip"),
                    List.of("spear", "shiv_blade", "hook_blade", "long_handle", "short_haft"),
                    List.of(
                            "greatsword",
                            "straight_blade",
                            "cleaver_blade",
                            "long_handle",
                            "short_haft"),
                    List.of("scythe", "scythe_blade", "reaping_hook", "long_handle", "short_haft"),
                    List.of("battle_axe", "axe_head", "twin_axe", "long_handle", "short_haft"),
                    List.of("hammer", "maul_head", "grave_slab", "long_handle", "short_haft"));

    private static WeaponLook.Result forged(
            String kind,
            String blade,
            String handle,
            String family,
            MaterialColors colors,
            int form) {
        WeaponLook.Made made = made(colors, family);
        return WeaponLook.compose(
                SHIPPED,
                new WeaponLook.Request(
                        kind,
                        Optional.of(id("slop_weapons:" + blade)),
                        Optional.of(id("slop_weapons:" + handle)),
                        Optional.empty(),
                        form),
                made,
                made);
    }

    private static int glowing(Picture picture) {
        int glowing = 0;
        for (boolean glow : picture.glow()) {
            glowing += glow ? 1 : 0;
        }
        return glowing;
    }

    @Test
    void everyKindIsDrawnInMetalAndArcane() {
        for (List<String> kind : FORGED) {
            for (String blade : kind.subList(1, 3)) {
                for (String handle : kind.subList(3, 5)) {
                    String name = String.join(" ", kind.get(0), blade, handle);
                    for (String family : List.of("metal", "arcane")) {
                        for (String part : List.of(blade, handle)) {
                            assertTrue(
                                    SHIPPED.image(file(kind.get(0) + "/" + family, part))
                                            .isPresent(),
                                    name);
                        }
                    }
                    for (int form = 1; form <= 5; form++) {
                        var metal = forged(kind.get(0), blade, handle, "metal", IRON, form);
                        assertEquals(0, glowing(metal.picture()) + glowing(metal.icon()), name);
                        // Even the smallest icon has to show that it is no metal.
                        Picture icon =
                                forged(kind.get(0), blade, handle, "arcane", IRON, form).icon();
                        long all = Arrays.stream(icon.colors()).filter(color -> color != 0).count();
                        assertTrue(
                                glowing(icon) * 5 >= all,
                                name + " " + form + ": " + glowing(icon) + "/" + all);
                    }
                }
            }
        }
    }

    @Test
    void theLightOfAnArcaneWeaponIsPurpleUnlessItsMaterialSaysOtherwise() {
        Picture purple =
                forged("sword", "straight_blade", "short_grip", "arcane", IRON, 1).picture();
        Picture green =
                forged(
                                "sword",
                                "straight_blade",
                                "short_grip",
                                "arcane",
                                IRON.withLight(0x40D080),
                                1)
                        .picture();
        for (int i = 0; i < purple.colors().length; i++) {
            assertEquals(purple.glow()[i], purple.colors()[i] != green.colors()[i], "pixel " + i);
        }
        assertTrue(Arrays.stream(purple.colors()).anyMatch(color -> color == 0xFFA84CF4));
        assertTrue(Arrays.stream(green.colors()).anyMatch(color -> color == 0xFF40D080));
    }

    private static WeaponLook.Made made(MaterialColors colors, String family) {
        return new WeaponLook.Made(colors, family);
    }

    /** The shipped files, and for some paths others of them. */
    private static WeaponLook.Files with(Map<String, String> more) {
        return new WeaponLook.Files() {
            private ResourceLocation from(ResourceLocation file) {
                for (var entry : more.entrySet()) {
                    if (file.getPath().startsWith("weapon_looks/" + entry.getKey())) {
                        return file.withPath(
                                path -> path.replace(entry.getKey(), entry.getValue()));
                    }
                }
                return file;
            }

            @Override
            public Optional<WeaponLook.Image> image(ResourceLocation file) {
                return SHIPPED.image(from(file));
            }

            @Override
            public Optional<String> text(ResourceLocation file) {
                return SHIPPED.text(from(file));
            }
        };
    }

    @Test
    void aFamilyHasItsOwnPicturesAndElseThoseOfAll() {
        WeaponLook.Files files = with(Map.of("sword/bone/straight_blade", "sword/cleaver_blade"));
        WeaponLook.Request sword =
                new WeaponLook.Request(
                        "sword",
                        Optional.of(id("slop_weapons:straight_blade")),
                        Optional.of(id("slop_weapons:long_grip")),
                        Optional.empty(),
                        1);
        int[] bone =
                WeaponLook.compose(files, sword, made(IRON, "bone"), made(IRON, "bone"))
                        .picture()
                        .colors();
        int[] glass =
                WeaponLook.compose(files, sword, made(IRON, "glass"), made(IRON, "bone"))
                        .picture()
                        .colors();
        assertTrue(!Arrays.equals(bone, glass), "The same blade");
        // The handle has none for bone, and glass has none at all.
        int[] plain = WeaponLook.compose(SHIPPED, sword, IRON).picture().colors();
        assertTrue(Arrays.equals(glass, plain), "Not the usual picture");
    }

    @Test
    void aHandleMayGrowToo() {
        WeaponLook.Files files =
                with(Map.of("hammer/growth/long_handle", "hammer/growth/maul_head"));
        for (int form : new int[] {2, 5}) {
            WeaponLook.Request hammer =
                    new WeaponLook.Request(
                            "hammer",
                            Optional.of(id("slop_weapons:grave_slab")),
                            Optional.of(id("slop_weapons:long_handle")),
                            Optional.empty(),
                            form);
            assertTrue(
                    !Arrays.equals(
                            WeaponLook.compose(files, hammer, IRON).picture().colors(),
                            WeaponLook.compose(SHIPPED, hammer, IRON).picture().colors()),
                    "Form " + form);
        }
    }

    @Test
    void aWeaponWithoutPicturesTakesSharedOnesAndElseBlanks() {
        // Slop Weapons' sword parts, put where every weapon finds them.
        WeaponLook.Files shared = with(Map.of("part/", "sword/"));
        WeaponLook.Request glaive =
                new WeaponLook.Request(
                        "glaive",
                        Optional.of(id("slop_weapons:cleaver_blade")),
                        Optional.of(id("slop_weapons:long_grip")),
                        Optional.empty(),
                        3);
        assertSame(
                look("sword", "slop_weapons:cleaver_blade", "slop_weapons:long_grip", 3),
                WeaponLook.compose(shared, glaive, IRON));
        assertSame(
                look("sword", "gone:blade", "gone:handle", 3),
                WeaponLook.compose(SHIPPED, glaive, IRON));
    }
}
