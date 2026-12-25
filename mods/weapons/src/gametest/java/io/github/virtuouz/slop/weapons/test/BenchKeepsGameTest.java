package io.github.virtuouz.slop.weapons.test;

import io.github.virtuouz.slop.core.api.gear.RolledEffect;
import io.github.virtuouz.slop.core.api.gear.bench.BenchMenu;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.Workbench;
import io.github.virtuouz.slop.weapons.impl.gem.GemItem;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.armortrim.ArmorTrim;
import net.minecraft.world.item.armortrim.TrimMaterials;
import net.minecraft.world.item.armortrim.TrimPatterns;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraft.world.item.enchantment.Enchantments;

/** What a weapon keeps at a bench: the table in the core's README. */
public final class BenchKeepsGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void aSwapChangesThePartAndItsNumbers(GameTestHelper helper) {
        withMenu(
                helper,
                menu -> {
                    WeaponData data = data("long_grip", List.of(id("blood_debt")));
                    ItemStack before = laden(helper, WeaponItems.SWORD);
                    before.set(WeaponComponent.TYPE, WeaponComponent.of(data));
                    Weapons.refresh(before, helper.getLevel().registryAccess());
                    menu.getSlot(BenchMenu.ITEM).set(before.copy());
                    menu.getSlot(BenchMenu.MATERIAL).set(new ItemStack(Items.BONE, 4));

                    helper.assertTrue(BenchPresses.swap(menu, id("short_grip")), "Refused");
                    ItemStack after = menu.getSlot(BenchMenu.ITEM).getItem();
                    onlyChanged(
                            helper,
                            before,
                            after,
                            Set.of(WeaponComponent.TYPE, DataComponents.ATTRIBUTE_MODIFIERS));
                    helper.assertTrue(
                            Weapons.data(after)
                                    .equals(data("short_grip", List.of(id("blood_debt")))),
                            "More than the handle: " + Weapons.data(after));
                    helper.assertFalse(menu.getSlot(BenchMenu.MATERIAL).hasItem(), "Not paid");
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aGemChangesOnlyTheGems(GameTestHelper helper) {
        withMenu(
                helper,
                menu -> {
                    ItemStack before = laden(helper, WeaponItems.SWORD);
                    before.set(
                            WeaponComponent.TYPE, WeaponComponent.of(data("long_grip", List.of())));
                    Weapons.refresh(before, helper.getLevel().registryAccess());
                    menu.getSlot(BenchMenu.ITEM).set(before.copy());
                    for (String gem : List.of("blood_debt", "left_behind_shade")) {
                        menu.getSlot(BenchMenu.PART).set(GemItem.of(id(gem)));
                        helper.assertTrue(BenchPresses.set(menu, 0), "Refused " + gem);
                        ItemStack after = menu.getSlot(BenchMenu.ITEM).getItem();
                        onlyChanged(helper, before, after, Set.of(WeaponComponent.TYPE));
                        helper.assertTrue(
                                Weapons.data(after).equals(data("long_grip", List.of(id(gem)))),
                                "More than the gem: " + Weapons.data(after));
                    }
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void anotherModsWeaponKeepsEverythingButTheGem(GameTestHelper helper) {
        withMenu(
                helper,
                menu -> {
                    ItemStack before = laden(helper, Items.DIAMOND_SWORD);
                    CustomData.update(
                            DataComponents.CUSTOM_DATA,
                            before,
                            tag -> tag.put("slop_weapons:roll", roll("[]")));
                    for (String gem : List.of("blood_debt", "left_behind_shade")) {
                        menu.getSlot(BenchMenu.ITEM).set(before.copy());
                        menu.getSlot(BenchMenu.PART).set(GemItem.of(id(gem)));
                        helper.assertTrue(BenchPresses.set(menu, 0), "Refused " + gem);
                        ItemStack after = menu.getSlot(BenchMenu.ITEM).getItem();
                        ItemStack wanted = before.copy();
                        CustomData.update(
                                DataComponents.CUSTOM_DATA,
                                wanted,
                                tag ->
                                        tag.put(
                                                "slop_weapons:roll",
                                                roll("['slop_weapons:" + gem + "']")));
                        onlyChanged(helper, wanted, after, Set.of());
                        before = after;
                    }
                });
    }

    /** An old world names the block by its ID and the side it faces. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void theBlockOfOldWorldsIsStillThere(GameTestHelper helper) {
        CompoundTag saved = new CompoundTag();
        saved.putString("Name", "slop_weapons:weapon_workbench");
        CompoundTag properties = new CompoundTag();
        properties.putString("facing", "east");
        saved.put("Properties", properties);
        var state =
                NbtUtils.readBlockState(helper.getLevel().holderLookup(Registries.BLOCK), saved);
        helper.assertTrue(state.is(Workbench.BLOCK), "" + state);
        helper.assertTrue(NbtUtils.writeBlockState(state).equals(saved), "" + state);
        helper.assertTrue(
                BuiltInRegistries.MENU.getKey(Workbench.MENU).equals(id("weapon_workbench")),
                "The menu has another ID");
        helper.setBlock(new BlockPos(1, 2, 1), state);
        helper.assertTrue(
                state.getMenuProvider(helper.getLevel(), helper.absolutePos(new BlockPos(1, 2, 1)))
                        != null,
                "It doesn't open");
        helper.succeed();
    }

    /** All that other mods, players and the game itself may have put on an item. */
    private static ItemStack laden(GameTestHelper helper, Item item) {
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        ItemStack stack = new ItemStack(item);
        stack.setDamageValue(37);
        stack.set(WeaponComponent.SIZE, "slop_weapons:huge");
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Old Tooth"));
        stack.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("It hums"))));
        stack.set(DataComponents.REPAIR_COST, 7);
        stack.set(DataComponents.UNBREAKABLE, new Unbreakable(true));
        stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(5));
        stack.set(
                DataComponents.TRIM,
                new ArmorTrim(
                        registries
                                .lookupOrThrow(Registries.TRIM_MATERIAL)
                                .getOrThrow(TrimMaterials.GOLD),
                        registries
                                .lookupOrThrow(Registries.TRIM_PATTERN)
                                .getOrThrow(TrimPatterns.VEX)));
        stack.enchant(
                registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.LOOTING),
                2);
        CustomData.update(
                DataComponents.CUSTOM_DATA, stack, tag -> tag.putString("other_mod:soul", "Ann"));
        return stack;
    }

    private static void onlyChanged(
            GameTestHelper helper,
            ItemStack before,
            ItemStack after,
            Set<DataComponentType<?>> changed) {
        helper.assertTrue(after.is(before.getItem()) && after.getCount() == 1, "" + after);
        Set<DataComponentType<?>> all = new HashSet<>(before.getComponents().keySet());
        all.addAll(after.getComponents().keySet());
        for (DataComponentType<?> type : all) {
            helper.assertTrue(
                    changed.contains(type) || Objects.equals(before.get(type), after.get(type)),
                    type + ": " + before.get(type) + " became " + after.get(type));
        }
    }

    private static WeaponData data(String handle, List<ResourceLocation> gems) {
        return new WeaponData(
                0.72,
                Optional.of(id("epic")),
                Optional.of(id("bone")),
                Optional.of(id("straight_blade")),
                Optional.of(id(handle)),
                List.of(new RolledEffect(id("bleeding"), 0.12)),
                gems,
                Optional.empty(),
                1);
    }

    private static CompoundTag roll(String gems) {
        try {
            return net.minecraft.nbt.TagParser.parseTag(
                    "{rarity:'slop_weapons:epic',effects:[{id:'slop_weapons:bleeding',share:0.12d}]"
                            + (gems.equals("[]") ? "" : ",gems:" + gems)
                            + "}");
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    @SuppressWarnings("removal")
    private static void withMenu(GameTestHelper helper, Consumer<BenchMenu> test) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            test.accept(
                    new BenchMenu(
                            Workbench.MENU, 1, player.getInventory(), ContainerLevelAccess.NULL));
        } finally {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_weapons", path);
    }
}
