package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.BossPart;
import io.github.virtuouz.slop.bosses.giant.GiantBehavior;
import io.github.virtuouz.slop.bosses.giant.GiantBody;
import io.github.virtuouz.slop.bosses.giant.GiantEvents;
import io.github.virtuouz.slop.bosses.giant.GiantMessages;
import io.github.virtuouz.slop.bosses.giant.GiantMotion;
import io.github.virtuouz.slop.bosses.giant.GiantMove;
import io.github.virtuouz.slop.bosses.giant.GiantMoves;
import io.github.virtuouz.slop.bosses.giant.GiantNumbers;
import io.github.virtuouz.slop.bosses.giant.GiantPush;
import io.github.virtuouz.slop.bosses.giant.GiantReach;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The giant in a world. The scene's floor lies where her right fist comes down. */
public final class GiantGameTest implements FabricGameTest {
    private static final double EAST = GiantMoves.STRIP;
    private static final double SOUTH = GiantMoves.FIST_MIDDLE_Z;

    private static final Map<ServerPlayer, List<CustomPacketPayload>> HEARD =
            new ConcurrentHashMap<>();

    static {
        GiantMessages.listen((player, message) ->
                HEARD.computeIfAbsent(player, p -> new ArrayList<>()).add(message));
    }

    /** Only of this giant: those of other tests tell everybody in the world, too. */
    private static List<CustomPacketPayload> heard(ServerPlayer player, Boss boss) {
        return HEARD.getOrDefault(player, List.of()).stream()
                .filter(message -> boss.getUUID().equals(giant(message)))
                .toList();
    }

    private static UUID giant(CustomPacketPayload message) {
        return switch (message) {
            case GiantMessages.Moves moves -> moves.giant();
            case GiantMessages.Beat beat -> beat.giant();
            case GiantMessages.Hit hit -> hit.giant();
            case GiantMessages.Gone gone -> gone.giant();
            default -> null;
        };
    }

    /** At rest beside an island whose middle is so that her fist lands on the floor. */
    private static Boss giant(Scene scene) {
        BlockPos middle = BlockPos.containing(scene.spot(-EAST, -SOUTH));
        scene.alsoTicking(middle);
        Boss boss = scene.boss("celophane", -EAST, -SOUTH);
        scene.check(boss.changeForm(GiantBehavior.FORM, null), "She has the form");
        return boss;
    }

    private static GiantBehavior giants(Boss boss) {
        return (GiantBehavior) boss.behavior();
    }

    /** How many ticks after its start the fist comes down. */
    private static int blow() {
        int[] lengths = GiantNumbers.get().lengths(GiantMove.SLAM);
        return lengths[0] + lengths[1] + lengths[2];
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void herFistKillsUnderItAndShakesTheGroundBeside(GameTestHelper helper) {
        Scene scene = new Scene(helper, 4020);
        ServerPlayer under = scene.player(0, 0);
        ServerPlayer beside = scene.player(11, 0);
        ServerPlayer jumping = scene.player(11, 4);
        ServerPlayer far = scene.player(22, -22);
        Boss boss = giant(scene);
        List<GiantEvents.Blow> raised = new ArrayList<>();
        List<GiantEvents.Blow> struck = new ArrayList<>();
        GiantEvents.RAISED.register((level, blow) -> {
            if (blow.boss() == boss) {
                raised.add(blow);
            }
        });
        GiantEvents.STRUCK.register((level, blow) -> {
            if (blow.boss() == boss) {
                struck.add(blow);
            }
        });
        scene.after(
                3,
                () -> {
                    giants(boss).rest(boss);
                    scene.check(giants(boss).start(boss, GiantMove.SLAM, 0), "She strikes");
                    scene.check(
                            raised.size() == 1 && raised.getFirst().ticks() == blow(), "Announced");
                });
        helper.onEachTick(() -> {
            GiantMotion motion = giants(boss).motion();
            if (motion == null || motion.move() != GiantMove.SLAM) {
                return;
            }
            for (ServerPlayer player : List.of(under, beside, far)) {
                player.setOnGround(true);
            }
            jumping.setOnGround(false);
            if (motion.age() < blow()) {
                scene.check(under.isAlive() && under.getHealth() == 20, "Struck too early");
            }
        });
        scene.after(
                3 + blow() + 3,
                () -> {
                    scene.check(struck.size() == 1 && struck.getFirst().east(), "One blow");
                    scene.near(
                            struck.getFirst().at().x,
                            scene.spot(GiantMoves.FIST_MIDDLE_X - EAST, 0).x,
                            0.01,
                            "Where");
                    scene.check(under.isDeadOrDying(), "Under it nobody lives");
                    scene.check(
                            beside.getHealth() < 20 && !beside.isDeadOrDying(), "The shock hurts");
                    scene.check(jumping.getHealth() == 20, "Who jumps feels no shock");
                    scene.check(far.getHealth() == 20, "Far off nothing happens");
                    // Thrown toward the island's middle, which is west of here.
                    scene.check(beside.getDeltaMovement().x < 0, "Thrown off the island");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 260)
    public void herFingersStrikeOnceAndInward(GameTestHelper helper) {
        Scene scene = new Scene(helper, 4021);
        Boss boss = giant(scene);
        Pig inWay = pig(scene, 0, 10);
        Pig aside = pig(scene, -22, 10);
        int[] hits = new int[1];
        float[] health = {inWay.getHealth()};
        scene.after(
                3,
                () -> {
                    giants(boss).rest(boss);
                    scene.check(giants(boss).start(boss, GiantMove.SWEEP, 0), "She sweeps");
                });
        helper.onEachTick(() -> {
            if (inWay.getHealth() < health[0]) {
                hits[0]++;
                health[0] = inWay.getHealth();
                scene.check(inWay.getDeltaMovement().x < 0, "Thrown off the island");
            }
            inWay.invulnerableTime = 0;
        });
        int[] lengths = GiantNumbers.get().lengths(GiantMove.SWEEP);
        scene.after(
                3 + lengths[0] + lengths[1] + lengths[2] + 2,
                () -> {
                    scene.check(hits[0] == 1, "Struck " + hits[0] + " times");
                    scene.check(aside.getHealth() == aside.getMaxHealth(), "Struck beside it");
                    scene.end();
                });
    }

    private static Pig pig(Scene scene, double x, double z) {
        Pig pig = EntityType.PIG.create(scene.level);
        pig.setNoAi(true);
        pig.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH)
                .setBaseValue(500);
        pig.setHealth(500);
        pig.moveTo(scene.spot(x, z));
        scene.level.addFreshEntity(pig);
        return pig;
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void onlyWhatIsSeenOfHerCanBeHit(GameTestHelper helper) {
        Scene scene = new Scene(helper, 4022);
        ServerPlayer player = scene.player(-22, 0);
        Boss boss = giant(scene);
        int lies = 3 + blow() + 10;
        scene.after(
                3,
                () -> {
                    giants(boss).rest(boss);
                    player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
                    giants(boss).start(boss, GiantMove.SLAM, 0);
                });
        scene.after(
                lies - 2,
                () ->
                        scene.level.setBlockAndUpdate(
                                BlockPos.containing(scene.spot(-9, 0)),
                                Blocks.WATER.defaultBlockState()));
        scene.after(
                lies,
                () -> {
                    player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                    float full = boss.getHealth();
                    scene.check(
                            !boss.isPickable()
                                    && !boss.isAttackable()
                                    && !boss.canBeSeenAsEnemy()
                                    && boss.isInvisible()
                                    && !boss.isPushable(),
                            "The entity in the air is nothing to anybody");
                    scene.hit(boss, player, 50);
                    boss.hurt(scene.level.damageSources().explosion(null, null), 50);
                    scene.check(boss.getHealth() == full, "Hurt in the empty air");
                    BossPart hand = boss.part("hand_right_0");
                    scene.check(hand != null && GiantBehavior.isHand(hand), "Her hand is there");
                    scene.check(!hand.isInWater(), "She looks for water in every block of it");
                    scene.check(
                            hand.position().distanceTo(scene.spot(0, 0)) < 24,
                            "But not where it is seen: " + hand.position());
                    Vec3 at = boss.position();
                    player.attack(hand);
                    scene.check(boss.getHealth() < full, "Her hand feels a blow");
                    scene.check(boss.position().equals(at), "The entity stays where it hangs");
                    scene.check(giants(boss).motion().hurtAge() == 0, "She winces");
                    scene.end();
                });
    }

    /** They would run in the empty air over the middle, and some need her other behavior. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 100)
    public void herSmallerAttacksDoNotGoOn(GameTestHelper helper) {
        Scene scene = new Scene(helper, 4027);
        Boss boss = giant(scene);
        scene.check(boss.attacks() == null, "None as a giant");
        CompoundTag saved = new CompoundTag();
        boss.addAdditionalSaveData(saved);
        boss.readAdditionalSaveData(saved);
        scene.check(boss.attacks() == null, "None after a restart either");
        scene.check(boss.changeForm("", null), "Back to her own size");
        scene.check(boss.attacks() != null, "With her attacks again");
        scene.end();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void everybodyIsToldHowSheMoves(GameTestHelper helper) {
        Scene scene = new Scene(helper, 4023);
        ServerPlayer first = scene.player(-22, 0);
        Boss boss = giant(scene);
        ServerPlayer[] late = new ServerPlayer[1];
        scene.after(
                3,
                () -> {
                    giants(boss).rest(boss);
                    giants(boss).start(boss, GiantMove.SWEEP, 1);
                });
        scene.after(
                30,
                () -> {
                    var moves = last(first, boss);
                    scene.check(
                            moves.motion().move() == GiantMove.SWEEP,
                            "Told of the sweep, not of " + moves.motion().move());
                    scene.check(moves.motion().age() <= 1, "At once");
                    long beats =
                            heard(first, boss).stream()
                                    .filter(GiantMessages.Beat.class::isInstance)
                                    .count();
                    scene.check(beats >= 2 && beats <= 5, "Beats: " + beats);
                    late[0] = scene.player(-22, 4);
                });
        scene.after(
                34,
                () -> {
                    var moves = last(late[0], boss);
                    GiantMotion now = giants(boss).motion();
                    scene.check(moves.motion().move() == GiantMove.SWEEP, "Told on coming in");
                    scene.check(
                            now.age() - moves.motion().age() < 5 && moves.motion().age() > 20,
                            "In the middle of it: " + moves.motion().age());
                    // The same numbers give the same place.
                    GiantBody there =
                            new GiantBody(
                                    GiantMoves.at(
                                            moves.motion().later(now.age() - moves.motion().age()),
                                            0));
                    GiantBody here = new GiantBody(GiantMoves.at(now, 0));
                    scene.check(there.wrist[1].distance(here.wrist[1]) < 0.01, "The same place");
                    boss.discard();
                    scene.check(
                            heard(first, boss).getLast() instanceof GiantMessages.Gone,
                            "Told of her end");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 120)
    public void herGazeFollowsThePlayerAtRest(GameTestHelper helper) {
        Scene scene = new Scene(helper, 4028);
        ServerPlayer player = scene.player(-20, 0);
        Boss boss = giant(scene);
        scene.after(3, () -> giants(boss).rest(boss));
        scene.after(
                20,
                () -> {
                    GiantMotion told = last(player, boss).motion();
                    scene.check(told.yaw() < -8 && told.yaw() > -15, "Looks toward the player");
                    scene.move(player, scene.spot(20, 14));
                });
        scene.after(
                85,
                () -> {
                    GiantMotion told = last(player, boss).motion();
                    GiantMotion now = giants(boss).motion();
                    scene.check(told.yaw() < -20, "Turns farther east");
                    GiantBody seen = new GiantBody(GiantMoves.at(told, now.age() - told.age()));
                    GiantBody here = new GiantBody(GiantMoves.at(now, 0));
                    scene.check(seen.head.equals(here.head, 0.001F), "The same turn on both sides");
                    scene.end();
                });
    }

    private static GiantMessages.Moves last(ServerPlayer player, Boss boss) {
        return (GiantMessages.Moves)
                heard(player, boss).stream()
                        .filter(GiantMessages.Moves.class::isInstance)
                        .reduce((a, b) -> b)
                        .orElseThrow();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 100)
    public void nobodyIsPushedOffOrIntoAWall(GameTestHelper helper) {
        Scene scene = new Scene(helper, 4024);
        Vec3 middle = scene.spot(-EAST, -SOUTH);
        GiantMotion lying =
                GiantMotion.resting()
                        .then(GiantMove.SLAM, 0, GiantNumbers.get().lengths(GiantMove.SLAM), 0)
                        .later(blow() + 20);
        GiantBody body = new GiantBody(GiantMoves.at(lying, 0));
        scene.check(GiantPush.pushes(lying), "She pushes while she lies");
        Pig free = pig(scene, 0, 0);
        double before = free.getX();
        for (int i = 0; i < 80 && GiantPush.push(body, middle, free); i++) {
            scene.check(free.getX() < before, "Always toward the middle");
            before = free.getX();
        }
        // Not only stopped by something: really out of her.
        AABB out = free.getBoundingBox().move(middle.reverse());
        scene.check(
                !GiantReach.inside(body, 0, out, 1.5),
                "Still inside her after " + free.position().distanceTo(scene.spot(0, 0)));

        Pig walled = pig(scene, 0, 0);
        BlockPos.betweenClosed(
                        BlockPos.containing(scene.spot(-4, -8)),
                        BlockPos.containing(scene.spot(-3, 8)).above(4))
                .forEach(pos ->
                        scene.level.setBlockAndUpdate(pos, Blocks.BEDROCK.defaultBlockState()));
        for (int i = 0; i < 80; i++) {
            GiantPush.push(body, middle, walled);
        }
        AABB box = walled.getBoundingBox();
        scene.check(scene.level.noBlockCollision(walled, box), "Pushed into the wall");
        scene.check(walled.getX() > scene.spot(-3, 0).x, "Pushed through the wall");
        free.discard();
        walled.discard();
        scene.end();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void sheIsBackAfterARestart(GameTestHelper helper) {
        Scene scene = new Scene(helper, 4025);
        Boss boss = giant(scene);
        scene.after(
                10,
                () -> {
                    CompoundTag tag = boss.saveWithoutId(new CompoundTag());
                    Vec3 middle = giants(boss).middle();
                    boss.discard();
                    Boss again =
                            io.github.virtuouz.slop.bosses.entity.Bosses.type("celophane")
                                    .create(scene.level);
                    again.load(tag);
                    again.setUUID(java.util.UUID.randomUUID());
                    scene.level.addFreshEntity(again);
                    scene.keep(again);
                    scene.after(
                            16,
                            () -> {
                                scene.check(
                                        again.behavior() instanceof GiantBehavior, "Still a giant");
                                scene.check(
                                        giants(again).middle().equals(middle), "The same island");
                                scene.check(
                                        giants(again).motion().move() == GiantMove.IDLE,
                                        "She doesn't rise again");
                                scene.check(!again.isArriving(), "And can be hurt");
                                scene.end();
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 500)
    public void herDeathIsShownToItsEnd(GameTestHelper helper) {
        Scene scene = new Scene(helper, 4026);
        Boss boss = giant(scene);
        int sum = 0;
        for (int length : GiantNumbers.get().lengths(GiantMove.DEATH)) {
            sum += length;
        }
        int end = sum;
        scene.after(
                3,
                () -> {
                    giants(boss).rest(boss);
                    scene.check(giants(boss).perform(boss, GiantMove.DEATH, 0), "She dies");
                });
        scene.after(
                3 + end - 2,
                () -> {
                    scene.check(!boss.isRemoved(), "Gone too early");
                    scene.check(giants(boss).motion().move() == GiantMove.DEATH, "Shows her death");
                });
        scene.after(
                3 + end + 20,
                () -> {
                    scene.check(boss.isRemoved(), "Gone in the end");
                    scene.end();
                });
    }
}
