package io.github.virtuouz.slop.combat.client.pose;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.impl.pose.TrailStyles;
import io.github.virtuouz.slop.core.client.BossTrails;
import java.util.Map;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

public final class TrailFiles extends SimpleJsonResourceReloadListener
        implements IdentifiableResourceReloadListener {
    private static TrailStyles current = new TrailStyles(Map.of(), SlopCombat.LOGGER::warn);

    private TrailFiles() {
        super(new Gson(), "slop_combat/trail");
    }

    static void register() {
        BossTrails.provide(Trail::boss);
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES)
                .registerReloadListener(new TrailFiles());
    }

    public static TrailStyles styles() {
        return current;
    }

    @Override
    public ResourceLocation getFabricId() {
        return ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "trails");
    }

    @Override
    protected void apply(
            Map<ResourceLocation, JsonElement> files,
            ResourceManager resources,
            ProfilerFiller profiler) {
        current = new TrailStyles(files, SlopCombat.LOGGER::warn);
    }
}
