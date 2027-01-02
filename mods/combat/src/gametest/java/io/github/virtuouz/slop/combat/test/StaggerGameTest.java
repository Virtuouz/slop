package io.github.virtuouz.slop.combat.test;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.combat.api.Stamina;
import io.github.virtuouz.slop.combat.impl.Knockdown;
import io.github.virtuouz.slop.combat.impl.Rolls;
import io.github.virtuouz.slop.combat.impl.StaggerBars;
import io.github.virtuouz.slop.combat.impl.Swings;
import io.github.virtuouz.slop.combat.impl.TestCombatConfig;
import io.github.virtuouz.slop.combat.impl.net.AttackMessage;
import io.github.virtuouz.slop.combat.impl.net.StaggerMessage;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import io.github.virtuouz.slop.core.api.combat.StaggerTarget;
import io.github.virtuouz.slop.core.api.combat.WeakStates;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Stagger bars as the server keeps them. The test data tags the pig as staggerable, for a boss that
 * walks without breaking anything.
 */
public final class StaggerGameTest implements FabricGameTest {
    private static final Vec3 PLAYER = new Vec3(3.5, 2, 1.5);
    private static final Vec3 NEAR = new Vec3(3.5, 2, 3.5);

    // A mob with this tag has a bar of 30 points from a mod.
    static final String REGISTERED = "slop_stagger_test";

    private static final Map<Entity, Integer> FULL = new HashMap<>();
    private static final Map<Entity, List<String>> STATES = new HashMap<>();

    static {
        Stagger.register(
                ResourceLocation.fromNamespaceAndPath("slop_combat_test", "bar"),
                mob ->
                        !mob.getTags().contains(REGISTERED)
                                ? null
                                : new StaggerTarget() {
                                    @Override
                                    public double capacity(Mob asked) {
                                        return 30;
                                    }

                                    @Override
                                    public void onFull(Mob full) {
                                        FULL.merge(full, 1, Integer::sum);
                                    }
                                });
        WeakStates.STARTED.register(entity -> note(entity, "started"));
        WeakStates.ENDED.register(entity -> note(entity, "ended"));
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void hammerFellsZombieAndCannotChain(GameTestHelper h) {
        var by = player(h);
        by.setItemSlot(EquipmentSlot.MAINHAND, Items.BLAZE_ROD.getDefaultInstance());
        for (int z = 0; z < 7; z++) h.setBlock(3, 1, z, Blocks.STONE);
        var zombie = mob(h, EntityType.ZOMBIE, NEAR);
        zombie.setOnGround(true);
        h.runAfterDelay(
                2,
                () -> {
                    h.assertTrue(Swings.attack(by, 1, AttackMessage.LIGHT), "first swing");
                    h.runAfterDelay(2, () -> Swings.hits(by, 1, List.of(zombie.getId())));
                });
        h.runAfterDelay(
                10,
                () -> {
                    h.assertTrue(
                            Knockdown.points(zombie) == 20 && !Knockdown.active(zombie),
                            "first " + Knockdown.points(zombie));
                    zombie.setOnGround(true);
                    h.assertTrue(Swings.attack(by, 2, AttackMessage.LIGHT), "second swing");
                    h.runAfterDelay(2, () -> Swings.hits(by, 2, List.of(zombie.getId())));
                });
        h.runAfterDelay(
                24,
                () -> {
                    h.assertTrue(
                            Knockdown.low(zombie) && zombie.getBbHeight() < 1,
                            "hammer did not flatten zombie " + Knockdown.motion(zombie));
                    h.assertTrue(
                            Math.abs(zombie.position().distanceTo(h.absoluteVec(NEAR)) - 2) < .2,
                            "too far");
                });
        h.runAfterDelay(
                49,
                () -> {
                    h.assertFalse(Knockdown.active(zombie), "still down");
                    Stagger.add(zombie, by, 100);
                    h.assertFalse(
                            Knockdown.active(zombie) || Knockdown.points(zombie) > 0, "chained");
                    end(h, by);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void creeperLosesFuseAndStopsAtWall(GameTestHelper h) {
        var by = player(h);
        h.setBlock(3, 1, 3, Blocks.STONE);
        for (int y = 1; y <= 6; y++) h.setBlock(3, y, 4, Blocks.STONE);
        var creeper = h.spawn(EntityType.CREEPER, NEAR);
        creeper.setOnGround(true);
        creeper.ignite();
        Stagger.add(creeper, by, 35);
        h.assertTrue(
                Knockdown.active(creeper) && !creeper.isIgnited() && creeper.getSwellDir() < 0,
                "fuse");
        h.runAfterDelay(
                11,
                () -> {
                    h.assertTrue(
                            creeper.getY() >= h.absoluteVec(NEAR).y - .01
                                    && creeper.getZ() < h.absoluteVec(NEAR).z + .51,
                            "over edge");
                    h.setBlock(3, 3, 3, Blocks.STONE);
                });
        h.runAfterDelay(
                24,
                () -> {
                    h.assertTrue(Knockdown.low(creeper), "stood through roof");
                    h.setBlock(3, 3, 3, Blocks.AIR);
                });
        h.runAfterDelay(
                37,
                () -> {
                    h.assertFalse(Knockdown.active(creeper), "stuck");
                    end(h, by);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void waterCancelsAndAirWaits(GameTestHelper h) {
        var by = player(h);
        h.setBlock(3, 1, 3, Blocks.STONE);
        h.setBlock(3, 2, 3, Blocks.WATER);
        var wet = h.spawn(EntityType.HUSK, NEAR);
        wet.setNoAi(true);
        h.setBlock(6, 1, 3, Blocks.STONE);
        var air = h.spawn(EntityType.HUSK, new Vec3(6.5, 4, 3.5));
        Stagger.add(air, by, 30);
        h.assertFalse(Knockdown.active(air), "fell in air");
        h.runAfterDelay(
                3,
                () -> {
                    h.assertTrue(wet.isInWater(), "dry fixture");
                    Stagger.add(wet, by, 60);
                    h.assertFalse(Knockdown.active(wet) || Knockdown.points(wet) > 0, "wet");
                });
        h.runAfterDelay(
                14,
                () -> {
                    h.assertTrue(Knockdown.active(air), "landing");
                    end(h, by);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void shellBreakUsesOnlyTheBreakingHitAsExcess(GameTestHelper h) {
        var caster = player(h);
        var boss = mob(h, EntityType.WARDEN, NEAR);
        var zombie = mob(h, EntityType.ZOMBIE, NEAR);
        Stagger.add(caster, caster.damageSources().mobAttack(zombie), 17);
        h.assertTrue(Knockdown.points(caster) == 17, "partial bar");
        var source = caster.damageSources().mobAttack(boss);
        Stagger.fill(caster, source, 15);
        var motion = Knockdown.motion(caster);
        h.assertTrue(motion != null && motion.strength() == 2.75f, "wrong shell excess");
        Stagger.fill(caster, source, 30);
        h.assertTrue(Knockdown.motion(caster) == motion, "restarted fall");
        end(h, caster);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void shellBreakUsesConfiguredMeleeAndReportsRecovery(GameTestHelper h) {
        var caster = player(h);
        var zombie = mob(h, EntityType.ZOMBIE, NEAR);
        var source = caster.damageSources().mobAttack(zombie);
        h.assertTrue(Stagger.recovery(caster) == null, "Already falling");
        Stagger.add(caster, source, 17);
        Stagger.fill(caster, source);
        var motion = Knockdown.motion(caster);
        var recovery = Stagger.recovery(caster);
        h.assertTrue(motion != null && motion.strength() == 2.75f, "Wrong melee excess");
        h.assertTrue(
                recovery != null
                        && recovery.phase().equals(motion.phase().name())
                        && recovery.start() == motion.start()
                        && recovery.ticks() == motion.ticks(),
                "Missing recovery");
        end(h, caster);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void twoPlayersAndBoss(GameTestHelper h) {
        var a = player(h);
        var b = player(h);
        var boss = mob(h, EntityType.WARDEN, NEAR);
        boss.setOnGround(true);
        Stagger.add(boss, a, 100);
        h.assertTrue(StaggerBars.stunned(boss) && !Knockdown.active(boss), "boss");
        Stagger.add(b, b.damageSources().mobAttack(boss), 100);
        h.assertTrue(Knockdown.points(b) == 8 && !Knockdown.active(b), "boss staggered player");
        boolean before = a.server.isPvpAllowed();
        try {
            a.server.setPvpAllowed(false);
            Stagger.add(b, a.damageSources().playerAttack(a), 60);
            h.assertTrue(Knockdown.points(b) == 8 && !Knockdown.active(b), "PvP off");
            a.server.setPvpAllowed(true);
            Stagger.add(b, a.damageSources().playerAttack(a), 37);
            h.assertTrue(Knockdown.warned(b), "no warning");
            Stagger.add(b, a.damageSources().playerAttack(a), 15);
            h.assertTrue(
                    Knockdown.active(b) && !Knockdown.active(a) && !Knockdown.warned(b),
                    "wrong player");
            h.assertFalse(Swings.attack(b, 1, AttackMessage.LIGHT), "downed attack");
        } finally {
            a.server.setPvpAllowed(before);
        }
        end(h, a, b);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void rollWindowsAndCost(GameTestHelper h) {
        for (int x = 1; x <= 5; x++) for (int z = 0; z < 5; z++) h.setBlock(x, 1, z, Blocks.STONE);
        var through = player(h);
        var early = player(h);
        var tired = player(h);
        var enemy = mob(h, EntityType.HUSK, NEAR);
        var source = enemy.damageSources().mobAttack(enemy);
        Stamina.spend(tired, 100);
        for (var p : List.of(through, early, tired)) {
            Stagger.add(p, source, p == through ? 62 : 60);
            h.assertTrue(Knockdown.active(p), "no fall");
            h.assertTrue(
                    Knockdown.motion(p).strength() == (p == through ? .8F : .5F), "excess push");
        }
        h.runAfterDelay(3, () -> h.assertFalse(Rolls.roll(through, 1, 0, -1), "too soon"));
        h.runAfterDelay(
                5,
                () -> {
                    through.setOnGround(false); // A push correction can clear this flag.
                    h.assertTrue(
                            Rolls.roll(through, 2, 0, -1) && !Knockdown.active(through),
                            "roll through");
                    h.assertTrue(Stamina.get(through) < 100, "free roll");
                    Stagger.add(through, source, 100);
                    h.assertFalse(Knockdown.active(through), "chained");
                });
        h.runAfterDelay(9, () -> h.assertFalse(Rolls.roll(early, 1, 0, -1), "on landing"));
        h.runAfterDelay(
                10,
                () -> {
                    h.assertTrue(Knockdown.low(early) && early.getBbHeight() < 1, "not lying");
                    h.assertTrue(Rolls.roll(early, 2, 0, -1) && !Knockdown.active(early), "early");
                    h.assertFalse(Rolls.roll(tired, 1, 0, -1), "unpaid");
                });
        h.runAfterDelay(27, () -> h.assertTrue(Knockdown.active(tired), "stood early"));
        h.runAfterDelay(
                32,
                () -> {
                    h.assertFalse(
                            Knockdown.active(tired) || tired.getBbHeight() < 1.7, "never stood");
                    end(h, through, early, tired);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 110)
    public void onlyLandedHitsBuildStagger(GameTestHelper h) {
        var p = player(h);
        var boss = mob(h, EntityType.WARDEN, NEAR.add(3, 0, 0));
        var mob = mob(h, EntityType.HUSK, NEAR.add(-2, 0, 0));
        var arrow = h.spawn(EntityType.ARROW, new Vec3(6, 3, 6));
        var sources = p.damageSources();
        h.runAfterDelay(
                62,
                () -> {
                    p.invulnerableTime = 0;
                    h.assertTrue(
                            p.hurt(sources.mobAttack(boss), 1) && Knockdown.points(p) == 8,
                            "boss hit");
                    p.invulnerableTime = 0;
                    h.assertTrue(
                            p.hurt(sources.mobAttack(mob), 1) && Knockdown.points(p) == 23,
                            "melee " + Knockdown.points(p));
                    p.invulnerableTime = 0;
                    h.assertTrue(
                            p.hurt(sources.arrow(arrow, mob), 1) && Knockdown.points(p) == 28,
                            "arrow " + Knockdown.points(p));
                    p.invulnerableTime = 0;
                    h.assertTrue(
                            p.hurt(sources.explosion(mob, mob), 4) && Knockdown.points(p) == 32,
                            "blast " + Knockdown.points(p));
                    p.invulnerableTime = 0;
                    p.setOnGround(true);
                    h.assertTrue(Rolls.roll(p, 1, 0, -1), "roll");
                    Stagger.add(p, sources.mobAttack(mob), 50);
                    h.assertTrue(
                            Knockdown.points(p) == 32 && !Knockdown.active(p), "roll took points");
                    end(h, p);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void fallingKeepsTheLookFreeAndTheFeetStill(GameTestHelper h) {
        for (int z = 0; z < 6; z++) h.setBlock(3, 1, z, Blocks.STONE);
        var p = player(h);
        var enemy = mob(h, EntityType.HUSK, NEAR);
        var at = p.position();
        p.setYRot(68);
        p.setXRot(30);
        Stagger.add(p, p.damageSources().mobAttack(enemy), 62);
        p.jumpFromGround();
        p.move(net.minecraft.world.entity.MoverType.SELF, new Vec3(2, 2, 2));
        h.assertTrue(p.position().distanceTo(at) < .01 && p.getDeltaMovement().y <= 0, "jumped");
        h.runAfterDelay(
                10,
                () -> {
                    h.assertTrue(p.getYRot() == 68 && p.getXRot() == 30, "camera was turned");
                    double distance = p.position().distanceTo(at);
                    h.assertTrue(Math.abs(distance - .8) < .001, "fall distance " + distance);
                    end(h, p);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void longThrowBetweenPlayers(GameTestHelper h) {
        var a = player(h);
        var b = player(h);
        for (int z = 0; z <= 8; z++) {
            h.setBlock(3, 1, z, Blocks.STONE);
            for (int y = 2; y < 6; y++) h.setBlock(3, y, z, Blocks.AIR);
        }
        a.setPos(h.absoluteVec(PLAYER).add(0, 0, -1));
        b.setOnGround(true);
        var at = b.position();
        var source = a.damageSources().playerAttack(a);
        boolean pvp = a.server.isPvpAllowed();
        try {
            a.server.setPvpAllowed(true);
            Stagger.add(b, source, 55);
            Stagger.add(b, source, 40);
        } finally {
            a.server.setPvpAllowed(pvp);
        }
        h.assertTrue(Knockdown.active(b), "failed to launch");
        h.runAfterDelay(
                9, () -> h.assertTrue(Knockdown.flying(b) && !Knockdown.active(a), "short flight"));
        h.runAfterDelay(
                18,
                () -> {
                    h.assertTrue(
                            Knockdown.low(b) && Math.abs(at.distanceTo(b.position()) - 5.75) < .01,
                            "landing " + b.position());
                    end(h, a, b);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void flightAcrossEdge(GameTestHelper h) {
        var a = player(h);
        var b = player(h);
        var mob = mob(h, EntityType.HUSK, NEAR);
        mob.setOnGround(true);
        h.setBlock(3, 1, 1, Blocks.STONE);
        h.setBlock(3, 1, 3, Blocks.STONE);
        for (int z = 4; z <= 10; z++) for (int y = 1; y <= 6; y++) h.setBlock(3, y, z, Blocks.AIR);
        for (int z = 8; z <= 13; z++) h.setBlock(3, 0, z, Blocks.STONE);
        TestCombatConfig.set("stagger.knockdown.players_thrown_over_edges", false);
        try {
            Stagger.add(a, a.damageSources().mobAttack(mob), 110);
            Stagger.add(mob, b, 90);
        } finally {
            TestCombatConfig.restore();
        }
        h.runAfterDelay(7, () -> h.assertTrue(mob.getY() > h.absoluteVec(NEAR).y + .5, "no lift"));
        h.runAfterDelay(
                22,
                () -> {
                    h.assertTrue(
                            mob.getZ() - h.absoluteVec(NEAR).z > 6 && Knockdown.low(mob),
                            "mob did not cross " + mob.position());
                    h.assertTrue(
                            a.position().distanceTo(h.absoluteVec(PLAYER)) < .51
                                    && Knockdown.low(a),
                            "player over edge");
                    h.assertFalse(Knockdown.active(b), "other player moved");
                    end(h, a, b);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cliff", timeoutTicks = 180)
    public void twentyBlockDrop(GameTestHelper h) {
        cliff(h, Landing.STONE);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cliff_water", timeoutTicks = 180)
    public void waterBreaksDrop(GameTestHelper h) {
        cliff(h, Landing.WATER);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cliff_void", timeoutTicks = 260)
    public void voidKillsThrownPlayer(GameTestHelper h) {
        cliff(h, Landing.VOID);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cliff_lethal", timeoutTicks = 180)
    public void throwerGetsFallKill(GameTestHelper h) {
        cliff(h, Landing.LETHAL);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cliff_slime", timeoutTicks = 180)
    public void slimeReflectsFall(GameTestHelper h) {
        cliff(h, Landing.SLIME);
    }

    private enum Landing {
        STONE,
        WATER,
        VOID,
        LETHAL,
        SLIME
    }

    private static void cliff(GameTestHelper h, Landing landing) {
        boolean water = landing == Landing.WATER;
        boolean abyss = landing == Landing.VOID;
        var victim = player(h);
        var attacker = player(h);
        var start = h.absoluteVec(PLAYER).add(0, 20, 0);
        // Embedded connections do not run ServerGamePacketListenerImpl.tick.
        // Run the player tick for fluid contact, invulnerability and vanilla void damage.
        h.onEachTick(() -> {
            if (victim.isAlive()) victim.doTick();
        });
        h.setBlock(3, 21, 1, Blocks.STONE);
        victim.teleportTo(h.getLevel(), start.x, start.y, start.z, 180, 0);
        for (int z = 2; z < 12; z++) {
            h.setBlock(3, 1, z, landing == Landing.SLIME ? Blocks.SLIME_BLOCK : Blocks.STONE);
            for (int y = 2; y <= 22; y++)
                h.setBlock(3, y, z, water && z >= 6 && y <= 4 ? Blocks.WATER : Blocks.AIR);
        }
        h.runAfterDelay(
                65,
                () -> {
                    var at =
                            abyss
                                    ? new Vec3(
                                            start.x, h.getLevel().getMinBuildHeight() - 2, start.z)
                                    : start;
                    victim.teleportTo(h.getLevel(), at.x, at.y, at.z, 180, 0);
                    attacker.setPos(at.add(0, 0, -1));
                    victim.setOnGround(true);
                    victim.getFoodData().setFoodLevel(10);
                    victim.setHealth(landing == Landing.LETHAL ? 8 : 20);
                    var source = attacker.damageSources().playerAttack(attacker);
                    boolean pvp = attacker.server.isPvpAllowed();
                    TestCombatConfig.enable("stagger.knockdown.players_thrown_over_edges");
                    try {
                        attacker.server.setPvpAllowed(true);
                        victim.hurt(source, 1);
                        Stagger.add(victim, source, 80);
                    } finally {
                        TestCombatConfig.restore();
                        attacker.server.setPvpAllowed(pvp);
                    }
                    h.assertTrue(Knockdown.flying(victim), "not thrown");
                });
        h.runAfterDelay(
                83,
                () -> {
                    h.assertTrue(
                            Knockdown.flying(victim)
                                    && victim.getZ() > start.z + 3.5
                                    && !Rolls.roll(victim, 1, 1, 0),
                            "lost speed or rolled in air " + victim.position());
                });
        if (landing == Landing.LETHAL) {
            h.runAfterDelay(
                    104,
                    () -> {
                        h.assertTrue(
                                !victim.isAlive() && victim.getKillCredit() == attacker,
                                "fall death credit "
                                        + victim.getHealth()
                                        + " "
                                        + victim.getKillCredit());
                        end(h, attacker, victim);
                    });
            return;
        }
        if (landing == Landing.SLIME) {
            h.runAfterDelay(
                    110,
                    () -> {
                        h.assertTrue(
                                Knockdown.flying(victim)
                                        && victim.getHealth() == 19
                                        && victim.getY() > start.y - 18,
                                "no bounce " + victim.position() + " " + victim.getHealth());
                        end(h, attacker, victim);
                    });
            return;
        }
        if (abyss) {
            h.runAfterDelay(
                    200,
                    () -> {
                        h.assertTrue(
                                !victim.isAlive() && !Knockdown.active(victim),
                                "survived void " + victim.position());
                        end(h, attacker, victim);
                    });
            return;
        }
        h.runAfterDelay(
                104,
                () -> {
                    if (water)
                        h.assertTrue(
                                !Knockdown.active(victim) && victim.getHealth() == 19,
                                "water " + victim.position() + " hp " + victim.getHealth());
                    else {
                        h.assertTrue(
                                Knockdown.low(victim)
                                        && Math.abs(victim.getY() - start.y + 20) < .01,
                                "landing " + victim.position() + " " + Knockdown.motion(victim));
                        h.assertTrue(
                                victim.getHealth() > 0
                                        && victim.getHealth() <= 4
                                        && victim.getKillCredit() == attacker,
                                "damage or credit " + victim.getHealth());
                    }
                });
        h.runAfterDelay(
                130,
                () -> {
                    h.assertFalse(Knockdown.active(victim), "stuck after landing");
                    end(h, attacker, victim);
                });
    }

    private static void note(LivingEntity entity, String what) {
        STATES.computeIfAbsent(entity, key -> new ArrayList<>()).add(what);
    }

    static ServerPlayer player(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(
                                UUID.randomUUID(),
                                "stagger-" + UUID.randomUUID().toString().substring(0, 8)),
                        false);
        ServerPlayer player =
                new ServerPlayer(
                        level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 spot = helper.absoluteVec(PLAYER);
        player.teleportTo(level, spot.x, spot.y, spot.z, 0, 0);
        player.setItemSlot(EquipmentSlot.MAINHAND, SwingingSword.stack());
        player.setOnGround(true);
        return player;
    }

    private static <T extends Mob> T mob(GameTestHelper helper, EntityType<T> type, Vec3 at) {
        T mob = helper.spawnWithNoFreeWill(type, at);
        mob.setNoAi(true);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        mob.setHealth(1000);
        return mob;
    }

    private static void end(GameTestHelper helper, ServerPlayer... players) {
        for (ServerPlayer player : players) {
            player.connection.onDisconnect(
                    new net.minecraft.network.DisconnectionDetails(
                            net.minecraft.network.chat.Component.literal("gone")));
        }
        helper.succeed();
    }

    private static void expectPoints(GameTestHelper helper, Mob mob, double points) {
        helper.assertTrue(
                Math.abs(StaggerBars.points(mob) - points) < 0.01,
                "Points " + StaggerBars.points(mob) + ", not " + points);
    }

    private static StaggerMessage view(Mob mob) {
        return StaggerBars.view(mob).orElseThrow();
    }

    private static void hurt(Mob mob, ServerPlayer player) {
        mob.invulnerableTime = 0;
        mob.hurt(mob.damageSources().playerAttack(player), 1);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void heavyHitsFillTheBarAndLightOnesDont(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Mob warden = mob(helper, EntityType.WARDEN, NEAR);
        helper.runAfterDelay(
                1,
                () -> {
                    helper.assertTrue(
                            Swings.attack(player, 1, AttackMessage.LIGHT), "Light refused");
                    helper.runAfterDelay(2, () -> Swings.hits(player, 1, List.of(warden.getId())));
                });
        helper.runAfterDelay(
                20,
                () -> {
                    helper.assertTrue(warden.getHealth() < 1000, "Not hit");
                    expectPoints(helper, warden, 0);
                    // The bar is there, and empty: a light hit began the fight.
                    helper.assertTrue(view(warden).filled() == 0, "Shown " + view(warden));
                    helper.assertTrue(
                            Swings.attack(player, 2, AttackMessage.HEAVY), "Heavy refused");
                    helper.runAfterDelay(4, () -> Swings.hits(player, 2, List.of(warden.getId())));
                });
        helper.runAfterDelay(
                40,
                () -> {
                    expectPoints(helper, warden, 15);
                    StaggerMessage view = view(warden);
                    helper.assertTrue(
                            view.state() == StaggerMessage.State.FILLING && view.filled() == 28,
                            "Shown " + view);
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aFullBarStopsAWardenAndItTakesMore(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Mob warden = mob(helper, EntityType.WARDEN, NEAR);
        Stagger.add(warden, player, 99);
        helper.assertFalse(StaggerBars.stunned(warden), "Stopped early");
        Stagger.add(warden, player, 15);
        helper.assertTrue(StaggerBars.stunned(warden), "Not stopped");
        helper.assertTrue(WeakStates.isExposed(warden), "Not exposed");
        // Nothing goes in meanwhile.
        Stagger.add(warden, player, 200);
        expectPoints(helper, warden, 0);
        StaggerMessage view = view(warden);
        helper.assertTrue(
                view.state() == StaggerMessage.State.FULL
                        && view.filled() == StaggerMessage.STEPS
                        && view.bossBar().isEmpty(),
                "Shown " + view);
        warden.invulnerableTime = 0;
        warden.hurt(warden.damageSources().generic(), 10);
        helper.assertTrue(
                Math.abs(warden.getHealth() - 987.5F) < 0.01F, "Health " + warden.getHealth());
        helper.runAfterDelay(
                30,
                () ->
                        helper.assertTrue(
                                view(warden).filled() < StaggerMessage.STEPS * 3 / 4,
                                "Not running out"));
        helper.runAfterDelay(
                62,
                () -> {
                    helper.assertFalse(StaggerBars.stunned(warden), "Still stopped");
                    helper.assertTrue(
                            STATES.get(warden).equals(List.of("started", "ended")),
                            "States " + STATES.get(warden));
                    warden.invulnerableTime = 0;
                    warden.hurt(warden.damageSources().generic(), 10);
                    helper.assertTrue(
                            Math.abs(warden.getHealth() - 977.5F) < 0.01F,
                            "Health " + warden.getHealth());
                    Stagger.add(warden, player, 15);
                    expectPoints(helper, warden, 15);
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aWitherIsStoppedWithItsBossBar(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        WitherBoss wither = mob(helper, EntityType.WITHER, new Vec3(3.5, 2, 5.5));
        wither.setInvulnerableTicks(100);
        Stagger.add(wither, player, 100);
        helper.assertFalse(StaggerBars.stunned(wither), "Stopped while appearing");
        helper.assertTrue(view(wither).state() == StaggerMessage.State.LOCKED, "Not locked");
        wither.setInvulnerableTicks(0);
        Stagger.add(wither, player, 50);
        helper.assertTrue(view(wither).bossBar().isPresent(), "No boss bar");
        Stagger.add(wither, player, 50);
        helper.assertTrue(StaggerBars.stunned(wither), "Not stopped");
        helper.runAfterDelay(
                2,
                () -> {
                    // Killed while stopped: the state ends and nothing stays.
                    wither.discard();
                    helper.runAfterDelay(
                            2,
                            () -> {
                                helper.assertTrue(StaggerBars.view(wither).isEmpty(), "Bar left");
                                helper.assertTrue(
                                        STATES.get(wither).equals(List.of("started", "ended")),
                                        "States " + STATES.get(wither));
                                end(helper, player);
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aStoppedBossStandsStill(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(x, 1, z, Blocks.STONE);
            }
        }
        ServerPlayer player = player(helper);
        Mob pig = helper.spawn(EntityType.PIG, new Vec3(1.5, 2, 6.5));
        pig.removeFreeWill();
        Vec3 goal = helper.absoluteVec(new Vec3(7.5, 2, 6.5));
        Vec3[] at = new Vec3[1];
        helper.runAfterDelay(
                10,
                () -> {
                    pig.getNavigation().moveTo(goal.x, goal.y, goal.z, 1);
                    helper.runAfterDelay(
                            5,
                            () -> {
                                Stagger.add(pig, player, 100);
                                helper.runAfterDelay(10, () -> at[0] = pig.position());
                            });
                });
        helper.runAfterDelay(
                60,
                () -> {
                    helper.assertTrue(
                            pig.position().distanceTo(at[0]) < 0.05,
                            "Walked from " + at[0] + " to " + pig.position());
                    helper.assertTrue(pig.getNavigation().isDone(), "Still on its way");
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aRegisteredBarCallsOnFullOnce(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Mob husk = mob(helper, EntityType.HUSK, NEAR);
        husk.addTag(REGISTERED);
        for (int i = 0; i < 4; i++) {
            Stagger.add(husk, player, 15);
        }
        helper.assertFalse(Knockdown.active(husk) || Knockdown.points(husk) > 0, "Second bar");
        helper.assertTrue(FULL.get(husk) == 1, "Full " + FULL.get(husk));
        helper.assertFalse(StaggerBars.stunned(husk), "The engine stopped a mod's mob");
        helper.assertTrue(view(husk).state() == StaggerMessage.State.FULL, "Not shown full");
        // Its weak state empties it.
        WeakStates.STARTED.invoker().onChange(husk);
        expectPoints(helper, husk, 0);
        Stagger.add(husk, player, 30);
        helper.assertTrue(FULL.get(husk) == 2, "Full " + FULL.get(husk));
        end(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aGroupNeedsMoreAndOrdinaryBarsStayHidden(GameTestHelper helper) {
        ServerPlayer first = player(helper);
        ServerPlayer second = player(helper);
        Mob husk = mob(helper, EntityType.HUSK, NEAR);
        Stagger.add(husk, first, 1000);
        helper.assertTrue(StaggerBars.view(husk).isEmpty(), "A husk showed a boss bar");
        Mob dragon = mob(helper, EntityType.ENDER_DRAGON, new Vec3(3.5, 4, 5.5));
        Stagger.add(dragon, first, 1000);
        helper.assertTrue(StaggerBars.view(dragon).isEmpty(), "The dragon has a bar");
        dragon.discard();
        Mob warden = mob(helper, EntityType.WARDEN, new Vec3(1.5, 2, 3.5));
        hurt(warden, first);
        hurt(warden, second);
        // 150 for two players.
        Stagger.add(warden, first, 100);
        Stagger.add(warden, second, 49);
        helper.assertFalse(StaggerBars.stunned(warden), "Full too soon");
        Stagger.add(warden, second, 1);
        helper.assertTrue(StaggerBars.stunned(warden), "Not full at 150");
        end(helper, first, second);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void hammerComboAddsFortyWithoutInterruptingBoss(GameTestHelper helper) {
        var by = player(helper);
        var boss = mob(helper, EntityType.PIG, NEAR);
        for (double gain : List.of(8.0, 8.0, 24.0)) Stagger.add(boss, by, gain);
        expectPoints(helper, boss, 40);
        helper.assertFalse(StaggerBars.stumble(boss, by, 20), "Tagged boss held");
        helper.assertFalse(StaggerBars.interrupted(boss), "Boss interrupted");
        end(helper, by);
    }
}
