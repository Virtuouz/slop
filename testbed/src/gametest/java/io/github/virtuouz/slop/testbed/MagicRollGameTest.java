package io.github.virtuouz.slop.testbed;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.impl.Rolls;
import io.github.virtuouz.slop.core.api.combat.Downed;
import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.api.Source;
import io.github.virtuouz.slop.magic.api.Spells;
import io.github.virtuouz.slop.magic.impl.MagicItems;
import io.github.virtuouz.slop.magic.impl.cast.Casting;
import io.github.virtuouz.slop.magic.impl.cast.Runs;
import io.github.virtuouz.slop.magic.impl.spell.Wick;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import io.github.virtuouz.slop.mobaffixes.mob.TierStats;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.UUID;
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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** Slop Magic together with the rolls of Slop Combat, Slop Downed and the bosses. */
public final class MagicRollGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void aRollCallsTheSigilOffAndNothingIsCastInIt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = caster(helper);
        helper.assertTrue(
                Movesets.of(level.registryAccess(), player.getMainHandItem()).isEmpty(),
                "Slop Combat swings the wand");

        helper.assertTrue(
                Casting.begin(player, 1, SlopMagic.id("long_nail")), "Refused before the roll");
        helper.assertTrue(Rolls.roll(player, 1, 0, 1), "Tracing keeps from rolling");
        helper.assertTrue(!Casting.isTracing(player), "Traces on while rolling");
        helper.assertTrue(
                !Casting.begin(player, 2, SlopMagic.id("long_nail")), "Begins while rolling");
        helper.assertTrue(!Casting.attack(player), "Shoots while rolling");
        helper.runAfterDelay(
                12,
                () -> {
                    helper.assertTrue(Casting.attack(player), "No bolt after the roll");
                    helper.assertTrue(
                            Casting.begin(player, 3, SlopMagic.id("long_nail")),
                            "Refused after the roll");
                    level.getServer().getPlayerList().remove(player);
                    helper.succeed();
                });
    }

    /** The wax is no creature, so only a swing aimed at it may burst it. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aFriendsSwingBurstsACandle(GameTestHelper helper) {
        // First, as a cut's step needs a floor, and the candle is to stand on it.
        ServerPlayer friend =
                SwingEffectGameTest.player(helper, SwingEffectGameTest.weapon(helper, List.of()));
        ServerPlayer caster = caster(helper);
        caster.setXRot(40);
        Spells.cast(caster, SlopMagic.id("corpse_candle"), new Source(Source.COMMAND, 1, 6, false));
        Wick wax =
                helper.getLevel()
                        .getEntitiesOfClass(Wick.class, caster.getBoundingBox().inflate(6))
                        .getFirst();
        // Where the blade passes after its step: a cut bursts what it meets, not what an arc
        // covers.
        friend.setPos(wax.position().add(2.2, 0, 0));
        friend.setYRot(90);
        friend.setXRot(20);
        helper.runAfterDelay(1, () -> helper.assertTrue(Cuts.tap(friend), "Cut refused"));
        helper.runAfterDelay(
                16,
                () -> {
                    boolean burst = wax.isRemoved();
                    caster.server.getPlayerList().remove(friend);
                    caster.server.getPlayerList().remove(caster);
                    helper.assertTrue(
                            burst,
                            "It burns on at " + wax.position() + ", cut from " + friend.position());
                    helper.succeed();
                });
    }

    /** What already stands goes on, as a fence is worth most now. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void whoGoesDownCastsNoMore(GameTestHelper helper) {
        ServerPlayer player = caster(helper);
        player.setNoGravity(true);
        // Whoever has just joined can't be harmed yet.
        helper.runAfterDelay(
                70,
                () -> {
                    Spells.cast(
                            player,
                            SlopMagic.id("bone_fence"),
                            new Source(Source.COMMAND, 1, 6, false));
                    helper.assertTrue(
                            Casting.begin(player, 1, SlopMagic.id("long_nail")),
                            "Refused on their feet");
                    player.invulnerableTime = 0;
                    player.hurt(player.damageSources().cactus(), 1000);
                    helper.assertTrue(Downed.is(player), "Not down");
                    helper.assertTrue(
                            !Casting.begin(player, 2, SlopMagic.id("long_nail")),
                            "Begins on the ground");
                    helper.assertTrue(!Casting.attack(player), "Shoots on the ground");
                });
        helper.runAfterDelay(
                73,
                () -> {
                    helper.assertTrue(!Casting.isTracing(player), "Traces on");
                    helper.assertTrue(Runs.count(player) == 1, "The fence is gone");
                    player.server.getPlayerList().remove(player);
                    helper.succeed();
                });
    }

    /** Who only casts fights as well, for the loot and all else that counts the fighters. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "magic_boss", timeoutTicks = 300)
    public void aSpellOnABossIsItsCastersHit(GameTestHelper helper) {
        Boss boss = Bosses.type("placeholder").create(helper.getLevel());
        Vec3 spot = helper.absoluteVec(new Vec3(3.5, 2, 5.5));
        boss.moveTo(spot);
        boss.setNoAi(true);
        boss.setNoGravity(true);
        helper.getLevel().addFreshEntity(boss);
        ServerPlayer player = caster(helper);
        player.setNoGravity(true);
        helper.runAfterDelay(
                80,
                () -> {
                    float before = boss.getHealth();
                    Spells.cast(
                            player,
                            SlopMagic.id("long_nail"),
                            new Source(Source.COMMAND, 1, 6, false));
                    helper.runAfterDelay(
                            12,
                            () -> {
                                boolean less = boss.getHealth() < before;
                                boolean fights =
                                        boss.fight().participants().contains(player.getUUID());
                                double moved = boss.position().distanceTo(spot);
                                boss.discard();
                                player.server.getPlayerList().remove(player);
                                helper.assertTrue(less, "The boss lost nothing");
                                helper.assertTrue(fights, "The caster isn't one of the fighters");
                                helper.assertTrue(moved < 0.5, "Thrown " + moved + " blocks");
                                helper.succeed();
                            });
                });
    }

    /** A boss is tougher against the swings of Slop Combat, but a spell gets nothing from those. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "magic_boss", timeoutTicks = 200)
    public void aSpellDoesItsFullDamageToANetherStarBoss(GameTestHelper helper) {
        Mob boss = EntityType.CREEPER.create(helper.getLevel());
        boss.moveTo(helper.absoluteVec(new Vec3(3.5, 2, 5.5)));
        boss.setNoAi(true);
        boss.setNoGravity(true);
        AffixedMobs.assign(boss, Tier.NETHER_STAR, List.of(Keywords.WALKING_CATACLYSM), false);
        helper.getLevel().addFreshEntity(boss);
        ServerPlayer player = caster(helper);
        player.setNoGravity(true);
        helper.runAfterDelay(
                5,
                () -> {
                    // Armor weakens this as much as the spell, so only the combat setting is left.
                    DamageSource other = helper.getLevel().damageSources().cactus();
                    double toughness = TierStats.combatToughness(boss, other);
                    float full = boss.getHealth();
                    boss.hurt(other, 18);
                    float before = boss.getHealth();
                    float byOther = full - before;
                    Spells.cast(
                            player,
                            SlopMagic.id("long_nail"),
                            new Source(Source.COMMAND, 1, 6, false));
                    helper.runAfterDelay(
                            12,
                            () -> {
                                float bySpell = before - boss.getHealth();
                                boss.discard();
                                player.server.getPlayerList().remove(player);
                                helper.assertTrue(
                                        toughness > 1.1, "Only " + toughness + " times as tough");
                                helper.assertTrue(
                                        byOther > 1
                                                && Math.abs(bySpell - toughness * byOther) < 0.01,
                                        "The spell took " + bySpell + ", a cactus " + byOther);
                                helper.succeed();
                            });
                });
    }

    private static ServerPlayer caster(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(UUID.randomUUID(), "magic-roll"), false);
        ServerPlayer player =
                new ServerPlayer(
                        level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 spot = helper.absoluteVec(new Vec3(3.5, 2, 1.5));
        player.teleportTo(level, spot.x, spot.y, spot.z, 0, 0);
        player.setOnGround(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(MagicItems.WAND));
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(MagicItems.SPELL_BOOK));
        return player;
    }
}
