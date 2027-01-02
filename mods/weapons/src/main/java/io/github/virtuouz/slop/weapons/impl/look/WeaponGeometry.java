package io.github.virtuouz.slop.weapons.impl.look;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.combat.BladeModel;
import io.github.virtuouz.slop.weapons.SlopWeapons;
import io.github.virtuouz.slop.weapons.impl.WeaponEntries;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeSet;
import java.util.regex.Pattern;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;

/** Unturned Bedrock boxes, in texels about the joint. +X is the back and +Y the tip. */
public final class WeaponGeometry {
    private WeaponGeometry() {}

    private static final Pattern FORM = Pattern.compile("f([1-5])([1-5])_.*");
    private static final Codec<Vector3f> VECTOR =
            Codec.floatRange(-4096, 4096)
                    .listOf(3, 3)
                    .xmap(
                            v -> new Vector3f(v.get(0), v.get(1), v.get(2)),
                            v -> List.of(v.x, v.y, v.z));

    public record Section(List<Vector3f> points, float radius) {
        static final Codec<Section> CODEC =
                RecordCodecBuilder.create(b ->
                        b.group(
                                        VECTOR.listOf(2, 9)
                                                .fieldOf("points")
                                                .forGetter(Section::points),
                                        Codec.floatRange(0, 4096)
                                                .fieldOf("radius")
                                                .forGetter(Section::radius))
                                .apply(b, Section::new));
    }

    public record Facts(
            int density,
            float width,
            boolean pictureOutline,
            Map<String, Vector3f> sockets,
            Map<String, Section> sections) {
        /** A separate renderer follows this socket in third person. */
        public boolean separateHead(net.minecraft.world.item.ItemDisplayContext context) {
            return switch (context) {
                case THIRD_PERSON_LEFT_HAND, THIRD_PERSON_RIGHT_HAND ->
                        sockets.containsKey("detached");
                default -> false;
            };
        }

        static final Codec<Facts> CODEC =
                RecordCodecBuilder.create(b ->
                        b.group(
                                        Codec.intRange(8, 64)
                                                .optionalFieldOf("texels_per_block", 32)
                                                .forGetter(Facts::density),
                                        Codec.floatRange(.01f, 32)
                                                .optionalFieldOf("picture_width", .85f)
                                                .forGetter(Facts::width),
                                        Codec.BOOL
                                                .optionalFieldOf("picture_outline", false)
                                                .forGetter(Facts::pictureOutline),
                                        Codec.unboundedMap(Codec.STRING, VECTOR)
                                                .fieldOf("sockets")
                                                .forGetter(Facts::sockets),
                                        Codec.unboundedMap(Codec.STRING, Section.CODEC)
                                                .optionalFieldOf("sections", Map.of())
                                                .forGetter(Facts::sections))
                                .apply(b, Facts::new));
    }

    record Box(Vector3f low, Vector3f high, int u, int v) {}

    public record Part(
            ResourceLocation id,
            Facts facts,
            List<Box> boxes,
            WeaponLook.Image image,
            Optional<WeaponLook.Image> mask) {
        public int[] paint(MaterialColors colors) {
            int[] pixels = image.argb().clone();
            for (int i = 0; i < pixels.length; i++) {
                if ((pixels[i] >>> 24) >= 128) pixels[i] = colors.color(pixels[i]);
                else pixels[i] = 0;
            }
            return pixels;
        }
    }

    public record Whole(
            Part handle,
            Part head,
            Vector3f grip,
            Optional<Vector3f> second,
            float unit,
            BladeModel.Outline outline,
            BladeModel.Edge edge,
            Vector3f center,
            float span) {
        /** Small conversions keep the sprite's hold. Large models keep the camera clearance cap. */
        public float firstPerson(WeaponLook.Result picture, float normal, float calibrated) {
            return head.facts.pictureOutline && picture.picture().size() == WeaponLook.SIZE
                    ? picture.firstPerson(normal, calibrated)
                    : Math.min(normal, calibrated);
        }

        /** A converted blade keeps its original ground contact, projected length and trail. */
        public Whole calibrated(WeaponLook.Result picture) {
            if (!head.facts.pictureOutline) return this;
            var original = picture.outline();
            if (original.isEmpty()) return this;
            var shape = original.get();
            float end = grip.y;
            for (Box box : head.boxes) end = Math.max(end, box.high.y);
            if (end <= grip.y) return this;
            return new Whole(
                    handle,
                    head,
                    grip,
                    second,
                    shape.length() / (end - grip.y),
                    new BladeModel.Outline(0, 0, shape.length(), shape.back()),
                    picture.edge(edge.family(), edge.form()).orElse(edge),
                    center,
                    span);
        }
    }

    public static Optional<Whole> compose(
            WeaponLook.Files files,
            WeaponLook.Request request,
            String bladeFamily,
            String handleFamily) {
        if (request.loose() || request.named().isPresent()) return Optional.empty();
        try {
            var head = find(files, request, request.headId(), bladeFamily);
            if (head.isEmpty()) return Optional.empty();
            return find(files, request, request.handleId(), handleFamily)
                    .map(handle -> join(handle, head.get(), bladeFamily, request.form()));
        } catch (RuntimeException e) {
            SlopWeapons.LOGGER.warn(
                    "Skipping weapon model for {} and {}: {}",
                    request.headId(),
                    request.handleId(),
                    e.getMessage());
            return Optional.empty();
        }
    }

    private static Optional<Part> find(
            WeaponLook.Files files,
            WeaponLook.Request request,
            ResourceLocation part,
            String family) {
        // A plain /give without a material is iron.
        if (family.isEmpty() && WeaponEntries.ITEMS.containsKey(request.item())) family = "metal";
        for (String folder : WeaponLook.folders(request.item(), family).toList()) {
            var id = part.withPath("weapon_models/" + folder + "/" + part.getPath());
            var geo = files.text(id.withSuffix(".geo.json"));
            if (geo.isEmpty()) continue;
            var facts =
                    Facts.CODEC
                            .parse(
                                    JsonOps.INSTANCE,
                                    JsonParser.parseString(
                                            files.text(id.withSuffix(".json")).orElseThrow()))
                            .getOrThrow();
            var model =
                    JsonParser.parseString(geo.get())
                            .getAsJsonObject()
                            .getAsJsonArray("minecraft:geometry")
                            .get(0)
                            .getAsJsonObject();
            var desc = model.getAsJsonObject("description");
            int w = desc.get("texture_width").getAsInt(), h = desc.get("texture_height").getAsInt();
            var texture = files.image(id.withSuffix(".png")).orElseThrow();
            var mask = files.image(id.withSuffix("_glowmask.png"));
            if (w < 1 || h < 1 || w > 2048 || h > 2048)
                throw new IllegalArgumentException("texture dimensions");
            var image = column(texture, w, h, request.form());
            mask = mask.map(m -> column(m, w, h, request.form()));
            List<Box> boxes = new ArrayList<>();
            for (var node : model.getAsJsonArray("bones")) {
                var bone = node.getAsJsonObject();
                var form = FORM.matcher(bone.get("name").getAsString());
                if (form.matches()
                        && (request.form() < Integer.parseInt(form.group(1))
                                || request.form() > Integer.parseInt(form.group(2)))) continue;
                if (bone.has("rotation")) throw new IllegalArgumentException("turned bone");
                if (!bone.has("cubes")) continue;
                for (var entry : bone.getAsJsonArray("cubes")) {
                    var cube = entry.getAsJsonObject();
                    Vector3f low = vector(cube, "origin"), size = vector(cube, "size");
                    low.x = -low.x - size.x;
                    var uv = cube.getAsJsonArray("uv");
                    int u = uv.get(0).getAsBigDecimal().intValueExact(),
                            v = uv.get(1).getAsBigDecimal().intValueExact();
                    if (cube.has("rotation")
                            || cube.has("inflate")
                            || cube.has("mirror")
                            || boxes.size() >= 1024
                            || size.x < 1
                            || size.y < 1
                            || size.z < 1
                            || !new Vector3f(size).floor().equals(size)
                            || u < 0
                            || v < 0
                            || u + 2 * (size.x + size.z) > w
                            || v + size.y + size.z > h)
                        throw new IllegalArgumentException("unsupported box or UV");
                    boxes.add(new Box(low, new Vector3f(low).add(size), u, v));
                }
            }
            if (boxes.isEmpty()) return Optional.empty();
            // A single texture is shared even between forms that show different bones.
            var skin = texture == image ? id : id.withSuffix("/form" + request.form());
            return Optional.of(new Part(skin, facts, List.copyOf(boxes), image, mask));
        }
        return Optional.empty();
    }

    static WeaponLook.Image column(WeaponLook.Image image, int w, int h, int form) {
        if (image.width() == w && image.argb().length == w * h) return image;
        if (image.width() != 5 * w || image.argb().length != 5 * w * h)
            throw new IllegalArgumentException("texture dimensions");
        int[] pixels = new int[w * h];
        for (int y = 0; y < h; y++)
            System.arraycopy(image.argb(), (5 * y + form - 1) * w, pixels, y * w, w);
        return new WeaponLook.Image(w, pixels);
    }

    private static Vector3f vector(JsonObject cube, String name) {
        return VECTOR.parse(JsonOps.INSTANCE, cube.get(name)).getOrThrow();
    }

    // ItemGrip reads a diagonal picture. Its grip is our origin, its back the (-1,1) diagonal.
    private static Whole join(Part handle, Part head, String family, int form) {
        Facts facts = handle.facts;
        if (facts.density != head.facts.density || facts.width != head.facts.width)
            throw new IllegalArgumentException("incompatible units");
        float unit = 1 / (facts.width * facts.density);
        Vector3f grip = Objects.requireNonNull(facts.sockets.get("grip"), "missing grip");
        Vector3f tip =
                new Vector3f(
                                Objects.requireNonNull(
                                        head.facts.sockets.getOrDefault(
                                                "tip_" + form, head.facts.sockets.get("tip")),
                                        "missing tip"))
                        .sub(grip);
        if (!(tip.y > 0)) throw new IllegalArgumentException("tip below grip");
        List<Box> boxes = new ArrayList<>(handle.boxes);
        boxes.addAll(head.boxes);
        Vector3f min = new Vector3f(Float.MAX_VALUE), max = new Vector3f(-Float.MAX_VALUE);
        var heights = new TreeSet<Float>();
        for (Box box : boxes) {
            min.min(box.low);
            max.max(box.high);
            heights.add(box.low.y);
            heights.add(box.high.y);
        }
        var back = new ArrayList<BladeModel.Point>();
        float middle = grip.y + tip.y / 2, front = Float.POSITIVE_INFINITY;
        // A stair lip can touch the middle of a long box.
        for (float y = grip.y + 1; y < max.y; y++) heights.add(y);
        for (Box box : boxes) {
            if (box.low.y <= middle && box.high.y >= middle) front = Math.min(front, box.low.x);
        }
        for (float y : heights.tailSet(grip.y, false)) {
            float across = Float.NEGATIVE_INFINITY;
            for (Box box : boxes) {
                if (box.low.y <= y && box.high.y >= y) across = Math.max(across, box.high.x);
            }
            if (!Float.isFinite(across)) continue;
            back.add(new BladeModel.Point((y - grip.y) * unit, (across - grip.x) * unit));
        }
        if (back.isEmpty()) throw new IllegalArgumentException("empty outline");
        float side = Float.isFinite(front) ? front - grip.x : tip.x / 2;
        float d = unit / (float) Math.sqrt(2);
        var edge =
                new BladeModel.Edge(
                        (tip.y / 2 - side) * d,
                        (tip.y / 2 + side) * d,
                        (tip.y - tip.x) * d,
                        (tip.y + tip.x) * d,
                        family,
                        form);
        var outline = new BladeModel.Outline(0, 0, tip.length() * unit, List.copyOf(back));
        Vector3f extent = new Vector3f(max).sub(min);
        return new Whole(
                handle,
                head,
                grip,
                Optional.ofNullable(facts.sockets.get("second")),
                unit,
                outline,
                edge,
                min.lerp(max, .5f),
                Math.max(extent.x, Math.max(extent.y, extent.z)));
    }
}
