package io.github.virtuouz.slop.combat.test;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.End;
import io.github.virtuouz.slop.combat.impl.move.Fighter;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.core.api.combat.HitShare;
import io.github.virtuouz.slop.core.api.combat.MoveDriver;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistrySynchronization;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** A made-up move from its file to the hit, done by a husk that looks south. */
public final class MoveGameTest implements FabricGameTest {
    private static final ResourceLocation CROSS = ResourceLocation.parse("slop_combat_test:cross");
    private static final Vec3 HUSK = new Vec3(3.5, 2, 1.5);
    private static final Vec3 NEAR = new Vec3(3.5, 2, 2.9);

    /** Writes down what the engine tells it, and does 4 damage. */
    private static final class Doer implements MoveDriver.Doer {
        final Mob mob;
        final Entity victim;
        final List<String> strikes = new ArrayList<>();
        final List<Boolean> ends = new ArrayList<>();
        final List<String> told = new ArrayList<>();
        final long start;

        Doer(Mob mob, Entity victim) {
            this.mob = mob;
            this.victim = victim;
            start = now();
        }

        long now() {
            return mob.getServer().getTickCount();
        }

        @Override
        public boolean mayHit(Entity target) {
            return target == victim;
        }

        @Override
        public boolean strike(MoveDriver.Strike strike) {
            strikes.add(strike.blow() + " " + (now() - start));
            strike.victim().invulnerableTime = 0;
            return strike.victim()
                    .hurt(mob.damageSources().mobAttack(mob), (float) (4 * strike.damage()));
        }

        @Override
        public void begins(String node) {
            told.add(node + " " + (now() - start));
        }

        @Override
        public void strikes(String blow) {
            told.add(blow + " " + (now() - start));
        }

        @Override
        public void over(boolean finished) {
            ends.add(finished);
        }
    }

    private static Mob mob(GameTestHelper helper, EntityType<? extends Mob> type, Vec3 at) {
        Mob mob = helper.spawnWithNoFreeWill(type, at);
        mob.setNoAi(true);
        mob.setYRot(0);
        mob.setXRot(0);
        return mob;
    }

    private static Doer start(GameTestHelper helper, Vec3 victim) {
        Mob husk = mob(helper, EntityType.HUSK, HUSK);
        husk.setLeftHanded(false);
        Doer doer = new Doer(husk, mob(helper, EntityType.COW, victim));
        helper.assertTrue(MoveDriver.start(husk, CROSS, 1, doer), "The move didn't start");
        return doer;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void eachHandStrikesOnceAtItsTick(GameTestHelper helper) {
        Doer doer = start(helper, NEAR);
        Mob cow = (Mob) doer.victim;
        helper.assertTrue(MoveDriver.busy(doer.mob), "It should be busy");
        helper.assertFalse(
                MoveDriver.start(doer.mob, CROSS, 1, doer), "Two moves at the same time");
        helper.runAfterDelay(
                25,
                () -> {
                    helper.assertTrue(
                            doer.strikes.equals(List.of("a 3", "b 9")), "Struck: " + doer.strikes);
                    float lost = cow.getMaxHealth() - cow.getHealth();
                    helper.assertTrue(lost == 6, "The cow lost " + lost);
                    helper.assertTrue(doer.ends.equals(List.of(true)), "Ends: " + doer.ends);
                    helper.assertTrue(
                            doer.told.equals(List.of("cross 0", "a 3", "b 9")),
                            "Told: " + doer.told);
                    helper.assertFalse(MoveDriver.busy(doer.mob), "It should be done");
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aBlockInBetweenStopsBothBlows(GameTestHelper helper) {
        for (int x = 1; x <= 5; x++) {
            for (int y = 2; y <= 5; y++) {
                helper.setBlock(new BlockPos(x, y, 2), Blocks.GLASS_PANE);
            }
        }
        Doer doer = start(helper, new Vec3(3.5, 2, 3.05));
        helper.runAfterDelay(
                25,
                () -> {
                    helper.assertTrue(doer.strikes.isEmpty(), "Struck: " + doer.strikes);
                    helper.assertTrue(doer.ends.equals(List.of(true)), "Ends: " + doer.ends);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void nobodyIsStruckBeyondTheBlade(GameTestHelper helper) {
        Doer doer = start(helper, new Vec3(3.5, 2, 4.2));
        helper.runAfterDelay(
                25,
                () -> {
                    helper.assertTrue(doer.strikes.isEmpty(), "Struck: " + doer.strikes);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aStoppedMoveStrikesNoMore(GameTestHelper helper) {
        Doer doer = start(helper, NEAR);
        helper.runAfterDelay(6, () -> MoveDriver.stop(doer.mob));
        helper.runAfterDelay(
                15,
                () -> {
                    helper.assertTrue(
                            doer.strikes.equals(List.of("a 3")), "Struck: " + doer.strikes);
                    helper.assertTrue(doer.ends.equals(List.of(false)), "Ends: " + doer.ends);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void wrongFilesAreReportedByNameAndNeverStart(GameTestHelper helper) {
        List<String> problems = MoveData.problems(helper.getLevel().registryAccess());
        String folder = "data/slop_combat_test/slop_combat/graph/";
        helper.assertTrue(problems.size() == 2, "Problems: " + problems);
        for (String expected :
                List.of(
                        folder + "broken.json is skipped: ways: there is no node cut",
                        folder
                                + "pathless.json is skipped: nodes: cut: clip: there is no path"
                                + " slop_combat_test:nowhere")) {
            helper.assertTrue(problems.contains(expected), "Problems: " + problems);
        }
        Mob husk = mob(helper, EntityType.HUSK, HUSK);
        for (String id : List.of("broken", "pathless", "missing")) {
            helper.assertFalse(
                    MoveDriver.start(
                            husk,
                            ResourceLocation.fromNamespaceAndPath("slop_combat_test", id),
                            1,
                            new Doer(husk, husk)),
                    id + " started");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void playersAreSentMovesAndPaths(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        Map<ResourceKey<?>, Set<ResourceLocation>> sent = new HashMap<>();
        RegistrySynchronization.packRegistries(
                registries.createSerializationContext(NbtOps.INSTANCE),
                registries,
                Set.of(),
                (key, entries) ->
                        sent.put(
                                key,
                                entries.stream()
                                        .filter(entry -> entry.data().isPresent())
                                        .map(RegistrySynchronization.PackedRegistryEntry::id)
                                        .collect(java.util.stream.Collectors.toSet())));
        helper.assertTrue(
                sent.getOrDefault(MoveData.GRAPHS, Set.of()).contains(CROSS), "No moves sent");
        helper.assertTrue(
                sent.getOrDefault(MoveData.PATHS, Set.of()).contains(CROSS), "No paths sent");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aHitsShareLastsOnlyForTheHit(GameTestHelper helper) {
        Mob husk = mob(helper, EntityType.HUSK, HUSK);
        Mob other = mob(helper, EntityType.COW, NEAR);
        List<Double> shares = new ArrayList<>();
        HitShare.during(
                husk,
                0.5,
                () -> {
                    shares.add(HitShare.of(husk));
                    shares.add(HitShare.of(other));
                    HitShare.during(other, 0.25, () -> shares.add(HitShare.of(other)));
                    shares.add(HitShare.of(husk));
                });
        shares.add(HitShare.of(husk));
        helper.assertTrue(shares.equals(List.of(0.5, 1.0, 0.25, 0.5, 1.0)), "Shares: " + shares);
        helper.succeed();
    }

    /** The victim is more than two blocks from where the husk stands before and after. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void whoIsPutElsewhereStrikesNobodyInBetween(GameTestHelper helper) {
        Mob husk = mob(helper, EntityType.HUSK, new Vec3(0.8, 2, 1.5));
        husk.setLeftHanded(false);
        Mob between = mob(helper, EntityType.COW, new Vec3(3.75, 2, 2.4));
        Mob there = mob(helper, EntityType.COW, new Vec3(6.7, 2, 2.9));
        List<String> struck = new ArrayList<>();
        List<Boolean> ends = new ArrayList<>();
        MoveDriver.Doer doer =
                new MoveDriver.Doer() {
                    @Override
                    public boolean mayHit(Entity target) {
                        return target == between || target == there;
                    }

                    @Override
                    public boolean strike(MoveDriver.Strike strike) {
                        struck.add(
                                strike.blow() + (strike.victim() == there ? " there" : " between"));
                        return true;
                    }

                    @Override
                    public void over(boolean finished) {
                        ends.add(finished);
                    }
                };
        helper.assertTrue(MoveDriver.start(husk, CROSS, 1, doer), "The move didn't start");
        // In the very tick in which the first blow strikes.
        helper.runAfterDelay(3, () -> husk.teleportTo(husk.getX() + 5.9, husk.getY(), husk.getZ()));
        helper.runAfterDelay(
                25,
                () -> {
                    helper.assertTrue(
                            struck.equals(List.of("a there", "b there")), "Struck: " + struck);
                    helper.assertTrue(ends.equals(List.of(true)), "Ends: " + ends);
                    helper.succeed();
                });
    }

    private static ServerPlayer player(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(UUID.randomUUID(), "move-test"), false);
        ServerPlayer player =
                new ServerPlayer(
                        level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        Vec3 spot = helper.absoluteVec(HUSK);
        player.teleportTo(level, spot.x, spot.y, spot.z, 0, 0);
        return player;
    }

    private record Bystander(ServerPlayer body, List<End> ends, List<Run> runs) implements Fighter {
        @Override
        public boolean able(Run run) {
            return true;
        }

        @Override
        public boolean aims(Entity target) {
            return false;
        }

        @Override
        public boolean strike(Run run, Graph.Blow blow, Contact contact, Entity victim) {
            return false;
        }

        @Override
        public void over(Run run, End end) {
            runs.add(run);
            ends.add(end);
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void anotherDimensionEndsAMoveAndAnEndedOneCanGoOn(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Bystander fighter = new Bystander(player, new ArrayList<>(), new ArrayList<>());
        Ask ask = new Ask(CROSS, 1, 1, 1, false, Set.of(), Steering.NONE);
        Run first = Engine.start(fighter, 4, ask).orElseThrow();
        helper.runAfterDelay(
                23,
                () -> {
                    helper.assertTrue(fighter.ends.equals(List.of(End.DONE)), "" + fighter.ends);
                    Run last = fighter.runs.getFirst();
                    Run next = last.linked("cross", Steering.NONE, last.end() + 3);
                    helper.assertTrue(next.action() == first.action() + 1, "" + next.action());
                    helper.assertTrue(Engine.start(fighter, next), "It didn't go on");
                    helper.assertFalse(Engine.start(fighter, next), "Two at the same time");
                });
        helper.runAfterDelay(
                26,
                () -> {
                    ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
                    player.teleportTo(nether, 0, 100, 0, 0, 0);
                });
        helper.runAfterDelay(
                28,
                () -> {
                    List<End> ends = List.copyOf(fighter.ends);
                    player.connection.disconnect(net.minecraft.network.chat.Component.empty());
                    helper.assertTrue(ends.equals(List.of(End.DONE, End.STOPPED)), "Ends: " + ends);
                    helper.succeed();
                });
    }

    private static Doer hop(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
        Mob husk = mob(helper, EntityType.HUSK, HUSK);
        husk.setLeftHanded(false);
        husk.setOnGround(true);
        return new Doer(husk, husk);
    }

    private static void hops(
            GameTestHelper helper, Doer doer, String told, double from, double to) {
        ResourceLocation hop = ResourceLocation.parse("slop_combat_test:hop");
        helper.assertTrue(MoveDriver.start(doer.mob, hop, 1, doer), "The move didn't start");
        helper.runAfterDelay(
                14,
                () -> {
                    helper.assertTrue(
                            doer.told.getFirst().equals(told + " 0"), "Told: " + doer.told);
                    double z = helper.relativeVec(doer.mob.position()).z - HUSK.z;
                    helper.assertTrue(z > from && z < to, "It went " + z);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aLeapWithRoomGoesAllTheWay(GameTestHelper helper) {
        hops(helper, hop(helper), "hop", 2.4, 2.6);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aLowCeilingKeepsItOnTheGround(GameTestHelper helper) {
        Doer doer = hop(helper);
        helper.setBlock(new BlockPos(3, 4, 3), Blocks.STONE);
        hops(helper, doer, "stay", -0.1, 0.1);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aLeapEndsBeforeLava(GameTestHelper helper) {
        Doer doer = hop(helper);
        lava(helper, 0, 7, 3, 6);
        // The stone ends 1.5 blocks ahead, and the body may stand on its very edge.
        hops(helper, doer, "hop", 0.9, 1.8);
    }

    private static void lava(GameTestHelper helper, int x0, int x1, int z0, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
                helper.setBlock(new BlockPos(x, 1, z), Blocks.LAVA);
            }
        }
    }

    /** The turning is over by then, and the take-off is still to come. */
    private static void looksWestBeforeTheLaunch(GameTestHelper helper, Doer doer) {
        helper.runAfterDelay(2, () -> doer.mob.setYRot(90));
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aLeapLooksWhereItGoesAndNotWhereTheHeadTurned(GameTestHelper helper) {
        Doer doer = hop(helper);
        lava(helper, 0, 7, 3, 6);
        looksWestBeforeTheLaunch(helper, doer);
        hops(helper, doer, "hop", 0.9, 1.8);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void lavaWhereOnlyTheHeadTurnedShortensNoLeap(GameTestHelper helper) {
        Doer doer = hop(helper);
        lava(helper, 0, 1, 0, 6);
        looksWestBeforeTheLaunch(helper, doer);
        hops(helper, doer, "hop", 2.4, 2.6);
    }
}
