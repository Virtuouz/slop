package io.github.virtuouz.slop.combat.client.effect;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.blaze3d.platform.NativeImage;
import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.impl.move.Run;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.phys.Vec3;

public final class HeadCues extends SimpleJsonResourceReloadListener
        implements IdentifiableResourceReloadListener {
    private static final Map<ResourceLocation, Map<String, ResourceLocation>> CUES =
            new HashMap<>();

    private static final Map<ResourceLocation, Vec3> TINTS = new HashMap<>();
    private static final Vec3 SILVER = new Vec3(.93, .96, 1);

    public static Vec3 tint(Run run) {
        return TINTS.getOrDefault(of(run).get("blade_texture"), SILVER);
    }

    /** Pale reflection of the lightest metal texels. The dark haft contributes little. */
    private static Vec3 tint(ResourceManager resources, ResourceLocation texture) {
        if (resources.getResource(texture).isEmpty()) return SILVER;
        try (var stream = resources.open(texture);
                var image = NativeImage.read(stream)) {
            double red = 0, green = 0, blue = 0, total = 0;
            for (int abgr : image.getPixelsRGBA()) {
                if ((abgr >>> 24) < 128) continue;
                int r = abgr & 255, g = abgr >> 8 & 255, b = abgr >> 16 & 255;
                double weight = Math.pow((r + g + b) / 765., 4);
                total += weight;
                red += r * weight;
                green += g * weight;
                blue += b * weight;
            }
            return total == 0
                    ? SILVER
                    : new Vec3(.55, .55, .55)
                            .add(new Vec3(red, green, blue).scale(.45 / (255 * total)));
        } catch (IOException failure) {
            return SILVER;
        }
    }

    private HeadCues() {
        super(new Gson(), "slop_combat/head_cues");
    }

    public static void register() {
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new HeadCues());
    }

    public ResourceLocation getFabricId() {
        return ResourceLocation.parse("slop_combat:head_cues");
    }

    protected void apply(
            Map<ResourceLocation, JsonElement> files,
            ResourceManager resources,
            ProfilerFiller profiler) {
        CUES.clear();
        TINTS.clear();
        files.forEach((id, json) -> {
            try {
                Map<String, ResourceLocation> effects = new HashMap<>();
                json.getAsJsonObject()
                        .entrySet()
                        .forEach(e ->
                                effects.put(
                                        e.getKey(),
                                        ResourceLocation.parse(e.getValue().getAsString())));
                if (effects.containsKey("blade_texture"))
                    TINTS.computeIfAbsent(
                            effects.get("blade_texture"), texture -> tint(resources, texture));
                CUES.put(id, Map.copyOf(effects));
            } catch (RuntimeException ex) {
                SlopCombat.LOGGER.warn("Invalid head cues {}", id, ex);
            }
        });
    }

    public static Map<String, ResourceLocation> of(Run run) {
        var binding = run.plan().profile().rules();
        if (binding.isEmpty()) return Map.of();
        return CUES.getOrDefault(
                run.part().clip(), CUES.getOrDefault(binding.get().binding().main(), Map.of()));
    }

    public static boolean scythe(Run run) {
        return of(run).containsKey("cut")
                && run.plan().graph().edges().getOrDefault("edge", java.util.List.of()).size() >= 2
                && run.track("main") != null;
    }

    public static boolean active(Run run) {
        return !of(run).isEmpty()
                && run.plan().graph().edges().getOrDefault("head", java.util.List.of()).size() == 2
                && run.track("main") != null;
    }
}
