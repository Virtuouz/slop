package io.github.virtuouz.slop.combat.test;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.combat.api.HitShape;
import io.github.virtuouz.slop.combat.api.Moveset;
import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.api.Stamina;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.Blocks;
import io.github.virtuouz.slop.combat.impl.Rolls;
import io.github.virtuouz.slop.combat.impl.SwingTimer;
import io.github.virtuouz.slop.combat.impl.Swings;
import io.github.virtuouz.slop.combat.impl.Targets;
import io.github.virtuouz.slop.combat.impl.move.CombatTrace;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.engine.PlayerMoves;
import io.github.virtuouz.slop.combat.impl.move.engine.Weapon;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.combat.impl.move.travel.Inbox;
import io.github.virtuouz.slop.combat.impl.net.AttackMessage;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.Downed;
import io.github.virtuouz.slop.core.api.combat.HitShare;
import io.github.virtuouz.slop.core.api.combat.Observation;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The real swords and their combo, from the keys to the damage: three cuts and a thrust. Damage
 * over time is measured against the sword of before, which {@link SwingingSword} still is.
 */
public final class SwordGameTest implements FabricGameTest {
    private static final Logger LOG = LoggerFactory.getLogger("slop_combat_test");
    private static final ResourceLocation LIGHT =
            ResourceLocation.parse("slop_combat:sword_kit/main");
    private static final ResourceLocation HEAVY =
            ResourceLocation.parse("slop_combat:sword_kit/special");
    private static final Vec3 PLAYER = new Vec3(1.5, 2, 1.5);
    private static final Vec3 BEFORE = new Vec3(6.5, 2, 1.5);
    private static final double NEAR = 1.4;

    private static final Map<UUID, List<Float>> HITS = new HashMap<>();
    private static final Map<UUID, List<Double>> SHARES = new HashMap<>();
    private static final Map<UUID, List<Double>> STAGGERED = new HashMap<>();
    private static final Set<UUID> DOWNED = new HashSet<>();

    static {
        CombatSignals.HIT.register((attacker, target, damage, heavy, swing) -> {
            if (HITS.containsKey(attacker.getUUID())) {
                HITS.get(attacker.getUUID()).add(damage);
                SHARES.get(attacker.getUUID()).add(HitShare.of(attacker));
            }
        });
        Stagger.ADDED.register((mob, player, points) -> {
            if (STAGGERED.containsKey(player.getUUID())) {
                STAGGERED.get(player.getUUID()).add(points);
            }
        });
        Downed.when(player -> DOWNED.contains(player.getUUID()));
    }

    /** One player with a weapon, and an enemy of 1000 health in front of them. */
    private static final class Fight {
        final GameTestHelper helper;
        final ServerPlayer player;
        final Mob husk;
        final long begun;
        // Each action once: its node, and how many ticks after the fight began.
        final List<String> nodes = new ArrayList<>();
        int number;
        private int seen;

        Fight(GameTestHelper helper, Vec3 at, ItemStack weapon, double away) {
            this.helper = helper;
            for (int x = 0; x < 8; x++) {
                for (int z = 0; z < 8; z++) {
                    helper.setBlock(
                            new BlockPos(x, 1, z), net.minecraft.world.level.block.Blocks.STONE);
                }
            }
            ServerLevel level = helper.getLevel();
            CommonListenerCookie cookie =
                    CommonListenerCookie.createInitial(
                            new GameProfile(UUID.randomUUID(), "sword-test"), false);
            player =
                    new ServerPlayer(
                            level.getServer(),
                            level,
                            cookie.gameProfile(),
                            cookie.clientInformation()) {
                        @Override
                        public boolean isCreative() {
                            return getTags().contains("creative");
                        }
                    };
            Connection connection = new Connection(PacketFlow.SERVERBOUND);
            EmbeddedChannel channel = new EmbeddedChannel(connection);
            level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
            player.setGameMode(GameType.SURVIVAL);
            Vec3 spot = helper.absoluteVec(at);
            player.teleportTo(level, spot.x, spot.y, spot.z, 0, 0);
            // As their game does. Until then no step moves them.
            channel.runPendingTasks();
            for (Object message : channel.outboundMessages()) {
                if (message instanceof ClientboundPlayerPositionPacket packet) {
                    player.connection.handleAcceptTeleportPacket(
                            new ServerboundAcceptTeleportationPacket(packet.getId()));
                }
            }
            player.setYHeadRot(0);
            player.setOnGround(true);
            player.setItemSlot(EquipmentSlot.MAINHAND, weapon);
            husk = mob(helper, at.add(0, 0, away));
            HITS.put(player.getUUID(), new ArrayList<>());
            SHARES.put(player.getUUID(), new ArrayList<>());
            STAGGERED.put(player.getUUID(), new ArrayList<>());
            begun = now();
            helper.onEachTick(() -> {
                Run run = run();
                if (run != null && run.action() != seen) {
                    seen = run.action();
                    nodes.add(run.node() + " " + Math.round(run.start() - begun));
                }
            });
        }

        Fight(GameTestHelper helper, ItemStack weapon) {
            this(helper, PLAYER, weapon, NEAR);
        }

        long now() {
            return player.server.getTickCount();
        }

        boolean send(InputMessage.Kind kind) {
            return PlayerMoves.input(
                    player, new InputMessage(++number, kind, Steering.NONE.code()));
        }

        /** Down and up again within a tick. Returns whether it counted. */
        boolean tap() {
            return send(InputMessage.Kind.PRESS) && send(InputMessage.Kind.RELEASE);
        }

        /** Holds the key from now on. The heavy cut begins 6 ticks later. */
        void hold() {
            helper.assertTrue(send(InputMessage.Kind.PRESS), "The press was refused");
            after(5, () -> send(InputMessage.Kind.HOLD));
        }

        Run run() {
            return Engine.of(player).orElse(null);
        }

        String node() {
            Run run = run();
            return run == null ? "none" : run.node();
        }

        void expectNode(String node) {
            helper.assertTrue(
                    node().equals(node), "At " + (now() - begun) + ": " + node() + ", not " + node);
        }

        List<Float> hits() {
            return HITS.get(player.getUUID());
        }

        float dealt() {
            float sum = 0;
            for (float hit : hits()) {
                sum += hit;
            }
            return sum;
        }

        void expectHits(String what, double... damage) {
            List<Float> hits = hits();
            boolean same = hits.size() == damage.length;
            for (int i = 0; same && i < damage.length; i++) {
                same = Math.abs(hits.get(i) - damage[i]) < 0.01;
            }
            helper.assertTrue(same, what + ": hits " + hits);
        }

        void after(int ticks, Runnable step) {
            helper.runAfterDelay(ticks, step);
        }

        void leave() {
            if (!player.hasDisconnected()) {
                helper.getLevel().getServer().getPlayerList().remove(player);
            }
            HITS.remove(player.getUUID());
            SHARES.remove(player.getUUID());
            STAGGERED.remove(player.getUUID());
            DOWNED.remove(player.getUUID());
        }

        void end() {
            leave();
            helper.succeed();
        }
    }

    private static Mob mob(GameTestHelper helper, Vec3 at) {
        Mob mob = helper.spawnWithNoFreeWill(EntityType.HUSK, at);
        mob.setNoAi(true);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        // A husk wears a little armor of its own.
        mob.getAttribute(Attributes.ARMOR).setBaseValue(0);
        mob.setHealth(1000);
        return mob;
    }

    private static ItemStack diamond() {
        return new ItemStack(Items.DIAMOND_SWORD);
    }

    /** Taps in every tick, as somebody who hammers the key. */
    private static void taps(Fight fight, int from, int until) {
        for (int tick = from; tick < until; tick++) {
            if (tick == 0) {
                fight.tap();
            } else {
                fight.after(tick, fight::tap);
            }
        }
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void ordinarySwordHasItsOwnPoints(GameTestHelper helper) {
        Fight fight = new Fight(helper, diamond());
        taps(fight, 0, 31);
        fight.after(
                23,
                () ->
                        helper.assertTrue(
                                STAGGERED.get(fight.player.getUUID()).equals(List.of(10.0, 10.0)),
                                "two main hits"));
        fight.after(
                45,
                () -> {
                    helper.assertTrue(
                            STAGGERED
                                    .get(fight.player.getUUID())
                                    .equals(List.of(10.0, 10.0, 10.0, 20.0)),
                            "finisher");
                    fight.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void everySwordHasTheComboAndAPairStillSwings(GameTestHelper helper) {
        Fight fight = new Fight(helper, ItemStack.EMPTY);
        ItemStack club = new ItemStack(Items.STICK);
        club.set(
                DataComponents.ATTRIBUTE_MODIFIERS,
                SwordItem.createAttributes(Tiers.IRON, 3, -2.4F));
        List<ItemStack> swords = new ArrayList<>(List.of(club));
        for (Item item :
                List.of(
                        Items.WOODEN_SWORD,
                        Items.STONE_SWORD,
                        Items.IRON_SWORD,
                        Items.DIAMOND_SWORD,
                        Items.NETHERITE_SWORD)) {
            swords.add(new ItemStack(item));
        }
        for (ItemStack sword : swords) {
            fight.player.setItemSlot(EquipmentSlot.MAINHAND, sword);
            Weapon weapon = Weapon.of(fight.player).orElse(null);
            helper.assertTrue(
                    weapon != null
                            && weapon.moves().light().equals(LIGHT)
                            && weapon.moves().heavy().orElseThrow().equals(HEAVY),
                    sword + " has " + weapon);
        }
        // Two swords weave today's swings together until pairs have moves of their own.
        fight.player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.IRON_SWORD));
        helper.assertTrue(Weapon.of(fight.player).isEmpty(), "A pair has the one sword's moves");
        helper.assertFalse(fight.send(InputMessage.Kind.PRESS), "A pair took a move's press");
        helper.assertTrue(
                Swings.attack(fight.player, 1, AttackMessage.LIGHT), "A pair's swing was refused");
        fight.end();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void hammeringTheKeyPlaysThePhraseInItsRhythm(GameTestHelper helper) {
        Fight fight = new Fight(helper, diamond());
        // Keep the boss budget check and the fourth contact in reach.
        fight.husk.addTag(StaggerGameTest.REGISTERED);
        helper.assertTrue(fight.tap(), "The first press was refused");
        // Repeated downs replace the buffer without speeding up the phrase.
        fight.after(13, () -> helper.assertTrue(fight.tap(), "Lost buffered tap"));
        fight.after(
                3,
                () -> {
                    fight.expectNode("main");
                    helper.assertTrue(
                            fight.player
                                    .getAttribute(Attributes.MOVEMENT_SPEED)
                                    .hasModifier(Swings.SLOW),
                            "Not slowed");
                });
        taps(fight, 14, 53);
        fight.after(
                46,
                () -> {
                    helper.assertTrue(
                            fight.nodes.equals(
                                    List.of("main 0", "rise 14", "level 22", "lunge 30")),
                            "Nodes: " + fight.nodes);
                    // A diamond sword does 7.
                    fight.expectHits("The phrase", 7 * 0.35, 7 * 0.46, 7 * 1.25, 7 * 1.96);
                    List<Double> shares = SHARES.get(fight.player.getUUID());
                    helper.assertTrue(
                            shares.equals(List.of(0.35, 0.46, 1.25, 1.96)), "Shares: " + shares);
                    helper.assertTrue(
                            STAGGERED
                                    .get(fight.player.getUUID())
                                    .equals(List.of(5.0, 5.0, 5.0, 10.0)),
                            "Light stagger " + STAGGERED.get(fight.player.getUUID()));
                    helper.assertTrue(Stamina.get(fight.player) == 100, "A light cut cost");
                });
        // Check wear after the fourth cut ends at 48, before the fifth lands.
        fight.after(
                54,
                () -> {
                    int worn = fight.player.getMainHandItem().getDamageValue();
                    helper.assertTrue(worn == 2, "Worn " + worn + " after four cuts");
                });
        // A whole swing's worth wears by one, and a cut worth more than a swing counts as one:
        // The two opening cuts together stay below one. Each finishing blow counts once.
        fight.after(
                39,
                () -> {
                    int worn = fight.player.getMainHandItem().getDamageValue();
                    helper.assertTrue(worn == 1, "Worn " + worn + " after three cuts");
                });
        fight.after(
                82,
                () -> {
                    fight.expectNode("none");
                    helper.assertFalse(
                            fight.player
                                    .getAttribute(Attributes.MOVEMENT_SPEED)
                                    .hasModifier(Swings.SLOW),
                            "Still slowed");
                    int worn = fight.player.getMainHandItem().getDamageValue();
                    // The last tap queues the next opener.
                    helper.assertTrue(
                            fight.nodes.equals(
                                    List.of(
                                            "main 0",
                                            "rise 14",
                                            "level 22",
                                            "lunge 30",
                                            "main 51")),
                            "Nodes: " + fight.nodes);
                    helper.assertTrue(worn == 3, "Worn " + worn + " after five cuts");
                    fight.end();
                });
    }

    /** Compare two full phrases against nine old swings over 120 ticks at 1.6 swings a second. */
    private static void balance(GameTestHelper helper, Item sword, Tiers tier, double damage) {
        Fight now = new Fight(helper, new ItemStack(sword));
        ItemStack old = SwingingSword.stack();
        old.set(DataComponents.ATTRIBUTE_MODIFIERS, SwordItem.createAttributes(tier, 3, -2.4F));
        Fight before = new Fight(helper, BEFORE, old, 2);
        SwingTimer timer = new SwingTimer();
        int swings = 9;
        // Swings started, the tick of the first and of the pending hit, and when the tenth may.
        long[] state = {0, -1, -1, -1};
        taps(now, 0, 124);
        helper.onEachTick(() -> {
            long tick = before.now();
            if (state[2] == tick) {
                helper.assertTrue(
                        Swings.hits(before.player, (int) state[0], List.of(before.husk.getId())),
                        "Hits refused");
            }
            var weapon = Movesets.of(helper.getLevel().registryAccess(), old).orElseThrow();
            if (state[0] > swings || !timer.free(tick, 0)) {
                return;
            }
            SwingTimer.Swing next =
                    timer.start(tick, 0, weapon.id(), weapon.moveset(), 1.6).orElseThrow();
            state[0]++;
            if (state[1] < 0) {
                state[1] = tick;
            }
            if (state[0] <= swings) {
                helper.assertTrue(
                        Swings.attack(before.player, (int) state[0], AttackMessage.LIGHT),
                        "Swing " + state[0] + " refused");
                state[2] = tick + next.attack().hitTick(next.length());
            } else {
                state[3] = tick;
            }
        });
        now.after(
                126,
                () -> {
                    helper.assertTrue(state[3] >= 0, "The swings aren't over");
                    long oldTicks = state[3] - state[1];
                    helper.assertTrue(
                            now.nodes.size() == 11 && now.nodes.get(8).equals("main 102"),
                            "Nodes: " + now.nodes);
                    long newTicks = Long.parseLong(now.nodes.get(8).substring(5));
                    // Compare two full four-cut phrases against three old phrases.
                    List<Float> hits = now.hits().subList(0, 8);
                    double dealt = hits.stream().mapToDouble(Float::doubleValue).sum();
                    double was = before.dealt();
                    LOG.info(
                            String.format(
                                    Locale.ROOT,
                                    "SWORD-BALANCE %s: before %.2f in %d ticks (%.3f a second),"
                                            + " now %.2f in %d ticks (%.3f a second); hits before"
                                            + " %s, now %s",
                                    sword,
                                    was,
                                    oldTicks,
                                    was / oldTicks * 20,
                                    dealt,
                                    newTicks,
                                    dealt / newTicks * 20,
                                    before.hits().subList(0, 3),
                                    hits.subList(0, 3)));
                    helper.assertTrue(
                            Math.abs(was - 3 * 3.2 * damage) < 0.05, "Before it did " + was);
                    helper.assertTrue(
                            Math.abs(dealt / newTicks / (was / oldTicks) - 1) <= 0.02,
                            "Now "
                                    + dealt
                                    + " in "
                                    + newTicks
                                    + ", before "
                                    + was
                                    + " in "
                                    + oldTicks);
                    before.leave();
                    now.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aWoodenSwordDoesWhatItDidOverTime(GameTestHelper helper) {
        balance(helper, Items.WOODEN_SWORD, Tiers.WOOD, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aStoneSwordDoesWhatItDidOverTime(GameTestHelper helper) {
        balance(helper, Items.STONE_SWORD, Tiers.STONE, 5);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void anIronSwordDoesWhatItDidOverTime(GameTestHelper helper) {
        balance(helper, Items.IRON_SWORD, Tiers.IRON, 6);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aDiamondSwordDoesWhatItDidOverTime(GameTestHelper helper) {
        balance(helper, Items.DIAMOND_SWORD, Tiers.DIAMOND, 7);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aNetheriteSwordDoesWhatItDidOverTime(GameTestHelper helper) {
        balance(helper, Items.NETHERITE_SWORD, Tiers.NETHERITE, 8);
    }

    /** The heavy cut of both: stamina, damage, stagger, and how long it keeps the player. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void theHeavyCutCostsHurtsStaggersAndLastsAsBefore(GameTestHelper helper) {
        Fight now = new Fight(helper, diamond());
        Fight before = new Fight(helper, BEFORE, SwingingSword.stack(), 2);
        now.husk.addTag(StaggerGameTest.REGISTERED);
        before.husk.addTag(StaggerGameTest.REGISTERED);
        double[] ends = new double[2];
        now.hold();
        now.after(4, () -> now.expectNode("none"));
        now.after(
                6,
                () -> {
                    now.expectNode("forward");
                    ends[0] = now.run().end() - now.run().start();
                    helper.assertTrue(
                            Swings.attack(before.player, 1, AttackMessage.HEAVY),
                            "Heavy swing refused");
                    ends[1] = Swings.freeAt(before.player) - before.now();
                    helper.assertTrue(Stamina.get(now.player) == 80, "Now it cost otherwise");
                    helper.assertTrue(Stamina.get(before.player) == 80, "Before it cost otherwise");
                });
        now.after(
                9,
                () ->
                        helper.assertTrue(
                                Swings.hits(before.player, 1, List.of(before.husk.getId())),
                                "Hits refused"));
        now.after(
                20,
                () -> {
                    now.expectHits("Now", 7 * 1.7);
                    before.expectHits("Before", 7 * 1.7);
                    List<Double> staggered = STAGGERED.get(now.player.getUUID());
                    helper.assertTrue(
                            staggered.equals(STAGGERED.get(before.player.getUUID()))
                                    && staggered.equals(List.of(15.0)),
                            "Stagger " + staggered);
                    helper.assertTrue(
                            Math.abs(ends[0] - 21) < 0.001 && Math.abs(ends[1] - 18.75) < 0.001,
                            "It lasts " + ends[0] + ", before " + ends[1]);
                    LOG.info(
                            String.format(
                                    Locale.ROOT,
                                    "SWORD-BALANCE heavy: before %s in %.2f ticks, stagger %s,"
                                            + " stamina left %.0f; now %s in %.2f ticks, stagger"
                                            + " %s, stamina left %.0f",
                                    before.hits(),
                                    ends[1],
                                    STAGGERED.get(before.player.getUUID()),
                                    Stamina.get(before.player),
                                    now.hits(),
                                    ends[0],
                                    staggered,
                                    Stamina.get(now.player)));
                });
        // Free again after 18.75 ticks: a tap begins the phrase in the tick after.
        now.after(6 + 20, () -> helper.assertFalse(now.run() == null, "Over too early"));
        now.after(
                6 + 21,
                () -> {
                    now.expectNode("none");
                    helper.assertTrue(now.tap(), "Not free");
                    now.expectNode("main");
                    before.leave();
                    now.end();
                });
    }

    /**
     * How far away an enemy may stand for the first cut, in blocks between the two middles. The
     * sword of before took along whatever its arc of 3 blocks from the eyes touched, as the
     * player's game works it out. The blade reaches what it passes, after its step.
     */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 700)
    public void theFirstCutReachesAsFarAsTheBladeGoes(GameTestHelper helper) {
        Fight now = new Fight(helper, diamond());
        Fight before = new Fight(helper, BEFORE, SwingingSword.stack(), 2);
        Vec3 nowAt = now.player.position();
        Vec3 beforeAt = before.player.position();
        double[] reach = new double[2];
        Moveset old =
                Movesets.of(helper.getLevel().registryAccess(), before.player.getMainHandItem())
                        .orElseThrow()
                        .moveset();
        int tries = 22;
        for (int i = 0; i < tries; i++) {
            double away = 1.6 + 0.1 * i;
            int at = 1 + i * 30;
            now.after(
                    at,
                    () -> {
                        // Back to where it began. No teleport: nobody would answer it.
                        now.player.setPos(nowAt);
                        now.husk.setPos(nowAt.x, nowAt.y, nowAt.z + away);
                        before.husk.setPos(beforeAt.x, beforeAt.y, beforeAt.z + away);
                        now.hits().clear();
                    });
            now.after(
                    at + 2,
                    () -> {
                        helper.assertTrue(now.tap(), "Tap refused at " + away);
                        now.expectNode("main");
                        HitShape arc = old.light().getFirst().shape();
                        if (Targets.in(before.player, Targets.reaching(before.player, arc))
                                .contains(before.husk)) {
                            reach[1] = away;
                        }
                    });
            now.after(
                    at + 16,
                    () -> {
                        if (!now.hits().isEmpty()) {
                            reach[0] = away;
                        }
                    });
        }
        now.after(
                tries * 30 + 2,
                () -> {
                    LOG.info(
                            String.format(
                                    Locale.ROOT,
                                    "SWORD-BALANCE reach of the first cut, middle to middle:"
                                            + " before %.1f, now %.1f",
                                    reach[1],
                                    reach[0]));
                    helper.assertTrue(
                            Math.abs(reach[1] - 3.3) < 0.11, "Before it reached " + reach[1]);
                    helper.assertTrue(Math.abs(reach[0] - 2.5) < 0.11, "It reaches " + reach[0]);
                    before.leave();
                    now.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aRollCallsTheCutOff(GameTestHelper helper) {
        Fight fight = new Fight(helper, diamond());
        fight.tap();
        fight.after(
                1,
                () -> {
                    helper.assertTrue(Rolls.roll(fight.player, 1, 0, -2), "Roll refused");
                    helper.assertTrue(Rolls.isRolling(fight.player), "It doesn't roll yet");
                });
        fight.after(
                12,
                () -> {
                    fight.expectNode("none");
                    fight.expectHits("Called off");
                    fight.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void outOfASprintTheAirARollAndAPerfectBlockThePhraseBegins(GameTestHelper helper) {
        Fight sprint = new Fight(helper, diamond());
        sprint.player.setSprinting(true);
        helper.assertTrue(sprint.tap(), "Refused in a sprint");
        sprint.expectNode("sprint");

        Fight air = new Fight(helper, BEFORE, diamond(), NEAR);
        Vec3 up = air.player.position().add(0, 1, 0);
        air.player.teleportTo(up.x, up.y, up.z);
        air.player.setOnGround(false);
        // Falling, as after a jump: vanilla's critical hit, as with the sword of before.
        air.player.fallDistance = 0.5F;
        helper.assertTrue(air.tap(), "Refused in the air");
        air.expectNode("jump");

        sprint.after(
                16,
                () -> {
                    sprint.expectHits("Out of a sprint", 7 * 1.65);
                    air.expectHits("Falling", 7 * 1.6 * 1.5);
                    Engine.stop(sprint.player);
                    helper.assertTrue(Rolls.roll(sprint.player, 1, 0, -2), "Roll refused");
                    CombatSignals.PERFECT_BLOCK
                            .invoker()
                            .onBlock(air.player, air.player.damageSources().mobAttack(air.husk), 4);
                    Engine.stop(air.player);
                });
        sprint.after(
                17,
                () -> {
                    helper.assertTrue(air.tap(), "Refused after a perfect block");
                    air.expectNode("jump");
                });
        sprint.after(
                16 + 12,
                () -> {
                    helper.assertTrue(sprint.tap(), "Refused after a roll");
                    sprint.expectNode("forward");
                    air.leave();
                    sprint.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void guardDropsAChargeAndItsLateRelease(GameTestHelper helper) {
        Fight fight = new Fight(helper, diamond());
        helper.assertTrue(fight.send(InputMessage.Kind.PRESS), "press refused");
        helper.assertTrue(Blocks.raise(fight.player, 1), "guard refused");
        Blocks.lower(fight.player);
        fight.after(
                5,
                () -> {
                    helper.assertFalse(fight.send(InputMessage.Kind.HOLD), "old press charged");
                    helper.assertFalse(fight.send(InputMessage.Kind.RELEASE), "old press tapped");
                    fight.expectNode("none");
                    helper.assertTrue(fight.tap(), "fresh tap refused");
                    fight.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void guardWinsEitherOrderAndLocksUntilTheOldDeadline(GameTestHelper helper) {
        Fight fight = new Fight(helper, diamond());
        helper.assertTrue(Blocks.raise(fight.player, 1), "Block refused");
        helper.assertFalse(fight.send(InputMessage.Kind.PRESS), "Cut while blocking");
        Blocks.request(fight.player, 0, false);
        helper.assertTrue(fight.tap(), "Cut refused");
        fight.expectNode("main");
        fight.player.setOnGround(false);
        Vec3 push = new Vec3(0.2, 0.4, -0.3);
        fight.player.setDeltaMovement(push);
        helper.assertTrue(Blocks.raise(fight.player, 2), "Air guard refused");
        helper.assertTrue(fight.player.getDeltaMovement().equals(push), "Lost impulse");
        fight.expectNode("none");
        Blocks.lower(fight.player);
        fight.after(13, () -> helper.assertFalse(fight.tap(), "Short recovery"));
        fight.after(
                14,
                () -> {
                    helper.assertTrue(fight.tap(), "Long recovery");
                    fight.expectNode("main");
                    fight.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void enchantmentsApplyAndNothingSweeps(GameTestHelper helper) {
        ItemStack weapon = diamond();
        var enchantments =
                helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        weapon.enchant(enchantments.getHolderOrThrow(Enchantments.SHARPNESS), 5);
        weapon.enchant(enchantments.getHolderOrThrow(Enchantments.FIRE_ASPECT), 2);
        weapon.enchant(enchantments.getHolderOrThrow(Enchantments.KNOCKBACK), 2);
        weapon.enchant(enchantments.getHolderOrThrow(Enchantments.SWEEPING_EDGE), 3);
        Fight fight = new Fight(helper, weapon);
        fight.husk.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0);
        // Where vanilla's sweep would reach, but no blade.
        Mob behind = mob(helper, PLAYER.add(0, 0, NEAR + 1.1));
        Fight plain = new Fight(helper, BEFORE, diamond(), NEAR);
        plain.husk.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0);
        fight.tap();
        plain.tap();
        fight.after(
                14,
                () -> {
                    // Sharpness V adds 3.
                    fight.expectHits("Sharpness", 10 * 0.35);
                    helper.assertTrue(fight.husk.getRemainingFireTicks() > 0, "Not on fire");
                    helper.assertTrue(
                            behind.getHealth() == behind.getMaxHealth(), "Vanilla's sweep hit");
                    // A mob without a mind doesn't move, but it was pushed.
                    double pushed = fight.husk.getDeltaMovement().z;
                    double usual = plain.husk.getDeltaMovement().z;
                    helper.assertTrue(
                            usual > 0 && pushed > usual * 2,
                            "Knockback pushed " + pushed + ", without it " + usual);
                    plain.leave();
                    fight.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void creativeModePaysNothingAndWhoIsDownedDoesNotCut(GameTestHelper helper) {
        Fight creative = new Fight(helper, diamond());
        creative.player.addTag("creative");
        creative.hold();
        Fight downed = new Fight(helper, BEFORE, diamond(), NEAR);
        DOWNED.add(downed.player.getUUID());
        helper.assertFalse(downed.send(InputMessage.Kind.PRESS), "Cut while downed");
        creative.after(
                20,
                () -> {
                    creative.expectNode("forward");
                    creative.expectHits("Creative", 7 * 1.7);
                    helper.assertTrue(
                            Stamina.get(creative.player) == 100,
                            "Stamina " + Stamina.get(creative.player));
                    downed.expectNode("none");
                    downed.leave();
                    creative.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void anAnimalIsOnlyCutWhenAimedAt(GameTestHelper helper) {
        Fight fight = new Fight(helper, diamond());
        Entity cow = helper.spawnWithNoFreeWill(EntityType.COW, PLAYER.add(0.9, 0, 1.1));
        fight.tap();
        fight.after(
                14,
                () -> {
                    fight.expectHits("Beside an enemy", 7 * 0.35);
                    helper.assertTrue(
                            ((Mob) cow).getHealth() == ((Mob) cow).getMaxHealth(),
                            "The cow was cut");
                    fight.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void traceJoinsDamageAndGuardToTheCut(GameTestHelper helper) {
        Fight fight = new Fight(helper, diamond());
        CombatTrace trace = new CombatTrace(4096);
        Inbox.read(fight.player, new InputMessage(1, InputMessage.Kind.RELEASE, 0));
        Inbox.read(fight.player, new InputMessage(2, InputMessage.Kind.PRESS, 0));
        Inbox.read(fight.player, new InputMessage(3, InputMessage.Kind.RELEASE, 0));
        fight.after(
                13,
                () -> {
                    try (trace) {
                        helper.assertTrue(Blocks.raise(fight.player, 1), "Guard refused");
                        var rows =
                                trace.rows().stream()
                                        .filter(r ->
                                                r.id().visit()
                                                        .actor()
                                                        .uuid()
                                                        .equals(fight.player.getUUID()))
                                        .toList();
                        var kinds = rows.stream().map(r -> r.id().kind()).toList();
                        helper.assertTrue(
                                kinds.containsAll(
                                        List.of(
                                                "receive",
                                                "disposition",
                                                "entry",
                                                "active",
                                                "contact",
                                                "result",
                                                "cue",
                                                "guard",
                                                "cancel",
                                                "end")),
                                kinds.toString());
                        helper.assertTrue(
                                rows.stream()
                                        .anyMatch(r ->
                                                r.reason().equals("no_press")
                                                        && r.detail() instanceof Observation.Input i
                                                        && i.number() == 1
                                                        && i.result().equals("refused")),
                                "Missing refusal");
                        var contact =
                                rows.stream()
                                        .filter(r -> r.id().kind().equals("contact"))
                                        .findFirst()
                                        .orElseThrow()
                                        .id();
                        helper.assertTrue(
                                contact.blow().equals("main_0")
                                        && contact.victim()
                                                .orElseThrow()
                                                .uuid()
                                                .equals(fight.husk.getUUID()),
                                "Wrong contact");
                        helper.assertTrue(
                                rows.stream()
                                        .anyMatch(r ->
                                                r.id().visit().equals(contact.visit())
                                                        && r.id().blow().equals(contact.blow())
                                                        && r.detail()
                                                                instanceof Observation.Result result
                                                        && result.healthAfter()
                                                                < result.healthBefore()),
                                "No measured damage");
                    }
                    fight.end();
                });
    }
}
