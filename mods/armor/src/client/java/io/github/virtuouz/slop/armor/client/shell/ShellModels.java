package io.github.virtuouz.slop.armor.client.shell;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.virtuouz.slop.armor.SlopArmor;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;

/** All models of shells: {@code assets/<namespace>/shell_models/<name>_<tier>.json}. */
final class ShellModels implements SimpleSynchronousResourceReloadListener {
    private static final String FOLDER = "shell_models";
    private static final String END = ".json";

    private static volatile Map<ResourceLocation, Look> looks = Map.of();

    private ShellModels() {}

    /** A model with its two pictures. */
    record Look(ShellModel model, ResourceLocation picture, ResourceLocation glow) {}

    static void register() {
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES)
                .registerReloadListener(new ShellModels());
    }

    /** The model of a shell in one of its five forms, or null if there is none. */
    static Look get(ResourceLocation shell, int form) {
        return looks.get(shell.withSuffix("_" + form));
    }

    @Override
    public ResourceLocation getFabricId() {
        return SlopArmor.id(FOLDER);
    }

    @Override
    public void onResourceManagerReload(ResourceManager manager) {
        Map<ResourceLocation, Look> read = new HashMap<>();
        manager.listResources(FOLDER, path -> path.getPath().endsWith(END))
                .forEach((file, resource) -> {
                    ResourceLocation id =
                            file.withPath(path ->
                                    path.substring(
                                            FOLDER.length() + 1, path.length() - END.length()));
                    try (Reader reader = resource.openAsReader()) {
                        JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                        String picture = "textures/entity/shell/" + id.getPath();
                        read.put(
                                id,
                                new Look(
                                        ShellModel.read(json),
                                        id.withPath(picture + ".png"),
                                        id.withPath(picture + "_glow.png")));
                    } catch (Exception e) {
                        // One broken file of a resource pack must not stop the game.
                        SlopArmor.LOGGER.error("Can't read the armor model {}", file, e);
                    }
                });
        looks = Map.copyOf(read);
    }
}
