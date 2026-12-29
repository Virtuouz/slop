package io.github.virtuouz.slop.metals.impl.anvil;

import io.github.virtuouz.slop.core.api.gear.Loaded;
import io.github.virtuouz.slop.metals.SlopMetals;
import io.github.virtuouz.slop.metals.impl.ChainGameTest;
import io.github.virtuouz.slop.metals.impl.HeatGameTest;
import io.github.virtuouz.slop.metals.impl.Metal;
import io.github.virtuouz.slop.metals.impl.MetalsConfig;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Shaping metal on real anvils, with real players and what they pay. */
public final class AnvilGameTest implements FabricGameTest {
    private static final BlockPos AT = new BlockPos(3, 2, 3);
    private static final BlockPos FIRE = AT.east(2);
    private static final Item MADE = Items.SADDLE;

    private static ItemStack stack(String id, int count) {
        return new ItemStack(
                BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).orElseThrow(),
                count);
    }

    private static ItemStack copper(int count) {
        return new ItemStack(Items.COPPER_INGOT, count);
    }

    private static ResourceLocation shape(String metal) {
        return ResourceLocation.fromNamespaceAndPath("slop_metals_test", metal + "_shape");
    }

    @SuppressWarnings("removal")
    private static ServerPlayer join(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        stand(helper, player, new Vec3(3.5, 2, 5));
        return player;
    }

    private static void stand(GameTestHelper helper, ServerPlayer player, Vec3 at) {
        Vec3 there = helper.absoluteVec(at);
        player.teleportTo(there.x, there.y, there.z);
    }

    private static void remove(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
    }

    /** As a connection that is lost: whoever listens hears of it before the player is saved. */
    private static void leave(ServerPlayer player) {
        ServerPlayConnectionEvents.DISCONNECT
                .invoker()
                .onPlayDisconnect(player.connection, player.getServer());
        player.connection.onDisconnect(new DisconnectionDetails(Component.literal("gone")));
    }

    /** A player before an anvil with a fire beside it. What is left over is cleared away. */
    private static void at(
            GameTestHelper helper, Block anvil, BiConsumer<ServerPlayer, BlockPos> test) {
        helper.setBlock(AT, anvil);
        helper.setBlock(FIRE, Blocks.CAMPFIRE);
        ServerPlayer player = join(helper);
        items(helper).forEach(Entity::discard);
        try {
            test.accept(player, helper.absolutePos(AT));
        } finally {
            remove(helper, player);
            Workpiece.on(helper.getLevel(), helper.absolutePos(AT)).ifPresent(Entity::discard);
            items(helper).forEach(Entity::discard);
        }
        helper.succeed();
    }

    private static AnvilMenu open(GameTestHelper helper, ServerPlayer player) {
        BlockPos pos = helper.absolutePos(AT);
        helper.getBlockState(AT)
                .useWithoutItem(
                        helper.getLevel(),
                        player,
                        new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        helper.assertTrue(player.containerMenu instanceof AnvilMenu, "No screen opened");
        return (AnvilMenu) player.containerMenu;
    }

    /** Lays both in the slots and chooses the shape, as a player's game would. */
    private static Optional<Workpiece> choose(
            GameTestHelper helper,
            ServerPlayer player,
            ItemStack first,
            ItemStack second,
            ResourceLocation shape,
            boolean byItself) {
        AnvilMenu menu = open(helper, player);
        menu.getSlot(AnvilMenu.INPUT_SLOT).set(first);
        menu.getSlot(AnvilMenu.ADDITIONAL_SLOT).set(second);
        boolean begun =
                Smithing.choose(player, new Smithing.Choose(menu.containerId, shape, byItself));
        if (!begun) {
            player.closeContainer();
            return Optional.empty();
        }
        return Workpiece.on(helper.getLevel(), helper.absolutePos(AT));
    }

    private static Workpiece begin(GameTestHelper helper, ServerPlayer player, boolean byItself) {
        return choose(helper, player, copper(5), ItemStack.EMPTY, shape("copper"), byItself)
                .orElseThrow();
    }

    /** As the level does it. */
    private static void tick(Workpiece piece, int ticks) {
        for (int i = 0; i < ticks && !piece.isRemoved(); i++) {
            piece.tickCount++;
            piece.tick();
        }
    }

    /** One blow so many ticks after the last landing, until it has landed. */
    private static void blow(Workpiece piece, ServerPlayer player, int after) {
        tick(piece, after);
        piece.strike(player);
        tick(piece, Rhythm.STRIKE);
    }

    private static List<ItemEntity> items(GameTestHelper helper) {
        return helper.getLevel()
                .getEntitiesOfClass(
                        ItemEntity.class, new AABB(helper.absolutePos(AT)).inflate(12, 5, 12));
    }

    private static int lying(GameTestHelper helper, Item item) {
        return items(helper).stream()
                .map(ItemEntity::getItem)
                .filter(stack -> stack.is(item))
                .mapToInt(ItemStack::getCount)
                .sum();
    }

    private static void has(
            GameTestHelper helper, ServerPlayer player, int copper, int made, String when) {
        helper.assertValueEqual(
                player.getInventory().countItem(Items.COPPER_INGOT)
                        + " copper, "
                        + player.getInventory().countItem(MADE)
                        + " made",
                copper + " copper, " + made + " made",
                when);
    }

    private static void fill(ServerPlayer player) {
        for (int i = 0; i < player.getInventory().items.size(); i++) {
            if (player.getInventory().getItem(i).isEmpty()) {
                player.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
            }
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void eachAnvilShapesUpToItsLevel(GameTestHelper helper) {
        ItemStack steel = stack("slop_metals:steel_ingot", 2);
        Map<String, List<ItemStack>> paid = new LinkedHashMap<>();
        paid.put("copper", List.of(copper(3), ItemStack.EMPTY));
        paid.put("steel", List.of(steel, ItemStack.EMPTY));
        paid.put("diamond", List.of(steel, new ItemStack(Items.DIAMOND)));
        paid.put("netherite", List.of(steel, new ItemStack(Items.NETHERITE_INGOT)));
        paid.put("hardest", List.of(new ItemStack(Items.NETHERITE_INGOT, 2), ItemStack.EMPTY));
        Map<Block, List<String>> shapes = new LinkedHashMap<>();
        for (Block own : List.of(Blocks.ANVIL, Blocks.CHIPPED_ANVIL, Blocks.DAMAGED_ANVIL)) {
            shapes.put(own, List.of("copper", "steel"));
        }
        shapes.put(MetalAnvil.STEEL, List.of("copper", "steel", "diamond", "netherite"));
        shapes.put(MetalAnvil.NETHERITE, List.copyOf(paid.keySet()));
        at(
                helper,
                Blocks.ANVIL,
                (player, pos) -> {
                    shapes.forEach((anvil, expected) -> {
                        helper.setBlock(AT, anvil);
                        helper.assertValueEqual(
                                shaped(helper, player, paid), expected, "shaped on " + anvil);
                        ChainGameTest.with(
                                new MetalsConfig(true, true, 40, 240, false, true, true),
                                () ->
                                        helper.assertValueEqual(
                                                shaped(helper, player, paid),
                                                List.copyOf(paid.keySet()),
                                                "without gates on " + anvil));
                    });
                    // The screen names the anvil that is missing.
                    helper.setBlock(AT, Blocks.ANVIL);
                    helper.assertTrue(
                            refusal(helper, player, paid.get("diamond"))
                                    .contains("block.slop_metals.steel_anvil"),
                            "Diamond asks for " + refusal(helper, player, paid.get("diamond")));
                    helper.assertTrue(
                            refusal(helper, player, paid.get("hardest"))
                                    .contains("block.slop_metals.netherite_anvil"),
                            "The hardest asks for " + refusal(helper, player, paid.get("hardest")));
                });
    }

    private static List<String> shaped(
            GameTestHelper helper, ServerPlayer player, Map<String, List<ItemStack>> paid) {
        List<String> found = new ArrayList<>();
        paid.forEach((metal, stacks) -> {
            ItemStack first = stacks.getFirst().copy();
            ItemStack second = stacks.getLast().copy();
            choose(helper, player, first, second, shape(metal), false)
                    .ifPresent(piece -> {
                        found.add(metal);
                        piece.discard();
                    });
            player.getInventory().clearContent();
        });
        return found;
    }

    /** What the screen says of the first shape for these, or nothing. */
    private static String refusal(
            GameTestHelper helper, ServerPlayer player, List<ItemStack> stacks) {
        AnvilMenu menu = open(helper, player);
        menu.getSlot(AnvilMenu.INPUT_SLOT).set(stacks.getFirst().copy());
        menu.getSlot(AnvilMenu.ADDITIONAL_SLOT).set(stacks.getLast().copy());
        String said =
                Smithing.choices(menu, helper.getLevel(), SlopMetals.CONFIG.get())
                        .getFirst()
                        .refusal()
                        .map(Component::toString)
                        .orElse("");
        player.closeContainer();
        player.getInventory().clearContent();
        return said;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void itNeedsAFireNearby(GameTestHelper helper) {
        List<ItemStack> metal = List.of(copper(3), ItemStack.EMPTY);
        at(
                helper,
                Blocks.ANVIL,
                (player, pos) -> {
                    BlockState campfire = Blocks.CAMPFIRE.defaultBlockState();
                    Map<BlockState, Boolean> fires = new LinkedHashMap<>();
                    fires.put(Blocks.AIR.defaultBlockState(), false);
                    fires.put(campfire, true);
                    fires.put(campfire.setValue(CampfireBlock.LIT, false), false);
                    fires.put(Blocks.FURNACE.defaultBlockState(), false);
                    fires.put(Blocks.TORCH.defaultBlockState(), false);
                    fires.put(Blocks.LAVA_CAULDRON.defaultBlockState(), true);
                    fires.forEach((state, hot) -> {
                        helper.setBlock(FIRE, state);
                        helper.assertValueEqual(
                                refusal(helper, player, metal).isEmpty(),
                                hot,
                                "hot beside " + state);
                        helper.assertValueEqual(
                                !shaped(helper, player, Map.of("copper", metal)).isEmpty(),
                                hot,
                                "shaped beside " + state);
                    });
                    helper.setBlock(FIRE, Blocks.AIR);
                    ChainGameTest.with(
                            new MetalsConfig(true, true, 40, 240, true, false, true),
                            () ->
                                    helper.assertValueEqual(
                                            refusal(helper, player, metal),
                                            "",
                                            "refusal without heat"));
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void itTakesWhatItCostsFromEitherSlot(GameTestHelper helper) {
        at(
                helper,
                MetalAnvil.STEEL,
                (player, pos) -> {
                    for (boolean swapped : List.of(false, true)) {
                        ItemStack steel = stack("slop_metals:steel_ingot", 5);
                        ItemStack diamonds = new ItemStack(Items.DIAMOND, 3);
                        Workpiece piece =
                                choose(
                                                helper,
                                                player,
                                                swapped ? diamonds : steel,
                                                swapped ? steel : diamonds,
                                                shape("diamond"),
                                                true)
                                        .orElseThrow();
                        helper.assertValueEqual(piece.blows(), 5, "blows");
                        tick(piece, 200);
                        helper.assertValueEqual(
                                List.of(
                                        player.getInventory().countItem(Items.DIAMOND),
                                        player.getInventory()
                                                .countItem(
                                                        stack("slop_metals:steel_ingot", 1)
                                                                .getItem()),
                                        player.getInventory().countItem(Items.ELYTRA)),
                                List.of(2, 3, 1),
                                "diamonds, steel and what was made, swapped " + swapped);
                        player.getInventory().clearContent();
                    }
                    // Too little, or something else beside it, makes nothing.
                    for (List<ItemStack> wrong :
                            List.of(
                                    List.of(copper(2), ItemStack.EMPTY),
                                    List.of(copper(3), new ItemStack(Items.DIRT)))) {
                        helper.assertTrue(
                                shaped(helper, player, Map.of("copper", wrong)).isEmpty(),
                                "Made of " + wrong);
                    }
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void blowsOnTheBeatFinishIt(GameTestHelper helper) {
        at(
                helper,
                Blocks.ANVIL,
                (player, pos) -> {
                    Workpiece piece = begin(helper, player, false);
                    has(helper, player, 2, 0, "while it is worked");
                    for (int blow = 1; blow <= piece.blows(); blow++) {
                        helper.assertFalse(piece.isRemoved(), "Finished before blow " + blow);
                        blow(piece, player, Rhythm.BEAT);
                        helper.assertValueEqual(piece.done(), blow, "blows done");
                    }
                    helper.assertTrue(
                            piece.tickCount >= 40 && piece.tickCount <= 80,
                            "Not 2 to 4 seconds but " + piece.tickCount + " ticks");
                    tick(piece, Workpiece.COOLS);
                    helper.assertTrue(piece.isRemoved(), "Still there");
                    has(helper, player, 2, 1, "afterwards");
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aMissCostsOnlyTime(GameTestHelper helper) {
        at(
                helper,
                Blocks.ANVIL,
                (player, pos) -> {
                    Workpiece good = begin(helper, player, false);
                    for (int i = 0; i < 4; i++) {
                        blow(good, player, Rhythm.BEAT);
                    }
                    tick(good, Workpiece.COOLS);
                    ItemStack plain = made(player);
                    player.getInventory().clearContent();

                    Workpiece piece = begin(helper, player, false);
                    blow(piece, player, Rhythm.BEAT);
                    blow(piece, player, Rhythm.BEAT / 2);
                    helper.assertValueEqual(piece.done(), 1, "blows after a miss");
                    for (int i = 0; i < 3; i++) {
                        blow(piece, player, Rhythm.BEAT);
                    }
                    tick(piece, Workpiece.COOLS);
                    has(helper, player, 2, 1, "after a miss");
                    helper.assertTrue(ItemStack.matches(made(player), plain), "Another result");
                    helper.assertTrue(piece.tickCount > good.tickCount, "It cost no time");
                });
    }

    private static ItemStack made(ServerPlayer player) {
        return player.getInventory().items.stream()
                .filter(stack -> stack.is(MADE))
                .findFirst()
                .orElse(ItemStack.EMPTY)
                .copy();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void whoeverKeepsMissingGetsThereToo(GameTestHelper helper) {
        at(
                helper,
                Blocks.ANVIL,
                (player, pos) -> {
                    Workpiece piece = begin(helper, player, false);
                    int blows = 0;
                    while (piece.done() < piece.blows() && blows < 50) {
                        blow(piece, player, Rhythm.BEAT / 2);
                        blows++;
                    }
                    helper.assertValueEqual(blows, 4 * (Rhythm.PATIENCE + 1), "blows");
                    tick(piece, Workpiece.COOLS);
                    has(helper, player, 2, 1, "after missing every blow");
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void itFinishesByItself(GameTestHelper helper) {
        at(
                helper,
                Blocks.ANVIL,
                (player, pos) -> {
                    Workpiece piece = begin(helper, player, true);
                    tick(piece, 80);
                    has(helper, player, 2, 1, "without a blow of the player's");

                    // Nobody else's does.
                    Workpiece other = begin(helper, player, false);
                    tick(other, 200);
                    helper.assertValueEqual(other.done(), 0, "blows without a player");
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void othersCanNeitherStrikeNorTakeIt(GameTestHelper helper) {
        at(
                helper,
                Blocks.ANVIL,
                (player, pos) -> {
                    ServerPlayer other = join(helper);
                    try {
                        Workpiece piece = begin(helper, player, false);
                        blow(piece, other, Rhythm.BEAT);
                        helper.assertValueEqual(piece.done(), 0, "blows of somebody else");
                        helper.assertTrue(
                                refusal(helper, other, List.of(copper(3), ItemStack.EMPTY))
                                        .contains("message.slop_metals.busy"),
                                "Not said to be busy");
                        helper.assertTrue(
                                choose(
                                                helper,
                                                other,
                                                copper(3),
                                                ItemStack.EMPTY,
                                                shape("copper"),
                                                true)
                                        .isEmpty(),
                                "Two on one anvil");
                        has(helper, other, 3, 0, "who was refused");
                        other.getInventory().clearContent();
                        Smithing.leave(other);
                        helper.assertFalse(piece.isRemoved(), "Ended as somebody else left");

                        // The beat goes on, so its own smith strikes on the next one.
                        for (int i = 0; i < 4; i++) {
                            blow(piece, player, Rhythm.BEAT - (i == 0 ? Rhythm.STRIKE : 0));
                        }
                        tick(piece, Workpiece.COOLS);
                        has(helper, player, 2, 1, "its smith");
                        has(helper, other, 0, 0, "somebody else");
                        helper.assertTrue(items(helper).isEmpty(), "Something lies there");
                    } finally {
                        remove(helper, other);
                    }
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void leavingMidwayGivesItBack(GameTestHelper helper) {
        at(
                helper,
                Blocks.ANVIL,
                (player, pos) -> {
                    Workpiece piece = begin(helper, player, false);
                    blow(piece, player, Rhythm.BEAT);
                    stand(helper, player, new Vec3(3.5, 2, 11));
                    tick(piece, 1);
                    helper.assertTrue(piece.isRemoved(), "Goes on without its smith");
                    has(helper, player, 5, 0, "who walked away");

                    // Whoever stands there and does nothing keeps no anvil for ever.
                    player.getInventory().clearContent();
                    stand(helper, player, new Vec3(3.5, 2, 5));
                    piece = begin(helper, player, false);
                    tick(piece, 20 * 61);
                    helper.assertTrue(piece.isRemoved(), "Never given up");
                    has(helper, player, 5, 0, "who did nothing");
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void leavingTheGameGivesItBackBeforeItIsSaved(GameTestHelper helper) {
        for (int blows : new int[] {1, 4}) {
            helper.setBlock(AT, Blocks.ANVIL);
            helper.setBlock(FIRE, Blocks.CAMPFIRE);
            ServerPlayer player = join(helper);
            Workpiece piece = begin(helper, player, false);
            for (int i = 0; i < blows; i++) {
                blow(piece, player, Rhythm.BEAT);
            }
            leave(player);
            helper.assertTrue(piece.isRemoved(), "Still there");
            // After the last blow it is the finished piece, never both.
            boolean done = blows == 4;
            has(helper, player, done ? 2 : 5, done ? 1 : 0, "saved after " + blows);
            helper.assertTrue(items(helper).isEmpty(), "Something lies there");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theDeadLeaveItAtTheAnvilOnce(GameTestHelper helper) {
        at(
                helper,
                Blocks.ANVIL,
                (player, pos) -> {
                    Workpiece piece = begin(helper, player, false);
                    player.getInventory().clearContent();
                    player.hurt(player.damageSources().genericKill(), Float.MAX_VALUE);
                    helper.assertTrue(player.isDeadOrDying(), "Alive");
                    tick(piece, 5);
                    helper.assertTrue(piece.isRemoved(), "Goes on");
                    helper.assertValueEqual(
                            lying(helper, Items.COPPER_INGOT), 3, "copper on the ground");
                    has(helper, player, 0, 0, "the dead");
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void withAFullInventoryItWaitsForItsSmith(GameTestHelper helper) {
        at(
                helper,
                Blocks.ANVIL,
                (player, pos) -> {
                    ServerPlayer thief = join(helper);
                    try {
                        fill(player);
                        player.getInventory().setItem(0, copper(3));
                        AnvilMenu menu = open(helper, player);
                        menu.clicked(menu.slots.size() - 9, 0, ClickType.QUICK_MOVE, player);
                        player.getInventory().setItem(0, new ItemStack(Items.STONE, 64));
                        helper.assertTrue(
                                Smithing.choose(
                                        player,
                                        new Smithing.Choose(
                                                menu.containerId, shape("copper"), true)),
                                "Refused");
                        Workpiece piece = Workpiece.on(helper.getLevel(), pos).orElseThrow();
                        tick(piece, 80);
                        has(helper, player, 0, 0, "with a full inventory");
                        helper.assertValueEqual(lying(helper, MADE), 1, "made, on the anvil");
                        ItemEntity item = items(helper).getFirst();
                        item.setNoPickUpDelay();
                        item.playerTouch(thief);
                        has(helper, thief, 0, 0, "somebody else");
                        player.getInventory().setItem(0, ItemStack.EMPTY);
                        item.playerTouch(player);
                        has(helper, player, 0, 1, "with room again");
                    } finally {
                        remove(helper, thief);
                    }
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void withoutItsAnvilItGoesBack(GameTestHelper helper) {
        at(
                helper,
                Blocks.ANVIL,
                (player, pos) -> {
                    Map<String, Runnable> ways = new LinkedHashMap<>();
                    ways.put("broken", () -> helper.getLevel().destroyBlock(pos, false));
                    // What a piston and a fall both leave behind.
                    ways.put("moved", () -> helper.setBlock(AT, Blocks.AIR));
                    ways.put("replaced", () -> helper.setBlock(AT, Blocks.STONE));
                    ways.forEach((what, way) -> {
                        helper.setBlock(AT, Blocks.ANVIL);
                        Workpiece piece = begin(helper, player, false);
                        way.run();
                        tick(piece, 1);
                        helper.assertTrue(piece.isRemoved(), "Goes on without an anvil: " + what);
                        has(helper, player, 5, 0, what);
                        helper.assertTrue(items(helper).isEmpty(), "Something lies there: " + what);
                        player.getInventory().clearContent();
                    });
                    // Worn down a step it is still an anvil.
                    helper.setBlock(AT, Blocks.ANVIL);
                    Workpiece piece = begin(helper, player, false);
                    helper.setBlock(AT, Blocks.CHIPPED_ANVIL);
                    tick(piece, 1);
                    helper.assertFalse(piece.isRemoved(), "Ended by a worn anvil");
                    // And a command that removes everything takes nobody's metal.
                    piece.kill();
                    helper.assertTrue(piece.isRemoved(), "Can't be removed");
                    has(helper, player, 5, 0, "killed");
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void savedAndLoadedItGoesBackOnce(GameTestHelper helper) {
        at(
                helper,
                Blocks.ANVIL,
                (player, pos) -> {
                    for (boolean here : List.of(true, false)) {
                        Workpiece piece = begin(helper, player, false);
                        blow(piece, player, Rhythm.BEAT);
                        CompoundTag saved = new CompoundTag();
                        helper.assertTrue(piece.save(saved), "Not saved with its chunk");
                        piece.setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK);
                        has(helper, player, 2, 0, "as the chunk goes");
                        helper.assertTrue(items(helper).isEmpty(), "Dropped while unloading");
                        if (!here) {
                            remove(helper, player);
                        }
                        Workpiece loaded =
                                (Workpiece)
                                        EntityType.loadEntityRecursive(
                                                saved,
                                                helper.getLevel(),
                                                entity -> {
                                                    helper.getLevel().addFreshEntity(entity);
                                                    return entity;
                                                });
                        tick(loaded, 1);
                        helper.assertTrue(loaded.isRemoved(), "Goes on after loading");
                        has(helper, player, here ? 5 : 2, 0, "afterwards, here " + here);
                        helper.assertValueEqual(
                                lying(helper, Items.COPPER_INGOT), here ? 0 : 3, "on the ground");
                        player.getInventory().clearContent();
                    }
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void onlyTheGamesOwnAnvilWears(GameTestHelper helper) {
        helper.assertTrue(
                AnvilBlock.damage(Blocks.ANVIL.defaultBlockState()).is(Blocks.CHIPPED_ANVIL)
                        && AnvilBlock.damage(Blocks.DAMAGED_ANVIL.defaultBlockState()) == null,
                "The game's own anvil doesn't wear");
        for (Block anvil : List.of(MetalAnvil.STEEL, MetalAnvil.NETHERITE)) {
            BlockState state =
                    anvil.defaultBlockState().setValue(AnvilBlock.FACING, Direction.EAST);
            helper.assertTrue(AnvilBlock.damage(state) == state, anvil + " wears");
        }
        helper.succeed();
    }

    /** Renaming and repairing, which is what the game has anvils for. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void allOfThemRepairAndRename(GameTestHelper helper) {
        at(
                helper,
                Blocks.ANVIL,
                (player, pos) -> {
                    for (Block anvil :
                            List.of(Blocks.ANVIL, MetalAnvil.STEEL, MetalAnvil.NETHERITE)) {
                        helper.setBlock(AT, anvil);
                        player.experienceLevel = 30;
                        AnvilMenu menu = open(helper, player);
                        ItemStack pickaxe = new ItemStack(Items.IRON_PICKAXE);
                        pickaxe.setDamageValue(200);
                        menu.getSlot(AnvilMenu.INPUT_SLOT).set(pickaxe);
                        menu.getSlot(AnvilMenu.ADDITIONAL_SLOT)
                                .set(new ItemStack(Items.IRON_INGOT, 2));
                        menu.setItemName("Old Friend");
                        helper.assertTrue(menu.stillValid(player), "Closed at once: " + anvil);
                        menu.clicked(AnvilMenu.RESULT_SLOT, 0, ClickType.PICKUP, player);
                        ItemStack taken = menu.getCarried().copy();
                        menu.setCarried(ItemStack.EMPTY);
                        player.closeContainer();
                        helper.assertTrue(
                                taken.getDamageValue() < 200
                                        && taken.getHoverName().getString().equals("Old Friend")
                                        && player.experienceLevel < 30,
                                anvil + " made " + taken);
                        player.getInventory().clearContent();
                    }
                });
    }

    /** One ingot of steel in the place of a stick or of a diamond, and none without the gates. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void diamondGearTakesOneIngotOfSteel(GameTestHelper helper) {
        var level = helper.getLevel();
        ItemStack steel = stack("slop_metals:steel_ingot", 1);
        for (boolean gates : List.of(true, false)) {
            var recipes =
                    HeatGameTest.recipes(
                            helper, new MetalsConfig(true, true, 40, 240, gates, true, true));
            for (String piece :
                    List.of(
                            "sword",
                            "pickaxe",
                            "axe",
                            "shovel",
                            "hoe",
                            "helmet",
                            "chestplate",
                            "leggings",
                            "boots")) {
                Item wanted = stack("minecraft:diamond_" + piece, 1).getItem();
                List<CraftingRecipe> found =
                        recipes.getRecipes().stream()
                                .map(holder -> holder.value())
                                .filter(CraftingRecipe.class::isInstance)
                                .map(CraftingRecipe.class::cast)
                                .filter(recipe ->
                                        recipe.getResultItem(level.registryAccess()).is(wanted))
                                .toList();
                helper.assertValueEqual(found.size(), 1, "recipes for " + wanted);
                long ingots =
                        found.getFirst().getIngredients().stream()
                                .filter(ingredient -> ingredient.test(steel))
                                .count();
                helper.assertValueEqual(ingots, gates ? 1L : 0L, "steel in " + wanted);
            }
        }
        helper.succeed();
    }

    /** Whether shaping this is possible with one of these items as the anvil. For other tests. */
    public static boolean shapes(GameTestHelper helper, Item item, Shaping shaping) {
        int needed =
                Loaded.get(helper.getLevel().registryAccess(), Metal.REGISTRY, shaping.metal())
                        .map(Metal::level)
                        .orElse(0);
        int level = Anvils.level(Block.byItem(item).defaultBlockState());
        return level > 0 && level >= needed;
    }
}
