package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.called.CalledCreature;
import io.github.virtuouz.slop.bosses.called.CalledMob;
import io.github.virtuouz.slop.bosses.called.CalledPortal;
import io.github.virtuouz.slop.bosses.called.Calls;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.core.api.combat.Called;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What a boss calls into its fight. */
public final class CalledGameTest implements FabricGameTest {
    private static final int READY = Scene.ARRIVED + 10;

    private static final String CREEP = "'creatures': {'slop_bosses:placeholder_creep': ";
    private static final String QUICK = "'cast_seconds': 0, 'warn_seconds': 0.5, ";

    /** One that begins only when it is told to. */
    private static Boss boss(Scene scene, String settings) {
        return boss(scene, 0, 0, settings);
    }

    private static Boss boss(Scene scene, double x, double z, String settings) {
        Boss boss = scene.still("placeholder", x, z);
        TrialAttacks.give(
                boss,
                "{'phases': {'1': {'pause_seconds': 1}}, 'attacks': {'call': {'kind':"
                        + " 'slop_bosses:call', 'weight': 1, 'first_after_seconds': 600,"
                        + " 'settings': {"
                        + settings
                        + "}}}}");
        return boss;
    }

    private static void call(Scene scene, Boss boss) {
        String problem = boss.attacks().cast("call");
        scene.check(problem == null, "It doesn't call: " + problem);
    }

    private static Calls called(Boss boss) {
        return boss.followers().called();
    }

    private static List<CalledMob> all(Scene scene) {
        return scene.level.getEntitiesOfClass(CalledMob.class, new AABB(scene.floor).inflate(60));
    }

    private static ServerPlayer sturdy(Scene scene, double x, double z) {
        ServerPlayer player = scene.player(x, z);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        player.setHealth(1000);
        return player;
    }

    private static boolean strike(Scene scene, CalledMob one, ServerPlayer by, float amount) {
        one.invulnerableTime = 0;
        return one.hurt(scene.level.damageSources().playerAttack(by), amount);
    }

    /** Ignored, it overruns them. Destroyed, all of it ends. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 500)
    public void aPortalOutlivesItsAttackUntilItIsDestroyed(GameTestHelper helper) {
        Scene scene = new Scene(helper, 900);
        ServerPlayer player = sturdy(scene, 0, 10);
        Boss boss =
                boss(
                        scene,
                        QUICK
                                + CREEP
                                + "2}, 'nearest': 3, 'farthest': 5, 'portal': {'health': 20}, 'waves': {'seconds': 1,"
                                + " 'at_once': 5}");
        scene.after(READY, () -> call(scene, boss));
        scene.after(
                READY + 5,
                () -> {
                    scene.check(boss.attacks().running().isEmpty(), "The attack still goes on");
                    scene.near(called(boss).portals().size(), 1, 0, "Portals");
                    CalledPortal portal = called(boss).portals().getFirst();
                    scene.check(!strike(scene, portal, player, 5), "Hurt before it is open");
                    scene.check(called(boss).creatures().isEmpty(), "Creatures come too early");
                    scene.check(boss.attacks().cast("call") != null, "A second one opens");
                });
        for (int i = 20; i < 240; i++) {
            scene.after(
                    READY + i,
                    () ->
                            scene.check(
                                    called(boss).creatures().size() <= 5,
                                    "More than may live at once"));
        }
        scene.after(
                READY + 240,
                () -> {
                    scene.near(called(boss).creatures().size(), 5, 0, "Creatures");
                    // Several blows by now.
                    scene.check(player.getHealth() <= 1000 - 5 * 4, "They leave the player alone");
                    CalledPortal portal = called(boss).portals().getFirst();
                    scene.check(strike(scene, portal, player, 5), "A blow doesn't hurt it");
                    scene.near(portal.getHealth(), 15, 0.01, "Its health");
                    portal.invulnerableTime = 0;
                    Vec3 before = portal.position();
                    // From the player's side, as the boss may stand behind it, and with nobody in
                    // the way. Who comes out just now can't be hit yet.
                    called(boss).creatures().forEach(CalledCreature::discard);
                    Vec3 way = Vec3.directionFromRotation(0, portal.getYRot()).reverse();
                    Vec3 from = portal.getBoundingBox().getCenter().subtract(way.scale(3));
                    Arrow arrow =
                            new Arrow(
                                    scene.level,
                                    from.x,
                                    from.y,
                                    from.z,
                                    new ItemStack(Items.ARROW),
                                    null);
                    arrow.setOwner(player);
                    arrow.shoot(way.x, 0, way.z, 1.5F, 0);
                    scene.level.addFreshEntity(arrow);
                    helper.runAfterDelay(
                            10,
                            () -> {
                                scene.check(portal.getHealth() < 14, "An arrow doesn't hurt it");
                                scene.check(portal.position().equals(before), "It was moved");
                                strike(scene, portal, player, 100);
                                scene.check(called(boss).portals().isEmpty(), "It stands");
                            });
                });
        scene.after(
                READY + 300,
                () -> {
                    scene.check(all(scene).isEmpty(), "Something is left: " + all(scene));
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void neverMoreThanTheLimitWhateverTheFileSays(GameTestHelper helper) {
        Scene scene = new Scene(helper, 901);
        sturdy(scene, 0, 10);
        sturdy(scene, 4, 10);
        Boss boss =
                boss(
                        scene,
                        "'cast_seconds': 0, 'warn_seconds': 0, 'nearest': 3, 'from': 'ground',"
                                + " 'most_sources': 3, "
                                + CREEP
                                + "20}, 'waves': {'count': 3, 'seconds': 0.5, 'per_player': 50,"
                                + " 'at_once': 30}");
        for (int i = 0; i < 3; i++) {
            scene.after(READY + i * 3, () -> call(scene, boss));
        }
        for (int i = 1; i < 60; i++) {
            scene.after(
                    READY + i,
                    () ->
                            scene.check(
                                    called(boss).creatures().size() <= Calls.MOST,
                                    "More than the limit"));
        }
        scene.after(
                READY + 60,
                () -> {
                    scene.near(called(boss).creatures().size(), Calls.MOST, 0, "Creatures");
                    scene.end();
                });
    }

    /** Neither their boss nor each other, but others who stand there. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void theyHurtNobodyOfTheirSide(GameTestHelper helper) {
        Scene scene = new Scene(helper, 902);
        // Beside the boss, so that they burst there.
        ServerPlayer player = sturdy(scene, 2.5, 0);
        Boss boss =
                boss(
                        scene,
                        QUICK
                                + "'creatures': {'slop_bosses:placeholder_hopper': 2,"
                                + " 'slop_bosses:placeholder_creep': 2}, 'from': 'ground',"
                                + " 'nearest': 3, 'farthest': 5, 'waves': {'count': 1}");
        float[] health = new float[1];
        scene.after(
                READY,
                () -> {
                    health[0] = boss.getHealth();
                    call(scene, boss);
                });
        scene.after(
                READY + 14,
                () -> {
                    List<CalledCreature> four = called(boss).creatures();
                    scene.near(four.size(), 4, 0, "Creatures");
                    CalledCreature one = four.getFirst();
                    var source = scene.level.damageSources().mobAttack(one);
                    scene.check(!boss.hurt(source, 5), "It hurts its boss");
                    scene.check(!four.get(1).hurt(source, 5), "It hurts another");
                    source = scene.level.damageSources().mobAttack(boss);
                    scene.check(!one.hurt(source, 5), "The boss hurts it");
                    scene.check(one.isAlliedTo(boss) && one.isAlliedTo(four.get(1)), "No allies");
                });
        scene.after(
                READY + 200,
                () -> {
                    scene.near(called(boss).creatures().size(), 2, 0, "Those that don't burst");
                    scene.check(player.getHealth() <= 1000 - 8, "The burst missed the player");
                    scene.near(boss.getHealth(), health[0], 0.01, "The boss's health");
                    scene.end();
                });
    }

    /** Dead, removed, unloaded, given up or gone to its next life. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void nothingIsLeftWhenTheFightEnds(GameTestHelper helper) {
        Scene scene = new Scene(helper, 903);
        ServerPlayer player = sturdy(scene, 0, 0);
        String settings =
                "'cast_seconds': 0, 'warn_seconds': 0, 'nearest': 3, 'farthest': 6, "
                        + CREEP
                        + "3}, 'waves': {'seconds': 1}";
        Boss dies = boss(scene, -14, -14, settings);
        Boss removed = boss(scene, 14, -14, settings);
        Boss unloaded = boss(scene, -14, 14, settings);
        Boss givesUp = boss(scene, 14, 14, settings);
        Boss changes = boss(scene, 0, 16, settings);
        Boss stays = boss(scene, 0, -16, settings + ", 'stays_in_next_life': true");
        List<Boss> bosses = List.of(dies, removed, unloaded, givesUp, changes, stays);
        scene.after(READY, () -> bosses.forEach(boss -> call(scene, boss)));
        scene.after(
                READY + 30,
                () -> {
                    for (Boss boss : bosses) {
                        scene.check(!called(boss).creatures().isEmpty(), "None came");
                        for (CalledMob one : called(boss).creatures()) {
                            scene.check(!one.shouldBeSaved(), "It would be saved");
                        }
                    }
                    scene.hit(dies, player, 1_000_000);
                    removed.discard();
                    // As the game does with what is in an unloaded chunk.
                    unloaded.setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK);
                    givesUp.followers().reset();
                    called(changes).nextLife();
                    called(stays).nextLife();
                });
        scene.after(
                READY + 60,
                () -> {
                    for (CalledMob one : all(scene)) {
                        scene.check(one.boss() == stays, "Left of a fight that is over: " + one);
                    }
                    scene.check(called(stays).creatures().size() >= 3, "Those that stay are gone");
                    scene.near(called(stays).portals().size(), 1, 0, "The portal that stays");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void theySpreadOverThePlayers(GameTestHelper helper) {
        Scene scene = new Scene(helper, 904);
        // All come out near the first.
        ServerPlayer near = sturdy(scene, 0, 5);
        ServerPlayer far = sturdy(scene, 0, 18);
        Boss boss =
                boss(
                        scene,
                        QUICK
                                + "'from': 'ground', 'nearest': 2, 'farthest': 6, "
                                + CREEP
                                + "6}, 'waves': {'count': 1, 'per_player': 0}");
        scene.after(READY, () -> call(scene, boss));
        scene.after(
                READY + 40,
                () -> {
                    scene.near(after(boss, near), 3, 0, "After the near one");
                    scene.near(after(boss, far), 3, 0, "After the far one");
                    scene.leave(far);
                });
        scene.after(
                READY + 60,
                () -> {
                    scene.near(after(boss, near), 6, 0, "After the only one");
                    scene.end();
                });
    }

    private static long after(Boss boss, ServerPlayer player) {
        return called(boss).creatures().stream().filter(one -> one.prey() == player).count();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 500)
    public void leechesHoldOnUntilTheyAreShakenOff(GameTestHelper helper) {
        Scene scene = new Scene(helper, 905);
        ServerPlayer player = sturdy(scene, 0, 10);
        Boss boss =
                boss(
                        scene,
                        QUICK
                                + "'from': 'ground', 'nearest': 3, 'farthest': 6,"
                                + " 'creatures': {'slop_bosses:placeholder_leech': 5},"
                                + " 'waves': {'count': 1}");
        scene.after(READY, () -> call(scene, boss));
        scene.after(
                READY + 90,
                () -> {
                    scene.near(holding(boss), 3, 0, "As many hold on as may");
                    var slow = player.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
                    scene.check(slow != null && slow.getAmplifier() == 2, "Slowed by three");
                    // These players' effects don't run out, as no game is connected.
                    scene.check(slow != null && slow.getDuration() <= 10, "Slow for too long");
                    scene.check(player.getHealth() < 1000, "They don't wound");
                    scene.move(player, scene.spot(0, -18));
                });
        scene.after(
                READY + 92,
                () -> {
                    scene.near(holding(boss), 0, 0, "Still hold on");
                    scene.end();
                });
    }

    private static long holding(Boss boss) {
        return called(boss).creatures().stream()
                .filter(one -> one.stage() == CalledCreature.HOLDS)
                .count();
    }

    /** Nothing that waits for a kill hears of it. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void theyLeaveNothingToFarm(GameTestHelper helper) {
        Scene scene = new Scene(helper, 906);
        ServerPlayer player = sturdy(scene, 0, 8);
        Boss boss =
                boss(
                        scene,
                        "'cast_seconds': 0, 'warn_seconds': 1, 'from': 'around_players',"
                                + " 'nearest': 3, 'farthest': 5, "
                                + CREEP
                                + "3}, 'waves': {'count': 1}");
        AtomicInteger deaths = new AtomicInteger();
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof CalledMob one && one.boss() == boss) {
                deaths.incrementAndGet();
            }
        });
        scene.after(READY, () -> call(scene, boss));
        scene.after(
                READY + 5,
                () -> {
                    CalledCreature one = called(boss).creatures().getFirst();
                    scene.near(one.stage(), CalledMob.COMES, 0, "It shows where it comes out");
                    scene.check(!one.isPickable(), "It can be hit before it is there");
                    scene.check(!strike(scene, one, player, 100), "It was hurt");
                    scene.near(one.distanceTo(player), 4, 1.1, "How far it comes out");
                });
        scene.after(
                READY + 25,
                () -> {
                    scene.near(called(boss).creatures().size(), 3, 0, "Creatures");
                    for (CalledCreature one : called(boss).creatures()) {
                        scene.check(Called.is(one), "Other mods don't know it");
                        scene.check(strike(scene, one, player, 100), "It wasn't hurt");
                        scene.check(one.isAlive() && one.isGoing(), "It died");
                    }
                    scene.check(
                            boss.fight().participants().contains(player.getUUID()),
                            "Whoever strikes them isn't in the fight");
                });
        scene.after(
                READY + 45,
                () -> {
                    scene.check(all(scene).isEmpty(), "They are still there");
                    AABB around = new AABB(scene.floor).inflate(24);
                    scene.check(
                            scene.level.getEntitiesOfClass(ItemEntity.class, around).isEmpty()
                                    && scene.level
                                            .getEntitiesOfClass(ExperienceOrb.class, around)
                                            .isEmpty(),
                            "They leave something");
                    scene.near(deaths.get(), 0, 0, "Deaths");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void theyGiveUpAndAMissingOneIsntCalled(GameTestHelper helper) {
        Scene scene = new Scene(helper, 907);
        sturdy(scene, 0, 18);
        String from =
                QUICK + "'from': 'ground', 'nearest': 3, 'farthest': 5, 'waves': {'count': 1}, ";
        Boss boss = boss(scene, from + "'creatures': {'slop_bosses_test:lame': 2}");
        Boss other = boss(scene, 10, -10, from + "'creatures': {'slop_bosses_test:nobody': 2}");
        scene.after(
                READY,
                () -> {
                    call(scene, boss);
                    scene.check(other.attacks().cast("call") != null, "It calls nobody");
                });
        scene.after(
                READY + 40, () -> scene.near(called(boss).creatures().size(), 2, 0, "Creatures"));
        scene.after(
                READY + 75,
                () -> {
                    scene.check(all(scene).isEmpty(), "They never give up");
                    scene.end();
                });
    }

    /** A wall is no way out: each gets around or over it. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 700)
    public void eachWayOfMovingGetsPastAWall(GameTestHelper helper) {
        Scene scene = new Scene(helper, 908);
        ServerPlayer player = sturdy(scene, 0, 12);
        for (int x = -3; x <= 3; x++) {
            for (int y = 1; y <= 2; y++) {
                scene.level.setBlockAndUpdate(
                        scene.floor.offset(x, y, 7), Blocks.STONE.defaultBlockState());
            }
        }
        Boss boss =
                boss(
                        scene,
                        QUICK
                                + "'from': 'ground', 'nearest': 3, 'farthest': 4, 'creatures': {"
                                + "'slop_bosses:placeholder_creep': 1,"
                                + " 'slop_bosses:placeholder_hopper': 1,"
                                + " 'slop_bosses:placeholder_leech': 1}, 'waves': {'count': 1}");
        scene.after(READY, () -> call(scene, boss));
        List<CalledCreature> three = new ArrayList<>();
        scene.after(READY + 15, () -> three.addAll(called(boss).creatures()));
        scene.after(
                READY + 400,
                () -> {
                    for (CalledCreature one : three) {
                        // The hopper has burst, and is where it did that.
                        scene.check(
                                one.distanceTo(player) < 5,
                                one.getName().getString() + " is " + one.distanceTo(player));
                    }
                    scene.end();
                });
    }
}
