package io.github.virtuouz.slop.poi.world;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import io.github.virtuouz.slop.poi.planner.plan.Marker;
import java.util.List;
import java.util.Optional;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * Draws one block of furniture, in the materials of the place's style. Pieces are built of oak,
 * stone bricks, red wool and lanterns; red cloth becomes brown, and a style that has blocks for
 * {@code wood}, {@code stone}, {@code cloth} or {@code light} swaps the whole family, such as oak
 * stairs for dark oak stairs.
 */
public final class Furnishing {
    private Furnishing() {}

    static void draw(Prepared place, Canvas canvas, Marker marker) {
        BlockState state;
        if (marker.id().equals(Marker.FIREPLACE)) {
            state =
                    Blocks.CAMPFIRE
                            .defaultBlockState()
                            .setValue(CampfireBlock.FACING, direction(marker.facing()))
                            .setValue(CampfireBlock.LIT, place.saved().history().light() > 0);
        } else {
            Optional<BlockState> read = read(marker.id());
            if (read.isEmpty()) {
                // A block that is gone, or an id of another builder.
                return;
            }
            state = swap(place, read.get());
        }
        canvas.set(marker.pos().x(), marker.pos().y(), marker.pos().z(), state);
    }

    /** A block state as text, or none if the block is gone. */
    public static Optional<BlockState> read(String id) {
        try {
            return Optional.of(
                    BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), id, false)
                            .blockState());
        } catch (CommandSyntaxException e) {
            return Optional.empty();
        }
    }

    /** The same thing in the wood, stone, cloth and light of the style. */
    public static BlockState swap(Prepared place, BlockState state) {
        String name = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        String swapped = null;
        if (name.equals("lantern")) {
            swapped = of(place, "light").orElse(null);
        } else if (name.startsWith("red_")) {
            // Faded unless the style says otherwise, never bright.
            String cloth = of(place, "cloth").orElse("minecraft:brown_wool");
            // The colour is all up to the thing: black_wool gives black_carpet.
            swapped = cloth.replaceFirst("_(wool|carpet)$", "") + name.substring(3);
        } else if (name.contains("oak_") && !name.contains("dark_oak_")) {
            String wood = of(place, "wood").orElse(null);
            if (wood != null) {
                swapped = name.replace("oak_", family(wood) + "_");
            }
        } else if (name.startsWith("stone_brick") || name.equals("chiseled_stone_bricks")) {
            swapped = stone(place, name);
        }
        if (swapped == null) {
            return state;
        }
        ResourceLocation id =
                swapped.contains(":")
                        ? ResourceLocation.parse(swapped)
                        : ResourceLocation.withDefaultNamespace(swapped);
        Optional<Block> block = BuiltInRegistries.BLOCK.getOptional(id);
        if (block.isEmpty()) {
            return state;
        }
        BlockState result = block.get().defaultBlockState();
        for (Property<?> property : state.getProperties()) {
            result = copy(state, result, property);
        }
        return result;
    }

    private static <T extends Comparable<T>> BlockState copy(
            BlockState from, BlockState to, Property<T> property) {
        return to.hasProperty(property) ? to.setValue(property, from.getValue(property)) : to;
    }

    /** The name of the style's first block for a role, so that a place keeps to one. */
    private static Optional<String> of(Prepared place, String role) {
        List<Prepared.Choice> choices = place.blocks().get(role);
        return choices == null
                ? Optional.empty()
                : Optional.of(
                        BuiltInRegistries.BLOCK
                                .getKey(choices.get(0).state().getBlock())
                                .toString());
    }

    /** {@code minecraft:dark_oak_planks} is of the family {@code dark_oak}. */
    private static String family(String block) {
        String path = block.substring(block.indexOf(':') + 1);
        return path.replaceFirst("^stripped_", "")
                .replaceFirst("_(planks|log|wood|stem|hyphae)$", "");
    }

    /** {@code polished_blackstone_bricks} gives its stairs, slab and wall. */
    private static String stone(Prepared place, String name) {
        String stone = of(place, "stone").orElse(null);
        if (stone == null) {
            return null;
        }
        String one = stone.replaceFirst("(brick|tile)s$", "$1");
        return switch (name) {
            case "stone_bricks" -> stone;
            case "stone_brick_stairs" -> one + "_stairs";
            case "stone_brick_slab" -> one + "_slab";
            case "stone_brick_wall" -> one + "_wall";
            default -> null;
        };
    }

    private static Direction direction(Facing facing) {
        return switch (facing) {
            case NORTH -> Direction.NORTH;
            case EAST -> Direction.EAST;
            case SOUTH -> Direction.SOUTH;
            case WEST -> Direction.WEST;
        };
    }
}
