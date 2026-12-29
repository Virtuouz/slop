package io.github.virtuouz.slop.core.test;

import static io.github.virtuouz.slop.core.test.TestGear.id;

import io.github.virtuouz.slop.core.api.combat.Abilities;
import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.mob.Occupations;
import io.github.virtuouz.slop.core.api.unique.Uniques;
import io.github.virtuouz.slop.core.impl.loot.Bags;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

public final class UniqueGameTest implements FabricGameTest {
    private static final Set<Item> ALL =
            Set.of(Items.DIAMOND_SWORD, Items.BOW, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_PICKAXE);

    @GameTest(template = EMPTY_STRUCTURE)
    @SuppressWarnings("removal")
    public void exclusiveRewardsShareOnlyOneBag(GameTestHelper h) {
        var player = h.makeMockServerPlayerInLevel();
        var random = RandomSource.create(607);
        Set<Item> seen = new HashSet<>();
        int empty = 0;
        for (int i = 0; i < 128; i++) {
            var prizes =
                    Bags.draw(player, id("unique_event"), Optional.of(id("shared")), random)
                            .orElseThrow()
                            .stream()
                            .filter(Gear::isSpecial)
                            .toList();
            h.assertTrue(prizes.size() <= 1, "Two exclusive prizes in one bag");
            if (prizes.isEmpty()) empty++;
            else seen.add(prizes.getFirst().getItem());
        }
        h.assertTrue(
                empty > 0 && seen.equals(Set.of(Items.BOW, Items.DIAMOND_SWORD)),
                "No guarantee and either prize");
        h.getLevel().getServer().getPlayerList().remove(player);
        h.succeed();
    }

    private static ResourceLocation unique(Item item) {
        return id(BuiltInRegistries.ITEM.getKey(item).getPath());
    }

    private static void check(GameTestHelper h, ItemStack stack, Set<Item> found) {
        if (!ALL.contains(stack.getItem())) return;
        var access = h.getLevel().registryAccess();
        h.assertTrue(
                Gear.identity(stack).named().equals(Optional.of(unique(stack.getItem()))),
                "identity " + stack);
        h.assertTrue(Gear.isSpecial(stack) && Gear.isRolled(stack), "special");
        h.assertTrue(stack.get(DataComponents.CUSTOM_MODEL_DATA).value() == 7, "first look");
        h.assertTrue(
                Abilities.own(access, stack).contains(ResourceLocation.parse("absent:call")),
                "ability");
        var saved = ItemStack.parse(access, stack.save(access)).orElseThrow();
        h.assertTrue(ItemStack.matches(stack, saved), "changed on load");
        found.add(stack.getItem());
    }

    @SuppressWarnings("removal")
    @GameTest(template = EMPTY_STRUCTURE)
    public void fourKindsInEachParticipantsBag(GameTestHelper h) {
        var random = RandomSource.create(628);
        var level = h.getLevel();
        var first = h.makeMockServerPlayerInLevel();
        var second = h.makeMockServerPlayerInLevel();
        Set<Integer> strengths = new HashSet<>();
        for (var bag : List.of(id("unique_boss"), id("unique_event"))) {
            for (var player : List.of(first, second)) {
                Set<Item> found = new HashSet<>();
                for (int i = 0; i < 24; i++) {
                    for (var stack :
                            Bags.draw(
                                            player,
                                            bag,
                                            bag.equals(id("unique_event"))
                                                    ? Optional.of(bag)
                                                    : Optional.empty(),
                                            random)
                                    .orElseThrow()) {
                        check(h, stack, found);
                        if (stack.is(Items.BOW)) strengths.add(stack.getMaxDamage());
                        if (stack.is(Items.DIAMOND_CHESTPLATE)) {
                            player.setItemSlot(EquipmentSlot.CHEST, stack);
                            h.assertTrue(
                                    Gear.worn(player).stream()
                                            .flatMap(p -> p.effects().stream())
                                            .anyMatch(e ->
                                                    e.id().equals(id("jab"))
                                                            && e.asleep().isEmpty()),
                                    "present effect");
                        }
                    }
                }
                h.assertTrue(found.equals(ALL), bag + " gave " + found);
            }
        }
        for (int i = 0; i < 16; i++) {
            var other =
                    Bags.draw(first, id("unique_boss"), Optional.of(id("other")), random)
                            .orElseThrow();
            h.assertTrue(
                    other.stream().noneMatch(Gear::isSpecial), "another event with the same bag");
        }
        h.assertTrue(strengths.size() > 1, "copies differ");
        h.assertTrue(Uniques.boss(level, id("unique_event"), random).isEmpty(), "event as boss");
        h.assertTrue(Uniques.boss(level, id("unknown"), random).isEmpty(), "unknown boss");
        level.getServer().getPlayerList().remove(first);
        level.getServer().getPlayerList().remove(second);
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void fourKindsInChestsAndTrades(GameTestHelper h) {
        var level = h.getLevel();
        var random = RandomSource.create(17);
        var table =
                level.getServer()
                        .reloadableRegistries()
                        .getLootTable(ResourceKey.create(Registries.LOOT_TABLE, id("cache")));
        var params =
                new LootParams.Builder(level)
                        .withParameter(LootContextParams.ORIGIN, Vec3.ZERO)
                        .create(LootContextParamSets.CHEST);
        Set<Item> chest = new HashSet<>();
        Set<Item> trade = new HashSet<>();
        for (int i = 0; i < 30; i++) {
            level.getRandom().setSeed(random.nextLong());
            table.getRandomItems(params, random).forEach(stack -> check(h, stack, chest));
            var villager = EntityType.VILLAGER.create(level);
            villager.setVillagerData(
                    villager.getVillagerData().setProfession(VillagerProfession.ARMORER));
            villager.getRandom().setSeed(random.nextLong());
            villager.getOffers()
                    .forEach(offer -> {
                        if (Gear.isSpecial(offer.getResult())) check(h, offer.getResult(), trade);
                    });
        }
        var village =
                level.getServer()
                        .reloadableRegistries()
                        .getLootTable(
                                ResourceKey.create(
                                        Registries.LOOT_TABLE,
                                        ResourceLocation.parse(
                                                "minecraft:chests/village/village_plains_house")));
        h.assertTrue(village.getParamSet() == LootContextParamSets.CHEST, "village fixture");
        for (int i = 0; i < 16; i++) {
            h.assertTrue(
                    village.getRandomItems(params, random).stream().noneMatch(Gear::isSpecial),
                    "leaked into village");
        }
        h.assertTrue(chest.equals(ALL), "chest " + chest);
        h.assertTrue(trade.equals(ALL), "trades " + trade);
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void fourKindsDropOnlyAfterUse(GameTestHelper h) {
        Occupations.provide(
                new Occupations.Provider() {
                    @Override
                    public Optional<ResourceLocation> of(Mob mob) {
                        return Optional.of(
                                unique(
                                        mob.getMainHandItem().isEmpty()
                                                ? Items.DIAMOND_CHESTPLATE
                                                : mob.getMainHandItem().getItem()));
                    }

                    @Override
                    public boolean give(Mob mob, ResourceLocation occupation) {
                        Occupations.CHANGED
                                .invoker()
                                .changed(mob, Optional.empty(), Optional.of(occupation));
                        return true;
                    }
                });
        try {
            for (Item item : ALL) {
                if (item != Items.DIAMOND_CHESTPLATE)
                    h.assertFalse(fight(h, item, false, 628), "unused " + item);
                boolean dropped = false;
                for (int i = 0; i < 12 && !dropped; i++) dropped = fight(h, item, true, 628 + i);
                h.assertTrue(dropped, "never dropped " + item);
            }
        } finally {
            Occupations.provide(null);
        }
        h.succeed();
    }

    private static boolean fight(GameTestHelper h, Item item, boolean use, int seed) {
        var level = h.getLevel();
        var mob = h.spawn(EntityType.SKELETON, 2, 2, 2);
        mob.getRandom().setSeed(seed);
        Occupations.give(mob, unique(item));
        var slot = item == Items.DIAMOND_CHESTPLATE ? EquipmentSlot.CHEST : EquipmentSlot.MAINHAND;
        var equipped = mob.getItemBySlot(slot);
        h.assertTrue(equipped.is(item), "did not equip " + item);
        if (use && slot == EquipmentSlot.MAINHAND) {
            var target = h.spawn(EntityType.COW, 3, 2, 2);
            if (item == Items.BOW) {
                mob.performRangedAttack(target, 1);
                var arrow =
                        level.getEntitiesOfClass(
                                        Arrow.class,
                                        mob.getBoundingBox().inflate(3),
                                        a -> a.getOwner() == mob)
                                .getFirst();
                target.hurt(level.damageSources().arrow(arrow, mob), 4);
                arrow.discard();
            } else mob.doHurtTarget(target);
            target.discard();
        }
        var before = equipped.copy();
        mob.hurt(level.damageSources().playerAttack(h.makeMockPlayer(GameType.SURVIVAL)), 100);
        var drops =
                level.getEntitiesOfClass(
                        ItemEntity.class,
                        mob.getBoundingBox().inflate(2),
                        e -> e.getItem().is(item));
        h.assertTrue(drops.size() <= 1, "duplicate drop");
        for (var drop : drops) {
            h.assertTrue(ItemStack.matches(before, drop.getItem()), "different copy");
            drop.discard();
        }
        mob.discard();
        return !drops.isEmpty();
    }
}
