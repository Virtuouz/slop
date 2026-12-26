package io.github.virtuouz.slop.magic.test;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.impl.MagicConfig;
import io.github.virtuouz.slop.magic.impl.MagicItems;
import io.github.virtuouz.slop.magic.impl.cast.Casting;
import io.github.virtuouz.slop.magic.impl.cast.Cooldowns;
import io.github.virtuouz.slop.magic.impl.data.MagicData;
import io.github.virtuouz.slop.magic.impl.trace.Grade;
import io.github.virtuouz.slop.magic.impl.trace.TracePoint;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** Casting as the server handles it. These run without Slop Combat. */
public final class CastingGameTest implements FabricGameTest {
    private static final int GUST = 0;
    private static final int LANCE = 1;
    private static final int WARD = 2;
    private static final Vec3 PLAYER = new Vec3(3.5, 2, 1.5);

    private static ServerPlayer player(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(UUID.randomUUID(), "magic-test"), false);
        ServerPlayer player =
                new ServerPlayer(
                        level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 spot = helper.absoluteVec(PLAYER);
        player.teleportTo(level, spot.x, spot.y, spot.z, 0, 0);
        player.setNoGravity(true);
        arm(player);
        return player;
    }

    private static void arm(ServerPlayer player) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(MagicItems.WAND));
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(MagicItems.SPELL_BOOK));
    }

    private static void end(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
        helper.succeed();
    }

    private static ResourceLocation id(int page) {
        return SlopMagic.id(List.of("gust", "ember_lance", "ward").get(page));
    }

    private static List<TracePoint> perfect(ServerPlayer player, int page) {
        return MagicData.spell(player.registryAccess(), id(page))
                .orElseThrow()
                .sigil()
                .course()
                .traced(1500);
    }

    /** Traces a page's sigil without a mistake. */
    private static void prepare(GameTestHelper helper, ServerPlayer player, int number, int page) {
        helper.assertTrue(Casting.begin(player, number, page), "Refused to begin");
        Casting.trace(player, number, perfect(player, page));
        helper.assertTrue(
                Casting.waiting(player).equals(java.util.Optional.of(Grade.FLAWLESS)),
                "No flawless spell in the hand, but " + Casting.waiting(player));
    }

    private static Mob target(GameTestHelper helper) {
        Mob mob = helper.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 5.5));
        mob.setNoGravity(true);
        return mob;
    }

    private static int full(int page, ServerPlayer player) {
        return MagicConfig.ticks(
                MagicData.spell(player.registryAccess(), id(page))
                        .orElseThrow()
                        .spell()
                        .cooldown());
    }

    private static int fizzled() {
        return MagicConfig.ticks(MagicConfig.get().fizzleSeconds());
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aTracedSpellStrikesWhenReleased(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Mob mob = target(helper);
        prepare(helper, player, 1, LANCE);
        helper.assertTrue(mob.getHealth() == mob.getMaxHealth(), "It struck before its release");
        helper.assertTrue(Cooldowns.left(player, id(LANCE)) == 0, "Cooling down in the hand");
        helper.assertTrue(Casting.attack(player), "Not released");
        helper.assertTrue(Casting.waiting(player).isEmpty(), "Still in the hand");
        helper.assertTrue(
                Cooldowns.left(player, id(LANCE)) == full(LANCE, player), "No full cooldown");
        helper.runAfterDelay(
                3,
                () -> {
                    helper.assertTrue(
                            mob.getLastHurtByMob() == player, "The strike isn't the player's");
                    helper.assertTrue(mob.getMaxHealth() - mob.getHealth() > 12, "Weak");
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theWandShootsByItself(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        Mob mob = target(helper);
        helper.assertTrue(!Casting.begin(player, 1, LANCE), "Cast without a book");
        helper.assertTrue(Casting.attack(player), "No bolt");
        helper.assertTrue(!Casting.attack(player), "Two bolts at once");
        helper.runAfterDelay(
                3,
                () -> {
                    float lost = mob.getMaxHealth() - mob.getHealth();
                    helper.assertTrue(lost > 2 && lost <= 4, "Lost " + lost);
                });
        helper.runAfterDelay(
                MagicConfig.get().bolt().ticks(),
                () -> {
                    helper.assertTrue(Casting.attack(player), "No second bolt");
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
                });
        helper.runAfterDelay(
                MagicConfig.get().bolt().ticks() * 3L,
                () -> {
                    helper.assertTrue(!Casting.attack(player), "A stick shoots");
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aBoltSparesPetsAndVillagers(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Mob villager = helper.spawnWithNoFreeWill(EntityType.VILLAGER, new Vec3(3.5, 2, 3.5));
        villager.setNoGravity(true);
        Mob mob = target(helper);
        Casting.attack(player);
        helper.runAfterDelay(
                4,
                () -> {
                    helper.assertTrue(
                            villager.getHealth() == villager.getMaxHealth(), "Hit the villager");
                    helper.assertTrue(mob.getHealth() < mob.getMaxHealth(), "Stopped by it");
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void gustThrowsBackWhatIsInFront(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Mob front = target(helper);
        front.setNoAi(false);
        Mob behind = helper.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 0.2));
        prepare(helper, player, 1, GUST);
        Casting.attack(player);
        helper.assertTrue(
                front.getDeltaMovement().z > 0.5, "Not thrown: " + front.getDeltaMovement());
        helper.assertTrue(behind.getDeltaMovement().z == 0, "Thrown from behind");
        end(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void strengthMakesAWardLast(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        prepare(helper, player, 1, WARD);
        Casting.attack(player);
        int ticks = player.getEffect(MobEffects.ABSORPTION).getDuration();
        helper.assertTrue(ticks == 20 * 20 * 1.25, "Flawless lasts " + ticks);
        end(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void cooldownsStayWithPlayerAndSpell(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        prepare(helper, player, 1, LANCE);
        Casting.attack(player);
        // Another wand and another book.
        arm(player);
        helper.assertTrue(!Casting.begin(player, 2, LANCE), "New items end the cooldown");
        ItemStack other = new ItemStack(MagicItems.SPELL_BOOK);
        other.set(MagicItems.PAGES, List.of(id(LANCE)));
        player.setItemInHand(InteractionHand.OFF_HAND, other);
        helper.assertTrue(!Casting.begin(player, 3, 0), "On another page it is ready");
        arm(player);
        helper.assertTrue(Casting.begin(player, 4, GUST), "The other spells wait too");
        ServerPlayer friend = player(helper);
        helper.assertTrue(Casting.begin(friend, 1, LANCE), "Another player waits too");
        helper.getLevel().getServer().getPlayerList().remove(friend);
        end(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aBadTraceFizzles(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Casting.begin(player, 1, LANCE);
        Casting.trace(player, 1, perfect(player, GUST));
        helper.assertTrue(Casting.waiting(player).isEmpty(), "Another sigil casts it");
        helper.assertTrue(Cooldowns.left(player, id(LANCE)) == fizzled(), "No short cooldown");
        helper.assertTrue(!Casting.begin(player, 2, LANCE), "It can be tried again at once");
        end(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aSpellNobodyReleasesIsLost(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        prepare(helper, player, 1, LANCE);
        int waits = MagicConfig.ticks(MagicConfig.get().waitSeconds());
        helper.runAfterDelay(
                waits - 2,
                () -> helper.assertTrue(Casting.waiting(player).isPresent(), "Gone too early"));
        helper.runAfterDelay(
                waits + 2,
                () -> {
                    helper.assertTrue(Casting.waiting(player).isEmpty(), "It waits on");
                    int left = Cooldowns.left(player, id(LANCE));
                    helper.assertTrue(left > 0 && left <= fizzled(), "Cooldown " + left);
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void puttingTheBookAwayLosesTheSpell(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        prepare(helper, player, 1, LANCE);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        helper.assertTrue(!Casting.attack(player), "Released without the book");
        helper.runAfterDelay(
                2,
                () -> {
                    arm(player);
                    helper.assertTrue(Casting.waiting(player).isEmpty(), "Still in the hand");
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aRollStopsTheTracingOnly(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Casting.begin(player, 1, LANCE);
        CombatSignals.ROLL.invoker().onRoll(player, player.position(), new Vec3(0, 0, 1));
        helper.assertTrue(!Casting.isTracing(player), "Tracing on in a roll");
        Casting.trace(player, 1, perfect(player, LANCE));
        helper.assertTrue(Casting.waiting(player).isEmpty(), "The trace counts anyway");
        helper.assertTrue(Cooldowns.left(player, id(LANCE)) == 0, "A roll costs a cooldown");
        prepare(helper, player, 2, LANCE);
        CombatSignals.ROLL.invoker().onRoll(player, player.position(), new Vec3(0, 0, 1));
        helper.assertTrue(Casting.waiting(player).isPresent(), "The finished spell is lost");
        end(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void damageDoesNotStopTheTracing(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Casting.begin(player, 1, LANCE);
        player.setHealth(10);
        player.hurt(player.damageSources().fellOutOfWorld(), 3);
        helper.runAfterDelay(
                2,
                () -> {
                    helper.assertTrue(player.getHealth() < 10, "Not hurt");
                    helper.assertTrue(Casting.isTracing(player), "Stopped");
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void deathEndsIt(GameTestHelper helper) {
        ServerPlayer tracing = player(helper);
        ServerPlayer waiting = player(helper);
        Casting.begin(tracing, 1, LANCE);
        prepare(helper, waiting, 1, LANCE);
        tracing.kill();
        waiting.kill();
        helper.assertTrue(!Casting.attack(waiting), "The dead cast");
        helper.runAfterDelay(
                2,
                () -> {
                    helper.assertTrue(!Casting.isTracing(tracing), "The dead trace");
                    helper.assertTrue(Casting.waiting(waiting).isEmpty(), "The dead hold on");
                    int left = Cooldowns.left(waiting, id(LANCE));
                    var players = helper.getLevel().getServer().getPlayerList();
                    ServerPlayer again =
                            players.respawn(waiting, false, Entity.RemovalReason.KILLED);
                    helper.assertTrue(
                            left > 0 && Cooldowns.left(again, id(LANCE)) == left,
                            "Death ends the cooldown");
                    players.remove(again);
                    end(helper, tracing);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void nonsenseIsRefused(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        // A trace that nobody began, and pages that aren't there.
        Casting.trace(player, 1, perfect(player, LANCE));
        helper.assertTrue(Casting.waiting(player).isEmpty(), "A trace out of nowhere");
        for (int page : new int[] {-1, 3, Integer.MAX_VALUE, Integer.MIN_VALUE}) {
            helper.assertTrue(!Casting.begin(player, 2, page), "Page " + page);
        }
        // Another sigil's number.
        Casting.begin(player, 3, LANCE);
        Casting.trace(player, 2, perfect(player, LANCE));
        helper.assertTrue(Casting.isTracing(player), "An old trace counts");
        Casting.trace(player, 3, List.of());
        helper.assertTrue(Casting.waiting(player).isEmpty(), "An empty trace casts");
        helper.assertTrue(!Casting.isTracing(player), "It may be sent again and again");
        // Longer than allowed.
        Casting.begin(player, 4, GUST);
        List<TracePoint> slow =
                MagicData.spell(player.registryAccess(), id(GUST))
                        .orElseThrow()
                        .sigil()
                        .course()
                        .traced(1_000_000);
        Casting.trace(player, 4, slow);
        helper.assertTrue(Casting.waiting(player).isEmpty(), "Took a quarter of an hour");
        end(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void lettingGoCostsNothing(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Casting.begin(player, 1, LANCE);
        Casting.stop(player, 1);
        helper.assertTrue(!Casting.isTracing(player), "Tracing on");
        helper.assertTrue(Casting.begin(player, 2, LANCE), "It can't be begun again");
        end(helper, player);
    }
}
