package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.attack.AttackEffect;
import io.github.virtuouz.slop.bosses.attack.Ending;
import io.github.virtuouz.slop.bosses.attack.FightFiles;
import io.github.virtuouz.slop.bosses.celophane.CelophaneFight;
import io.github.virtuouz.slop.bosses.celophane.DoomFight;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.bosses.field.ForceField;
import io.github.virtuouz.slop.bosses.field.ForceFields;
import io.github.virtuouz.slop.bosses.hole.BlackHole;
import io.github.virtuouz.slop.bosses.hole.HoleLook;
import io.github.virtuouz.slop.bosses.wound.Wounds;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Fists out of Wounds: what the ring says is what is struck, and nothing else. In ticks. */
public class WoundGameTest implements FabricGameTest {
    /** One fist, and nothing else that she could do. */
    private static final String ONE =
            """
            {"first_pause_seconds": 600, "attacks": {"lightning": {"off": true},
              "face_beam": {"off": true}, "doom": {"off": true},
              "fists": {"off": true, "settings": {"fists": 1, "fists_per_player": 0}}}}
            """;

    private static final int CAST = Scene.ARRIVED;
    // The attack's first ring, its warning, and how long the fist stays.
    private static final int SHOWS = CAST + 20;
    private static final int FALLS = SHOWS + 24;
    private static final double RADIUS = 4;

    private static Boss celophane(Scene scene) {
        Boss boss = scene.still("celophane", 0, -12);
        boss.attacks().setRules(FightFiles.with(SlopBosses.id("celophane"), ONE));
        scene.after(
                CAST,
                () -> {
                    String why = boss.attacks().cast("fists");
                    scene.check(why == null, "No fists: " + why);
                });
        return boss;
    }

    /** Those over players, without the one beside her. */
    private static List<AttackEffect> fists(Scene scene) {
        return scene.level.getEntitiesOfClass(
                AttackEffect.class,
                new AABB(scene.floor).inflate(40),
                one -> one.isKind(Wounds.KIND) && Wounds.lookOf(one.shape()).ring().radius() > 0);
    }

    private static AttackEffect fist(Scene scene) {
        List<AttackEffect> all = fists(scene);
        scene.check(all.size() == 1, "Fists: " + all.size());
        return all.getFirst();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "wound", timeoutTicks = 300)
    public void theRingIsExactlyWhatIsStruck(GameTestHelper helper) {
        Scene scene = new Scene(helper, 420);
        ServerPlayer inside = scene.player(0, 6);
        ServerPlayer outside = scene.player(8, 6);
        celophane(scene);
        scene.after(
                FALLS - 4,
                () -> {
                    Vec3 at = fist(scene).position();
                    // The test world is so far out that places are rounded there.
                    double step = 0.05 + Math.ulp((float) at.x) + Math.ulp((float) at.z);
                    scene.move(inside, at.add(RADIUS - step, 0, 0));
                    scene.move(outside, at.add(0, 0, RADIUS + step));
                    scene.check(
                            inside.getHealth() == inside.getMaxHealth(), "Hurt before it falls");
                });
        scene.after(
                FALLS + 4,
                () -> {
                    scene.check(!inside.isAlive(), "Alive in the ring");
                    scene.check(
                            outside.getHealth() == outside.getMaxHealth(), "Hurt beside the ring");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "wound", timeoutTicks = 300)
    public void aStuckFistIsHersAndGoesHomeSooner(GameTestHelper helper) {
        Scene scene = new Scene(helper, 421);
        ServerPlayer player = scene.player(0, 6);
        Boss boss = celophane(scene);
        AttackEffect[] wound = new AttackEffect[1];
        scene.after(
                SHOWS + 4,
                () -> {
                    wound[0] = fist(scene);
                    scene.check(!wound[0].isPickable(), "Can be hit before it is there");
                    scene.move(player, scene.spot(0, 14));
                });
        scene.after(
                FALLS + 3,
                () -> {
                    scene.check(player.getHealth() == player.getMaxHealth(), "Hurt outside");
                    for (int i = 1; i <= 4; i++) {
                        scene.check(wound[0].stage() < Wounds.LETS_GO, "Home before hit " + i);
                        float before = boss.getHealth();
                        boss.invulnerableTime = 0;
                        wound[0].hurt(scene.level.damageSources().playerAttack(player), 5);
                        scene.check(boss.getHealth() < before, "Hit " + i + " did nothing to her");
                    }
                    scene.check(wound[0].stage() >= Wounds.LETS_GO, "Still stuck after four hits");
                    scene.check(!wound[0].isPickable(), "Can be hit on its way home");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "wound", timeoutTicks = 300)
    public void brokenOffItHurtsNobody(GameTestHelper helper) {
        Scene scene = new Scene(helper, 422);
        ServerPlayer player = scene.player(0, 6);
        Boss boss = celophane(scene);
        scene.after(
                FALLS - 6,
                () -> {
                    AttackEffect wound = fist(scene);
                    boss.attacks().breakOff(Ending.STOPPED);
                    scene.check(wound.stage() >= Wounds.LETS_GO, "The Wound stays open");
                    scene.check(boss.loop().isEmpty(), "Her arm stays in: " + boss.loop());
                });
        scene.after(
                FALLS + 50,
                () -> {
                    scene.check(player.getHealth() == player.getMaxHealth(), "Hurt all the same");
                    scene.check(fists(scene).isEmpty(), "Something is left of it");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "wound", timeoutTicks = 300)
    public void sheTakesHerArmBackAtTheEnd(GameTestHelper helper) {
        Scene scene = new Scene(helper, 423);
        ServerPlayer player = scene.player(0, 6);
        Boss boss = celophane(scene);
        scene.after(SHOWS + 4, () -> scene.move(player, scene.spot(0, 14)));
        scene.after(
                FALLS + 20,
                () -> scene.check(boss.loop().startsWith("arm_held_"), "Loop: " + boss.loop()));
        // Stuck for two seconds, and her arm needs two and a half to come out.
        scene.after(
                FALLS + 44,
                () ->
                        scene.check(
                                boss.animation().startsWith("arm_out_"),
                                "Plays " + boss.animation()));
        scene.after(
                FALLS + 100,
                () -> {
                    scene.check(boss.attacks().running().isEmpty(), "Still going on");
                    scene.check(boss.loop().isEmpty(), "Loop: " + boss.loop());
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "wound", timeoutTicks = 300)
    public void severalKeepTheirDistance(GameTestHelper helper) {
        Scene scene = new Scene(helper, 424);
        Boss boss = celophane(scene);
        for (int i = 0; i < 4; i++) {
            // All in one place, which is the worst for it.
            ServerPlayer player = scene.player(i * 0.5, 6);
            player.setInvulnerable(true);
            scene.after(
                    CAST - 1, () -> boss.fight().join(player.getUUID(), scene.level.getGameTime()));
        }
        boss.attacks()
                .setRules(
                        FightFiles.with(
                                SlopBosses.id("celophane"),
                                ONE.replace("\"fists_per_player\": 0", "\"fists_per_player\": 1")));
        scene.after(
                SHOWS + 3 * 14 + 3,
                () -> {
                    List<AttackEffect> all = fists(scene);
                    scene.check(all.size() == 4, "Fists for four: " + all.size());
                    for (AttackEffect one : all) {
                        for (AttackEffect other : all) {
                            double apart = one.position().distanceTo(other.position());
                            scene.check(
                                    one == other || apart >= RADIUS * 2 + 1.4,
                                    "Too near: " + apart);
                        }
                    }
                    scene.end();
                });
    }

    private static Boss ordered(Scene scene, String name, String settings) {
        Boss boss = scene.still("celophane", 0, -12);
        boss.attacks()
                .setRules(
                        FightFiles.with(
                                SlopBosses.id("celophane"),
                                ONE.replace(
                                        "\"fists\": {",
                                        "\""
                                                + name
                                                + "\": {\"settings\": "
                                                + settings
                                                + "}, \"fists\": {")));
        scene.after(
                CAST,
                () -> {
                    String why = boss.attacks().cast(name);
                    scene.check(why == null, "No " + name + ": " + why);
                });
        return boss;
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "wound", timeoutTicks = 300)
    public void theBarrageKeepsItsBeat(GameTestHelper helper) {
        Scene scene = new Scene(helper, 425);
        scene.player(0, 6).setInvulnerable(true);
        Boss boss = ordered(scene, "barrage", "{\"bars\": 2}");
        // A ring every twelve ticks, each of which stays for its warning and longer.
        for (int i = 0; i < 3; i++) {
            int shown = i + 1;
            scene.after(
                    CAST + 4 + i * 12,
                    () ->
                            scene.check(
                                    fists(scene).size() == shown,
                                    "Rings: " + fists(scene).size() + " and not " + shown));
        }
        scene.after(
                CAST + 200,
                () -> {
                    scene.check(boss.attacks().running().isEmpty(), "It never ends");
                    scene.check(fists(scene).isEmpty(), "Something is left of it");
                    scene.end();
                });
    }

    private static final int RISEN = CAST + 36;

    private static DoomFight doom(Boss boss) {
        return ((CelophaneFight) boss.behavior()).doom();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "wound", timeoutTicks = 300)
    public void tenHitsBringEachRisenHandDown(GameTestHelper helper) {
        Scene scene = new Scene(helper, 426);
        ServerPlayer player = scene.player(0, 0);
        Boss boss =
                ordered(
                        scene,
                        "rising_hands",
                        "{\"distance\": 14, \"between\": 20, \"kills_after_seconds\": 10}");
        List<AttackEffect> hands = new ArrayList<>();
        DoomFight doom = doom(boss);
        ServerPlayer other = scene.player(0, 4);
        scene.after(
                CAST - 1,
                () -> {
                    boss.fight().join(player.getUUID(), scene.level.getGameTime());
                    boss.fight().join(other.getUUID(), scene.level.getGameTime());
                });
        scene.after(
                RISEN - 4,
                () -> {
                    scene.check(doom.state() == DoomFight.State.WARNING, "No warning");
                    scene.check(
                            doom.hole() == null && doom.field() == null, "Pull before the blow");
                    scene.check(!doom.fire(boss), "Beam before the blow");
                });
        scene.after(
                RISEN + 4,
                () -> {
                    hands.addAll(fists(scene));
                    scene.check(hands.size() == 2, "Hands: " + hands.size());
                    scene.check(doom.state() == DoomFight.State.CASTING, "Hands without Doom");
                    Vec3 middle = hands.getFirst().position().lerp(hands.getLast().position(), 0.5);
                    scene.near(
                            doom.hole().position().distanceTo(middle.add(0, 30, 0)),
                            0,
                            0.6,
                            "Hole");
                    scene.check(
                            doom.field().center().equals(doom.hole().position()), "Pull elsewhere");
                    scene.check(doom.field().strength() == 1, "Weak from the start");
                    scene.check(
                            !boss.hiddenBones().contains("doom_star") && boss.loop().isEmpty(),
                            "She casts it herself");
                    scene.check(player.getHealth() == player.getMaxHealth(), "Hurt between them");
                });
        // Blows of one player count every ten ticks, so nine on one take a while.
        for (int i = 0; i < 11; i++) {
            int blow = i;
            scene.after(
                    RISEN + 5 + i * 10,
                    () -> {
                        for (int twice = 0; twice < 2 && blow < 10; twice++) {
                            hands.get(0).hurt(scene.level.damageSources().playerAttack(player), 1);
                        }
                        if (blow == 9 || blow == 10) {
                            scene.check(
                                    hands.get(0).stage() >= Wounds.LETS_GO, "Up after ten hits");
                            scene.check(hands.get(1).stage() == 0, "The other one went too");
                            scene.check(hands.get(1).shape().contains("alone"), "No strain");
                            scene.near(doom.field().strength(), 2.0 / 3, 1.0E-6, "Pull with one");
                            scene.check(doom.hole().look().uneven() > 0, "The disk turns evenly");
                        } else {
                            scene.check(
                                    hands.get(0).stage() == blow + 1,
                                    "Hits: " + hands.get(0).stage() + " after " + (blow + 1));
                        }
                    });
        }
        scene.after(RISEN + 10 * 20 - 4, () -> scene.check(player.isAlive(), "Dead early"));
        scene.after(
                RISEN + 10 * 20 + 5,
                () -> {
                    // One still stood.
                    scene.check(!player.isAlive(), "Alive after the time was up");
                    scene.check(!other.isAlive(), "The other fighter survived");
                    scene.check(
                            scene.seen(player, boss).stream()
                                            .filter("sound minecraft:block.bell.use"::equals)
                                            .count()
                                    >= 10,
                            "No countdown");
                    scene.check(
                            player.getLastDamageSource().getMsgId().equals("slop_bosses.doom"),
                            "Not Doom");
                    scene.check(doom.field() == null && doom.hole() == null, "Doom stays");
                    scene.check(boss.attacks().running().isEmpty(), "It goes on");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "wound", timeoutTicks = 450)
    public void groundHandsHoldDoomThroughHerBeam(GameTestHelper helper) {
        Scene scene = new Scene(helper, 427);
        ServerPlayer player = scene.player(0, 0);
        Boss boss = scene.still("celophane", 0, -12);
        DoomFight doom = doom(boss);
        scene.after(
                CAST,
                () -> {
                    scene.hit(boss, player, 1);
                    var source =
                            scene.level
                                    .getServer()
                                    .createCommandSourceStack()
                                    .withLevel(scene.level)
                                    .withPosition(boss.position());
                    var commands = scene.level.getServer().getCommands();
                    commands.performPrefixedCommand(
                            source, "slop_bosses wound slop_bosses:ground_hand");
                    scene.check(fists(scene).isEmpty(), "A hand alone");
                    commands.performPrefixedCommand(source, "slop_bosses move rising_hands");
                    scene.check(fists(scene).size() == 2, "The command did not open both Wounds");
                });
        scene.after(
                RISEN + 8,
                () -> {
                    scene.check(
                            doom.hole().look().colors().equals(HoleLook.DOOM.colors()),
                            "Wrong light");
                    scene.check(boss.part("hand_left").getY() < boss.getY() + 30, "Her hand rose");
                    AttackEffect left =
                            fists(scene).stream()
                                    .filter(hand -> hand.shape().getBoolean("left"))
                                    .findFirst()
                                    .orElseThrow();
                    Vec3 at = left.position().add(0, 3, 12);
                    Arrow arrow =
                            new Arrow(
                                    scene.level,
                                    at.x,
                                    at.y,
                                    at.z,
                                    new ItemStack(Items.ARROW),
                                    null);
                    arrow.setOwner(player);
                    arrow.shoot(0, 0, -1, 2, 0);
                    scene.level.addFreshEntity(arrow);
                });
        float[] size = new float[1];
        scene.after(
                RISEN + 75,
                () -> {
                    scene.check(doom.hits(0) == 1, "An arrow didn't count");
                    size[0] = doom.hole().phase(0).sphere();
                    scene.check(size[0] > 0, "Still dark");
                });
        scene.after(
                RISEN + 235,
                () -> {
                    scene.check(doom.beam() == null, "Beam before twelve seconds");
                    scene.check(doom.hole().phase(0).sphere() > size[0], "No growth");
                });
        scene.after(
                RISEN + 245,
                () -> {
                    scene.check(
                            doom.beam() != null && boss.animation().equals("ground_beam_charge"),
                            "No face beam");
                    size[0] = doom.hole().phase(0).sphere();
                    for (int i = 0; i < 9; i++) {
                        doom.strike(boss, 0);
                    }
                    scene.check(doom.isDown(0) && !doom.isDown(1), "The arrow and nine blows");
                    scene.check(doom.hole().phase(0).glow() < 0.8, "No flicker");
                });
        scene.after(
                RISEN + 262,
                () -> {
                    BlackHole hole = doom.hole();
                    ForceField pull = doom.field();
                    var beam = doom.beam();
                    scene.check(hole.phase(0).sphere() < size[0], "No shrink");
                    scene.check(beam != null && !beam.over(), "One hand ended the beam");
                    for (int i = 0; i < 10; i++) {
                        doom.strike(boss, 1);
                    }
                    scene.check(
                            hole.isCollapsing() && !pull.isActive(), "Doom outlasted both hands");
                    scene.check(beam.over() && !doom.casting(), "Beam outlasted both hands");
                    scene.check(!boss.isWeak() && boss.loop().isEmpty(), "She fell with the hands");
                    scene.check(boss.attacks().cast("fists") == null, "She can't go on");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "wound", timeoutTicks = 250)
    public void aRestartLeavesNeitherHandsNorHole(GameTestHelper helper) {
        Scene scene = new Scene(helper, 428);
        scene.player(0, 0);
        Boss boss = ordered(scene, "rising_hands", "{}");
        CompoundTag saved = new CompoundTag();
        scene.after(
                RISEN + 8,
                () -> {
                    BlackHole hole = doom(boss).hole();
                    ForceField pull = doom(boss).field();
                    boss.saveWithoutId(saved);
                    boss.discard();
                    scene.check(hole.isRemoved() && !pull.isActive(), "Doom outlived her");
                });
        Boss[] back = new Boss[1];
        scene.after(
                RISEN + 12,
                () -> {
                    back[0] = Bosses.type("celophane").create(scene.level);
                    back[0].load(saved);
                    back[0].setNoAi(true);
                    scene.level.addFreshEntity(back[0]);
                    scene.keep(back[0]);
                });
        scene.after(
                RISEN + 20,
                () -> {
                    scene.check(
                            !doom(back[0]).casting() && fists(scene).isEmpty(),
                            "The hands came back");
                    scene.check(
                            ForceFields.near(scene.level, back[0].position(), 64).isEmpty(),
                            "The pull came back");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "wound", timeoutTicks = 200)
    public void theLastFighterLeavesDuringDoom(GameTestHelper helper) {
        Scene scene = new Scene(helper, 429);
        ServerPlayer player = scene.player(0, 0);
        Boss boss = ordered(scene, "rising_hands", "{}");
        scene.after(CAST - 1, () -> boss.fight().join(player.getUUID(), scene.level.getGameTime()));
        BlackHole[] hole = new BlackHole[1];
        ForceField[] pull = new ForceField[1];
        scene.after(
                RISEN + 6,
                () -> {
                    hole[0] = doom(boss).hole();
                    pull[0] = doom(boss).field();
                    scene.leave(player);
                });
        scene.after(
                RISEN + 10,
                () -> {
                    scene.check(hole[0].isCollapsing() && !pull[0].isActive(), "Doom stayed");
                    scene.check(
                            fists(scene).stream().noneMatch(AttackEffect::isPickable),
                            "Hands stayed");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "wound", timeoutTicks = 200)
    public void theEndOfHerLifeEndsTheCast(GameTestHelper helper) {
        Scene scene = new Scene(helper, 430);
        ServerPlayer player = scene.player(0, 0);
        Boss boss = ordered(scene, "rising_hands", "{}");
        scene.after(
                RISEN + 6,
                () -> {
                    BlackHole hole = doom(boss).hole();
                    ForceField pull = doom(boss).field();
                    scene.hit(boss, player, 100000);
                    scene.check(hole.isCollapsing() && !pull.isActive(), "Doom outlived her");
                    scene.check(
                            fists(scene).stream().noneMatch(AttackEffect::isPickable),
                            "Hands stayed");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "wound", timeoutTicks = 200)
    public void sheVanishesWhileTheHandsAreUp(GameTestHelper helper) {
        Scene scene = new Scene(helper, 431);
        scene.player(0, 0);
        Boss boss = ordered(scene, "rising_hands", "{}");
        scene.after(
                RISEN + 6,
                () -> {
                    BlackHole hole = doom(boss).hole();
                    ForceField pull = doom(boss).field();
                    boss.vanish(60);
                    scene.check(hole.isCollapsing() && !pull.isActive(), "Doom stayed behind");
                    scene.check(
                            fists(scene).stream().noneMatch(AttackEffect::isPickable),
                            "Hands stayed");
                    scene.end();
                });
    }
}
