package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.near;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;

import io.github.virtuouz.slop.mobaffixes.body.Bodies;
import io.github.virtuouz.slop.mobaffixes.body.Body;
import io.github.virtuouz.slop.mobaffixes.body.Slot;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** Bodies of parts: every hit on a part reaches the mob once, and no part stays behind. */
public final class BodyGameTest implements FabricGameTest {
    // Arenas of this class start here, clear of the other classes'.
    private static final int ARENAS = 300;

    /** A tail of two boxes, far behind a creeper that faces south. */
    private static final class Tail extends Body {
        @Override
        protected List<Slot> layout(Mob mob) {
            return List.of(
                    new Slot(point(mob, 0, 0, -8), 2, 2), new Slot(point(mob, 0, 0, -11), 2, 2));
        }
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300, batch = "bodies_parts")
    public void everyHitOnAPartReachesTheMobOnce(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Arena arena = Arena.at(level, ARENAS, 24);
        Mob boss = arena.boss(Arena.Boss.ALL.getFirst(), Tier.NETHERITE, 0, 0);
        boss.setNoAi(true);
        Bodies.give(boss, new Tail());
        helper.runAtTickTime(70, () -> hitParts(helper, arena, boss));
        List<Arrow> arrows = new ArrayList<>();
        helper.runAtTickTime(
                80,
                () -> {
                    heal(boss);
                    arrows.add(shoot(arena, 0, 0));
                });
        helper.runAtTickTime(
                100,
                () -> {
                    helper.assertTrue(
                            boss.getHealth() < boss.getMaxHealth(), "an arrow in the tail");
                    heal(boss);
                    // Through both boxes.
                    arrows.add(shoot(arena, 0, 4));
                });
        helper.runAtTickTime(
                110,
                () -> {
                    Arrow arrow = arrows.getLast();
                    helper.assertTrue(boss.getHealth() < boss.getMaxHealth(), "pierced");
                    helper.assertTrue(arrow.getDeltaMovement().z > 0, "and flew on, not back");
                    arrows.forEach(Arrow::discard);
                    heal(boss);
                    potion(arena, Bodies.parts(boss).getLast().position().add(1.8, 1, 0));
                });
        helper.runAtTickTime(
                125,
                () -> {
                    float lost = boss.getMaxHealth() - boss.getHealth();
                    // Harming does 6, less by protection from magic if any.
                    helper.assertTrue(lost > 0 && lost <= 6.01, "a potion at the tail: " + lost);
                });
        helper.runAtTickTime(
                150,
                () -> {
                    List<Interaction> parts = Bodies.parts(boss);
                    boss.kill();
                    helper.assertTrue(
                            parts.stream().allMatch(Interaction::isRemoved), "gone with it");
                    arena.close(boss);
                    helper.succeed();
                });
    }

    private static void heal(Mob boss) {
        boss.invulnerableTime = 0;
        boss.setHealth(boss.getMaxHealth());
    }

    private static void hitParts(GameTestHelper helper, Arena arena, Mob boss) {
        ServerLevel level = helper.getLevel();
        List<Interaction> parts = Bodies.parts(boss);
        same(helper, 2, parts.size(), "parts");
        parts.forEach(part -> helper.assertFalse(part.shouldBeSaved(), "parts aren't saved"));
        Interaction tail = parts.getLast();

        ServerPlayer player = player(level, arena.spot(0, -13));
        try {
            player.getAttribute(Attributes.ATTACK_SPEED).setBaseValue(1000);
            float blow = lost(boss, () -> player.attack(boss));
            helper.assertTrue(blow > 0, "a blow hurts it at all");
            near(helper, blow, lost(boss, () -> player.attack(tail)), "a blow on the tail");

            // A sweep next to the tail catches it, one on the tail catches what is beside it.
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            Mob husk = arena.victim(1.8, -11);
            player.moveTo(arena.spot(1, -12.5));
            player.setOnGround(true);
            float swept = lost(boss, () -> player.attack(husk));
            helper.assertTrue(swept > 0 && swept < 3, "swept once: " + swept);
            float before = husk.getHealth();
            husk.invulnerableTime = 0;
            lost(boss, () -> player.attack(tail));
            helper.assertTrue(husk.getHealth() < before, "the sweep starts at the tail");
            husk.discard();
        } finally {
            level.getServer().getPlayerList().remove(player);
        }

        // Three boxes at once, as an explosion reaches them.
        var blast = level.damageSources().explosion(null, null);
        float strongest = lost(boss, () -> boss.hurt(blast, 8));
        float all =
                lost(
                        boss,
                        () -> {
                            boss.hurt(blast, 6);
                            parts.getFirst().hurt(blast, 8);
                            tail.hurt(blast, 7);
                        });
        helper.assertTrue(all > 0 && all <= strongest + 0.01, "once: " + all + " " + strongest);
    }

    private static Arrow shoot(Arena arena, double x, int piercing) {
        Vec3 from = arena.spot(x, -15).add(0, 1, 0);
        ItemStack item = new ItemStack(Items.ARROW);
        Arrow arrow = new Arrow(arena.level(), from.x, from.y, from.z, item, null);
        if (piercing > 0) {
            ItemStack bow = new ItemStack(Items.CROSSBOW);
            bow.enchant(
                    arena.level()
                            .registryAccess()
                            .lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                            .getOrThrow(net.minecraft.world.item.enchantment.Enchantments.PIERCING),
                    piercing);
            arrow = new Arrow(arena.level(), from.x, from.y, from.z, item, bow);
        }
        arrow.shoot(0, 0, 1, 2, 0);
        arena.level().addFreshEntity(arrow);
        return arrow;
    }

    private static void potion(Arena arena, Vec3 at) {
        ThrownPotion potion = new ThrownPotion(arena.level(), at.x, at.y, at.z);
        ItemStack stack = new ItemStack(Items.SPLASH_POTION);
        stack.set(DataComponents.POTION_CONTENTS, new PotionContents(Potions.HARMING));
        potion.setItem(stack);
        potion.setDeltaMovement(0, -0.6, 0);
        arena.level().addFreshEntity(potion);
    }

    private static float lost(Mob boss, Runnable hit) {
        boss.invulnerableTime = 0;
        boss.setHealth(boss.getMaxHealth());
        hit.run();
        float lost = boss.getMaxHealth() - boss.getHealth();
        boss.invulnerableTime = 0;
        return lost;
    }

    static ServerPlayer player(ServerLevel level, Vec3 at) {
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new com.mojang.authlib.GameProfile(UUID.randomUUID(), "body-test"), false);
        ServerPlayer player =
                new ServerPlayer(
                        level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        player.teleportTo(level, at.x, at.y, at.z, 0, 0);
        return player;
    }
}
