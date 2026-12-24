package io.github.virtuouz.slop.weapons.impl.look;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import io.github.virtuouz.slop.weapons.SlopWeapons;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/**
 * Puts a weapon's picture together from the files under {@code assets/<pack>/weapon_looks}, which
 * {@code art/draw.mjs} draws. A blade or handle of a data pack is looked for under its own ID, and
 * shows as a plain blank until a resource pack draws it.
 */
public final class WeaponLook {
    /** The size of the big picture, and of the icon for the smallest inventory. */
    public static final int SIZE = 32;

    public static final int ICON = SIZE / 2;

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
     * @param item {@code sword}, {@code dagger} or {@code hammer}
     * @param tier 1 to 5
     */
    public record Request(
            String item,
            Optional<ResourceLocation> blade,
            Optional<ResourceLocation> handle,
            Optional<ResourceLocation> named,
            int tier) {}

    /**
     * @param gripX where the hand takes it, in pixels of the big picture from the left
     * @param gripY the same from the top
     */
    public record Result(Picture picture, Picture icon, double gripX, double gripY) {}

    private WeaponLook() {}

    public static Result compose(Files files, Request request, MaterialColors material) {
        String item = request.item();
        String[] plain = PLAIN.getOrDefault(item, PLAIN.get("sword"));
        ResourceLocation blade =
                drawn(files, item, request.blade().orElse(own(plain[0])), "missing_blade");
        ResourceLocation handle =
                drawn(files, item, request.handle().orElse(own(plain[1])), "missing_handle");

        JsonObject at = json(files, file(handle, item, "", ".json"));
        double[] grip = pair(at, "grip", 7, SIZE - 7);
        double[] offset = pair(at, "blade_offset", 0, 0);

        Picture[] pictures = new Picture[2];
        for (int i = 0; i < 2; i++) {
            int size = i == 0 ? SIZE : ICON;
            String suffix = i == 0 ? "" : "_icon";
            Canvas canvas = new Canvas(size, material);
            int dx = (int) Math.round(offset[0] * size / SIZE);
            int dy = (int) Math.round(offset[1] * size / SIZE);
            int column = Math.clamp(request.tier(), 1, 5) - 1;
            ResourceLocation growth = growth(files, item, blade);
            canvas.draw(files, growth, item, "growth/", suffix, column, 0, dx, dy);
            canvas.draw(files, handle, item, "", suffix, 0, 0, 0, 0);
            canvas.draw(files, blade, item, "", suffix, 0, 0, dx, dy);
            canvas.draw(files, growth, item, "growth/", suffix, column, 1, dx, dy);
            request.named()
                    .ifPresent(named ->
                            canvas.draw(files, named, item, "named/", suffix, 0, 0, dx, dy));
            pictures[i] = new Picture(size, canvas.colors, canvas.depths);
        }
        return new Result(pictures[0], pictures[1], grip[0], grip[1]);
    }

    private static ResourceLocation own(String path) {
        return ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, path);
    }

    private static ResourceLocation file(
            ResourceLocation id, String item, String folder, String ending) {
        return id.withPath("weapon_looks/" + item + "/" + folder + id.getPath() + ending);
    }

    private static ResourceLocation drawn(
            Files files, String item, ResourceLocation part, String missing) {
        return files.image(file(part, item, "", ".png")).isPresent() ? part : own(missing);
    }

    /** A part drawn by a resource pack without tier growth of its own takes the blank's. */
    private static ResourceLocation growth(Files files, String item, ResourceLocation blade) {
        return files.image(file(blade, item, "growth/", ".png")).isPresent()
                ? blade
                : own("missing_blade");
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
        private final int size;
        private final MaterialColors material;
        private final int[] colors;
        private final int[] depths;

        private Canvas(int size, MaterialColors material) {
            this.size = size;
            this.material = material;
            colors = new int[size * size];
            depths = new int[size * size];
        }

        /**
         * Lays one picture on top, moved by dx and dy. A file may hold several side by side and one
         * under another. Without a thickness file, and in the icon, every pixel is 2 thick.
         */
        private void draw(
                Files files,
                ResourceLocation id,
                String item,
                String folder,
                String suffix,
                int column,
                int row,
                int dx,
                int dy) {
            Optional<Image> found = files.image(file(id, item, folder, suffix + ".png"));
            if (found.isEmpty()) {
                return;
            }
            Image image = found.get();
            Optional<Image> thickness =
                    suffix.isEmpty()
                            ? files.image(file(id, item, folder, "_depth.png"))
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
