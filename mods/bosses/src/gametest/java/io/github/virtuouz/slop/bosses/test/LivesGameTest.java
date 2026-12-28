package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.called.CalledCreature;
import io.github.virtuouz.slop.bosses.celophane.SkyShard;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.BossPart;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.bosses.fight.HoldGround;
import io.github.virtuouz.slop.bosses.lives.BetweenLives;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.memory.Facts;
import io.github.virtuouz.slop.core.api.scene.SceneRun;
import io.github.virtuouz.slop.core.api.scene.Scenes;
import io.github.virtuouz.slop.core.impl.loot.Bags;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A boss with several lives and forms: {@code slop_bosses_test:trial}, three lives, two forms. */
public final class LivesGameTest implements FabricGameTest {
    private static final ResourceLocation TRIAL = id("trial");
    private static final int START = Scene.ARRIVED;

    // Hurt at the start, it has cried out for its new phase and then changed.
    private static final int CHANGED = START + 45;

    // In the files of the test: when the next one rises, and when its scene is over.
    private static final int RISES = 40;
    private static final int SCENE = 130;

    // As every mod learns of a death, and of one that isn't.
    private static final Set<UUID> DEAD = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> FELLED = ConcurrentHashMap.newKeySet();

    static {
        ServerLivingEntityEvents.AFTER_DEATH.register(
                (entity, source) -> DEAD.add(entity.getUUID()));
        CombatSignals.FELLED.register((entity, source) -> FELLED.add(entity.getUUID()));
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_bosses_test", path);
    }

    /** One that stands still and attacks nobody by itself, with the lives of a file. */
    private static Boss boss(Scene scene, ResourceLocation lives) {
        Boss boss = scene.still("placeholder", 0, 0);
        boss.useLives(lives);
        return boss;
    }

    private static List<Boss> living(Scene scene) {
        return scene.level.getEntitiesOfClass(
                Boss.class, new AABB(scene.floor).inflate(40), Boss::isAlive);
    }

    /** What its bar is called, for which players may have another look of the bar. */
    private static String key(Boss boss) {
        return boss.bossBar().getName().getContents() instanceof TranslatableContents name
                ? name.getKey()
                : "";
    }

    /** The kind of boss that its bar's name tells of. */
    private static EntityType<?> told(Boss boss) {
        HoverEvent hover = boss.bossBar().getName().getStyle().getHoverEvent();
        return hover == null ? null : hover.getValue(HoverEvent.Action.SHOW_ENTITY).type;
    }

    /** The only one alive. It ends with the test, and stands still from now on. */
    private static Boss only(Scene scene) {
        List<Boss> all = living(scene);
        scene.check(all.size() == 1, "One boss, not " + all);
        all.getFirst().setNoAi(true);
        scene.keep(all.getFirst());
        return all.getFirst();
    }

    private static SceneRun playing(Scene scene) {
        return Scenes.running(scene.level).stream()
                .filter(run -> run.origin().distanceTo(Vec3.atCenterOf(scene.floor)) < 60)
                .findFirst()
                .orElse(null);
    }

    private static int xp(Scene scene) {
        return scene
                .level
                .getEntitiesOfClass(ExperienceOrb.class, new AABB(scene.floor).inflate(40))
                .stream()
                .mapToInt(orb -> {
                    CompoundTag tag = orb.saveWithoutId(new CompoundTag());
                    return tag.getInt("Value") * tag.getInt("Count");
                })
                .sum();
    }

    private static int bags(ServerPlayer player) {
        return (int)
                player.getInventory().items.stream()
                        .filter(stack ->
                                Bags.kind(stack)
                                        .filter(SlopBosses.id("placeholder")::equals)
                                        .isPresent())
                        .count();
    }

    private static long slain(Scene scene, String boss) {
        return Facts.world(scene.level.getServer()).get(SlopBosses.id("slain/" + boss)).count();
    }

    private static boolean restart(Scene scene) {
        BetweenLives.reload(scene.level);
        SceneRun run = playing(scene);
        return run != null && Scenes.reload(scene.level, run).isPresent();
    }

    /** Saves a boss and puts it back, as a restart or an unloaded chunk does. */
    private static Boss reload(Scene scene, Boss boss) {
        CompoundTag saved = boss.saveWithoutId(new CompoundTag());
        // As the game does it: not removed, only away.
        boss.setRemoved(net.minecraft.world.entity.Entity.RemovalReason.UNLOADED_TO_CHUNK);
        Boss back = Bosses.type(boss.kind().name()).create(scene.level);
        back.load(saved);
        scene.level.addFreshEntity(back);
        scene.keep(back);
        return back;
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 800)
    public void threeLivesAndTwoFormsAreOneFight(GameTestHelper helper) {
        Scene scene = new Scene(helper, 3970);
        ServerPlayer first = scene.player(-10, 14);
        ServerPlayer second = scene.player(10, 14);
        Boss boss = boss(scene, TRIAL);
        Boss[] now = {boss};
        scene.after(
                START,
                () -> {
                    scene.check(boss.form().isEmpty() && boss.parts().isEmpty(), "As it came");
                    scene.check(boss.followers().count() == 2, "With its followers");
                    scene.check(boss.attacks().names().equals(List.of("a")), "The life's attacks");
                    scene.hit(boss, first, 10);
                    scene.hit(boss, second, 10);
                    scene.near(boss.toughness(), 1.5, 1.0E-6, "Two of them");
                    // From here on each point takes two thirds of one.
                    scene.hit(boss, first, 90);
                    // Only one that acts reaches the landmarks of its fight.
                    boss.setNoAi(false);
                    scene.near(boss.getHealth(), 120, 0.1, "Below two thirds");
                });
        scene.after(
                CHANGED,
                () -> {
                    scene.check(boss.form().equals("grown"), "Grown");
                    scene.check(boss.look().equals("grown"), "Its model");
                    scene.near(boss.getBbWidth(), 1.6, 1.0E-5, "Its width");
                    scene.near(boss.getBbHeight(), 3.6, 1.0E-5, "Its height");
                    scene.check(boss.part("head") != null, "Its head");
                    scene.check(
                            boss.attacks().names().equals(List.of("grown")), "The form's attacks");
                    scene.check(boss.bossBar() != null && boss.fight().engaged(), "One fight");
                    scene.check(key(boss).equals("entity.slop_bosses.placeholder"), "Its name");
                    scene.check(
                            boss.phaseHealth().equals(boss.settings().phaseHealth()),
                            "The phases of the config");
                    scene.near(boss.getHealth(), 120, 0.1, "The same health");
                    boss.expose(20);
                    scene.hit(boss, first, 70);
                });
        BossPart[] head = new BossPart[1];
        scene.after(
                CHANGED + 10,
                () -> {
                    scene.check(boss.isWeak() && boss.form().equals("grown"), "Not while weak");
                    head[0] = boss.part("head");
                });
        scene.after(
                CHANGED + 65,
                () -> {
                    scene.check(boss.form().equals("risen"), "Risen");
                    boss.setNoAi(true);
                    scene.check(boss.part("head") == head[0], "The same head");
                    scene.check(boss.parts().size() == 2, "And a hand");
                    scene.check(
                            boss.attacks().names().equals(List.of("grown")),
                            "It keeps its attacks");
                });
        scene.after(
                CHANGED + 90,
                () -> {
                    scene.near(boss.getY(), boss.home().y + 2, 0.01, "It moves otherwise");
                    long slain = slain(scene, "placeholder");
                    scene.hit(boss, second, 1000);
                    scene.check(boss.isDeadOrDying(), "It falls");
                    scene.check(boss.bossBar() == null, "Its bar goes");
                    scene.check(xp(scene) == 100, "Experience: " + xp(scene));
                    scene.check(scene.drops(boss).isEmpty(), "No loot");
                    scene.check(slain(scene, "placeholder") == slain, "Nobody defeated it");
                    scene.check(bags(first) + bags(second) == 0, "No bags");
                    scene.check(!DEAD.contains(boss.getUUID()), "No mod hears of a death");
                    scene.check(FELLED.contains(boss.getUUID()), "But that it fell");
                    scene.check(!HoldGround.isFighting(first), "Nothing holds them");
                    boss.invulnerableTime = 0;
                    scene.check(
                            !boss.hurt(scene.level.damageSources().playerAttack(first), 50),
                            "Nothing hurts it");
                });
        int fell = CHANGED + 90;
        scene.after(
                fell + 30,
                () -> {
                    scene.check(boss.isRemoved(), "Its body is gone");
                    scene.check(
                            BetweenLives.of(scene.level).isPaused("placeholder"),
                            "Only the mod knows that it goes on");
                    scene.check(living(scene).isEmpty(), "There is nobody");
                });
        scene.after(
                fell + RISES + 5,
                () -> {
                    now[0] = only(scene);
                    Boss next = now[0];
                    scene.check(next.lifeNumber() == 1 && next.isArriving(), "The second life");
                    scene.check(next.kind().name().equals("placeholder"), "The same boss");
                    scene.near(
                            next.getX(), boss.getX() + 2, Math.ulp((float) boss.getX()), "Place");
                    scene.check(next.home().equals(boss.home()), "One home");
                    scene.near(next.getMaxHealth(), 80, 1.0E-4, "Health of its own");
                    scene.check(next.form().equals("grown"), "The form it begins with");
                    scene.check(next.attacks().names().equals(List.of("second")), "Its attacks");
                    scene.near(next.toughness(), 1.5, 1.0E-6, "Still two of them");
                    scene.check(next.fight().participants().size() == 2, "The same fighters");
                    scene.check(next.followers().count() == 0, "Without followers in this life");
                    scene.check(next.fightId().equals(boss.getUUID()), "The same fight");
                });
        scene.after(
                fell + SCENE - 5,
                () -> {
                    Boss next = now[0];
                    // Its own arrival would be over.
                    scene.check(next.isArriving(), "Unhurt until its scene is over");
                    scene.hit(next, first, 50);
                    scene.near(next.getHealth(), 80, 0, "Unhurt");
                });
        int again = fell + SCENE + 10;
        scene.after(
                again,
                () -> {
                    Boss next = now[0];
                    scene.check(!next.isArriving() && next.fight().engaged(), "It goes on");
                    scene.check(next.bossBar() != null, "With a bar");
                    scene.check(
                            key(next).equals("entity.slop_bosses.placeholder.second"),
                            "And the name of this life: " + key(next));
                    scene.check(
                            told(next) == next.getType(),
                            "Which tells whose bar it is: " + told(next));
                    scene.check(
                            next.phaseHealth().equals(List.of(0.7, 0.4, 0.2)),
                            "Its own phases: " + next.phaseHealth());
                    int before = xp(scene);
                    scene.hit(next, first, 1000);
                    scene.check(next.isDeadOrDying(), "The second end");
                    scene.check(xp(scene) == before, "None is set for it");
                });
        scene.after(
                again + SCENE + 10,
                () -> {
                    Boss last = only(scene);
                    scene.check(last.kind().name().equals("aveline"), "Another boss");
                    scene.near(last.getMaxHealth(), 600, 1.0E-3, "With its own health");
                    scene.near(last.toughness(), 1.5, 1.0E-6, "Still two of them");
                    long slain = slain(scene, "placeholder");
                    long other = slain(scene, "aveline");
                    scene.hit(last, first, 10_000);
                    scene.check(last.isDeadOrDying(), "The end");
                    scene.check(DEAD.contains(last.getUUID()), "Every mod hears of it");
                    scene.check(slain(scene, "placeholder") == slain + 1, "Defeated once");
                    scene.check(slain(scene, "aveline") == other, "And not the last body");
                    scene.check(!scene.drops(last).isEmpty(), "Loot");
                    scene.check(bags(first) == 1 && bags(second) == 1, "A bag for each");
                });
        scene.after(
                again + SCENE + 100,
                () -> {
                    scene.check(living(scene).isEmpty() && playing(scene) == null, "It is over");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 500)
    public void aRestartChangesNothingInAnyState(GameTestHelper helper) {
        Scene scene = new Scene(helper, 3971);
        ServerPlayer player = scene.player(0, 14);
        Boss boss = boss(scene, TRIAL);
        Boss[] now = {boss};
        scene.after(
                START,
                () -> {
                    scene.hit(boss, player, 80);
                    boss.setNoAi(false);
                });
        scene.after(
                CHANGED,
                () -> {
                    Boss back = reload(scene, boss);
                    now[0] = back;
                    scene.check(back.form().equals("grown"), "Its form");
                    scene.near(back.getBbHeight(), 3.6, 1.0E-5, "Its size");
                    scene.check(back.attacks().names().equals(List.of("grown")), "Its attacks");
                });
        int fell = CHANGED + 10;
        scene.after(
                fell,
                () -> {
                    scene.check(now[0].part("head") != null, "Its head");
                    scene.check(now[0].form().equals("grown"), "It doesn't change twice");
                    scene.hit(now[0], player, 1000);
                });
        scene.after(
                fell + 5,
                () -> {
                    now[0] = reload(scene, now[0]);
                    scene.check(restart(scene), "The scene goes on");
                    scene.check(now[0].isDeadOrDying(), "The body still falls");
                });
        scene.after(
                fell + 30,
                () -> {
                    scene.check(now[0].isRemoved() && living(scene).isEmpty(), "Nobody is there");
                    scene.check(restart(scene), "Also with nobody there");
                });
        // A scene goes back to its start after a restart: the later one was after 30 ticks.
        scene.after(
                fell + 30 + RISES + 5,
                () -> {
                    now[0] = reload(scene, only(scene));
                    scene.check(restart(scene), "While it rises");
                    scene.check(now[0].lifeNumber() == 1 && now[0].isArriving(), "It rises");
                });
        int over = fell + 30 + RISES + 5 + SCENE;
        scene.after(over - 10, () -> scene.check(now[0].isArriving(), "Until its scene is over"));
        scene.after(
                over + 5,
                () -> {
                    scene.check(only(scene) == now[0] && !now[0].isArriving(), "Then it fights");
                    scene.hit(now[0], player, 10);
                    now[0] = reload(scene, now[0]);
                    scene.check(now[0].lifeNumber() == 1, "In its second life");
                    scene.near(now[0].getHealth(), 70, 0.01, "Its health");
                    scene.check(now[0].began() == Bosses.type("placeholder"), "Whose fight it is");
                    scene.check(now[0].fight().participants().size() == 1, "Who fights");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 300)
    public void aLostFightBeginsAgainAtTheFirstLife(GameTestHelper helper) {
        Scene scene = new Scene(helper, 3972);
        ServerPlayer player = scene.player(0, 14);
        Boss boss = boss(scene, TRIAL);
        scene.after(
                START,
                () -> {
                    scene.hit(boss, player, 80);
                    boss.setNoAi(false);
                });
        scene.after(
                CHANGED,
                () -> {
                    scene.check(boss.form().equals("grown"), "Grown");
                    boss.setNoAi(true);
                    boss.giveUp();
                    scene.check(boss.form().isEmpty() && !boss.isRemoved(), "As it came");
                    scene.check(boss.attacks().names().equals(List.of("a")), "Its first attacks");
                    scene.near(boss.getBbHeight(), 2, 1.0E-5, "Its first size");
                    scene.hit(boss, player, 1000);
                });
        scene.after(
                CHANGED + SCENE + 10,
                () -> {
                    Boss second = only(scene);
                    scene.check(second.lifeNumber() == 1, "The second life");
                    second.giveUp();
                    scene.check(second.isRemoved(), "It is no more");
                });
        scene.after(
                CHANGED + SCENE + 15,
                () -> {
                    Boss again = only(scene);
                    scene.check(again.lifeNumber() == 0, "The first life");
                    scene.check(again.position().equals(boss.home()), "At its home");
                    scene.near(again.getHealth(), 200, 0, "Whole");
                    scene.check(!again.fight().engaged(), "Nobody is in its fight");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 900)
    public void itIsLostToNobodyBetweenTwoLives(GameTestHelper helper) {
        Scene scene = new Scene(helper, 3973);
        ServerPlayer player = scene.player(0, 14);
        Boss boss = boss(scene, TRIAL);
        scene.after(START, () -> scene.hit(boss, player, 1000));
        scene.after(START + 10, () -> scene.leave(player));
        // The scene stands while nobody watches, and 30 seconds later they are given up.
        scene.after(
                START + 600,
                () -> {
                    scene.check(living(scene).isEmpty(), "It waits");
                    scene.check(playing(scene) != null, "So does its scene");
                });
        scene.after(
                START + 625,
                () -> {
                    scene.check(playing(scene) == null, "No scene");
                    Boss again = only(scene);
                    scene.check(
                            again.lifeNumber() == 0 && again.form().isEmpty(), "The first life");
                    scene.check(!again.fight().engaged(), "For whoever comes");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void killingItEndsItForGood(GameTestHelper helper) {
        Scene scene = new Scene(helper, 3974);
        ServerPlayer player = scene.player(0, 14);
        Boss killed = boss(scene, TRIAL);
        scene.after(
                START,
                () -> {
                    scene.hit(killed, player, 10);
                    killed.kill();
                    scene.check(DEAD.contains(killed.getUUID()), "A death like any other");
                    scene.check(playing(scene) == null, "No scene");
                });
        scene.after(
                START + 30,
                () -> {
                    scene.check(living(scene).isEmpty(), "Nobody follows");
                    Boss body = boss(scene, TRIAL);
                    body.finishArrival();
                    scene.after(START + 35, () -> scene.hit(body, player, 1000));
                    scene.after(
                            START + 40,
                            () -> {
                                scene.check(playing(scene) != null, "Its scene plays");
                                body.kill();
                                scene.check(playing(scene) == null, "The body killed once more");
                            });
                });
        scene.after(
                START + 100,
                () -> {
                    scene.check(living(scene).isEmpty(), "Nobody follows it either");
                    Boss third = boss(scene, TRIAL);
                    third.finishArrival();
                    scene.after(START + 105, () -> scene.hit(third, player, 1000));
                });
        scene.after(
                START + 105 + RISES + 10,
                () -> {
                    only(scene);
                    Scenes.stop(scene.level, playing(scene));
                });
        scene.after(
                START + 105 + RISES + 15,
                () -> {
                    scene.check(living(scene).isEmpty(), "Whoever stops the scene calls it off");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void withoutASceneTheNextLifeFollowsTheDeath(GameTestHelper helper) {
        Scene scene = new Scene(helper, 3975);
        ServerPlayer player = scene.player(0, 14);
        Boss boss = boss(scene, id("no_scene"));
        scene.after(START, () -> scene.hit(boss, player, 1000));
        // Its death takes a second.
        scene.after(
                START + 15,
                () -> scene.check(!boss.isRemoved() && living(scene).isEmpty(), "It still falls"));
        scene.after(
                START + 25,
                () -> {
                    scene.check(boss.isRemoved(), "It fell");
                    Boss next = only(scene);
                    scene.check(next.lifeNumber() == 1 && next.isArriving(), "It arrives anew");
                    scene.hit(next, player, 1000);
                    scene.check(next.isAlive(), "Unhurt");
                });
        scene.after(
                START + 25 + Scene.ARRIVED,
                () -> {
                    Boss next = only(scene);
                    scene.hit(next, player, 1000);
                    scene.check(DEAD.contains(next.getUUID()), "This was the last");
                    scene.end();
                });
    }

    /** What a boss does when it is defeated belongs to the one the fight began with. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 600)
    public void theLastBodyIsNotAskedWhatAVictoryMeans(GameTestHelper helper) {
        Scene scene = new Scene(helper, 3980);
        ServerPlayer player = scene.player(0, 14);
        Boss boss = boss(scene, id("ends_as_celophane"));
        scene.after(START, () -> scene.hit(boss, player, 100_000));
        scene.after(
                START + 200,
                () -> {
                    Boss last = only(scene);
                    scene.check(last.kind().name().equals("celophane"), "In her body");
                    last.kill();
                    scene.check(last.isDeadOrDying(), "Defeated");
                    scene.check(
                            scene.drops(last).stream()
                                    .noneMatch(item -> item.getItem().is(SkyShard.item())),
                            "It wasn't her fight, so no shard");
                    scene.end();
                });
    }

    /** Half as much again for each further player, counted anew for each life. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 500)
    public void eachLifeCountsThoseWhoAreThere(GameTestHelper helper) {
        Scene scene = new Scene(helper, 3979);
        ServerPlayer first = scene.player(-10, 14);
        ServerPlayer second = scene.player(10, 14);
        ServerPlayer third = scene.player(0, 14);
        ServerPlayer late = scene.player(5, 14);
        Boss boss = boss(scene, TRIAL);
        scene.after(
                START,
                () -> {
                    List.of(first, second, third).forEach(one -> scene.hit(boss, one, 10));
                    scene.near(boss.toughness(), 2, 1.0E-6, "Three");
                    scene.hit(boss, first, 1000);
                });
        // Two go while there is nobody to fight.
        scene.after(
                START + 20,
                () -> {
                    scene.leave(second);
                    scene.leave(third);
                });
        scene.after(
                START + SCENE + 10,
                () -> {
                    Boss next = only(scene);
                    scene.near(next.toughness(), 1, 1.0E-6, "The one who stayed");
                    scene.hit(next, first, 10);
                    scene.near(next.getHealth(), 70, 0.01, "Counts whole");
                    scene.hit(next, late, 10);
                    scene.near(next.toughness(), 1.5, 1.0E-6, "And one who came");
                    scene.hit(next, late, 15);
                    scene.near(next.getHealth(), 50, 0.01, "From then on");
                    scene.leave(late);
                    scene.hit(next, first, 15);
                    scene.near(next.getHealth(), 40, 0.01, "It never shrinks during a life");
                    scene.hit(next, first, 1000);
                });
        scene.after(
                START + 2 * SCENE + 20,
                () -> {
                    Boss last = only(scene);
                    scene.near(last.toughness(), 1, 1.0E-6, "Alone again");
                    scene.hit(last, first, 100_000);
                    scene.check(bags(second) + bags(third) == 0, "They are away");
                    scene.check(bags(first) == 1, "A bag for the one who is there");
                    scene.end();
                });
    }

    /**
     * What was called goes with the life, but for what its file lets stay. By itself, as other
     * tests here restart the whole level, which nothing called outlasts.
     */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses_called", timeoutTicks = 400)
    public void theNextLifeTakesOverWhatStays(GameTestHelper helper) {
        Scene scene = new Scene(helper, 3978);
        ServerPlayer player = scene.player(0, 20);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        player.setHealth(1000);
        Boss boss = boss(scene, TRIAL);
        TrialAttacks.give(
                boss,
                "{'phases': {'1': {'pause_seconds': 1}}, 'attacks': {"
                        + call("goes", false)
                        + ", "
                        + call("stays", true)
                        + "}}");
        scene.after(
                START,
                () -> {
                    scene.hit(boss, player, 1);
                    scene.check(boss.attacks().cast("goes") == null, "The first call");
                });
        scene.after(
                START + 10,
                () -> scene.check(boss.attacks().cast("stays") == null, "The second call"));
        int fell = START + 30;
        scene.after(
                fell,
                () -> {
                    scene.check(called(scene).size() == 4, "Two of each: " + called(scene));
                    scene.hit(boss, player, 1000);
                });
        scene.after(
                fell + 30,
                () -> {
                    scene.check(boss.isRemoved(), "Its body is gone");
                    scene.check(called(scene).size() == 2, "Two stay: " + called(scene));
                });
        scene.after(
                fell + RISES + 5,
                () -> {
                    Boss next = only(scene);
                    scene.check(called(scene).size() == 2, "They are still there");
                    scene.check(
                            called(scene).stream().allMatch(one -> one.boss() == next),
                            "They belong to the next body");
                    scene.check(
                            next.followers().called().creatures().size() == 2, "Which knows them");
                    // Lost before it fights: nothing may be left.
                    next.discard();
                });
        scene.after(
                fell + RISES + 15,
                () -> {
                    scene.check(called(scene).isEmpty(), "They go with their boss");
                    scene.end();
                });
    }

    private static String call(String name, boolean stays) {
        return "'"
                + name
                + "': {'kind': 'slop_bosses:call', 'weight': 1, 'first_after_seconds': 600,"
                + " 'settings': {'cast_seconds': 0, 'warn_seconds': 0, 'from': 'ground',"
                + " 'nearest': 3, 'farthest': 5, 'rest_seconds': 0, 'most_sources': 4,"
                + " 'creatures': {'slop_bosses:placeholder_creep': 2},"
                + " 'waves': {'count': 1, 'per_player': 0}, 'stays_in_next_life': "
                + stays
                + "}}";
    }

    private static List<CalledCreature> called(Scene scene) {
        return scene.level.getEntitiesOfClass(
                CalledCreature.class, new AABB(scene.floor).inflate(60));
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void aFalseDeathLooksLikeARealOne(GameTestHelper helper) {
        Scene real = new Scene(helper, 3976);
        Scene feigned = new Scene(helper, 3977);
        ServerPlayer one = real.player(0, 14);
        ServerPlayer other = feigned.player(0, 14);
        Boss dies = real.still("placeholder", 0, 0);
        Boss falls = boss(feigned, id("no_scene"));
        // A real game says that it has got its chunks, and only then is told what happens in them.
        for (int tick = 1; tick < START; tick++) {
            real.after(
                    tick,
                    () ->
                            List.of(one, other)
                                    .forEach(player -> {
                                        player.connection.chunkSender.onChunkBatchReceivedByClient(
                                                64);
                                        real.level.getChunkSource().move(player);
                                    }));
        }
        real.after(
                START,
                () -> {
                    real.seen(one).clear();
                    feigned.seen(other).clear();
                    real.hit(dies, one, 1000);
                    feigned.hit(falls, other, 1000);
                });
        // Before the next one arrives.
        real.after(
                START + 19,
                () -> {
                    // The bag comes only with the real one, and with it the sound of getting it.
                    List<String> death =
                            real.seen(one, dies).stream()
                                    .filter(line -> !line.endsWith("item.bundle.insert"))
                                    .toList();
                    List<String> fall = feigned.seen(other, falls);
                    real.check(death.stream().anyMatch(line -> line.contains("event 3")), "Dead");
                    real.check(death.equals(fall), "A death is " + death + ", but this " + fall);
                    real.check(
                            dies.deathTime == falls.deathTime && dies.getPose() == falls.getPose(),
                            "They lie alike");
                    feigned.close();
                    real.end();
                });
    }
}
