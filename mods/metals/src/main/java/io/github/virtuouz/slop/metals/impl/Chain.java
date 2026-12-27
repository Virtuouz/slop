package io.github.virtuouz.slop.metals.impl;

import io.github.virtuouz.slop.core.api.gear.Loaded;
import io.github.virtuouz.slop.metals.SlopMetals;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.event.lifecycle.v1.CommonLifecycleEvents;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Which pickaxe opens which material. It is asked after the game's own tags and never changes them,
 * so it can be switched off at any time. The rules are in {@code docs/metals.md}.
 */
public final class Chain {
    // The levels of the game's own tags.
    private static final int STONE = 1;
    private static final int IRON = 3;
    private static final int DIAMOND = 5;

    /** The same for both sides: in single player both have the same data. */
    private static volatile Chain current = new Chain(List.of());

    private record Step(
            ResourceLocation id, Metal metal, TagKey<Block> needs, TagKey<Item> pickaxes) {}

    /**
     * @param level the least a pickaxe must have
     * @param moved whether a pack put just this block there, whatever the game's tags say
     */
    record Need(int level, boolean moved) {}

    /** By level, the lowest first. */
    private final List<Step> steps;

    private final Map<TagKey<Block>, Integer> byTools = new HashMap<>();

    private Chain(List<Step> steps) {
        this.steps = steps;
        for (Step step : steps) {
            step.metal.tools().forEach(tag -> byTools.putIfAbsent(tag, step.metal.level()));
        }
    }

    public static void register() {
        CommonLifecycleEvents.TAGS_LOADED.register((registries, client) -> {
            Chain chain = read(registries);
            if (!client) {
                chain.problems(registries).forEach(SlopMetals.LOGGER::error);
            }
            current = chain;
        });
    }

    static Chain current() {
        return current;
    }

    static Chain read(HolderLookup.Provider registries) {
        List<Step> steps = new ArrayList<>();
        // A server without the mod sends none.
        registries
                .lookup(Metal.REGISTRY)
                .stream()
                .flatMap(HolderLookup::listElements)
                .forEach(holder ->
                        holder.value()
                                .value()
                                .ifPresent(metal -> {
                                    ResourceLocation id = holder.key().location();
                                    steps.add(
                                            new Step(
                                                    id,
                                                    metal,
                                                    TagKey.create(
                                                            Registries.BLOCK,
                                                            id.withPrefix("needs/")),
                                                    TagKey.create(
                                                            Registries.ITEM,
                                                            id.withPrefix("pickaxes/"))));
                                }));
        steps.sort(
                Comparator.comparingInt((Step step) -> step.metal.level()).thenComparing(Step::id));
        return new Chain(List.copyOf(steps));
    }

    /** What a pack's author should hear about. */
    List<String> problems(HolderLookup.Provider registries) {
        List<String> problems = new ArrayList<>();
        Loaded.report(registries, Metal.REGISTRY, problems);
        for (Step step : steps) {
            int needed = step.metal.level() - 1;
            if (step.metal.ores().isPresent() && needed > 0 && pickaxe(needed).isEmpty()) {
                problems.add(
                        "Nothing can mine the ores of "
                                + step.id
                                + ": no metal of level "
                                + needed
                                + " or more names a pickaxe that is there");
            }
        }
        return problems;
    }

    /** What the chain asks of whoever mines the block, or empty if it is none of its business. */
    Optional<Need> need(BlockState state) {
        if (steps.isEmpty()) {
            // Such a server lets a stone pickaxe mine iron, and the player's game has to go along.
            return Optional.empty();
        }
        for (Step step : steps) {
            if (state.is(step.needs)) {
                return Optional.of(new Need(step.metal.level(), true));
            }
        }
        for (Step step : steps) {
            if (step.metal.ores().filter(state::is).isPresent()) {
                return Optional.of(new Need(step.metal.level() - 1, false));
            }
        }
        if (!state.is(ConventionalBlockTags.ORES)) {
            return Optional.empty();
        }
        int level =
                state.is(BlockTags.NEEDS_DIAMOND_TOOL)
                        ? DIAMOND
                        : state.is(BlockTags.NEEDS_IRON_TOOL)
                                ? IRON
                                : state.is(BlockTags.NEEDS_STONE_TOOL) ? STONE : 0;
        return level == 0 ? Optional.empty() : Optional.of(new Need(level, false));
    }

    /** The level that a pack gives this very tool. */
    private Optional<Integer> given(ItemStack stack) {
        // The highest, as whoever lists a tool means to raise it.
        for (Step step : steps.reversed()) {
            if (stack.is(step.pickaxes)) {
                return Optional.of(step.metal.level());
            }
        }
        return Optional.empty();
    }

    /** The level of a tool, 0 for whatever isn't one. */
    int level(ItemStack stack) {
        return given(stack).orElseGet(() -> usual(stack));
    }

    private int usual(ItemStack stack) {
        Tool tool = stack.get(DataComponents.TOOL);
        if (tool != null) {
            for (Tool.Rule rule : tool.rules()) {
                if (rule.correctForDrops().filter(correct -> !correct).isPresent()) {
                    Integer known = rule.blocks().unwrapKey().map(byTools::get).orElse(null);
                    if (known != null) {
                        return known;
                    }
                }
            }
        }
        // A tool of another mod with a tag of its own counts as what it can do in the plain game.
        return mines(stack, Blocks.OBSIDIAN)
                ? DIAMOND
                : mines(stack, Blocks.GOLD_BLOCK)
                        ? IRON
                        : mines(stack, Blocks.LAPIS_BLOCK) ? STONE : 0;
    }

    private static boolean mines(ItemStack stack, Block block) {
        return stack.getItem().isCorrectToolForDrops(stack, block.defaultBlockState());
    }

    /**
     * @param usual what the game says without the chain
     */
    boolean correct(ItemStack stack, BlockState state, boolean usual) {
        Need need = need(state).orElse(null);
        if (need == null) {
            return usual;
        }
        if (level(stack) < need.level) {
            return false;
        }
        // Where a pack moved the block or the tool, the game's tags may still say no. Then it only
        // has to be the right kind of tool.
        return usual
                || (need.moved || given(stack).isPresent())
                        && stack.getItem().getDestroySpeed(stack, state) > 1;
    }

    /** Whether the chain keeps this player from breaking the block with what they hold. */
    public static boolean holds(Player player, BlockState state) {
        return MetalsSettings.gates()
                && !player.isCreative()
                && !player.hasCorrectToolForDrops(state)
                && current.need(state).isPresent();
    }

    /** For the question whether a tool is right for a block, wherever the game or a mod asks it. */
    public static boolean allows(ItemStack stack, BlockState state, boolean usual) {
        return MetalsSettings.gates() ? current.correct(stack, state, usual) : usual;
    }

    /** The first pickaxe that has at least this level. */
    Optional<Item> pickaxe(int level) {
        return steps.stream()
                .filter(step -> step.metal.level() >= level)
                .flatMap(step -> step.metal.pickaxe().stream())
                .flatMap(id -> BuiltInRegistries.ITEM.getOptional(id).stream())
                .findFirst();
    }
}
