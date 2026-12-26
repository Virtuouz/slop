package io.github.virtuouz.slop.weapons.impl.look;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import io.github.virtuouz.slop.core.api.look.Picture;
import io.github.virtuouz.slop.weapons.SlopWeapons;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;

/**
 * Puts a weapon's picture together from the files under {@code assets/<pack>/weapon_looks}, which
 * {@code art/draw.mjs} draws. A part is looked for under its own ID, first in the folder of the
 * weapon it is on and then in {@code part}, for all weapons; in each first in the folder of its
 * material's family. One that nobody drew shows as a plain blank.
 */
public final class WeaponLook {
    /** The size of the big picture, and of the icon for the smallest inventory. */
    public static final int SIZE = 32;

    public static final int ICON = SIZE / 2;

    /** Pictures of parts that look the same on every weapon. */
    private static final String SHARED = "part";

    // Its blanks stand in for those of a weapon that has none, such as a pack's.
    private static final String BLANKS = "sword";

    private static final int FORMS = 5;

    private static final String GROWTH = "growth/";
    private static final String NAMED = "named/";

    // What a weapon without parts shows, such as one from a plain /give.
    private static final Map<String, String[]> PLAIN =
            Map.of(
                    "sword", new String[] {"straight_blade", "short_grip"},
                    "dagger", new String[] {"shiv_blade", "short_grip"},
                    "hammer", new String[] {"maul_head", "long_handle"});

    /** Where the files come from. */
    public interface Files {
        /** The ARGB pixels of a PNG file, row by row, with its width. */
        Optional<Image> image(ResourceLocation file);

        Optional<String> text(ResourceLocation file);
    }

    public record Image(int width, int[] argb) {}

    /**
     * @param item the item's name, such as {@code sword}
     * @param form how ornate it is, from 1 to 5, as its rarity says
     */
    public record Request(
            String item,
            Optional<ResourceLocation> blade,
            Optional<ResourceLocation> handle,
            Optional<ResourceLocation> named,
            int form) {}

    /**
     * @param gripX where the hand takes it, in pixels of the big picture from the left
     * @param gripY the same from the top
     */
    public record Result(Picture picture, Picture icon, double gripX, double gripY) {}

    /**
     * What a part is made of.
     *
     * @param family the name of the material's family, such as {@code bone}, or empty
     */
    public record Made(MaterialColors colors, String family) {}

    private WeaponLook() {}

    /** A part's pictures, or a blank's. */
    private record Drawing(ResourceLocation id, String folder) {
        private ResourceLocation file(String kind, String ending) {
            return id.withPath("weapon_looks/" + folder + "/" + kind + id.getPath() + ending);
        }
    }

    /** Both parts of one material, whatever its family. */
    public static Result compose(Files files, Request request, MaterialColors material) {
        Made made = new Made(material, "");
        return compose(files, request, made, made);
    }

    /**
     * @param madeBlade what the blade is made of, and what grows on it
     */
    public static Result compose(Files files, Request request, Made madeBlade, Made madeHandle) {
        MaterialColors ofBlade = madeBlade.colors();
        MaterialColors ofHandle = madeHandle.colors();
        String item = request.item();
        String[] plain = PLAIN.getOrDefault(item, PLAIN.get("sword"));
        Drawing blade =
                drawn(
                        files,
                        item,
                        madeBlade.family(),
                        request.blade().orElse(own(plain[0])),
                        "missing_blade");
        Drawing handle =
                drawn(
                        files,
                        item,
                        madeHandle.family(),
                        request.handle().orElse(own(plain[1])),
                        "missing_handle");
        // A part drawn by a resource pack without growth of its own takes the blank's.
        Drawing growth =
                files.image(blade.file(GROWTH, ".png")).isPresent()
                        ? blade
                        : blank(files, item, "missing_blade");
        Optional<Drawing> named = request.named().flatMap(id -> find(files, item, "", id, NAMED));

        JsonObject at = json(files, handle.file("", ".json"));
        double[] grip = pair(at, "grip", 7, SIZE - 7);
        double[] offset = pair(at, "blade_offset", 0, 0);

        Picture[] pictures = new Picture[2];
        for (int i = 0; i < 2; i++) {
            int size = i == 0 ? SIZE : ICON;
            String suffix = i == 0 ? "" : "_icon";
            Canvas canvas = new Canvas(files, size, suffix);
            int dx = (int) Math.round(offset[0] * size / SIZE);
            int dy = (int) Math.round(offset[1] * size / SIZE);
            int form = Math.clamp(request.form(), 1, FORMS);
            canvas.draw(growth, GROWTH, ofBlade, form, 0, dx, dy);
            // Few handles grow. One without such a file stays as it is.
            canvas.draw(handle, GROWTH, ofHandle, form, 0, 0, 0);
            canvas.draw(handle, "", ofHandle, form, 0, 0, 0);
            canvas.draw(handle, GROWTH, ofHandle, form, 1, 0, 0);
            canvas.draw(blade, "", ofBlade, form, 0, dx, dy);
            canvas.draw(growth, GROWTH, ofBlade, form, 1, dx, dy);
            named.ifPresent(found -> canvas.draw(found, NAMED, ofBlade, 1, 0, dx, dy));
            pictures[i] = new Picture(size, canvas.colors, canvas.depths, canvas.glow);
        }
        return new Result(pictures[0], pictures[1], grip[0], grip[1]);
    }

    private static ResourceLocation own(String path) {
        return ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, path);
    }

    private static Optional<Drawing> find(
            Files files, String item, String family, ResourceLocation id, String kind) {
        return Stream.of(item, SHARED)
                .flatMap(folder ->
                        family.isEmpty()
                                ? Stream.of(folder)
                                : Stream.of(folder + "/" + family, folder))
                .map(folder -> new Drawing(id, folder))
                .filter(drawing -> files.image(drawing.file(kind, ".png")).isPresent())
                .findFirst();
    }

    private static Drawing drawn(
            Files files, String item, String family, ResourceLocation part, String missing) {
        return find(files, item, family, part, "").orElseGet(() -> blank(files, item, missing));
    }

    private static Drawing blank(Files files, String item, String missing) {
        return find(files, item, "", own(missing), "").orElse(new Drawing(own(missing), BLANKS));
    }

    private static JsonObject json(Files files, ResourceLocation file) {
        try {
            return files.text(file)
                    .map(text -> JsonParser.parseString(text).getAsJsonObject())
                    .orElseGet(JsonObject::new);
        } catch (JsonParseException | IllegalStateException e) {
            SlopWeapons.LOGGER.warn("{} is not a JSON object", file);
            return new JsonObject();
        }
    }

    private static double[] pair(JsonObject json, String name, double x, double y) {
        if (json.get(name) instanceof JsonArray array
                && array.size() == 2
                && array.get(0) instanceof JsonPrimitive first
                && array.get(1) instanceof JsonPrimitive second
                && first.isNumber()
                && second.isNumber()) {
            return new double[] {first.getAsDouble(), second.getAsDouble()};
        }
        return new double[] {x, y};
    }

    private static final class Canvas {
        private final Files files;
        private final int size;
        private final String suffix;
        private final int[] colors;
        private final int[] depths;
        private final boolean[] glow;

        private Canvas(Files files, int size, String suffix) {
            this.files = files;
            this.size = size;
            this.suffix = suffix;
            colors = new int[size * size];
            depths = new int[size * size];
            glow = new boolean[size * size];
        }

        /**
         * Lays one picture on top, moved by dx and dy. A file may hold one for each form side by
         * side; a single one is for all forms. What grows has two rows, behind and in front.
         * Without a thickness file, and in the icon, every pixel is 2 thick.
         */
        private void draw(
                Drawing drawing,
                String kind,
                MaterialColors material,
                int form,
                int row,
                int dx,
                int dy) {
            Optional<Image> found = files.image(drawing.file(kind, suffix + ".png"));
            if (found.isEmpty()) {
                return;
            }
            Image image = found.get();
            int column = image.width() >= FORMS * size ? form - 1 : 0;
            Optional<Image> thickness =
                    suffix.isEmpty()
                            ? files.image(drawing.file(kind, "_depth.png"))
                            : Optional.empty();
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    int from = (row * size + y) * image.width() + column * size + x;
                    int toX = x + dx;
                    int toY = y + dy;
                    if (from >= image.argb().length
                            || column * size + x >= image.width()
                            || toX < 0
                            || toY < 0
                            || toX >= size
                            || toY >= size
                            || image.argb()[from] >>> 24 < 128) {
                        continue;
                    }
                    int to = toY * size + toX;
                    colors[to] = material.color(0xFF000000 | image.argb()[from]);
                    glow[to] = MaterialColors.glows(image.argb()[from]);
                    depths[to] =
                            thickness
                                    .filter(map ->
                                            map.width() == image.width()
                                                    && from < map.argb().length)
                                    .map(map -> Math.clamp((map.argb()[from] & 255) / 32, 1, 7))
                                    .orElse(2);
                }
            }
        }
    }
}
