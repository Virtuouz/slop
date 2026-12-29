package io.github.virtuouz.slop.metals.impl.anvil;

import io.github.virtuouz.slop.core.api.gear.Loaded;
import io.github.virtuouz.slop.metals.SlopMetals;
import io.github.virtuouz.slop.metals.impl.Metal;
import io.github.virtuouz.slop.metals.impl.MetalsConfig;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Which anvil shapes which metal, and whether it is hot enough around it. */
public final class Anvils {
    /**
     * An anvil's tag, for those of other mods, and the best metal it shapes. All others that the
     * game takes for an anvil count as its own.
     */
    private record Step(Optional<TagKey<Block>> tag, Block named, int level) {}

    /** The best first. The last level has nothing above it. */
    private static final List<Step> STEPS =
            List.of(
                    new Step(tag("netherite"), MetalAnvil.NETHERITE, 255),
                    new Step(tag("steel"), MetalAnvil.STEEL, 6),
                    new Step(Optional.empty(), Blocks.ANVIL, 4));

    /** Blocks that heat metal; one that can be lit only while it is. */
    private static final TagKey<Block> HEAT =
            TagKey.create(Registries.BLOCK, SlopMetals.id("anvil_heat"));

    private static final int HEAT_BESIDE = 3;
    private static final int HEAT_BELOW = 2;

    static final SimpleParticleType SPARK = FabricParticleTypes.simple();

    private Anvils() {}

    private static Optional<TagKey<Block>> tag(String name) {
        return Optional.of(TagKey.create(Registries.BLOCK, SlopMetals.id("anvils/" + name)));
    }

    public static void register() {
        AnvilGates.register();
        Registry.register(BuiltInRegistries.RECIPE_TYPE, SlopMetals.id("shaping"), Shaping.TYPE);
        Registry.register(
                BuiltInRegistries.RECIPE_SERIALIZER, SlopMetals.id("shaping"), Shaping.SERIALIZER);
        Registry.register(
                BuiltInRegistries.ENTITY_TYPE, SlopMetals.id("workpiece"), Workpiece.TYPE);
        Registry.register(BuiltInRegistries.PARTICLE_TYPE, SlopMetals.id("spark"), SPARK);
        Smithing.register();
    }

    public static EntityType<Workpiece> workpiece() {
        return Workpiece.TYPE;
    }

    public static SimpleParticleType spark() {
        return SPARK;
    }

    /** The best level of metal that this block shapes, 0 if it is no anvil. */
    static int level(BlockState state) {
        for (Step step : STEPS) {
            if (step.tag.filter(state::is).isPresent()) {
                return step.level;
            }
        }
        return state.is(BlockTags.ANVIL) ? STEPS.getLast().level : 0;
    }

    /** The plainest anvil that shapes metals of this level. */
    static Block needed(int level) {
        for (Step step : STEPS.reversed()) {
            if (step.level >= level) {
                return step.named;
            }
        }
        return STEPS.getFirst().named;
    }

    public static Block minimum(
            ResourceLocation metal, MetalsConfig config, HolderLookup.Provider registries) {
        return needed(requiredLevel(metal, config, registries));
    }

    private static int requiredLevel(
            ResourceLocation metal, MetalsConfig config, HolderLookup.Provider registries) {
        return config.anvilGates()
                ? Loaded.get(registries, Metal.REGISTRY, metal).map(Metal::level).orElse(0)
                : 0;
    }

    /**
     * Why the metal can't be shaped here, or empty if it can.
     *
     * @param anvil what the anvil shapes
     */
    static Optional<Component> tooHard(
            ResourceLocation metal,
            int anvil,
            MetalsConfig config,
            HolderLookup.Provider registries) {
        int level = requiredLevel(metal, config, registries);
        return level <= anvil
                ? Optional.empty()
                : Optional.of(
                        Component.translatable(
                                "message.slop_metals.needs_anvil", needed(level).getName()));
    }

    /** Whether something near the anvil is hot enough to work metal by. */
    static boolean hot(Level level, BlockPos anvil) {
        for (BlockPos pos : BlockPos.withinManhattan(anvil, HEAT_BESIDE, HEAT_BELOW, HEAT_BESIDE)) {
            // Beyond the edge of what is loaded nothing is asked for.
            if (level.isLoaded(pos) && heats(level.getBlockState(pos))) {
                return true;
            }
        }
        return false;
    }

    private static boolean heats(BlockState state) {
        if (state.getFluidState().is(FluidTags.LAVA)) {
            return true;
        }
        return state.is(HEAT)
                && (!state.hasProperty(BlockStateProperties.LIT)
                        || state.getValue(BlockStateProperties.LIT));
    }
}
