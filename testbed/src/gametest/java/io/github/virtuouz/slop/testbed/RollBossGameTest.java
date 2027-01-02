package io.github.virtuouz.slop.testbed;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.combat.impl.Knockdown;
import io.github.virtuouz.slop.combat.impl.Rolls;
import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * A roll against the real moves of Mob Affixes' bosses. Each move is first made once at a player
 * who stands still, to learn when it arrives, and then three times more with a roll begun 5, 6 and
 * 7 ticks before that.
 */
public final class RollBossGameTest implements FabricGameTest {
    private static final Vec3 PLAYER = new Vec3(3.5, 2, 1.5);

    // New players can't be hurt for this long.
    private static final int SPAWN_PROTECTION = 61;

    // Long enough for a pool or an arrow of the last run to be gone.
    private static final int RUN = 220;

    private static final int[] BEFORE = {0, 5, 6, 7};

    // The same with a second roll as soon as the first is over, which is eight ticks later. The hit
    // comes in the first, in the gap, in the second and after it.
    private static final int[] BEFORE_TWO = {0, 6, 7, 9, 11, 12, 15};

    @GameTest(template = EMPTY_STRUCTURE, batch = "roll_cleave", timeoutTicks = 1000)
    public void aMeleeHit(GameTestHelper helper) {
        // Three blocks off: the Titan is 3.5 wide, and boxes that overlap push each other apart.
        new Fight(helper, EntityType.ZOMBIE, "cleave", 3, false, "gravelord", "venomous").start();
    }

    /** With wraithsteel's second roll. Whoever rolls too early and then again at once is hit. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "roll_twice", timeoutTicks = 1800)
    public void aSecondRollIsNoWayOutOfAnEarlyOne(GameTestHelper helper) {
        Fight fight =
                new Fight(helper, EntityType.ZOMBIE, "cleave", 3, false, "gravelord", "venomous");
        fight.rolls = BEFORE_TWO;
        fight.start();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "roll_fissure", timeoutTicks = 1000)
    public void aShockwaveThatPushes(GameTestHelper helper) {
        new Fight(helper, EntityType.CREEPER, "lesser_fissure", 4, false, "lesser_fissure").start();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "roll_arrow", timeoutTicks = 1000)
    public void aProjectile(GameTestHelper helper) {
        new Fight(helper, EntityType.SKELETON, "rune_arrow", 5, false, "rune_arrow").start();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "roll_pool", timeoutTicks = 1000)
    public void aBurningPool(GameTestHelper helper) {
        new Fight(helper, EntityType.CREEPER, "cinder_spit", 5, true, "cinder_spit").start();
    }

    // The server ticks in which each player was hurt. Health would only show it a tick late, or
    // not,
    // depending on whether the test or the move comes first within a tick.
    private static final Map<UUID, List<Integer>> HURT = new ConcurrentHashMap<>();

    static {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
            if (entity instanceof ServerPlayer hurt) {
                HURT.computeIfAbsent(hurt.getUUID(), id -> new CopyOnWriteArrayList<>())
                        .add(hurt.server.getTickCount());
            }
        });
    }

    private static final class Fight {
        private final GameTestHelper helper;
        private final EntityType<? extends Mob> type;
        private final String move;
        private final int distance;
        // It hurts again and again while you stand in it.
        private final boolean stays;
        private final String[] keywords;
        private int[] rolls = BEFORE;
        private int number;
        private ServerPlayer player;
        private ItemStack chestplate;
        private Mob boss;
        private int run;
        // Of the running move, in ticks since it began.
        private int age;
        private int began;
        private final List<Integer> hurts = new ArrayList<>();
        private double pushed;
        private boolean poisoned;
        private boolean alight;
        private boolean worn;
        // What the move does to someone who stands still.
        private int arrives;
        private boolean pushes;

        Fight(
                GameTestHelper helper,
                EntityType<? extends Mob> type,
                String move,
                int distance,
                boolean stays,
                String... keywords) {
            this.helper = helper;
            this.type = type;
            this.move = move;
            this.distance = distance;
            this.stays = stays;
            this.keywords = keywords;
        }

        void start() {
            for (int x = 0; x < 8; x++) {
                for (int z = 0; z < 8; z++) {
                    helper.setBlock(x, 1, z, Blocks.STONE);
                }
            }
            player = player(helper);
            player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            if (rolls == BEFORE_TWO) {
                player.setItemSlot(
                        EquipmentSlot.MAINHAND, new ItemStack(Items.WARPED_FUNGUS_ON_A_STICK));
            }
            helper.runAfterDelay(SPAWN_PROTECTION, this::begin);
        }

        private void begin() {
            player.removeAllEffects();
            player.clearFire();
            player.setTicksFrozen(0);
            player.setHealth(player.getMaxHealth());
            player.invulnerableTime = 0;
            player.setDeltaMovement(Vec3.ZERO);
            Vec3 spot = helper.absoluteVec(PLAYER);
            player.teleportTo(spot.x, spot.y, spot.z);
            player.setOnGround(true);
            chestplate = new ItemStack(Items.IRON_CHESTPLATE);
            player.setItemSlot(EquipmentSlot.CHEST, chestplate);

            boss = helper.spawnWithNoFreeWill(type, PLAYER.add(0, 0, distance));
            boss.setNoAi(true);
            boss.setYRot(180);
            boss.setYBodyRot(180);
            boss.setYHeadRot(180);
            boss.setOnGround(true);
            AffixedMobs.assign(
                    boss,
                    Tier.NETHERITE,
                    Arrays.stream(keywords).map(id -> Keywords.get(id).orElseThrow()).toList(),
                    false);
            // Its moves run only for mobs that had their affixes when they entered the world.
            Behaviors.load(boss);
            boss.setTarget(player);
            helper.assertTrue(Behaviors.startMove(boss, move), "No " + move);
            age = 0;
            began = helper.getLevel().getServer().getTickCount();
            HURT.remove(player.getUUID());
            hurts.clear();
            pushed = 0;
            poisoned = false;
            alight = false;
            worn = false;
            watch();
        }

        private void watch() {
            helper.runAfterDelay(
                    1,
                    () -> {
                        age = helper.getLevel().getServer().getTickCount() - began;
                        hurts.clear();
                        HURT.getOrDefault(player.getUUID(), List.of())
                                .forEach(tick -> hurts.add(tick - began));
                        pushed = Math.max(pushed, player.getDeltaMovement().horizontalDistance());
                        poisoned |= player.hasEffect(net.minecraft.world.effect.MobEffects.POISON);
                        alight |= player.getRemainingFireTicks() > 0;
                        worn |= chestplate.getDamageValue() > 0;
                        int since = age - (arrives - rolls[run]);
                        if (run > 0 && (since == 0 || since == 8 && rolls == BEFORE_TWO)) {
                            boolean rolled = Rolls.roll(player, ++number, 1, 0);
                            if (since == 8 && rolls[run] == 7) {
                                // The gap lets Cleave land one tick before the second input.
                                // The player must still take the hit and cannot cancel the fall.
                                helper.assertTrue(
                                        hurts.contains(arrives)
                                                && Knockdown.active(player)
                                                && !rolled,
                                        "second roll escaped cleave");
                            } else
                                helper.assertTrue(
                                        rolled, "Roll refused at " + age + " before " + rolls[run]);
                        }
                        // Long enough to see the hit and what comes with it, too short for a next
                        // move.
                        int enough = stays ? 90 : arrives + 8;
                        if (run == 0 && hurts.isEmpty()) {
                            helper.assertTrue(age < 100, move + " never arrived");
                            watch();
                        } else if (run == 0) {
                            arrives = age;
                            pushes = pushed > 0.01;
                            helper.assertTrue(age > 7, "Too quick to roll against: " + age);
                            next();
                        } else if (age < enough) {
                            watch();
                        } else {
                            check();
                            next();
                        }
                    });
        }

        private void check() {
            int before = rolls[run];
            String what =
                    move
                            + ", rolled "
                            + before
                            + " ticks before: hurt at "
                            + hurts
                            + ", hit "
                            + arrives
                            + ", pushed "
                            + pushed
                            + ", poisoned "
                            + poisoned
                            + ", alight "
                            + alight
                            + ", armor worn "
                            + worn;
            if (rolls == BEFORE_TWO) {
                boolean safe = before <= 6 || before >= 9 && before <= 11;
                helper.assertTrue(hurts.contains(arrives) != safe, what);
                return;
            }
            if (before == 7) {
                helper.assertTrue(hurts.contains(arrives), what);
                return;
            }
            int free = arrives - before + 6;
            helper.assertTrue(hurts.stream().noneMatch(tick -> tick <= free), what);
            if (stays) {
                // Still standing in it: it hurts again afterwards.
                helper.assertTrue(!hurts.isEmpty(), what);
            } else {
                helper.assertTrue(
                        hurts.isEmpty() && pushed < 0.01 && !poisoned && !alight && !worn, what);
            }
        }

        private void next() {
            if (run == 0) {
                // The shockwave is here to show that a push is kept off too.
                helper.assertTrue(pushes || !move.equals("lesser_fissure"), "No push to avoid");
            }
            int left = Math.max(1, RUN - age);
            boss.discard();
            run++;
            if (run < rolls.length) {
                helper.runAfterDelay(left, this::begin);
            } else {
                helper.getLevel().getServer().getPlayerList().remove(player);
                helper.succeed();
            }
        }
    }

    private static ServerPlayer player(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(UUID.randomUUID(), "roll-boss"), false);
        ServerPlayer player =
                new ServerPlayer(
                        level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 spot = helper.absoluteVec(PLAYER);
        player.teleportTo(level, spot.x, spot.y, spot.z, 0, 0);
        return player;
    }
}
