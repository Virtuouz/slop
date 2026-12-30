package io.github.virtuouz.slop.combat.test;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.combat.api.Stamina;
import io.github.virtuouz.slop.combat.impl.Blocks;
import io.github.virtuouz.slop.combat.impl.EvadeGrant;
import io.github.virtuouz.slop.combat.impl.Rolls;
import io.github.virtuouz.slop.combat.impl.Swings;
import io.github.virtuouz.slop.combat.impl.ability.States;
import io.github.virtuouz.slop.combat.impl.move.CombatTrace;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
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
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.resources.ResourceLocation;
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
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.TrapDoorBlock;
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
        return player(helper, "roll-test");
    }

    private static ServerPlayer player(GameTestHelper helper, String name) {
        return player(helper, name, false);
    }

    private static ServerPlayer player(GameTestHelper helper, String name, boolean acknowledge) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), name), false);
        ServerPlayer player =
                new ServerPlayer(
                        level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        var channel = new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 spot = helper.absoluteVec(PLAYER);
        player.teleportTo(level, spot.x, spot.y, spot.z, 0, 0);
        if (acknowledge) {
            channel.runPendingTasks();
            for (Object message : channel.outboundMessages()) {
                if (message instanceof ClientboundPlayerPositionPacket packet)
                    player.connection.handleAcceptTeleportPacket(
                            new ServerboundAcceptTeleportationPacket(packet.getId()));
            }
        }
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

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
    public void guardKeepsOnlyTheDodgeEarnedBeforeCancellation(GameTestHelper helper) {
        ServerPlayer early = player(helper, "early-hit");
        ServerPlayer late = player(helper, "late-hit");
        Mob husk = helper.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 3.5));
        DamageSource blow = early.damageSources().mobAttack(husk);
        CombatTrace trace = new CombatTrace(16384);
        EvadeGrant earned = new EvadeGrant(1, husk.getId(), 8);
        helper.runAfterDelay(
                SPAWN_PROTECTION,
                () -> {
                    for (ServerPlayer player : List.of(early, late)) {
                        player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
                        player.setOnGround(true);
                        helper.assertTrue(roll(player, 1), "Roll refused");
                    }
                    helper.assertFalse(hurt(early, blow), "Roll missed the hit");
                    helper.assertTrue(earned.equals(Rolls.perfectDodge(early)), "No interception");
                });
        helper.runAfterDelay(
                SPAWN_PROTECTION + 2,
                () -> {
                    for (ServerPlayer player : List.of(early, late)) {
                        helper.assertTrue(Blocks.raise(player, 1), "Guard refused");
                        helper.assertFalse(Rolls.protects(player), "Roll still protecting");
                        helper.assertFalse(
                                Rolls.protection(player).covers(player.server.getTickCount()),
                                "Guard left a protected snapshot");
                        Blocks.lower(player);
                    }
                    helper.assertTrue(
                            earned.equals(Rolls.perfectDodge(early)), "Guard erased dodge");
                    helper.assertTrue(Rolls.perfectDodge(late) == null, "Guard earned a dodge");
                    helper.assertTrue(hurt(late, blow), "Canceled roll intercepted a blow");
                    helper.assertTrue(Rolls.perfectDodge(late) == null, "Late hit earned a dodge");
                });
        helper.runAfterDelay(
                SPAWN_PROTECTION + 8,
                () ->
                        helper.assertTrue(
                                earned.equals(Rolls.perfectDodge(early)), "Dodge expired early"));
        helper.runAfterDelay(
                SPAWN_PROTECTION + 9,
                () -> {
                    helper.assertTrue(
                            Rolls.perfectDodge(early) == null, "Guard extended the dodge");
                });
        helper.runAfterDelay(
                SPAWN_PROTECTION + 10,
                () -> {
                    try (trace) {
                        var rows =
                                trace.rows().stream()
                                        .filter(row -> row.detail() instanceof Observation.Dodge)
                                        .filter(row ->
                                                List.of(early.getUUID(), late.getUUID())
                                                        .contains(row.id().visit().actor().uuid()))
                                        .toList();
                        helper.assertTrue(
                                rows.size() == 2, "Expected one grant and expiry: " + rows);
                        helper.assertTrue(
                                rows.getFirst().id().kind().equals("grant")
                                        && rows.getLast().id().kind().equals("expire")
                                        && rows.stream()
                                                .allMatch(row ->
                                                        row.id()
                                                                        .visit()
                                                                        .actor()
                                                                        .uuid()
                                                                        .equals(early.getUUID())
                                                                && row.detail()
                                                                        .equals(
                                                                                new Observation
                                                                                        .Dodge(
                                                                                        1,
                                                                                        husk
                                                                                                .getId(),
                                                                                        8)))
                                        && rows.getLast().sample().tick()
                                                        - rows.getFirst().sample().tick()
                                                == 9,
                                "Guard changed the recorded dodge: " + rows);
                    }
                    helper.getLevel().getServer().getPlayerList().remove(late);
                    end(helper, early);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150)
    public void oneGrantForThreeBlowsAndNoneForAnEmptyRoll(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Mob first = helper.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 3.5));
        Mob next = helper.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(2.5, 2, 3.5));
        helper.runAfterDelay(
                SPAWN_PROTECTION,
                () -> {
                    helper.assertTrue(roll(player, 1), "Empty roll refused");
                    helper.assertTrue(
                            player.isInvulnerableTo(player.damageSources().mobAttack(first)),
                            "Unprotected");
                    helper.assertTrue(Rolls.perfectDodge(player) == null, "Query earned a dodge");
                });
        helper.runAfterDelay(
                SPAWN_PROTECTION + 7,
                () -> {
                    helper.assertTrue(
                            hurt(player, player.damageSources().mobAttack(first)),
                            "Late blow missed");
                    helper.assertTrue(
                            Rolls.perfectDodge(player) == null, "Late blow earned a dodge");
                });
        helper.runAfterDelay(
                SPAWN_PROTECTION + 25,
                () -> {
                    player.setOnGround(true);
                    helper.assertTrue(roll(player, 2), "Second roll refused");
                    player.invulnerableTime = 0;
                    helper.assertTrue(!first.doHurtTarget(player), "Hurt during roll");
                    EvadeGrant grant = Rolls.perfectDodge(player);
                    helper.assertTrue(
                            new EvadeGrant(2, first.getId(), 8).equals(grant),
                            "Wrong grant " + grant);
                    next.doHurtTarget(player);
                    first.doHurtTarget(player);
                    helper.assertTrue(
                            Rolls.perfectDodge(player) == grant, "Replaced the first grant");
                });
        helper.runAfterDelay(
                SPAWN_PROTECTION + 33,
                () -> helper.assertTrue(Rolls.perfectDodge(player) != null, "Lost before exit"));
        helper.runAfterDelay(
                SPAWN_PROTECTION + 34,
                () -> {
                    helper.assertTrue(Rolls.perfectDodge(player) == null, "Grant outlived exit");
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
    public void onlyTheRollCouldHaveStoppedIt(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Mob husk = helper.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 3.5));
        DamageSource blow = player.damageSources().mobAttack(husk);
        helper.assertTrue(roll(player, 1), "Roll refused");
        hurt(player, blow);
        helper.assertTrue(Rolls.perfectDodge(player) == null, "Spawn protection");
        helper.runAfterDelay(
                SPAWN_PROTECTION,
                () -> {
                    helper.assertTrue(hurt(player, blow), "No initial damage");
                    player.setOnGround(true);
                    helper.assertTrue(roll(player, 2), "Roll refused");
                    player.hurt(blow, 1);
                    helper.assertTrue(Rolls.perfectDodge(player) == null, "Damage cooldown");
                    player.setInvulnerable(true);
                    hurt(player, blow);
                    player.setInvulnerable(false);
                    player.getAbilities().invulnerable = true;
                    hurt(player, blow);
                    player.getAbilities().invulnerable = false;
                    helper.assertTrue(Rolls.perfectDodge(player) == null, "Other immunity");
                    var covered =
                            ResourceLocation.fromNamespaceAndPath("slop_combat_test", "covered");
                    States.give(player, covered, player, null, true);
                    helper.assertTrue(States.untouchable(player), "Missing immunity");
                    hurt(player, blow);
                    States.take(player, covered, player);
                    helper.assertTrue(Rolls.perfectDodge(player) == null, "State immunity");
                    player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 40, 4));
                    hurt(player, blow);
                    player.removeEffect(MobEffects.DAMAGE_RESISTANCE);
                    helper.assertTrue(Rolls.perfectDodge(player) == null, "Full resistance");
                    player.hurt(blow, 0);
                    hurt(player, player.damageSources().lava());
                    hurt(player, player.damageSources().playerAttack(player));
                    hurt(player, player.damageSources().indirectMagic(husk, husk));
                    hurt(player, player.damageSources().mobProjectile(husk, husk));
                    helper.assertTrue(Rolls.perfectDodge(player) == null, "Hazard or own damage");
                });
        helper.runAfterDelay(
                SPAWN_PROTECTION + 6,
                () -> {
                    long now = player.server.getTickCount();
                    var span = Rolls.protection(player);
                    helper.assertTrue(
                            span.start() == now - 6 && span.covers(now) && !span.covers(now + 1),
                            "Wrong server span");
                    helper.assertTrue(!hurt(player, blow), "Last protected tick hurt");
                    helper.assertTrue(
                            Rolls.perfectDodge(player) != null, "Missed last protected tick");
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
    public void anArrowMustActuallyCrossThePlayer(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Mob shooter = helper.spawnWithNoFreeWill(EntityType.SKELETON, new Vec3(3.5, 2, 4.5));
        helper.runAfterDelay(
                SPAWN_PROTECTION,
                () -> {
                    player.setOnGround(true);
                    helper.assertTrue(roll(player, 1), "Roll refused");
                    Arrow arrow = new Arrow(EntityType.ARROW, helper.getLevel());
                    arrow.setOwner(player);
                    arrow.moveTo(player.getX(), player.getY() + 1, player.getZ() - 1);
                    arrow.setDeltaMovement(0, 0, 2);
                    arrow.tick();
                    helper.assertTrue(Rolls.perfectDodge(player) == null, "Own arrow");
                    try (CombatTrace trace = new CombatTrace(128)) {
                        arrow.setOwner(shooter);
                        arrow.moveTo(player.getX() + 1, player.getY() + 1, player.getZ() - 1);
                        arrow.setDeltaMovement(0, 0, 2);
                        arrow.tick();
                        helper.assertTrue(
                                Rolls.perfectDodge(player) == null, "Near miss earned a dodge");
                        helper.assertFalse(
                                trace.rows().stream()
                                        .anyMatch(row -> row.id().kind().equals("defense")),
                                "Recorded a near miss");
                        arrow.moveTo(player.getX(), player.getY() + 1, player.getZ() - 1);
                        arrow.setDeltaMovement(0, 0, 2);
                        arrow.tick();
                        helper.assertTrue(
                                new EvadeGrant(1, shooter.getId(), 8)
                                        .equals(Rolls.perfectDodge(player)),
                                "Arrow passed without credit");
                        helper.assertTrue(
                                !arrow.isRemoved() && arrow.getZ() > player.getZ(),
                                "Arrow stopped");
                        helper.assertTrue(
                                trace.rows().stream()
                                                .filter(row ->
                                                        row.id().kind().equals("defense")
                                                                && row.reason()
                                                                        .equals("projectile"))
                                                .count()
                                        == 1,
                                "Expected one projectile interception");
                    }
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
    public void aBossPartAndOnlyHostilePlayersCount(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ServerPlayer other = player(helper, "other-roll");
        helper.runAfterDelay(
                SPAWN_PROTECTION,
                () -> {
                    player.setOnGround(true);
                    other.setOnGround(true);
                    helper.assertTrue(roll(player, 1) && roll(other, 1), "Roll refused");
                    var server = player.server;
                    boolean pvp = server.isPvpAllowed();
                    var scores = helper.getLevel().getScoreboard();
                    var team = scores.addPlayerTeam("dodge-" + player.getId());
                    DamageSource source = player.damageSources().playerAttack(other);
                    try {
                        server.setPvpAllowed(false);
                        hurt(player, source);
                        helper.assertTrue(Rolls.perfectDodge(player) == null, "PvP off");
                        server.setPvpAllowed(true);
                        scores.addPlayerToTeam(player.getScoreboardName(), team);
                        scores.addPlayerToTeam(other.getScoreboardName(), team);
                        hurt(player, source);
                        helper.assertTrue(Rolls.perfectDodge(player) == null, "Ally");
                        scores.removePlayerFromTeam(other.getScoreboardName(), team);
                        hurt(player, source);
                        helper.assertTrue(Rolls.perfectDodge(player) != null, "Hostile player");
                    } finally {
                        scores.removePlayerTeam(team);
                        server.setPvpAllowed(pvp);
                    }
                    var dragon = new EnderDragon(EntityType.ENDER_DRAGON, helper.getLevel());
                    hurt(
                            other,
                            new DamageSource(
                                    other.damageSources().mobAttack(dragon).typeHolder(),
                                    dragon.head));
                    helper.assertTrue(
                            new EvadeGrant(1, dragon.getId(), 8).equals(Rolls.perfectDodge(other)),
                            "Boss part");
                    server.getPlayerList().remove(other);
                    end(helper, player);
                });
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

    private static void pair(ServerPlayer player) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.RAW_COPPER));
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.RAW_COPPER));
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 110)
    public void rollCutsOnceThenSpendsOnAnotherStroke(GameTestHelper helper) {
        ServerPlayer player = player(helper, "roll-cuts", true);
        pair(player);
        for (int i = 0; i < 7; i++)
            helper.setBlock(3, 1, i, net.minecraft.world.level.block.Blocks.STONE);
        Mob husk = helper.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 3.5));
        float[] health = {husk.getHealth()};
        helper.runAfterDelay(
                SPAWN_PROTECTION,
                () -> {
                    helper.assertTrue(roll(player, 1), "Roll refused");
                    helper.assertTrue(
                            Engine.of(player).orElseThrow().node().equals("tuck"), "No stroke");
                    husk.doHurtTarget(player);
                    husk.doHurtTarget(player);
                    helper.assertTrue(Rolls.perfectDodge(player) != null, "No grant");
                    player.setPos(husk.getX(), husk.getY(), husk.getZ() - .55);
                });
        helper.runAfterDelay(
                SPAWN_PROTECTION + 3,
                () -> {
                    helper.assertTrue(husk.getHealth() < health[0], "Roll missed");
                    health[0] = husk.getHealth();
                    husk.invulnerableTime = 0;
                });
        helper.runAfterDelay(
                SPAWN_PROTECTION + 8,
                () -> {
                    helper.assertTrue(husk.getHealth() == health[0], "Duplicate roll credit");
                    player.setPos(husk.getX(), husk.getY(), husk.getZ() - 1.7);
                });
        helper.runAfterDelay(
                SPAWN_PROTECTION + 9,
                () -> {
                    var dash = Engine.of(player).orElseThrow();
                    helper.assertTrue(
                            dash.node().equals("reversal") && dash.action() == 2,
                            "No fresh action");
                    helper.assertTrue(
                            Rolls.perfectDodge(player) == null && !Rolls.protects(player),
                            "Unspent or protected");
                });
        helper.runAfterDelay(
                SPAWN_PROTECTION + 16,
                () -> {
                    helper.assertTrue(
                            husk.getHealth() < health[0],
                            "Dash missed at " + player.position() + " target " + husk.position());
                    helper.assertTrue(player.getZ() > husk.getZ(), "Did not cross");
                });
        helper.runAfterDelay(
                SPAWN_PROTECTION + 22,
                () -> {
                    helper.assertTrue(Engine.of(player).isEmpty(), "Repeated dash");
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void emptyPairRollHasNoExit(GameTestHelper helper) {
        ServerPlayer player = player(helper, "empty-pair");
        pair(player);
        helper.assertTrue(roll(player, 1) && Engine.of(player).isPresent(), "No roll stroke");
        helper.runAfterDelay(
                10,
                () -> {
                    helper.assertTrue(Engine.of(player).isEmpty(), "Dash without grant");
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 110)
    public void swappingAfterTheGrantCancelsTheExit(GameTestHelper helper) {
        var player = player(helper, "swap-roll");
        pair(player);
        var enemy = helper.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 2.5));
        helper.runAfterDelay(
                SPAWN_PROTECTION,
                () -> {
                    helper.assertTrue(roll(player, 1), "Roll refused");
                    enemy.doHurtTarget(player);
                    helper.assertTrue(Rolls.perfectDodge(player) != null, "No dodge");
                    player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                });
        helper.runAfterDelay(
                SPAWN_PROTECTION + 3,
                () -> {
                    helper.assertTrue(Engine.of(player).isEmpty(), "Kept the stroke");
                    pair(player);
                });
        helper.runAfterDelay(
                SPAWN_PROTECTION + 10,
                () -> {
                    helper.assertTrue(Engine.of(player).isEmpty(), "Rearmed after swap");
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void rollCannotCutThroughAClosedWall(GameTestHelper helper) {
        var player = player(helper, "roll-wall");
        pair(player);
        var enemy = helper.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 2.5));
        float health = enemy.getHealth();
        for (int x = 2; x <= 4; x++)
            for (int y = 2; y <= 3; y++)
                helper.setBlock(
                        x,
                        y,
                        2,
                        net.minecraft.world.level.block.Blocks.IRON_TRAPDOOR
                                .defaultBlockState()
                                .setValue(TrapDoorBlock.OPEN, true)
                                .setValue(TrapDoorBlock.FACING, Direction.SOUTH));
        helper.assertTrue(roll(player, 1) && Engine.of(player).isPresent(), "No stroke");
        helper.runAfterDelay(
                10,
                () -> {
                    helper.assertTrue(enemy.getHealth() == health, "Hit past wall");
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
    public void paidWheelLiftsStopsAndGuards(GameTestHelper test) {
        var body = player(test, "wheel", true);
        Mob attacker = test.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(1.5, 2, 2.5));
        body.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BAMBOO));
        var stone = net.minecraft.world.level.block.Blocks.STONE;
        for (int z = 0; z < 8; z++) test.setBlock(3, 1, z, stone);
        for (int y = 2; y <= 5; y++) test.setBlock(3, y, 3, stone);
        var origin = body.position();
        test.runAfterDelay(
                SPAWN_PROTECTION,
                () -> {
                    test.assertTrue(roll(body, 1), "refused wheel");
                    test.assertTrue(!Rolls.protects(body), "protected before open");
                    var span = Rolls.protection(body);
                    long paid = body.server.getTickCount();
                    test.assertTrue(
                            span.start() == paid + 1 && span.last() == paid + 5,
                            "wrong wheel snapshot " + span);
                    test.assertTrue(
                            Rolls.freeAt(body) == body.server.getTickCount() + 14,
                            "wrong attack recovery");
                    test.assertTrue(Stamina.get(body) == 88, "wrong cost");
                    var run = Engine.of(body).orElseThrow();
                    test.assertTrue(
                            run.node().equals("forward") && run.end() - run.start() == 12,
                            "wrong roll clock");
                });
        test.runAfterDelay(
                SPAWN_PROTECTION + 5,
                () -> {
                    test.assertTrue(Rolls.protects(body), "unprotected");
                    test.assertFalse(
                            hurt(body, body.damageSources().mobAttack(attacker)),
                            "hit through wheel");
                    test.assertTrue(Rolls.perfectDodge(body) != null, "missing dodge");
                    var delta = body.position().subtract(origin);
                    test.assertTrue(
                            delta.y > .25 && delta.z > .6 && delta.z < 1.21, "step " + delta);
                });
        test.runAfterDelay(
                SPAWN_PROTECTION + 7,
                () -> {
                    test.assertFalse(Rolls.protects(body), "late protection");
                    test.assertTrue(Blocks.raise(body, 1), "guard");
                    test.assertFalse(
                            Engine.of(body).isPresent() || Rolls.isRolling(body),
                            "guard left roll");
                    test.assertTrue(
                            Rolls.perfectDodge(body) != null, "guard erased earned wheel dodge");
                    Blocks.lower(body);
                });
        test.runAfterDelay(
                SPAWN_PROTECTION + 13,
                () -> {
                    test.assertTrue(Rolls.perfectDodge(body) == null, "guard extended grant");
                    test.assertFalse(roll(body, 2), "lost recovery");
                });
        test.runAfterDelay(
                SPAWN_PROTECTION + 15,
                () -> test.assertFalse(roll(body, 3), "attack recovery shortened cooldown"));
        test.runAfterDelay(
                SPAWN_PROTECTION + 16,
                () -> {
                    test.assertTrue(roll(body, 4), "roll still cooling down");
                    end(test, body);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aerialWheelSpendsTheAirAction(GameTestHelper test) {
        var body = player(test, "air-wheel", true);
        body.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BAMBOO));
        body.setPos(body.position().add(0, 20, 0));
        body.setOnGround(false);
        double altitude = body.getY();
        test.runAfterDelay(
                3,
                () -> {
                    test.assertTrue(roll(body, 1), "air roll refused");
                    test.assertTrue(
                            Engine.of(body).orElseThrow().node().equals("air"), "wrong air move");
                });
        test.runAfterDelay(
                6,
                () ->
                        test.assertTrue(
                                Math.abs(body.getY() - altitude) < .01, "fell during flight"));
        test.runAfterDelay(
                11,
                () -> test.assertTrue(body.getY() < altitude - .05, "stood on a missing plant"));
        test.runAfterDelay(
                17,
                () -> {
                    test.assertFalse(roll(body, 2), "second aerial action");
                    test.assertTrue(Stamina.get(body) == 88, "charged on refusal");
                    end(test, body);
                });
    }
}
