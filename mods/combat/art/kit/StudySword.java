package io.github.virtuouz.slop.combat.impl.clip;

import com.google.gson.Gson;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;

/** One original straight sword for the preview and the disposable film pack. */
final class StudySword {
    // Distances from the grip as fractions of calibrated length.
    record Part(float start, float end, float width, float thickness, int paint, float across) {
        Part(float start, float end, float width, float thickness, int paint) {
            this(start, end, width, thickness, paint, 0);
        }
    }

    /**
     * SLOP_STUDY names a file for another implement: its length in blocks, the item whose model it
     * replaces, how much smaller the preview draws it, its parts as rows of start, end, width,
     * thickness, paint and how far across the axis, the boxes that must stay clear of the body, and
     * where the rear camera stands.
     */
    record Study(
            float length,
            String item,
            float zoom,
            float drop,
            float[][] parts,
            float[] head,
            float[] haft,
            float[] rear) {}

    static final Study STUDY = study();

    private static Study study() {
        String file = System.getenv("SLOP_STUDY");
        if (file == null || file.isEmpty()) return null;
        try {
            return new Gson().fromJson(Files.readString(Path.of(file)), Study.class);
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    static float length(float given) {
        return STUDY == null ? given : STUDY.length;
    }

    static final float ZOOM = STUDY == null ? 1 : STUDY.zoom;
    static final float DROP = STUDY == null ? 0 : STUDY.drop;
    // The rear camera: radians round to the weapon side, radians down, blocks away.
    static final float TURN = STUDY == null || STUDY.rear == null ? -.72f : STUDY.rear[0];
    static final float TILT = STUDY == null || STUDY.rear == null ? -.15f : STUDY.rear[1];
    static final float FAR = STUDY == null || STUDY.rear == null ? 8 : STUDY.rear[2];

    static final List<Part> PARTS = STUDY == null ? sword() : parts();

    private static List<Part> parts() {
        var parts = new ArrayList<Part>();
        for (float[] p : STUDY.parts) parts.add(new Part(p[0], p[1], p[2], p[3], (int) p[4], p[5]));
        return parts;
    }

    private static List<Part> sword() {
        return List.of(
                new Part(-.20f, -.12f, .14f, .11f, 1),
                new Part(-.12f, .18f, .08f, .07f, 0),
                new Part(.16f, .225f, .43f, .09f, 1),
                new Part(.225f, .32f, .19f, .065f, 2),
                new Part(.32f, .89f, .15f, .056f, 2),
                new Part(.89f, .95f, .105f, .05f, 2),
                new Part(.95f, 1, .055f, .045f, 2));
    }

    static final int[] PAINT = {0x865746, 0xe7ae60, 0xb1ecff};

    private StudySword() {}

    static void write(Path assets, float length) throws IOException {
        var texture = assets.resolve("sketch/textures/item/study.png");
        Files.createDirectories(texture.getParent());
        var swatch = new BufferedImage(16, 16, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) swatch.setRGB(x, y, PAINT[x / 6]);
        ImageIO.write(swatch, "png", texture.toFile());

        // ItemGrip's default socket is 22% along the model diagonal.
        double grip = .22 * 16;
        double span = .78 * 16 * Math.sqrt(2);
        double scale = length / (span * .9375 / 16);
        var elements = new ArrayList<Object>();
        for (var part : PARTS) {
            double w = span * part.width / 2, d = span * part.thickness / 2;
            var faces = new HashMap<String, Object>();
            int u = 1 + part.paint * 6;
            for (var side : List.of("north", "south", "east", "west", "up", "down"))
                faces.put(side, Map.of("texture", "#particle", "uv", List.of(u, 1, u + 1, 2)));
            elements.add(
                    Map.of(
                            "from",
                            List.of(grip + span * part.start, grip - w + span * part.across, 8 - d),
                            "to",
                            List.of(grip + span * part.end, grip + w + span * part.across, 8 + d),
                            "rotation",
                            Map.of("origin", List.of(grip, grip, 8), "axis", "z", "angle", 45),
                            "faces",
                            faces));
        }
        var display = new HashMap<String, Object>();
        for (var view : List.of("thirdperson", "firstperson"))
            for (var arm : List.of("righthand", "lefthand"))
                display.put(view + "_" + arm, Map.of("scale", List.of(scale, scale, scale)));
        var model =
                assets.resolve(
                        "minecraft/models/item/"
                                + (STUDY == null ? "iron_sword" : STUDY.item)
                                + ".json");
        Files.createDirectories(model.getParent());
        Files.writeString(
                model,
                new Gson()
                        .toJson(
                                Map.of(
                                        "display",
                                        display,
                                        "textures",
                                        Map.of("particle", "sketch:item/study"),
                                        "elements",
                                        elements)));
    }
}
