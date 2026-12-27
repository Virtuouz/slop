package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.calling.Callings;
import io.github.virtuouz.slop.bosses.celophane.CelophaneArrival;
import io.github.virtuouz.slop.bosses.celophane.CelophaneArrival.State;
import io.github.virtuouz.slop.bosses.celophane.SkyShard;
import io.github.virtuouz.slop.bosses.config.GroupRules;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.bosses.lives.BetweenLives;
import io.github.virtuouz.slop.bosses.reset.ArenaReset;
import io.github.virtuouz.slop.bosses.reset.Sweep;
import io.github.virtuouz.slop.bosses.test.CelophaneGameTest.Island;
import io.github.virtuouz.slop.core.api.scene.Scenes;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.IntConsumer;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.dimension.end.EndDragonFight;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Calling her back with a shard of the sky, on the real End island. Each test has a batch of its
 * own, as in {@link CelophaneGameTest}. Everything waits for ticks of the game or for what is to
 * happen, never for the clock.
 */
public final class SkyShardGameTest implements FabricGameTest {
    private static final ResourceLocation LIVES =
            ResourceLocation.fromNamespaceAndPath("slop_bosses_test", "celophane_visit");

    // Where the exit portal is, but high enough that no real one is touched.
    private static final BlockPos PORTAL = new BlockPos(1, 120, 1);
    private static final int CONFIRM_TICKS = 200;

    /** The island with a piece of an exit portal, and a dragon fight that keeps to itself. */
    @SuppressWarnings("deprecation") // the dragon fight is only ever set by tests
    private static final class Place {
        final GameTestHelper helper;
        final Island island;
        private final EndDragonFight before;
        private final Map<Integer, Runnable> steps = new TreeMap<>();

        Place(GameTestHelper helper, int number, boolean dragonSlain) {
            this.helper = helper;
            island = new Island(helper, number);
            before = island.end.getDragonFight();
            island.end.setDragonFight(
                    new EndDragonFight(
                            island.end,
                            0,
                            new EndDragonFight.Data(
                                    false,
                                    true,
                                    dragonSlain,
                                    false,
                                    Optional.empty(),
                                    Optional.of(new BlockPos(0, 60, 0)),
                                    Optional.empty())));
            Arena.set(island.end, PORTAL, Blocks.BEDROCK.defaultBlockState());
        }

        ServerPlayer player(double x, double z, GameType mode) {
            ServerPlayer player = island.player(x, z, mode);
            give(player);
            return player;
        }

        void give(ServerPlayer player) {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(SkyShard.item()));
        }

        boolean holds(ServerPlayer player) {
            return player.getMainHandItem().is(SkyShard.item());
        }

        void use(ServerPlayer player) {
            use(player, PORTAL);
        }

        void use(ServerPlayer player, BlockPos on) {
            player.gameMode.useItemOn(
                    player,
                    player.level(),
                    player.getMainHandItem(),
                    InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(on), Direction.UP, on, false));
        }

        /** Whether they were told this line of the language file, whatever is filled in. */
        boolean heard(ServerPlayer player, String key) {
            String text =
                    Language.getInstance()
                            .getOrDefault(SkyShard.item().getDescriptionId() + "." + key);
            List<String> pieces = List.of(text.split("%s"));
            return island.scene.heard(player).stream()
                    .anyMatch(line -> pieces.stream().allMatch(line::contains));
        }

        void check(boolean that, String message) {
            island.scene.check(that, message);
        }

        void state(State expected, String when) {
            State now = CelophaneArrival.state(island.end);
            check(now == expected, when + ": " + now);
        }

        /** Leaves out the first part of her scene: she comes down right away, and no beam falls. */
        void hurry() {
            Scenes.jump(island.run().orElseThrow(), 619);
        }

        /** She herself, once she stands in her place and what lies there after her visit does. */
        Optional<Boss> arrived() {
            return island.celophanes().stream()
                    .filter(her ->
                            CelophaneArrival.state(island.end) == State.DONE
                                    && !her.isArriving()
                                    && island.shards().size() == 1)
                    .findFirst();
        }

        void finish() {
            Arena.set(island.end, PORTAL, Blocks.AIR.defaultBlockState());
            island.end.setDragonFight(before);
            CelophaneGameTest.settings("{}");
            island.finish();
        }
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "shard_twice", timeoutTicks = 400)
    public void theSecondUseCallsHerAndAHeldButtonDoesNot(GameTestHelper helper) {
        Place place = new Place(helper, 170, false);
        CelophaneArrival.cameBefore(place.island.end);
        ServerPlayer caller = place.player(8.5, 40.5, GameType.SURVIVAL);
        ServerPlayer near = place.player(-40.5, 20.5, GameType.SURVIVAL);
        ServerPlayer elsewhere = place.player(8.5, 40.5, GameType.SURVIVAL);
        place.island.leave(elsewhere);
        helper.runAtTickTime(
                5,
                () -> {
                    place.use(caller);
                    place.state(State.NONE, "Warned first");
                    for (ServerPlayer player : List.of(caller, near)) {
                        place.check(place.heard(player, "warning.lost"), "What will be lost");
                        place.check(place.heard(player, "warning.light"), "And what kills");
                    }
                    place.check(
                            !place.heard(elsewhere, "warning.lost"), "Only those on the island");
                });
        // The button is held for far longer than it takes to read a word of it.
        for (int tick = 9; tick <= 61; tick += 4) {
            helper.runAtTickTime(
                    tick,
                    () -> {
                        place.use(caller);
                        place.state(State.NONE, "Held");
                    });
        }
        helper.runAtTickTime(
                61 + Callings.NEW_PRESS_TICKS,
                () -> {
                    place.check(place.holds(caller), "Not used up yet");
                    place.use(caller);
                    place.state(State.PLAYING, "The second use");
                    place.check(!place.holds(caller), "Used up");
                    place.check(
                            place.island.run().orElseThrow().id().equals(CelophaneArrival.RETURN),
                            "The shorter scene");
                    // Another shard changes nothing now.
                    place.use(near);
                    place.check(place.heard(near, "coming"), "Why not");
                    place.check(place.holds(near), "And keeps it");
                    place.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "shard_late", timeoutTicks = 800)
    public void aRestartOrALongWaitAsksAnew(GameTestHelper helper) {
        Place place = new Place(helper, 171, false);
        ServerPlayer caller = place.player(8.5, 40.5, GameType.SURVIVAL);
        helper.runAtTickTime(5, () -> place.use(caller));
        // One tick too late.
        helper.runAtTickTime(
                5 + CONFIRM_TICKS + 1,
                () -> {
                    place.use(caller);
                    place.state(State.NONE, "Too late");
                });
        // In time, but the server has restarted since.
        helper.runAtTickTime(
                260,
                () -> {
                    Callings.forgetPresses();
                    CelophaneArrival.reload(place.island.end);
                });
        helper.runAtTickTime(
                280,
                () -> {
                    place.use(caller);
                    place.state(State.NONE, "After a restart");
                    place.check(place.holds(caller), "Nothing lost");
                });
        // The last tick of the time.
        helper.runAtTickTime(
                280 + CONFIRM_TICKS,
                () -> {
                    place.use(caller);
                    place.state(State.PLAYING, "In time");
                    place.check(
                            place.island.run().orElseThrow().id().equals(CelophaneArrival.ENTRANCE),
                            "Where she never was, she comes as she does the first time");
                    place.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "shard_refused", timeoutTicks = 400)
    public void itIsRefusedWithAReason(GameTestHelper helper) {
        Place place = new Place(helper, 172, false);
        Island island = place.island;
        ServerPlayer caller = place.player(8.5, 40.5, GameType.SURVIVAL);
        BlockPos stone = island.surface(12, 12).below();
        BlockPos outer = new BlockPos(1000, 60, 1000);
        Boss[] boss = new Boss[1];
        EnderDragon dragon = EntityType.ENDER_DRAGON.create(island.end);
        helper.runAtTickTime(
                5,
                () -> {
                    place.use(caller, stone);
                    place.check(
                            place.heard(caller, "wrong_place"),
                            "Beside it: " + place.island.scene.heard(caller));
                    place.use(caller, outer);
                    // Asked before in the right place, then in the wrong one: that takes it back.
                    place.use(caller);
                    place.use(caller, stone);
                });
        helper.runAtTickTime(
                30,
                () -> {
                    place.use(caller);
                    place.state(State.NONE, "Warned again");
                    dragon.moveTo(0, 128, 0, 0, 0);
                    dragon.setNoAi(true);
                    island.end.addFreshEntity(dragon);
                });
        helper.runAtTickTime(
                50,
                () -> {
                    place.use(caller);
                    place.check(place.heard(caller, "dragon"), "During a dragon fight");
                    dragon.discard();
                    boss[0] = Bosses.type("celophane").create(island.end);
                    BlockPos at = island.surface(0, -28);
                    boss[0].moveTo(at.getX(), at.getY(), at.getZ(), 0, 0);
                    island.end.addFreshEntity(boss[0]);
                    place.use(caller);
                    place.check(place.heard(caller, "here"), "While she is there");
                    boss[0].discard();
                    ArenaReset.start(
                                    island.end,
                                    SlopBosses.id("end_island"),
                                    new Sweep(List.of(Vec3.ZERO), 1))
                            .ifPresent(reason -> place.check(false, reason));
                    place.use(caller);
                    place.check(place.heard(caller, "clearing"), "While it is cleared");
                    ArenaReset.cancel(island.end);
                    island.leave(caller);
                });
        helper.runAtTickTime(
                60,
                () -> {
                    // The same place in another dimension.
                    BlockPos floor = island.scene.floor;
                    int before = island.scene.heard(caller).size();
                    place.use(caller, floor);
                    place.check(
                            island.scene.heard(caller).size() == before + 1, "Another dimension");
                    place.state(State.NONE, "Never called");
                    place.check(place.holds(caller), "Never used up");
                    place.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "shard_two", timeoutTicks = 400)
    public void ofTwoAtOnceOnlyOneIsUsedUp(GameTestHelper helper) {
        Place place = new Place(helper, 173, false);
        ServerPlayer first = place.player(8.5, 40.5, GameType.SURVIVAL);
        ServerPlayer second = place.player(6.5, 40.5, GameType.SURVIVAL);
        helper.runAtTickTime(5, () -> place.use(first));
        helper.runAtTickTime(
                40,
                () -> {
                    // Someone else's use is no confirmation: each has to mean it.
                    place.use(second);
                    place.state(State.NONE, "The second player's first use");
                });
        helper.runAtTickTime(
                60,
                () -> {
                    place.use(first);
                    place.use(second);
                    place.state(State.PLAYING, "Called");
                    place.check(!place.holds(first) && place.holds(second), "One shard");
                    long scenes =
                            Scenes.running(place.island.end).stream()
                                    .filter(run -> run.id().getPath().startsWith("celophane"))
                                    .count();
                    place.check(scenes == 1, "Scenes: " + scenes);
                    place.finish();
                });
    }

    /** Everyone dies: she goes, the shard comes back, and she can be called again at once. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "shard_lost", timeoutTicks = 2000)
    public void afterALostFightTheShardComesBack(GameTestHelper helper) {
        Place place = new Place(helper, 174, false);
        Island island = place.island;
        ServerPlayer caller = place.player(8.5, 40.5, GameType.SURVIVAL);
        ServerPlayer[] back = new ServerPlayer[1];
        int[] stage = new int[1];
        int[] since = new int[1];
        helper.runAtTickTime(5, () -> place.use(caller));
        helper.runAtTickTime(
                30,
                () -> {
                    place.use(caller);
                    place.hurry();
                    stage[0] = 1;
                });
        helper.onEachTick(() -> {
            since[0]++;
            switch (stage[0]) {
                case 1 ->
                        place.arrived()
                                .ifPresent(her -> {
                                    her.setRules(new GroupRules(0, 0, 0, 1, 5));
                                    her.fight().join(caller.getUUID(), island.end.getGameTime());
                                    her.setHealth(her.getMaxHealth() / 2);
                                    // What was used up is remembered over a restart.
                                    CelophaneArrival.reload(island.end);
                                    island.leave(caller);
                                    stage[0] = 2;
                                });
                case 2 -> {
                    if (island.celophanes().isEmpty()) {
                        since[0] = 0;
                        stage[0] = 3;
                    }
                }
                case 3 -> {
                    if (since[0] == 60) {
                        place.check(island.shards().size() == 1, "Not while nobody is there");
                        back[0] = place.player(8.5, 40.5, GameType.SURVIVAL);
                        stage[0] = 4;
                    }
                }
                case 4 -> {
                    // Her last scene ends with the sky closing, which waited for someone.
                    if (island.shards().size() == 2 && island.run().isEmpty()) {
                        place.use(back[0]);
                        since[0] = 0;
                        stage[0] = 5;
                    }
                }
                case 5 -> {
                    if (since[0] == 60) {
                        place.check(island.shards().size() == 2, "Only one came back");
                        place.check(place.heard(back[0], "lies"), "Told so");
                        place.use(back[0]);
                        place.state(State.PLAYING, "No pause after a lost fight");
                        stage[0] = 6;
                    }
                }
                default -> {}
            }
        });
        helper.succeedWhen(() -> {
            place.check(stage[0] == 6, "Not there yet: stage " + stage[0]);
            place.finish();
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "shard_won", timeoutTicks = 2000)
    public void sheLeavesAShardAndRestsWhenDefeated(GameTestHelper helper) {
        Place place = new Place(helper, 175, false);
        Island island = place.island;
        // 0.02 days are 480 ticks.
        CelophaneGameTest.settings("{\"celophane_pause_days\": 0.02}");
        ServerPlayer caller = place.player(8.5, 40.5, GameType.SURVIVAL);
        int[] stage = new int[1];
        long[] died = new long[1];
        helper.runAtTickTime(5, () -> place.use(caller));
        helper.runAtTickTime(
                30,
                () -> {
                    place.use(caller);
                    place.hurry();
                    stage[0] = 1;
                });
        helper.onEachTick(() -> {
            long since = island.end.getGameTime() - died[0];
            switch (stage[0]) {
                case 1 ->
                        place.arrived()
                                .ifPresent(her -> {
                                    her.kill();
                                    died[0] = island.end.getGameTime();
                                    place.check(
                                            island.shards().size() == 2, "She leaves one, at once");
                                    place.give(caller);
                                    stage[0] = 2;
                                });
                case 2 -> {
                    if (since == 400) {
                        place.check(island.celophanes().isEmpty(), "Gone");
                        place.use(caller);
                        place.check(place.heard(caller, "resting.one"), "She rests");
                        CelophaneArrival.reload(island.end);
                        Callings.forgetPresses();
                        // Nor does another dragon bring her.
                        CelophaneGameTest.killDragon(island.end, true);
                        place.state(State.DONE, "A second dragon");
                    } else if (since == 479) {
                        place.use(caller);
                        place.use(caller);
                        place.state(State.DONE, "Until the last tick, also after a restart");
                    } else if (since == 480) {
                        place.use(caller);
                    } else if (since == 500) {
                        place.use(caller);
                        place.state(State.PLAYING, "Rested");
                        place.check(island.shards().size() == 2, "No more than she left");
                        stage[0] = 3;
                    }
                }
                default -> {}
            }
        });
        helper.succeedWhen(() -> {
            place.check(stage[0] == 3, "Not there yet: stage " + stage[0]);
            place.finish();
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "shard_stopped", timeoutTicks = 400)
    public void aVisitThatIsCalledOffGivesItBack(GameTestHelper helper) {
        Place place = new Place(helper, 176, false);
        Island island = place.island;
        ServerPlayer caller = place.player(8.5, 40.5, GameType.SURVIVAL);
        helper.runAtTickTime(5, () -> place.use(caller));
        helper.runAtTickTime(30, () -> place.use(caller));
        helper.runAtTickTime(
                60,
                () -> {
                    Scenes.stop(island.end, island.run().orElseThrow());
                    place.state(State.DONE, "Called off");
                });
        helper.runAtTickTime(
                100,
                () -> {
                    place.check(island.shards().size() == 1, "Back: " + island.shards());
                    place.finish();
                });
    }

    /** In a world that is older than the mod, one lies there. Once. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "shard_old", timeoutTicks = 400)
    public void aWorldWhoseDragonIsLongDeadGetsOne(GameTestHelper helper) {
        Place place = new Place(helper, 177, true);
        Island island = place.island;
        helper.runAtTickTime(
                40,
                () -> {
                    place.check(island.shards().isEmpty(), "Not before someone is there");
                    island.player(8.5, 40.5, GameType.SURVIVAL);
                });
        helper.runAtTickTime(
                80,
                () -> {
                    place.check(island.shards().size() == 1, "One: " + island.shards());
                    ItemEntity shard = island.shards().getFirst();
                    place.check(
                            Math.hypot(shard.getX() - 0.5, shard.getZ() - 8.5) < 1.5,
                            "By the portal: " + shard.position());
                    place.state(State.NONE, "She doesn't come by herself");
                    shard.discard();
                    CelophaneArrival.reload(island.end);
                });
        helper.runAtTickTime(
                120,
                () -> {
                    place.check(island.shards().isEmpty(), "Not a second one");
                    place.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "shard_kept", timeoutTicks = 400)
    public void nothingDestroysIt(GameTestHelper helper) {
        // The dragon was never slain, so that no other one lies there.
        Place place = new Place(helper, 178, false);
        Island island = place.island;
        ServerPlayer player = island.player(8.5, 40.5, GameType.SURVIVAL);
        BlockPos at = island.surface(-20, 20);
        ItemEntity lying =
                new ItemEntity(
                        island.end,
                        at.getX(),
                        at.getY(),
                        at.getZ(),
                        new ItemStack(SkyShard.item()));
        island.end.addFreshEntity(lying);
        var sources = island.end.damageSources();
        for (var source :
                List.of(
                        sources.lava(),
                        sources.inFire(),
                        sources.cactus(),
                        sources.explosion(null, null))) {
            lying.hurt(source, 1000);
        }
        place.check(lying.isAlive(), "Neither fire nor explosions");
        place.check(lying.getAge() == -32768, "It never despawns");
        place.check(
                !new ItemStack(SkyShard.item()).getItem().canFitInsideContainerItems()
                        && Items.DIAMOND.canFitInsideContainerItems(),
                "Not into a shulker box");
        lying.setPos(at.getX(), island.end.getMinBuildHeight() - 70, at.getZ());
        // And one from the void of another dimension.
        ItemEntity abroad =
                new ItemEntity(
                        island.scene.level,
                        island.scene.floor.getX(),
                        island.scene.level.getMinBuildHeight() - 70,
                        island.scene.floor.getZ(),
                        new ItemStack(SkyShard.item()));
        island.scene.level.addFreshEntity(abroad);
        helper.runAtTickTime(
                60,
                () -> {
                    place.check(lying.isRemoved() && abroad.isRemoved(), "Both fell");
                    place.check(island.shards().size() == 2, "And came back: " + island.shards());
                    place.check(
                            island.shards().stream().allMatch(shard -> shard.getY() > 40),
                            "Onto the island");
                    place.check(place.heard(player, "lies"), "Told so");
                    place.finish();
                });
    }

    // Her visit over more than one life. No file of hers has them yet, so each test gives her one.

    private enum Visit {
        WON,
        LOST_BETWEEN,
        LOST_LATER
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "shard_lives_won", timeoutTicks = 3000)
    public void aFalseDeathLeavesNoShardAndTheRealOneDoes(GameTestHelper helper) {
        visit(helper, 179, Visit.WON, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "shard_lives_won_saved", timeoutTicks = 3000)
    public void aFalseDeathLeavesNoShardOverARestart(GameTestHelper helper) {
        visit(helper, 180, Visit.WON, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "shard_lives_between", timeoutTicks = 3000)
    public void lostBetweenTwoLivesTheShardComesBack(GameTestHelper helper) {
        visit(helper, 181, Visit.LOST_BETWEEN, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "shard_lives_between_saved", timeoutTicks = 3000)
    public void lostBetweenTwoLivesOverARestart(GameTestHelper helper) {
        visit(helper, 182, Visit.LOST_BETWEEN, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "shard_lives_later", timeoutTicks = 3000)
    public void lostInALaterLifeTheShardComesBack(GameTestHelper helper) {
        visit(helper, 183, Visit.LOST_LATER, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "shard_lives_later_saved", timeoutTicks = 3000)
    public void lostInALaterLifeOverARestart(GameTestHelper helper) {
        visit(helper, 184, Visit.LOST_LATER, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "shard_lives_stopped", timeoutTicks = 3000)
    public void calledOffBetweenTwoLivesTheShardComesBack(GameTestHelper helper) {
        Place place = new Place(helper, 185, false);
        Island island = place.island;
        ServerPlayer caller = place.player(8.5, 40.5, GameType.SURVIVAL);
        boolean[] stopped = new boolean[1];
        callHer(place, caller);
        helper.onEachTick(() -> {
            if (!stopped[0]) {
                place.arrived()
                        .ifPresent(her -> {
                            her.useLives(LIVES);
                            strike(island, her, caller);
                            // The body killed once more: nobody has won.
                            her.kill();
                            stopped[0] = true;
                        });
            }
        });
        helper.succeedWhen(() -> {
            place.check(stopped[0] && island.celophanes().isEmpty(), "Not there yet");
            place.check(island.shards().size() == 2, "Back: " + island.shards());
            place.finish();
        });
    }

    private static void callHer(Place place, ServerPlayer caller) {
        GameTestHelper helper = place.island.helper;
        helper.runAtTickTime(5, () -> place.use(caller));
        helper.runAtTickTime(
                30,
                () -> {
                    place.use(caller);
                    place.hurry();
                });
    }

    private static void strike(Island island, Boss her, ServerPlayer by) {
        her.invulnerableTime = 0;
        her.hurt(island.end.damageSources().playerAttack(by), 1_000_000);
        island.scene.check(her.isDeadOrDying(), "She falls");
    }

    /** Saves her and puts her back, as a restart does. */
    private static Boss again(Island island, Boss her) {
        CompoundTag saved = her.saveWithoutId(new CompoundTag());
        her.setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        Boss back = Bosses.type("celophane").create(island.end);
        back.load(saved);
        island.end.addFreshEntity(back);
        saved(island);
        return back;
    }

    private static void saved(Island island) {
        BetweenLives.reload(island.end);
        CelophaneArrival.reload(island.end);
        Scenes.running(island.end).forEach(run -> Scenes.reload(island.end, run).orElseThrow());
    }

    private static void visit(GameTestHelper helper, int number, Visit how, boolean restarts) {
        Place place = new Place(helper, number, false);
        Island island = place.island;
        ServerPlayer caller = place.player(8.5, 40.5, GameType.SURVIVAL);
        caller.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        caller.setHealth(1000);
        ServerPlayer[] back = {caller};
        int[] stage = {1};
        int[] since = {0};
        IntConsumer next =
                to -> {
                    stage[0] = to;
                    since[0] = 0;
                };
        callHer(place, caller);
        helper.onEachTick(() -> {
            since[0]++;
            List<Boss> bodies = island.celophanes();
            switch (stage[0]) {
                // Her first life ends.
                case 1 ->
                        place.arrived()
                                .ifPresent(her -> {
                                    her.useLives(LIVES);
                                    strike(island, her, caller);
                                    if (restarts) {
                                        again(island, her);
                                    }
                                    next.accept(2);
                                });
                // Nothing is to be seen of her, nor of her shard.
                case 2 -> {
                    if (since[0] == 5) {
                        place.check(island.shards().size() == 1, "No shard at a false death");
                    }
                    if (bodies.isEmpty()) {
                        place.give(caller);
                        place.use(caller);
                        place.state(State.DONE, "Nobody can call a second one");
                        place.check(place.holds(caller), "Nor lose a shard with it");
                        place.check(place.heard(caller, "resting.many"), "As if she were dead");
                        place.check(!place.heard(caller, "here"), "Which nothing gives away");
                        next.accept(3);
                    }
                }
                case 3 -> {
                    // Long enough for the End to have looked for her.
                    if (since[0] == 25 && how == Visit.LOST_BETWEEN) {
                        if (restarts) {
                            saved(island);
                        }
                        island.leave(caller);
                        next.accept(6);
                    } else if (how != Visit.LOST_BETWEEN
                            && !bodies.isEmpty()
                            && !bodies.getFirst().isArriving()) {
                        Boss her = bodies.getFirst();
                        place.check(her.lifeNumber() == 1, "Her second life");
                        place.check(island.shards().size() == 1, "Still none");
                        if (restarts) {
                            her = again(island, her);
                        }
                        next.accept(how == Visit.WON ? 4 : 5);
                        if (how == Visit.LOST_LATER) {
                            her.setRules(new GroupRules(0, 0, 0, 1, 5));
                            island.leave(caller);
                        }
                    }
                }
                // Won: one shard, and she rests.
                case 4 -> {
                    if (since[0] == 25) {
                        strike(island, bodies.getFirst(), caller);
                        place.check(island.shards().size() == 2, "She leaves one");
                        if (restarts) {
                            again(island, bodies.getFirst());
                        }
                    } else if (since[0] == 150) {
                        place.check(bodies.isEmpty(), "Gone for good");
                        place.check(island.shards().size() == 2, "Only one");
                        place.use(caller);
                        place.use(caller);
                        place.state(State.DONE, "She rests");
                        next.accept(9);
                    }
                }
                // Lost in her second life: she leaves by herself.
                case 5 -> {
                    if (!bodies.isEmpty() && bodies.getFirst().isArriving()) {
                        if (restarts) {
                            again(island, bodies.getFirst());
                        }
                        next.accept(6);
                    }
                }
                case 6 -> {
                    boolean gone =
                            bodies.isEmpty() && !BetweenLives.of(island.end).isPaused("celophane");
                    if (gone) {
                        place.check(island.shards().size() == 1, "Not while nobody is there");
                        back[0] = place.player(8.5, 40.5, GameType.SURVIVAL);
                        next.accept(7);
                    }
                }
                // Exactly one comes back, and she doesn't rest.
                case 7 -> {
                    if (since[0] == 100) {
                        place.check(bodies.isEmpty(), "Her first life isn't back at her place");
                        place.check(island.shards().size() == 2, "Shards: " + island.shards());
                        place.use(back[0]);
                    } else if (since[0] == 130) {
                        place.check(island.shards().size() == 2, "Only one came back");
                        place.use(back[0]);
                        place.state(State.PLAYING, "She can be called again at once");
                        next.accept(9);
                    }
                }
                default -> {}
            }
        });
        helper.succeedWhen(() -> {
            place.check(stage[0] == 9, "Not there yet: stage " + stage[0]);
            place.finish();
        });
    }
}
