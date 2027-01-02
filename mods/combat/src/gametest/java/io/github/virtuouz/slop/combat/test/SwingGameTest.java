package io.github.virtuouz.slop.combat.test;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.combat.api.Arc;
import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.api.Stamina;
import io.github.virtuouz.slop.combat.impl.SwingTimer;
import io.github.virtuouz.slop.combat.impl.Swings;
import io.github.virtuouz.slop.combat.impl.Targets;
import io.github.virtuouz.slop.combat.mixin.LivingEntityAccessor;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Attacks as the server handles them. Players stand at z 1.5 and look south. */
public final class SwingGameTest implements FabricGameTest {
    private static final Vec3 PLAYER = new Vec3(3.5, 2, 1.5);
    private static final Vec3 NEAR = new Vec3(3.5, 2, 3.5);

    // A diamond sword's 7 damage, as its two light attacks do it.
    private static final float FIRST = 7 * 0.95F;

    // A sword swing is 12.5 ticks long and hits in its second.
    private static final int HIT = 2;
    private static final int HEAVY_HIT = 4;

    private static final String PART = "slop_combat_part";
    private static final Map<ServerPlayer, EmbeddedChannel> CHANNELS = new HashMap<>();
    private static final Map<Entity, Entity> PARTS = new HashMap<>();
    private static final Map<Entity, List<Float>> HITS = new HashMap<>();
    private static final Map<Entity, List<Boolean>> HEAVY = new HashMap<>();
    private static final Map<Entity, List<Double>> STAGGERED = new HashMap<>();

    static {
        // As a mod does that gives a mob several hitboxes: the attack goes on to the mob.
        AttackEntityCallback.EVENT.register((player, level, hand, target, result) -> {
            if (!target.getTags().contains(PART)) {
                return InteractionResult.PASS;
            }
            player.attack(PARTS.get(target));
            return InteractionResult.SUCCESS;
        });
        CombatSignals.HIT.register((attacker, target, damage, heavy, swing) -> {
            if (HITS.containsKey(target)) {
                HITS.get(target).add(damage);
                HEAVY.computeIfAbsent(target, key -> new ArrayList<>()).add(heavy);
            }
        });
        Stagger.ADDED.register((mob, player, points) ->
                STAGGERED.computeIfAbsent(mob, key -> new ArrayList<>()).add(points));
    }

    private static ServerPlayer player(GameTestHelper helper, Vec3 at, ItemStack weapon) {
        return player(helper, at, weapon, new GameProfile(UUID.randomUUID(), "swing-test"));
    }

    private static ServerPlayer player(
            GameTestHelper helper, Vec3 at, ItemStack weapon, GameProfile profile) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
        ServerPlayer player =
                new ServerPlayer(
                        level.getServer(),
                        level,
                        cookie.gameProfile(),
                        cookie.clientInformation()) {
                    @Override
                    public boolean isSpectator() {
                        return getTags().contains("spectating");
                    }

                    @Override
                    public boolean isCreative() {
                        return getTags().contains("creative");
                    }
                };
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        CHANNELS.put(player, new EmbeddedChannel(connection));
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 spot = helper.absoluteVec(at);
        player.teleportTo(level, spot.x, spot.y, spot.z, 0, 0);
        player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, weapon);
        player.setOnGround(true);
        return player;
    }

    /** These are the tests of swings, which swords no longer do. */
    private static ItemStack sword() {
        return SwingingSword.stack();
    }

    private static <T extends Mob> T mob(GameTestHelper helper, EntityType<T> type, Vec3 at) {
        T mob = helper.spawnWithNoFreeWill(type, at);
        mob.setNoAi(true);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        mob.setHealth(1000);
        return mob;
    }

    private static float lost(Mob mob) {
        return mob.getMaxHealth() - mob.getHealth();
    }

    private static void expectLost(GameTestHelper helper, Mob mob, float damage, String what) {
        helper.assertTrue(
                Math.abs(lost(mob) - damage) < 0.01F,
                what + ": lost " + lost(mob) + ", not " + damage);
    }

    private static boolean swing(ServerPlayer player, int number) {
        return Swings.attack(player, number, 0);
    }

    private static boolean hit(ServerPlayer player, int number, Entity... targets) {
        List<Integer> ids = new ArrayList<>();
        for (Entity target : targets) {
            ids.add(target.getId());
        }
        return Swings.hits(player, number, ids);
    }

    private static void end(GameTestHelper helper, ServerPlayer... players) {
        for (ServerPlayer player : players) {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    /** One swing at the targets, its hits sent at the hit moment. */
    private static void swingAt(
            GameTestHelper helper,
            ServerPlayer player,
            Consumer<ServerPlayer> then,
            Entity... targets) {
        helper.runAfterDelay(
                1,
                () -> {
                    helper.assertTrue(swing(player, 1), "Swing refused");
                    helper.runAfterDelay(
                            HIT,
                            () -> {
                                helper.assertTrue(hit(player, 1, targets), "Hits refused");
                                // Later in the same tick the engine has applied them.
                                helper.runAfterDelay(1, () -> then.accept(player));
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
    public void aSwordDoesVanillasDamagePerSecond(GameTestHelper helper) {
        ServerPlayer player = player(helper, PLAYER, sword());
        ServerPlayer plain = player(helper, new Vec3(1.5, 2, 1.5), sword());
        Mob cow = mob(helper, EntityType.COW, NEAR);
        Mob other = mob(helper, EntityType.COW, new Vec3(1.5, 2, 3.5));
        SwingTimer timer = new SwingTimer();
        int swings = 24;
        // Swings started, the tick of the first and of the pending hits.
        long[] state = {0, -1, -1};
        helper.runAfterDelay(
                30,
                () -> {
                    // Vanilla's own full hit, for comparison. A test's player doesn't tick, so its
                    // cooldown is set as if it had waited.
                    var waited = (LivingEntityAccessor) plain;
                    waited.slop_combat$updateEquipment();
                    waited.slop_combat$setAttackStrengthTicker(100);
                    plain.attack(other);
                });
        helper.onEachTick(() -> {
            long now = helper.getLevel().getServer().getTickCount();
            if (helper.getTick() < 31) {
                return;
            }
            if (state[2] == now) {
                helper.assertTrue(hit(player, (int) state[0], cow), "Hits refused");
            }
            var weapon =
                    Movesets.of(helper.getLevel().registryAccess(), player.getMainHandItem())
                            .orElseThrow();
            if (state[0] > swings || !timer.free(now, 0)) {
                return;
            }
            SwingTimer.Swing next =
                    timer.start(now, 0, weapon.id(), weapon.moveset(), 1.6).orElseThrow();
            state[0]++;
            if (state[1] < 0) {
                state[1] = now;
            }
            if (state[0] <= swings) {
                helper.assertTrue(swing(player, (int) state[0]), "Swing " + state[0] + " refused");
                state[2] = now + next.attack().hitTick(next.length());
                return;
            }
            // Vanilla's rate is one full hit for every 1 / attack speed seconds.
            double vanilla = lost(other) * 1.6 / 20;
            double engine = lost(cow) / (double) (now - state[1]);
            helper.assertTrue(Math.abs(lost(other) - 7) < 0.01F, "Vanilla did " + lost(other));
            helper.assertTrue(
                    Math.abs(engine / vanilla - 1) <= 0.02,
                    "Damage per tick " + engine + ", vanilla " + vanilla);
            end(helper, player, plain);
        });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void twoPlayersBothDoFullDamage(GameTestHelper helper) {
        ServerPlayer one = player(helper, PLAYER, sword());
        ServerPlayer two = player(helper, new Vec3(2.5, 2, 1.5), sword());
        Mob cow = mob(helper, EntityType.CREEPER, NEAR);
        HITS.put(cow, new ArrayList<>());
        helper.runAfterDelay(
                1,
                () -> {
                    swing(one, 1);
                    swing(two, 1);
                    helper.runAfterDelay(
                            HIT,
                            () -> {
                                hit(one, 1, cow);
                                hit(two, 1, cow);
                                helper.runAfterDelay(
                                        1,
                                        () -> {
                                            expectLost(helper, cow, 2 * FIRST, "Two players");
                                            helper.assertTrue(
                                                    HITS.get(cow).size() == 2,
                                                    "HIT fired " + HITS.get(cow));
                                            end(helper, one, two);
                                        });
                            });
                });
    }

    /** One that can be pushed about, unlike those without AI. */
    private static Mob loose(GameTestHelper helper, Vec3 at) {
        Mob mob = mob(helper, EntityType.CREEPER, at);
        mob.setNoAi(false);
        mob.setSilent(true);
        return mob;
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aLightHitPushesAsFarAsVanillasButLiftsNobody(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
        ItemStack knocking = sword();
        knocking.enchant(
                helper.getLevel()
                        .registryAccess()
                        .lookupOrThrow(Registries.ENCHANTMENT)
                        .getOrThrow(Enchantments.KNOCKBACK),
                1);
        List<ServerPlayer> players =
                List.of(
                        player(helper, new Vec3(1.5, 2, 0.5), sword()),
                        player(helper, new Vec3(4, 2, 0.5), sword()),
                        player(helper, new Vec3(6.5, 2, 0.5), knocking));
        List<Mob> mobs = new ArrayList<>();
        for (ServerPlayer player : players) {
            Vec3 at = helper.relativeVec(player.position());
            mobs.add(loose(helper, at.add(0, 0, 1.6)));
        }
        double[] highest = new double[3];
        helper.onEachTick(() -> {
            for (int i = 0; i < 3; i++) {
                highest[i] = Math.max(highest[i], helper.relativeVec(mobs.get(i).position()).y - 2);
            }
        });
        helper.runAfterDelay(
                10,
                () -> {
                    helper.assertTrue(mobs.getFirst().onGround(), "Not standing yet");
                    Arrays.fill(highest, 0);
                    var waited = (LivingEntityAccessor) players.get(1);
                    waited.slop_combat$updateEquipment();
                    waited.slop_combat$setAttackStrengthTicker(100);
                    players.get(1).attack(mobs.get(1));
                    for (int i : new int[] {0, 2}) {
                        helper.assertTrue(swing(players.get(i), 1), "Swing refused");
                    }
                    helper.runAfterDelay(
                            HIT,
                            () -> {
                                hit(players.get(0), 1, mobs.get(0));
                                hit(players.get(2), 1, mobs.get(2));
                            });
                });
        helper.runAfterDelay(
                50,
                () -> {
                    double engine = helper.relativeVec(mobs.get(0).position()).z - 2.1;
                    double vanilla = helper.relativeVec(mobs.get(1).position()).z - 2.1;
                    helper.assertTrue(lost(mobs.get(0)) > 0, "No damage");
                    helper.assertTrue(highest[1] > 0.5, "Vanilla lifts, but " + highest[1]);
                    helper.assertTrue(highest[0] < 0.01, "Lifted by " + highest[0]);
                    helper.assertTrue(highest[2] > 0.2, "Knockback's hop: " + highest[2]);
                    helper.assertTrue(
                            Math.abs(engine / vanilla - 1) < 0.1,
                            "Pushed by " + engine + ", vanilla " + vanilla);
                    end(helper, players.toArray(ServerPlayer[]::new));
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void hitsThatAreNotTrueDoNothing(GameTestHelper helper) {
        ServerPlayer player = player(helper, PLAYER, sword());
        Mob cow = mob(helper, EntityType.COW, NEAR);
        Mob far = mob(helper, EntityType.CREEPER, new Vec3(3.5, 2, 7.5));
        // Behind a wall to the player's side, inside the slice and in reach.
        Mob hidden = mob(helper, EntityType.CREEPER, new Vec3(1.5, 2, 3.5));
        for (int y = 1; y <= 5; y++) {
            helper.setBlock(new BlockPos(2, y, 2), Blocks.STONE);
            helper.setBlock(new BlockPos(1, y, 2), Blocks.STONE);
        }
        helper.runAfterDelay(
                1,
                () -> {
                    helper.assertFalse(Swings.attack(player, 1, 7), "An unknown kind");
                    // Heavy: a light hit comes too soon after its start to be far too early.
                    helper.assertTrue(heavy(player, 1), "Swing refused");
                    helper.assertFalse(swing(player, 2), "A second swing at once");
                    helper.assertFalse(hit(player, 1, cow), "Hits far too early");
                    helper.assertFalse(hit(player, 9, cow), "Hits of an unknown swing");
                    helper.runAfterDelay(
                            HEAVY_HIT,
                            () -> {
                                expectLost(helper, cow, 0, "Before the true hits");
                                helper.assertTrue(
                                        Swings.hits(
                                                player, 1, List.of(-5, 999_999, player.getId())),
                                        "Hits refused");
                                helper.assertFalse(
                                        hit(player, 1, cow), "A second message for one swing");
                                helper.runAfterDelay(
                                        16,
                                        () -> {
                                            helper.assertFalse(
                                                    swing(player, 1), "A number used before");
                                            helper.assertTrue(
                                                    swing(player, 2), "Second swing refused");
                                            helper.runAfterDelay(
                                                    HIT,
                                                    () -> {
                                                        hit(player, 2, far, hidden);
                                                        helper.runAfterDelay(
                                                                9,
                                                                () -> {
                                                                    swing(player, 3);
                                                                    helper.runAfterDelay(
                                                                            HIT + 8,
                                                                            () -> {
                                                                                helper.assertFalse(
                                                                                        hit(
                                                                                                player,
                                                                                                3,
                                                                                                cow),
                                                                                        "Hits too late");
                                                                                expectLost(
                                                                                        helper, cow,
                                                                                        0, "Cow");
                                                                                expectLost(
                                                                                        helper, far,
                                                                                        0,
                                                                                        "Too far");
                                                                                expectLost(
                                                                                        helper,
                                                                                        hidden,
                                                                                        0,
                                                                                        "Through a wall");
                                                                                end(helper, player);
                                                                            });
                                                                });
                                                    });
                                        });
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void onlyAPlayerWhoCanFightSwings(GameTestHelper helper) {
        ServerPlayer watching = player(helper, PLAYER, sword());
        ServerPlayer dead = player(helper, PLAYER, sword());
        ServerPlayer bare = player(helper, PLAYER, ItemStack.EMPTY);
        ServerPlayer flooding = player(helper, PLAYER, sword());
        helper.runAfterDelay(
                1,
                () -> {
                    watching.addTag("spectating");
                    dead.setHealth(0);
                    helper.assertFalse(swing(watching, 1), "A spectator");
                    helper.assertFalse(swing(dead, 1), "The dead");
                    helper.assertFalse(swing(bare, 1), "Bare hands");
                    for (int i = 0; i < 100; i++) {
                        Swings.hits(flooding, 1, List.of());
                    }
                    helper.assertFalse(swing(flooding, 1), "After a flood of messages");
                    end(helper, watching, dead, bare, flooding);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aSwingHitsOnceAndOnlyWhatItIsSent(GameTestHelper helper) {
        ServerPlayer player = player(helper, PLAYER, sword());
        Mob cow = mob(helper, EntityType.COW, NEAR);
        // Right next to it, where vanilla's sweep would reach.
        Mob beside = mob(helper, EntityType.COW, new Vec3(4.6, 2, 3.5));
        List<Entity> parts = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            Entity part = helper.spawn(EntityType.INTERACTION, new Vec3(3.5, 2.5, 2.8));
            part.addTag(PART);
            PARTS.put(part, cow);
            parts.add(part);
        }
        swingAt(
                helper,
                player,
                done -> {
                    expectLost(helper, cow, FIRST, "A mob of parts");
                    expectLost(helper, beside, 0, "The mob beside it");
                    end(helper, player);
                },
                parts.get(0),
                cow,
                cow,
                parts.get(1));
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void petsAndStandsAreHitOnlyWhenAimedAt(GameTestHelper helper) {
        ServerPlayer player = player(helper, PLAYER, sword());
        Mob cow = mob(helper, EntityType.COW, NEAR);
        var pet = mob(helper, EntityType.WOLF, new Vec3(5.2, 2, 3.0));
        pet.setTame(true, false);
        // Attacking, so only being one's own keeps it out.
        pet.setAggressive(true);
        pet.setOwnerUUID(player.getUUID());
        var stand = helper.spawn(EntityType.ARMOR_STAND, new Vec3(1.8, 2, 3.0));
        swingAt(
                helper,
                player,
                done -> {
                    expectLost(helper, cow, FIRST, "Cow");
                    expectLost(helper, pet, 0, "Own wolf beside the aim");
                    helper.assertTrue(!stand.isRemoved() && stand.lastHit == 0, "Stand was hit");
                    end(helper, player);
                },
                cow,
                pet,
                stand);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void peacefulMobsAreSparedBesideAnEnemy(GameTestHelper helper) {
        ServerPlayer player = player(helper, PLAYER, sword());
        Mob zombie = mob(helper, EntityType.ZOMBIE, NEAR);
        Mob villager = mob(helper, EntityType.VILLAGER, new Vec3(2.2, 2, 3.5));
        Mob enderman = mob(helper, EntityType.ENDERMAN, new Vec3(4.8, 2, 3.5));
        Mob golem = mob(helper, EntityType.IRON_GOLEM, new Vec3(5.5, 2, 4));
        golem.setAggressive(true);
        swingAt(
                helper,
                player,
                done -> {
                    helper.assertTrue(lost(zombie) > 0, "Zombie unhurt");
                    expectLost(helper, villager, 0, "Villager");
                    expectLost(helper, enderman, 0, "Calm enderman");
                    expectLost(helper, golem, 0, "Fighting golem");
                    end(helper, player);
                },
                zombie,
                villager,
                enderman,
                golem);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aVillagerAimedAtIsHit(GameTestHelper helper) {
        ServerPlayer player = player(helper, PLAYER, sword());
        Mob villager = mob(helper, EntityType.VILLAGER, NEAR);
        swingAt(
                helper,
                player,
                done -> {
                    expectLost(helper, villager, FIRST, "Villager");
                    end(helper, player);
                },
                villager);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void anAttackingEndermanIsTakenAlong(GameTestHelper helper) {
        ServerPlayer player = player(helper, PLAYER, sword());
        Mob enderman = mob(helper, EntityType.ENDERMAN, new Vec3(4.8, 2, 3.5));
        enderman.setAggressive(true);
        swingAt(
                helper,
                player,
                done -> {
                    expectLost(helper, enderman, FIRST, "Attacking enderman");
                    end(helper, player);
                },
                enderman);
    }

    private static List<Mob> creepers(GameTestHelper helper) {
        return List.of(
                mob(helper, EntityType.CREEPER, NEAR),
                mob(helper, EntityType.CREEPER, new Vec3(2.4, 2, 3.5)),
                mob(helper, EntityType.CREEPER, new Vec3(4.6, 2, 3.5)));
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aSwingWearsTheWeaponOnce(GameTestHelper helper) {
        ServerPlayer player = player(helper, PLAYER, sword());
        List<Mob> creepers = creepers(helper);
        swingAt(
                helper,
                player,
                done -> {
                    creepers.forEach(mob -> expectLost(helper, mob, FIRST, "Creeper"));
                    int worn = player.getMainHandItem().getDamageValue();
                    helper.assertTrue(worn == 1, "Worn " + worn);
                    end(helper, player);
                },
                creepers.toArray(Entity[]::new));
    }

    /** As with vanilla's sweep: on its last point it still hits them all, then breaks. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void theWeaponBreaksAfterItsLastSwing(GameTestHelper helper) {
        ItemStack weapon = sword();
        weapon.setDamageValue(weapon.getMaxDamage() - 1);
        ServerPlayer player = player(helper, PLAYER, weapon);
        List<Mob> creepers = creepers(helper);
        swingAt(
                helper,
                player,
                done -> {
                    creepers.forEach(mob -> expectLost(helper, mob, FIRST, "Creeper"));
                    helper.assertTrue(player.getMainHandItem().isEmpty(), "Not broken");
                    end(helper, player);
                },
                creepers.toArray(Entity[]::new));
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void enchantmentsStillApply(GameTestHelper helper) {
        ItemStack weapon = sword();
        var enchantments =
                helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        weapon.enchant(enchantments.getHolderOrThrow(Enchantments.SHARPNESS), 5);
        weapon.enchant(enchantments.getHolderOrThrow(Enchantments.FIRE_ASPECT), 2);
        ServerPlayer player = player(helper, PLAYER, weapon);
        Mob cow = mob(helper, EntityType.COW, NEAR);
        swingAt(
                helper,
                player,
                done -> {
                    // Sharpness V adds 3.
                    expectLost(helper, cow, 10 * 0.95F, "Sharpness");
                    helper.assertTrue(cow.getRemainingFireTicks() > 0, "Not on fire");
                    end(helper, player);
                },
                cow);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void vanillasAttackMessageIsDroppedForWeapons(GameTestHelper helper) {
        ServerPlayer weapon = player(helper, PLAYER, sword());
        ServerPlayer tool = player(helper, PLAYER, new ItemStack(Items.IRON_PICKAXE));
        Mob cow = mob(helper, EntityType.COW, NEAR);
        Mob other = mob(helper, EntityType.COW, NEAR);
        helper.runAfterDelay(
                30,
                () -> {
                    weapon.connection.handleInteract(
                            ServerboundInteractPacket.createAttackPacket(cow, false));
                    tool.connection.handleInteract(
                            ServerboundInteractPacket.createAttackPacket(other, false));
                    expectLost(helper, cow, 0, "With a sword");
                    helper.assertTrue(lost(other) > 0, "A pickaxe no longer attacks");
                    end(helper, weapon, tool);
                });
    }

    private static boolean slowed(ServerPlayer player) {
        return player.getAttribute(Attributes.MOVEMENT_SPEED).getModifier(Swings.SLOW) != null;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theSlowingEndsWithTheSwing(GameTestHelper helper) {
        ServerPlayer finishing = player(helper, PLAYER, sword());
        ServerPlayer switching = player(helper, PLAYER, sword());
        ServerPlayer dying = player(helper, PLAYER, sword());
        ServerPlayer leaving = player(helper, PLAYER, sword());
        ServerPlayer watching = player(helper, PLAYER, sword());
        Mob cow = mob(helper, EntityType.COW, NEAR);
        List<ServerPlayer> all = List.of(finishing, switching, dying, leaving, watching);
        helper.runAfterDelay(
                1,
                () -> {
                    double walking = finishing.getAttributeValue(Attributes.MOVEMENT_SPEED);
                    all.forEach(player -> helper.assertTrue(swing(player, 1), "Swing refused"));
                    helper.assertTrue(
                            Math.abs(
                                            finishing.getAttributeValue(Attributes.MOVEMENT_SPEED)
                                                    - walking * 0.6)
                                    < 1.0E-6,
                            "Not at 60%");
                    helper.runAfterDelay(
                            HIT,
                            () -> {
                                hit(switching, 1, cow);
                                switching.getInventory().selected = 1;
                                dying.setHealth(0);
                                watching.addTag("spectating");
                                // As when the connection is lost.
                                CHANNELS.get(leaving).close();
                                helper.assertFalse(slowed(leaving), "Slowed after leaving");
                                helper.runAfterDelay(
                                        2,
                                        () -> {
                                            helper.assertTrue(
                                                    slowed(finishing), "Freed during the swing");
                                            helper.assertFalse(
                                                    slowed(switching),
                                                    "Slowed after switching items");
                                            helper.assertFalse(slowed(dying), "Slowed after dying");
                                            helper.assertFalse(
                                                    slowed(watching), "Slowed as a spectator");
                                            helper.runAfterDelay(
                                                    13,
                                                    () -> {
                                                        helper.assertFalse(
                                                                slowed(finishing),
                                                                "Slowed after the swing");
                                                        end(
                                                                helper, finishing, switching, dying,
                                                                watching);
                                                    });
                                        });
                            });
                });
    }

    /** The hits were suggested in time, but the weapon was put away before they landed. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void switchingItemsCancelsTheHit(GameTestHelper helper) {
        ServerPlayer player = player(helper, PLAYER, sword());
        Mob cow = mob(helper, EntityType.COW, NEAR);
        helper.runAfterDelay(
                1,
                () -> {
                    swing(player, 1);
                    helper.assertTrue(hit(player, 1, cow), "Hits refused");
                    expectLost(helper, cow, 0, "Before the hit moment");
                    player.getInventory().selected = 1;
                    helper.runAfterDelay(
                            4,
                            () -> {
                                expectLost(helper, cow, 0, "After switching");
                                end(helper, player);
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aClickAtABlockMinesUnlessAnEnemyIsInTheWay(GameTestHelper helper) {
        ServerPlayer player = player(helper, PLAYER, sword());
        Arc arc = new Arc(3, 90, 3);
        mob(helper, EntityType.COW, NEAR);
        Mob enderman = mob(helper, EntityType.ENDERMAN, new Vec3(4.4, 2, 3.5));
        helper.runAfterDelay(
                1,
                () -> {
                    helper.assertTrue(
                            Targets.mines(player, arc), "A peaceful mob kept from mining");
                    enderman.setAggressive(true);
                    helper.assertFalse(Targets.mines(player, arc), "An attacking enderman didn't");
                    enderman.setAggressive(false);
                    mob(helper, EntityType.ZOMBIE, new Vec3(2.8, 2, 3.5));
                    helper.runAfterDelay(
                            1,
                            () -> {
                                helper.assertFalse(Targets.mines(player, arc), "A zombie didn't");
                                end(helper, player);
                            });
                });
    }

    private static final int HEAVY_KIND = 1;

    private static boolean heavy(ServerPlayer player, int number) {
        return Swings.attack(player, number, HEAVY_KIND);
    }

    private static void expectStamina(GameTestHelper helper, ServerPlayer player, double stamina) {
        helper.assertTrue(
                Math.abs(Stamina.get(player) - stamina) < 0.01,
                "Stamina " + Stamina.get(player) + ", not " + stamina);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void othersSeeAHeavyAttackHeldOnlyWhenThereIsOne(GameTestHelper helper) {
        ServerPlayer player = player(helper, PLAYER, sword());
        ServerPlayer bare = player(helper, NEAR, ItemStack.EMPTY);
        helper.runAfterDelay(
                1,
                () -> {
                    helper.assertFalse(Swings.hold(bare, true), "Held with an empty hand");
                    helper.assertFalse(Swings.hold(player, false), "Let go without holding");
                    helper.assertTrue(Swings.hold(player, true), "Holding refused");
                    helper.assertFalse(Swings.hold(player, true), "Told twice");
                    expectStamina(helper, player, 100);
                    helper.assertFalse(slowed(player), "Slowed by holding");
                    helper.assertTrue(heavy(player, 1), "Heavy attack refused");
                    helper.assertTrue(Swings.hold(player, false), "Letting go not told");
                    end(helper, player, bare);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aHeavyAttackCostsStaminaAndLandsAfterItsWindUp(GameTestHelper helper) {
        ServerPlayer player = player(helper, PLAYER, sword());
        Mob creeper = mob(helper, EntityType.CREEPER, NEAR);
        creeper.addTag(StaggerGameTest.REGISTERED);
        HITS.put(creeper, new ArrayList<>());
        helper.runAfterDelay(
                1,
                () -> {
                    helper.assertTrue(heavy(player, 1), "Heavy attack refused");
                    expectStamina(helper, player, 80);
                    helper.assertTrue(slowed(player), "Not slowed");
                    helper.assertFalse(hit(player, 1, creeper), "Hits before the wind-up");
                    // A sword's heavy swing is 18.75 ticks long and hits in its fourth.
                    helper.runAfterDelay(
                            2,
                            () -> {
                                helper.assertTrue(hit(player, 1, creeper), "Hits refused");
                                expectLost(helper, creeper, 0, "Before the hit moment");
                                helper.runAfterDelay(
                                        4,
                                        () -> {
                                            expectLost(helper, creeper, 7 * 1.7F, "Heavy");
                                            helper.assertTrue(
                                                    HEAVY.get(creeper).equals(List.of(true)),
                                                    "HIT said " + HEAVY.get(creeper));
                                            helper.assertTrue(
                                                    STAGGERED.get(creeper).equals(List.of(15.0)),
                                                    "Stagger " + STAGGERED.get(creeper));
                                            int worn = player.getMainHandItem().getDamageValue();
                                            helper.assertTrue(worn == 1, "Worn " + worn);
                                            end(helper, player);
                                        });
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void withoutStaminaOnlyLightAttacksWork(GameTestHelper helper) {
        ServerPlayer player = player(helper, PLAYER, sword());
        Mob creeper = mob(helper, EntityType.CREEPER, NEAR);
        HITS.put(creeper, new ArrayList<>());
        helper.runAfterDelay(
                1,
                () -> {
                    helper.assertTrue(Stamina.spend(player, 81), "Could not spend");
                    helper.assertFalse(Stamina.spend(player, 20), "Spent more than there is");
                    helper.assertFalse(heavy(player, 1), "Heavy attack without stamina");
                    helper.assertFalse(slowed(player), "A refused attack slowed");
                    expectStamina(helper, player, 19);
                    helper.assertTrue(swing(player, 2), "Light attack refused");
                    expectStamina(helper, player, 19);
                    helper.runAfterDelay(
                            HIT,
                            () -> {
                                hit(player, 2, creeper);
                                helper.runAfterDelay(
                                        1,
                                        () -> {
                                            helper.assertTrue(
                                                    HEAVY.get(creeper).equals(List.of(false)),
                                                    "HIT said " + HEAVY.get(creeper));
                                            helper.assertTrue(
                                                    STAGGERED.get(creeper).equals(List.of(10.0)),
                                                    "Missing knock_points must use the default");
                                            expectStamina(helper, player, 19);
                                            // A second after its use it is back at 20 a second.
                                            helper.runAfterDelay(
                                                    27,
                                                    () -> {
                                                        expectStamina(helper, player, 19 + 10);
                                                        end(helper, player);
                                                    });
                                        });
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void nothingButTimeRefillsStamina(GameTestHelper helper) {
        GameProfile profile = new GameProfile(UUID.randomUUID(), "stamina-test");
        ServerPlayer player = player(helper, PLAYER, sword(), profile);
        helper.runAfterDelay(
                1,
                () -> {
                    var players = helper.getLevel().getServer().getPlayerList();
                    helper.assertTrue(Stamina.spend(player, 90), "Could not spend");
                    player.getInventory().selected = 1;
                    expectStamina(helper, player, 10);
                    players.remove(player);
                    ServerPlayer again = player(helper, PLAYER, sword(), profile);
                    expectStamina(helper, again, 10);
                    again.setHealth(0);
                    ServerPlayer reborn =
                            players.respawn(again, false, Entity.RemovalReason.KILLED);
                    expectStamina(helper, reborn, 10);
                    end(helper, reborn);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void creativeModeUsesNoStamina(GameTestHelper helper) {
        ServerPlayer player = player(helper, PLAYER, sword());
        helper.runAfterDelay(
                1,
                () -> {
                    Stamina.spend(player, 100);
                    player.addTag("creative");
                    helper.assertTrue(heavy(player, 1), "Heavy attack refused");
                    expectStamina(helper, player, 100);
                    player.removeTag("creative");
                    expectStamina(helper, player, 0);
                    end(helper, player);
                });
    }
}
