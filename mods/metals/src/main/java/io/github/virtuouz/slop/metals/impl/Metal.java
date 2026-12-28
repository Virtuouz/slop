package io.github.virtuouz.slop.metals.impl;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import io.github.virtuouz.slop.core.api.gear.Loaded;
import io.github.virtuouz.slop.metals.SlopMetals;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.event.registry.DynamicRegistries;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

/**
 * A metal and its step on the way to the best: {@code data/<pack>/slop_metals/metal/<name>.json}.
 * See {@code docs/metals.md}.
 *
 * @param level what its tools have; its ores need a pickaxe of the level below
 * @param ores what it is mined from
 * @param pickaxe the one that is named to players who need this level
 * @param tools the tags of blocks that its tools can't mine, by which they are recognized
 */
public record Metal(
        int level,
        Optional<TagKey<Block>> ores,
        Optional<ResourceLocation> pickaxe,
        List<TagKey<Block>> tools) {
    public static final ResourceKey<Registry<Loaded<Metal>>> REGISTRY =
            ResourceKey.createRegistryKey(SlopMetals.id("metal"));

    private static final Codec<TagKey<Block>> BLOCKS = TagKey.hashedCodec(Registries.BLOCK);

    static final Codec<Metal> CODEC =
            DataCodecs.strict(
                    RecordCodecBuilder.create(i ->
                            i.group(
                                            Codec.intRange(0, 1000)
                                                    .fieldOf("level")
                                                    .forGetter(Metal::level),
                                            BLOCKS.optionalFieldOf("ores").forGetter(Metal::ores),
                                            ResourceLocation.CODEC
                                                    .optionalFieldOf("pickaxe")
                                                    .forGetter(Metal::pickaxe),
                                            BLOCKS.listOf()
                                                    .optionalFieldOf("tools", List.of())
                                                    .forGetter(Metal::tools))
                                    .apply(i, Metal::new)),
                    "level",
                    "ores",
                    "pickaxe",
                    "tools");

    public static void register() {
        DynamicRegistries.registerSynced(REGISTRY, Loaded.codec(CODEC));
    }
}
