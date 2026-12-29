package io.github.virtuouz.slop.tooltips.client.style;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.tooltips.impl.GearText;
import io.github.virtuouz.slop.tooltips.impl.style.Match;
import io.github.virtuouz.slop.tooltips.impl.style.Selection;
import io.github.virtuouz.slop.tooltips.impl.style.TooltipStyle;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.tags.TagKey;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** The loaded styles, and which item a tooltip belongs to. */
public final class Styles {
    private static final Logger LOGGER = LoggerFactory.getLogger("slop_tooltips");
    private static final ResourceLocation MINIMAL = id("minimal");

    private static final Map<ResourceLocation, TooltipStyle> STYLES = new HashMap<>();
    private static final Map<ResourceLocation, Match> MATCHES = new HashMap<>();
    private static final List<Function<ItemStack, ResourceLocation>> CHOOSERS = new ArrayList<>();

    private static final Map<ResourceLocation, JsonObject> FROM_CODE = new HashMap<>();
    private static final List<BiConsumer<ItemStack, List<ClientTooltipComponent>>> PARTS =
            new ArrayList<>();

    /**
     * The name line of each tooltip built, to its item. The line is the same object on its way to
     * being drawn, whichever screen asks for it.
     */
    private static final Map<FormattedCharSequence, ItemStack> NAMES = new WeakHashMap<>();

    private Styles() {}

    public static void listen() {
        ResourceLocation late = id("late");
        // Last, so that the name line is not replaced after it was noted.
        ItemTooltipCallback.EVENT.addPhaseOrdering(Event.DEFAULT_PHASE, late);
        ItemTooltipCallback.EVENT.register(
                late,
                (stack, context, flag, lines) -> {
                    // Item search builds tooltips too, on another thread.
                    if (RenderSystem.isOnRenderThread() && !lines.isEmpty()) {
                        GearText.include(stack, lines);
                        NAMES.put(lines.getFirst().getVisualOrderText(), stack);
                    }
                });
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES)
                .registerReloadListener(
                        new SimpleSynchronousResourceReloadListener() {
                            @Override
                            public ResourceLocation getFabricId() {
                                return id("styles");
                            }

                            @Override
                            public void onResourceManagerReload(ResourceManager resources) {
                                load(resources);
                            }
                        });
    }

    public static void register(ResourceLocation id, JsonObject style) {
        FROM_CODE.put(id, style);
        // Files were read already if the game is running.
        if (!STYLES.containsKey(id)) {
            add(id, "registered in code", style, null);
        }
    }

    public static void addParts(BiConsumer<ItemStack, List<ClientTooltipComponent>> parts) {
        PARTS.add(parts);
    }

    public static void addParts(ItemStack stack, List<ClientTooltipComponent> tooltip) {
        PARTS.forEach(parts -> parts.accept(stack, tooltip));
    }

    public static boolean exists(ResourceLocation id) {
        return STYLES.containsKey(id);
    }

    public static void addChooser(Function<ItemStack, ResourceLocation> chooser) {
        CHOOSERS.add(chooser);
    }

    /** The item whose tooltip starts with this line, or null. */
    public static ItemStack item(FormattedCharSequence name) {
        return NAMES.get(name);
    }

    /** The style of an item, or null if no style could be loaded at all. */
    public static TooltipStyle of(ItemStack stack) {
        for (Function<ItemStack, ResourceLocation> chooser : CHOOSERS) {
            ResourceLocation chosen = chooser.apply(stack);
            if (chosen != null) {
                return STYLES.getOrDefault(chosen, STYLES.get(MINIMAL));
            }
        }
        return Selection.select(
                        MATCHES,
                        BuiltInRegistries.ITEM.getKey(stack.getItem()),
                        tag -> stack.is(TagKey.create(Registries.ITEM, tag)),
                        stack.getRarity().getSerializedName())
                .map(STYLES::get)
                .orElse(STYLES.get(MINIMAL));
    }

    private static void load(ResourceManager resources) {
        STYLES.clear();
        MATCHES.clear();
        Map<ResourceLocation, Resource> files = new HashMap<>();
        resources
                .listResources("tooltip_styles", file -> file.getPath().endsWith(".json"))
                .forEach((file, resource) -> {
                    String path = file.getPath();
                    int end = path.length() - ".json".length();
                    files.put(
                            file.withPath(path.substring("tooltip_styles/".length(), end)),
                            resource);
                });
        FROM_CODE.forEach((name, style) -> {
            if (!files.containsKey(name)) {
                add(name, "registered in code", style, resources);
            }
        });
        files.forEach((name, resource) -> {
            try (Reader reader = resource.openAsReader()) {
                add(
                        name,
                        "from " + resource.sourcePackId(),
                        JsonParser.parseReader(reader),
                        resources);
            } catch (IOException | JsonParseException e) {
                broken(name, "from " + resource.sourcePackId(), e);
            }
        });
    }

    /**
     * @param resources to check that the pictures exist, or null before anything was loaded
     */
    private static void add(
            ResourceLocation name, String source, JsonElement json, ResourceManager resources) {
        try {
            TooltipStyle style =
                    TooltipStyle.CODEC
                            .parse(JsonOps.INSTANCE, json)
                            .getOrThrow(JsonParseException::new);
            if (resources != null) {
                style.arts()
                        .flatMap(art ->
                                Stream.concat(Stream.of(art.texture()), art.accent().stream()))
                        .forEach(texture -> {
                            if (resources.getResource(texture).isEmpty()) {
                                throw new JsonParseException("Missing picture " + texture);
                            }
                        });
            }
            STYLES.put(name, style);
            MATCHES.put(name, style.match());
        } catch (JsonParseException e) {
            broken(name, source, e);
        }
    }

    private static void broken(ResourceLocation name, String source, Exception e) {
        LOGGER.error(
                "Tooltip style {} ({}) is broken, its items look minimal: {}",
                name,
                source,
                e.getMessage());
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_tooltips", path);
    }
}
