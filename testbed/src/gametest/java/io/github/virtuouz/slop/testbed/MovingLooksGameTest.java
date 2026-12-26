package io.github.virtuouz.slop.testbed;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.core.api.look.Loop;
import io.github.virtuouz.slop.core.api.look.MovingLook;
import io.github.virtuouz.slop.core.api.look.MovingPicture;
import io.github.virtuouz.slop.core.api.look.Picture;
import io.github.virtuouz.slop.core.api.look.Strip;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;

/** Every moving look of all mods fits together. In the game a broken one only stands still. */
public final class MovingLooksGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void everyFileFits(GameTestHelper helper) throws IOException {
        int checked = 0;
        for (Path root :
                FabricLoader.getInstance().getAllMods().stream()
                        .filter(mod -> mod.getMetadata().getId().startsWith("slop_"))
                        .flatMap(mod -> mod.findPath("assets").stream())
                        .toList()) {
            List<Path> files;
            try (Stream<Path> all = Files.walk(root)) {
                files =
                        all.filter(file ->
                                        root.relativize(file).getNameCount() > 2
                                                && root.relativize(file)
                                                        .getName(1)
                                                        .toString()
                                                        .equals("moving")
                                                && file.toString().endsWith(".json"))
                                .toList();
            }
            for (Path file : files) {
                check(helper, file);
                checked++;
            }
        }
        helper.assertTrue(checked > 0, "no moving look was found");
        helper.succeed();
    }

    private static void check(GameTestHelper helper, Path file) throws IOException {
        MovingLook look =
                MovingLook.CODEC
                        .parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(file)))
                        .getOrThrow();
        for (ResourceLocation shining : look.shines()) {
            helper.assertTrue(texture(shining, "") != null, file + " has no " + shining);
        }
        helper.assertTrue(
                look.loops().isEmpty() == look.still().isEmpty(), file + " is only half a look");
        if (look.loops().isEmpty()) {
            return;
        }
        List<Loop> loops = new ArrayList<>();
        for (MovingLook.Loop loop : look.loops()) {
            List<Picture> frames = read(helper, loop.frames());
            helper.assertTrue(frames.size() > 1, loop.frames() + " doesn't move");
            loops.add(new Loop(frames, loop.millis()));
        }
        // This throws if the sizes differ.
        new MovingPicture(read(helper, look.still().orElseThrow()).getFirst(), loops);
    }

    private static List<Picture> read(GameTestHelper helper, ResourceLocation id)
            throws IOException {
        BufferedImage picture = texture(id, "");
        helper.assertTrue(picture != null, "there is no " + id);
        BufferedImage depth = texture(id, "_depth");
        return Strip.read(
                picture.getWidth(), pixels(picture), depth == null ? null : pixels(depth));
    }

    private static int[] pixels(BufferedImage image) {
        return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
    }

    private static BufferedImage texture(ResourceLocation id, String more) throws IOException {
        String path = "/assets/" + id.getNamespace() + "/textures/" + id.getPath() + more + ".png";
        try (InputStream in = MovingLooksGameTest.class.getResourceAsStream(path)) {
            return in == null ? null : ImageIO.read(in);
        }
    }
}
