package io.github.virtuouz.slop.weapons.impl.look;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import io.github.virtuouz.slop.core.api.combat.BladeModel;
import io.github.virtuouz.slop.core.api.look.Picture;
import io.github.virtuouz.slop.weapons.SlopWeapons;
import io.github.virtuouz.slop.weapons.impl.WeaponEntries;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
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
    /** The usual picture, its larger form and the smallest inventory icon. */
    public static final int SIZE = 32;

    private static final int LARGE = 64;

    public static final int ICON = SIZE / 2;

    /** Pictures of parts that look the same on every weapon. */
    private static final String SHARED = "part";

    // Its blanks stand in for those of a weapon that has none, such as a pack's.
    private static final String BLANKS = "sword";

    private static final int FORMS = 5;

    private static final String GROWTH = "growth/";
    private static final String NAMED = "named/";
    // A core that has no mount yet may look unlike itself on the weapon, as unstrung limbs do.
    private static final String LOOSE = "loose/";

    // What a weapon without parts shows, such as one from a plain /give.
    private static final Map<String, String[]> PLAIN =
            Map.of(
                    "short_bow", new String[] {"short_limbs", "bow_grip"},
                    "long_bow", new String[] {"long_limbs", "bow_grip"},
                    "sword", new String[] {"straight_blade", "short_grip"},
                    "dagger", new String[] {"shiv_blade", "short_grip"},
                    "great_hammer", new String[] {"great_hammer_c", "great_haft"},
                    "hammer", new String[] {"maul_head", "long_handle"},
                    "ultra_greatsword", new String[] {"coulter", "long_handle"});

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
     * @param loose only the blade, without a handle
     */
    public record Request(
            String item,
            Optional<ResourceLocation> blade,
            Optional<ResourceLocation> handle,
            Optional<ResourceLocation> named,
            int form,
            boolean loose) {
        ResourceLocation headId() {
            var entry = WeaponEntries.ITEMS.get(item);
            if (entry != null) return blade.orElseGet(() -> own(entry.blade()));
            return blade.orElseGet(() -> own(PLAIN.getOrDefault(item, PLAIN.get("sword"))[0]));
        }

        ResourceLocation handleId() {
            var entry = WeaponEntries.ITEMS.get(item);
            if (entry != null) return handle.orElseGet(() -> own(entry.handle()));
            return handle.orElseGet(() -> own(PLAIN.getOrDefault(item, PLAIN.get("sword"))[1]));
        }

        /** A whole weapon. */
        public Request(
                String item,
                Optional<ResourceLocation> blade,
                Optional<ResourceLocation> handle,
                Optional<ResourceLocation> named,
                int form) {
            this(item, blade, handle, named, form, false);
        }
    }

    /**
     * @param gripX where the hand takes it, in pixels of the big picture from the left
     * @param gripY the same from the top
     * @param deep whether the grip file selects the deeper scale
     */
    public record Result(Picture picture, Picture icon, double gripX, double gripY, boolean deep) {
        public Result(Picture picture, Picture icon, double gripX, double gripY) {
            this(picture, icon, gripX, gripY, false);
        }

        /** A calibrated world length can put a deep head through the first-person camera. */
        public float firstPerson(float normal, float calibrated) {
            return deep ? Math.min(normal, calibrated) : calibrated;
        }

        /** Sample the leading corners of the finished pixels, after growth and recoloring. */
        public Optional<BladeModel.Edge> edge(String family, int form) {
            return BladeModel.Edge.of(
                    picture.size(), gripX, gripY, family, form, i -> picture.colors()[i] != 0);
        }

        /** The back of a large blade, including the corners of its pixels. */
        public Optional<BladeModel.Outline> outline() {
            int n = picture.size();
            if (n != LARGE) {
                return Optional.empty();
            }
            // On each diagonal across the blade, keep the point furthest from the edge.
            int[] back = new int[2 * n + 1];
            Arrays.fill(back, Integer.MIN_VALUE);
            for (int y = 0; y < n; y++) {
                for (int x = 0; x < n; x++) {
                    if (picture.colors()[y * n + x] != 0) {
                        int u = x + n - y;
                        int v = n - y - x;
                        back[u] = Math.max(back[u], v);
                        back[u + 1] = Math.max(back[u + 1], v - 1);
                        back[u - 1] = Math.max(back[u - 1], v - 1);
                    }
                }
            }
            List<BladeModel.Point> points = new ArrayList<>();
            double unit = 1 / (Math.sqrt(2) * n);
            for (int u = 0; u < back.length; u++) {
                double along = (u - gripX - n + gripY) * unit;
                if (along > 0 && back[u] != Integer.MIN_VALUE) {
                    points.add(
                            new BladeModel.Point(
                                    (float) along, (float) ((back[u] - n + gripY + gripX) * unit)));
                }
            }
            if (points.isEmpty()) {
                return Optional.empty();
            }
            return Optional.of(
                    new BladeModel.Outline(
                            (float) (gripX / n - 0.5),
                            (float) (0.5 - gripY / n),
                            points.getLast().along(),
                            List.copyOf(points)));
        }
    }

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
        return compose(files, request, madeBlade, madeHandle, 0);
    }

    public static Result compose(
            Files files, Request request, Made madeBlade, Made madeHandle, int draw) {
        MaterialColors ofBlade = madeBlade.colors();
        MaterialColors ofHandle = madeHandle.colors();
        String item = request.item();
        boolean plain = WeaponEntries.ITEMS.containsKey(item);
        String headFamily =
                plain && request.blade().isEmpty() && madeBlade.family().isEmpty()
                        ? "metal"
                        : madeBlade.family();
        String handleFamily =
                plain && request.handle().isEmpty() && madeHandle.family().isEmpty()
                        ? "metal"
                        : madeHandle.family();
        Drawing blade = drawn(files, item, headFamily, request.headId(), "missing_blade");
        Drawing handle = drawn(files, item, handleFamily, request.handleId(), "missing_handle");
        int field =
                files.image(handle.file("", ".png"))
                        .map(image -> image.argb().length / image.width())
                        .filter(height -> height == LARGE)
                        .orElse(SIZE);
        // Only the usual size takes the blank's growth. Large parts have all five forms.
        Drawing growth =
                field == LARGE || files.image(blade.file(GROWTH, ".png")).isPresent()
                        ? blade
                        : blank(files, item, "missing_blade");
        Optional<Drawing> named = request.named().flatMap(id -> find(files, item, "", id, NAMED));

        var complete =
                named.filter(
                        d -> !request.loose() && files.text(d.file(NAMED, ".json")).isPresent());
        Optional<Drawing> loose =
                request.loose()
                        ? find(files, item, headFamily, request.headId(), LOOSE)
                        : Optional.empty();
        JsonObject at =
                json(
                        files,
                        complete.map(d -> d.file(NAMED, ".json"))
                                .or(() -> loose.map(own -> own.file(LOOSE, ".json")))
                                .orElseGet(() -> handle.file("", ".json")));
        double[] grip = pair(at, "grip", 7, field - 7);
        double[] offset = pair(at, "blade_offset", 0, 0);

        // All layers share the grip file's depth scale. Older packs use 32 gray levels per pixel.
        boolean deep =
                at.get("deep") instanceof JsonPrimitive flag
                        && flag.isBoolean()
                        && flag.getAsBoolean();
        Picture[] pictures = new Picture[2];
        for (int i = 0; i < 2; i++) {
            int size = i == 0 ? field : ICON;
            String suffix = i == 0 ? "" : "_icon";
            Canvas canvas = new Canvas(files, size, suffix, deep ? 16 : 32);
            int dx = (int) Math.round(offset[0] * size / field);
            int dy = (int) Math.round(offset[1] * size / field);
            int form = Math.clamp(request.form(), 1, FORMS);
            if (complete.isEmpty()) {
                canvas.draw(growth, GROWTH, ofBlade, form, 0, dx, dy);
                if (!request.loose()) {
                    // Few handles grow. One without such a file stays as it is.
                    canvas.draw(handle, GROWTH, ofHandle, form, 0, 0, 0);
                    canvas.draw(handle, "", ofHandle, form, 0, 0, 0);
                    canvas.draw(handle, GROWTH, ofHandle, form, 1, 0, 0);
                }
                if (loose.isPresent()) {
                    canvas.draw(loose.get(), LOOSE, ofBlade, form, 0, dx, dy);
                } else {
                    canvas.draw(blade, "", ofBlade, form, i == 0 ? draw : 0, dx, dy);
                }
                canvas.draw(growth, GROWTH, ofBlade, form, 1, dx, dy);
            }
            named.ifPresent(found -> canvas.draw(found, NAMED, ofBlade, 1, 0, dx, dy));
            // A drawing of the loose core lies where it should and names its own grip.
            if (request.loose() && loose.isEmpty()) {
                canvas.moveEnd(grip[0] * size / field, grip[1] * size / field);
            }
            pictures[i] = new Picture(size, canvas.colors, canvas.depths, canvas.glow);
        }
        return new Result(pictures[0], pictures[1], grip[0], grip[1], deep);
    }

    private static ResourceLocation own(String path) {
        return ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, path);
    }

    private static Optional<Drawing> find(
            Files files, String item, String family, ResourceLocation id, String kind) {
        return folders(item, family)
                .map(folder -> new Drawing(id, folder))
                .filter(drawing -> files.image(drawing.file(kind, ".png")).isPresent())
                .findFirst();
    }

    static Stream<String> folders(String item, String family) {
        return Stream.of(item, SHARED)
                .flatMap(folder ->
                        family.isEmpty()
                                ? Stream.of(folder)
                                : Stream.of(folder + "/" + family, folder));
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
        private final int depthUnit;
        private final int[] colors;
        private final int[] depths;
        private final boolean[] glow;

        private Canvas(Files files, int size, String suffix, int depthUnit) {
            this.depthUnit = depthUnit;
            this.files = files;
            this.size = size;
            this.suffix = suffix;
            colors = new int[size * size];
            depths = new int[size * size];
            glow = new boolean[size * size];
        }

        /** Moves all of it so that its lower left end is here, where a hand holds it. */
        private void moveEnd(double x, double y) {
            int end = -1;
            for (int i = 0; i < colors.length; i++) {
                if (colors[i] != 0 && (end < 0 || i % size - i / size < end % size - end / size)) {
                    end = i;
                }
            }
            if (end < 0) {
                return;
            }
            int dx = (int) Math.round(x) - end % size;
            int dy = (int) Math.round(y) - end / size;
            int[] oldColors = colors.clone();
            int[] oldDepths = depths.clone();
            boolean[] oldGlow = glow.clone();
            for (int i = 0; i < colors.length; i++) {
                int fromX = i % size - dx;
                int fromY = i / size - dy;
                boolean inside = fromX >= 0 && fromY >= 0 && fromX < size && fromY < size;
                int from = fromY * size + fromX;
                colors[i] = inside ? oldColors[from] : 0;
                depths[i] = inside ? oldDepths[from] : 0;
                glow[i] = inside && oldGlow[from];
            }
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
            int field = image.argb().length / image.width() / (kind.equals(GROWTH) ? 2 : 1);
            if (kind.isEmpty() && field > LARGE && field % LARGE == 0) {
                row = Math.min(row, field / LARGE - 1);
                field = LARGE;
            } else if (kind.isEmpty()) row = 0;
            if (field != LARGE && field != SIZE && field != ICON) {
                return;
            }
            int column = image.width() >= FORMS * field ? form - 1 : 0;
            Optional<Image> thickness =
                    suffix.isEmpty()
                            ? files.image(drawing.file(kind, "_depth.png"))
                            : Optional.empty();
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    int sourceX = column * field + x * field / size;
                    int from = (row * field + y * field / size) * image.width() + sourceX;
                    int toX = x + dx;
                    int toY = y + dy;
                    if (from >= image.argb().length
                            || sourceX >= image.width()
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
                                    .map(map -> Math.max(1, (map.argb()[from] & 255) / depthUnit))
                                    .orElse(2);
                }
            }
        }
    }
}
