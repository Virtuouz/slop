package io.github.virtuouz.slop.core.test;

import io.github.virtuouz.slop.core.api.combat.Immovable;
import io.github.virtuouz.slop.core.api.gear.effect.Effects;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Who is never thrown or held, and what other mods may do to a target through the core. */
public final class ImmovableGameTest implements FabricGameTest {
    private static final ResourceLocation PINNED = ResourceLocation.parse("slop_weapons:pinned");
    private static final ResourceLocation CHILL = ResourceLocation.parse("slop_weapons:chill");

    private static boolean has(LivingEntity mob, ResourceLocation modifier) {
        return mob.getAttribute(Attributes.MOVEMENT_SPEED).hasModifier(modifier);
    }

    // The mock server player is who holds them.
    @SuppressWarnings("removal")
    @GameTest(template = EMPTY_STRUCTURE)
    public void bossesAreSlowedInsteadOfHeld(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        Mob boss = helper.spawnWithNoFreeWill(EntityType.WARDEN, new BlockPos(2, 2, 2));
        Mob husk = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(5, 2, 2));
        Mob villager = helper.spawnWithNoFreeWill(EntityType.VILLAGER, new BlockPos(5, 2, 5));
        helper.assertTrue(Immovable.is(boss), "A boss can be thrown");
        helper.assertFalse(Immovable.is(husk), "A husk can't be thrown");
        for (Mob mob : new Mob[] {boss, husk, villager}) {
            Effects.hold(player, mob, 1);
        }
        helper.assertTrue(has(boss, CHILL) && !has(boss, PINNED), "The boss isn't just slowed");
        helper.assertTrue(has(husk, PINNED), "The husk isn't held");
        helper.assertFalse(has(villager, PINNED) || has(villager, CHILL), "A villager is held");
        helper.runAfterDelay(
                14, () -> helper.assertFalse(has(boss, CHILL), "A boss is slowed as long"));
        helper.runAfterDelay(
                24,
                () -> {
                    helper.assertFalse(has(husk, PINNED), "The husk is held for ever");
                    helper.getLevel().getServer().getPlayerList().remove(player);
                    helper.succeed();
                });
    }

    // The mock server player is whose damage it is.
    @SuppressWarnings("removal")
    @GameTest(template = EMPTY_STRUCTURE)
    public void damageMayBeOfAnyKind(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        Mob husk = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(2, 2, 2));
        Effects.damage(player, husk, 5, DamageTypes.MAGIC);
        helper.assertTrue(
                husk.getLastDamageSource().is(DamageTypes.MAGIC)
                        && husk.getLastDamageSource().getEntity() == player,
                "Hurt by " + husk.getLastDamageSource());
        // Which armor doesn't stop, unlike the gems' own kind.
        helper.assertTrue(
                Math.abs(husk.getMaxHealth() - husk.getHealth() - 5) < 0.01,
                "Left " + husk.getHealth());
        Mob villager = helper.spawnWithNoFreeWill(EntityType.VILLAGER, new BlockPos(5, 2, 5));
        Effects.damage(player, villager, 5, DamageTypes.MAGIC);
        helper.assertTrue(
                villager.getHealth() == villager.getMaxHealth(), "A villager is harmed by it");
        helper.getLevel().getServer().getPlayerList().remove(player);
        helper.succeed();
    }

    // The mock server players are the friends.
    @SuppressWarnings("removal")
    @GameTest(template = EMPTY_STRUCTURE)
    public void whoHurtsAnotherIsNoFriend(GameTestHelper helper) {
        ServerPlayer one = helper.makeMockServerPlayerInLevel();
        ServerPlayer other = helper.makeMockServerPlayerInLevel();
        helper.assertTrue(Effects.areFriends(one, other), "Strangers in peace");
        helper.assertFalse(Effects.areFriends(one, one), "One's own friend");
        for (ServerPlayer player : new ServerPlayer[] {one, other}) {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }
}
