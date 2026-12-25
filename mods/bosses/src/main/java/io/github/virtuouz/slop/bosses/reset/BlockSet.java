package io.github.virtuouz.slop.bosses.reset;

import com.google.gson.JsonParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Block ids and {@code #tags}. */
record BlockSet(Set<Block> blocks, List<TagKey<Block>> tags) {
    static BlockSet parse(List<String> names, String where) {
        Set<Block> blocks = new HashSet<>();
        List<TagKey<Block>> tags = new ArrayList<>();
        for (String name : names) {
            if (name.startsWith("#")) {
                tags.add(TagKey.create(Registries.BLOCK, JsonFields.id(name.substring(1), where)));
            } else {
                blocks.add(
                        BuiltInRegistries.BLOCK
                                .getOptional(JsonFields.id(name, where))
                                .orElseThrow(() ->
                                        new JsonParseException(
                                                where + ": there is no block " + name)));
            }
        }
        return new BlockSet(blocks, tags);
    }

    /** Tags are only known once a world runs. A misspelled one would silently match nothing. */
    void checkTags(String where) {
        for (TagKey<Block> tag : tags) {
            if (BuiltInRegistries.BLOCK.getTag(tag).isEmpty()) {
                throw new JsonParseException(where + ": there is no block tag #" + tag.location());
            }
        }
    }

    boolean matches(BlockState state) {
        if (blocks.contains(state.getBlock())) {
            return true;
        }
        for (TagKey<Block> tag : tags) {
            if (state.is(tag)) {
                return true;
            }
        }
        return false;
    }
}
