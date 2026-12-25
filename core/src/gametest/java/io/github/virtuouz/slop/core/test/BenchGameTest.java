package io.github.virtuouz.slop.core.test;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.core.api.gear.bench.BenchChanges;
import io.github.virtuouz.slop.core.api.gear.bench.BenchMenu;
import io.github.virtuouz.slop.core.api.gear.bench.BenchOffer;
import io.github.virtuouz.slop.core.api.gear.bench.BenchRow;
import io.github.virtuouz.slop.core.api.gear.bench.BenchTab;
import io.github.virtuouz.slop.core.api.gear.bench.BenchView;
import io.github.virtuouz.slop.core.api.gear.bench.Benches;
import io.github.virtuouz.slop.core.impl.gear.BenchTabs;
import io.github.virtuouz.slop.core.impl.gear.ReworkPayload;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.level.GameType;

/** The core's side of a bench, with a mod whose tab polishes shears, and makes every mistake. */
public final class BenchGameTest implements FabricGameTest, ModInitializer {
    private static final ResourceLocation TAB = TestGear.id("polish");
    private static final ResourceLocation BROKEN = TestGear.id("broken");
    private static final String KEY = "slop_core_test:polish";
    private static final MenuType<BenchMenu> MENU = Benches.menu();

    @Override
    public void onInitialize() {
        Benches.register(BROKEN, new Broken());
        Benches.register(TAB, new Polish());
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aChangeIsPaidOnce(GameTestHelper helper) {
        withMenu(
                helper,
                (player, menu) -> {
                    send(player, menu, "fine", Optional.empty());
                    helper.assertTrue(polished(menu), "Not changed");
                    helper.assertTrue(count(menu, BenchMenu.MATERIAL) == 3, "Material");
                    helper.assertTrue(count(menu, BenchMenu.PART) == 4, "Part");
                    CustomData data =
                            menu.getSlot(BenchMenu.ITEM).getItem().get(DataComponents.CUSTOM_DATA);
                    helper.assertTrue(data.contains("other_mod:soul"), "Lost another mod's data");
                    // The second press of a double click still names nothing as lost.
                    send(player, menu, "fine", Optional.empty());
                    helper.assertTrue(count(menu, BenchMenu.MATERIAL) == 3, "Paid twice");
                    // Seen and wanted.
                    send(player, menu, "fine", Optional.of(TAB));
                    helper.assertTrue(count(menu, BenchMenu.MATERIAL) == 1, "Not paid");
                    // Not enough left.
                    send(player, menu, "fine", Optional.of(TAB));
                    helper.assertTrue(count(menu, BenchMenu.MATERIAL) == 1, "Paid too little");
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aTabsMistakesCostNothing(GameTestHelper helper) {
        withMenu(
                helper,
                (player, menu) -> {
                    ItemStack before = menu.getSlot(BenchMenu.ITEM).getItem().copy();
                    for (String mistake :
                            List.of(
                                    "throws",
                                    "missing_class",
                                    "null",
                                    "breaks_null",
                                    "empties",
                                    "doubles",
                                    "other_item",
                                    "becomes_bare",
                                    "becomes_repaired",
                                    "becomes_two",
                                    "becomes_without_model",
                                    "becomes_without_data",
                                    "too_much",
                                    "negative",
                                    "renames",
                                    "repairs",
                                    "drops_model",
                                    "drops_data",
                                    "changes_its_copy")) {
                        helper.assertTrue(
                                BenchTabs.all().get(TAB).offer(menu.view(), mistake)
                                        instanceof BenchOffer.Refused,
                                mistake + " is offered");
                        send(player, menu, mistake, Optional.empty());
                        helper.assertTrue(
                                ItemStack.matches(before, menu.getSlot(BenchMenu.ITEM).getItem()),
                                mistake + " changed the item");
                        helper.assertTrue(
                                count(menu, BenchMenu.MATERIAL) == 5
                                        && count(menu, BenchMenu.PART) == 5,
                                mistake + " cost something");
                    }
                    // The tab that always throws is for nothing, and the others go on.
                    helper.assertTrue(
                            BenchMenu.tabs(menu.view()).stream()
                                    .map(entry -> entry.getKey())
                                    .toList()
                                    .equals(List.of(TAB)),
                            "Tabs " + BenchMenu.tabs(menu.view()));
                    helper.assertFalse(menu.rework(BROKEN, "fine", Optional.empty()), "Broken tab");
                });
    }

    /** A brush has another durability of its own. All that was on the shears has to come along. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void anItemBecomesOneThatItsTabMakes(GameTestHelper helper) {
        withMenu(
                helper,
                (player, menu) -> {
                    ItemStack before = menu.getSlot(BenchMenu.ITEM).getItem().copy();
                    send(player, menu, "becomes", Optional.empty());
                    ItemStack after = menu.getSlot(BenchMenu.ITEM).getItem();
                    helper.assertTrue(after.is(Items.BRUSH) && polished(menu), "Is " + after);
                    helper.assertTrue(
                            after.getDamageValue() == 9
                                    && after.has(DataComponents.CUSTOM_MODEL_DATA)
                                    && after.get(DataComponents.CUSTOM_DATA)
                                            .contains("other_mod:soul"),
                            "Lost something of " + before + ": " + after.getComponentsPatch());
                    helper.assertTrue(count(menu, BenchMenu.MATERIAL) == 3, "Not paid once");
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void onlyWhoHasTheBenchOpenIsHeard(GameTestHelper helper) {
        withMenu(
                helper,
                (player, menu) -> {
                    BenchTabs.receive(
                            player,
                            new ReworkPayload(menu.containerId + 1, TAB, "fine", Optional.empty()));
                    helper.assertFalse(polished(menu), "Another menu's number");
                    player.containerMenu = player.inventoryMenu;
                    send(player, menu, "fine", Optional.empty());
                    helper.assertFalse(polished(menu), "A closed bench");
                    player.containerMenu = menu;
                    // Laid there by a command, past the slot's own limit.
                    menu.getSlot(BenchMenu.ITEM).getItem().setCount(2);
                    send(player, menu, "fine", Optional.empty());
                    helper.assertFalse(polished(menu), "Two at once");
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void spectatorsChangeNothing(GameTestHelper helper) {
        // Mock players always say that they are no spectators, so this is a real one.
        ServerPlayer player =
                new ServerPlayer(
                        helper.getLevel().getServer(),
                        helper.getLevel(),
                        new GameProfile(UUID.randomUUID(), "bench-spectator"),
                        ClientInformation.createDefault());
        BenchMenu menu = new BenchMenu(MENU, 7, player.getInventory(), ContainerLevelAccess.NULL);
        player.containerMenu = menu;
        fill(menu);
        for (GameType mode : List.of(GameType.SPECTATOR, GameType.SURVIVAL)) {
            CompoundTag tag = new CompoundTag();
            tag.putInt("playerGameType", mode.getId());
            player.loadGameTypes(tag);
            send(player, menu, "fine", Optional.empty());
            helper.assertTrue(polished(menu) == (mode == GameType.SURVIVAL), "" + mode);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void whatIsAlwaysKeptCannotBeNamed(GameTestHelper helper) {
        for (var kept : Benches.KEPT) {
            try {
                Benches.register(
                        TestGear.id("greedy"),
                        new Polish() {
                            @Override
                            public BenchChanges changes() {
                                return BenchChanges.components(kept);
                            }
                        });
                helper.fail("A tab may change " + kept);
            } catch (IllegalArgumentException expected) {
                helper.assertFalse(
                        BenchTabs.all().containsKey(TestGear.id("greedy")), "Registered");
            }
        }
        helper.succeed();
    }

    private static void send(
            ServerPlayer player, BenchMenu menu, String row, Optional<ResourceLocation> breaks) {
        BenchTabs.receive(player, new ReworkPayload(menu.containerId, TAB, row, breaks));
    }

    private static int count(BenchMenu menu, int slot) {
        return menu.getSlot(slot).getItem().getCount();
    }

    private static boolean polished(BenchMenu menu) {
        return Polish.isPolished(menu.getSlot(BenchMenu.ITEM).getItem());
    }

    @SuppressWarnings("removal")
    private static void withMenu(GameTestHelper helper, BiConsumer<ServerPlayer, BenchMenu> test) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        try {
            BenchMenu menu =
                    new BenchMenu(MENU, 7, player.getInventory(), ContainerLevelAccess.NULL);
            player.containerMenu = menu;
            fill(menu);
            test.accept(player, menu);
        } finally {
            player.containerMenu = player.inventoryMenu;
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    private static void fill(BenchMenu menu) {
        ItemStack shears = new ItemStack(Items.SHEARS);
        shears.setDamageValue(9);
        shears.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(3));
        CustomData.update(
                DataComponents.CUSTOM_DATA, shears, tag -> tag.putString("other_mod:soul", "Ann"));
        menu.getSlot(BenchMenu.ITEM).set(shears);
        menu.getSlot(BenchMenu.MATERIAL).set(new ItemStack(Items.FLINT, 5));
        menu.getSlot(BenchMenu.PART).set(new ItemStack(Items.FEATHER, 5));
    }

    /** Costs two flint and a feather. Its other rows are the mistakes a mod can make. */
    private static class Polish implements BenchTab {
        static boolean isPolished(ItemStack stack) {
            return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(KEY);
        }

        @Override
        public int order() {
            return 1;
        }

        @Override
        public Component name() {
            return Component.literal("Polish");
        }

        @Override
        public Component gear() {
            return Component.literal("shears");
        }

        @Override
        public BenchChanges changes() {
            return BenchChanges.customData(KEY);
        }

        @Override
        public boolean makes(ItemStack item, Item other) {
            return other == Items.BRUSH;
        }

        @Override
        public boolean isFor(BenchView view) {
            return view.item().is(Items.SHEARS);
        }

        @Override
        public boolean takesMaterial(HolderLookup.Provider registries, ItemStack stack) {
            return stack.is(Items.FLINT);
        }

        @Override
        public boolean takesPart(HolderLookup.Provider registries, ItemStack stack) {
            return stack.is(Items.FEATHER);
        }

        @Override
        public List<BenchRow> rows(BenchView view) {
            return List.of(
                    new BenchRow("fine", name(), Component.empty(), false, Optional.empty()));
        }

        @Override
        public Component prompt(BenchView view) {
            return name();
        }

        @Override
        public Component action(BenchView view, Optional<String> row) {
            return name();
        }

        @Override
        public BenchOffer offer(BenchView view, String row) {
            ItemStack result = view.item().copy();
            Optional<ResourceLocation> old =
                    isPolished(result) ? Optional.of(TAB) : Optional.empty();
            CustomData.update(DataComponents.CUSTOM_DATA, result, tag -> tag.putBoolean(KEY, true));
            int materials = 2;
            int parts = 1;
            switch (row) {
                case "fine" -> {
                    if (view.material().getCount() < 2) {
                        return new BenchOffer.Refused(Component.literal("Needs flint"));
                    }
                }
                case "throws" -> throw new IllegalStateException("A mistake on purpose");
                case "missing_class" -> throw new NoClassDefFoundError("A mistake on purpose");
                case "null" -> {
                    return null;
                }
                case "breaks_null" -> old = null;
                case "empties" -> result = ItemStack.EMPTY;
                case "doubles" -> result.setCount(2);
                case "other_item" -> result = new ItemStack(Items.DIAMOND);
                case "becomes" -> result = result.transmuteCopy(Items.BRUSH);
                case "becomes_bare" -> result = new ItemStack(Items.BRUSH);
                case "becomes_repaired" -> {
                    result = result.transmuteCopy(Items.BRUSH);
                    result.setDamageValue(0);
                }
                case "becomes_two" -> result = result.transmuteCopy(Items.BRUSH, 2);
                case "becomes_without_model" -> {
                    result = result.transmuteCopy(Items.BRUSH);
                    result.remove(DataComponents.CUSTOM_MODEL_DATA);
                }
                case "becomes_without_data" -> {
                    result = result.transmuteCopy(Items.BRUSH);
                    CustomData.update(
                            DataComponents.CUSTOM_DATA,
                            result,
                            tag -> tag.remove("other_mod:soul"));
                }
                case "too_much" -> materials = 6;
                case "negative" -> parts = -1;
                case "renames" -> result.set(DataComponents.CUSTOM_NAME, Component.literal("Mine"));
                case "repairs" -> result.setDamageValue(0);
                case "drops_model" -> result.remove(DataComponents.CUSTOM_MODEL_DATA);
                case "drops_data" ->
                        CustomData.update(
                                DataComponents.CUSTOM_DATA,
                                result,
                                tag -> tag.remove("other_mod:soul"));
                case "changes_its_copy" -> {
                    view.item().setDamageValue(0);
                    view.material().setCount(64);
                    result.setDamageValue(0);
                }
                default -> {
                    return new BenchOffer.Refused(Component.literal("No such row"));
                }
            }
            return new BenchOffer.Change(result, materials, parts, old, name(), Optional.empty());
        }
    }

    /** From a mod that is made for another version of something. */
    private static final class Broken extends Polish {
        @Override
        public boolean isFor(BenchView view) {
            throw new NoSuchMethodError("A mistake on purpose");
        }

        @Override
        public boolean takesPart(HolderLookup.Provider registries, ItemStack stack) {
            throw new IllegalStateException("A mistake on purpose");
        }
    }
}
