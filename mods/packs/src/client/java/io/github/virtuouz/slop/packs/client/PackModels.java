package io.github.virtuouz.slop.packs.client;

import com.google.gson.JsonParser;
import io.github.virtuouz.slop.packs.SlopPacks;
import io.github.virtuouz.slop.packs.impl.PackKind;
import java.io.Reader;
import java.util.EnumMap;
import java.util.Map;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jetbrains.annotations.Nullable;

/** The models in {@code assets/slop_packs/pack_models}, which resource packs can replace. */
final class PackModels implements SimpleSynchronousResourceReloadListener {
    private static volatile Map<PackKind, Look> looks = Map.of();

    record Look(PackModel model, RenderType type) {}

    private PackModels() {}

    static void register() {
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES)
                .registerReloadListener(new PackModels());
    }

    /** Null if its file is broken. */
    @Nullable
    static Look get(PackKind kind) {
        return looks.get(kind);
    }

    @Override
    public ResourceLocation getFabricId() {
        return SlopPacks.id("pack_models");
    }

    @Override
    public void onResourceManagerReload(ResourceManager manager) {
        Map<PackKind, Look> read = new EnumMap<>(PackKind.class);
        for (PackKind kind : PackKind.ALL) {
            ResourceLocation file = SlopPacks.id("pack_models/" + kind.id() + ".json");
            try (Reader reader = manager.openAsReader(file)) {
                PackModel model =
                        new PackModel(JsonParser.parseReader(reader).getAsJsonObject());
                ResourceLocation picture =
                        SlopPacks.id("textures/entity/pack/" + kind.id() + ".png");
                read.put(kind, new Look(model, RenderType.entityCutoutNoCull(picture)));
            } catch (Exception e) {
                // One broken file of a resource pack must not stop the game.
                SlopPacks.LOGGER.error("Can't read the model {}", file, e);
            }
        }
        looks = read;
    }
}
