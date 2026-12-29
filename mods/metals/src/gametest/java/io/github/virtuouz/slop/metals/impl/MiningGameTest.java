package io.github.virtuouz.slop.metals.impl;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundBlockDestructionPacket;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Mining as the server sees it, with real players and what is sent to them. */
public final class MiningGameTest implements FabricGameTest {
    private static final BlockPos ORE = new BlockPos(3, 2, 3);
    // Longer than a bare hand needs for any ore of the game.
    private static final int LONG = 3000;

    static final class Miner implements AutoCloseable {
        private final GameTestHelper helper;
        private final EmbeddedChannel sent;
        private final ServerPlayer player;

        Miner(GameTestHelper helper, String tool) {
            this.helper = helper;
            var server = helper.getLevel().getServer();
            GameProfile profile = new GameProfile(UUID.randomUUID(), "miner");
            CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
            player =
                    new ServerPlayer(
                            server, helper.getLevel(), profile, cookie.clientInformation());
            Connection connection = new Connection(PacketFlow.SERVERBOUND);
            sent = new EmbeddedChannel(connection);
            server.getPlayerList().placeNewPlayer(connection, player, cookie);
            player.setGameMode(GameType.SURVIVAL);
            player.setPos(helper.absoluteVec(new Vec3(3.5, 2, 1.5)));
            hold(tool);
            sent.outboundMessages().clear();
        }

        ServerPlayer player() {
            return player;
        }

        private void hold(String tool) {
            player.getInventory().setItem(player.getInventory().selected, stack(tool));
        }

        private void act(Action action) {
            player.gameMode.handleBlockBreakAction(
                    helper.absolutePos(ORE),
                    action,
                    Direction.NORTH,
                    helper.getLevel().getMaxBuildHeight(),
                    0);
        }

        /** Holds the button for as long as it takes, or for very long. */
        private void mine() {
            act(Action.START_DESTROY_BLOCK);
            for (int i = 0; i < LONG; i++) {
                player.gameMode.tick();
            }
            act(Action.STOP_DESTROY_BLOCK);
            player.gameMode.tick();
        }

        private <T> List<T> sent(Class<T> type, Predicate<T> which) {
            return sent.outboundMessages().stream()
                    .filter(type::isInstance)
                    .map(type::cast)
                    .filter(which)
                    .toList();
        }

        private List<String> texts() {
            return sent(ClientboundSystemChatPacket.class, ClientboundSystemChatPacket::overlay)
                    .stream()
                    .map(packet -> packet.content().toString())
                    .toList();
        }

        @Override
        public void close() {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
    }

    private static ItemStack stack(String id) {
        return id.isEmpty() ? ItemStack.EMPTY : ChainGameTest.stack(id);
    }

    private static void place(GameTestHelper helper, String block) {
        helper.setBlock(ORE, ChainGameTest.state(block));
    }

    /** What lies there, as {@code 2 minecraft:raw_iron}. Takes it away. */
    private static List<String> drops(GameTestHelper helper) {
        List<String> found = new ArrayList<>();
        AABB around = new AABB(helper.absolutePos(ORE)).inflate(3);
        for (ItemEntity item :
                helper.getLevel().getEntitiesOfClass(ItemEntity.class, around, item -> true)) {
            ItemStack stack = item.getItem();
            found.add(stack.getCount() + " " + BuiltInRegistries.ITEM.getKey(stack.getItem()));
            item.discard();
        }
        return found;
    }

    private static void stays(GameTestHelper helper, String tool, String block) {
        place(helper, block);
        BlockState before = helper.getBlockState(ORE);
        try (Miner miner = new Miner(helper, tool)) {
            miner.mine();
            String what = tool + " on " + block;
            helper.assertTrue(helper.getBlockState(ORE) == before, what + " broke it");
            // As a mod does that breaks several blocks at once.
            helper.assertFalse(
                    miner.player.gameMode.destroyBlock(helper.absolutePos(ORE)),
                    what + " broke it at once");
            helper.assertTrue(helper.getBlockState(ORE) == before, what + " broke it at once");
            helper.assertValueEqual(drops(helper), List.of(), "drops of " + what);
            ItemStack held = miner.player.getMainHandItem();
            helper.assertValueEqual(held.getDamageValue(), 0, "wear of " + what);
        }
    }

    private static void breaks(GameTestHelper helper, String tool, String block, String drop) {
        place(helper, block);
        try (Miner miner = new Miner(helper, tool)) {
            miner.mine();
            String what = tool + " on " + block;
            helper.assertTrue(helper.getBlockState(ORE).isAir(), what + " left it");
            List<String> drops = drops(helper);
            if (drop.isEmpty()) {
                helper.assertValueEqual(drops, List.of(), "drops of " + what);
            } else {
                helper.assertTrue(
                        drops.size() == 1 && drops.getFirst().endsWith(" " + drop),
                        what + " dropped " + drops);
            }
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theWrongPickaxeLosesNoOre(GameTestHelper helper) {
        stays(helper, "minecraft:wooden_pickaxe", "minecraft:copper_ore");
        stays(helper, "minecraft:stone_pickaxe", "minecraft:iron_ore");
        stays(helper, "minecraft:stone_pickaxe", "minecraft:raw_iron_block");
        stays(helper, "minecraft:golden_pickaxe", "minecraft:deepslate_iron_ore");
        stays(helper, "", "minecraft:iron_ore");
        stays(helper, "slop_metals:copper_pickaxe", "slop_metals:silver_ore");
        stays(helper, "minecraft:iron_pickaxe", "minecraft:diamond_ore");
        stays(helper, "slop_metals_test:own_tag_pickaxe", "minecraft:deepslate_diamond_ore");
        stays(helper, "slop_metals:steel_pickaxe", "minecraft:ancient_debris");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theRightPickaxeGetsTheOre(GameTestHelper helper) {
        breaks(helper, "minecraft:stone_pickaxe", "minecraft:copper_ore", "minecraft:raw_copper");
        breaks(helper, "minecraft:stone_pickaxe", "slop_metals:tin_ore", "slop_metals:raw_tin");
        breaks(helper, "slop_metals:copper_pickaxe", "minecraft:iron_ore", "minecraft:raw_iron");
        breaks(
                helper,
                "minecraft:iron_pickaxe",
                "slop_metals:deepslate_silver_ore",
                "slop_metals:raw_silver");
        breaks(helper, "slop_metals:steel_pickaxe", "minecraft:diamond_ore", "minecraft:diamond");
        breaks(
                helper,
                "slop_metals:steel_pickaxe",
                "slop_metals:cobalt_ore",
                "slop_metals:raw_cobalt");
        breaks(
                helper,
                "slop_metals:steel_pickaxe",
                "slop_metals:deepslate_bloodiron_ore",
                "slop_metals:raw_bloodiron");
        breaks(
                helper,
                "slop_metals_test:raised_pickaxe",
                "minecraft:diamond_ore",
                "minecraft:diamond");
        breaks(
                helper,
                "minecraft:diamond_pickaxe",
                "minecraft:ancient_debris",
                "minecraft:ancient_debris");
        for (String block :
                List.of(
                        "tin_block",
                        "silver_block",
                        "bronze_block",
                        "steel_block",
                        "cobalt_block",
                        "bloodiron_block",
                        "raw_cobalt_block",
                        "raw_bloodiron_block",
                        "raw_tin_block",
                        "raw_silver_block")) {
            String id = "slop_metals:" + block;
            breaks(helper, "minecraft:iron_pickaxe", id, id);
        }
        helper.succeed();
    }

    /** What was slow and gave nothing before still is, unless it is an ore. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void otherBlocksBreakAsEver(GameTestHelper helper) {
        breaks(helper, "", "minecraft:iron_block", "");
        breaks(helper, "minecraft:stone_pickaxe", "minecraft:hopper", "minecraft:hopper");
        breaks(helper, "minecraft:stone_pickaxe", "minecraft:lantern", "minecraft:lantern");
        breaks(
                helper,
                "minecraft:iron_pickaxe",
                "minecraft:diamond_block",
                "minecraft:diamond_block");
        breaks(helper, "", "minecraft:coal_ore", "");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void withoutGatesStoneMinesIron(GameTestHelper helper) {
        ChainGameTest.without(() -> {
            breaks(helper, "minecraft:stone_pickaxe", "minecraft:iron_ore", "minecraft:raw_iron");
            breaks(helper, "minecraft:iron_pickaxe", "minecraft:diamond_ore", "minecraft:diamond");
            breaks(helper, "minecraft:wooden_pickaxe", "minecraft:iron_ore", "");
        });
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void silkTouchTakesTheOreItself(GameTestHelper helper) {
        for (String ore : List.of("tin_ore", "deepslate_silver_ore")) {
            place(helper, "slop_metals:" + ore);
            try (Miner miner = new Miner(helper, "minecraft:iron_pickaxe")) {
                miner.player
                        .getMainHandItem()
                        .enchant(
                                helper.getLevel()
                                        .registryAccess()
                                        .registryOrThrow(Registries.ENCHANTMENT)
                                        .getHolderOrThrow(Enchantments.SILK_TOUCH),
                                1);
                miner.mine();
            }
            helper.assertValueEqual(drops(helper), List.of("1 slop_metals:" + ore), "drops");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theTextComesOnceAndSparksWithEachHit(GameTestHelper helper) {
        place(helper, "minecraft:iron_ore");
        try (Miner miner = new Miner(helper, "minecraft:stone_pickaxe")) {
            for (int i = 0; i < 20; i++) {
                miner.act(Action.START_DESTROY_BLOCK);
                miner.act(Action.ABORT_DESTROY_BLOCK);
            }
            List<String> texts = miner.texts();
            helper.assertValueEqual(texts.size(), 1, "texts");
            helper.assertTrue(
                    texts.getFirst().contains("slop_metals.needs")
                            && texts.getFirst().contains("copper_pickaxe"),
                    "It names the pickaxe: " + texts);
            // Two kinds of particles, and all twenty hits in one tick strike them once.
            helper.assertValueEqual(
                    miner.sent(ClientboundLevelParticlesPacket.class, packet -> true).size(),
                    2,
                    "sparks");
            // Another ore needs another pickaxe, which is news.
            place(helper, "minecraft:diamond_ore");
            miner.act(Action.START_DESTROY_BLOCK);
            helper.assertTrue(
                    miner.texts().size() == 2 && miner.texts().getLast().contains("steel_pickaxe"),
                    "It names steel: " + miner.texts());
        }
        try (Miner miner = new Miner(helper, "")) {
            miner.act(Action.START_DESTROY_BLOCK);
            helper.assertValueEqual(miner.texts().size(), 1, "texts for a bare hand");
            helper.assertValueEqual(
                    miner.sent(ClientboundLevelParticlesPacket.class, packet -> true).size(),
                    0,
                    "sparks of a bare hand");
        }
        try (Miner miner = new Miner(helper, "slop_metals:steel_pickaxe")) {
            miner.act(Action.START_DESTROY_BLOCK);
            helper.assertValueEqual(miner.texts().size(), 0, "texts for the right pickaxe");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void nobodySeesCracksWhereNothingBreaks(GameTestHelper helper) {
        place(helper, "minecraft:iron_ore");
        try (Miner miner = new Miner(helper, "minecraft:stone_pickaxe");
                Miner other = new Miner(helper, "")) {
            BlockPos at = helper.absolutePos(ORE);
            BlockState state = helper.getBlockState(ORE);
            helper.assertValueEqual(
                    state.getDestroyProgress(miner.player, helper.getLevel(), at),
                    0F,
                    "progress, which the player's game asks for too");
            miner.act(Action.START_DESTROY_BLOCK);
            for (int i = 0; i < 100; i++) {
                miner.player.gameMode.tick();
            }
            Predicate<ClientboundBlockDestructionPacket> shown =
                    packet -> packet.getProgress() >= 0 && packet.getPos().equals(at);
            helper.assertValueEqual(
                    other.sent(ClientboundBlockDestructionPacket.class, shown).size(),
                    0,
                    "cracks seen by others");
            miner.hold("slop_metals:copper_pickaxe");
            miner.act(Action.START_DESTROY_BLOCK);
            for (int i = 0; i < 20; i++) {
                miner.player.gameMode.tick();
            }
            helper.assertTrue(
                    !other.sent(ClientboundBlockDestructionPacket.class, shown).isEmpty(),
                    "Others see the cracks of the right pickaxe");
            // The time with the weak pickaxe doesn't count.
            helper.assertFalse(helper.getBlockState(ORE).isAir(), "It broke at once");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void creativePlayersBreakEverything(GameTestHelper helper) {
        place(helper, "minecraft:ancient_debris");
        try (Miner miner = new Miner(helper, "")) {
            miner.player.setGameMode(GameType.CREATIVE);
            miner.act(Action.START_DESTROY_BLOCK);
            helper.assertTrue(helper.getBlockState(ORE).isAir(), "It is still there");
            helper.assertValueEqual(miner.texts().size(), 0, "texts");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void explosionsAndPistonsDoAsEver(GameTestHelper helper) {
        place(helper, "minecraft:iron_ore");
        Vec3 at = helper.absoluteVec(new Vec3(3.5, 3.5, 3.5));
        helper.getLevel().explode(null, at.x, at.y, at.z, 2, Level.ExplosionInteraction.TNT);
        helper.assertTrue(helper.getBlockState(ORE).isAir(), "The ore withstood");
        helper.assertValueEqual(drops(helper), List.of("1 minecraft:raw_iron"), "drops");
        place(helper, "minecraft:diamond_ore");
        BlockPos piston = ORE.west();
        helper.setBlock(piston.below(), Blocks.REDSTONE_BLOCK);
        helper.setBlock(
                piston,
                Blocks.PISTON
                        .defaultBlockState()
                        .setValue(DirectionalBlock.FACING, Direction.EAST));
        helper.succeedWhenBlockPresent(Blocks.DIAMOND_ORE, ORE.east());
    }

    /** Nothing about our tools surprises what looks at components or tags. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void ourToolsStandBetweenTheirNeighbors(GameTestHelper helper) {
        between(helper, "minecraft:stone", "slop_metals:copper", "minecraft:iron");
        between(helper, "minecraft:iron", "slop_metals:steel", "minecraft:diamond");
        helper.succeed();
    }

    /** Each has something over diamond, but over its whole life none digs as much. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void noNewMetalDigsBetterThanDiamond(GameTestHelper helper) {
        for (String metal : List.of("cobalt", "bloodiron")) {
            for (String tool : List.of("pickaxe", "axe", "shovel", "hoe")) {
                ItemStack ours = stack("slop_metals:" + metal + "_" + tool);
                ItemStack diamond = stack("minecraft:diamond_" + tool);
                helper.assertTrue(
                        fastest(ours) * ours.getMaxDamage()
                                < 0.95 * fastest(diamond) * diamond.getMaxDamage(),
                        ours + " digs more than diamond");
                helper.assertTrue(
                        fastest(ours) > fastest(diamond)
                                || ours.getItem().getEnchantmentValue()
                                        > diamond.getItem().getEnchantmentValue(),
                        ours + " has nothing of its own");
                helper.assertValueEqual(
                        ours.get(DataComponents.ATTRIBUTE_MODIFIERS),
                        diamond.get(DataComponents.ATTRIBUTE_MODIFIERS),
                        "blow of " + ours);
            }
        }
        helper.succeed();
    }

    private static void between(GameTestHelper helper, String low, String ours, String high) {
        for (String tool : List.of("pickaxe", "axe", "shovel", "hoe")) {
            ItemStack below = stack(low + "_" + tool);
            ItemStack middle = stack(ours + "_" + tool);
            ItemStack above = stack(high + "_" + tool);
            helper.assertTrue(
                    below.getMaxDamage() < middle.getMaxDamage()
                            && middle.getMaxDamage() < above.getMaxDamage(),
                    "Durability of " + middle);
            float slow = fastest(below);
            float speed = fastest(middle);
            helper.assertTrue(slow < speed && speed < fastest(above), "Speed of " + middle);
            helper.assertValueEqual(
                    middle.get(DataComponents.ATTRIBUTE_MODIFIERS),
                    below.get(DataComponents.ATTRIBUTE_MODIFIERS),
                    "blow of " + middle);
            helper.assertTrue(
                    middle.is(
                            net.minecraft.tags.TagKey.create(
                                    Registries.ITEM,
                                    ResourceLocation.withDefaultNamespace(tool + "s"))),
                    middle + " is in its tag");
        }
    }

    private static float fastest(ItemStack stack) {
        return (float)
                stack.get(DataComponents.TOOL).rules().stream()
                        .mapToDouble(rule -> rule.speed().orElse(0F))
                        .max()
                        .orElse(0);
    }
}
