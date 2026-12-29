package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.armor.impl.ArmorBase;
import io.github.virtuouz.slop.armor.impl.shell.Fit;
import io.github.virtuouz.slop.armor.impl.shell.ShellArmor;
import io.github.virtuouz.slop.armor.impl.shell.Shells;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.gear.Volley;
import io.github.virtuouz.slop.core.impl.trait.Metals;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.phys.Vec3;

/** Cobalt and bloodiron with the weapons, the armor and the combat engine. */
public final class NewMetalsGameTest implements FabricGameTest {
    private static final List<String> METALS = List.of("cobalt", "bloodiron");

    /** Gains begin this many ticks after a weapon is taken up. */
    private static final int READY = 65;

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_metals", path);
    }

    private static ItemStack made(GameTestHelper helper, String recipe) {
        RecipeHolder<?> found =
                helper.getLevel()
                        .getRecipeManager()
                        .byKey(id(recipe))
                        .orElseThrow(() -> new IllegalStateException("No recipe " + recipe));
        return found.value().getResultItem(helper.getLevel().registryAccess()).copy();
    }

    /** The recipes write its numbers out, so they have to be what the armor itself would make. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void craftedArmorIsAsStrongAsDiamond(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        for (String metal : METALS) {
            for (String cut : List.of("plate", "mail", "wrap")) {
                for (ShellArmor piece : Shells.PIECES) {
                    String name = metal + "_" + cut + "_" + piece.getType().getName();
                    ItemStack crafted = made(helper, name);
                    ItemStack wanted =
                            Shells.create(
                                    registries,
                                    piece,
                                    new Fit.Parts(
                                            ResourceLocation.fromNamespaceAndPath(
                                                    "slop_armor", cut),
                                            id(metal)),
                                    Optional.empty(),
                                    ArmorBase.DIAMOND);
                    helper.assertValueEqual(
                            crafted.getComponents(), wanted.getComponents(), "parts of " + name);
                    helper.assertValueEqual(
                            Metals.of(crafted, registries), Map.of(id(metal), 1.0), name);
                }
            }
        }
        helper.succeed();
    }

    private static ItemStack bow(GameTestHelper helper, String metal, String kind) {
        return MetalsTogetherGameTest.string(
                helper, metal, made(helper, "shaping/" + metal + "_" + kind + "_limbs"));
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void weaponsAreWhollyOfTheirMetal(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        for (String metal : METALS) {
            for (String kind : List.of("short", "long")) {
                ItemStack bow = bow(helper, metal, kind);
                double share = Metals.of(bow, registries).getOrDefault(id(metal), 0.0);
                helper.assertTrue(Math.abs(share - 1) < 1e-6, metal + " bow has " + share);
            }
            for (String blade : List.of("straight_blade", "shiv_blade", "maul_head", "coulter")) {
                helper.assertFalse(made(helper, "shaping/" + metal + "_" + blade).isEmpty(), blade);
            }
            for (String tool : List.of("pickaxe", "axe", "shovel", "hoe", "sword")) {
                helper.assertValueEqual(
                        Metals.of(made(helper, metal + "_" + tool), registries),
                        Map.of(id(metal), 1.0),
                        metal + " " + tool);
            }
        }
        helper.succeed();
    }

    /** They are where diamond armor is, never where iron or netherite armor is. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void lootHasTheirArmorOnlyAtTheLevelOfDiamond(GameTestHelper helper) {
        var level = helper.getLevel();
        for (double strength : new double[] {ArmorBase.IRON, 2, ArmorBase.NETHERITE}) {
            Set<ResourceLocation> found = new HashSet<>();
            for (int i = 0; i < 600; i++) {
                ItemStack stack = new ItemStack(Shells.CHESTPLATE);
                Shells.make(stack, strength);
                Shells.find(stack, level.registryAccess(), level.random);
                ShellArmor.fit(stack).parts().map(Fit.Parts::material).ifPresent(found::add);
            }
            for (String metal : METALS) {
                helper.assertValueEqual(
                        found.contains(id(metal)), strength == 2, metal + " at level " + strength);
            }
        }
        helper.succeed();
    }

    /** The damage that each arrow of one release would do, where a plain one does 1. */
    private static double shoot(ServerPlayer player, Mob enemy, int arrows) {
        ItemStack bow = player.getMainHandItem();
        Volley volley = new Volley(player, bow, false);
        double damage = 0;
        for (int i = 0; i < arrows; i++) {
            Arrow arrow = new Arrow(EntityType.ARROW, player.level());
            arrow.setOwner(player);
            arrow.setBaseDamage(1);
            volley.attach(arrow);
            damage = arrow.getBaseDamage();
            if (enemy != null) {
                Volley.hit(arrow, enemy, 1);
            }
        }
        return damage;
    }

    private static void near(GameTestHelper helper, double is, double wanted, String what) {
        helper.assertTrue(Math.abs(is - wanted) < 1e-3, what + ": " + is + ", not " + wanted);
    }

    private static void leave(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aCobaltBowShootsHarderAfterARoll(GameTestHelper helper) {
        ServerPlayer player = Wearer.join(helper, Wearer.LIGHT).player();
        Mob enemy = helper.spawnWithNoFreeWill(EntityType.COW, 1, 2, 1);
        player.setItemInHand(InteractionHand.MAIN_HAND, bow(helper, "cobalt", "short"));
        helper.runAfterDelay(
                READY,
                () -> {
                    near(helper, shoot(player, null, 1), 0.9, "without a roll");
                    CombatSignals.ROLL
                            .invoker()
                            .onRoll(player, player.position(), new Vec3(1, 0, 0));
                    near(helper, shoot(player, null, 1), 1.4, "after a roll");
                    near(helper, shoot(player, enemy, 3), 1.4, "a miss spends nothing");
                    near(helper, shoot(player, enemy, 1), 0.9, "after the hit");
                    leave(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aVolleyOfBloodironIsOneHitOfTheRow(GameTestHelper helper) {
        ServerPlayer player = Wearer.join(helper, Wearer.LIGHT).player();
        Mob enemy = helper.spawnWithNoFreeWill(EntityType.COW, 1, 2, 1);
        player.setItemInHand(InteractionHand.MAIN_HAND, bow(helper, "bloodiron", "short"));
        double step = 0.35 / 8;
        helper.runAfterDelay(
                READY,
                () -> {
                    near(helper, shoot(player, enemy, 3), 0.9, "the first");
                    near(helper, shoot(player, enemy, 3), 0.9 + step, "the second");
                    near(helper, shoot(player, null, 1), 0.9 + 2 * step, "the third");
                    leave(helper, player);
                });
    }

    /** An arrow in the air gives nothing to a weapon that is taken up meanwhile. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void anArrowFeedsOnlyTheBowItCameFrom(GameTestHelper helper) {
        ServerPlayer player = Wearer.join(helper, Wearer.LIGHT).player();
        Mob enemy = helper.spawnWithNoFreeWill(EntityType.COW, 1, 2, 1);
        ItemStack sword = made(helper, "bloodiron_sword");
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        helper.runAfterDelay(
                READY,
                () -> {
                    Arrow arrow = new Arrow(EntityType.ARROW, player.level());
                    arrow.setOwner(player);
                    arrow.setBaseDamage(1);
                    new Volley(player, new ItemStack(Items.BOW), false).attach(arrow);
                    near(helper, arrow.getBaseDamage(), 1, "a bow that isn't in the hand");
                    Volley.hit(arrow, enemy, 1);
                    // The sword would strike with 0.9 and nothing more, as would its own volley.
                    near(helper, shoot(player, null, 1), 0.9, "the sword's row");
                    helper.assertFalse(sword.has(DataComponents.CUSTOM_DATA), "Something is saved");
                    leave(helper, player);
                });
    }
}
