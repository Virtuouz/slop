package io.github.virtuouz.slop.core.test;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.core.api.gear.GearSource;
import io.github.virtuouz.slop.core.api.gear.score.ScoreRange;
import io.github.virtuouz.slop.core.api.loot.LootBags;
import io.github.virtuouz.slop.core.api.loot.LootRequests;
import io.github.virtuouz.slop.core.impl.loot.BagStore;
import io.github.virtuouz.slop.core.impl.loot.Bags;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.minecraft.world.phys.Vec3;

public final class LootBagGameTest implements FabricGameTest {
    private static final ResourceLocation TRIAL = id("trial");
    private static final ResourceLocation OTHER = id("other");
    // Bags that wait are looked at once a second.
    private static final int DELIVERED = 25;

    static {
        LootRequests.register(
                id("bags"),
                (request, level, player, random) ->
                        request.score().equals(Optional.of(new ScoreRange(115, 165)))
                                        && request.source().equals(Optional.of(GearSource.BOSS))
                                ? List.of(new ItemStack(Items.TRIDENT), new ItemStack(Items.BONE))
                                : List.of());
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_core_test", path);
    }

    private static ServerPlayer join(GameTestHelper helper) {
        return join(helper, new GameProfile(UUID.randomUUID(), "bagged"));
    }

    private static ServerPlayer join(GameTestHelper helper, GameProfile profile) {
        ServerPlayer player = FactGameTest.player(helper, profile);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 at = helper.absoluteVec(new Vec3(4, 2, 4));
        player.teleportTo(helper.getLevel(), at.x, at.y, at.z, 0, 0);
        return player;
    }

    private static int bags(ServerPlayer player, ResourceLocation kind) {
        return player.getInventory().items.stream()
                .filter(stack -> Bags.kind(stack).filter(kind::equals).isPresent())
                .mapToInt(ItemStack::getCount)
                .sum();
    }

    private static int count(ServerPlayer player, Item item) {
        return player.getInventory().countItem(item);
    }

    private static List<ItemEntity> atFeet(ServerPlayer player) {
        return player.serverLevel()
                .getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(2));
    }

    private static void leave(ServerPlayer player) {
        player.getServer().getPlayerList().remove(player);
    }

    private static InteractionResult use(ServerPlayer player) {
        return player.gameMode.useItem(
                player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void bagsOfOneKindStackAndAreOpenedOneByOne(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerPlayer player = join(helper);
        for (ResourceLocation kind : List.of(TRIAL, TRIAL, OTHER)) {
            helper.assertTrue(LootBags.give(server, player.getUUID(), kind), "given");
        }
        ItemStack held = player.getInventory().getItem(0);
        helper.assertTrue(held.getCount() == 2, "two of a kind are one stack: " + held);
        helper.assertTrue(bags(player, OTHER) == 1, "another kind is by itself");
        helper.assertTrue(held.getHoverName().getString().equals("Trial Bag"), "its name");
        helper.assertTrue(count(player, Items.DIAMOND) == 0, "still closed");

        player.getInventory().selected = 0;
        helper.assertTrue(use(player).consumesAction(), "opened");
        helper.assertTrue(bags(player, TRIAL) == 1, "one is left");
        helper.assertTrue(count(player, Items.DIAMOND) == 3, "its content");
        int first = count(player, Items.EMERALD);
        helper.assertTrue(first >= 1 && first <= 60, "by luck: " + first);
        use(player);
        helper.assertTrue(bags(player, TRIAL) == 0, "both opened");
        helper.assertTrue(count(player, Items.DIAMOND) == 6, "both contents");
        List<ItemEntity> fallen = atFeet(player);
        helper.assertTrue(fallen.isEmpty(), "nothing fell: " + fallen);
        leave(player);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void whatHasNoRoomFallsAtTheFeet(GameTestHelper helper) {
        ServerPlayer player = join(helper);
        for (int i = 0; i < player.getInventory().items.size(); i++) {
            player.getInventory().items.set(i, new ItemStack(Items.DIRT, 64));
        }
        LootBags.give(player.getServer(), player.getUUID(), TRIAL);
        helper.assertTrue(bags(player, TRIAL) == 0, "no room");
        List<ItemEntity> fallen = atFeet(player);
        helper.assertTrue(
                fallen.size() == 1 && Bags.kind(fallen.getFirst().getItem()).isPresent(),
                "the bag at their feet: " + fallen);
        helper.assertTrue(
                fallen.getFirst()
                        .saveWithoutId(new CompoundTag())
                        .getUUID("Owner")
                        .equals(player.getUUID()),
                "for them alone");
        player.setItemInHand(
                InteractionHand.MAIN_HAND, fallen.getFirst().getItem().copyWithCount(2));
        fallen.getFirst().discard();

        use(player);
        helper.assertTrue(bags(player, TRIAL) == 1, "opened");
        List<ItemStack> content = atFeet(player).stream().map(ItemEntity::getItem).toList();
        helper.assertTrue(
                content.stream().anyMatch(s -> s.is(Items.DIAMOND) && s.getCount() == 3)
                        && content.stream().anyMatch(s -> s.is(Items.EMERALD)),
                "the content at their feet: " + content);
        atFeet(player).forEach(Entity::discard);
        leave(player);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void theDeadGetTheirsAfterRespawning(GameTestHelper helper) {
        ServerPlayer player = join(helper);
        MinecraftServer server = player.getServer();
        ServerPlayer[] now = {player};
        player.kill();
        LootBags.give(server, player.getUUID(), TRIAL);
        LootBags.give(server, player.getUUID(), TRIAL);
        helper.runAfterDelay(
                DELIVERED,
                () -> {
                    helper.assertTrue(bags(player, TRIAL) == 0, "not on the death screen");
                    helper.assertTrue(
                            BagStore.of(server).of(player.getUUID()).equals(Map.of(TRIAL, 2)),
                            "waiting");
                    now[0] =
                            server.getPlayerList()
                                    .respawn(player, false, Entity.RemovalReason.KILLED);
                });
        helper.runAfterDelay(
                2 * DELIVERED,
                () -> {
                    helper.assertTrue(bags(now[0], TRIAL) == 2, "after respawning");
                    helper.assertTrue(
                            BagStore.of(server).of(player.getUUID()).isEmpty(), "only once");
                    leave(now[0]);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void whoIsAwayGetsTheirsOnReturning(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerPlayer player = join(helper);
        GameProfile profile = player.getGameProfile();
        leave(player);
        LootBags.give(server, profile.getId(), TRIAL);
        ServerPlayer back = join(helper, profile);
        helper.runAfterDelay(
                DELIVERED,
                () -> {
                    helper.assertTrue(bags(back, TRIAL) == 1, "the bag");
                    leave(back);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aRestartLosesNone(GameTestHelper helper) throws IOException {
        MinecraftServer server = helper.getLevel().getServer();
        UUID away = UUID.randomUUID();
        LootBags.give(server, away, TRIAL);
        LootBags.give(server, away, TRIAL);
        LootBags.give(server, away, OTHER);
        UUID winner = UUID.randomUUID();
        LootBags.victory(server, winner, TRIAL, id("swarm"));
        LootBags.victory(server, winner, TRIAL, id("other"));
        Path folder = Files.createTempDirectory("slop-bags");
        DimensionDataStorage out = storage(helper, folder);
        BagStore store = BagStore.of(server);
        helper.assertTrue(store.isDirty(), "will be saved");
        out.set(BagStore.NAME, store);
        out.save();
        store.setDirty();
        BagStore read = storage(helper, folder).computeIfAbsent(BagStore.FACTORY, BagStore.NAME);
        helper.assertTrue(
                read.of(winner).equals(Map.of(TRIAL, 2))
                        && read.save(new CompoundTag(), helper.getLevel().registryAccess())
                                        .getCompound("players")
                                        .getCompound(winner.toString())
                                        .size()
                                == 2,
                "shared bag lost its event");
        helper.assertTrue(
                read != store && read.of(away).equals(Map.of(TRIAL, 2, OTHER, 1)),
                "read from disk: " + read.of(away));
        try (var files = Files.list(folder)) {
            files.forEach(file -> file.toFile().delete());
        }
        Files.delete(folder);
        helper.succeed();
    }

    private static DimensionDataStorage storage(GameTestHelper helper, Path folder) {
        return new DimensionDataStorage(
                folder.toFile(),
                helper.getLevel().getServer().getFixerUpper(),
                helper.getLevel().registryAccess());
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void whatIsMissingGivesNothingAndTakesNothing(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerPlayer player = join(helper);
        for (String kind : List.of("broken", "nobody_made_it")) {
            helper.assertTrue(!LootBags.exists(id(kind)), kind);
            helper.assertTrue(!LootBags.give(server, player.getUUID(), id(kind)), kind);
        }
        helper.assertTrue(player.getInventory().isEmpty(), "nothing given");
        LootBags.give(server, player.getUUID(), id("no_table"));
        use(player);
        helper.assertTrue(bags(player, id("no_table")) == 1, "a bag that can't open is kept");
        // An ordinary trial key is none of ours.
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.TRIAL_KEY));
        helper.assertTrue(!use(player).consumesAction(), "a trial key");
        leave(player);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theContentIsOnlyLuck(GameTestHelper helper) {
        ServerPlayer player = join(helper);
        String first = draw(player, TRIAL, 1).toString();
        helper.assertTrue(
                first.equals(draw(player, TRIAL, 1).toString()), "the same luck, the same");
        helper.assertTrue(
                !first.equals(draw(player, TRIAL, 355).toString()), "other luck, another");
        leave(player);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void gearIsAskedForThroughTheCore(GameTestHelper helper) {
        ServerPlayer player = join(helper);
        List<Item> found = draw(player, OTHER, 1).stream().map(ItemStack::getItem).toList();
        // Other tests' providers may add more.
        helper.assertTrue(
                found.getFirst() == Items.FLINT
                        && found.containsAll(List.of(Items.TRIDENT, Items.BONE)),
                "the table's and all of the gear: " + found);
        found = draw(player, id("no_gear"), 1).stream().map(ItemStack::getItem).toList();
        helper.assertTrue(found.equals(List.of(Items.FLINT)), "never: " + found);
        leave(player);
        helper.succeed();
    }

    private static List<ItemStack> draw(ServerPlayer player, ResourceLocation kind, long seed) {
        return Bags.draw(player, kind, RandomSource.create(seed)).orElseThrow();
    }
}
