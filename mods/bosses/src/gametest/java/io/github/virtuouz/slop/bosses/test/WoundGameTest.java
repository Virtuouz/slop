package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.attack.AttackEffect;
import io.github.virtuouz.slop.bosses.attack.Ending;
import io.github.virtuouz.slop.bosses.attack.FightFiles;
import io.github.virtuouz.slop.bosses.celophane.CelophaneFight;
import io.github.virtuouz.slop.bosses.celophane.DoomFight;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.wound.Wounds;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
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

    @GameTest(template = EMPTY_STRUCTURE, batch = "wound", timeoutTicks = 600)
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
        // Six rings, the last after five beats, and it strikes 36 ticks later.
        scene.after(
                CAST + 1 + 60 + 36 + 20,
                () -> scene.check(uppercuts(scene).size() == 2, "It doesn't end with uppercuts"));
        scene.after(
                CAST + 370,
                () -> {
                    scene.check(boss.attacks().running().isEmpty(), "It never ends");
                    scene.check(fists(scene).isEmpty(), "Something is left of it");
                    scene.end();
                });
    }

    // The first uppercut's ring shows as the one fist strikes, the second one's 14 ticks later.
    private static final int UP = FALLS + 34;
    private static final int UP_AGAIN = UP + 14;
    private static final double UP_RADIUS = 5.6;
    private static final String TWO_UPPERCUTS =
            "{\"fists\": 1, \"fists_per_player\": 0, \"uppercuts\": {\"fists\": 2}}";

    private static List<AttackEffect> uppercuts(Scene scene) {
        return fists(scene).stream().filter(one -> Wounds.lookOf(one.shape()).flat()).toList();
    }

    private static Boss volley(Scene scene) {
        Boss boss = scene.still("celophane", 0, -12);
        boss.attacks()
                .setRules(
                        FightFiles.with(
                                SlopBosses.id("celophane"),
                                ONE.replace(
                                        "{\"fists\": 1, \"fists_per_player\": 0}", TWO_UPPERCUTS)));
        scene.after(
                CAST,
                () -> {
                    String why = boss.attacks().cast("fists");
                    scene.check(why == null, "No fists: " + why);
                });
        return boss;
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "wound", timeoutTicks = 300)
    public void anUppercutThrowsUpWhoStandsOnIt(GameTestHelper helper) {
        Scene scene = new Scene(helper, 426);
        ServerPlayer inside = scene.player(0, 6);
        ServerPlayer outside = scene.player(8, 6);
        Boss boss = volley(scene);
        scene.after(FALLS - 4, () -> scene.move(inside, scene.spot(0, 18)));
        scene.after(FALLS - 4, () -> scene.move(outside, scene.spot(10, 18)));
        scene.after(
                UP - 4,
                () -> {
                    List<AttackEffect> both = uppercuts(scene);
                    scene.check(both.size() == 2, "Uppercuts: " + both.size());
                    double apart = both.get(0).position().distanceTo(both.get(1).position());
                    scene.check(apart >= UP_RADIUS * 2 + 1.4, "Too near: " + apart);
                    AttackEffect first =
                            both.get(0).age() > both.get(1).age() ? both.get(0) : both.get(1);
                    Vec3 at = first.position();
                    double step = 0.05 + Math.ulp((float) at.x) + Math.ulp((float) at.z);
                    inside.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
                    inside.setHealth(200);
                    inside.invulnerableTime = 0;
                    Vec3 away =
                            at.subtract(
                                            both.get(0) == first
                                                    ? both.get(1).position()
                                                    : both.get(0).position())
                                    .normalize();
                    scene.move(inside, at.add(away.scale(UP_RADIUS - step)));
                    scene.move(outside, at.add(away.scale(UP_RADIUS + step)));
                });
        scene.after(
                UP + 2,
                () -> {
                    scene.check(inside.getHealth() <= 152.5F, "Health: " + inside.getHealth());
                    scene.check(
                            inside.getDeltaMovement().y > 0.7,
                            "Not thrown up: " + inside.getDeltaMovement());
                    scene.check(
                            outside.getHealth() == outside.getMaxHealth(), "Hurt beside the ring");
                    scene.check(!doom(boss).casting(), "They cast Doom");
                    scene.end();
                });
    }

    private static DoomFight doom(Boss boss) {
        return ((CelophaneFight) boss.behavior()).doom();
    }

    /** However hard they are hit, they stay for their time. Then they go, and she with them. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "wound", timeoutTicks = 500)
    public void theUppercutsStayStuckAndAreHers(GameTestHelper helper) {
        Scene scene = new Scene(helper, 427);
        ServerPlayer player = scene.player(0, 6);
        player.setInvulnerable(true);
        Boss boss = volley(scene);
        List<AttackEffect> hands = new ArrayList<>();
        scene.after(
                UP_AGAIN + 6,
                () -> {
                    hands.addAll(uppercuts(scene));
                    scene.check(hands.size() == 2, "Uppercuts: " + hands.size());
                    scene.check(boss.loop().equals("arms_held"), "Loop: " + boss.loop());
                    for (AttackEffect hand : hands) {
                        for (int i = 1; i <= 15; i++) {
                            float before = boss.getHealth();
                            boss.invulnerableTime = 0;
                            hand.hurt(scene.level.damageSources().playerAttack(player), 5);
                            scene.check(boss.getHealth() < before, "Blow " + i + " did nothing");
                        }
                        scene.check(hand.stage() == 15, "Hits: " + hand.stage());
                    }
                });
        float[] health = new float[1];
        scene.after(
                UP_AGAIN + 40,
                () -> {
                    // A real arrow, high up on the arm.
                    health[0] = boss.getHealth();
                    boss.invulnerableTime = 0;
                    Vec3 at = hands.get(0).position().add(0, 11, 0);
                    Arrow arrow =
                            new Arrow(
                                    scene.level,
                                    player,
                                    new ItemStack(Items.ARROW),
                                    new ItemStack(Items.BOW));
                    arrow.setPos(at.add(6, 0, 0));
                    arrow.shoot(-1, 0, 0, 3, 0);
                    scene.level.addFreshEntity(arrow);
                });
        scene.after(
                UP_AGAIN + 48,
                () ->
                        scene.check(
                                boss.getHealth() < health[0] && hands.get(0).stage() == 16,
                                "The arrow did nothing"));
        scene.after(
                UP + 138,
                () -> {
                    for (AttackEffect hand : hands) {
                        scene.check(hand.stage() < Wounds.LETS_GO, "Gone before its time");
                    }
                });
        scene.after(
                UP_AGAIN + 143,
                () -> {
                    for (AttackEffect hand : hands) {
                        scene.check(hand.stage() >= Wounds.LETS_GO, "Still stuck");
                        double back = Wounds.lookOf(hand.shape()).times().back();
                        scene.check(Math.abs(back - 1.3 / 2.5) < 0.01, "Goes home in " + back);
                    }
                    scene.check(!doom(boss).casting(), "They cast Doom");
                    scene.check(boss.animation().equals("arms_out"), "Plays " + boss.animation());
                });
        scene.after(
                UP_AGAIN + 205,
                () -> {
                    scene.check(boss.attacks().running().isEmpty(), "Still going on");
                    scene.check(boss.loop().isEmpty(), "Loop: " + boss.loop());
                    scene.check(fists(scene).isEmpty(), "Something is left of it");
                    scene.end();
                });
    }

    /** Doom can come at once in her last phase: a cry lets go of her hands. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "wound", timeoutTicks = 500)
    public void aNewPhaseFreesHerAndBringsHerOwnDoom(GameTestHelper helper) {
        Scene scene = new Scene(helper, 428);
        ServerPlayer player = scene.player(0, 6);
        player.setInvulnerable(true);
        Boss boss = scene.still("celophane", 0, -12);
        boss.attacks()
                .setRules(
                        FightFiles.with(
                                SlopBosses.id("celophane"),
                                ONE.replace("\"doom\": {\"off\": true}", "\"doom\": {}")
                                        .replace("\"first_pause_seconds\": 600, ", "")
                                        .replace(
                                                "{\"fists\": 1, \"fists_per_player\": 0}",
                                                TWO_UPPERCUTS)));
        scene.after(CAST, () -> boss.attacks().cast("fists"));
        scene.after(
                UP_AGAIN + 10,
                () -> {
                    scene.check(uppercuts(scene).size() == 2, "Uppercuts missing");
                    boss.setHealth(boss.getMaxHealth() * 0.31F);
                    scene.hit(boss, player, boss.getMaxHealth() * 0.05F);
                });
        scene.after(
                UP_AGAIN + 20,
                () -> {
                    scene.check(uppercuts(scene).size() == 2, "They went with the cry");
                    scene.check(boss.loop().isEmpty(), "Her arms stay in: " + boss.loop());
                });
        scene.after(
                UP_AGAIN + 220,
                () -> {
                    scene.check(doom(boss).casting(), "No Doom from her own hands");
                    scene.check(uppercuts(scene).isEmpty(), "Uppercuts left over");
                    scene.end();
                });
    }
}
