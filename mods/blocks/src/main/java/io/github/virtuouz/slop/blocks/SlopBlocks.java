package io.github.virtuouz.slop.blocks;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.registry.CompostingChanceRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.CustomValue;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SlopBlocks implements ModInitializer {
    private static final Logger LOG = LoggerFactory.getLogger("slop_blocks");
    private static final String KEY = "slop_blocks:blocks";
    static final Map<ResourceLocation, Block> PLANTS = new LinkedHashMap<>();

    @Override
    public void onInitialize() {
        for (ModContainer mod : FabricLoader.getInstance().getAllMods()) {
            CustomValue list = mod.getMetadata().getCustomValue(KEY);
            if (list == null) continue;
            if (list.getType() != CustomValue.CvType.ARRAY) {
                LOG.warn("{} needs an array for {}", mod.getMetadata().getId(), KEY);
                continue;
            }
            for (CustomValue value : list.getAsArray()) {
                try {
                    load(mod, value.getAsString());
                } catch (IOException | RuntimeException e) {
                    LOG.error("Bad {} entry in {}", KEY, mod.getMetadata().getId(), e);
                }
            }
        }
    }

    private static void load(ModContainer mod, String name) throws IOException {
        ResourceLocation id =
                ResourceLocation.fromNamespaceAndPath(mod.getMetadata().getId(), name);
        if (!name.matches("[a-z0-9_-]+")
                || BuiltInRegistries.BLOCK.containsKey(id)
                || BuiltInRegistries.ITEM.containsKey(id))
            throw new IllegalArgumentException("Invalid or taken name " + id);
        String file = "slop_blocks/" + name + ".json";
        JsonObject json;
        try (var reader =
                Files.newBufferedReader(
                        mod.findPath(file).orElseThrow(() -> new IOException(file)))) {
            json = JsonParser.parseReader(reader).getAsJsonObject();
        }
        String kind = GsonHelper.getAsString(json, "kind");
        boolean cube = kind.equals("cube");
        int light = GsonHelper.getAsInt(json, "light", 0);
        float strength = GsonHelper.getAsFloat(json, "hardness", cube ? 1.5f : 0);
        float compost = GsonHelper.getAsFloat(json, "compost", 0);
        if (light < 0
                || light > 15
                || !(compost >= 0 && compost <= 1)
                || !Float.isFinite(strength)
                || strength < 0)
            throw new IllegalArgumentException("Bad light, compost or hardness for " + id);
        SoundType sound =
                switch (GsonHelper.getAsString(json, "sound", cube ? "stone" : "grass")) {
                    case "stone" -> SoundType.STONE;
                    case "wood" -> SoundType.WOOD;
                    case "grass" -> SoundType.GRASS;
                    case "fungus" -> SoundType.FUNGUS;
                    case "roots" -> SoundType.ROOTS;
                    default -> throw new IllegalArgumentException("Unknown sound for " + id);
                };
        var settings =
                BlockBehaviour.Properties.of()
                        .sound(sound)
                        .strength(strength)
                        .lightLevel(state -> light);
        if (GsonHelper.getAsBoolean(json, "requires_tool", false))
            settings.requiresCorrectToolForDrops();
        if (!cube) settings.noCollission().pushReaction(PushReaction.DESTROY);
        Block block = cube ? new Block(settings) : Plant.create(settings, kind, json);
        Registry.register(BuiltInRegistries.BLOCK, id, block);
        Registry.register(BuiltInRegistries.ITEM, id, new BlockItem(block, new Item.Properties()));
        if (!cube) PLANTS.put(id, block);
        if (compost > 0) CompostingChanceRegistry.INSTANCE.add(block, compost);
        ItemGroupEvents.modifyEntriesEvent(
                        cube ? CreativeModeTabs.BUILDING_BLOCKS : CreativeModeTabs.NATURAL_BLOCKS)
                .register(entries -> entries.accept(block));
    }
}
