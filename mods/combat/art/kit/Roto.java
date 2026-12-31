package io.github.virtuouz.slop.combat.impl.clip;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.virtuouz.slop.combat.impl.move.Support;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import org.joml.Vector3f;

/** Project the same quads as the chain preview. Keep the mask independent of guide lines. */
final class Roto {
    private final Path dir;
    private final JsonArray frames;
    private final int width, height;
    private int sample, index;
    private Vector3f root, camera, right, up, forward;
    private JsonObject frame, marks;
    float focal;

    Roto(Path folder, int width, int height) throws IOException {
        dir = folder.resolve("roto");
        frames =
                JsonParser.parseString(Files.readString(dir.resolve("frames.json")))
                        .getAsJsonArray();
        this.width = width;
        this.height = height;
    }

    boolean sample() {
        frame = frames.get(index).getAsJsonObject();
        return sample++ == frame.get("sample").getAsInt();
    }

    boolean done() {
        return index == frames.size();
    }

    private Vector3f vector(String key) {
        var v = frame.getAsJsonArray(key);
        return new Vector3f(v.get(0).getAsFloat(), v.get(1).getAsFloat(), v.get(2).getAsFloat());
    }

    void begin(Vector3f travel) {
        root = travel;
        camera = vector("eye");
        right = vector("right");
        up = vector("up");
        forward = vector("forward");
        focal = frame.get("focal").getAsFloat();
        marks = new JsonObject();
    }

    Vector3f eye(Vector3f point) {
        var p =
                new Vector3f(point)
                        .add(root)
                        .sub(0, 24, 0)
                        .mul(1, -1, -1)
                        .mul((float) Support.PIXEL)
                        .sub(camera);
        return new Vector3f(p.dot(right), p.dot(up), -p.dot(forward));
    }

    void mark(String name, Vector3f point) {
        var p = eye(point);
        if (p.z >= -.08f) return;
        var values = new JsonArray();
        values.add(width / 2f - focal * p.x / p.z);
        values.add(height / 2f + focal * p.y / p.z);
        values.add(-p.z);
        marks.add(name, values);
    }

    void finish(BufferedImage image, float[] depth, double tick, String node) throws IOException {
        var ref = ImageIO.read(dir.resolve("ref" + index + ".png").toFile());
        var background =
                frame.has("plate")
                        ? ImageIO.read(Path.of(frame.get("plate").getAsString()).toFile())
                        : null;
        int key = frame.get("key").getAsInt();
        int threshold = frame.get("threshold").getAsInt();
        var crop = frame.getAsJsonArray("crop");
        int x0 = crop.get(0).getAsInt(), y0 = crop.get(1).getAsInt();
        int x1 = crop.get(2).getAsInt(), y1 = crop.get(3).getAsInt();
        var layer = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        var outline = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        var mask = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        int union = 0, both = 0;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int i = y * width + x;
                boolean kit = Float.isFinite(depth[i]);
                if (kit) {
                    layer.setRGB(x, y, image.getRGB(x, y));
                    if (x == 0
                            || y == 0
                            || x == width - 1
                            || y == height - 1
                            || !Float.isFinite(depth[i - 1])
                            || !Float.isFinite(depth[i + 1])
                            || !Float.isFinite(depth[i - width])
                            || !Float.isFinite(depth[i + width])) outline.setRGB(x, y, 0xff42ffff);
                }
                int a = ref.getRGB(x, y);
                int b = background == null ? key : background.getRGB(x, y);
                boolean actor =
                        x >= x0
                                && y >= y0
                                && x < x1
                                && y < y1
                                && (Math.abs((a & 255) - (b & 255)) > threshold
                                        || Math.abs((a >> 8 & 255) - (b >> 8 & 255)) > threshold
                                        || Math.abs((a >> 16 & 255) - (b >> 16 & 255)) > threshold);
                if (actor) mask.setRGB(x, y, 0x99ff4499);
                if (actor || kit) union++;
                if (actor && kit) both++;
            }
        }
        ImageIO.write(layer, "png", dir.resolve("kit" + index + ".png").toFile());
        ImageIO.write(outline, "png", dir.resolve("edge" + index + ".png").toFile());
        ImageIO.write(mask, "png", dir.resolve("mask" + index + ".png").toFile());
        var result = new JsonObject();
        result.add("marks", marks);
        result.addProperty("tick", tick);
        result.addProperty("node", node);
        if (union > 0) result.addProperty("iou", (double) both / union);
        Files.writeString(dir.resolve("pose" + index + ".json"), result.toString());
        index++;
    }
}
