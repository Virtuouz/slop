package io.github.virtuouz.slop.combat.test;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.combat.api.Stamina;
import io.github.virtuouz.slop.combat.impl.Blocks;
import io.github.virtuouz.slop.combat.impl.Knockdown;
import io.github.virtuouz.slop.combat.impl.Rolls;
import io.github.virtuouz.slop.combat.impl.StaggerBars;
import io.github.virtuouz.slop.combat.impl.Swings;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageSources;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * Blocks as the server handles them. Players stand at z 1.5 and look south, at a husk. A player is
 * safe for its first 60 ticks, so the tests wait for that.
 */
public final class BlockGameTest implements FabricGameTest {
    private static final Vec3 PLAYER = new Vec3(3.5, 2, 1.5);
    private static final int SAFE = 61;
    private static final float DAMAGE = 10;

    private static final Map<Entity, List<String>> SIGNALS = new HashMap<>();
    private static final Map<Entity, List<Double>> STAGGERED = new HashMap<>();

    static {
        CombatSignals.BLOCK.register(
                (defender, source, prevented) -> note(defender, "block " + Math.round(prevented)));
        CombatSignals.PERFECT_BLOCK.register((defender, source, prevented) ->
                note(defender, "perfect " + Math.round(prevented)));
        Stagger.ADDED.register((mob, player, points) ->
                STAGGERED.computeIfAbsent(mob, key -> new ArrayList<>()).add(points));
    }

    private static void note(Entity defender, String what) {
        SIGNALS.computeIfAbsent(defender, key -> new ArrayList<>()).add(what);
    }

    private record Fight(GameTestHelper helper, ServerPlayer player, Mob husk) {
        /** Runs a step this many ticks from now. */
        void after(int ticks, Runnable step) {
            helper.runAfterDelay(ticks, step);
        }

        DamageSource melee() {
            return sources().mobAttack(husk);
        }

        DamageSources sources() {
            return helper.getLevel().damageSources();
        }

        /** Where the husk stands, so many degrees to the side of straight ahead. */
        void from(double degrees) {
            double turn = Math.toRadians(degrees);
            Vec3 at = helper.absoluteVec(PLAYER.add(Math.sin(turn) * 2, 0, Math.cos(turn) * 2));
            husk.moveTo(at.x, at.y, at.z);
        }

        /** One hit on a healed player, out of any protection. Returns the health it took. */
        float hit(DamageSource source, float damage) {
            player.setHealth(player.getMaxHealth());
            player.invulnerableTime = 0;
            player.hurt(source, damage);
            return player.getMaxHealth() - player.getHealth();
        }

        float hit() {
            return hit(melee(), DAMAGE);
        }

        void expect(float lost, float expected, String what) {
            helper.assertTrue(
                    Math.abs(lost - expected) < 0.01F,
                    what + ": lost " + lost + ", not " + expected);
        }

        void expectStamina(double stamina) {
            helper.assertTrue(
                    Math.abs(Stamina.get(player) - stamina) < 0.01,
                    "Stamina " + Stamina.get(player) + ", not " + stamina);
        }

        void expectSignals(String... signals) {
            List<String> got = SIGNALS.getOrDefault(player, List.of());
            helper.assertTrue(got.equals(List.of(signals)), "Signals " + got);
        }

        void raise(int number) {
            helper.assertTrue(Blocks.raise(player, number), "Block refused");
        }

        void lower() {
            Blocks.request(player, 0, false);
        }

        void end() {
            player.connection.onDisconnect(
                    new net.minecraft.network.DisconnectionDetails(
                            net.minecraft.network.chat.Component.literal("gone")));
            helper.succeed();
        }
    }

    private static void fight(GameTestHelper helper, ItemStack weapon, Consumer<Fight> then) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(UUID.randomUUID(), "block-test"), false);
        ServerPlayer player =
                new ServerPlayer(
                        level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 spot = helper.absoluteVec(PLAYER);
        player.teleportTo(level, spot.x, spot.y, spot.z, 0, 0);
        player.setYHeadRot(0);
        player.setItemSlot(EquipmentSlot.MAINHAND, weapon);
        Mob husk = helper.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 3.5));
        husk.setNoAi(true);
        helper.runAfterDelay(SAFE, () -> then.accept(new Fight(helper, player, husk)));
    }

    private static ItemStack sword() {
        return new ItemStack(Items.DIAMOND_SWORD);
    }

    /** Raises a shield in the off hand, as vanilla's use packet does. */
    private static void shield(Fight fight) {
        fight.player().setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        fight.player().startUsingItem(InteractionHand.OFF_HAND);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aHuskBlowHasLessRecoilOnGuard(GameTestHelper helper) {
        fight(
                helper,
                sword(),
                f -> {
                    f.from(0);
                    recoil(f, 3, 0.4);
                    f.raise(1);
                    f.after(
                            9,
                            () -> {
                                recoil(f, 1.2F, 0.16);
                                f.lower();
                                shield(f);
                                f.after(
                                        9,
                                        () -> {
                                            recoil(f, 0, 0);
                                            f.end();
                                        });
                            });
                });
    }

    private static void recoil(Fight f, float damage, double impulse) {
        var player = f.player();
        player.setDeltaMovement(Vec3.ZERO);
        player.setOnGround(true);
        f.expect(f.hit(f.melee(), 3), damage, "Husk");
        var speed = player.getDeltaMovement();
        f.helper()
                .assertTrue(
                        Math.abs(speed.horizontalDistance() - impulse) < 0.001
                                && Math.abs(speed.y - impulse) < 0.001,
                        "Recoil " + speed);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void oneFaceAnswersThreeHits(GameTestHelper helper) {
        fight(
                helper,
                new ItemStack(Items.DIAMOND_AXE),
                f -> {
                    var player = f.player();
                    var mobs =
                            List.of(
                                    f.husk(),
                                    helper.spawnWithNoFreeWill(EntityType.HUSK, PLAYER),
                                    helper.spawnWithNoFreeWill(EntityType.HUSK, PLAYER));
                    shield(f);
                    for (int n = 0; n < 3; n++) {
                        Mob mob = mobs.get(n);
                        mob.setNoAi(false);
                        mob.setNoGravity(true);
                        mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0);
                        mob.setOnGround(true);
                        mob.setPos(player.position().add((n - 1) * 0.66, 0, 1.25));
                        f.expect(f.hit(f.sources().mobAttack(mob), DAMAGE), 0, "Protected " + n);
                        helper.assertTrue(Engine.of(player).isEmpty(), "Early reply");
                    }
                    f.expectStamina(100);
                    f.expectSignals("perfect 10");
                    helper.assertTrue(
                            !STAGGERED.containsKey(f.husk())
                                    && !STAGGERED.containsKey(mobs.get(1))
                                    && !STAGGERED.containsKey(mobs.get(2)),
                            "Shield credited before contact");
                    double start = player.getZ();
                    f.after(
                            1,
                            () -> {
                                var reply = Engine.of(player).orElseThrow();
                                helper.assertTrue(
                                        reply.node().equals("shove")
                                                && reply.end() - reply.start() == 5,
                                        "Wrong reply");
                                f.expect(f.hit(f.melee(), 2), 2, "Uncovered");
                            });
                    f.after(
                            6,
                            () -> {
                                for (Mob mob : mobs) {
                                    helper.assertTrue(StaggerBars.interrupted(mob), "No opening");
                                    helper.assertTrue(
                                            STAGGERED.get(mob).equals(List.of(15.0)),
                                            "Each shield contact pays once");
                                    helper.assertTrue(
                                            mob.getDeltaMovement().y <= 0.101, "Launched");
                                    helper.assertTrue(
                                            mob.getZ() > start + 1.4,
                                            "No push " + (mob.getZ() - start));
                                    helper.assertTrue(
                                            mob.getHealth() == mob.getMaxHealth(), "Shove damaged");
                                }
                                helper.assertTrue(
                                        Engine.of(player).isEmpty() && player.isBlocking(),
                                        "Held shield");
                                helper.assertTrue(
                                        player.getMainHandItem().getDamageValue() == 0,
                                        "Main hand wore");
                                f.end();
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void theEdgeAnswersWithoutAPress(GameTestHelper helper) {
        fight(
                helper,
                sword(),
                f -> {
                    var player = f.player();
                    f.husk().setPos(player.position().add(0, 0, 1.24));
                    f.husk().setNoGravity(true);
                    f.raise(1);
                    f.expect(f.hit(), 0, "Perfect");
                    float before = f.husk().getHealth();
                    f.after(
                            1,
                            () -> {
                                var reply = Engine.of(player).orElseThrow();
                                helper.assertTrue(reply.node().equals("counter"), "Missing cut");
                                helper.assertTrue(reply.end() - reply.start() == 7, "Cut length");
                                helper.assertFalse(Blocks.isUp(player), "Covered during reply");
                                helper.assertTrue(f.husk().getHealth() == before, "Early hit");
                            });
                    f.after(
                            3,
                            () -> helper.assertTrue(f.husk().getHealth() == before, "Early cut"));
                    f.after(
                            6,
                            () -> {
                                helper.assertTrue(f.husk().getHealth() < before, "No damage");
                                helper.assertFalse(Blocks.isUp(player), "Early cover");
                            });
                    f.after(
                            8,
                            () -> {
                                helper.assertTrue(
                                        STAGGERED.get(f.husk()).equals(List.of(15.0)),
                                        "Second stagger");
                                helper.assertTrue(
                                        Blocks.isUp(player) && Engine.of(player).isEmpty(),
                                        "Guard did not return");
                                f.expectStamina(100);
                                f.end();
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aNewGuardCancelsTheCut(GameTestHelper helper) {
        fight(
                helper,
                sword(),
                f -> {
                    f.raise(1);
                    f.expect(f.hit(), 0, "Perfect");
                    f.after(
                            1,
                            () -> {
                                helper.assertTrue(
                                        Engine.replying(f.player()), "No reply to cancel");
                                f.lower();
                                f.raise(2);
                                helper.assertTrue(
                                        Blocks.isUp(f.player()) && Engine.of(f.player()).isEmpty(),
                                        "Guard failed");
                                f.end();
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aReplacedWeaponLosesTheReply(GameTestHelper helper) {
        fight(
                helper,
                sword(),
                f -> {
                    f.raise(1);
                    f.expect(f.hit(), 0, "Perfect");
                    f.player().setItemSlot(EquipmentSlot.MAINHAND, sword());
                    f.after(
                            1,
                            () -> {
                                helper.assertTrue(
                                        Engine.of(f.player()).isEmpty(), "Swapped weapon struck");
                                f.end();
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aHeldShieldDoesNotRearmAfterAMiss(GameTestHelper helper) {
        fight(
                helper,
                new ItemStack(Items.DIAMOND_AXE),
                f -> {
                    shield(f);
                    f.husk().setPos(f.player().position().add(0, 0, 4));
                    var arrow = new Arrow(EntityType.ARROW, helper.getLevel());
                    arrow.setPos(f.husk().position());
                    f.expect(f.hit(f.sources().arrow(arrow, f.husk()), DAMAGE), 0, "Arrow");
                    double z = f.husk().getZ();
                    f.after(
                            6,
                            () -> {
                                helper.assertTrue(f.husk().getZ() == z, "Remote shove");
                                f.expect(f.hit(), 0, "Held shield");
                                f.expectSignals("perfect 10", "block 10");
                                f.expectStamina(92.5);
                                f.end();
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void shieldAgeEightPays(GameTestHelper helper) {
        fight(
                helper,
                sword(),
                f -> {
                    shield(f);
                    f.after(
                            8,
                            () -> {
                                f.expect(f.hit(), 0, "Ordinary shield");
                                f.expectSignals("block 10");
                                f.expectStamina(92.5);
                                f.end();
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void onlyDeclaredBossHitsCanBePerfect(GameTestHelper helper) {
        fight(
                helper,
                sword(),
                f -> {
                    // The test pack marks bogged as a boss and only mob_projectile as eligible.
                    Mob boss = helper.spawnWithNoFreeWill(EntityType.BOGGED, PLAYER.add(0, 0, 1.2));
                    boss.setPos(f.player().position().add(0, 0, 1.2));
                    boss.setNoGravity(true);
                    double start = boss.getZ();
                    f.raise(1);
                    f.expect(
                            f.hit(f.sources().mobAttack(boss), DAMAGE),
                            4,
                            "Undeclared boss attack");
                    f.expectSignals("block 6");
                    f.expectStamina(89);
                    f.lower();
                    f.after(
                            11,
                            () -> {
                                f.player()
                                        .setItemSlot(
                                                EquipmentSlot.MAINHAND,
                                                new ItemStack(Items.DIAMOND_AXE));
                                shield(f);
                                f.expect(
                                        f.hit(f.sources().mobProjectile(boss, boss), DAMAGE),
                                        0,
                                        "Declared attack");
                                f.expectSignals("block 6", "perfect 10");
                                f.after(
                                        1,
                                        () ->
                                                helper.assertTrue(
                                                        Engine.replying(f.player()),
                                                        "Missing reply"));
                                f.after(
                                        5,
                                        () -> {
                                            helper.assertTrue(
                                                    boss.getZ() == start
                                                            && !StaggerBars.interrupted(boss),
                                                    "Moved or opened a boss");
                                            f.end();
                                        });
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void theFaceStopsAtAWall(GameTestHelper helper) {
        fight(
                helper,
                new ItemStack(Items.DIAMOND_AXE),
                f -> {
                    var mob = f.husk();
                    mob.setNoAi(false);
                    mob.setNoGravity(true);
                    f.player().setPos(f.player().position().add(0, 0, .17));
                    mob.setPos(f.player().position().add(0, 0, 1.66));
                    double start = mob.getZ();
                    shield(f);
                    f.expect(f.hit(), 0, "Perfect");
                    // Put the wall up during the catch.
                    helper.setBlock(3, 2, 2, net.minecraft.world.level.block.Blocks.STONE);
                    helper.setBlock(3, 3, 2, net.minecraft.world.level.block.Blocks.STONE);
                    f.after(1, () -> helper.assertTrue(Engine.replying(f.player()), "No reply"));
                    f.after(
                            5,
                            () -> {
                                helper.assertTrue(
                                        mob.getZ() == start && !StaggerBars.interrupted(mob),
                                        "Pushed through wall");
                                f.end();
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void shieldInTheMainHandShoves(GameTestHelper helper) {
        fight(
                helper,
                new ItemStack(Items.SHIELD),
                f -> {
                    var mob = f.husk();
                    mob.setNoAi(false);
                    mob.setNoGravity(true);
                    mob.setPos(f.player().position().add(0, 0, 1.1));
                    double start = mob.getZ();
                    f.player().startUsingItem(InteractionHand.MAIN_HAND);
                    f.expect(f.hit(), 0, "Perfect");
                    f.after(
                            5,
                            () -> {
                                helper.assertTrue(
                                        mob.getZ() > start + .1 && StaggerBars.interrupted(mob),
                                        "Main shield missed");
                                f.end();
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aWeaponBlockLetsTwoFifthsThrough(GameTestHelper helper) {
        fight(
                helper,
                sword(),
                fight -> {
                    fight.raise(1);
                    fight.after(
                            8,
                            () -> {
                                fight.expect(fight.hit(), 4, "Blocked");
                                helper.assertTrue(
                                        Knockdown.points(fight.player()) == 0,
                                        "Guard stagger " + Knockdown.points(fight.player()));
                                fight.expectStamina(100 - 5 - 6);
                                fight.expectSignals("block 6");
                                fight.helper()
                                        .assertFalse(
                                                STAGGERED.containsKey(fight.husk()), "Staggered");
                                // Vanilla ignores a second hit this close, so it costs and says
                                // nothing.
                                fight.player().hurt(fight.melee(), DAMAGE);
                                fight.expect(20 - fight.player().getHealth(), 4, "Second hit");
                                fight.expectStamina(89);
                                fight.expectSignals("block 6");
                                fight.end();
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aPerfectBlockTakesNothingAndStaggers(GameTestHelper helper) {
        fight(
                helper,
                sword(),
                fight -> {
                    fight.raise(1);
                    fight.after(
                            5,
                            () -> {
                                fight.expect(fight.hit(), 0, "Perfect");
                                // The same attack again, at once.
                                fight.expect(fight.hit(), 0, "Repeated");
                                fight.expectStamina(100);
                                fight.expectSignals("perfect 10");
                                fight.helper()
                                        .assertTrue(
                                                STAGGERED.get(fight.husk()).equals(List.of(15.0)),
                                                "Stagger " + STAGGERED.get(fight.husk()));
                                fight.after(
                                        1,
                                        () -> {
                                            fight.expect(
                                                    fight.hit(fight.sources().generic(), 1),
                                                    1,
                                                    "No source");
                                            fight.end();
                                        });
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aTickLaterIsNoLongerPerfect(GameTestHelper helper) {
        fight(
                helper,
                sword(),
                fight -> {
                    fight.raise(1);
                    // Asking again while it is up doesn't time it anew.
                    fight.after(4, () -> fight.raise(2));
                    fight.after(
                            6,
                            () -> {
                                fight.expect(fight.hit(), 4, "Late");
                                fight.end();
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void rapidClickingIsNeverPerfect(GameTestHelper helper) {
        fight(
                helper,
                sword(),
                fight -> {
                    fight.raise(1);
                    fight.after(
                            2,
                            () -> {
                                fight.lower();
                                fight.raise(2);
                                fight.expect(fight.hit(), 4, "In the same tick");
                                fight.lower();
                            });
                    fight.after(
                            11,
                            () -> {
                                fight.raise(3);
                                fight.expect(fight.hit(), 4, "Nine ticks later");
                                fight.lower();
                            });
                    fight.after(
                            21,
                            () -> {
                                fight.raise(4);
                                fight.expect(fight.hit(), 0, "Ten ticks later");
                                fight.end();
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aWeaponBlocksInFrontOnly(GameTestHelper helper) {
        fight(
                helper,
                sword(),
                fight -> {
                    fight.raise(1);
                    fight.after(
                            8,
                            () -> {
                                fight.from(58);
                                fight.expect(fight.hit(), 4, "58 degrees");
                                fight.from(-62);
                                fight.expect(fight.hit(), 10, "62 degrees");
                                fight.from(180);
                                fight.expect(fight.hit(), 10, "Behind");
                                fight.end();
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void whatIgnoresShieldsAndExplosionsGoThrough(GameTestHelper helper) {
        fight(
                helper,
                sword(),
                fight -> {
                    fight.raise(1);
                    fight.after(
                            2,
                            () -> {
                                Mob husk = fight.husk();
                                fight.expect(
                                        fight.hit(fight.sources().indirectMagic(husk, husk), 5),
                                        5,
                                        "Magic");
                                fight.expect(
                                        fight.hit(fight.sources().explosion(husk, husk), 5),
                                        5,
                                        "Explosion");
                                Arrow arrow =
                                        fight.helper()
                                                .spawn(EntityType.ARROW, new Vec3(3.5, 3, 3.5));
                                var pierce = Arrow.class.getSuperclass();
                                arrow.getEntityData().set(piercing(pierce), (byte) 1);
                                fight.expect(
                                        fight.hit(fight.sources().arrow(arrow, husk), 5),
                                        5,
                                        "Piercing");
                                fight.expectSignals();
                                fight.expectStamina(100);
                                fight.end();
                            });
                });
    }

    @SuppressWarnings("unchecked")
    private static net.minecraft.network.syncher.EntityDataAccessor<Byte> piercing(Class<?> type) {
        try {
            for (var field : type.getDeclaredFields()) {
                if (field.getType() == net.minecraft.network.syncher.EntityDataAccessor.class) {
                    field.setAccessible(true);
                    var accessor =
                            (net.minecraft.network.syncher.EntityDataAccessor<?>) field.get(null);
                    if (accessor.serializer()
                                    == net.minecraft.network.syncher.EntityDataSerializers.BYTE
                            && accessor.id() == 9) {
                        return (net.minecraft.network.syncher.EntityDataAccessor<Byte>) accessor;
                    }
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
        throw new AssertionError("No piercing field");
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void tooLittleStaminaBreaksTheGuardForASecond(GameTestHelper helper) {
        fight(
                helper,
                sword(),
                fight -> {
                    fight.raise(1);
                    fight.after(
                            8,
                            () -> {
                                Stamina.spend(fight.player(), 90);
                                fight.expect(fight.hit(), 10, "Broken");
                                helper.assertTrue(
                                        Knockdown.points(fight.player()) == 30,
                                        "Guard stagger " + Knockdown.points(fight.player()));
                                fight.expectSignals();
                                fight.helper().assertFalse(Blocks.isUp(fight.player()), "Still up");
                                fight.after(
                                        19,
                                        () ->
                                                fight.helper()
                                                        .assertFalse(
                                                                Blocks.raise(fight.player(), 2),
                                                                "Raised while broken"));
                                fight.after(
                                        20,
                                        () -> {
                                            fight.raise(3);
                                            fight.end();
                                        });
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void guardCancelsAnEarlySwingReport(GameTestHelper helper) {
        fight(
                helper,
                SwingingSword.stack(),
                fight -> {
                    ServerPlayer player = fight.player();
                    fight.raise(1);
                    fight.helper().assertFalse(Swings.attack(player, 1, 0), "Swung while blocking");
                    fight.helper()
                            .assertTrue(
                                    player.getAttribute(
                                                    net.minecraft.world.entity.ai.attributes
                                                            .Attributes.MOVEMENT_SPEED)
                                            .hasModifier(Blocks.SLOW),
                                    "Not slowed");
                    fight.lower();
                    fight.helper().assertTrue(Swings.attack(player, 2, 0), "Swing refused");
                    var ids = List.of(fight.husk().getId());
                    float health = fight.husk().getHealth();
                    helper.assertTrue(Swings.hits(player, 2, ids), "Early report refused");
                    fight.raise(2);
                    fight.lower();
                    helper.assertFalse(Swings.hits(player, 2, ids), "Late report landed");
                    helper.assertFalse(Swings.attack(player, 3, 0), "Recovery skipped");
                    fight.after(
                            13,
                            () -> {
                                helper.assertTrue(
                                        fight.husk().getHealth() == health,
                                        "Waiting report landed");
                                helper.assertTrue(Swings.attack(player, 4, 0), "Still locked");
                                fight.raise(3);
                                helper.assertFalse(
                                        Swings.hits(player, 4, ids), "New report survived guard");
                                player.getInventory().selected = 1;
                                fight.after(
                                        2,
                                        () -> {
                                            fight.helper()
                                                    .assertFalse(
                                                            Blocks.isUp(player),
                                                            "Up without the weapon");
                                            fight.helper()
                                                    .assertFalse(
                                                            Blocks.raise(player, 4),
                                                            "Bare hands block");
                                            fight.end();
                                        });
                            });
                });
    }

    /** Food or a potion being used comes before the weapon. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void noWeaponBlockWhileUsingTheOffHand(GameTestHelper helper) {
        fight(
                helper,
                sword(),
                fight -> {
                    ServerPlayer player = fight.player();
                    player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.BREAD));
                    player.getFoodData().setFoodLevel(10);
                    player.startUsingItem(InteractionHand.OFF_HAND);
                    fight.helper().assertFalse(Blocks.raise(player, 1), "Blocked while eating");
                    fight.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aShieldIsPerfectForLongerAndPaysHalf(GameTestHelper helper) {
        fight(
                helper,
                new ItemStack(Items.DIAMOND_AXE),
                fight -> {
                    shield(fight);
                    fight.expect(fight.hit(), 0, "At once");
                    fight.expectSignals("perfect 10");
                    fight.after(
                            8,
                            () ->
                                    fight.after(
                                            3,
                                            () -> {
                                                fight.expect(fight.hit(), 0, "Late");
                                                fight.expectStamina(100 - 7.5);
                                                fight.expectSignals("perfect 10", "block 10");
                                                fight.from(88);
                                                fight.expect(fight.hit(), 0, "88 degrees");
                                                fight.from(92);
                                                fight.expect(fight.hit(), 10, "92 degrees");
                                                fight.end();
                                            }));
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aShieldIsPerfectForSevenTicks(GameTestHelper helper) {
        fight(
                helper,
                sword(),
                fight -> {
                    shield(fight);
                    fight.after(
                            7,
                            () -> {
                                fight.expect(fight.hit(), 0, "Perfect");
                                fight.expectSignals("perfect 10");
                                fight.expectStamina(100);
                                // Raised again at once, it blocks but isn't perfect.
                                fight.player().stopUsingItem();
                                shield(fight);
                                Mob other =
                                        fight.helper()
                                                .spawn(EntityType.HUSK, new Vec3(3.5, 2, 3.5));
                                fight.expect(
                                        fight.hit(fight.sources().mobAttack(other), DAMAGE),
                                        0,
                                        "Raised again");
                                fight.expectStamina(100 - 7.5);
                                fight.end();
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aShieldNeverBreaksForLackOfStamina(GameTestHelper helper) {
        fight(
                helper,
                sword(),
                fight -> {
                    shield(fight);
                    fight.after(
                            8,
                            () -> {
                                Stamina.spend(fight.player(), 99);
                                fight.expect(fight.hit(), 0, "Without stamina");
                                fight.expectStamina(0);
                                fight.helper().assertTrue(fight.player().isBlocking(), "Lowered");
                                // Something else, such as a roll, ends it.
                                Blocks.lower(fight.player());
                                fight.helper().assertFalse(fight.player().isBlocking(), "Still up");
                                fight.end();
                            });
                });
    }

    private static boolean roll(Fight fight, int number) {
        fight.player().setOnGround(true);
        return Rolls.roll(fight.player(), number, 0, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aGuardStopsTheRollAndItsProtection(GameTestHelper helper) {
        fight(
                helper,
                sword(),
                fight -> {
                    fight.raise(1);
                    fight.after(
                            2,
                            () -> {
                                fight.helper().assertTrue(roll(fight, 1), "No roll out of a block");
                                fight.helper()
                                        .assertFalse(Blocks.isUp(fight.player()), "Still blocking");
                                fight.raise(2);
                                helper.assertFalse(
                                        Rolls.isRolling(fight.player()), "Still rolling");
                                helper.assertFalse(Rolls.protects(fight.player()), "Still immune");
                                fight.expect(fight.hit(), 4, "Guard replaces protection");
                                fight.expectStamina(100 - 25 - 11);
                                fight.expectSignals("block 6");
                                fight.end();
                            });
                });
    }

    /** The roll is longer than the rest between blocks, which mustn't count from its start. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void holdingTheBlockThroughARollIsNeverPerfect(GameTestHelper helper) {
        fight(
                helper,
                sword(),
                fight -> {
                    fight.raise(1);
                    fight.after(
                            8,
                            () -> {
                                // The player's game lowers the block just before it asks for the
                                // roll.
                                fight.lower();
                                fight.helper().assertTrue(roll(fight, 1), "Roll refused");
                                fight.after(
                                        12,
                                        () -> {
                                            fight.raise(2);
                                            fight.expect(fight.hit(), 4, "Held through the roll");
                                            fight.lower();
                                        });
                                // Ten ticks after that, a new raise is perfect again.
                                fight.after(
                                        22,
                                        () -> {
                                            fight.raise(3);
                                            fight.expect(fight.hit(), 0, "A new raise");
                                            fight.end();
                                        });
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aShieldStopsTheRollAtOnce(GameTestHelper helper) {
        fight(
                helper,
                sword(),
                fight -> {
                    shield(fight);
                    fight.after(
                            8,
                            () -> {
                                fight.helper()
                                        .assertTrue(
                                                roll(fight, 1), "No roll out of a shield's block");
                                fight.helper()
                                        .assertFalse(
                                                fight.player().isUsingItem(), "Shield still up");
                                shield(fight);
                                helper.assertFalse(Rolls.protects(fight.player()), "Still immune");
                                helper.assertTrue(fight.player().isBlocking(), "Shield delayed");
                                fight.expect(fight.hit(), 0, "Shield in a roll");
                                fight.expectSignals("block 10");
                                fight.end();
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void anAxeDisablesAShieldButNotForAWeaponBlock(GameTestHelper helper) {
        fight(
                helper,
                sword(),
                fight -> {
                    ServerPlayer player = fight.player();
                    fight.husk().setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
                    fight.raise(1);
                    fight.expect(fight.hit(), 0, "Weapon");
                    fight.helper()
                            .assertFalse(
                                    player.getCooldowns().isOnCooldown(Items.SHIELD),
                                    "Shield disabled");
                    fight.lower();
                    fight.after(
                            12,
                            () -> {
                                shield(fight);
                                fight.expect(fight.hit(), 0, "Shield");
                                fight.helper()
                                        .assertTrue(
                                                player.getCooldowns().isOnCooldown(Items.SHIELD),
                                                "Shield not disabled");
                                fight.helper().assertFalse(player.isBlocking(), "Still blocking");
                                fight.end();
                            });
                });
    }
}
