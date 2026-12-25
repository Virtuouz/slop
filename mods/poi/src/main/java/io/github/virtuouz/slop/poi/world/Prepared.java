package io.github.virtuouz.slop.poi.world;

import io.github.virtuouz.slop.poi.SlopPoi;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A saved place with its block names looked up, once when it is made or loaded.
 *
 * @param blocks the style's blocks by role, without those that no longer exist
 */
public record Prepared(SavedPlace saved, Map<String, List<Choice>> blocks) {
    public record Choice(BlockState state, int weight) {}

    static Prepared of(SavedPlace saved) {
        Map<String, List<Choice>> blocks = new TreeMap<>();
        saved.style()
                .blocks()
                .forEach((role, choices) -> {
                    List<Choice> found = new ArrayList<>();
                    choices.forEach(choice ->
                            BuiltInRegistries.BLOCK
                                    .getOptional(ResourceLocation.parse(choice.id()))
                                    .ifPresentOrElse(
                                            block ->
                                                    found.add(
                                                            new Choice(
                                                                    block.defaultBlockState(),
                                                                    choice.weight())),
                                            () ->
                                                    SlopPoi.LOGGER.warn(
                                                            "A saved place uses the block {}, which is gone",
                                                            choice.id())));
                    if (!found.isEmpty()) {
                        blocks.put(role, List.copyOf(found));
                    }
                });
        return new Prepared(saved, Map.copyOf(blocks));
    }
}
