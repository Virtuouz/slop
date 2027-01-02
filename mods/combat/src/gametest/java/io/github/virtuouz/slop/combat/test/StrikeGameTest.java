package io.github.virtuouz.slop.combat.test;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.combat.api.DualWielding;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.Blocks;
import io.github.virtuouz.slop.combat.impl.CombatConfig;
import io.github.virtuouz.slop.combat.impl.Knockdown;
import io.github.virtuouz.slop.combat.impl.Rolls;
import io.github.virtuouz.slop.combat.impl.StaggerBars;
import io.github.virtuouz.slop.combat.impl.Staminas;
import io.github.virtuouz.slop.combat.impl.Targets;
import io.github.virtuouz.slop.combat.impl.TestCombatConfig;
import io.github.virtuouz.slop.combat.impl.dual.Overrides;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.BladePath;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.Fighter;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Profile;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Track;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.engine.PlayerMoves;
import io.github.virtuouz.slop.combat.impl.move.hit.PlayerStrikes;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.combat.mixin.StunnedGoalsAccessor;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.EnemyHitboxes;
import io.github.virtuouz.slop.core.api.combat.HitPauses;
import io.github.virtuouz.slop.core.api.combat.HitShare;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundMoveEntityPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** What a player's blows do to whom they meet. Players stand at z 1.5 and look south. */
public final class StrikeGameTest implements FabricGameTest {
    private static final Vec3 PLAYER = new Vec3(3.5, 2, 1.5);
    private static final Vec3 NEAR = new Vec3(3.5, 2, 3.5);
    private static final ResourceLocation ID = ResourceLocation.parse("slop_combat_test:made_up");
    private static final int JOINED = 62;
    private static final double THIRD = 1.0 / 3;
    private static final String PART = "slop_combat_strike_part";

    // Teams know players by name.
    private static int names;

    private static final Map<Entity, Runnable> NESTED = new HashMap<>();
    private static final Map<Entity, Entity> PARTS = new HashMap<>();
    private static final Map<Entity, List<Float>> HITS = new HashMap<>();
    private static final Map<Entity, List<String>> CLICKS = new HashMap<>();
    private static final Map<Entity, List<Double>> SHARES = new HashMap<>();
    private static final Map<Entity, List<Double>> STAGGERED = new HashMap<>();
    private static final List<Entity> INTERRUPTED = new ArrayList<>();

    private static final Map<Entity, List<Double>> RESOURCES = new HashMap<>();

    static {
        EnemyHitboxes.registerOwner(PARTS::get);
        // As a mod does that gives a mob several hitboxes: the attack goes on to the mob.
        AttackEntityCallback.EVENT.register((player, level, hand, target, result) -> {
            if (!target.getTags().contains(PART)) {
                return InteractionResult.PASS;
            }
            player.attack(PARTS.get(target));
            return InteractionResult.SUCCESS;
        });
        CombatSignals.HIT.register((attacker, target, damage, heavy, swing) -> {
            Runnable nested = NESTED.remove(target);
            if (nested != null) nested.run();
            HITS.computeIfAbsent(target, key -> new ArrayList<>()).add(damage);
            CLICKS.computeIfAbsent(target, key -> new ArrayList<>())
                    .add((heavy ? "heavy " : "light ") + swing);
            RESOURCES
                    .computeIfAbsent(target, key -> new ArrayList<>())
                    .add(HitShare.resourceOf(attacker));
            SHARES.computeIfAbsent(target, key -> new ArrayList<>()).add(HitShare.of(attacker));
        });
        Stagger.ADDED.register((mob, player, points) ->
                STAGGERED.computeIfAbsent(mob, key -> new ArrayList<>()).add(points));
        CombatSignals.INTERRUPTED.register((mob, by) -> INTERRUPTED.add(mob));
    }

    /** One with the weapon of a phrase. Strikes as the engine will let it. */
    private record Striker(ServerPlayer body) implements Fighter {
        @Override
        public boolean able(Run run) {
            return true;
        }

        @Override
        public boolean aims(Entity target) {
            return PlayerStrikes.aims(body, target);
        }

        @Override
        public boolean strike(Run run, Graph.Blow blow, Contact contact, Entity victim) {
            return PlayerStrikes.strike(body, run, blow, contact, victim);
        }
    }

    static ServerPlayer player(GameTestHelper helper, Vec3 at, ItemStack main, ItemStack off) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(UUID.randomUUID(), "strike" + ++names), false);
        ServerPlayer player =
                new ServerPlayer(
                        level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 spot = helper.absoluteVec(at);
        player.teleportTo(level, spot.x, spot.y, spot.z, 0, 0);
        player.setItemSlot(EquipmentSlot.MAINHAND, main);
        player.setItemSlot(EquipmentSlot.OFFHAND, off);
        player.setOnGround(true);
        return player;
    }

    static int hits(Entity target) {
        return HITS.getOrDefault(target, List.of()).size();
    }

    static void forget(Entity target) {
        HITS.remove(target);
    }

    private static ServerPlayer player(GameTestHelper helper) {
        return player(helper, PLAYER, sword(), ItemStack.EMPTY);
    }

    private static ItemStack sword() {
        return new ItemStack(Items.DIAMOND_SWORD);
    }

    private static <T extends Mob> T mob(GameTestHelper helper, EntityType<T> type, Vec3 at) {
        T mob = helper.spawnWithNoFreeWill(type, at);
        tough(mob);
        return mob;
    }

    private static void tough(Mob mob) {
        mob.setNoAi(true);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        mob.getAttribute(Attributes.ARMOR).setBaseValue(0);
        mob.setHealth(1000);
    }

    private static float lost(Mob mob) {
        return mob.getMaxHealth() - mob.getHealth();
    }

    private static void near(GameTestHelper helper, double want, double got, String what) {
        helper.assertTrue(
                Math.abs(want - got) < 0.01, what + ": expected " + want + ", got " + got);
    }

    private static void end(GameTestHelper helper, ServerPlayer... players) {
        for (ServerPlayer player : players) {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    /** Tests' servers forbid it. Only for what happens at once, or other tests would see it. */
    private static void withPvp(GameTestHelper helper, Runnable then) {
        var server = helper.getLevel().getServer();
        boolean allowed = server.isPvpAllowed();
        server.setPvpAllowed(true);
        try {
            then.run();
        } finally {
            server.setPvpAllowed(allowed);
        }
    }

    private static Graph.Blow blow(String id, String track, double from, double damage) {
        return blow(id, track, from, damage, 0, false);
    }

    private static Graph.Blow blow(
            String id,
            String track,
            double from,
            double damage,
            double stagger,
            boolean interrupts) {
        return new Graph.Blow(
                id,
                new Graph.Span(from, from + 1),
                track,
                "edge",
                0.05,
                damage,
                stagger,
                interrupts,
                Optional.empty());
    }

    /** One node of 20 ticks, in which both blades point ahead and never move. */
    private static Run run(ServerPlayer player, int action, Graph.Blow... blows) {
        return run(player, action, List.of(), blows);
    }

    private static Run run(
            ServerPlayer player, int action, List<Graph.Place> step, Graph.Blow... blows) {
        Graph.Node node =
                new Graph.Node(
                        20,
                        ID,
                        0,
                        Optional.empty(),
                        List.of(),
                        45,
                        Optional.empty(),
                        step,
                        Map.of(),
                        List.of(),
                        Optional.empty(),
                        Optional.empty(),
                        List.of(blows),
                        Optional.empty());
        Graph graph =
                new Graph(
                        Optional.empty(),
                        List.of(new Graph.WayIn(Optional.empty(), "n", List.of())),
                        Map.of("edge", List.of(new Vec3(0, 0, 0.1), new Vec3(0, 0, 2.5))),
                        Map.of("n", node),
                        Graph.SHOULDERS,
                        10);
        Track ahead =
                new Track(
                        List.of(
                                new Track.Key(0, 0, 1.1F, 0.3F, 0, 0, 0, 1),
                                new Track.Key(20, 0, 1.1F, 0.3F, 0, 0, 0, 1)));
        BladePath path = new BladePath(Map.of("main", ahead, "off", ahead));
        Plan plan = Plan.of(ID, graph, name -> path).getOrThrow();
        Ask ask = new Ask(ID, 1, 1, 1, false, EnumSet.noneOf(Graph.From.class), Steering.NONE);
        return Run.begin(action, plan, ask, player.server.getTickCount(), leap -> true)
                .orElseThrow();
    }

    /** As the engine does once the sweep has met somebody. */
    private static boolean strike(ServerPlayer player, Run run, int blow, Entity victim) {
        Graph.Blow of = run.part().blows().get(blow);
        Contact contact =
                new Contact(
                        player.getId(),
                        run.action(),
                        of.id(),
                        run.plan().side(run.part(), of),
                        run.time(of.at().first()),
                        victim.getId(),
                        victim.position());
        return PlayerStrikes.strike(player, run, of, contact, victim);
    }

    private static Graph.Blow[] thirds() {
        return new Graph.Blow[] {
            blow("a", "main", 1, THIRD), blow("b", "main", 3, THIRD), blow("c", "main", 5, THIRD)
        };
    }

    // ---- From the keys

    private static void press(ServerPlayer player, int number, InputMessage.Kind kind) {
        PlayerMoves.input(player, new InputMessage(number, kind, Steering.NONE.code()));
    }

    private static void tap(ServerPlayer player, int number) {
        press(player, 2 * number, InputMessage.Kind.PRESS);
        press(player, 2 * number + 1, InputMessage.Kind.RELEASE);
    }

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(
                        new BlockPos(x, 1, z), net.minecraft.world.level.block.Blocks.STONE);
            }
        }
    }

    /** With a weapon that has moves, at two swings a second. */
    private static ServerPlayer mover(GameTestHelper helper, ItemStack off) {
        floor(helper);
        ServerPlayer player = player(helper, PLAYER, new ItemStack(Items.GOLDEN_HOE), off);
        // The hoe takes three from it.
        player.getAttribute(Attributes.ATTACK_SPEED).setBaseValue(5);
        return player;
    }

    private static Mob before(GameTestHelper helper) {
        Mob husk = mob(helper, EntityType.HUSK, PLAYER.add(0, 0, 1.4));
        husk.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        return husk;
    }

    /** Clicking all the time. The move's other blow is for an off hand, which holds nothing. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aComboFromTheKeysHurtsAndAFullOneEarnsMore(GameTestHelper helper) {
        ServerPlayer player = mover(helper, ItemStack.EMPTY);
        Mob husk = before(helper);
        clickOn(player, helper);
        helper.runAfterDelay(
                76,
                () -> {
                    List<String> clicks = CLICKS.getOrDefault(husk, List.of());
                    helper.assertTrue(
                            clicks.equals(List.of("light 1", "light 2", "light 3", "light 1")),
                            "Clicks " + clicks);
                    near(helper, 0.95 * (3 + 1.1), lost(husk), "Three clicks and a better one");
                    helper.assertTrue(
                            SHARES.get(husk).equals(List.of(0.95, 0.95, 0.95, 0.95)),
                            "Shares " + SHARES.get(husk));
                    end(helper, player);
                });
    }

    /** Four clicks, of which the fourth is better if the three before were a full combo. */
    private static void clickOn(ServerPlayer player, GameTestHelper helper) {
        for (int tick = 1; tick < 75; tick++) {
            int number = tick;
            helper.runAfterDelay(tick, () -> tap(player, number));
        }
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aComboOnACowEarnsNothing(GameTestHelper helper) {
        ServerPlayer player = mover(helper, ItemStack.EMPTY);
        Mob cow = mob(helper, EntityType.COW, PLAYER.add(0, 0, 1.4));
        cow.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        clickOn(player, helper);
        helper.runAfterDelay(
                76,
                () -> {
                    helper.assertTrue(hits(cow) == 4, "Hits " + hits(cow));
                    near(helper, 0.95 * 4, lost(cow), "Four plain clicks");
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aFullComboMayEndWithAKill(GameTestHelper helper) {
        ServerPlayer player = mover(helper, ItemStack.EMPTY);
        Mob zombie = mob(helper, EntityType.HUSK, PLAYER.add(0, 0, 1.4));
        zombie.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        // Two clicks do 1.9, the third kills.
        zombie.setHealth(2.5F);
        clickOn(player, helper);
        Mob[] next = new Mob[1];
        helper.runAfterDelay(
                52,
                () -> {
                    helper.assertTrue(hits(zombie) == 3, "Hits " + hits(zombie));
                    helper.assertTrue(zombie.isDeadOrDying(), "It should be dead");
                    next[0] = before(helper);
                });
        helper.runAfterDelay(
                76,
                () -> {
                    near(helper, 0.95 * 1.1, lost(next[0]), "The better click");
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void oneClickOfAPairStrikesWithBothHands(GameTestHelper helper) {
        ItemStack off = new ItemStack(Items.GOLDEN_HOE);
        ServerPlayer player = mover(helper, off);
        off.enchant(enchantment(helper, Enchantments.SHARPNESS), 1);
        Mob husk = before(helper);
        helper.runAfterDelay(1, () -> tap(player, 1));
        helper.runAfterDelay(
                20,
                () -> {
                    double bonus = Overrides.settings().damageBonus();
                    helper.assertTrue(
                            CLICKS.getOrDefault(husk, List.of())
                                    .equals(List.of("light 1", "light 1")),
                            "Clicks " + CLICKS.get(husk));
                    // Sharpness I does one more, in the hand that has it.
                    near(helper, bonus * (0.95 + 1.05 * 2), lost(husk), "Both hands");
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void holdingTheKeyIsAHeavyBlow(GameTestHelper helper) {
        ServerPlayer player = mover(helper, new ItemStack(Items.GOLDEN_HOE));
        Mob husk = before(helper);
        helper.runAfterDelay(1, () -> press(player, 1, InputMessage.Kind.PRESS));
        helper.runAfterDelay(
                1 + CombatConfig.get().holdTicks(), () -> press(player, 2, InputMessage.Kind.HOLD));
        helper.runAfterDelay(
                60,
                () -> {
                    List<String> clicks = CLICKS.getOrDefault(husk, List.of());
                    helper.assertTrue(clicks.equals(List.of("heavy 1")), "Clicks " + clicks);
                    near(helper, 1.7 * Overrides.settings().damageBonus(), lost(husk), "Lost");
                    end(helper, player);
                });
    }

    // ---- Through the whole engine

    /** All within the half second in which vanilla ignores a second hit. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void everyBlowOfANodeHurtsAndTheRestStaysProtected(GameTestHelper helper) {
        ServerPlayer player = player(helper, PLAYER, sword(), sword());
        Mob husk = mob(helper, EntityType.HUSK, NEAR);
        husk.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        Mob other = mob(helper, EntityType.HUSK, new Vec3(6.5, 2, 3.5));
        helper.runAfterDelay(
                1,
                () ->
                        helper.assertTrue(
                                Engine.start(
                                        new Striker(player),
                                        run(
                                                player,
                                                1,
                                                blow("a", "main", 1, 0.5),
                                                blow("b", "main", 3, 0.25),
                                                blow("c", "off", 3, 0.25))),
                                "The move didn't start"));
        helper.runAfterDelay(
                8,
                () -> {
                    double bonus = Overrides.settings().damageBonus();
                    helper.assertTrue(HITS.get(husk).size() == 3, "Hits " + HITS.get(husk));
                    helper.assertTrue(
                            SHARES.get(husk).equals(List.of(0.5, 0.25, 0.25)),
                            "Shares " + SHARES.get(husk));
                    near(helper, 7 * bonus, lost(husk), "One swing of a pair in three blows");
                    float before = husk.getHealth();
                    // Weaker than the first blow, though stronger than the last.
                    husk.hurt(husk.damageSources().mobAttack(other), 3);
                    near(helper, before, husk.getHealth(), "Another's hit right after");
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void hitboxesOfOneBodyAreStruckOnce(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Mob husk = mob(helper, EntityType.HUSK, new Vec3(3.5, 2, 6.5));
        husk.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        for (double z : new double[] {2.8, 3.6}) {
            Entity part = helper.spawn(EntityType.INTERACTION, new Vec3(3.5, 2.5, z));
            part.addTag(PART);
            PARTS.put(part, husk);
        }
        helper.runAfterDelay(1, () -> Engine.start(new Striker(player), run(player, 1, thirds())));
        helper.runAfterDelay(
                9,
                () -> {
                    helper.assertTrue(
                            HITS.getOrDefault(husk, List.of()).size() == 3,
                            "One for each blow, not " + HITS.get(husk));
                    near(helper, 7, lost(husk), "Lost");
                    end(helper, player);
                });
    }

    private static Run trial(ServerPlayer player, int action) {
        var base =
                run(
                        player,
                        action,
                        blow("a", "main", 1, 2),
                        blow("b", "main", 2, 2),
                        blow("c", "main", 3, 2),
                        blow("d", "main", 4, 2),
                        blow("e", "main", 5, 2),
                        blow("f", "main", 6, 2));
        var strokes = new HashMap<String, Profile.Stroke>();
        for (Graph.Blow blow : base.part().blows()) {
            double n = blow.id().equals("a") ? .5 : .25;
            var share = new Profile.Budget(n, n, 0, n, blow.id().equals("b") ? .5 : 0, n, n);
            strokes.put(
                    blow.id(),
                    new Profile.Stroke(
                            Graph.Side.MAIN,
                            "edge",
                            "edge",
                            (blow.id().equals("e") || blow.id().equals("f"))
                                    ? Optional.of("a")
                                    : Optional.empty(),
                            share));
        }
        var budget = new Profile.Budget(1, 60, 1, .5, 1, 2, 1);
        var node =
                new Profile.Node(
                        new Profile.Motion(ID, 0, 0, 0, 0),
                        List.of(),
                        List.of(),
                        budget,
                        strokes,
                        Optional.empty());
        var binding =
                new Profile.Binding(
                        ID, ID, ID, Optional.empty(), ID, List.of(ID), Map.of(), List.of());
        var profile =
                new Profile(2, Optional.of(new Profile.Companion(binding, Map.of("n", node))));
        var plan = new Plan(ID, base.plan().graph(), base.plan().paths(), profile);
        return Run.begin(action, plan, base.ask(), base.start(), r -> true).orElseThrow();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void nestedHitsDoNotReplaceAbsorptionOrKillCredit(GameTestHelper helper) {
        ServerPlayer attacker = player(helper);
        ServerPlayer other = player(helper);
        Mob shielded = mob(helper, EntityType.HUSK, NEAR);
        Mob weak = mob(helper, EntityType.HUSK, NEAR);
        shielded.getAttribute(Attributes.MAX_ABSORPTION).setBaseValue(10);
        shielded.setAbsorptionAmount(10);
        weak.setHealth(1);
        var run = trial(attacker, 1);
        NESTED.put(shielded, () -> strike(other, trial(other, 1), 0, weak));
        var contact =
                new Contact(
                        attacker.getId(),
                        1,
                        "a",
                        Graph.Side.MAIN,
                        run.time(1),
                        shielded.getId(),
                        shielded.position());
        var result =
                PlayerStrikes.resolve(
                        attacker, run, run.part().blows().getFirst(), contact, shielded);
        helper.assertTrue(
                result != null && result.owner() == shielded && !weak.isAlive(), "nested kill");
        near(helper, 3.5, result.loss(), "absorption only");
        near(helper, 0, lost(shielded), "health intact");
        near(helper, 1, HITS.get(weak).getFirst(), "killing hit");
        helper.assertTrue(strike(attacker, run, 4, shielded), "group named like a blow");
        helper.assertFalse(strike(attacker, run, 5, shielded), "group already paid");
        end(helper, attacker, other);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void trialChannelsAndDeniedParts(GameTestHelper helper) {
        ItemStack blade = sword();
        blade.enchant(enchantment(helper, Enchantments.FIRE_ASPECT), 1);
        ServerPlayer player = player(helper, PLAYER, blade, ItemStack.EMPTY);
        Mob a = mob(helper, EntityType.HUSK, NEAR);
        Mob b = mob(helper, EntityType.HUSK, NEAR);
        // Exercise both the dedicated budget and the ordinary per-blow fallback.
        b.addTag(StaggerGameTest.REGISTERED);
        Entity proxy = helper.spawn(EntityType.INTERACTION, NEAR);
        proxy.addTag(PART);
        PARTS.put(proxy, a);
        var trial = trial(player, 1);
        a.setInvulnerable(true);
        helper.assertFalse(strike(player, trial, 0, proxy), "immune part");
        a.setInvulnerable(false);
        helper.assertFalse(strike(player, trial, 0, a), "no retry through body");
        helper.assertTrue(strike(player, trial, 0, b), "independent body");
        helper.assertFalse(b.isOnFire(), "zero share must not start the enchantment clock");
        near(helper, 0, b.getDeltaMovement().horizontalDistance(), "no push");
        near(helper, 3.5, lost(b), "half damage");
        near(helper, .025, player.getFoodData().getExhaustionLevel(), "quarter exhaustion");
        for (int i = 1; i < 3; i++) {
            helper.assertTrue(strike(player, trial, i, proxy), "forwarded hit");
            helper.assertFalse(strike(player, trial, i, a), "duplicate body");
            helper.assertTrue(strike(player, trial, i, b), "other body");
        }
        helper.assertTrue(b.isOnFire(), "first positive proc");
        helper.assertFalse(strike(player, trial, 3, b), "damage exhausted");
        near(helper, 7, lost(b), "total");
        near(helper, 3.5, lost(a), "only two quarters");
        helper.assertTrue(
                STAGGERED.get(a).equals(List.of(10.0, 10.0)),
                "ordinary points " + STAGGERED.get(a));
        helper.assertTrue(SHARES.get(b).equals(List.of(0.0, .5, 0.0)), "proc " + SHARES.get(b));
        helper.assertTrue(
                RESOURCES.get(b).equals(List.of(1.0, .5, .5)), "resource " + RESOURCES.get(b));
        near(helper, 1, HitShare.resourceOf(player), "restored");
        helper.assertTrue(
                STAGGERED.get(b).equals(List.of(30.0, 15.0, 15.0)), "stagger " + STAGGERED.get(b));
        PARTS.remove(proxy);
        helper.runAfterDelay(
                2,
                () -> {
                    near(helper, 1, blade.getDamageValue(), "one wear across the crowd");
                    end(helper, player);
                });
    }

    // ---- Damage

    @GameTest(template = EMPTY_STRUCTURE)
    public void eachHandStrikesWithItsOwnWeapon(GameTestHelper helper) {
        ItemStack axe = new ItemStack(Items.IRON_AXE);
        axe.enchant(enchantment(helper, Enchantments.SHARPNESS), 5);
        ItemStack blade = sword();
        ServerPlayer player = player(helper, PLAYER, blade, axe);
        Mob husk = mob(helper, EntityType.HUSK, NEAR);
        Run run = run(player, 1, blow("a", "main", 1, 0.5), blow("b", "off", 3, 0.5));
        DualWielding.Pair pair = DualWielding.of(player).orElseThrow();
        double bonus = Overrides.settings().damageBonus();
        helper.assertTrue(strike(player, run, 0, husk), "The main hand");
        double first = lost(husk);
        near(helper, 0.5 * 7 * bonus * pair.mainSpeed() / pair.speed(), first, "Main hand");
        helper.assertTrue(strike(player, run, 1, husk), "The off hand");
        // An iron axe does 9, and Sharpness V 3 more.
        near(
                helper,
                0.5 * 12 * bonus * pair.offSpeed() / pair.speed(),
                lost(husk) - first,
                "Off hand");
        helper.assertTrue(
                player.getMainHandItem() == blade && player.getOffhandItem() == axe, "Hands");
        // Without the other weapon the off hand does nothing, not even with a bare fist.
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        float before = husk.getHealth();
        helper.assertFalse(
                strike(player, run(player, 2, blow("b", "off", 3, 1)), 0, husk), "An empty hand");
        near(helper, before, husk.getHealth(), "An empty hand");
        end(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aDragonIsOneBodyAndItsScalesFavorNoSmallBlows(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        EnderDragon dragon = new EnderDragon(EntityType.ENDER_DRAGON, helper.getLevel());
        dragon.moveTo(helper.absoluteVec(NEAR));
        var parts = dragon.getSubEntities();
        Run whole = run(player, 1, blow("a", "main", 1, 1));
        helper.assertTrue(strike(player, whole, 0, parts[2]), "The first part");
        // Vanilla's rule for everything but the head.
        near(helper, 7 / 4F + 1, lost(dragon), "One blow");
        helper.assertFalse(strike(player, whole, 0, parts[3]), "Another part of it");
        helper.assertFalse(strike(player, whole, 0, dragon.head), "The head, after another part");
        near(helper, 7 / 4F + 1, lost(dragon), "Still one blow");
        dragon.setHealth(dragon.getMaxHealth());
        Run small = run(player, 2, thirds());
        for (int i = 0; i < 3; i++) {
            strike(player, small, i, parts[2]);
        }
        near(helper, 7 / 4F + 1, lost(dragon), "Three blows worth one");
        helper.assertTrue(HITS.get(dragon).size() == 4, "Hits " + HITS.get(dragon));
        end(helper, player);
    }

    /** Bosses keep a pause for each player, and pass every hit through it. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aBossWithAPauseForEachPlayerTakesEveryBlow(GameTestHelper helper) {
        ServerPlayer one = player(helper);
        ServerPlayer two = player(helper, new Vec3(2.5, 2, 1.5), sword(), ItemStack.EMPTY);
        HitPauses pauses = new HitPauses();
        Husk boss =
                new Husk(EntityType.HUSK, helper.getLevel()) {
                    @Override
                    public boolean hurt(DamageSource source, float amount) {
                        return pauses.hurt(this, source, () -> super.hurt(source, amount));
                    }
                };
        boss.moveTo(helper.absoluteVec(NEAR));
        tough(boss);
        helper.getLevel().addFreshEntity(boss);
        Run first = run(one, 1, thirds());
        Run second = run(two, 1, thirds());
        for (int i = 0; i < 3; i++) {
            strike(one, first, i, boss);
            strike(two, second, i, boss);
        }
        near(helper, 14, lost(boss), "Two players, three blows each");
        // The pause of each still stops what else they do, such as a shot.
        boss.hurt(boss.damageSources().playerAttack(one), 1);
        boss.hurt(boss.damageSources().playerAttack(two), 1);
        near(helper, 14, lost(boss), "Weak hits right after");
        end(helper, one, two);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void oneMoveHasOneStaggerBudgetPerBoss(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Mob first = mob(helper, EntityType.WITHER, NEAR);
        Mob second = mob(helper, EntityType.WITHER, NEAR);
        Graph.Blow a = blow("a", "main", 1, THIRD, 25, false);
        Graph.Blow b = blow("b", "main", 3, THIRD, 25, false);
        Graph.Blow c = blow("c", "main", 5, THIRD, 25, false);
        Run move = run(player, 1, a, b, c);
        for (int i = 0; i < 3; i++) {
            helper.assertTrue(strike(player, move, i, first), "Missed blow " + i);
        }
        helper.assertTrue(strike(player, move, 2, second), "Missed the other boss");
        helper.assertTrue(strike(player, run(player, 2, a), 0, first), "Missed next move");
        helper.assertTrue(
                STAGGERED.get(first).equals(List.of(25.0, 15.0, 25.0)),
                "Stagger " + STAGGERED.get(first));
        helper.assertTrue(STAGGERED.get(second).equals(List.of(25.0)), "Shared budget");
        first.discard();
        second.discard();
        end(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theMovesOwnHopIsNoCriticalHitButAFallIs(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Mob husk = mob(helper, EntityType.HUSK, NEAR);
        player.setOnGround(false);
        List<Graph.Place> hop =
                List.of(
                        new Graph.Place(0, Vec3.ZERO),
                        new Graph.Place(4, new Vec3(0, 1, 0)),
                        new Graph.Place(8, Vec3.ZERO));
        player.fallDistance = 0.5F;
        strike(player, run(player, 1, hop, blow("a", "main", 6, 1)), 0, husk);
        near(helper, 7, lost(husk), "Down from the move's own hop");
        player.fallDistance = 3;
        strike(player, run(player, 2, hop, blow("a", "main", 6, 1)), 0, husk);
        near(helper, 7 + 10.5, lost(husk), "Out of a deeper fall");
        end(helper, player);
    }

    // ---- How it shows

    /** Both hands at once are one impact, and a later blow of the same action is another. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void eachMomentOfABlowShowsOnceOnEachVictim(GameTestHelper helper) {
        ServerPlayer player = player(helper, PLAYER, sword(), sword());
        Mob husk = mob(helper, EntityType.HUSK, NEAR);
        Mob other = mob(helper, EntityType.HUSK, NEAR);
        husk.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        other.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        helper.runAfterDelay(
                1,
                () ->
                        Engine.start(
                                new Striker(player),
                                run(
                                        player,
                                        7,
                                        blow("a", "main", 1, 0.5),
                                        blow("b", "off", 1, 0.25),
                                        blow("c", "main", 5, 0.25, 0, true))));
        helper.runAfterDelay(
                9,
                () -> {
                    double whole = 7 * Overrides.settings().damageBonus();
                    for (Mob mob : List.of(husk, other)) {
                        List<Shown> shown = Shown.of(mob);
                        helper.assertTrue(shown.size() == 2, "Shown " + shown);
                        Shown first = shown.getFirst();
                        Shown last = shown.getLast();
                        near(helper, 0.75 * whole, first.damage(), "Both hands");
                        near(helper, 0.25 * whole, last.damage(), "The last blow");
                        helper.assertTrue(
                                first.number() == 7
                                        && last.number() == 7
                                        && first.blow() == 1
                                        && last.blow() == 2,
                                "Which " + shown);
                        helper.assertTrue(
                                !first.aim().heavy() && last.aim().heavy(), "Hard " + shown);
                    }
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aDirectedBlowTurnsOnlyTheResistedImpulse(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Mob target = mob(helper, EntityType.HUSK, NEAR);
        target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(.5);
        target.setDeltaMovement(0, 0, .2);
        Graph.Blow cross = directed(new Vec3(1, 0, 0), .5);
        strike(player, run(player, 1, cross), 0, target);
        near(helper, .1, target.getDeltaMovement().x, "left at half strength and half resistance");
        near(helper, .1, target.getDeltaMovement().z, "existing motion brakes in place");
        near(helper, 0, target.getDeltaMovement().y, "no hop");

        player.setYRot(90);
        target.setDeltaMovement(Vec3.ZERO);
        strike(player, run(player, 2, cross), 0, target);
        near(helper, .1, target.getDeltaMovement().z, "left after turning");

        target.setDeltaMovement(Vec3.ZERO);
        target.setOnGround(false);
        strike(player, run(player, 3, directed(new Vec3(0, -1, 0), 1)), 0, target);
        near(helper, -.2, target.getDeltaMovement().y, "down");
        near(helper, 0, target.getDeltaMovement().horizontalDistance(), "no horizontal push");
        target.setDeltaMovement(Vec3.ZERO);
        target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        strike(player, run(player, 4, cross), 0, target);
        near(helper, 0, target.getDeltaMovement().length(), "immune");
        near(helper, 28, lost(target), "damage independent of push");
        end(helper, player);
    }

    @BeforeBatch(batch = "early_mob_movement")
    public void earlyMovement(ServerLevel level) {
        TestCombatConfig.enable("early_mob_movement");
    }

    @AfterBatch(batch = "early_mob_movement")
    public void restoreMovement(ServerLevel level) {
        TestCombatConfig.restore();
    }

    @GameTest(batch = "early_mob_movement", template = EMPTY_STRUCTURE)
    public void firstTravelAfterPushAndPull(GameTestHelper helper) {
        floor(helper);
        ServerPlayer player = player(helper);
        // Give each target one real tracker with a recording recipient. Keep it out of the
        // world's entity list so there is no second tracker or AI movement.
        for (int direction : new int[] {1, -1, 0}) {
            Husk target = EntityType.HUSK.create(helper.getLevel());
            tough(target);
            target.setPos(helper.absoluteVec(NEAR));
            target.setOnGround(true);
            if (direction == 0)
                target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            List<ClientboundMoveEntityPacket.Pos> sent = new ArrayList<>();
            var tracker =
                    new ServerEntity(
                            helper.getLevel(),
                            target,
                            3,
                            true,
                            packet -> {
                                if (packet instanceof ClientboundMoveEntityPacket.Pos pos)
                                    sent.add(pos);
                            });
            var way = new Vec3(0, 0, direction < 0 ? -1 : 1);
            helper.assertTrue(
                    strike(player, run(player, 2 + direction, directed(way, 1)), 0, target),
                    "strike missed");
            tracker.sendChanges();
            sent.clear();
            Vec3 at = target.position();
            target.move(MoverType.SELF, target.getDeltaMovement());
            near(helper, direction * .4, target.getZ() - at.z, "first travel");
            helper.runAfterDelay(
                    1,
                    () -> {
                        helper.assertTrue(
                                sent.size() == (direction == 0 ? 0 : 1),
                                "first update for " + direction + ": " + sent);
                        if (direction != 0)
                            near(
                                    helper,
                                    direction * .4,
                                    sent.getFirst().getZa() / 4096.0,
                                    "tracked travel");
                        helper.assertTrue(
                                tracker.getPositionBase().equals(target.trackingPosition()),
                                "stale tracker base");
                    });
        }
        helper.runAfterDelay(2, () -> end(helper, player));
    }

    @GameTest(batch = "early_mob_movement", template = EMPTY_STRUCTURE)
    public void followTravelForAtMostSixTicks(GameTestHelper helper) {
        checkUpdates(helper, TravelCase.CONTINUOUS);
    }

    @GameTest(batch = "early_mob_movement", template = EMPTY_STRUCTURE)
    public void restingEndsEarlyUpdatesEvenIfWalkingResumes(GameTestHelper helper) {
        checkUpdates(helper, TravelCase.REST);
    }

    @GameTest(batch = "early_mob_movement", template = EMPTY_STRUCTURE)
    public void deathEndsEarlyUpdates(GameTestHelper helper) {
        checkUpdates(helper, TravelCase.DEATH);
    }

    @GameTest(batch = "early_mob_movement", template = EMPTY_STRUCTURE)
    public void anotherBlowRestartsOneSixTickWindow(GameTestHelper helper) {
        checkUpdates(helper, TravelCase.REPEAT);
    }

    @BeforeBatch(batch = "normal_mob_movement")
    public void normalMovement(ServerLevel level) {
        TestCombatConfig.set("early_mob_movement", false);
    }

    @AfterBatch(batch = "normal_mob_movement")
    public void restoreNormalMovement(ServerLevel level) {
        TestCombatConfig.restore();
    }

    @GameTest(batch = "normal_mob_movement", template = EMPTY_STRUCTURE)
    public void disabledSendsNoEarlyUpdates(GameTestHelper helper) {
        checkUpdates(helper, TravelCase.DISABLED);
    }

    private enum TravelCase {
        CONTINUOUS,
        REST,
        DEATH,
        REPEAT,
        DISABLED
    }

    private static void checkUpdates(GameTestHelper helper, TravelCase scenario) {
        ServerPlayer player = player(helper);
        Husk target = EntityType.HUSK.create(helper.getLevel());
        tough(target);
        target.setPos(helper.absoluteVec(NEAR));
        List<ClientboundMoveEntityPacket.Pos> sent = new ArrayList<>();
        var tracker =
                new ServerEntity(
                        helper.getLevel(),
                        target,
                        3,
                        true,
                        packet -> {
                            if (packet instanceof ClientboundMoveEntityPacket.Pos pos)
                                sent.add(pos);
                        });
        var blow = directed(new Vec3(0, 0, 1), 1);
        helper.assertTrue(strike(player, run(player, 1, blow), 0, target), "first strike missed");
        tracker.sendChanges();
        sent.clear();
        target.setPos(target.position().add(0, 0, .125));
        for (int i = 1; i <= 9; i++) {
            int tick = i;
            helper.runAfterDelay(
                    i,
                    () -> {
                        boolean expected =
                                switch (scenario) {
                                    case DISABLED -> false;
                                    case REST, DEATH -> tick <= 2;
                                    case CONTINUOUS -> tick <= 6;
                                    case REPEAT -> tick <= 8;
                                };
                        helper.assertTrue(
                                sent.size() == (expected ? 1 : 0),
                                scenario + " updates at tick " + tick + ": " + sent);
                        if (tick == 9) return;
                        if (tick == 2 && scenario == TravelCase.REPEAT)
                            helper.assertTrue(
                                    strike(player, run(player, 2, blow), 0, target),
                                    "second strike missed");
                        tracker.sendChanges();
                        // Exclude vanilla's own updates. Only count what arrives after travel.
                        sent.clear();
                        if (tick == 2 && scenario == TravelCase.DEATH) target.setHealth(0);
                        if (tick == 2 && scenario == TravelCase.REST) return;
                        target.setPos(target.position().add(0, 0, .125));
                    });
        }
        helper.runAfterDelay(10, () -> end(helper, player));
    }

    private static Graph.Blow directed(Vec3 direction, double strength) {
        return new Graph.Blow(
                "hit",
                new Graph.Span(1, 2),
                "main",
                "edge",
                .05,
                1,
                0,
                false,
                Optional.empty(),
                Optional.empty(),
                new Graph.Impact(
                        Optional.empty(), Optional.of(direction), strength, Optional.empty()),
                Optional.empty());
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aLightBlowKeepsFeetOnTheGround(GameTestHelper helper) {
        floor(helper);
        ServerPlayer player = player(helper);
        Mob light = mob(helper, EntityType.HUSK, NEAR);
        Mob hard = mob(helper, EntityType.HUSK, NEAR.add(2, 0, 0));
        for (Mob mob : List.of(light, hard)) {
            mob.setNoAi(false);
        }
        double[] highest = new double[2];
        int[] since = {-1};
        helper.onEachTick(() -> {
            if (since[0] < 0) {
                if (!light.onGround() || !hard.onGround()) {
                    return;
                }
                strike(player, run(player, 1, blow("a", "main", 1, 1)), 0, light);
                // Three swings' worth, and one that interrupts: it throws.
                strike(player, run(player, 2, blow("a", "main", 1, 3, 0, true)), 0, hard);
            }
            highest[0] = Math.max(highest[0], helper.relativeVec(light.position()).y);
            highest[1] = Math.max(highest[1], helper.relativeVec(hard.position()).y);
            if (++since[0] == 20) {
                helper.assertTrue(highest[0] < 2.01, "Lifted to " + highest[0]);
                helper.assertTrue(highest[1] > 2.2, "Not thrown: " + highest[1]);
                helper.assertTrue(
                        helper.relativeVec(light.position()).z > NEAR.z + 0.5, "Not pushed");
                end(helper, player);
            }
        });
    }

    // ---- What a whole swing does once

    @GameTest(template = EMPTY_STRUCTURE)
    public void aWeaponWearsOnceForAWholeSwingAndHitsAllBeforeItBreaks(GameTestHelper helper) {
        ItemStack blade = sword();
        ItemStack last = sword();
        last.setDamageValue(last.getMaxDamage() - 1);
        ServerPlayer player = player(helper, PLAYER, blade, ItemStack.EMPTY);
        ServerPlayer other = player(helper, PLAYER, last, ItemStack.EMPTY);
        Mob a = mob(helper, EntityType.HUSK, NEAR);
        Mob b = mob(helper, EntityType.HUSK, NEAR);
        for (int action = 1; action <= 2; action++) {
            Run run = run(player, action, thirds());
            for (int i = 0; i < 3; i++) {
                strike(player, run, i, a);
                strike(player, run, i, b);
            }
        }
        Run run = run(other, 1, blow("a", "main", 1, 1));
        strike(other, run, 0, a);
        float before = lost(b);
        strike(other, run, 0, b);
        near(helper, 7, lost(b) - before, "The second enemy with a weapon on its last point");
        helper.runAfterDelay(
                2,
                () -> {
                    helper.assertTrue(
                            blade.getDamageValue() == 2, "Worn by " + blade.getDamageValue());
                    helper.assertTrue(other.getMainHandItem().isEmpty(), "It should be broken");
                    end(helper, player, other);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void threeSmallBlowsPushTireAndEnchantAsOneSwing(GameTestHelper helper) {
        ItemStack blade = sword();
        blade.enchant(enchantment(helper, Enchantments.FIRE_ASPECT), 1);
        ServerPlayer player = player(helper, PLAYER, blade, ItemStack.EMPTY);
        Mob whole = mob(helper, EntityType.HUSK, NEAR);
        Mob small = mob(helper, EntityType.HUSK, NEAR);
        strike(player, run(player, 1, blow("a", "main", 1, 1)), 0, whole);
        double far = whole.getDeltaMovement().z;
        float tired = player.getFoodData().getExhaustionLevel();
        helper.assertTrue(far > 0.3 && tired > 0, "Pushed " + far + ", tired " + tired);

        Run run = run(player, 2, thirds());
        List<Boolean> lit = new ArrayList<>();
        double pushed = 0;
        for (int action = 2; action <= 3; action++) {
            for (int i = 0; i < 3; i++) {
                small.setDeltaMovement(Vec3.ZERO);
                small.clearFire();
                strike(player, run, i, small);
                pushed += small.getDeltaMovement().z;
                lit.add(small.isOnFire());
            }
            run = run(player, 3, thirds());
        }
        near(helper, 2 * far, pushed, "Pushed in two swings of three");
        near(helper, 3 * tired, player.getFoodData().getExhaustionLevel(), "Tired");
        helper.assertTrue(
                lit.equals(List.of(true, false, false, true, false, false)), "Lit " + lit);

        // More than a swing still counts as one, as a heavy attack does today.
        Mob heavy = mob(helper, EntityType.HUSK, NEAR);
        strike(player, run(player, 4, blow("a", "main", 1, 2)), 0, heavy);
        near(helper, far, heavy.getDeltaMovement().z, "Pushed by a heavy blow");
        end(helper, player);
    }

    private static Holder<Enchantment> enchantment(
            GameTestHelper helper, ResourceKey<Enchantment> key) {
        return helper.getLevel()
                .registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(key);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 130)
    public void playerBlowsUseTheirOwnPoints(GameTestHelper helper) {
        var by = player(helper);
        var victim = player(helper, NEAR, sword(), ItemStack.EMPTY);
        var guarded = player(helper, NEAR, sword(), ItemStack.EMPTY);
        helper.runAfterDelay(
                JOINED,
                () -> {
                    guarded.setYHeadRot(180);
                    guarded.teleportTo(
                            helper.getLevel(),
                            guarded.getX(),
                            guarded.getY(),
                            guarded.getZ(),
                            180,
                            0);
                    helper.assertTrue(Blocks.raise(guarded, 1), "guard refused");
                });
        helper.runAfterDelay(
                JOINED + 10,
                () ->
                        withPvp(
                                helper,
                                () -> {
                                    var cut = run(by, 1, blow("a", "main", 1, 1, 16, false));
                                    helper.assertTrue(strike(by, cut, 0, victim), "missed player");
                                    helper.assertTrue(
                                            strike(by, cut, 0, guarded), "no chip damage");
                                    near(
                                            helper,
                                            10,
                                            Knockdown.points(victim),
                                            "missing knock_points uses sword default");
                                    near(helper, 0, Knockdown.points(guarded), "guard stagger");
                                    end(helper, by, victim, guarded);
                                }));
    }

    // ---- Guard and roll

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aCaughtReplyCannotStartAnother(GameTestHelper helper) {
        var first = player(helper);
        var second = player(helper, NEAR, sword(), ItemStack.EMPTY);
        helper.runAfterDelay(
                JOINED,
                () -> {
                    first.setYHeadRot(0);
                    second.setYHeadRot(180);
                    helper.assertTrue(Blocks.raise(first, 1), "First guard refused");
                    withPvp(
                            helper,
                            () -> first.hurt(first.damageSources().playerAttack(second), 5));
                    helper.runAfterDelay(
                            1,
                            () -> {
                                helper.assertTrue(Engine.replying(first), "No answer");
                                helper.assertTrue(Blocks.raise(second, 1), "Second guard refused");
                                withPvp(
                                        helper,
                                        () ->
                                                second.hurt(
                                                        second.damageSources().playerAttack(first),
                                                        5));
                                near(helper, 20, second.getHealth(), "Return guard");
                                near(helper, 100, Staminas.get(second), "Return cost");
                            });
                    helper.runAfterDelay(
                            2,
                            () -> {
                                helper.assertTrue(
                                        Engine.of(second).isEmpty() && Blocks.isUp(second),
                                        "Recursive answer");
                                end(helper, first, second);
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void counterPaysOnlyItsOwnDamageAndWear(GameTestHelper helper) {
        var player = player(helper);
        Mob close = mob(helper, EntityType.HUSK, NEAR);
        helper.runAfterDelay(
                JOINED,
                () -> {
                    close.setPos(player.position().add(0, 0, 1.2));
                    player.setYHeadRot(0);
                    helper.assertTrue(Blocks.raise(player, 1), "Guard refused");
                    for (int n = 0; n < 5; n++)
                        player.hurt(player.damageSources().mobAttack(close), 1);
                    helper.runAfterDelay(
                            6,
                            () -> {
                                near(helper, 5.25, lost(close), "Counter damage");
                                helper.assertTrue(
                                        hits(close) == 1
                                                && SHARES.get(close).equals(List.of(0.0))
                                                && RESOURCES.get(close).equals(List.of(0.0)),
                                        "Repeated hits or extra credit");
                                helper.assertTrue(
                                        STAGGERED.get(close).equals(List.of(15.0)),
                                        "Double stagger");
                                near(
                                        helper,
                                        0,
                                        player.getMainHandItem().getDamageValue(),
                                        "Fractional wear");
                                end(helper, player);
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aGuardPaysForEveryBlowByItsShare(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ServerPlayer one = player(helper, NEAR, sword(), ItemStack.EMPTY);
        ServerPlayer three = player(helper, NEAR, sword(), ItemStack.EMPTY);
        ServerPlayer split = player(helper, NEAR, sword(), ItemStack.EMPTY);
        // Somebody who just joined can't be hurt for a while.
        helper.runAfterDelay(
                JOINED,
                () -> {
                    for (ServerPlayer guard : List.of(one, three, split)) {
                        guard.teleportTo(
                                helper.getLevel(),
                                guard.getX(),
                                guard.getY(),
                                guard.getZ(),
                                180,
                                0);
                        guard.setYHeadRot(180);
                        helper.assertTrue(Blocks.raise(guard, 1), "The guard isn't up");
                    }
                });
        int late = (int) Math.ceil(CombatConfig.get().block().perfectSeconds() * 20) + 2 + JOINED;
        helper.runAfterDelay(
                late,
                () -> {
                    double most = Staminas.get(one);
                    withPvp(
                            helper,
                            () -> {
                                strike(player, run(player, 1, blow("a", "main", 1, 1)), 0, one);
                                Run run = run(player, 2, thirds());
                                for (int i = 0; i < 3; i++) {
                                    strike(player, run, i, three);
                                }
                                var trial = trial(player, 3);
                                for (int i = 0; i < 3; i++) strike(player, trial, i, split);
                            });
                    double cost = most - Staminas.get(one);
                    helper.assertTrue(cost > 0, "One swing cost nothing");
                    near(helper, cost, most - Staminas.get(three), "Stamina");
                    near(helper, one.getHealth(), three.getHealth(), "Health");
                    helper.assertTrue(one.getHealth() > 13.5, "The guard did nothing");
                    near(helper, cost, most - Staminas.get(split), "guard independent of proc");
                    end(helper, player, one, three, split);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void whatCannotBeHurtSetsNothingOff(GameTestHelper helper) {
        ItemStack blade = sword();
        ServerPlayer player = player(helper, PLAYER, blade, ItemStack.EMPTY);
        Mob husk = mob(helper, EntityType.HUSK, NEAR);
        husk.setInvulnerable(true);
        husk.invulnerableTime = 15;
        Run run = run(player, 1, blow("a", "main", 1, 1, 10, true));
        helper.assertFalse(strike(player, run, 0, husk), "An invulnerable one");
        helper.assertTrue(husk.invulnerableTime == 15, "Its protection was taken");
        husk.setHealth(0);
        helper.assertFalse(strike(player, run, 0, husk), "A dead one");
        helper.assertTrue(
                !HITS.containsKey(husk)
                        && !STAGGERED.containsKey(husk)
                        && !INTERRUPTED.contains(husk),
                "It set something off");
        helper.runAfterDelay(
                2,
                () -> {
                    helper.assertTrue(blade.getDamageValue() == 0, "It wore the weapon");
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aRollAndAPerfectBlockTakeEveryBlow(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ServerPlayer rolling = player(helper, NEAR, sword(), ItemStack.EMPTY);
        ServerPlayer guard = player(helper, NEAR, sword(), ItemStack.EMPTY);
        guard.teleportTo(helper.getLevel(), guard.getX(), guard.getY(), guard.getZ(), 180, 0);
        guard.setYHeadRot(180);
        helper.runAfterDelay(
                JOINED,
                () -> {
                    helper.assertTrue(Rolls.roll(rolling, 1, 0, 2), "It doesn't roll");
                    helper.assertTrue(Blocks.raise(guard, 1), "The guard isn't up");
                });
        // The first tick of a roll protects nobody yet.
        helper.runAfterDelay(
                JOINED + 3,
                () ->
                        withPvp(
                                helper,
                                () -> {
                                    Run run = run(player, 1, thirds());
                                    for (int i = 0; i < 3; i++) {
                                        helper.assertFalse(strike(player, run, i, rolling), "Roll");
                                        helper.assertFalse(strike(player, run, i, guard), "Block");
                                    }
                                    near(helper, 20, rolling.getHealth(), "Rolling");
                                    near(helper, 20, guard.getHealth(), "Blocking perfectly");
                                    helper.assertFalse(HITS.containsKey(rolling), "A hit");
                                }));
        helper.runAfterDelay(
                JOINED + 60,
                () -> {
                    withPvp(
                            helper,
                            () -> {
                                Run run = run(player, 2, thirds());
                                helper.assertTrue(strike(player, run, 0, rolling), "After it");
                            });
                    end(helper, player, rolling, guard);
                });
    }

    // ---- Whom

    @GameTest(template = EMPTY_STRUCTURE)
    public void friendsPetsAndStandsAreSpared(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        // Beside the aim, where a wide blade passes.
        Vec3 beside = new Vec3(5.2, 2, 3);
        ServerPlayer friend = player(helper, beside, sword(), ItemStack.EMPTY);
        ServerPlayer stranger = player(helper, beside, sword(), ItemStack.EMPTY);
        var scores = helper.getLevel().getScoreboard();
        var team = scores.addPlayerTeam("strike-" + player.getId());
        var pet = mob(helper, EntityType.WOLF, beside);
        pet.setTame(true, false);
        pet.setAggressive(true);
        pet.setOwnerUUID(player.getUUID());
        Entity stand = helper.spawn(EntityType.ARMOR_STAND, beside);
        Mob cow = mob(helper, EntityType.COW, beside);
        Mob husk = mob(helper, EntityType.HUSK, beside);
        withPvp(
                helper,
                () -> {
                    helper.assertTrue(PlayerStrikes.aims(player, husk), "An enemy");
                    helper.assertTrue(PlayerStrikes.aims(player, stranger), "Another player");
                    helper.assertFalse(PlayerStrikes.aims(player, player), "Oneself");
                    helper.assertFalse(PlayerStrikes.aims(player, pet), "One's own pet");
                    helper.assertFalse(PlayerStrikes.aims(player, stand), "An armor stand");
                    helper.assertFalse(PlayerStrikes.aims(player, cow), "A cow beside the aim");
                    Mob ahead = mob(helper, EntityType.COW, NEAR);
                    helper.assertTrue(PlayerStrikes.aims(player, ahead), "A cow that one looks at");
                    husk.setHealth(0);
                    helper.assertFalse(PlayerStrikes.aims(player, husk), "A dead one");

                    scores.addPlayerToTeam(player.getScoreboardName(), team);
                    scores.addPlayerToTeam(friend.getScoreboardName(), team);
                    try {
                        // A blade spares them even where a friend may be hurt on purpose.
                        team.setAllowFriendlyFire(true);
                        helper.assertFalse(Targets.sweptUp(player, friend), "A friend");
                        team.setAllowFriendlyFire(false);
                        helper.assertFalse(PlayerStrikes.aims(player, friend), "A teammate");
                    } finally {
                        scores.removePlayerTeam(team);
                    }
                });
        helper.assertFalse(PlayerStrikes.aims(player, stranger), "Without PvP");
        end(helper, player, friend, stranger);
    }

    // ---- Stagger and interrupting

    private static final class Count extends Goal {
        int ticks;
        int stops;

        @Override
        public boolean canUse() {
            return true;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            ticks++;
        }

        @Override
        public void stop() {
            stops++;
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aHeavyBlowBreaksOffWhatACreatureDoes(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Mob husk = mob(helper, EntityType.HUSK, NEAR);
        husk.setNoAi(false);
        Count goal = new Count();
        ((StunnedGoalsAccessor) husk).slop_combat$goals().addGoal(0, goal);
        Creeper creeper = mob(helper, EntityType.CREEPER, NEAR);
        creeper.setSwellDir(1);
        Mob skeleton = mob(helper, EntityType.SKELETON, NEAR);
        skeleton.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
        skeleton.startUsingItem(InteractionHand.MAIN_HAND);
        int[] before = new int[1];
        helper.runAfterDelay(
                5,
                () -> {
                    helper.assertTrue(goal.ticks > 0, "The goal should run");
                    Run light = run(player, 1, blow("a", "main", 1, 1));
                    strike(player, light, 0, husk);
                    helper.assertFalse(StaggerBars.interrupted(husk), "A light blow");
                    Run heavy = run(player, 2, blow("a", "main", 1, 1, 12.5, true));
                    for (Mob mob : List.of(husk, creeper, skeleton)) {
                        strike(player, heavy, 0, mob);
                        helper.assertTrue(StaggerBars.interrupted(mob), "" + mob);
                        helper.assertTrue(INTERRUPTED.contains(mob), "Not told: " + mob);
                    }
                    helper.assertTrue(goal.stops == 1, "The goal goes on");
                    helper.assertTrue(creeper.getSwellDir() == -1, "It still swells");
                    helper.assertFalse(skeleton.isUsingItem(), "It still draws its bow");
                    helper.assertTrue(
                            STAGGERED.get(husk).equals(List.of(10.0, 10.0)),
                            "Stagger " + STAGGERED.get(husk));
                    before[0] = goal.ticks;
                });
        helper.runAfterDelay(
                13, () -> helper.assertTrue(goal.ticks <= before[0] + 1, "It acts too soon"));
        helper.runAfterDelay(
                20,
                () -> {
                    helper.assertTrue(goal.ticks > before[0] + 1, "It never acts again");
                    helper.assertFalse(StaggerBars.interrupted(husk), "Still held");
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void nothingInterruptsABoss(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Mob wither = mob(helper, EntityType.WITHER, NEAR);
        Run heavy = run(player, 1, blow("a", "main", 1, 1, 10, true));
        helper.assertTrue(strike(player, heavy, 0, wither), "It wasn't hurt");
        helper.assertFalse(StaggerBars.interrupted(wither), "It was interrupted");
        helper.assertTrue(STAGGERED.get(wither).equals(List.of(10.0)), "No stagger");
        wither.discard();
        end(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void stumbleCancelsFuseAndDrawButNeverStopsBoss(GameTestHelper helper) {
        var player = player(helper);
        Creeper creeper = mob(helper, EntityType.CREEPER, NEAR);
        creeper.ignite();
        creeper.setSwellDir(1);
        helper.assertTrue(StaggerBars.stumble(creeper, player, 20), "No stumble");
        helper.assertTrue(!creeper.isIgnited() && creeper.getSwellDir() == -1, "Fuse still live");
        var skeleton = mob(helper, EntityType.SKELETON, NEAR);
        skeleton.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
        skeleton.startUsingItem(InteractionHand.MAIN_HAND);
        helper.assertTrue(skeleton.isUsingItem(), "Bow not drawn");
        skeleton.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(.5);
        StaggerBars.stumble(skeleton, player, 20);
        helper.assertFalse(skeleton.isUsingItem(), "Bow still drawn");
        var boss = mob(helper, EntityType.WITHER, NEAR);
        helper.assertFalse(StaggerBars.stumble(boss, player, 20), "Boss stopped");
        helper.runAfterDelay(
                12,
                () -> {
                    helper.assertFalse(StaggerBars.interrupted(skeleton), "Resistance ignored");
                    helper.assertTrue(StaggerBars.interrupted(creeper), "Released early");
                    end(helper, player);
                });
    }
}
