package io.github.virtuouz.slop.combat.client.pose;

import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.impl.clip.Clip;
import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.Nullable;

/**
 * The drawn bodies of moves: {@code assets/<pack>/slop_combat/clip/<id>.clip}. Without its file a
 * move still shows: the usual body follows the blade.
 */
public final class Clips extends SimplePreparableReloadListener<Map<ResourceLocation, Clip>>
        implements IdentifiableResourceReloadListener {
    private static final String FOLDER = "slop_combat/clip";
    private static final String END = ".clip";
    // A clip is some ten thousand bytes. Nothing a pack brings may fill the memory.
    private static final int LARGEST = 4 << 20;

    private static Map<ResourceLocation, Clip> clips = Map.of();
    // Those without a file, or with a broken one, that the log already names.
    private static final Set<ResourceLocation> MISSED = new HashSet<>();

    private Clips() {}

    public static void register() {
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new Clips());
    }

    @Nullable
    static Clip get(ResourceLocation id) {
        Clip clip = clips.get(id);
        if (clip == null && MISSED.add(id)) {
            SlopCombat.LOGGER.warn("There is no clip {}. The usual body follows its blade.", id);
        }
        return clip;
    }

    @Override
    public ResourceLocation getFabricId() {
        return ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "clips");
    }

    @Override
    protected Map<ResourceLocation, Clip> prepare(
            ResourceManager resources, ProfilerFiller profiler) {
        Map<ResourceLocation, Clip> read = new HashMap<>();
        for (Map.Entry<ResourceLocation, Resource> file :
                resources.listResources(FOLDER, path -> path.getPath().endsWith(END)).entrySet()) {
            String path = file.getKey().getPath();
            ResourceLocation id =
                    file.getKey()
                            .withPath(
                                    path.substring(
                                            FOLDER.length() + 1, path.length() - END.length()));
            try (var from = file.getValue().open()) {
                read.put(id, Clip.read(from.readNBytes(LARGEST)));
            } catch (IOException | IllegalArgumentException e) {
                SlopCombat.LOGGER.error(
                        "Clip {}: {}. The usual body follows its blade.", id, e.getMessage());
            }
        }
        return Map.copyOf(read);
    }

    @Override
    protected void apply(
            Map<ResourceLocation, Clip> read, ResourceManager resources, ProfilerFiller profiler) {
        clips = read;
        MISSED.clear();
    }
}
