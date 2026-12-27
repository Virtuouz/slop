package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.beam.BeamClock;
import io.github.virtuouz.slop.bosses.beam.BeamDefinition;
import io.github.virtuouz.slop.bosses.beam.BeamFootprint;
import io.github.virtuouz.slop.bosses.beam.BeamHandle;
import io.github.virtuouz.slop.bosses.beam.BeamHits;
import io.github.virtuouz.slop.bosses.beam.BeamMessages;
import io.github.virtuouz.slop.bosses.beam.BeamPath;
import io.github.virtuouz.slop.bosses.beam.BeamShape;
import io.github.virtuouz.slop.bosses.beam.BeamSource;
import io.github.virtuouz.slop.bosses.beam.GreatBeams;
import io.github.virtuouz.slop.core.api.scene.Scenes;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Great beams: who is hit and who is not, and that the ground shows the same. */
public final class BeamGameTest implements FabricGameTest {
    private static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath("slop_bosses_test", "made");
    private static final Optional<TagKey<Block>> COVER =
            Optional.of(
                    TagKey.create(
                            Registries.BLOCK,
                            ResourceLocation.fromNamespaceAndPath("slop_bosses", "beam_cover")));

    // A new player can't be hurt for 3 seconds, so the column comes after that.
    private static final double CHARGE = 3.5;
    private static final int COLUMN = 80;

    /** Where a following beam was said to be, and when. */
    private record Told(int at, int from, List<Vec3> aims) {}

    private static final Map<ServerPlayer, List<Told>> TOLD = new ConcurrentHashMap<>();

    static {
        BeamMessages.listen((player, message) -> {
            List<Told> told = TOLD.get(player);
            if (told == null) {
                return;
            }
            if (message instanceof BeamMessages.Start start) {
                told.add(new Told(start.age(), 0, start.aims()));
            } else if (message instanceof BeamMessages.Move move) {
                told.add(new Told(-1, move.from(), move.aims()));
            }
        });
    }

    private static BeamDefinition beam(
            double radius,
            double column,
            boolean kill,
            float damage,
            BeamDefinition.Blocks blocks,
            Optional<TagKey<Block>> cover) {
        return new BeamDefinition(
                radius,
                40,
                new BeamDefinition.Timing(CHARGE, 0.25, 0.25, column, 0.5, 0.25, 1),
                new BeamDefinition.Effect(
                        kill, damage, 0, 3, blocks, cover, BeamDefinition.GREAT_BEAM),
                new BeamDefinition.Sounds(ID, ID, ID));
    }

    private static BeamDefinition deadly(double radius, double column) {
        return beam(radius, column, true, 0, BeamDefinition.Blocks.NONE, Optional.empty());
    }

    /** Straight down onto this spot. */
    private static BeamHandle down(Scene scene, BeamDefinition definition, double x, double z) {
        return GreatBeams.fire(
                        scene.level,
                        ID,
                        definition,
                        BeamSource.at(scene.spot(x, z).add(0, 24, 0)),
                        BeamPath.at(scene.spot(x, z)),
                        null)
                .orElseThrow();
    }

    private static void alive(Scene scene, ServerPlayer player, boolean alive, String who) {
        scene.check(player.isDeadOrDying() != alive, who + (alive ? " lives" : " dies"));
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void killsWhoeverTouchesItAndNobodyElse(GameTestHelper helper) {
        Scene scene = new Scene(helper, 200);
        ServerPlayer middle = scene.player(0, 0);
        // A body is 0.6 wide: this one's side is 0.05 inside the radius of 3, that one's outside.
        ServerPlayer edge = scene.player(3.25, 0);
        ServerPlayer outside = scene.player(0, -3.35);
        ServerPlayer far = scene.player(10, 10);
        down(scene, deadly(3, 0.5), 0, 0);
        scene.after(
                COLUMN - 2,
                () -> {
                    alive(scene, middle, true, "Before the column, whoever is in the middle");
                    alive(scene, edge, true, "Before the column, whoever is at the edge");
                });
        scene.after(
                COLUMN + 8,
                () -> {
                    alive(scene, middle, false, "In the middle");
                    alive(scene, edge, false, "Just inside");
                    alive(scene, outside, true, "Just outside");
                    alive(scene, far, true, "Far away");
                    scene.check(
                            middle.getLastDamageSource() != null
                                    && middle.getLastDamageSource().is(BeamDefinition.GREAT_BEAM),
                            "Killed by the beam's own damage: " + middle.getLastDamageSource());
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void whoMovesOutInTimeLives(GameTestHelper helper) {
        Scene scene = new Scene(helper, 201);
        ServerPlayer leaves = scene.player(1, 0);
        ServerPlayer stays = scene.player(-1, 0);
        ServerPlayer late = scene.player(9, 0);
        down(scene, deadly(3, 0.5), 0, 0);
        // Out during the thin line.
        scene.after(COLUMN - 3, () -> scene.move(leaves, scene.spot(6, 0)));
        // In after the column has gone, while it fades.
        scene.after(COLUMN + 13, () -> scene.move(late, scene.spot(0, 0)));
        scene.after(
                COLUMN + 18,
                () -> {
                    alive(scene, leaves, true, "Who left");
                    alive(scene, stays, false, "Who stayed");
                    alive(scene, late, true, "Who came after");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void aSweepFasterThanItIsWideSkipsNobody(GameTestHelper helper) {
        Scene scene = new Scene(helper, 202);
        List<ServerPlayer> onPath = new ArrayList<>();
        for (int x = -18; x <= 18; x += 4) {
            onPath.add(scene.player(x, 0));
        }
        ServerPlayer beside = scene.player(0, 3);
        // 40 blocks in 4 ticks, 2 wide: ten a tick at the ground and more beyond.
        GreatBeams.fire(
                        scene.level,
                        ID,
                        deadly(1, 0.2),
                        BeamSource.at(scene.spot(0, 0).add(0, 30, 0)),
                        BeamPath.sweep(List.of(scene.spot(-20, 0), scene.spot(20, 0))),
                        null)
                .orElseThrow();
        scene.after(
                COLUMN + 8,
                () -> {
                    for (ServerPlayer player : onPath) {
                        alive(scene, player, false, "On the path at " + player.getX());
                    }
                    alive(scene, beside, true, "Beside the path");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void taggedBlocksShelterAndOthersDoNot(GameTestHelper helper) {
        Scene scene = new Scene(helper, 203);
        // The light comes from the west and above; a wall stands west of each player.
        for (int y = 1; y <= 4; y++) {
            for (int z = -1; z <= 1; z++) {
                scene.level.setBlockAndUpdate(
                        scene.floor.offset(-2, y, z - 6), Blocks.OBSIDIAN.defaultBlockState());
                scene.level.setBlockAndUpdate(
                        scene.floor.offset(-2, y, z + 6), Blocks.STONE.defaultBlockState());
            }
        }
        ServerPlayer behindObsidian = scene.player(0.5, -5.5);
        ServerPlayer behindStone = scene.player(0.5, 6.5);
        for (double z : new double[] {-5.5, 6.5}) {
            GreatBeams.fire(
                            scene.level,
                            ID,
                            beam(3, 0.5, true, 0, BeamDefinition.Blocks.NONE, COVER),
                            BeamSource.at(scene.spot(-20, z).add(0, 10, 0)),
                            BeamPath.at(scene.spot(0.5, z)),
                            null)
                    .orElseThrow();
        }
        scene.after(
                COLUMN + 8,
                () -> {
                    alive(scene, behindObsidian, true, "Behind obsidian");
                    alive(scene, behindStone, false, "Behind stone");
                    for (int y = 1; y <= 4; y++) {
                        for (int z = -1; z <= 1; z++) {
                            scene.level.removeBlock(scene.floor.offset(-2, y, z - 6), false);
                            scene.level.removeBlock(scene.floor.offset(-2, y, z + 6), false);
                        }
                    }
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void theGroundIsMarkedWhereOneIsHit(GameTestHelper helper) {
        Scene scene = new Scene(helper, 204);
        // Uneven ground, a slab and a wall that gives shelter.
        List<net.minecraft.core.BlockPos> built = new ArrayList<>();
        for (int x = -6; x <= 6; x++) {
            for (int z = -6; z <= 6; z++) {
                if (x > 1) {
                    built.add(scene.floor.offset(x, 1, z));
                }
                if (x > 4) {
                    built.add(scene.floor.offset(x, 2, z));
                }
            }
        }
        built.forEach(pos -> scene.level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState()));
        for (int y = 1; y <= 3; y++) {
            var pos = scene.floor.offset(-2, y, 1);
            scene.level.setBlockAndUpdate(pos, Blocks.OBSIDIAN.defaultBlockState());
            built.add(pos);
        }
        BeamDefinition definition = beam(3, 0.5, true, 0, BeamDefinition.Blocks.NONE, COVER);
        BeamShape shape = new BeamShape(definition, scene.spot(-12, 0).add(0, 9, 0));
        shape.aim(
                0,
                BeamPath.spread(
                        List.of(scene.spot(1, -4), scene.spot(3, 4)),
                        BeamClock.of(definition).columnTicks()));
        List<BeamShape.Capsule> capsules = shape.from(0);
        var cells = new BeamFootprint(scene.level, COVER, capsules, shape.start()).finish().cells();
        Random random = new Random(1);
        int hit = 0;
        int spared = 0;
        int wrong = 0;
        for (int i = 0; i < 4000; i++) {
            double x = scene.floor.getX() + random.nextDouble() * 16 - 8;
            double z = scene.floor.getZ() + random.nextDouble() * 16 - 8;
            int column = (int) Math.floor(x) - scene.floor.getX();
            double y = scene.floor.getY() + 1 + (column > 4 ? 2 : column > 1 ? 1 : 0);
            if (!scene.level
                    .getBlockState(net.minecraft.core.BlockPos.containing(x, y, z))
                    .isAir()) {
                continue;
            }
            // A body as thin as a line, so that it is at one spot of the ground.
            AABB body = new AABB(x - 1e-4, y, z - 1e-4, x + 1e-4, y + 1.8, z + 1e-4);
            boolean isHit =
                    capsules.stream()
                            .anyMatch(c -> BeamHits.hits(scene.level, definition, c, body));
            boolean marked =
                    cells.stream()
                            .anyMatch(c ->
                                    Math.abs(c.y() - y) < 0.01
                                            && c.x() == (int) Math.floor(x)
                                            && c.z() == (int) Math.floor(z)
                                            && c.marks(x, z));
            if (isHit) {
                hit++;
            } else {
                spared++;
            }
            if (isHit != marked) {
                wrong++;
            }
        }
        built.forEach(pos -> scene.level.removeBlock(pos, false));
        scene.check(hit > 300 && spared > 300, "Both kinds tried: " + hit + ", " + spared);
        // Only at the very border, finer than a quarter of a block, may they differ.
        scene.check(wrong < (hit + spared) / 50, wrong + " of " + (hit + spared) + " differ");
        scene.end();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void damageIsDealtOnceWhenItDoesNotKill(GameTestHelper helper) {
        Scene scene = new Scene(helper, 205);
        ServerPlayer player = scene.player(0, 0);
        BeamHandle handle =
                down(
                        scene,
                        beam(3, 1, false, 6, BeamDefinition.Blocks.NONE, Optional.empty()),
                        0,
                        0);
        // Fire would take more.
        scene.after(
                COLUMN + 4,
                () -> {
                    scene.near(player.getHealth(), 14, 0.01, "Health");
                    handle.cancel();
                });
        scene.after(
                COLUMN + 16,
                () -> {
                    scene.near(player.getHealth(), 14, 0.01, "Health after");
                    scene.check(handle.over(), "Cancelled");
                    scene.check(!GreatBeams.running(scene.level).contains(handle), "Gone");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void itsFireFollowsAndSetsBlocksOnlyWhenToldTo(GameTestHelper helper) {
        Scene scene = new Scene(helper, 206);
        ServerPlayer walks = scene.player(12, 12);
        down(scene, beam(2, 0.25, false, 1, BeamDefinition.Blocks.NONE, Optional.empty()), -8, 0);
        BeamHandle fiery =
                down(
                        scene,
                        beam(2, 0.25, false, 1, BeamDefinition.Blocks.FIRE, Optional.empty()),
                        8,
                        0);
        scene.after(COLUMN + 14, () -> scene.move(walks, scene.spot(-8, 0)));
        scene.after(
                COLUMN + 24,
                () -> {
                    scene.check(walks.getRemainingFireTicks() > 0, "Burns in the fire");
                    scene.check(
                            scene.level.getBlockState(scene.floor.offset(-8, 1, 0)).isAir(),
                            "No block is set on fire by default");
                    scene.check(
                            scene.level.getBlockState(scene.floor.offset(8, 1, 0)).is(Blocks.FIRE),
                            "Set on fire when asked for");
                    fiery.cancel();
                    for (var pos :
                            net.minecraft.core.BlockPos.betweenClosed(
                                    scene.floor.offset(4, 1, -4), scene.floor.offset(12, 1, 4))) {
                        scene.level.removeBlock(pos, false);
                    }
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 300)
    public void afterSomeoneItGoesSlowlyAndSaysItsWayAhead(GameTestHelper helper) {
        Scene scene = new Scene(helper, 207);
        ServerPlayer player = scene.player(-10, 0);
        player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        List<Told> told = new ArrayList<>();
        TOLD.put(player, told);
        BeamDefinition definition = deadly(2, 3);
        BeamHandle handle =
                GreatBeams.fire(
                                scene.level,
                                ID,
                                definition,
                                BeamSource.at(scene.spot(0, 0).add(0, 24, 0)),
                                BeamPath.follow(player, 2),
                                null)
                        .orElseThrow();
        // It starts where the player stood; then the player goes east.
        scene.after(2, () -> scene.move(player, scene.spot(10, 0)));
        int column = BeamClock.of(definition).column();
        List<Vec3> way = new ArrayList<>();
        int[] read = {0};
        helper.onEachTick(() -> {
            for (; read[0] < told.size(); read[0]++) {
                Told next = told.get(read[0]);
                way.subList(next.from(), way.size()).clear();
                way.addAll(next.aims());
                // A tick of the column is said at least a second before it happens.
                if (next.from() > 0 && !next.aims().isEmpty()) {
                    scene.check(
                            column + next.from() - handle.age() >= 20,
                            "Told late: tick " + next.from() + " at age " + handle.age());
                }
            }
        });
        scene.after(
                column + 62,
                () -> {
                    scene.check(
                            told.getFirst().aims().size() >= BeamShape.OPENING,
                            "Its whole width is marked from the start");
                    scene.check(way.size() == 60, "The whole way: " + way.size());
                    for (int i = 1; i < way.size(); i++) {
                        scene.check(
                                way.get(i).distanceTo(way.get(i - 1)) <= 0.101,
                                "No faster than 2 blocks a second");
                    }
                    scene.check(
                            way.getLast().x > way.getFirst().x + 5, "Toward the player: " + way);
                    TOLD.remove(player);
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void aSceneFiresOneAndStoppingItTakesItAway(GameTestHelper helper) {
        Scene scene = new Scene(helper, 208);
        var run =
                Scenes.play(
                                scene.level,
                                ResourceLocation.fromNamespaceAndPath("slop_bosses_test", "beam"),
                                scene.spot(0, 0))
                        .orElseThrow();
        Vec3 from = scene.spot(0, 0).add(0, 20, -10);
        BeamHandle[] fired = new BeamHandle[1];
        scene.after(
                10,
                () -> {
                    var beams =
                            GreatBeams.running(scene.level).stream()
                                    .filter(b -> b.id().getPath().equals("short"))
                                    .toList();
                    scene.check(beams.size() == 1, "Fired: " + beams.size() + " from " + from);
                    fired[0] = beams.getFirst();
                    Scenes.stop(scene.level, run);
                });
        scene.after(
                12,
                () -> {
                    scene.check(fired[0].over(), "Stopped with its scene");
                    scene.end();
                });
    }

    /** Only a beam whose file asks for it is violet and gold, also after its way to the client. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses")
    public void colorsAreThoseOfTheFile(GameTestHelper helper) {
        var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        Map.of(
                        "celophane", BeamDefinition.Colors.GOLD,
                        "celophane_sky", BeamDefinition.Colors.GOLD,
                        "doom", BeamDefinition.Colors.BLUE,
                        "great", BeamDefinition.Colors.BLUE)
                .forEach((name, colors) -> {
                    var id = ResourceLocation.fromNamespaceAndPath("slop_bosses", name);
                    var beam = GreatBeams.definition(id).orElseThrow();
                    var sent = BeamDefinition.CODEC.encodeStart(ops, beam).getOrThrow();
                    var read = BeamDefinition.CODEC.parse(ops, sent).getOrThrow();
                    helper.assertTrue(
                            read.colors() == colors, name + " is drawn in " + read.colors());
                });
        helper.succeed();
    }
}
