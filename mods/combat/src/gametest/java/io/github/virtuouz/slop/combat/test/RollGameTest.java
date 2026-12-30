package io.github.virtuouz.slop.combat.test;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.combat.api.Stamina;
import io.github.virtuouz.slop.combat.impl.Rolls;
import io.github.virtuouz.slop.combat.impl.Swings;
import io.github.virtuouz.slop.combat.impl.move.CombatTrace;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.Observation;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Rolls as the server handles them. */
public final class RollGameTest implements FabricGameTest {
    private static final Vec3 PLAYER = new Vec3(3.5, 2, 1.5);

    // New players can't be hurt for this long.
    private static final int SPAWN_PROTECTION = 61;

    private static final Map<UUID, Integer> ENDED = new ConcurrentHashMap<>();
    private static final Map<UUID, List<Vec3>> ROLLED = new ConcurrentHashMap<>();

    static {
        CombatSignals.ROLL.register((player, start, direction) ->
                ROLLED.computeIfAbsent(player.getUUID(), id -> new CopyOnWriteArrayList<>())
                        .add(direction));
        CombatSignals.ROLL_END.register(player -> ENDED.merge(player.getUUID(), 1, Integer::sum));
    }

    private static ServerPlayer player(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(UUID.randomUUID(), "roll-test"), false);
        ServerPlayer player =
                new ServerPlayer(
                        level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 spot = helper.absoluteVec(PLAYER);
        player.teleportTo(level, spot.x, spot.y, spot.z, 0, 0);
        player.setOnGround(true);
        return player;
    }

    private static boolean roll(ServerPlayer player, int number) {
        return Rolls.roll(player, number, 0, 2);
    }

    private static void end(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
        helper.succeed();
    }

    private static boolean hurt(ServerPlayer player, DamageSource source) {
        player.invulnerableTime = 0;
        player.setHealth(player.getMaxHealth());
        return player.hurt(source, 4);
    }

    private static boolean hurt(ServerPlayer player) {
        return hurt(player, player.damageSources().magic());
    }

    /** Other mods hear once that a roll is over, also of one that death broke off. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void theEndOfEachRollIsToldOnce(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ServerPlayer dies = player(helper);
        helper.assertTrue(roll(player, 1) && roll(dies, 1), "Roll refused");
        dies.setHealth(0);
        helper.runAfterDelay(
                3,
                () -> {
                    helper.assertTrue(ended(player) == 0, "Over while it still rolls");
                    helper.assertTrue(ended(dies) == 1, "The dead roll on");
                });
        helper.runAfterDelay(
                40,
                () -> {
                    helper.assertTrue(ended(player) == 1, "Told " + ended(player) + " times");
                    helper.assertTrue(ended(dies) == 1, "Told twice");
                    helper.getLevel().getServer().getPlayerList().remove(dies);
                    end(helper, player);
                });
    }

    private static int ended(ServerPlayer player) {
        return ENDED.getOrDefault(player.getUUID(), 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void ticksFiveAndSixAreFreeAndSevenHurts(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        helper.runAfterDelay(
                SPAWN_PROTECTION,
                () -> {
                    helper.assertTrue(hurt(player), "Not hurt before the roll");
                    try (CombatTrace trace = new CombatTrace(128)) {
                        helper.assertTrue(roll(player, 1), "Roll refused");
                        helper.assertTrue(!hurt(player), "Hurt as the roll began");
                        var start =
                                trace.rows().stream()
                                        .filter(r -> r.id().kind().equals("roll"))
                                        .findFirst()
                                        .orElseThrow();
                        var span = (Observation.Protection) start.detail();
                        helper.assertTrue(
                                span.protectedUntil() - span.start() == 6, "Wrong protected span");
                        helper.assertTrue(
                                trace.rows().stream()
                                        .anyMatch(r ->
                                                r.id().kind().equals("defense")
                                                        && r.detail().equals(span)),
                                "Missed roll interception");
                    }
                });
        for (int tick = 1; tick <= 8; tick++) {
            int elapsed = tick;
            helper.runAfterDelay(
                    SPAWN_PROTECTION + elapsed,
                    () ->
                            helper.assertTrue(
                                    hurt(player) == elapsed > 6, "Wrong at tick " + elapsed));
        }
        helper.runAfterDelay(SPAWN_PROTECTION + 9, () -> end(helper, player));
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void onlyTheVoidAndKillGetThrough(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        helper.runAfterDelay(
                SPAWN_PROTECTION,
                () -> {
                    roll(player, 1);
                    var sources = player.damageSources();
                    for (DamageSource source :
                            List.of(
                                    sources.fall(),
                                    sources.lava(),
                                    sources.magic(),
                                    sources.starve())) {
                        helper.assertTrue(!hurt(player, source), "Hurt by " + source.getMsgId());
                    }
                    helper.assertTrue(
                            hurt(player, sources.fellOutOfWorld()), "The void was kept off");
                    helper.assertTrue(hurt(player, sources.genericKill()), "/kill was kept off");
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void nothingThatComesWithAHitArrives(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ItemStack chestplate = new ItemStack(Items.IRON_CHESTPLATE);
        player.setItemSlot(EquipmentSlot.CHEST, chestplate);
        Mob zombie = helper.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 3.5));
        zombie.setNoAi(true);
        Arrow arrow = new Arrow(EntityType.ARROW, helper.getLevel());
        helper.runAfterDelay(
                SPAWN_PROTECTION,
                () -> {
                    roll(player, 1);
                    zombie.doHurtTarget(player);
                    player.knockback(1, 0, 1);
                    player.push(1, 0.5, 1);
                    player.igniteForSeconds(5);
                    player.setTicksFrozen(100);
                    player.addEffect(new MobEffectInstance(MobEffects.POISON, 100));
                    player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100));
                    helper.getLevel()
                            .explode(
                                    null,
                                    player.getX() + 1,
                                    player.getY(),
                                    player.getZ(),
                                    2,
                                    Level.ExplosionInteraction.NONE);
                    arrow.moveTo(player.getX(), player.getY() + 1, player.getZ() - 1);
                    arrow.setDeltaMovement(0, 0, 1);
                    helper.getLevel().addFreshEntity(arrow);
                    helper.assertTrue(player.getHealth() == player.getMaxHealth(), "Hurt");
                    helper.assertTrue(chestplate.getDamageValue() == 0, "The armor wore");
                    helper.assertTrue(
                            player.getDeltaMovement().equals(Vec3.ZERO),
                            "Pushed: " + player.getDeltaMovement());
                    helper.assertTrue(player.getRemainingFireTicks() <= 0, "Set alight");
                    helper.assertTrue(player.getTicksFrozen() == 0, "Frozen");
                    helper.assertTrue(!player.hasEffect(MobEffects.POISON), "Poisoned");
                    helper.assertTrue(
                            player.hasEffect(MobEffects.REGENERATION), "Lost a good effect");
                    // A pull that only sets the speed.
                    player.setDeltaMovement(1, 0, 0);
                    player.hurtMarked = true;
                });
        helper.runAfterDelay(
                SPAWN_PROTECTION + 1,
                () -> {
                    helper.assertTrue(
                            player.getDeltaMovement().x == 0,
                            "Pulled: " + player.getDeltaMovement());
                });
        helper.runAfterDelay(
                SPAWN_PROTECTION + 3,
                () -> {
                    helper.assertTrue(player.getHealth() == player.getMaxHealth(), "The arrow hit");
                    helper.assertTrue(
                            arrow.isAlive() && arrow.getZ() > player.getZ(), "It didn't fly past");
                    arrow.discard();
                });
        helper.runAfterDelay(
                SPAWN_PROTECTION + 8,
                () -> {
                    player.push(1, 0, 0);
                    player.igniteForSeconds(5);
                    player.addEffect(new MobEffectInstance(MobEffects.POISON, 100));
                    helper.assertTrue(player.getDeltaMovement().x > 0, "Not pushed afterwards");
                    helper.assertTrue(player.getRemainingFireTicks() > 0, "Not alight afterwards");
                    helper.assertTrue(
                            player.hasEffect(MobEffects.POISON), "Not poisoned afterwards");
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aRollCostsStaminaAndNeedsARest(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        helper.runAfterDelay(
                2,
                () -> {
                    helper.assertTrue(roll(player, 1), "Roll refused");
                    helper.assertTrue(Stamina.get(player) == 75, "Stamina: " + Stamina.get(player));
                    helper.assertTrue(Rolls.isRolling(player), "Not rolling");
                    helper.assertTrue(!Swings.attack(player, 1, 0), "Attacked while rolling");
                    List<Vec3> rolled = ROLLED.get(player.getUUID());
                    helper.assertTrue(
                            rolled != null && rolled.equals(List.of(new Vec3(0, 0, 1))),
                            "Signal: " + rolled);
                });
        helper.runAfterDelay(
                2 + 12,
                () -> {
                    helper.assertTrue(!Rolls.isRolling(player), "Still rolling");
                    helper.assertTrue(!roll(player, 2), "No rest");
                });
        helper.runAfterDelay(2 + 15, () -> helper.assertTrue(!roll(player, 3), "Short rest"));
        helper.runAfterDelay(
                2 + 16,
                () -> {
                    helper.assertTrue(!roll(player, 1), "An old number was taken");
                    helper.assertTrue(roll(player, 4), "Refused after the rest");
                    helper.assertTrue(ROLLED.get(player.getUUID()).size() == 2, "Signals");
                });
        helper.runAfterDelay(
                2 + 32,
                () -> {
                    helper.assertTrue(Stamina.spend(player, Stamina.get(player) - 20), "Spend");
                    helper.assertTrue(!roll(player, 5), "Rolled without the stamina");
                    helper.assertTrue(!Rolls.isRolling(player), "Rolling all the same");
                    helper.assertTrue(Stamina.get(player) == 20, "Charged for a refused roll");
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void noRollFromTheAirAMountOrWhileUsingAnItem(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        helper.runAfterDelay(
                2,
                () -> {
                    player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.APPLE));
                    player.getFoodData().setFoodLevel(10);
                    player.startUsingItem(InteractionHand.MAIN_HAND);
                    helper.assertTrue(!roll(player, 1), "Rolled while eating");
                    player.stopUsingItem();
                    player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.SHIELD));
                    player.startUsingItem(InteractionHand.MAIN_HAND);
                    helper.assertTrue(roll(player, 2), "A raised shield stopped the roll");
                    helper.assertTrue(!player.isUsingItem(), "The shield stayed up");
                });
        helper.runAfterDelay(
                30,
                () -> {
                    Mob pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(3, 2, 2));
                    player.startRiding(pig, true);
                    helper.assertTrue(!roll(player, 3), "Rolled while riding");
                    player.stopRiding();
                    Vec3 high = helper.absoluteVec(new Vec3(3.5, 6, 3.5));
                    player.teleportTo(high.x, high.y, high.z);
                    player.setOnGround(false);
                });
        helper.runAfterDelay(
                40,
                () -> {
                    helper.assertTrue(!roll(player, 4), "Rolled in the air");
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void anEarlyRollCallsTheSwingOffAndALateOneDoesNot(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        player.setItemSlot(EquipmentSlot.MAINHAND, SwingingSword.stack());
        Mob husk = helper.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 3.5));
        husk.setNoAi(true);
        // A sword's first attack hits in the second tick of its swing: only a roll in the tick it
        // starts calls it off.
        helper.runAfterDelay(
                2,
                () -> {
                    Swings.attack(player, 1, 0);
                    helper.assertTrue(roll(player, 1), "Early roll refused");
                });
        helper.runAfterDelay(
                9,
                () -> {
                    helper.assertTrue(!Swings.hits(player, 1, List.of(husk.getId())), "Hits taken");
                    helper.assertTrue(
                            husk.getHealth() == husk.getMaxHealth(), "The swing still hit");
                });
        // A tick later it is too late: refused until the hit is in.
        helper.runAfterDelay(30, () -> Swings.attack(player, 2, 0));
        helper.runAfterDelay(31, () -> helper.assertTrue(!roll(player, 2), "Late roll taken"));
        helper.runAfterDelay(
                32,
                () -> {
                    helper.assertTrue(
                            Swings.hits(player, 2, List.of(husk.getId())), "Hits refused");
                    helper.assertTrue(roll(player, 3), "Refused with the hit already sent");
                });
        helper.runAfterDelay(
                39,
                () -> {
                    helper.assertTrue(husk.getHealth() < husk.getMaxHealth(), "The hit was lost");
                    end(helper, player);
                });
    }
}
