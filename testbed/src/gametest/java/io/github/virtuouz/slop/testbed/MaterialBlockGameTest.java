package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.impl.shell.Fit;
import io.github.virtuouz.slop.armor.impl.shell.Shells;
import io.github.virtuouz.slop.combat.api.DualWielding;
import io.github.virtuouz.slop.combat.api.Stamina;
import io.github.virtuouz.slop.combat.impl.Blocks;
import io.github.virtuouz.slop.core.api.gear.MaterialFamily;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.data.Base;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;

/** Blocks with weapons of bone: better than with metal, but two of them are no better than one. */
public final class MaterialBlockGameTest implements FabricGameTest {
    private static final List<Item> NOTHING = List.of(Items.AIR, Items.AIR, Items.AIR, Items.AIR);

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void metal(GameTestHelper helper) {
        check(helper, NOTHING, "iron", null, 0, 4, 11);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void bone(GameTestHelper helper) {
        check(helper, NOTHING, "bone", null, 2, 3.2, 11.8 * 0.75);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void twoOfBoneBlockLikeOne(GameTestHelper helper) {
        // A pair lets 60% through.
        check(helper, NOTHING, "bone", "bone", 2, 4.8, 10.2 * 0.75);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void oneOfBoneInAPairCountsHalf(GameTestHelper helper) {
        check(helper, NOTHING, "iron", "bone", 0, 5.4, 9.6 * 0.875);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void withHeavyArmorItStaysBelowTheMost(GameTestHelper helper) {
        check(helper, Wearer.HEAVY, "bone", null, 17, 2.4, 12.6 * 0.6);
    }

    /** What a boss's weapon rolled on its block comes on top, up to the same limits. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aFindThatBlocksWell(GameTestHelper helper) {
        double leak = 4 * 0.8 / 1.5;
        check(helper, NOTHING, rolled(helper, "bone", 1.5), null, 2, leak, (15 - leak) * 0.5);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void theBestBlockWithHeavyArmorStopsAtTheLimits(GameTestHelper helper) {
        check(helper, Wearer.HEAVY, rolled(helper, "bone", 1.5), null, 17, 2, 13 * 0.5);
    }

    /** The whole block as a number, and nothing about what is usual. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aFindSaysHowMuchItBlocks(GameTestHelper helper) {
        String lines =
                rolled(helper, "bone", 1.5)
                        .getTooltipLines(
                                Item.TooltipContext.of(helper.getLevel()), null, TooltipFlag.NORMAL)
                        .toString();
        helper.assertTrue(
                lines.contains("base.block") && lines.contains("7.9") && !lines.contains("%"),
                lines);
        helper.succeed();
    }

    private static ItemStack rolled(GameTestHelper helper, String material, double block) {
        ItemStack stack = sword(helper, material);
        stack.set(
                WeaponComponent.TYPE,
                WeaponComponent.of(Weapons.data(stack).withBase(new Base(1, 1, 1, 1, block))));
        Weapons.refresh(stack, helper.getLevel().registryAccess());
        return stack;
    }

    /** Mail is medium, so only the material counts: 3% less on each piece, added up. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void armorOfBoneBlocksBetter(GameTestHelper helper) {
        List<ItemStack> mail =
                Shells.PIECES.stream()
                        .map(piece ->
                                Shells.create(
                                        helper.getLevel().registryAccess(),
                                        piece,
                                        new Fit.Parts(SlopArmor.id("mail"), MaterialFamily.BONE),
                                        Optional.empty(),
                                        3))
                        .toList();
        checkWorn(helper, mail, sword(helper, "iron"), null, 20, 4 * 0.88, (15 - 4 * 0.88) * 0.88);
    }

    private static void check(
            GameTestHelper helper,
            List<Item> worn,
            String main,
            String off,
            double armor,
            double leak,
            double cost) {
        check(helper, worn, sword(helper, main), off, armor, leak, cost);
    }

    /**
     * @param leak what the block lets through of a hit of 10, before armor
     * @param cost in stamina
     */
    private static void check(
            GameTestHelper helper,
            List<Item> worn,
            ItemStack main,
            String off,
            double armor,
            double leak,
            double cost) {
        checkWorn(helper, worn.stream().map(ItemStack::new).toList(), main, off, armor, leak, cost);
    }

    /**
     * @param leak what the block lets through of a hit of 10, before armor
     * @param cost in stamina
     */
    private static void checkWorn(
            GameTestHelper helper,
            List<ItemStack> worn,
            ItemStack main,
            String off,
            double armor,
            double leak,
            double cost) {
        Wearer wearer = Wearer.join(helper, NOTHING);
        wearer.wearStacks(worn);
        ServerPlayer player = wearer.player();
        player.setItemSlot(EquipmentSlot.MAINHAND, main);
        if (off != null) {
            player.setItemSlot(EquipmentSlot.OFFHAND, sword(helper, off));
        }
        player.doTick();
        Mob husk = helper.spawnWithNoFreeWill(EntityType.HUSK, Wearer.SPOT.add(0, 0, 2));
        husk.setNoAi(true);
        helper.runAfterDelay(
                Wearer.SAFE,
                () -> {
                    helper.assertTrue(
                            DualWielding.of(player).isPresent() == (off != null), "A pair?");
                    near(helper, player.getAttributeValue(Attributes.ARMOR), armor, "Armor");
                    helper.assertTrue(Blocks.raise(player, 1), "Block refused");
                });
        helper.runAfterDelay(
                Wearer.SAFE + 10,
                () -> {
                    var hit = player.damageSources().mobAttack(husk);
                    player.setHealth(player.getMaxHealth());
                    player.invulnerableTime = 0;
                    player.hurt(hit, 10);
                    near(
                            helper,
                            player.getMaxHealth() - player.getHealth(),
                            CombatRules.getDamageAfterAbsorb(
                                    player,
                                    (float) leak,
                                    hit,
                                    player.getArmorValue(),
                                    (float) player.getAttributeValue(Attributes.ARMOR_TOUGHNESS)),
                            "Through the block");
                    near(helper, Stamina.get(player), 100 - cost, "Stamina");
                    wearer.leave();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theTooltipSpeaksOfBlocks(GameTestHelper helper) {
        String lines =
                sword(helper, "bone")
                        .getTooltipLines(
                                Item.TooltipContext.of(helper.getLevel()), null, TooltipFlag.NORMAL)
                        .toString();
        // As much as the hit of 10 in the tests above: 3.2 come through, for less stamina.
        for (String part : List.of("base.block", "6.8", "8.9")) {
            helper.assertTrue(lines.contains(part), "No " + part + " in " + lines);
        }
        helper.succeed();
    }

    private static ItemStack sword(GameTestHelper helper, String material) {
        ItemStack stack = new ItemStack(WeaponItems.SWORD);
        stack.set(
                WeaponComponent.TYPE,
                WeaponComponent.of(
                        new WeaponData(
                                0.5,
                                Optional.empty(),
                                Optional.of(id(material)),
                                Optional.of(id("straight_blade")),
                                Optional.of(id("short_grip")),
                                List.of(),
                                List.of(),
                                Optional.empty(),
                                1)));
        Weapons.refresh(stack, helper.getLevel().registryAccess());
        return stack;
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_weapons", path);
    }

    private static void near(GameTestHelper helper, double found, double wanted, String what) {
        helper.assertTrue(
                Math.abs(found - wanted) < 0.01, what + ": " + found + " instead of " + wanted);
    }
}
