package io.github.virtuouz.slop.weapons.test;

import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.gear.RolledEffect;
import io.github.virtuouz.slop.core.api.gear.score.ScoreRange;
import io.github.virtuouz.slop.core.api.loot.LootRequest;
import io.github.virtuouz.slop.core.api.loot.LootRequests;
import io.github.virtuouz.slop.weapons.impl.Rework;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import io.github.virtuouz.slop.weapons.impl.gem.GemItem;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.GameType;

/** Named weapons, with Gravemaker. */
public final class NamedWeaponGameTest implements FabricGameTest {
    private static final ResourceLocation GRAVEMAKER =
            ResourceLocation.fromNamespaceAndPath("slop_weapons", "gravemaker");
    private static final double CLOSE = 1e-3;

    @GameTest(template = EMPTY_STRUCTURE)
    public void gravemakerIsAskedForById(GameTestHelper helper) {
        ServerPlayer player = player(helper, ItemStack.EMPTY);
        // It is as strong as its file says, whatever score is asked for.
        ItemStack hammer = request(helper, Optional.empty(), GRAVEMAKER).getFirst();
        WeaponData data = Weapons.data(hammer);
        helper.assertTrue(hammer.is(WeaponItems.HAMMER), "A hammer, not " + hammer);
        double score = data.score().orElseThrow();
        helper.assertTrue(score >= 0.9 && score <= 0.97, "Score " + score);
        helper.assertTrue(data.named().equals(Optional.of(GRAVEMAKER)), "Named");
        helper.assertTrue(
                data.effects().equals(List.of(new RolledEffect(GRAVEMAKER, 0.15))),
                "Effects " + data.effects());
        helper.assertTrue(
                hammer.getHoverName()
                        .equals(Component.translatable("named.slop_weapons.gravemaker")),
                "Name " + hammer.getHoverName());
        String lines =
                hammer.getTooltipLines(
                                Item.TooltipContext.of(helper.getLevel()), null, TooltipFlag.NORMAL)
                        .toString();
        for (String part :
                List.of(
                        "named.slop_weapons.gravemaker.lore",
                        "effect.slop_weapons.gravemaker",
                        "trigger.slop_weapons.every_n_hits.same_enemy",
                        "action.slop_weapons.if_boss")) {
            helper.assertTrue(lines.contains(part), part + " is missing: " + lines);
        }

        helper.assertTrue(
                request(helper, Optional.of(id("hammer")), GRAVEMAKER).size() == 1, "Its type");
        helper.assertTrue(
                request(helper, Optional.of(id("sword")), GRAVEMAKER).isEmpty(), "No sword");
        helper.assertTrue(request(helper, Optional.empty(), id("nothing")).isEmpty(), "Unknown");

        helper.getLevel()
                .getServer()
                .getCommands()
                .performPrefixedCommand(
                        player.createCommandSourceStack().withPermission(2),
                        "slopweapons named slop_weapons:gravemaker");
        helper.assertTrue(
                player.getInventory().items.stream()
                        .anyMatch(stack ->
                                Weapons.data(stack).named().equals(Optional.of(GRAVEMAKER))),
                "Not given by command");
        done(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void itsPartsAreFixedButItTakesGems(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        ItemStack hammer = request(helper, Optional.empty(), GRAVEMAKER).getFirst();
        ItemStack bones = new ItemStack(Items.BONE, 16);
        var refusal = BenchPresses.swap(registries, hammer, bones, id("short_haft"));
        helper.assertTrue(
                refusal.toString().contains("workbench.slop_weapons.named"), "" + refusal);
        helper.assertTrue(bones.getCount() == 16, "Paid anyway");

        var gem = new ItemStack(GemItem.ITEM);
        gem.set(GemItem.GEM, id("blood_debt"));
        var set = Rework.setGem(registries, hammer, gem, 0);
        helper.assertTrue(set.isEmpty(), "" + set);
        helper.assertTrue(Weapons.data(hammer).gems().equals(List.of(id("blood_debt"))), "Gem");
        helper.assertTrue(Weapons.data(hammer).named().isPresent(), "Still named");
        helper.assertTrue(
                registries
                        .lookupOrThrow(WeaponRegistries.EFFECTS)
                        .listElements()
                        .filter(h -> h.key().location().equals(GRAVEMAKER))
                        .allMatch(h -> h.value().value().orElseThrow().weight() == 0),
                "Its effect must never be rolled");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void theFifthHitPinsAndAnotherEnemyStartsOver(GameTestHelper helper) {
        ServerPlayer player = player(helper, gravemaker(helper));
        Mob husk = mob(helper);
        Mob other = mob(helper);
        double speed = husk.getAttributeValue(Attributes.MOVEMENT_SPEED);
        // Four on the first, one on the other, then the first from the start again.
        Mob[] order = {husk, husk, husk, husk, other, husk, husk, husk, husk, husk};
        for (int i = 0; i < order.length; i++) {
            Mob target = order[i];
            boolean last = i == order.length - 1;
            helper.runAfterDelay(
                    i + 1,
                    () -> {
                        near(
                                helper,
                                speed,
                                husk.getAttributeValue(Attributes.MOVEMENT_SPEED),
                                "Too early");
                        hit(player, target);
                        if (last) {
                            near(
                                    helper,
                                    0,
                                    husk.getAttributeValue(Attributes.MOVEMENT_SPEED),
                                    "Pinned");
                            near(
                                    helper,
                                    speed,
                                    other.getAttributeValue(Attributes.MOVEMENT_SPEED),
                                    "Only it");
                        }
                    });
        }
        double x = husk.getX();
        helper.runAfterDelay(15, () -> husk.setDeltaMovement(0.5, 0.4, 0));
        helper.runAfterDelay(
                30,
                () -> {
                    near(helper, x, husk.getX(), "Held");
                    near(helper, 1, husk.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), "Kb");
                });
        helper.runAfterDelay(
                60,
                () -> {
                    near(helper, speed, husk.getAttributeValue(Attributes.MOVEMENT_SPEED), "Free");
                    near(helper, 0, husk.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), "Kb");
                    done(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void othersInTheSameSwingKeepTheCount(GameTestHelper helper) {
        ServerPlayer player = player(helper, gravemaker(helper));
        Mob husk = mob(helper);
        Mob other = mob(helper);
        double speed = husk.getAttributeValue(Attributes.MOVEMENT_SPEED);
        helper.runAfterDelay(1, () -> hit(player, husk));
        // Every further swing catches both, the other one now first and now last.
        for (int i = 2; i <= 5; i++) {
            boolean first = i % 2 == 0;
            helper.runAfterDelay(
                    i,
                    () -> {
                        near(
                                helper,
                                speed,
                                husk.getAttributeValue(Attributes.MOVEMENT_SPEED),
                                "Too early");
                        hit(player, first ? other : husk);
                        hit(player, first ? husk : other);
                        // Twice in one swing is once.
                        hit(player, husk);
                    });
        }
        helper.runAfterDelay(
                6,
                () -> {
                    near(helper, 0, husk.getAttributeValue(Attributes.MOVEMENT_SPEED), "Pinned");
                    near(helper, speed, other.getAttributeValue(Attributes.MOVEMENT_SPEED), "Free");
                    done(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void aBossTakesMoreAndIsNotPinned(GameTestHelper helper) {
        ServerPlayer player = player(helper, gravemaker(helper));
        Mob boss = mob(helper);
        boss.addTag("boss");
        double speed = boss.getAttributeValue(Attributes.MOVEMENT_SPEED);
        float health = boss.getHealth();
        for (int i = 1; i <= 5; i++) {
            helper.runAfterDelay(i, () -> hit(player, boss));
        }
        helper.runAfterDelay(
                6,
                () -> {
                    // The reported hits did 10; only the extra is real here.
                    near(helper, health - 3, boss.getHealth(), "30% of the hit");
                    near(helper, speed, boss.getAttributeValue(Attributes.MOVEMENT_SPEED), "Free");
                    done(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void realHitsCountAndSwallowedOnesDont(GameTestHelper helper) {
        ServerPlayer player = player(helper, gravemaker(helper));
        Mob husk = mob(helper);
        double speed = husk.getAttributeValue(Attributes.MOVEMENT_SPEED);
        // Resistance V takes the whole hit.
        husk.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 200, 4));
        for (int i = 0; i < 5; i++) {
            attack(player, husk);
        }
        near(helper, speed, husk.getAttributeValue(Attributes.MOVEMENT_SPEED), "Nothing landed");
        husk.removeAllEffects();
        // All in one tick, so each needs its own.
        for (int i = 1; i <= 5; i++) {
            helper.runAfterDelay(i, () -> attack(player, husk));
        }
        helper.runAfterDelay(
                6,
                () -> {
                    near(helper, 0, husk.getAttributeValue(Attributes.MOVEMENT_SPEED), "Pinned");
                    done(helper, player);
                });
    }

    private static void attack(ServerPlayer player, Mob target) {
        for (int i = 0; i < 40; i++) {
            player.doTick();
        }
        target.invulnerableTime = 0;
        player.attack(target);
    }

    private static List<ItemStack> request(
            GameTestHelper helper, Optional<ResourceLocation> type, ResourceLocation named) {
        return LootRequests.create(
                new LootRequest(new ScoreRange(0, 115), type, Optional.empty(), Optional.of(named)),
                helper.getLevel(),
                null,
                helper.getLevel().getRandom());
    }

    private static ItemStack gravemaker(GameTestHelper helper) {
        return request(helper, Optional.empty(), GRAVEMAKER).getFirst();
    }

    @SuppressWarnings("removal")
    private static ServerPlayer player(GameTestHelper helper, ItemStack held) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.getInventory().selected = 0;
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        player.doTick();
        player.doTick();
        return player;
    }

    private static void done(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
        helper.succeed();
    }

    /** One that lives through the hammer. */
    private static Mob mob(GameTestHelper helper) {
        Mob mob = helper.spawnWithNoFreeWill(EntityType.HUSK, 1, 2, 1);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        mob.setHealth(1000);
        return mob;
    }

    /** As the combat engine reports a light hit. */
    private static void hit(ServerPlayer player, Mob target) {
        CombatSignals.HIT.invoker().onHit(player, target, 10, false, 0);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_weapons", path);
    }

    private static void near(GameTestHelper helper, double want, double got, String what) {
        helper.assertTrue(
                Math.abs(want - got) < CLOSE, what + ": expected " + want + ", got " + got);
    }
}
