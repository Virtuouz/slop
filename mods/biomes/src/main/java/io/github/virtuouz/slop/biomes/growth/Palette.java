package io.github.virtuouz.slop.biomes.growth;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.virtuouz.slop.biomes.data.Thing;
import io.github.virtuouz.slop.biomes.data.Thing.Mix;
import io.github.virtuouz.slop.biomes.growth.shape.Cells;
import io.github.virtuouz.slop.biomes.growth.shape.Noise;
import io.github.virtuouz.slop.biomes.growth.shape.Paint;
import io.github.virtuouz.slop.biomes.growth.shape.Role;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.GrowingPlantHeadBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jetbrains.annotations.Nullable;

/** The blocks of a thing. Which way a log lies or how far leaves are from wood is set here. */
final class Palette {
    /** Blocks and up to which value of the noise each is taken. */
    private record Blocks(List<BlockState> states, double[] until) {
        BlockState at(double value) {
            for (int i = 0; i < until.length; i++) {
                if (value < until[i]) {
                    return states.get(i);
                }
            }
            return states.getLast();
        }
    }

    private static final BlockState AIR =
            net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
    private static final Rotation[] TURNS = Rotation.values();

    record Attachment(BlockState state, double share, int group) {}

    final @Nullable Attachment sides;
    final @Nullable Attachment underside;

    private static @Nullable Attachment attachment(
            Thing.Attachment plant, Consumer<String> missing) {
        var block = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(plant.block()));
        if (block.isEmpty()) {
            missing.accept("missing plant " + plant.block());
            return null;
        }
        return new Attachment(block.get().defaultBlockState(), plant.share(), plant.group());
    }

    private final Map<Role, Blocks> blocks = new EnumMap<>(Role.class);
    private final List<Blocks> piece = new ArrayList<>();
    private final Map<Paint, Blocks> paints = new EnumMap<>(Paint.class);
    // For each block of a trunk the one with bark on all sides, or itself.
    private final Map<BlockState, BlockState> barks = new HashMap<>();

    /**
     * @param missing told about each block that can't be used
     */
    Palette(Thing thing, Consumer<String> missing) {
        sides = thing.sides().map(a -> attachment(a, missing)).orElse(null);
        underside = thing.underside().map(a -> attachment(a, missing)).orElse(null);
        thing.trunk()
                .ifPresent(trunk -> {
                    put(missing, Role.WOOD, "trunk", trunk.block());
                    blocks.put(Role.ROOT, blocks.get(Role.WOOD));
                });
        thing.crown()
                .ifPresent(crown -> {
                    put(missing, Role.LEAF, "crown", crown.block());
                    if (crown.shape() == Thing.CrownShape.WINGS) {
                        wings(missing, crown);
                    }
                });
        thing.ring()
                .ifPresent(ring -> {
                    paint(missing, Paint.RING, "ring", ring.block());
                    paint(missing, Paint.RING_EDGE, "ring", ring.edge().orElse(ring.block()));
                    ring.plant().ifPresent(plant -> put(missing, Role.PLANT, "ring", plant));
                });
        thing.roots()
                .flatMap(Thing.Roots::block)
                .ifPresent(block -> put(missing, Role.ROOT, "roots", block));
        thing.hanging()
                .ifPresent(hanging -> {
                    put(missing, Role.STRAND, "hanging", hanging.block());
                    blocks.put(Role.TIP, blocks.get(Role.STRAND));
                    hanging.tip().ifPresent(tip -> put(missing, Role.TIP, "hanging", tip));
                    hanging.cocoon()
                            .ifPresent(cocoon -> {
                                String where = "hanging.cocoon";
                                paint(missing, Paint.SILK, where, cocoon.block());
                                paint(missing, Paint.SILK_BAND, where, cocoon.band());
                                paint(missing, Paint.INSIDE, where, cocoon.inside());
                            });
                });
        thing.cover()
                .ifPresent(cover -> {
                    put(missing, Role.COVER, "cover", cover.block());
                    blocks.put(Role.TOP, blocks.get(Role.COVER));
                });
        thing.rock()
                .ifPresent(rock -> {
                    put(missing, Role.ROCK, "rock", rock.block());
                    rock.slab()
                            .ifPresent(slab -> {
                                put(missing, Role.SLAB, "rock.slab", slab);
                                if (blocks.get(Role.SLAB).states.isEmpty()) {
                                    blocks.put(Role.SLAB, blocks.get(Role.ROCK));
                                }
                            });
                    boolean hangs =
                            rock.shape() == Thing.RockShape.ARCH
                                    || rock.shape() == Thing.RockShape.FAN;
                    if (hangs && blocks.get(Role.ROCK).states.stream().anyMatch(Palette::falls)) {
                        missing.accept("rock: sand and gravel fall out of an arch or a fan");
                    }
                });
        thing.pool()
                .ifPresent(pool -> {
                    put(missing, Role.FLUID, "pool", Mix.of(pool.block()));
                    put(missing, Role.BED, "pool", pool.bed());
                    pool.bank().ifPresent(bank -> put(missing, Role.BANK, "pool", bank));
                });
        thing.patch()
                .ifPresent(patch -> {
                    put(missing, Role.PLANT, "patch", patch.block());
                    patch.center().ifPresent(center -> put(missing, Role.CENTER, "center", center));
                });
        thing.piece()
                .ifPresent(made ->
                        made.key().keySet().stream()
                                .sorted()
                                .forEach(sign ->
                                        piece.add(blocks(missing, "piece", made.key().get(sign)))));
    }

    private void wings(Consumer<String> missing, Thing.Crown crown) {
        String where = "crown.wings";
        Thing.Wings wings = crown.wings();
        paints.put(Paint.MEMBRANE, blocks.get(Role.LEAF));
        paint(missing, Paint.VEIN, where, wings.vein());
        paint(missing, Paint.BORDER, where, wings.border());
        paint(missing, Paint.RIM, where, wings.rim());
        paint(missing, Paint.PUPIL, where, wings.pupil());
        paint(missing, Paint.IRIS, where, wings.iris());
        paint(missing, Paint.GLOW, where, wings.glow());
        paint(missing, Paint.BLIND, where, wings.dull());
        paint(missing, Paint.BAND, where, wings.band());
        paint(missing, Paint.TIP, where, wings.tip());
    }

    private void paint(Consumer<String> missing, Paint paint, String where, Mix mix) {
        paints.put(paint, blocks(missing, where, mix));
    }

    /** What rings are made of. */
    Set<Block> rings() {
        Set<Block> all = new HashSet<>();
        for (Paint paint : new Paint[] {Paint.RING, Paint.RING_EDGE}) {
            if (paints.containsKey(paint)) {
                paints.get(paint).states.forEach(state -> all.add(state.getBlock()));
            }
        }
        return all;
    }

    private static boolean falls(BlockState state) {
        return state.getBlock() instanceof FallingBlock;
    }

    /** What stands: trunks, rocks and pieces. */
    Set<Block> bodies() {
        Set<Block> all = of(Role.WOOD, Role.ROOT, Role.ROCK, Role.SLAB, Role.TOP);
        piece.forEach(some -> some.states.forEach(state -> all.add(state.getBlock())));
        return all;
    }

    /** What lies around pools. */
    Set<Block> beds() {
        return of(Role.BED, Role.BANK);
    }

    /** What anything firm takes the place of. */
    Set<Block> plants() {
        Set<Block> plants = of(Role.PLANT, Role.CENTER, Role.COVER, Role.STRAND, Role.TIP);
        if (sides != null) plants.add(sides.state().getBlock());
        if (underside != null) plants.add(underside.state().getBlock());
        return plants;
    }

    /** What grows on the land itself. */
    Set<Block> patches() {
        return of(Role.PLANT, Role.CENTER);
    }

    private Set<Block> of(Role... roles) {
        Set<Block> all = new HashSet<>();
        for (Role role : roles) {
            Blocks some = blocks.get(role);
            if (some != null) {
                for (BlockState state : some.states) {
                    all.add(state.getBlock());
                    all.add(barks.get(state).getBlock());
                    if (state.getBlock() instanceof GrowingPlantHeadBlock head) {
                        all.add(head.getBodyBlock());
                    }
                }
            }
        }
        return all;
    }

    /** The game calls these wood, and hyphae in the Nether. Other mods do the same. */
    private static BlockState bark(BlockState state) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        String name = id.getPath().replaceFirst("_log$", "_wood").replaceFirst("_stem$", "_hyphae");
        return BuiltInRegistries.BLOCK
                .getOptional(id.withPath(name))
                .map(block -> block.withPropertiesOf(state))
                .orElse(state);
    }

    /** Whether nothing of its body is left, so that there is no point in placing it. */
    boolean empty() {
        for (Role role :
                new Role[] {Role.WOOD, Role.LEAF, Role.ROCK, Role.FLUID, Role.BED, Role.PLANT}) {
            Blocks some = blocks.get(role);
            if (some != null && some.states.isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private void put(Consumer<String> missing, Role role, String where, Mix mix) {
        Blocks some = blocks(missing, where, mix);
        blocks.put(role, some);
        some.states.forEach(state -> barks.put(state, bark(state)));
    }

    private static Blocks blocks(Consumer<String> missing, String where, Mix mix) {
        List<BlockState> states = new ArrayList<>();
        List<Double> shares = new ArrayList<>();
        mix.blocks()
                .forEach((name, share) -> {
                    if (share <= 0) {
                        return;
                    }
                    try {
                        states.add(
                                BlockStateParser.parseForBlock(
                                                BuiltInRegistries.BLOCK.asLookup(), name, false)
                                        .blockState());
                        shares.add(share);
                    } catch (CommandSyntaxException e) {
                        missing.accept(where + ": " + e.getMessage());
                    }
                });
        double sum = shares.stream().mapToDouble(share -> share).sum();
        double[] until = new double[states.size()];
        double so = 0;
        for (int i = 0; i < until.length; i++) {
            so += shares.get(i) / sum;
            until[i] = so;
        }
        return new Blocks(states, until);
    }

    /**
     * The block for one cell of a thing. Null if there is none, as its name was wrong.
     *
     * @param noise lets blocks of one kind lie together in patches
     */
    @Nullable
    BlockState state(int cell, int x, int y, int z, Noise noise) {
        Role role = Cells.role(cell);
        if (role == Role.AIR || role == Role.TURF) {
            return AIR;
        }
        boolean painted =
                role == Role.PAINT
                        || role == Role.SOIL
                        || role == Role.WOOD && Cells.number(cell) > 0;
        Blocks some =
                painted
                        ? paints.get(Paint.of(Cells.number(cell)))
                        : role == Role.PIECE ? piece.get(Cells.number(cell)) : blocks.get(role);
        if (some == null || some.states.isEmpty()) {
            return null;
        }
        BlockState state =
                some.states.size() == 1
                        ? some.states.getFirst()
                        : some.at(noise.at(x * 0.4, y * 0.4, z * 0.4));
        if (painted) {
            // Wings are far from any wood, so their leaves stay for good.
            return leaf(state, 0);
        }
        return switch (role) {
            case WOOD, ROOT, ROCK ->
                    lying(Cells.bark(cell) ? barks.get(state) : state, Cells.axis(cell));
            case LEAF -> leaf(state, Cells.number(cell));
            case STRAND, TIP -> strand(state, cell);
            case PIECE -> state.rotate(TURNS[Cells.extra(cell)]);
            default -> state;
        };
    }

    private static BlockState lying(BlockState state, int axis) {
        return state.hasProperty(RotatedPillarBlock.AXIS)
                ? state.setValue(RotatedPillarBlock.AXIS, Direction.Axis.VALUES[axis])
                : state;
    }

    /**
     * Leaves near wood fall once the wood is gone, as everywhere. Others would fall by themselves
     * and are made to stay.
     */
    private BlockState leaf(BlockState state, int distance) {
        if (!state.hasProperty(LeavesBlock.DISTANCE)) {
            return state;
        }
        boolean lives = distance >= 1 && distance <= Cells.LEAF_FAR && woodIsWood();
        return lives
                ? state.setValue(LeavesBlock.PERSISTENT, false)
                        .setValue(LeavesBlock.DISTANCE, distance)
                : state.setValue(LeavesBlock.PERSISTENT, true);
    }

    /** Leaves only live from what the game calls logs. A trunk can be made of anything. */
    private boolean woodIsWood() {
        for (Role role : new Role[] {Role.WOOD, Role.ROOT}) {
            Blocks some = blocks.get(role);
            if (some == null || !some.states.stream().allMatch(s -> s.is(BlockTags.LOGS))) {
                return false;
            }
        }
        return true;
    }

    private @Nullable BlockState strand(BlockState state, int cell) {
        int side = Cells.extra(cell);
        if (state.getBlock() instanceof VineBlock) {
            return state.setValue(
                    VineBlock.getPropertyForFace(Direction.from2DDataValue(side)), true);
        }
        if (state.getBlock() instanceof GrowingPlantHeadBlock head) {
            // It is as long as it is meant to be.
            return Cells.role(cell) == Role.TIP
                    ? state.setValue(GrowingPlantHeadBlock.AGE, GrowingPlantHeadBlock.MAX_AGE)
                    : head.getBodyBlock().defaultBlockState();
        }
        if (state.getBlock() instanceof LeavesBlock) {
            // No longer than they can live, or they would stay in the air once the tree is felled.
            return Cells.number(cell) > Cells.LEAF_FAR ? null : leaf(state, Cells.number(cell));
        }
        return state.hasProperty(BlockStateProperties.HANGING)
                ? state.setValue(BlockStateProperties.HANGING, true)
                : state;
    }
}
