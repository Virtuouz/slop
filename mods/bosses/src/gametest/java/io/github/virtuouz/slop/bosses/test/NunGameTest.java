package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.BossProp;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.bosses.follower.Follower;
import io.github.virtuouz.slop.bosses.morwenna.DanceSettings;
import io.github.virtuouz.slop.bosses.morwenna.EmberBall;
import io.github.virtuouz.slop.bosses.morwenna.MorwennaBehavior;
import io.github.virtuouz.slop.bosses.morwenna.MorwennaConfig;
import io.github.virtuouz.slop.bosses.morwenna.NunSettings;
import io.github.virtuouz.slop.bosses.morwenna.TeleportSettings;
import io.github.virtuouz.slop.bosses.morwenna.VeilThread;
import io.github.virtuouz.slop.core.api.combat.Called;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Morwenna's three nuns: their spells, their fall and how she raises them. */
public final class NunGameTest implements FabricGameTest {
    private static final int ARRIVED = Scene.ARRIVED;

    /**
     * A Morwenna who neither dances nor leaves by herself, with these nuns casting: by their
     * numbers in {@code describe}, the ember, the chain and the veil.
     *
     * @param reviveDelay how long a nun lies before she is raised
     */
    private static Boss morwenna(Scene scene, double reviveDelay) {
        Boss boss = scene.boss("morwenna", 0, 0);
        quiet(boss, reviveDelay);
        return boss;
    }

    private static void quiet(Boss boss, double reviveDelay) {
        DanceSettings d = DanceSettings.DEFAULT;
        TeleportSettings t = TeleportSettings.DEFAULT;
        NunSettings n = NunSettings.DEFAULT;
        ((MorwennaBehavior) boss.behavior())
                .setConfig(
                        new MorwennaConfig(
                                new DanceSettings(
                                        d.beatSeconds(),
                                        d.fastBeatSeconds(),
                                        d.seconds(),
                                        600,
                                        d.pauseSeconds(),
                                        d.recoverySeconds(),
                                        d.range(),
                                        d.swayDegrees(),
                                        d.ringRadius(),
                                        d.ringPillars(),
                                        d.pillar()),
                                new TeleportSettings(
                                        t.downSeconds(),
                                        t.goneSeconds(),
                                        t.upSeconds(),
                                        t.pauseSeconds(),
                                        t.closeRange(),
                                        600,
                                        1,
                                        t.minDistance(),
                                        t.maxDistance(),
                                        t.arenaRadius(),
                                        t.poolSeconds(),
                                        t.poolRadius(),
                                        t.poolDamage(),
                                        t.decoys(),
                                        t.answerRadius(),
                                        t.answerPauseSeconds()),
                                new NunSettings(
                                        n.spellRange(),
                                        n.emberDamage(),
                                        n.emberSpeed(),
                                        n.emberFireSeconds(),
                                        n.chainRadius(),
                                        n.chainWarnSeconds(),
                                        n.chainSlowSeconds(),
                                        n.chainRestSeconds(),
                                        n.veilShare(),
                                        n.veilSeconds(),
                                        n.veilRestSeconds(),
                                        reviveDelay)));
    }

    private static Follower nun(Boss boss, String name) {
        return boss.followers().all().stream()
                .filter(each -> each.kind().name().equals("nun_" + name))
                .findFirst()
                .orElseThrow(() -> new AssertionError("No nun of the " + name));
    }

    private static void fell(Scene scene, Boss boss, ServerPlayer player, String name) {
        Follower nun = nun(boss, name);
        nun.invulnerableTime = 0;
        nun.hurt(scene.level.damageSources().playerAttack(player), 500);
    }

    /** Out of the way of the other two spells. */
    private static void only(Scene scene, Boss boss, ServerPlayer player, String name) {
        for (String other : List.of("ember", "chain", "veil")) {
            if (!other.equals(name)) {
                fell(scene, boss, player, other);
            }
        }
    }

    private static <T extends Entity> List<T> near(Scene scene, Class<T> type) {
        return scene.level.getEntitiesOfClass(type, new AABB(scene.floor).inflate(40));
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 300)
    public void theyKneelBesideHerAndFallOneByOne(GameTestHelper helper) {
        Scene scene = new Scene(helper, 180);
        ServerPlayer player = scene.player(0, 30);
        Boss boss = morwenna(scene, 600);
        scene.after(
                ARRIVED,
                () -> {
                    scene.check(boss.followers().up() == 3, "Three nuns");
                    float health = boss.getHealth();
                    fell(scene, boss, player, "ember");
                    scene.check(nun(boss, "ember").isDown(), "Fallen");
                    scene.check(boss.followers().up() == 2, "The others stay");
                    scene.near(boss.getHealth(), health, 0.01, "Nothing of hers is lost");
                });
        scene.after(
                ARRIVED + 100,
                () -> {
                    scene.check(nun(boss, "ember").isDown(), "Her cloak stays");
                    scene.check(near(scene, ItemEntity.class).isEmpty(), "No drops to farm");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 300)
    public void theEmberFliesStraightAndBurns(GameTestHelper helper) {
        Scene scene = new Scene(helper, 181);
        ServerPlayer player = scene.player(0, 14);
        Boss boss = morwenna(scene, 600);
        List<Integer> seen = new ArrayList<>();
        scene.after(ARRIVED, () -> only(scene, boss, player, "ember"));
        helper.onEachTick(() -> {
            if (!near(scene, EmberBall.class).isEmpty()) {
                seen.add(1);
            }
            if (!seen.isEmpty() && player.getHealth() < player.getMaxHealth()) {
                String message =
                        player.getLastDamageSource().getLocalizedDeathMessage(player).getString();
                if (message.contains("Nun of the Ember") || message.contains("nun_ember")) {
                    scene.check(seen.size() > 10, "Slow enough to step aside: " + seen.size());
                    scene.end();
                }
            }
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 300)
    public void theChainSlowsWhoStaysInTheCircleAndNotAtOnceAgain(GameTestHelper helper) {
        Scene scene = new Scene(helper, 182);
        ServerPlayer player = scene.player(0, 12);
        Boss boss = morwenna(scene, 600);
        List<Long> slowed = new ArrayList<>();
        boolean[] was = new boolean[1];
        scene.after(ARRIVED, () -> only(scene, boss, player, "chain"));
        helper.onEachTick(() -> {
            boolean now = player.hasEffect(MobEffects.MOVEMENT_SLOWDOWN);
            if (now && !was[0]) {
                slowed.add(scene.level.getGameTime());
                scene.check(!near(scene, BossProp.class).isEmpty(), "Hands reach out");
                scene.near(player.getHealth(), player.getMaxHealth(), 0.01, "Not hurt");
            }
            was[0] = now;
        });
        scene.after(
                ARRIVED + 220,
                () -> {
                    scene.check(slowed.size() >= 1, "Slowed");
                    for (int i = 1; i < slowed.size(); i++) {
                        // Two seconds of it, and five of rest.
                        scene.check(slowed.get(i) - slowed.get(i - 1) >= 140, "Rest: " + slowed);
                    }
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 300)
    public void theVeilShieldsHerUntilItIsBroken(GameTestHelper helper) {
        Scene scene = new Scene(helper, 183);
        ServerPlayer player = scene.player(10, 12);
        Boss boss = morwenna(scene, 600);
        float[] taken = new float[2];
        scene.after(
                ARRIVED,
                () -> {
                    float health = boss.getHealth();
                    scene.hit(boss, player, 20);
                    taken[0] = health - boss.getHealth();
                    only(scene, boss, player, "veil");
                });
        scene.after(
                ARRIVED + 60,
                () -> {
                    scene.check(near(scene, VeilThread.class).size() == 1, "The thread");
                    float health = boss.getHealth();
                    scene.hit(boss, player, 20);
                    taken[1] = health - boss.getHealth();
                    // A little less than half comes through: armor takes more of a small hit.
                    scene.near(taken[1], taken[0] / 2, taken[0] / 10, "Half of " + taken[0]);
                    VeilThread thread = near(scene, VeilThread.class).get(0);
                    Vec3 middle = thread.position().add(thread.reach().scale(0.25));
                    scene.move(player, new Vec3(middle.x, scene.floor.getY() + 1, middle.z));
                });
        scene.after(
                ARRIVED + 70,
                () -> {
                    scene.check(near(scene, VeilThread.class).isEmpty(), "Broken");
                    float health = boss.getHealth();
                    scene.hit(boss, player, 20);
                    scene.near(health - boss.getHealth(), taken[0], 0.05, "Whole again");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 300)
    public void theThreadEndsWithItsNun(GameTestHelper helper) {
        Scene scene = new Scene(helper, 184);
        ServerPlayer player = scene.player(10, 12);
        Boss boss = morwenna(scene, 600);
        scene.after(ARRIVED, () -> only(scene, boss, player, "veil"));
        scene.after(
                ARRIVED + 60,
                () -> {
                    scene.check(near(scene, VeilThread.class).size() == 1, "The thread");
                    fell(scene, boss, player, "veil");
                });
        scene.after(
                ARRIVED + 63,
                () -> {
                    scene.check(near(scene, VeilThread.class).isEmpty(), "Gone with her");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 100)
    public void oneNunCastsAtATime(GameTestHelper helper) {
        Scene scene = new Scene(helper, 185);
        ServerPlayer player = scene.player(0, 12);
        player.setInvulnerable(true);
        ServerPlayer second = scene.player(4, 12);
        second.setInvulnerable(true);
        Boss boss = morwenna(scene, 600);
        Set<String> cast = new HashSet<>();
        helper.onEachTick(() -> {
            List<Follower> casting =
                    boss.followers().all().stream()
                            .filter(nun -> nun.animation().equals("cast"))
                            .toList();
            scene.check(casting.size() <= 1, "One at a time: " + casting.size());
            casting.forEach(nun -> cast.add(nun.kind().name()));
        });
        scene.after(ARRIVED + 2, () -> scene.check(boss.followers().up() == 3, "Three"));
        scene.after(
                99,
                () -> {
                    scene.check(!cast.isEmpty(), "They do cast");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void sheRaisesAFallenNun(GameTestHelper helper) {
        Scene scene = new Scene(helper, 186);
        ServerPlayer player = scene.player(0, 30);
        Boss boss = morwenna(scene, 1);
        Set<String> played = new HashSet<>();
        scene.after(ARRIVED, () -> fell(scene, boss, player, "chain"));
        helper.onEachTick(() -> {
            if (boss.animation().startsWith("revive")) {
                played.add(boss.animation());
            }
        });
        scene.after(
                ARRIVED + 40,
                () -> {
                    scene.check(boss.followers().isReviving(), "She stoops over the cloak");
                    scene.check(nun(boss, "chain").isDown(), "Not yet up");
                });
        scene.after(
                ARRIVED + 120,
                () -> {
                    scene.check(!nun(boss, "chain").isDown(), "Up again");
                    Follower chain = nun(boss, "chain");
                    scene.near(chain.getHealth(), chain.getMaxHealth() / 2, 0.01, "Half");
                    scene.check(played.size() == 3, "All three: " + played);
                    fell(scene, boss, player, "ember");
                });
        scene.after(
                ARRIVED + 240,
                () -> {
                    scene.check(nun(boss, "ember").isDown(), "Not again so soon");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 300)
    public void enoughDamageBreaksTheRaisingOff(GameTestHelper helper) {
        Scene scene = new Scene(helper, 187);
        ServerPlayer player = scene.player(0, 30);
        Boss boss = morwenna(scene, 1);
        scene.after(ARRIVED, () -> fell(scene, boss, player, "chain"));
        scene.after(
                ARRIVED + 40,
                () -> {
                    scene.check(boss.followers().isReviving(), "Raising");
                    scene.hit(boss, player, boss.getMaxHealth() * 0.15F);
                    scene.check(!boss.followers().isReviving(), "Broken off");
                    scene.check(boss.animation().isEmpty(), "She stands");
                });
        scene.after(
                ARRIVED + 120,
                () -> {
                    scene.check(nun(boss, "chain").isDown(), "Stays down");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 300)
    public void lateInTheFightSheRaisesAll(GameTestHelper helper) {
        Scene scene = new Scene(helper, 188);
        ServerPlayer player = scene.player(0, 30);
        Boss boss = morwenna(scene, 2);
        scene.after(
                ARRIVED,
                () -> {
                    fell(scene, boss, player, "ember");
                    fell(scene, boss, player, "chain");
                    boss.setHealth(boss.getMaxHealth() * 0.2F);
                });
        scene.after(
                ARRIVED + 140,
                () -> {
                    scene.check(boss.followers().up() == 3, "All three: " + boss.followers().up());
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void theyDieWithHer(GameTestHelper helper) {
        Scene scene = new Scene(helper, 189);
        ServerPlayer player = scene.player(0, 30);
        Boss boss = morwenna(scene, 600);
        scene.after(
                ARRIVED,
                () -> {
                    fell(scene, boss, player, "ember");
                    boss.kill();
                });
        scene.after(
                ARRIVED + 5,
                () -> {
                    scene.check(boss.followers().up() == 0, "All down");
                    scene.check(boss.followers().all().size() == 3, "Three cloaks");
                });
        scene.after(
                ARRIVED + 120,
                () -> {
                    scene.check(boss.isRemoved(), "She is gone");
                    scene.check(near(scene, Follower.class).isEmpty(), "And so are they");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void theyComeBackAsTheyWereAfterARestart(GameTestHelper helper) {
        Scene scene = new Scene(helper, 190);
        ServerPlayer player = scene.player(0, 30);
        Boss boss = morwenna(scene, 1);
        CompoundTag saved = new CompoundTag();
        Boss[] back = new Boss[1];
        scene.after(ARRIVED, () -> fell(scene, boss, player, "chain"));
        scene.after(
                ARRIVED + 40,
                () -> {
                    scene.check(boss.followers().isReviving(), "Raising");
                    boss.saveWithoutId(saved);
                    boss.discard();
                });
        scene.after(
                ARRIVED + 45,
                () -> {
                    scene.check(near(scene, Follower.class).isEmpty(), "Gone with her");
                    back[0] = Bosses.type("morwenna").create(scene.level);
                    back[0].load(saved);
                    quiet(back[0], 1);
                    scene.level.addFreshEntity(back[0]);
                    scene.keep(back[0]);
                });
        scene.after(
                ARRIVED + 52,
                () -> {
                    scene.check(back[0].followers().all().size() == 3, "Three");
                    scene.check(nun(back[0], "chain").isDown(), "Her cloak");
                    scene.check(back[0].followers().isReviving(), "Still being raised");
                });
        scene.after(
                ARRIVED + 130,
                () -> {
                    scene.check(back[0].followers().up() == 3, "Up");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void theyGoThroughThePoolWithHer(GameTestHelper helper) {
        Scene scene = new Scene(helper, 191);
        ServerPlayer player = scene.player(0, 30);
        Boss boss = morwenna(scene, 600);
        boss.getRandom().setSeed(353);
        Vec3[] stood = new Vec3[1];
        scene.after(
                ARRIVED,
                () -> {
                    boss.fight().join(player.getUUID(), scene.level.getGameTime());
                    scene.move(player, boss.position().add(0, 0, 6));
                    // A fallen one goes along too, or she couldn't raise her.
                    fell(scene, boss, player, "chain");
                    stood[0] = boss.position();
                    scene.check(boss.behavior().perform(boss, "teleport"), "Leaves");
                });
        scene.after(
                ARRIVED + 20,
                () -> {
                    scene.check(boss.isGone(), "She is gone");
                    Follower ember = nun(boss, "ember");
                    scene.check(ember.isInvisible(), "And so is her nun");
                    float health = ember.getHealth();
                    ember.hurt(scene.level.damageSources().playerAttack(player), 5);
                    scene.near(ember.getHealth(), health, 0.01, "Out of reach");
                });
        scene.after(
                ARRIVED + 55,
                () -> {
                    scene.check(boss.position().distanceTo(stood[0]) > 4.9, "She is elsewhere");
                    inTheirPlaces(scene, boss, boss.yBodyRot, 0.1);
                    scene.check(!nun(boss, "ember").isInvisible(), "Seen again");
                    scene.check(nun(boss, "chain").isDown(), "Her cloak lies there");
                    scene.check(boss.followers().reviveNow(2), "To be raised");
                    scene.end();
                });
    }

    /** Where each kneels: to her right, up and ahead of her, as in {@code FollowerKinds}. */
    private static void inTheirPlaces(Scene scene, Boss boss, float yaw, double slack) {
        Map<String, Vec3> places =
                Map.of(
                        "ember", new Vec3(3.2, 0, 0.8),
                        "chain", new Vec3(-3.2, 0, 0.8),
                        "veil", new Vec3(-0.8, 0, 3.4));
        Vec3 front = Vec3.directionFromRotation(0, yaw);
        places.forEach((name, place) -> {
            Vec3 to =
                    boss.position()
                            .add(front.scale(place.z))
                            .add(-front.z * place.x, 0, front.x * place.x);
            scene.near(nun(boss, name).position().distanceTo(to), 0, slack, "Place of " + name);
        });
    }

    /** She turns, and they are hit, pushed and blown at: they stay where they belong. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void theyKeepTheirPlacesWhateverHappens(GameTestHelper helper) {
        Scene scene = new Scene(helper, 488);
        // Farther than they cast.
        ServerPlayer player = scene.player(0, 23);
        Boss boss = scene.still("morwenna", 0, 0);
        quiet(boss, 600);
        boss.getRandom().setSeed(353);
        int[] tick = new int[1];
        float[] yaw = new float[2];
        helper.onEachTick(() -> {
            // It may run once more after the end, when she is gone.
            if (++tick[0] < ARRIVED || boss.isRemoved()) {
                return;
            }
            // As this runs between two ticks of hers, they are where she looked a tick ago.
            if (tick[0] > ARRIVED + 1) {
                // Three degrees are a sixth of a block here.
                inTheirPlaces(scene, boss, yaw[0], 0.2);
            }
            yaw[0] = boss.yBodyRot;
            if (tick[0] < ARRIVED + 90) {
                yaw[0] += 3;
                boss.setYRot(yaw[0]);
                boss.setYHeadRot(yaw[0]);
                boss.setYBodyRot(yaw[0]);
            }
            for (Follower nun : boss.followers().all()) {
                nun.knockback(2, 1, 0);
                nun.push(player);
                nun.push(1, 1, 1);
                nun.setDeltaMovement(1, 0.5, 0);
            }
            if (tick[0] == ARRIVED + 30) {
                Vec3 at = nun(boss, "veil").position().add(1, 0.5, 0);
                scene.level.explode(player, at.x, at.y, at.z, 2, Level.ExplosionInteraction.NONE);
            }
        });
        scene.after(
                ARRIVED + 100,
                () -> {
                    scene.check(boss.followers().up() == 3, "Three");
                    scene.check(
                            nun(boss, "veil").getHealth() < nun(boss, "veil").getMaxHealth(),
                            "Their health is their own");
                    scene.end();
                });
    }

    /** She turns to a cloak and stoops; the cloak doesn't run from her around in a circle. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 300)
    public void sheTurnsToWhomSheRaises(GameTestHelper helper) {
        Scene scene = new Scene(helper, 489);
        // Farther than they cast.
        ServerPlayer player = scene.player(0, 23);
        Boss boss = morwenna(scene, 600);
        boss.getRandom().setSeed(353);
        Vec3[] lay = new Vec3[1];
        scene.after(
                ARRIVED,
                () -> {
                    fell(scene, boss, player, "ember");
                    scene.check(boss.behavior().perform(boss, "revive"), "Raises");
                    lay[0] = nun(boss, "ember").position();
                });
        scene.after(
                ARRIVED + 50,
                () -> {
                    Vec3 cloak = nun(boss, "ember").position();
                    scene.check(cloak.distanceTo(lay[0]) < 0.3, "It waits");
                    Vec3 way = cloak.subtract(boss.position()).normalize();
                    double ahead = way.dot(Vec3.directionFromRotation(0, boss.getYRot()));
                    scene.check(ahead > 0.95, "Before her: " + ahead);
                });
        scene.after(
                ARRIVED + 140,
                () -> {
                    scene.check(boss.followers().up() == 3, "Up again");
                    inTheirPlaces(scene, boss, boss.yBodyRot, 0.1);
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void aRestartInThePoolBringsThemUpWithHer(GameTestHelper helper) {
        Scene scene = new Scene(helper, 490);
        ServerPlayer player = scene.player(0, 6);
        Boss boss = morwenna(scene, 600);
        boss.getRandom().setSeed(353);
        CompoundTag saved = new CompoundTag();
        Boss[] back = new Boss[1];
        scene.after(
                ARRIVED,
                () -> {
                    boss.fight().join(player.getUUID(), scene.level.getGameTime());
                    scene.check(boss.behavior().perform(boss, "teleport"), "Leaves");
                });
        scene.after(
                ARRIVED + 20,
                () -> {
                    scene.check(boss.isGone(), "Gone");
                    boss.saveWithoutId(saved);
                    boss.discard();
                });
        scene.after(
                ARRIVED + 25,
                () -> {
                    back[0] = Bosses.type("morwenna").create(scene.level);
                    back[0].load(saved);
                    quiet(back[0], 600);
                    scene.level.addFreshEntity(back[0]);
                    scene.keep(back[0]);
                });
        scene.after(
                ARRIVED + 90,
                () -> {
                    scene.check(!back[0].isGone(), "Risen");
                    scene.check(back[0].followers().up() == 3, "Three");
                    inTheirPlaces(scene, back[0], back[0].yBodyRot, 0.1);
                    scene.end();
                });
    }

    /** They belong to the fight and not to the world, and only to the bride. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void onlyHerFirstLifeHasThem(GameTestHelper helper) {
        Scene scene = new Scene(helper, 493);
        Boss boss = morwenna(scene, 600);
        Boss[] later = new Boss[1];
        scene.after(
                ARRIVED,
                () -> {
                    scene.check(boss.followers().up() == 3, "Three");
                    for (Follower nun : boss.followers().all()) {
                        scene.check(Called.is(nun), "Called: " + nun.kind().name());
                    }
                    later[0] = Bosses.type("morwenna").create(scene.level);
                    later[0].moveTo(boss.position());
                    later[0].inherit(boss.heritage(1), null);
                    boss.discard();
                    scene.level.addFreshEntity(later[0]);
                    scene.keep(later[0]);
                });
        scene.after(
                ARRIVED + 60,
                () -> {
                    scene.check(later[0].life().followers(), "No file takes them away");
                    scene.check(later[0].followers().count() == 0, "None in a later life");
                    scene.check(
                            scene.level
                                    .getEntitiesOfClass(
                                            Follower.class, new AABB(scene.floor).inflate(30))
                                    .isEmpty(),
                            "And none is left");
                    scene.end();
                });
    }
}
