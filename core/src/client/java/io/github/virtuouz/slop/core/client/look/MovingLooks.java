package io.github.virtuouz.slop.core.client.look;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.core.SlopCore;
import io.github.virtuouz.slop.core.api.look.Loop;
import io.github.virtuouz.slop.core.api.look.MovingLook;
import io.github.virtuouz.slop.core.api.look.MovingPicture;
import io.github.virtuouz.slop.core.api.look.Picture;
import io.github.virtuouz.slop.core.api.look.Strip;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelModifier;
import net.fabricmc.fabric.api.client.model.loading.v1.PreparableModelLoadingPlugin;
import net.fabricmc.fabric.api.renderer.v1.Renderer;
import net.fabricmc.fabric.api.renderer.v1.RendererAccess;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.inventory.InventoryMenu;

/** Gives every model with a {@link MovingLook} what moves or shines in it. */
public final class MovingLooks {
    private static final FileToIdConverter FILES = FileToIdConverter.json("moving");

    private MovingLooks() {}

    /**
     * @param picture nothing if only faces shine
     */
    private record Read(MovingLook look, Optional<MovingPicture> picture) {}

    public static void register() {
        MovingQuads.register();
        PreparableModelLoadingPlugin.<Map<ResourceLocation, Read>>register(
                (manager, executor) -> CompletableFuture.supplyAsync(() -> read(manager), executor),
                (looks, context) ->
                        context.modifyModelAfterBake()
                                .register((model, of) -> change(model, of, looks)));
    }

    private static Map<ResourceLocation, Read> read(ResourceManager manager) {
        Map<ResourceLocation, Read> looks = new HashMap<>();
        FILES.listMatchingResources(manager)
                .forEach((file, resource) -> {
                    try (Reader reader = resource.openAsReader()) {
                        MovingLook look =
                                MovingLook.CODEC
                                        .parse(JsonOps.INSTANCE, JsonParser.parseReader(reader))
                                        .getOrThrow(IllegalArgumentException::new);
                        looks.put(FILES.fileToId(file), new Read(look, picture(manager, look)));
                    } catch (IOException | RuntimeException e) {
                        // The model stays as it is. One broken file must not stop the game.
                        SlopCore.LOGGER.error("Can't read the moving look {}", file, e);
                    }
                });
        return Map.copyOf(looks);
    }

    private static Optional<MovingPicture> picture(ResourceManager manager, MovingLook look)
            throws IOException {
        if (look.still().isEmpty() || look.loops().isEmpty()) {
            return Optional.empty();
        }
        List<Loop> loops = new ArrayList<>();
        for (MovingLook.Loop loop : look.loops()) {
            loops.add(new Loop(strip(manager, loop.frames()), loop.millis()));
        }
        return Optional.of(new MovingPicture(strip(manager, look.still().get()).getFirst(), loops));
    }

    /** A texture and, if there is one, the thickness of its pixels beside it. */
    private static List<Picture> strip(ResourceManager manager, ResourceLocation texture)
            throws IOException {
        ResourceLocation file = texture.withPath(path -> "textures/" + path + ".png");
        ResourceLocation thickness = texture.withPath(path -> "textures/" + path + "_depth.png");
        try (InputStream in = manager.open(file);
                NativeImage image = NativeImage.read(in)) {
            int[] depths = null;
            if (manager.getResource(thickness).isPresent()) {
                try (InputStream more = manager.open(thickness);
                        NativeImage gray = NativeImage.read(more)) {
                    depths = argb(gray);
                }
            }
            return Strip.read(image.getWidth(), argb(image), depths);
        }
    }

    private static int[] argb(NativeImage image) {
        int[] pixels = image.getPixelsRGBA();
        for (int i = 0; i < pixels.length; i++) {
            // NativeImage keeps blue where ARGB has red.
            int abgr = pixels[i];
            pixels[i] = abgr & 0xFF00FF00 | (abgr & 255) << 16 | abgr >> 16 & 255;
        }
        return pixels;
    }

    /** The model's file. The game names an item's by the item alone. */
    private static ResourceLocation file(ModelModifier.AfterBake.Context of) {
        if (of.resourceId() != null) {
            return of.resourceId();
        }
        ModelResourceLocation top = of.topLevelId();
        return top.getVariant().equals(ModelResourceLocation.INVENTORY_VARIANT)
                ? top.id().withPrefix("item/")
                : top.id();
    }

    private static BakedModel change(
            BakedModel model, ModelModifier.AfterBake.Context of, Map<ResourceLocation, Read> all) {
        Read read = all.get(file(of));
        if (read == null
                || model == null
                || model instanceof MovingModel
                || model instanceof ShiningModel) {
            return model;
        }
        if (read.picture().isPresent()) {
            return moving(model, read.look(), read.picture().get(), texture -> sprite(of, texture));
        }
        Renderer renderer = RendererAccess.INSTANCE.getRenderer();
        return renderer == null || read.look().shines().isEmpty()
                ? model
                : new ShiningModel(model, read.look().shines(), renderer);
    }

    private static TextureAtlasSprite sprite(
            ModelModifier.AfterBake.Context of, ResourceLocation texture) {
        return of.textureGetter().apply(new Material(InventoryMenu.BLOCK_ATLAS, texture));
    }

    private static BakedModel moving(
            BakedModel model,
            MovingLook look,
            MovingPicture picture,
            Function<ResourceLocation, TextureAtlasSprite> sprites) {
        List<Skin> skins = new ArrayList<>();
        for (int i = 0; i < look.loops().size(); i++) {
            skins.add(
                    Skin.of(
                            sprites.apply(look.loops().get(i).frames()),
                            picture.loops().get(i).frames().size()));
        }
        Skin still = Skin.of(sprites.apply(look.still().orElseThrow()), 1);
        return new MovingModel(model, new MovingQuads(picture, still, skins));
    }
}
