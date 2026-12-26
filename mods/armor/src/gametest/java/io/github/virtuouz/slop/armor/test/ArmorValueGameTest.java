package io.github.virtuouz.slop.armor.test;

import static io.github.virtuouz.slop.armor.test.TestArmor.NETHERITE;
import static io.github.virtuouz.slop.armor.test.TestArmor.SLOTS;
import static io.github.virtuouz.slop.armor.test.TestArmor.near;
import static io.github.virtuouz.slop.armor.test.TestArmor.rolled;
import static io.github.virtuouz.slop.armor.test.TestArmor.withPlayer;

import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.impl.Armor;
import io.github.virtuouz.slop.armor.impl.ArmorBase;
import io.github.virtuouz.slop.armor.impl.ArmorRoll;
import io.github.virtuouz.slop.armor.impl.FoundBase;
import io.github.virtuouz.slop.core.api.gear.GearSource;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;

/** What new finds and old armor let through. */
public final class ArmorValueGameTest implements FabricGameTest {
    private static final double[] HITS = {10, 20, 40, 60};

    // Damage taken by a full set of tier III, IV and V from each of these hits.
    private static final double[][] TAKEN = {
        {2.8, 7.2, 20.8, 40.8}, {2.0, 5.6, 17.6, 36.0}, {2.0, 4.0, 14.4, 31.2}
    };

    /** The README table. Use the same raw melee hits on every suit, independent of difficulty. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void damageAtTheEndsOfTheFoundRange(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        double[] factors = {
            1,
            FoundBase.of(registries, GearSource.CHEST).min(),
            FoundBase.of(registries, GearSource.BOSS).max()
        };
        // Normal difficulty. Mob Affixes sets a Netherite boss's melee damage in Tiers.
        int[] hits = {3, 7, 12, 30, 30, 30};
        double[][] expected = {
            {0.67, 0.79, 0.60},
            {1.79, 2.08, 1.40},
            {3.55, 4.05, 2.40},
            {13.20, 14.49, 7.99},
            {4.75, 5.22, 2.88},
            {1.90, 2.09, 1.15}
        };
        withPlayer(
                helper,
                player -> {
                    StringBuilder table = new StringBuilder("Netherite damage taken");
                    for (int row = 0; row < hits.length; row++) {
                        table.append("\n| ").append(hits[row]).append(" |");
                        if (row == 5) {
                            // Resistance III from a Potion of the Turtle Master.
                            player.addEffect(
                                    new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 400, 2));
                        }
                        for (int column = 0; column < factors.length; column++) {
                            double factor = factors[column];
                            for (int i = 0; i < 4; i++) {
                                ItemStack piece = new ItemStack(NETHERITE.get(i));
                                if (factor != 1) {
                                    new ArmorRoll(
                                                    Optional.empty(),
                                                    Optional.of(SlopArmor.id("common")),
                                                    List.of(),
                                                    List.of(),
                                                    Optional.of(
                                                            ArmorBase.of(
                                                                    ArmorBase.NETHERITE, factor)))
                                            .write(piece);
                                }
                                if (row >= 4) {
                                    piece.enchant(
                                            registries
                                                    .lookupOrThrow(Registries.ENCHANTMENT)
                                                    .getOrThrow(Enchantments.PROTECTION),
                                            4);
                                }
                                player.setItemSlot(SLOTS.get(i), piece);
                            }
                            player.doTick();
                            near(
                                    helper,
                                    player.getAttributeValue(Attributes.ARMOR),
                                    20 + 40 * (factor - 1),
                                    "Armor");
                            near(
                                    helper,
                                    player.getAttributeValue(Attributes.ARMOR_TOUGHNESS),
                                    12 * factor,
                                    "Toughness");
                            player.setHealth(20);
                            player.invulnerableTime = 0;
                            player.hurt(helper.getLevel().damageSources().cactus(), hits[row]);
                            double taken = 20 - player.getHealth();
                            table.append(String.format(Locale.ROOT, " %.2f |", taken));
                            near(helper, taken, expected[row][column], hits[row] + " at " + factor);
                        }
                    }
                    SlopArmor.LOGGER.info(table.toString());
                });
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void damageTakenByFullSets(GameTestHelper helper) {
        withPlayer(
                helper,
                player -> {
                    player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
                    StringBuilder table = new StringBuilder("Damage taken:");
                    for (boolean enchanted : new boolean[] {false, true}) {
                        for (int tier = 3; tier <= 5; tier++) {
                            wear(helper, player, tier, enchanted);
                            near(
                                    helper,
                                    player.getAttributeValue(Attributes.ARMOR),
                                    20 + 2 * (tier - 3),
                                    "Armor of tier " + tier);
                            near(
                                    helper,
                                    player.getAttributeValue(Attributes.ARMOR_TOUGHNESS),
                                    12,
                                    "Toughness of tier " + tier);
                            table.append("\n  tier ").append(tier);
                            table.append(enchanted ? " with Protection IV:" : ":");
                            for (int i = 0; i < HITS.length; i++) {
                                player.setHealth(1000);
                                player.invulnerableTime = 0;
                                player.hurt(
                                        helper.getLevel().damageSources().cactus(),
                                        (float) HITS[i]);
                                double taken = 1000 - player.getHealth();
                                table.append(String.format(" %.0f: %.2f", HITS[i], taken));
                                near(
                                        helper,
                                        taken,
                                        TAKEN[tier - 3][i] * (enchanted ? 0.36 : 1),
                                        "Tier " + tier + ", hit of " + HITS[i]);
                            }
                        }
                    }
                    SlopArmor.LOGGER.info(table.toString());
                });
        helper.succeed();
    }

    private static void wear(
            GameTestHelper helper, ServerPlayer player, int tier, boolean enchanted) {
        for (int i = 0; i < 4; i++) {
            ItemStack piece =
                    tier == 3
                            ? new ItemStack(NETHERITE.get(i))
                            : rolled(NETHERITE.get(i), "{tier:" + tier + "}");
            helper.assertTrue(Armor.tier(piece) == tier, "Tier " + Armor.tier(piece));
            if (enchanted) {
                piece.enchant(
                        helper.getLevel()
                                .registryAccess()
                                .lookupOrThrow(Registries.ENCHANTMENT)
                                .getOrThrow(Enchantments.PROTECTION),
                        4);
            }
            player.setItemSlot(SLOTS.get(i), piece);
        }
        player.doTick();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void onlyArmorIsArmorAndHasItsTier(GameTestHelper helper) {
        for (var item :
                List.of(
                        Items.ELYTRA,
                        Items.CARVED_PUMPKIN,
                        Items.ZOMBIE_HEAD,
                        Items.DIAMOND_HORSE_ARMOR,
                        Items.WOLF_ARMOR,
                        Items.SHIELD,
                        Items.DIAMOND_SWORD,
                        Items.AIR)) {
            helper.assertTrue(Armor.tier(new ItemStack(item)) == 0, "Is armor: " + item);
        }
        for (var item :
                List.of(
                        Items.LEATHER_BOOTS,
                        Items.GOLDEN_HELMET,
                        Items.CHAINMAIL_LEGGINGS,
                        Items.IRON_CHESTPLATE,
                        Items.TURTLE_HELMET)) {
            helper.assertTrue(Armor.tier(new ItemStack(item)) == 1, "Not tier I: " + item);
        }
        for (var item :
                List.of(
                        Items.DIAMOND_HELMET,
                        Items.DIAMOND_CHESTPLATE,
                        Items.DIAMOND_LEGGINGS,
                        Items.DIAMOND_BOOTS)) {
            helper.assertTrue(Armor.tier(new ItemStack(item)) == 2, "Not tier II: " + item);
        }
        for (var item : NETHERITE) {
            helper.assertTrue(Armor.tier(new ItemStack(item)) == 3, "Not tier III: " + item);
        }
        helper.assertTrue(Armor.tier(new ItemStack(TestArmor.shell)) == 3, "The other mod's");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void swappingEveryTickLeavesNothingBehind(GameTestHelper helper) {
        withPlayer(
                helper,
                player -> {
                    ItemStack five =
                            rolled(
                                    Items.NETHERITE_CHESTPLATE,
                                    "{tier:5,effects:[{id:'slop_armor:rib_burst',share:0.04d}]}");
                    helper.assertTrue(
                            five.get(DataComponents.ATTRIBUTE_MODIFIERS)
                                    == new ItemStack(Items.NETHERITE_CHESTPLATE)
                                            .get(DataComponents.ATTRIBUTE_MODIFIERS),
                            "The item's own modifiers changed");
                    ItemStack four = rolled(Items.NETHERITE_CHESTPLATE, "{tier:4}");
                    ItemStack elytra = new ItemStack(Items.ELYTRA);
                    List<ItemStack> worn = List.of(five, four, elytra, ItemStack.EMPTY);
                    double[] armor = {8 + 1 - 0.2, 8.5, 0, 0};
                    for (int i = 0; i < 40; i++) {
                        player.setItemSlot(EquipmentSlot.CHEST, worn.get(i % 4));
                        player.doTick();
                        near(
                                helper,
                                player.getAttributeValue(Attributes.ARMOR),
                                armor[i % 4],
                                "Swap " + i);
                    }
                    // It only counts where it belongs.
                    player.setItemSlot(EquipmentSlot.MAINHAND, five);
                    player.doTick();
                    near(helper, player.getAttributeValue(Attributes.ARMOR), 0, "In the hand");
                });
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void anyoneWearsIt(GameTestHelper helper) {
        var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 2, 1));
        var husk = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(5, 2, 1));
        zombie.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS));
        husk.setItemSlot(EquipmentSlot.FEET, rolled(Items.NETHERITE_BOOTS, "{tier:5}"));
        // A dispenser puts it on an armor stand.
        LivingEntity stand = helper.spawn(EntityType.ARMOR_STAND, new BlockPos(5, 2, 5));
        BlockPos dispenser = new BlockPos(4, 2, 5);
        helper.setBlock(
                dispenser,
                Blocks.DISPENSER
                        .defaultBlockState()
                        .setValue(DispenserBlock.FACING, Direction.EAST));
        ItemStack boots = rolled(Items.NETHERITE_BOOTS, "{tier:4}");
        helper.<DispenserBlockEntity>getBlockEntity(dispenser).setItem(0, boots.copy());
        BlockPos at = helper.absolutePos(dispenser);
        helper.getLevel()
                .getBlockState(at)
                .tick(helper.getLevel(), at, helper.getLevel().getRandom());
        helper.assertTrue(
                ItemStack.matches(stand.getItemBySlot(EquipmentSlot.FEET), boots),
                "The dispenser put on " + stand.getItemBySlot(EquipmentSlot.FEET));
        helper.runAfterDelay(
                3,
                () -> {
                    near(
                            helper,
                            husk.getAttributeValue(Attributes.ARMOR)
                                    - zombie.getAttributeValue(Attributes.ARMOR),
                            1,
                            "The husk's armor over the zombie's");
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void oldArmorItemsStillCount(GameTestHelper helper) {
        helper.assertTrue(TestArmor.shell instanceof ArmorItem, "Not a plain armor item");
        withPlayer(
                helper,
                player -> {
                    player.setItemSlot(EquipmentSlot.CHEST, rolled(TestArmor.shell, "{tier:5}"));
                    player.doTick();
                    near(helper, player.getAttributeValue(Attributes.ARMOR), 10, "The shell");
                });
        helper.succeed();
    }
}
