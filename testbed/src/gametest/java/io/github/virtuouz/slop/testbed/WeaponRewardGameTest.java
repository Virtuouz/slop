package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.move.engine.PlayerMoves;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.impl.loot.Bags;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.zergit.Zergit;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** Mob Affixes only asks the core for a weapon, so only both mods together show one dropping. */
public final class WeaponRewardGameTest implements FabricGameTest {
    /** The boss itself in 40 of 100 kills, always with the same luck in this test. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aNetherStarBossDropsOneStrongWeaponOrNone(GameTestHelper helper) {
        int dropped = 0;
        for (int i = 0; i < 20; i++) {
            List<ItemStack> weapons = kill(helper, i * 7919L);
            helper.assertTrue(weapons.size() <= 1, "weapons: " + weapons);
            weapons.forEach(weapon -> strong(helper, weapon));
            dropped += weapons.size();
        }
        helper.assertTrue(dropped > 0 && dropped < 20, dropped + " of 20");
        helper.succeed();
    }

    @SuppressWarnings("removal")
    @GameTest(template = EMPTY_STRUCTURE)
    public void noSwarmBagAndTheSecondSlot(GameTestHelper helper) {
        var player = helper.makeMockServerPlayerInLevel();
        var random = RandomSource.create(607);
        var bag = ResourceLocation.parse("slop_events:example");
        var swarm = ResourceLocation.parse("slop_events:swarm");
        int found = 0;
        ItemStack weapon = ItemStack.EMPTY;
        for (int i = 0; i < 256; i++) {
            var won = Bags.draw(player, bag, Optional.of(swarm), random).orElseThrow();
            for (var item : won)
                if (Zergit.held(item)) {
                    found++;
                    weapon = item;
                }
            var other = Bags.draw(player, bag, Optional.of(bag), random).orElseThrow();
            helper.assertTrue(
                    other.stream().noneMatch(Zergit::held), "Same bag from another event");
        }
        helper.assertTrue(found == 0, "Swarm bags gave " + found);
        weapon =
                io.github.virtuouz.slop.weapons.impl.NamedWeapons.create(
                                Zergit.ID, player.registryAccess(), random)
                        .orElseThrow();
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        var host = helper.spawnWithNoFreeWill(EntityType.HUSK, 1, 2, 1);
        CombatSignals.HIT.invoker().onHit(player, host, 3, false, 1);
        helper.assertTrue(Zergit.count(host, player) == 1, "No brood");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        helper.assertTrue(
                slotTwo(player, 1) && Zergit.count(host, player) == 1,
                "Answer spent another weapon's brood");
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        helper.assertTrue(slotTwo(player, 2) && Zergit.count(host, player) == 0, "Slot two");
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon.copy());
        helper.assertTrue(!slotTwo(player, 3), "Swap bypassed cooldown");
        player.getServer().getPlayerList().remove(player);
        helper.succeed();
    }

    private static boolean slotTwo(ServerPlayer player, int number) {
        return PlayerMoves.input(
                player,
                new InputMessage(number, InputMessage.Kind.ABILITY, Steering.NONE.code(), 2));
    }

    /** The core's bag asks for gear, and Slop Weapons answers. */
    @SuppressWarnings("removal") // a player with a connection
    @GameTest(template = EMPTY_STRUCTURE)
    public void theBagsOfBossesHoldStrongWeapons(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        for (String bag : List.of("slop_mob_affixes:nether_star", "slop_bosses:morwenna")) {
            RandomSource random = RandomSource.create(355);
            int weapons = 0;
            for (int i = 0; i < 200; i++) {
                List<ItemStack> found =
                        Bags.draw(player, ResourceLocation.parse(bag), random)
                                .orElseThrow()
                                .stream()
                                .filter(stack -> stack.has(WeaponComponent.TYPE))
                                .toList();
                helper.assertTrue(found.size() <= 1, "one weapon at most");
                found.forEach(weapon -> strong(helper, weapon));
                weapons += found.size();
            }
            helper.assertTrue(weapons > 90 && weapons < 150, bag + ": " + weapons + " of 200");
        }
        player.getServer().getPlayerList().remove(player);
        helper.succeed();
    }

    private static void strong(GameTestHelper helper, ItemStack weapon) {
        double score = Weapons.score(weapon, helper.getLevel().registryAccess()).orElseThrow();
        helper.assertTrue(score >= 170 - 1e-6 && score <= 265 + 1e-6, "score " + score);
        double damage = Weapons.data(weapon).base().orElseThrow().damage();
        helper.assertTrue(damage >= 1.2 - 1e-6, "not a boss's: " + damage);
    }

    private static List<ItemStack> kill(GameTestHelper helper, long luck) {
        return kill(helper, luck, Tier.NETHER_STAR, List.of());
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theGravelordCanDropItsHammerAtEitherTier(GameTestHelper h) {
        for (Tier tier : List.of(Tier.NETHERITE, Tier.NETHER_STAR)) {
            int named = 0;
            int ordinary = 0;
            for (int i = 0; i < 80; i++) {
                var drops = kill(h, i * 7919L, tier, List.of(Keywords.GRAVELORD));
                h.assertTrue(drops.size() <= 1, "a second weapon");
                for (var weapon : drops) {
                    var data = Weapons.data(weapon);
                    if (data.named().isEmpty()) ordinary++;
                    else {
                        h.assertTrue(
                                data.named()
                                        .get()
                                        .equals(ResourceLocation.parse("slop_weapons:gravemaker")),
                                "wrong weapon");
                        named++;
                    }
                }
            }
            h.assertTrue(
                    named > 0 && ordinary > 0,
                    tier + " gave " + named + " named and " + ordinary + " ordinary");
        }
        h.succeed();
    }

    private static List<ItemStack> kill(
            GameTestHelper helper, long luck, Tier tier, List<Keyword> keywords) {
        Mob boss =
                keywords.isEmpty()
                        ? EntityType.WITCH.create(helper.getLevel())
                        : EntityType.HUSK.create(helper.getLevel());
        Vec3 pos = helper.absoluteVec(new Vec3(1.5, 2, 1.5));
        boss.moveTo(pos.x, pos.y, pos.z, 0, 0);
        boss.setNoAi(true);
        AffixedMobs.assign(boss, tier, keywords, false);
        helper.getLevel().addFreshEntity(boss);

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        boss.getRandom().setSeed(luck);
        boss.hurt(helper.getLevel().damageSources().playerAttack(player), 100_000);

        List<ItemEntity> drops =
                helper.getLevel()
                        .getEntitiesOfClass(ItemEntity.class, boss.getBoundingBox().inflate(3));
        List<ItemStack> weapons =
                drops.stream()
                        .map(ItemEntity::getItem)
                        .filter(stack -> stack.has(WeaponComponent.TYPE))
                        .toList();
        drops.forEach(ItemEntity::discard);
        boss.discard();
        return weapons;
    }
}
