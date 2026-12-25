package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.bosses.follower.Follower;
import io.github.virtuouz.slop.bosses.follower.FollowerConfig;
import io.github.virtuouz.slop.bosses.follower.FollowerSettings;
import io.github.virtuouz.slop.bosses.follower.Followers;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The followers of the placeholder boss: a guard that stays dead and a shade that comes back. */
public final class FollowerGameTest implements FabricGameTest {
    private static final String GUARD = "placeholder_guard";
    private static final String SHADE = "placeholder_shade";

    /** All there are in the scene, whoever claims them. */
    private static List<Follower> there(Scene scene) {
        return scene.level.getEntitiesOfClass(Follower.class, new AABB(scene.floor).inflate(40));
    }

    private static Follower one(Scene scene, String kind) {
        List<Follower> found =
                there(scene).stream().filter(f -> f.kind().name().equals(kind)).toList();
        scene.check(found.size() == 1, "One " + kind + ": " + found.size());
        return found.get(0);
    }

    private static void strike(Scene scene, Follower follower, ServerPlayer player, float amount) {
        follower.invulnerableTime = 0;
        follower.hurt(scene.level.damageSources().playerAttack(player), amount);
    }

    private static void noLoot(Scene scene) {
        AABB here = new AABB(scene.floor).inflate(30);
        scene.check(scene.level.getEntitiesOfClass(ItemEntity.class, here).isEmpty(), "No drops");
        scene.check(
                scene.level.getEntitiesOfClass(ExperienceOrb.class, here).isEmpty(),
                "No experience");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void theyArriveWithTheBossAndAreDefeatedOnTheirOwn(GameTestHelper helper) {
        Scene scene = new Scene(helper, 100);
        ServerPlayer player = scene.player(0, 12);
        Boss boss = scene.still("placeholder", 0, 0);
        double[] health = new double[1];
        scene.after(
                5,
                () -> {
                    Follower guard = one(scene, GUARD);
                    one(scene, SHADE);
                    scene.check(guard.isShielded(), "Arriving");
                    strike(scene, guard, player, 100);
                    scene.check(!guard.isDown(), "Nothing hurts one that arrives");
                });
        scene.after(
                Scene.ARRIVED,
                () -> {
                    health[0] = boss.getHealth();
                    Follower guard = one(scene, GUARD);
                    strike(scene, guard, player, 10);
                    scene.near(guard.getHealth(), 20, 0.01, "Its own health");
                    scene.check(boss.fight().engaged(), "Whoever hits it is in the fight");
                    strike(scene, guard, player, 100);
                    strike(scene, one(scene, SHADE), player, 100);
                    scene.check(guard.isDown() && !guard.isRemoved(), "Its remains stay");
                    scene.check(!guard.isPickable(), "Blows go past them");
                    scene.near(boss.getHealth(), health[0], 0.01, "The boss's health");
                    scene.check(boss.followers().up() == 0, "Both down");
                });
        scene.after(
                Scene.ARRIVED + 30,
                () -> {
                    noLoot(scene);
                    List<Follower> left = there(scene);
                    scene.check(
                            left.size() == 1 && left.get(0).kind().name().equals(GUARD),
                            "The shade is gone: " + left.size());
                });
        // The shade comes back after 8 seconds, the guard never by itself.
        scene.after(
                Scene.ARRIVED + 200,
                () -> {
                    Follower shade = one(scene, SHADE);
                    scene.check(!shade.isDown(), "Back");
                    scene.check(!shade.animation().equals("revive"), "It arrives anew");
                    scene.near(shade.getHealth(), 20, 0.01, "Whole");
                    scene.check(one(scene, GUARD).isDown(), "The guard stays down");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 500)
    public void theBossRevivesAndDamageBreaksItOff(GameTestHelper helper) {
        Scene scene = new Scene(helper, 101);
        ServerPlayer player = scene.player(0, 12);
        Boss boss = scene.still("placeholder", 0, 0);
        Followers followers = boss.followers();
        scene.after(
                Scene.ARRIVED,
                () -> {
                    scene.check(!followers.revive(), "Nobody is dead");
                    strike(scene, one(scene, GUARD), player, 100);
                    scene.check(followers.revive(), "Starts");
                    scene.check(!followers.revive(), "Only once");
                    scene.check(
                            followers.reviving().equals(List.of(one(scene, GUARD))),
                            "For the guard");
                });
        // A twentieth of its 200 health is what it takes.
        scene.after(Scene.ARRIVED + 10, () -> scene.hit(boss, player, 6));
        scene.after(
                Scene.ARRIVED + 12,
                () -> {
                    scene.check(followers.isReviving(), "Not enough yet");
                    scene.hit(boss, player, 6);
                    scene.check(!followers.isReviving(), "Broken off");
                    scene.check(!followers.revive(), "Not again at once");
                });
        scene.after(
                Scene.ARRIVED + 70, () -> scene.check(one(scene, GUARD).isDown(), "Still down"));
        // Ten seconds' pause, then three to revive.
        scene.after(
                Scene.ARRIVED + 220,
                () -> scene.check(followers.revive(), "Again after the pause"));
        scene.after(
                Scene.ARRIVED + 285,
                () -> {
                    Follower guard = one(scene, GUARD);
                    scene.check(!guard.isDown(), "Up again");
                    scene.near(guard.getHealth(), 15, 0.01, "With half its health");
                    scene.check(guard.isShielded(), "Safe while it rises");
                    scene.check(guard.animation().equals("revive"), "Gets up");
                });
        scene.after(
                Scene.ARRIVED + 310,
                () -> {
                    scene.check(!one(scene, GUARD).isShielded(), "Risen");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 300)
    public void allTheDeadAreRevivedAtOnce(GameTestHelper helper) {
        Scene scene = new Scene(helper, 111);
        ServerPlayer player = scene.player(0, 18);
        Boss broken = scene.still("placeholder", -12, 0);
        Boss[] restarted = {scene.still("placeholder", 8, 0)};
        three(broken);
        three(restarted[0]);
        scene.after(
                Scene.ARRIVED,
                () -> {
                    for (Boss boss : List.of(broken, restarted[0])) {
                        Followers followers = boss.followers();
                        scene.check(followers.count() == 4, "Three guards and a shade");
                        for (int number = 1; number <= 3; number++) {
                            scene.check(followers.defeat(number), "Defeated");
                        }
                        scene.check(followers.reviveAll(), "Starts");
                        scene.check(followers.reviving().size() == 3, "For all three");
                    }
                });
        scene.after(
                Scene.ARRIVED + 20,
                () -> {
                    scene.hit(broken, player, 20);
                    scene.check(!broken.followers().isReviving(), "Broken off");
                    reload(scene, restarted);
                });
        scene.after(
                Scene.ARRIVED + 23,
                () -> scene.check(restarted[0].followers().reviving().size() == 3, "Goes on"));
        scene.after(
                Scene.ARRIVED + 75,
                () -> {
                    scene.check(broken.followers().up() == 1, "None got up");
                    scene.check(restarted[0].followers().up() == 4, "All got up");
                    List<Follower> guards =
                            restarted[0].followers().all().stream()
                                    .filter(f -> f.kind().name().equals(GUARD))
                                    .toList();
                    scene.check(guards.size() == 3, "Three: " + guards.size());
                    guards.forEach(f -> scene.near(f.getHealth(), 15, 0.01, "Half health"));
                    scene.end();
                });
    }

    private static void three(Boss boss) {
        FollowerConfig usual = FollowerConfig.DEFAULT;
        boss.followers()
                .setConfig(
                        new FollowerConfig(
                                usual.placeholder(),
                                new FollowerSettings(3, 30, 25, 0.5, 10),
                                usual.placeholderShade(),
                                usual.morwenna(),
                                usual.nunEmber(),
                                usual.nunChain(),
                                usual.nunVeil()));
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void anUnknownSavedStateDoesNoHarm(GameTestHelper helper) {
        Scene scene = new Scene(helper, 112);
        Boss boss = scene.still("placeholder", 0, 0);
        Boss[] back = new Boss[1];
        scene.after(
                Scene.ARRIVED,
                () -> {
                    boss.followers().defeat(1);
                    CompoundTag saved = new CompoundTag();
                    boss.saveWithoutId(saved);
                    boss.discard();
                    saved.getCompound("slop_boss")
                            .getCompound("followers")
                            .getList("slots", Tag.TAG_COMPOUND)
                            .getCompound(0)
                            .putString("state", "NAPPING");
                    back[0] = Bosses.type("placeholder").create(scene.level);
                    back[0].load(saved);
                    back[0].setNoAi(true);
                    scene.level.addFreshEntity(back[0]);
                    scene.keep(back[0]);
                });
        scene.after(
                Scene.ARRIVED + 3,
                () -> {
                    scene.check(back[0].followers().up() == 2, "Both up");
                    scene.near(one(scene, GUARD).getHealth(), 30, 0.01, "Whole");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 300)
    public void theyFallWithTheBoss(GameTestHelper helper) {
        Scene scene = new Scene(helper, 102);
        ServerPlayer player = scene.player(0, 12);
        Boss boss = scene.still("placeholder", 0, 0);
        // The other boss has one down and one away when it dies.
        Boss other = scene.still("placeholder", 14, -14);
        scene.after(
                Scene.ARRIVED,
                () -> {
                    other.followers().defeat(1);
                    other.followers().defeat(2);
                    other.followers().revive();
                });
        scene.after(
                Scene.ARRIVED + 30,
                () -> {
                    scene.hit(boss, player, 1_000_000);
                    scene.hit(other, player, 1_000_000);
                    scene.check(
                            boss.followers().up() == 0 && other.followers().up() == 0, "All fall");
                    scene.check(!other.followers().isReviving(), "Reviving ends");
                    scene.check(there(scene).stream().allMatch(Follower::isDown), "Remains");
                });
        scene.after(
                Scene.ARRIVED + 100,
                () -> {
                    scene.check(boss.isRemoved() && other.isRemoved(), "The bodies are gone");
                    scene.check(there(scene).isEmpty(), "And they with them: " + there(scene));
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void theyGoWhenTheBossIsRemovedOrUnloaded(GameTestHelper helper) {
        Scene scene = new Scene(helper, 103);
        Boss boss = scene.still("placeholder", -8, 0);
        Boss other = scene.still("placeholder", 8, 0);
        scene.after(
                Scene.ARRIVED,
                () -> {
                    scene.check(there(scene).size() == 4, "Two each");
                    scene.check(
                            there(scene).stream().noneMatch(f -> f.getType().canSerialize()),
                            "Never saved by themselves");
                    boss.discard();
                    // As the game does with what is in an unloaded chunk.
                    other.setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK);
                });
        scene.after(
                Scene.ARRIVED + 3,
                () -> {
                    scene.check(there(scene).isEmpty(), "All gone: " + there(scene));
                    scene.end();
                });
    }

    /** What a restart must keep, in each state. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 600)
    public void everyStateGoesOnAfterARestart(GameTestHelper helper) {
        Scene scene = new Scene(helper, 104);
        ServerPlayer player = scene.player(0, 12);
        Boss[] boss = {scene.still("placeholder", 0, 0)};
        // Up: hurt and named.
        scene.after(
                Scene.ARRIVED,
                () -> {
                    Follower guard = one(scene, GUARD);
                    strike(scene, guard, player, 10);
                    guard.setCustomName(Component.literal("Bert"));
                });
        scene.after(Scene.ARRIVED + 2, () -> restart(scene, boss));
        scene.after(
                Scene.ARRIVED + 5,
                () -> {
                    scene.check(there(scene).size() == 2, "Two: " + there(scene).size());
                    Follower guard = one(scene, GUARD);
                    scene.near(guard.getHealth(), 20, 0.01, "Health");
                    scene.check(guard.getName().getString().equals("Bert"), "Name");
                    // Down and away.
                    strike(scene, guard, player, 100);
                    strike(scene, one(scene, SHADE), player, 100);
                });
        scene.after(Scene.ARRIVED + 45, () -> restart(scene, boss));
        scene.after(
                Scene.ARRIVED + 48,
                () -> {
                    scene.check(there(scene).size() == 1, "Only the remains");
                    scene.check(one(scene, GUARD).isDown(), "Still down");
                    scene.check(boss[0].followers().count() == 2, "Both are known");
                    // Reviving.
                    scene.check(boss[0].followers().revive(), "Starts");
                });
        scene.after(Scene.ARRIVED + 68, () -> restart(scene, boss));
        scene.after(
                Scene.ARRIVED + 71,
                () -> {
                    scene.check(boss[0].followers().isReviving(), "Goes on");
                    scene.check(there(scene).size() == 1, "Only the remains");
                });
        // 40 of the 60 ticks were left: it rises, and the restart comes then.
        scene.after(Scene.ARRIVED + 115, () -> restart(scene, boss));
        scene.after(
                Scene.ARRIVED + 118,
                () -> {
                    Follower guard = one(scene, GUARD);
                    scene.check(!guard.isDown() && guard.isShielded(), "Still rising");
                    scene.near(guard.getHealth(), 15, 0.01, "Health after reviving");
                });
        // The shade was gone for 160 ticks at most, however often the boss was loaded anew.
        scene.after(
                Scene.ARRIVED + 220,
                () -> {
                    scene.check(there(scene).size() == 2, "Both: " + there(scene).size());
                    scene.check(!one(scene, SHADE).isDown(), "The shade is back");
                    scene.hit(boss[0], player, 1_000_000);
                });
        // While the boss dies.
        scene.after(Scene.ARRIVED + 225, () -> restart(scene, boss));
        scene.after(
                Scene.ARRIVED + 228,
                () -> {
                    scene.check(boss[0].followers().up() == 0, "Down for good");
                    scene.check(there(scene).size() == 2, "Remains: " + there(scene).size());
                });
        scene.after(
                Scene.ARRIVED + 300,
                () -> {
                    scene.check(there(scene).isEmpty(), "Gone with it");
                    scene.end();
                });
    }

    private static void restart(Scene scene, Boss[] boss) {
        reload(scene, boss);
        // The new one has not ticked yet.
        scene.check(there(scene).isEmpty(), "They leave with it");
    }

    /** Puts a boss into the world as it was saved, in place of the one there. */
    private static void reload(Scene scene, Boss[] boss) {
        CompoundTag saved = new CompoundTag();
        boss[0].saveWithoutId(saved);
        boss[0].discard();
        Boss loaded = Bosses.type("placeholder").create(scene.level);
        loaded.load(saved);
        loaded.setNoAi(true);
        scene.level.addFreshEntity(loaded);
        scene.keep(loaded);
        boss[0] = loaded;
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 300)
    public void onlySoManyAttackAtOnce(GameTestHelper helper) {
        Scene scene = new Scene(helper, 105);
        Boss boss = scene.still("placeholder", 0, 0);
        Followers followers = boss.followers();
        scene.after(
                Scene.ARRIVED,
                () -> {
                    Follower guard = one(scene, GUARD);
                    Follower shade = one(scene, SHADE);
                    scene.check(followers.takeTurn(guard, 10), "The first");
                    scene.check(!followers.takeTurn(shade, 10), "Not both");
                });
        // The turn ends after 10 ticks, and the pause after 40 more.
        scene.after(
                Scene.ARRIVED + 30,
                () -> {
                    scene.check(!followers.hasTurn(one(scene, GUARD)), "Over");
                    scene.check(!followers.takeTurn(one(scene, SHADE), 10), "A pause");
                });
        scene.after(
                Scene.ARRIVED + 60,
                () -> {
                    Follower guard = one(scene, GUARD);
                    Follower shade = one(scene, SHADE);
                    followers.takeTurn(shade, 10);
                    scene.check(followers.hasTurn(shade), "The other's turn");
                    scene.check(!followers.takeTurn(guard, 10), "Not the same again");
                    followers.hold(40);
                    scene.check(!followers.hasTurn(shade), "A great attack ends turns");
                });
        scene.after(
                Scene.ARRIVED + 90,
                () -> scene.check(!followers.takeTurn(one(scene, GUARD), 10), "And holds them"));
        scene.after(
                Scene.ARRIVED + 105,
                () -> {
                    scene.check(followers.takeTurn(one(scene, GUARD), 10), "Then on");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void allComeBackWholeWhenTheBossGivesUp(GameTestHelper helper) {
        Scene scene = new Scene(helper, 106);
        ServerPlayer first = scene.player(-6, 12);
        ServerPlayer second = scene.player(6, 12);
        Boss boss = scene.still("placeholder", 0, 0);
        scene.after(
                Scene.ARRIVED,
                () -> {
                    scene.hit(boss, first, 4);
                    scene.hit(boss, second, 4);
                });
        scene.after(
                Scene.ARRIVED + 15,
                () -> {
                    Follower guard = one(scene, GUARD);
                    scene.near(guard.getMaxHealth(), 37.5, 0.01, "More for two players");
                    scene.near(guard.getHealth(), 37.5, 0.01, "And as whole as it was");
                    boss.followers().defeat(1);
                    boss.followers().defeat(2);
                    boss.giveUp();
                });
        scene.after(
                Scene.ARRIVED + 17,
                () -> {
                    scene.check(there(scene).size() == 2, "Two: " + there(scene).size());
                    scene.check(boss.followers().up() == 2, "Both up");
                    scene.near(one(scene, GUARD).getHealth(), 30, 0.01, "As for one");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 500)
    public void oneLeftBehindIsPutBesideTheBoss(GameTestHelper helper) {
        Scene scene = new Scene(helper, 107);
        Boss boss = scene.still("placeholder", -10, 0);
        Vec3 far = scene.spot(20, 0);
        scene.after(Scene.ARRIVED, () -> one(scene, GUARD).teleportTo(far.x, far.y, far.z));
        scene.after(
                Scene.ARRIVED + 80,
                () -> scene.near(one(scene, GUARD).getX(), far.x, 1, "Not at once"));
        scene.after(
                Scene.ARRIVED + 120,
                () -> {
                    scene.check(one(scene, GUARD).distanceTo(boss) < 4, "Beside it");
                    boss.jumpTo(scene.spot(14, 14));
                });
        // Three seconds behind, then five blocked.
        scene.after(
                Scene.ARRIVED + 120 + 140,
                () -> scene.check(one(scene, GUARD).distanceTo(boss) > 10, "It stays behind"));
        scene.after(
                Scene.ARRIVED + 120 + 180,
                () -> {
                    scene.check(one(scene, GUARD).distanceTo(boss) < 4, "Then it is there");
                    // Out of the world.
                    Follower guard = one(scene, GUARD);
                    guard.teleportTo(guard.getX(), -200, guard.getZ());
                });
        scene.after(
                Scene.ARRIVED + 120 + 190,
                () -> {
                    scene.check(one(scene, GUARD).distanceTo(boss) < 4, "Back from the void");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void theyAndTheBossNeverHurtEachOther(GameTestHelper helper) {
        Scene scene = new Scene(helper, 108);
        Boss boss = scene.still("placeholder", 0, 0);
        scene.after(
                Scene.ARRIVED,
                () -> {
                    Follower guard = one(scene, GUARD);
                    Follower shade = one(scene, SHADE);
                    boss.invulnerableTime = 0;
                    scene.check(
                            !boss.hurt(scene.level.damageSources().mobAttack(guard), 5),
                            "Not the boss");
                    scene.check(
                            !guard.hurt(scene.level.damageSources().mobAttack(boss), 5),
                            "Not by the boss");
                    scene.check(
                            !guard.hurt(scene.level.damageSources().mobAttack(shade), 5),
                            "Not each other");
                    scene.check(guard.isAlliedTo(boss) && guard.isAlliedTo(shade), "One side");
                    scene.check(!guard.startRiding(shade, true), "No boats");
                    guard.checkDespawn();
                    scene.check(!guard.isRemoved(), "It never despawns");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 300)
    public void theyWalkUpToPlayersAndStrikeThem(GameTestHelper helper) {
        Scene scene = new Scene(helper, 109);
        ServerPlayer player = scene.player(0, 6);
        Boss boss = scene.boss("placeholder", 0, 0);
        // Only theirs, not the boss's, which has no attack.
        scene.after(
                Scene.ARRIVED + 100,
                () -> {
                    scene.check(player.getHealth() < player.getMaxHealth(), "Struck");
                    scene.check(boss.followers().up() == 2, "Both up");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void operatorsCanDefeatAndRaiseThem(GameTestHelper helper) {
        Scene scene = new Scene(helper, 110);
        Boss boss = scene.still("placeholder", 0, 0);
        scene.after(
                Scene.ARRIVED,
                () -> {
                    scene.check(run(scene, "followers") == 2, "Lists two");
                    run(scene, "followers defeat 1");
                    scene.check(one(scene, GUARD).isDown(), "Defeated");
                    run(scene, "followers revive 1");
                    scene.check(!one(scene, GUARD).isDown(), "Raised");
                    scene.check(boss.followers().up() == 2, "Both up");
                    scene.end();
                });
    }

    private static int run(Scene scene, String command) {
        var server = scene.level.getServer();
        var source =
                server.createCommandSourceStack()
                        .withLevel(scene.level)
                        .withPosition(scene.spot(0, 0))
                        .withSuppressedOutput();
        try {
            return server.getCommands().getDispatcher().execute("slop_bosses " + command, source);
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new AssertionError(e);
        }
    }
}
