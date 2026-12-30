package io.github.virtuouz.slop.testbed;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.attack.FightFiles;
import io.github.virtuouz.slop.bosses.attack.MoveAttack;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.combat.impl.StaggerBars;
import io.github.virtuouz.slop.combat.impl.net.StaggerMessage;
import io.github.virtuouz.slop.core.api.combat.MoveDriver;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Bosses whose attacks are moves of the combat engine, with that engine. */
public final class BossMovesGameTest implements FabricGameTest {
    private static final ResourceLocation FIGHT = SlopBosses.id("trial_moves");
    private static final ResourceKey<DamageType> WEAPON =
            ResourceKey.create(Registries.DAMAGE_TYPE, MoveAttack.DAMAGE);

    private static final Map<UUID, Place> PLACES = new HashMap<>();
    private static final int ARRIVED = 60;
    private static final int HALF = 16;
    private static final float HEALTH = 1000;

    /** One chop takes so long, and hurts from its tick 12 on. */
    private static final double CHOP = 14.5;

    private static final String STROKE = "{'move': 'slop_testbed_test:boss_chop'%s}";

    // The test world is kept between runs.
    private static final int ROW = 700_000 + ThreadLocalRandom.current().nextInt(4096) * 512;

    /** A floor far from everything else, with a boss that is about to fight. */
    static final class Place {
        final GameTestHelper helper;
        final ServerLevel level;
        final BlockPos floor;
        final List<ServerPlayer> players = new ArrayList<>();
        Boss boss;

        /** Who was hit by the boss's moves, once for each time. Its followers strike too. */
        final List<ServerPlayer> hits = new ArrayList<>();

        Place(GameTestHelper helper, int number) {
            this.helper = helper;
            level = helper.getLevel();
            floor = new BlockPos(700_000 + number * 512, 40, ROW);
            force(true);
            BlockPos.betweenClosed(floor.offset(-HALF, 0, -HALF), floor.offset(HALF, 0, HALF))
                    .forEach(pos ->
                            level.setBlockAndUpdate(pos, Blocks.BEDROCK.defaultBlockState()));
        }

        int hits(ServerPlayer player) {
            return Collections.frequency(hits, player);
        }

        /** Whether whatever stands anywhere on it is part of the world and moves. */
        boolean isLoaded() {
            return chunks().stream()
                    .allMatch(chunk -> level.isPositionEntityTicking(chunk.getWorldPosition()));
        }

        void force(boolean on) {
            chunks().forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, on));
        }

        List<ChunkPos> chunks() {
            return ChunkPos.rangeClosed(
                            new ChunkPos(floor.offset(-HALF, 0, -HALF)),
                            new ChunkPos(floor.offset(HALF, 0, HALF)))
                    .toList();
        }

        Vec3 spot(double x, double z) {
            return new Vec3(floor.getX() + x, floor.getY() + 1, floor.getZ() + z);
        }

        ServerPlayer player(double x, double z) {
            CommonListenerCookie cookie =
                    CommonListenerCookie.createInitial(
                            new GameProfile(UUID.randomUUID(), "boss-moves"), false);
            ServerPlayer player =
                    new ServerPlayer(
                            level.getServer(),
                            level,
                            cookie.gameProfile(),
                            cookie.clientInformation());
            Connection connection = new Connection(PacketFlow.SERVERBOUND);
            new EmbeddedChannel(connection);
            level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
            player.setGameMode(GameType.SURVIVAL);
            player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HEALTH);
            player.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            player.setHealth(HEALTH);
            Vec3 spot = spot(x, z);
            player.teleportTo(level, spot.x, spot.y, spot.z, 0, 0);
            player.setOnGround(true);
            players.add(player);
            return player;
        }

        /** Facing south. It walks nowhere, but attacks. */
        void boss(String more, String attacks) {
            spawn("placeholder");
            boss.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            rules(more, attacks);
        }

        void spawn(String kind) {
            boss = Bosses.type(kind).create(level);
            Vec3 spot = spot(0, 0);
            boss.moveTo(spot.x, spot.y, spot.z, 0, 0);
            boss.finalizeSpawn(
                    level,
                    level.getCurrentDifficultyAt(boss.blockPosition()),
                    MobSpawnType.COMMAND,
                    null);
            PLACES.put(boss.getUUID(), this);
            level.addFreshEntity(boss);
            boss.setOnGround(true);
        }

        void rules(String more, String attacks) {
            boss.useAttacks(FIGHT);
            boss.attacks()
                    .setRules(
                            FightFiles.with(
                                    FIGHT,
                                    ("{'replace': true, 'first_pause_seconds': 0, 'phases': {'1':"
                                                    + " {'pause_seconds': 0}}, "
                                                    + more
                                                    + "'attacks': {"
                                                    + attacks
                                                    + "}}")
                                            .replace('\'', '"')));
            boss.attacks().setChance(most -> 0);
        }

        void check(boolean that, String message) {
            helper.assertTrue(that, message);
        }

        void end() {
            leave();
            helper.succeed();
        }

        void leave() {
            players.forEach(player -> level.getServer().getPlayerList().remove(player));
            if (boss != null) {
                boss.discard();
            }
            force(false);
        }
    }

    private static String move(String strokes) {
        return "{'kind': 'slop_bosses:move', 'weight': 1, 'settings': {'damage': 1, 'strokes': ["
                + strokes
                + "]}}";
    }

    static {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((hurt, source, before, taken, blocked) -> {
            if (source.getDirectEntity() instanceof Boss boss && source.is(WEAPON)) {
                Place place = PLACES.get(boss.getUUID());
                if (place != null && hurt instanceof ServerPlayer player) {
                    place.hits.add(player);
                }
            }
        });
    }

    /**
     * Two chops in turn, for 20 lengths of one. Each begins at the moment in which the last one
     * ends, though that is in the middle of a tick: with a tick lost at each there would be fewer.
     */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 800)
    public void oneMoveRunsIntoTheNext(GameTestHelper helper) {
        Place place = new Place(helper, 0);
        ServerPlayer player = place.player(0, 3);
        String stroke = STROKE.formatted("");
        place.boss(
                "'choice': {'never_twice': true}, ",
                "'a': " + move(stroke) + ", 'b': " + move(stroke));
        int[] seen = new int[3];
        helper.onEachTick(() -> {
            if (place.boss.isRemoved() || place.boss.isArriving()) {
                return;
            }
            boolean hit = place.hits(player) > seen[0];
            seen[0] = place.hits(player);
            if (hit && seen[0] == 1) {
                seen[1] = (int) helper.getTick();
            }
            if (seen[0] > 0 && !MoveDriver.busy(place.boss)) {
                seen[2]++;
            }
            if (hit && seen[0] == 21) {
                double each = (helper.getTick() - seen[1]) / 20.0;
                place.check(Math.abs(each - CHOP) <= 0.051, "One takes " + each + " ticks");
                place.check(seen[2] == 0, "Idle for " + seen[2] + " ticks");
                place.end();
            }
        });
    }

    /** Something stronger hurts the player all the time, and the boss's blows still land. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 800)
    public void anothersHitIsNoShield(GameTestHelper helper) {
        Place place = new Place(helper, 5);
        ServerPlayer player = place.player(0, 3);
        place.boss("", "'a': " + move(STROKE.formatted("")));
        helper.onEachTick(() -> {
            if (!place.boss.isRemoved()) {
                player.hurt(place.level.damageSources().cactus(), 3);
            }
        });
        helper.runAfterDelay(
                ARRIVED + 100,
                () -> {
                    int hits = place.hits(player);
                    place.check(hits >= 4, "Only " + hits + " blows landed");
                    place.end();
                });
    }

    /** A boss's own blow protects from its next one for half a second, as in vanilla. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 800)
    public void itsOwnHitIsOne(GameTestHelper helper) {
        Place place = new Place(helper, 6);
        ServerPlayer player = place.player(0, 3);
        place.boss("", "'a': " + move(STROKE.formatted("")));
        BooleanSupplier blow =
                () ->
                        MoveAttack.pastOthers(
                                place.boss,
                                player,
                                () ->
                                        player.hurt(
                                                place.level.damageSources().mobAttack(place.boss),
                                                3));
        // Nothing hurts a player who has just come, for three seconds.
        helper.runAfterDelay(
                70,
                () -> {
                    player.invulnerableTime = 0;
                    boolean pricked = player.hurt(place.level.damageSources().cactus(), 5);
                    place.check(pricked, "The cactus doesn't hurt");
                    place.check(blow.getAsBoolean(), "The first blow is lost to a cactus");
                    place.check(!blow.getAsBoolean(), "The second one hurts at once");
                    place.end();
                });
    }

    /** One stroke for each, though they stand on opposite sides. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 800)
    public void eachStrokeHasItsOwnAim(GameTestHelper helper) {
        Place place = new Place(helper, 1);
        ServerPlayer front = place.player(0, 3);
        ServerPlayer behind = place.player(0, -3.5);
        place.boss(
                "",
                "'a': "
                        + move(
                                STROKE.formatted("")
                                        + ", "
                                        + STROKE.formatted(
                                                ", 'aim': 'neglected', 'way': {'ticks': 6,"
                                                        + " 'turn_most': 180, 'turn_speed': 30}")));
        helper.runAfterDelay(
                ARRIVED + 60,
                () -> {
                    place.check(place.hits(front) > 0, "The first one isn't hit");
                    place.check(place.hits(behind) > 0, "The second one isn't hit");
                    place.end();
                });
    }

    /** The bar is full early in a move. The move still hits, and only then the boss falls. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 800)
    public void itFallsAtTheEndOfItsMove(GameTestHelper helper) {
        Place place = new Place(helper, 2);
        ServerPlayer player = place.player(0, 3);
        place.boss("'kneels': 'after_attack', ", "'a': " + move(STROKE.formatted("")));
        int[] at = {-1, -1};
        boolean[] filled = new boolean[1];
        helper.onEachTick(() -> {
            Boss boss = place.boss;
            if (boss.isRemoved() || boss.isArriving()) {
                return;
            }
            if (!filled[0] && MoveDriver.busy(boss)) {
                filled[0] = true;
                at[0] = (int) helper.getTick();
                double capacity = Stagger.target(boss).orElseThrow().capacity(boss);
                Stagger.add(boss, player, capacity);
                StaggerMessage full = StaggerBars.view(boss).orElseThrow();
                place.check(full.state() == StaggerMessage.State.FULL, "Not full " + full);
                place.check(!boss.isWeak(), "No delay after filling");
                place.check(full.filled() == StaggerMessage.STEPS, "Short bar " + full);
            } else if (filled[0] && boss.isWeak()) {
                long took = helper.getTick() - at[0];
                place.check(place.hits(player) > 0, "Its blow was lost");
                StaggerMessage locked = StaggerBars.view(boss).orElseThrow();
                place.check(locked.state() == StaggerMessage.State.LOCKED, "Not locked " + locked);
                Stagger.add(boss, player, 15);
                place.check(StaggerBars.points(boss) == 0, "Gained while weak");
                place.check(took >= 13 && took <= 17, "It fell after " + took + " ticks");
                place.check(!MoveDriver.busy(boss), "It goes on in its weak state");
                place.end();
            }
        });
    }

    /** Whatever ends an attack ends the move too, before its blow. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 800)
    public void whateverBreaksItOffStopsTheBlade(GameTestHelper helper) {
        Place place = new Place(helper, 3);
        ServerPlayer player = place.player(0, 3);
        place.boss("", "'a': " + move(STROKE.formatted("")));
        boolean[] fell = new boolean[1];
        helper.onEachTick(() -> {
            Boss boss = place.boss;
            if (!fell[0] && !boss.isArriving() && MoveDriver.busy(boss)) {
                fell[0] = true;
                boss.expose(100);
                place.check(!MoveDriver.busy(boss), "It goes on");
                place.check(boss.attacks().running().isEmpty(), "The attack goes on");
                helper.runAfterDelay(
                        30,
                        () -> {
                            place.check(place.hits(player) == 0, "It strikes in its weak state");
                            place.end();
                        });
            }
        });
    }

    /** As with every attack of a boss: nothing may be moved or read while its chunk goes. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "boss_moves_unload", timeoutTicks = 4000)
    public void itsChunkUnloadsInTheMiddleOfAMove(GameTestHelper helper) {
        Place place = new Place(helper, 4);
        ServerPlayer player = place.player(0, 3);
        String attack = "'a': " + move(STROKE.formatted("") + ", " + STROKE.formatted(""));
        place.boss("", attack);
        UUID id = place.boss.getUUID();
        int[] moments = {1, 11, 20};
        int[] round = {0, 0, 0};
        helper.onEachTick(() -> {
            Boss boss = place.boss;
            switch (round[1]) {
                case 0 -> {
                    if (!boss.isArriving() && boss.attacks().castOver("a") == null) {
                        round[1] = 1;
                        round[2] = (int) helper.getTick() + moments[round[0]];
                    }
                }
                case 1 -> {
                    if (helper.getTick() >= round[2]) {
                        place.check(MoveDriver.busy(boss), "No move at " + moments[round[0]]);
                        player.teleportTo(
                                place.level,
                                place.floor.getX(),
                                200,
                                place.floor.getZ() + 5000,
                                0,
                                0);
                        player.setNoGravity(true);
                        place.level.getChunkSource().move(player);
                        place.force(false);
                        round[1] = 2;
                    }
                }
                case 2 -> {
                    if (boss.isRemoved()) {
                        place.check(!MoveDriver.busy(boss), "It goes on without a world");
                        place.force(true);
                        round[1] = 3;
                    }
                }
                default -> {
                    Entity back = place.level.getEntity(id);
                    if (back instanceof Boss again && again != boss) {
                        place.check(!MoveDriver.busy(again), "It came back in a move");
                        place.boss = again;
                        place.rules("", attack);
                        round[1] = 0;
                        if (++round[0] == moments.length) {
                            place.end();
                        }
                    }
                }
            }
        });
    }
}
