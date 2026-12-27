package io.github.virtuouz.slop.combat.test;

import io.github.virtuouz.slop.combat.api.Moveset;
import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.impl.data.CombatData;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.RegistrySynchronization;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;

/**
 * The data pack in these tests replaces the golden sword's moveset, switches the golden axe off and
 * has one broken and one unbalanced moveset.
 */
public final class MovesetGameTest implements FabricGameTest {
    private static String moveset(GameTestHelper helper, ItemStack stack) {
        return Movesets.of(helper.getLevel().registryAccess(), stack)
                .map(found -> found.id().toString())
                .orElse("vanilla");
    }

    private static void expect(GameTestHelper helper, String moveset, Item... items) {
        for (Item item : items) {
            String found = moveset(helper, new ItemStack(item));
            helper.assertTrue(found.equals(moveset), item + ": " + found + ", not " + moveset);
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void vanillaWeaponsGetTheirMovesets(GameTestHelper helper) {
        expect(
                helper,
                "slop_combat:sword",
                Items.WOODEN_SWORD,
                Items.STONE_SWORD,
                Items.IRON_SWORD,
                Items.DIAMOND_SWORD,
                Items.NETHERITE_SWORD);
        expect(
                helper,
                "slop_combat:axe",
                Items.WOODEN_AXE,
                Items.STONE_AXE,
                Items.IRON_AXE,
                Items.DIAMOND_AXE,
                Items.NETHERITE_AXE,
                // Slow and strong, so guessed as an axe.
                Items.MACE);
        expect(
                helper,
                "vanilla",
                Items.DIAMOND_PICKAXE,
                Items.IRON_SHOVEL,
                Items.NETHERITE_HOE,
                Items.STICK,
                Items.BOW,
                Items.AIR);
        helper.succeed();
    }

    /** The pack's files are all there is of the glaive: no code knows it. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aPackAddsAKindOfWeapon(GameTestHelper helper) {
        expect(helper, "slop_combat_test:glaive", Items.GOLDEN_SHOVEL);
        Moveset glaive =
                Movesets.of(helper.getLevel().registryAccess(), new ItemStack(Items.GOLDEN_SHOVEL))
                        .orElseThrow()
                        .moveset();
        helper.assertTrue(glaive.twoHanded(), "it takes both hands");
        helper.assertTrue(glaive.light().size() == 2, "a combo of two");
        helper.assertTrue(glaive.heavy().isPresent(), "and a heavy attack");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void unknownWeaponsAreGuessed(GameTestHelper helper) {
        // Vanilla adds these to a player's 1 damage and 4 attack speed.
        guess(helper, "slop_combat:axe", 8, -3.1);
        guess(helper, "slop_combat:dagger", 3, -1.8);
        guess(helper, "slop_combat:sword", 5, -2.4);
        guess(helper, "vanilla", 0, -1);
        helper.succeed();
    }

    private static void guess(GameTestHelper helper, String moveset, double damage, double speed) {
        ItemStack stick = new ItemStack(Items.STICK);
        stick.set(
                DataComponents.ATTRIBUTE_MODIFIERS,
                ItemAttributeModifiers.builder()
                        .add(
                                Attributes.ATTACK_DAMAGE,
                                new AttributeModifier(
                                        Item.BASE_ATTACK_DAMAGE_ID,
                                        damage,
                                        AttributeModifier.Operation.ADD_VALUE),
                                EquipmentSlotGroup.MAINHAND)
                        .add(
                                Attributes.ATTACK_SPEED,
                                new AttributeModifier(
                                        Item.BASE_ATTACK_SPEED_ID,
                                        speed,
                                        AttributeModifier.Operation.ADD_VALUE),
                                EquipmentSlotGroup.MAINHAND)
                        .build());
        String found = moveset(helper, stick);
        helper.assertTrue(found.equals(moveset), damage + "/" + speed + " gave " + found);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aDataPackReplacesAndSwitchesOff(GameTestHelper helper) {
        expect(helper, "slop_combat_test:unbalanced", Items.GOLDEN_SWORD);
        expect(helper, "vanilla", Items.GOLDEN_AXE);
        helper.succeed();
    }

    /** Raising it to throw would clash with blocking. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void theTridentStaysVanilla(GameTestHelper helper) {
        expect(helper, "vanilla", Items.TRIDENT);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void brokenAndUnbalancedFilesAreReportedByName(GameTestHelper helper) {
        List<String> problems = CombatData.problems(helper.getLevel().registryAccess());
        helper.assertTrue(problems.size() == 3, "Problems: " + problems);
        String broken = "data/slop_combat_test/slop_combat/moveset/broken.json is skipped: light";
        String unbalanced = "moveset/unbalanced.json: the light combo isn't balanced";
        helper.assertTrue(
                problems.stream().anyMatch(p -> p.startsWith(broken)), "Problems: " + problems);
        helper.assertTrue(
                problems.stream().anyMatch(p -> p.contains(unbalanced)), "Problems: " + problems);
        String missing =
                "data/slop_combat_test/slop_combat/moveset/keys_missing.json: moves: there is no"
                        + " move slop_combat_test:nowhere. It swings as without them";
        helper.assertTrue(problems.contains(missing), "Problems: " + problems);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void playersAreSentTheServersEntries(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        Map<ResourceKey<?>, List<RegistrySynchronization.PackedRegistryEntry>> sent =
                new java.util.HashMap<>();
        RegistrySynchronization.packRegistries(
                registries.createSerializationContext(NbtOps.INSTANCE),
                registries,
                Set.of(),
                sent::put);
        Set<ResourceLocation> movesets =
                sent.getOrDefault(CombatData.MOVESETS, List.of()).stream()
                        .filter(entry -> entry.data().isPresent())
                        .map(RegistrySynchronization.PackedRegistryEntry::id)
                        .collect(Collectors.toSet());
        helper.assertTrue(
                movesets.contains(ResourceLocation.parse("slop_combat:hammer")),
                "Sent: " + movesets);
        helper.assertTrue(sent.containsKey(CombatData.WEAPONS), "No weapon entries sent");
        helper.succeed();
    }
}
