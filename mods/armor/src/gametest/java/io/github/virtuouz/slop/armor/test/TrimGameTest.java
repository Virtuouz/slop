package io.github.virtuouz.slop.armor.test;

import static io.github.virtuouz.slop.armor.test.TestArmor.near;

import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.api.trim.Trims;
import io.github.virtuouz.slop.armor.impl.ArmorConfig;
import io.github.virtuouz.slop.armor.impl.ArmorRegistries;
import io.github.virtuouz.slop.armor.impl.trim.NightEyes;
import io.github.virtuouz.slop.armor.impl.trim.PatternData;
import io.github.virtuouz.slop.armor.impl.trim.TrimTooltip;
import io.github.virtuouz.slop.armor.impl.trim.TrimsMessage;
import io.github.virtuouz.slop.armor.impl.trim.UseWalk;
import io.github.virtuouz.slop.core.api.gear.effect.Effects;
import io.github.virtuouz.slop.core.api.perf.Perf;
import io.github.virtuouz.slop.core.impl.perf.Recorder;
import io.github.virtuouz.slop.core.impl.perf.Snapshot;
import io.netty.channel.embedded.EmbeddedChannel;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.fabric.impl.networking.RegistrationPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.piglin.PiglinAi;
import net.minecraft.world.entity.monster.piglin.PiglinBrute;
import net.minecraft.world.entity.monster.piglin.PiglinBruteAi;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.armortrim.ArmorTrim;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** What trims do: each pattern, how pieces count together, and when materials help. */
public final class TrimGameTest implements FabricGameTest {
    private static final List<String> BUILT =
            List.of(
                    "shaper",
                    "coast",
                    "sentry",
                    "ward",
                    "host",
                    "eye",
                    "snout",
                    "flow",
                    "vex",
                    "spire",
                    "dune",
                    "tide",
                    "wild",
                    "rib",
                    "bolt",
                    "raiser",
                    "silence",
                    "wayfinder",
                    "slop_bosses:morwenna",
                    "slop_bosses:celophane",
                    "slop_bosses:aveline",
                    "slop_bosses:ondine",
                    "slop_bosses:frater",
                    "slop_bosses:bula");
    // Does nothing for the pattern, so that only the pieces count.
    private static final String PLAIN = "slop_armor_test:plain";
    private static final Vec3 AT = new Vec3(4, 2, 4);

    // The mock server player is what menus and equipment need. Only the test ticks them.
    @SuppressWarnings("removal")
    static ServerPlayer player(GameTestHelper helper, Vec3 at) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.setInvulnerable(false);
        player.setPos(helper.absoluteVec(at));
        // Nothing hurts a player who has just joined.
        for (int i = 0; i < 70; i++) {
            player.tick();
        }
        // Not at full health and without levels, so that no material helps by accident.
        player.setHealth(10);
        return player;
    }

    private static ItemStack trimmed(
            GameTestHelper helper, int slot, String pattern, String material) {
        ItemStack stack = new ItemStack(TestArmor.NETHERITE.get(slot));
        stack.set(DataComponents.TRIM, trim(helper, pattern, material));
        return stack;
    }

    static ArmorTrim trim(GameTestHelper helper, String pattern, String material) {
        var registries = helper.getLevel().registryAccess();
        return new ArmorTrim(
                registries
                        .registryOrThrow(Registries.TRIM_MATERIAL)
                        .getHolderOrThrow(
                                ResourceKey.create(
                                        Registries.TRIM_MATERIAL,
                                        ResourceLocation.parse(material))),
                registries
                        .registryOrThrow(Registries.TRIM_PATTERN)
                        .getHolderOrThrow(
                                ResourceKey.create(
                                        Registries.TRIM_PATTERN, ResourceLocation.parse(pattern))));
    }

    /** Puts on these patterns from the head down, null for a bare slot. */
    private static void wear(
            GameTestHelper helper, ServerPlayer player, String material, String... patterns) {
        for (int i = 0; i < 4; i++) {
            player.setItemSlot(
                    TestArmor.SLOTS.get(i),
                    i < patterns.length && patterns[i] != null
                            ? trimmed(helper, i, patterns[i], material)
                            : ItemStack.EMPTY);
        }
        player.doTick();
    }

    static void alike(GameTestHelper helper, ServerPlayer player, String pattern, int pieces) {
        String[] patterns = new String[4];
        for (int i = 0; i < pieces; i++) {
            patterns[i] = pattern;
        }
        wear(helper, player, PLAIN, patterns);
    }

    private static void step(
            GameTestHelper helper, Player player, String pattern, int wanted, String when) {
        int found = Trims.step(player, ResourceLocation.parse(pattern));
        helper.assertTrue(
                found == wanted, when + ": " + pattern + " at " + found + ", not " + wanted);
    }

    static void gone(GameTestHelper helper, ServerPlayer... players) {
        for (ServerPlayer player : players) {
            player.getInventory().clearContent();
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
    }

    // Counting

    @GameTest(template = EMPTY_STRUCTURE)
    public void piecesOfOnePatternCountTogether(GameTestHelper helper) {
        ServerPlayer player = player(helper, AT);
        ServerPlayer other = player(helper, AT);
        for (int pieces = 1; pieces <= 4; pieces++) {
            alike(helper, player, "ward", pieces);
            step(helper, player, "ward", pieces, pieces + " pieces");
        }
        step(helper, other, "ward", 0, "Somebody else");
        wear(helper, other, PLAIN, "ward", "coast", "coast", null);
        step(helper, other, "ward", 1, "Mixed");
        step(helper, other, "coast", 2, "Mixed");
        step(helper, player, "ward", 4, "Next to somebody in others");
        alike(helper, player, "ward", 0);
        step(helper, player, "ward", 0, "Taken off");
        step(helper, other, "coast", 2, "After somebody else took theirs off");
        gone(helper, player, other);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "armor_config")
    public void everyPatternCanBeSwitchedOff(GameTestHelper helper) {
        ServerPlayer player = player(helper, AT);
        ArmorConfig before = ArmorConfig.file().get();
        var registries = helper.getLevel().registryAccess();
        try {
            for (String pattern : BUILT) {
                ResourceLocation id = ResourceLocation.parse(pattern);
                settings(before, trims(true));
                alike(helper, player, pattern, 4);
                step(helper, player, pattern, 4, "On");
                helper.assertTrue(
                        !TrimTooltip.trim(trim(helper, pattern, "iron"), registries).isEmpty(),
                        "No tooltip for " + pattern);
                for (var off : List.of(trims(true, id), trims(false))) {
                    settings(before, off);
                    alike(helper, player, pattern, 3);
                    step(helper, player, pattern, 0, "Off");
                    helper.assertTrue(
                            TrimTooltip.trim(trim(helper, pattern, "iron"), registries).isEmpty(),
                            "The tooltip promises " + pattern);
                }
            }
        } finally {
            ArmorConfig.file().save(before);
        }
        gone(helper, player);
        helper.succeed();
    }

    /** What is worn follows a reload within a second, without taking it off. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "armor_config_worn")
    public void wornTrimsFollowTheSettings(GameTestHelper helper) {
        ServerPlayer player = player(helper, AT);
        ArmorConfig before = ArmorConfig.file().get();
        alike(helper, player, "ward", 2);
        settings(before, trims(false));
        helper.runAfterDelay(
                22,
                () -> {
                    int off = Trims.step(player, ResourceLocation.parse("ward"));
                    ArmorConfig.file().save(before);
                    helper.assertTrue(off == 0, "Still at " + off);
                });
        helper.runAfterDelay(
                44,
                () -> {
                    step(helper, player, "ward", 2, "On again");
                    gone(helper, player);
                    helper.succeed();
                });
    }

    private static ArmorConfig.Trims trims(boolean enabled, ResourceLocation... disabled) {
        return new ArmorConfig.Trims(enabled, List.of(disabled), 160, 32, 4096);
    }

    private static void settings(ArmorConfig config, ArmorConfig.Trims trims) {
        ArmorConfig.file()
                .save(
                        new ArmorConfig(
                                config.version(),
                                config.enabled(),
                                config.found(),
                                config.effects(),
                                config.chances(),
                                config.excluded(),
                                config.gemsPerPiece(),
                                config.rerollMaterials(),
                                config.rerollLevels(),
                                config.weight(),
                                trims,
                                config.freePieces(),
                                config.gemChests()));
    }

    // Materials

    @GameTest(template = EMPTY_STRUCTURE)
    public void ironAndNetheriteGoByThePieces(GameTestHelper helper) {
        ServerPlayer player = player(helper, AT);
        wear(helper, player, "iron", "ward");
        step(helper, player, "ward", 2, "The only piece, in iron");
        wear(helper, player, "iron", "ward", "ward");
        step(helper, player, "ward", 2, "Two in iron");
        wear(helper, player, "iron", "ward", "coast");
        step(helper, player, "ward", 2, "One of each in iron");
        step(helper, player, "coast", 2, "One of each in iron");
        wear(helper, player, "netherite", "ward", "ward", "ward");
        step(helper, player, "ward", 3, "Three in netherite");
        wear(helper, player, "netherite", "ward", "ward", "ward", "ward");
        step(helper, player, "ward", 5, "Four in netherite");
        gone(helper, player);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void severalMaterialsHelpOnlyOnce(GameTestHelper helper) {
        ServerPlayer player = player(helper, AT);
        player.setHealth(player.getMaxHealth());
        player.setExperienceLevels(30);
        player.setItemSlot(TestArmor.SLOTS.get(0), trimmed(helper, 0, "ward", "amethyst"));
        player.setItemSlot(TestArmor.SLOTS.get(1), trimmed(helper, 1, "ward", "lapis"));
        player.doTick();
        step(helper, player, "ward", 3, "Two pieces, both materials");
        gone(helper, player);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aMaterialLingersForThreeSeconds(GameTestHelper helper) {
        ServerPlayer player = player(helper, AT);
        player.setHealth(player.getMaxHealth());
        wear(helper, player, "amethyst", "ward");
        step(helper, player, "ward", 2, "At full health");
        player.setHealth(5);
        helper.runAfterDelay(35, () -> step(helper, player, "ward", 2, "Hurt just now"));
        helper.runAfterDelay(
                85,
                () -> {
                    step(helper, player, "ward", 1, "Hurt four seconds ago");
                    gone(helper, player);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void eachMaterialHasItsCondition(GameTestHelper helper) {
        ServerPlayer player = player(helper, AT);
        Vec3 here = player.position();

        player.setPos(here.x, 20, here.z);
        helps(helper, player, "diamond", false, "Above height 0");
        player.setPos(here.x, -20, here.z);
        helps(helper, player, "diamond", true, "Below height 0");
        player.setPos(here);

        helps(helper, player, "lapis", false, "Without levels");
        player.setExperienceLevels(29);
        helps(helper, player, "lapis", false, "With 29 levels");
        player.setExperienceLevels(30);
        helps(helper, player, "lapis", true, "With 30 levels");

        helps(helper, player, "quartz", false, "In the Overworld");

        helps(helper, player, "gold", false, "Hungry");
        player.eat(player.level(), new ItemStack(Items.BREAD));
        helps(helper, player, "gold", false, "After bread");
        player.eat(player.level(), new ItemStack(Items.GOLDEN_CARROT));
        helps(helper, player, "gold", true, "After a golden carrot");

        helps(helper, player, "redstone", false, "In peace");
        Mob cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(2, 2, 2));
        cow.hurt(player.damageSources().playerAttack(player), 1);
        helps(helper, player, "redstone", false, "After hitting a cow");
        Mob zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(2, 2, 2));
        zombie.hurt(player.damageSources().playerAttack(player), 1000);
        helps(helper, player, "redstone", true, "After killing a zombie at once");
        gone(helper, player);
        helper.succeed();
    }

    /** Away from the other tests, whose players would keep this one company. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "trim_company")
    public void emeraldLikesCompanyAndCopperTheSky(GameTestHelper helper) {
        ServerPlayer player = player(helper, AT);
        helps(helper, player, "emerald", false, "Alone");
        Wolf wolf = helper.spawnWithNoFreeWill(EntityType.WOLF, new BlockPos(2, 2, 2));
        helps(helper, player, "emerald", false, "Next to a wild wolf");
        wolf.tame(player);
        helps(helper, player, "emerald", true, "Next to an own wolf");
        wolf.discard();
        ServerPlayer friend = player(helper, new Vec3(1, 2, 1));
        helps(helper, player, "emerald", true, "Next to another player");
        friend.setPos(friend.position().add(100, 0, 0));
        helps(helper, player, "emerald", false, "Far from everyone");

        Vec3 here = player.position();
        player.setPos(here.x, helper.getLevel().getMaxBuildHeight() + 5, here.z);
        helps(helper, player, "copper", true, "High above everything");
        player.setPos(here.x, helper.getLevel().getMinBuildHeight() + 0.5, here.z);
        helps(helper, player, "copper", false, "In the ground");
        gone(helper, player, friend);
        helper.succeed();
    }

    /** With a fresh start, as what helped a moment ago would linger. */
    private static void helps(
            GameTestHelper helper,
            ServerPlayer player,
            String material,
            boolean wanted,
            String when) {
        Vec3 at = player.position();
        wear(helper, player, material);
        wear(helper, player, material, "ward", "ward");
        player.setPos(at);
        step(helper, player, "ward", wanted ? 3 : 2, when + ", in " + material);
    }

    // Patterns

    @GameTest(template = EMPTY_STRUCTURE)
    public void shaperReachesFarther(GameTestHelper helper) {
        ServerPlayer player = player(helper, AT);
        double before = player.blockInteractionRange();
        double hits = player.entityInteractionRange();
        alike(helper, player, "shaper", 1);
        helper.runAfterDelay(
                2,
                () -> {
                    near(helper, player.blockInteractionRange() - before, 1, "One piece");
                    alike(helper, player, "shaper", 4);
                });
        helper.runAfterDelay(
                4,
                () -> {
                    near(helper, player.blockInteractionRange() - before, 3, "Four pieces");
                    near(helper, player.entityInteractionRange(), hits, "Reach of a sword");
                    alike(helper, player, "shaper", 0);
                });
        helper.runAfterDelay(
                6,
                () -> {
                    near(helper, player.blockInteractionRange(), before, "Taken off");
                    gone(helper, player);
                    helper.succeed();
                });
    }

    /** Village water runs through a test that has no ground of its own, and carries items away. */
    private static void floor(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
    }

    private static ItemEntity drop(GameTestHelper helper, Item item, double x, double z) {
        Vec3 at = helper.absoluteVec(new Vec3(x, 2, z));
        ItemEntity entity =
                new ItemEntity(helper.getLevel(), at.x, at.y, at.z, new ItemStack(item), 0, 0, 0);
        entity.setNoPickUpDelay();
        helper.getLevel().addFreshEntity(entity);
        return entity;
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "trim_coast", timeoutTicks = 200)
    public void coastDrawsItemsIn(GameTestHelper helper) {
        floor(helper);
        ServerPlayer wearer = player(helper, new Vec3(1, 2, 1));
        ServerPlayer farther = player(helper, new Vec3(1, 2, 0));
        alike(helper, wearer, "coast", 1);
        alike(helper, farther, "coast", 4);
        ItemEntity near = drop(helper, Items.DIAMOND, 4.5, 1);
        ItemEntity far = drop(helper, Items.EMERALD, 1, 7.5);
        ItemEntity thrown = drop(helper, Items.STICK, 3.5, 3);
        thrown.setThrower(wearer);
        ItemEntity owned = drop(helper, Items.COAL, 3.5, 2);
        owned.setTarget(UUID.randomUUID());
        ItemEntity fresh = drop(helper, Items.BONE, 3, 3.5);
        fresh.setNeverPickUp();
        farther.setShiftKeyDown(true);
        Vec3 farAt = far.position();
        helper.onEachTick(() -> {
            wearer.doTick();
            farther.doTick();
        });
        helper.runAtTickTime(
                50,
                () -> {
                    helper.assertTrue(
                            wearer.getInventory().contains(new ItemStack(Items.DIAMOND)),
                            "The near one is still at " + near.position());
                    for (ItemEntity still : List.of(thrown, owned, fresh)) {
                        helper.assertTrue(
                                still.isAlive()
                                        && still.position().distanceTo(wearer.position()) > 2,
                                still.getItem() + " came");
                    }
                    // 6.5 away: too far for one piece, and the one with four sneaks.
                    helper.assertTrue(
                            far.isAlive()
                                    && far.position().subtract(farAt).horizontalDistance() < 0.1,
                            "The far one moved");
                    farther.setShiftKeyDown(false);
                });
        helper.runAtTickTime(
                110,
                () -> {
                    helper.assertTrue(
                            farther.getInventory().contains(new ItemStack(Items.EMERALD))
                                    || wearer.getInventory().contains(new ItemStack(Items.EMERALD)),
                            "The far one is still at " + far.position());
                    thrown.discard();
                    owned.discard();
                    fresh.discard();
                    gone(helper, wearer, farther);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void coastLeavesItemsToAFullInventory(GameTestHelper helper) {
        floor(helper);
        ServerPlayer player = player(helper, new Vec3(1, 2, 1));
        alike(helper, player, "coast", 4);
        for (int i = 0; i < 36; i++) {
            player.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
        }
        ItemEntity gem = drop(helper, Items.DIAMOND, 5, 1);
        Vec3 at = gem.position();
        helper.runAfterDelay(
                25,
                () -> {
                    helper.assertTrue(
                            gem.position().subtract(at).horizontalDistance() < 0.1, "It came");
                    gem.discard();
                    gone(helper, player);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void sentryWalksOnWhileUsing(GameTestHelper helper) {
        ServerPlayer player = player(helper, AT);
        use(helper, player, Items.BOW, 0.2, "Without the trim");
        alike(helper, player, "sentry", 1);
        use(helper, player, Items.BOW, 0.5, "One piece");
        alike(helper, player, "sentry", 4);
        for (Item item : List.of(Items.BREAD, Items.POTION, Items.CROSSBOW)) {
            use(helper, player, item, 0.8, "Four pieces, " + item);
        }
        use(helper, player, Items.SHIELD, 0.2, "A shield");
        gone(helper, player);
        helper.succeed();
    }

    private static void use(
            GameTestHelper helper, ServerPlayer player, Item item, double wanted, String when) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
        player.startUsingItem(InteractionHand.MAIN_HAND);
        near(helper, UseWalk.speed(player, 0.2F), wanted, when);
        player.stopUsingItem();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void wardShortensWhatHarms(GameTestHelper helper) {
        ServerPlayer player = player(helper, AT);
        ServerPlayer other = player(helper, AT);
        MobEffectInstance poison = new MobEffectInstance(MobEffects.POISON, 200);
        lasts(helper, player, poison, null, 200, "Without the trim");
        alike(helper, player, "ward", 1);
        lasts(helper, player, poison, null, 130, "One piece");
        lasts(helper, other, poison, null, 200, "Somebody else, from the same bottle");
        alike(helper, player, "ward", 4);
        lasts(helper, player, poison, null, 60, "Four pieces");
        lasts(
                helper,
                player,
                new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200),
                null,
                200,
                "A good one");
        lasts(
                helper,
                player,
                new MobEffectInstance(MobEffects.BAD_OMEN, 200),
                null,
                200,
                "An omen");
        lasts(
                helper,
                player,
                new MobEffectInstance(MobEffects.WEAKNESS, MobEffectInstance.INFINITE_DURATION),
                null,
                MobEffectInstance.INFINITE_DURATION,
                "One without end");
        Mob zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(2, 2, 2));
        lasts(helper, player, poison, zombie, 60, "From a zombie");
        Mob boss = helper.spawnWithNoFreeWill(EntityType.WITHER, new BlockPos(2, 2, 2));
        lasts(helper, player, poison, boss, 130, "From a boss, half as much");
        boss.discard();
        gone(helper, player, other);
        helper.succeed();
    }

    private static void lasts(
            GameTestHelper helper,
            ServerPlayer player,
            MobEffectInstance effect,
            Entity source,
            int wanted,
            String when) {
        player.addEffect(effect, source);
        duration(helper, player, effect.getEffect(), wanted, when);
        player.removeEffect(effect.getEffect());
    }

    private static void duration(
            GameTestHelper helper,
            ServerPlayer player,
            Holder<MobEffect> effect,
            int wanted,
            String when) {
        MobEffectInstance found = player.getEffect(effect);
        int ticks = found == null ? 0 : found.getDuration();
        helper.assertTrue(ticks == wanted, when + ": " + ticks + " ticks, not " + wanted);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "trim_host")
    public void hostSharesPotions(GameTestHelper helper) {
        ServerPlayer player = player(helper, AT);
        ServerPlayer near = player(helper, AT);
        ServerPlayer far = player(helper, AT);
        far.setPos(far.position().add(9, 0, 0));
        alike(helper, player, "host", 1);
        ItemStack swiftness = PotionContents.createItemStack(Items.POTION, Potions.SWIFTNESS);
        swiftness.finishUsingItem(helper.getLevel(), player);
        duration(helper, player, MobEffects.MOVEMENT_SPEED, 5040, "Who drinks");
        duration(helper, near, MobEffects.MOVEMENT_SPEED, 2520, "Who is near");
        duration(helper, far, MobEffects.MOVEMENT_SPEED, 0, "Who is far");
        near.removeAllEffects();
        player.removeAllEffects();

        PotionContents.createItemStack(Items.POTION, Potions.POISON)
                .finishUsingItem(helper.getLevel(), player);
        duration(helper, player, MobEffects.POISON, 900, "Poison");
        duration(helper, near, MobEffects.POISON, 0, "Poison is not shared");
        lasts(
                helper,
                player,
                new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200),
                null,
                200,
                "What wasn't drunk");

        PotionContents.createItemStack(Items.POTION, Potions.SWIFTNESS)
                .finishUsingItem(helper.getLevel(), near);
        duration(helper, near, MobEffects.MOVEMENT_SPEED, 3600, "Who has no such trim");
        gone(helper, player, near, far);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void eyeSeesInTheDarkAndCalmsEndermen(GameTestHelper helper) {
        ServerPlayer player = player(helper, new Vec3(1, 2, 1));
        EnderMan enderman = helper.spawnWithNoFreeWill(EntityType.ENDERMAN, new BlockPos(5, 2, 1));
        player.lookAt(
                net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,
                enderman.getEyePosition());
        helper.assertTrue(looks(enderman, player), "The player doesn't look at it");
        near(helper, NightEyes.sight(player), 0, "Without the trim");
        alike(helper, player, "eye", 1);
        helper.assertFalse(looks(enderman, player), "It minds");
        near(helper, NightEyes.sight(player), 0.4, "One piece");
        alike(helper, player, "eye", 4);
        near(helper, NightEyes.sight(player), 0.85, "Four pieces");
        player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100));
        near(helper, NightEyes.sight(player), 0, "In Darkness");
        alike(helper, player, "eye", 0);
        helper.assertTrue(looks(enderman, player), "It still doesn't mind");
        enderman.discard();
        gone(helper, player);
        helper.succeed();
    }

    private static boolean looks(EnderMan enderman, ServerPlayer player) {
        return (boolean) call(EnderMan.class, "isLookingAtMe", enderman, player);
    }

    /** The game's own methods that nobody else may call. */
    private static Object call(Class<?> in, String name, Object on, Object... values) {
        for (Method method : in.getDeclaredMethods()) {
            if (method.getName().equals(name) && method.getParameterCount() == values.length) {
                try {
                    method.setAccessible(true);
                    return method.invoke(on, values);
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            }
        }
        throw new IllegalStateException("There is no " + name);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void piglinsPaySnoutMore(GameTestHelper helper) {
        ServerPlayer player = player(helper, AT);
        ServerPlayer other = player(helper, AT);
        Piglin piglin = helper.spawnWithNoFreeWill(EntityType.PIGLIN, new BlockPos(2, 2, 2));
        piglin.setImmuneToZombification(true);
        helper.assertFalse(PiglinAi.isWearingGold(player), "Without the trim");
        alike(helper, player, "snout", 1);
        helper.assertTrue(PiglinAi.isWearingGold(player), "With the trim");
        helper.assertFalse(PiglinAi.isWearingGold(other), "Somebody else");

        // Mined gold and opened chests.
        PiglinAi.angerNearbyPiglins(player, false);
        helper.assertTrue(angry(piglin).isEmpty(), "Angry at the wearer");

        // By the player's own count, so taking the armor off and on starts nothing over.
        barter(helper, piglin, player, 1, "First");
        barter(helper, piglin, player, 1, "Second");
        alike(helper, player, "snout", 0);
        barter(helper, piglin, player, 1, "Without the trim");
        alike(helper, player, "snout", 1);
        barter(helper, piglin, other, 1, "Somebody else's");
        barter(helper, piglin, player, 1, "Third");
        barter(helper, piglin, player, 2, "Fourth");
        alike(helper, player, "snout", 4);
        barter(helper, piglin, player, 2, "Every one with four pieces");
        wear(helper, player, "netherite", "snout", "snout", "snout", "snout");
        barter(helper, piglin, player, 2, "Sixth, with the material");
        barter(helper, piglin, player, 2, "Seventh, with the material");
        barter(helper, piglin, player, 3, "Eighth, with the material");

        PiglinAi.angerNearbyPiglins(other, false);
        helper.assertTrue(
                angry(piglin).equals(Optional.of(other.getUUID())), "Calm for somebody else");
        piglin.discard();
        gone(helper, player, other);
        helper.succeed();
    }

    private static Optional<UUID> angry(AbstractPiglin piglin) {
        return piglin.getBrain().getMemory(MemoryModuleType.ANGRY_AT);
    }

    /** The game's table gives exactly one stack each time. */
    private static void barter(
            GameTestHelper helper, Piglin piglin, ServerPlayer player, int times, String which) {
        // The hand over with a full hand of gold, the way players do it.
        piglin.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        piglin.getBrain().eraseMemory(MemoryModuleType.ADMIRING_ITEM);
        piglin.getBrain().eraseMemory(MemoryModuleType.ADMIRING_DISABLED);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GOLD_INGOT, 2));
        helper.assertTrue(
                PiglinAi.mobInteract(piglin, player, InteractionHand.MAIN_HAND).consumesAction(),
                which + ": it didn't take the gold");
        List<?> paid = (List<?>) call(PiglinAi.class, "getBarterResponseItems", null, piglin);
        helper.assertTrue(paid.size() == times, which + " barter: " + paid);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void brutesSpareFourPiecesUntilStruck(GameTestHelper helper) {
        ServerPlayer player = player(helper, AT);
        PiglinBrute brute =
                helper.spawnWithNoFreeWill(EntityType.PIGLIN_BRUTE, new BlockPos(2, 2, 2));
        brute.setImmuneToZombification(true);
        brute.getBrain().setMemory(MemoryModuleType.NEAREST_VISIBLE_ATTACKABLE_PLAYER, player);
        alike(helper, player, "snout", 3);
        helper.assertTrue(attacks(brute).isPresent(), "It spares three pieces");
        alike(helper, player, "snout", 4);
        helper.assertTrue(attacks(brute).isEmpty(), "It attacks four pieces");
        brute.getBrain().setMemory(MemoryModuleType.ANGRY_AT, player.getUUID());
        helper.assertTrue(attacks(brute).isPresent(), "It forgives a blow");
        brute.discard();
        gone(helper, player);
        helper.succeed();
    }

    private static Optional<?> attacks(PiglinBrute brute) {
        return (Optional<?>) call(PiglinBruteAi.class, "findNearestValidAttackTarget", null, brute);
    }

    // Around the patterns

    /** A trim of another mod, whose passive is an effect with a rest. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void swappingArmorDoesNotEndARest(GameTestHelper helper) {
        ServerPlayer player = player(helper, AT);
        alike(helper, player, "slop_armor_test:rune", 2);
        fire(player);
        near(helper, player.getHealth(), 12, "Healed by two pieces");
        alike(helper, player, "slop_armor_test:rune", 0);
        alike(helper, player, "slop_armor_test:rune", 4);
        fire(player);
        near(helper, player.getHealth(), 12, "Again, after a change of armor in the fight");
        gone(helper, player);
        helper.succeed();
    }

    private static void fire(ServerPlayer player) {
        Effects.fire(ResourceLocation.parse("slop_weapons:use"), player, null);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void tooltipsSayWhatItDoes(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        String armor = TrimTooltip.trim(trim(helper, "ward", "copper"), registries).toString();
        for (String key :
                List.of(
                        "rule.slop_armor.shorten_harmful",
                        "tooltip.slop_armor.trim.steps",
                        "tooltip.slop_armor.trim.material",
                        "condition.slop_armor.open_sky")) {
            helper.assertTrue(armor.contains(key), "No " + key + " in " + armor);
        }
        helper.assertTrue(
                TrimTooltip.trim(trim(helper, "slop_armor_test:plain", "copper"), registries)
                        .isEmpty(),
                "A pattern without a file promises something");
        helper.assertTrue(
                TrimTooltip.template(
                                new ItemStack(Items.WARD_ARMOR_TRIM_SMITHING_TEMPLATE), registries)
                        .toString()
                        .contains("rule.slop_armor.shorten_harmful"),
                "Nothing on the template");
        helper.assertTrue(
                TrimTooltip.template(
                                new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE),
                                registries)
                        .isEmpty(),
                "The netherite upgrade is no trim");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void mistakesInFilesAreNamed(GameTestHelper helper) {
        helper.assertTrue(
                ArmorRegistries.problems(helper.getLevel().registryAccess()).isEmpty(),
                "Our own files have mistakes: "
                        + ArmorRegistries.problems(helper.getLevel().registryAccess()));
        String rule = "\"rule\":{\"type\":\"slop_armor:night_eyes\",\"sight\":[0,0,0,0,1]}";
        String effect =
                "\"effect\":{\"attribute\":\"minecraft:generic.luck\",\"operation\":\"add_value\"}";
        String pattern = "\"pattern\":\"minecraft:rib\",";
        mistake(helper, "{" + pattern + rule + "}", "");
        mistake(helper, "{" + pattern + effect + ",\"strength\":[1,1,1,1,1]}", "");
        mistake(helper, "{" + pattern + "\"strength\":[1,1,1,1,1]}", "exactly one");
        mistake(helper, "{" + pattern + rule + "," + effect + "}", "exactly one");
        mistake(helper, "{" + pattern + effect + "}", "strength");
        mistake(helper, "{" + pattern + rule.replace("0,0,0,0,1", "1,1") + "}", "rule");
        mistake(helper, "{" + pattern + rule.replace("sight", "site") + "}", "site");
        mistake(helper, "{" + pattern + rule + ",\"note\":1}", "note");
        helper.succeed();
    }

    /**
     * @param wanted part of the message, or empty if the file is right
     */
    private static void mistake(GameTestHelper helper, String file, String wanted) {
        var result = PatternData.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(file));
        String said = result.error().map(error -> error.message()).orElse("");
        helper.assertTrue(
                wanted.isEmpty() ? result.isSuccess() : said.contains(wanted),
                file + " says: " + said);
    }

    /** A player whose packets can be read back, and whose game has this mod. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void onlyTheWearerIsToldAndOnlyOfChanges(GameTestHelper helper) {
        var level = helper.getLevel();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(UUID.randomUUID(), "listener"), false);
        ServerPlayer player =
                new ServerPlayer(
                        level.getServer(),
                        level,
                        cookie.gameProfile(),
                        ClientInformation.createDefault());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        EmbeddedChannel channel = new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.connection.handleCustomPayload(
                new ServerboundCustomPayloadPacket(
                        new RegistrationPayload(
                                RegistrationPayload.REGISTER, List.of(TrimsMessage.TYPE.id()))));
        ServerPlayer other = player(helper, AT);
        told(channel);
        alike(helper, other, "ward", 4);
        helper.assertTrue(told(channel).isEmpty(), "Told of somebody else's trims");
        alike(helper, player, "ward", 2);
        List<TrimsMessage> first = told(channel);
        helper.assertTrue(
                first.stream().anyMatch(m -> m.trims().getFirst().step() == 2), "" + first);
        helper.runAfterDelay(
                45,
                () -> {
                    helper.assertTrue(told(channel).isEmpty(), "Told again without a change");
                    alike(helper, player, "ward", 0);
                    List<TrimsMessage> last = told(channel);
                    helper.assertTrue(
                            !last.isEmpty() && last.getLast().trims().isEmpty(), "" + last);
                    gone(helper, player, other);
                    helper.succeed();
                });
    }

    private static List<TrimsMessage> told(EmbeddedChannel channel) {
        // During a tick the server keeps its packets back until the end.
        channel.flush();
        channel.runPendingTasks();
        List<TrimsMessage> messages = new ArrayList<>();
        Object sent;
        while ((sent = channel.readOutbound()) != null) {
            if (sent instanceof ClientboundCustomPayloadPacket custom
                    && custom.payload() instanceof TrimsMessage trims) {
                messages.add(trims);
            }
        }
        return messages;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aRespawnedPlayerStartsOver(GameTestHelper helper) {
        ServerPlayer player = player(helper, AT);
        alike(helper, player, "ward", 4);
        ServerPlayer again =
                helper.getLevel()
                        .getServer()
                        .getPlayerList()
                        .respawn(player, false, Entity.RemovalReason.KILLED);
        step(helper, again, "ward", 0, "Without armor after a death");
        step(helper, player, "ward", 0, "The body left behind");
        alike(helper, again, "ward", 2);
        step(helper, again, "ward", 2, "With new armor");
        gone(helper, again);
        helper.succeed();
    }

    /** What 20 players cost, by how often they look around, which is the same on every machine. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "trim_cost", timeoutTicks = 1400)
    public void twentyWearersCostLittle(GameTestHelper helper) {
        List<ServerPlayer> players = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            // One group for each pattern, all in the material that costs most to ask for.
            ServerPlayer player = player(helper, new Vec3(i % 5 * 40, 2, i / 5 * 40));
            wear(helper, player, "emerald", repeat(BUILT.get(i % BUILT.size())));
            players.add(player);
        }
        // The first seconds are Java getting going, and no server's everyday.
        int warm = 600;
        int ticks = 400;
        helper.runAtTickTime(warm, () -> Recorder.start(helper.getLevel().getServer()));
        helper.runAtTickTime(
                warm + ticks,
                () -> {
                    Snapshot shot = Recorder.snapshot();
                    Recorder.stop();
                    Snapshot.Part trims = shot.part(SlopArmor.MOD_ID, "trims");
                    double searches =
                            (double) trims.work(Perf.Work.ENTITY_SEARCHES)
                                    / players.size()
                                    / shot.ticks();
                    SlopArmor.LOGGER.info(
                            "Trims of 20 players: {} ms per tick, {} entity searches per player"
                                    + " and tick",
                            trims.serverNanos() / 1e6 / shot.ticks(),
                            searches);
                    gone(helper, players.toArray(ServerPlayer[]::new));
                    helper.assertTrue(trims.calls() >= ticks, "Nothing was measured");
                    // Once a second for the material, and twice for the items of Coast.
                    helper.assertTrue(searches < 0.16, searches + " searches");
                    helper.succeed();
                });
    }

    private static String[] repeat(String pattern) {
        return new String[] {pattern, pattern, pattern, pattern};
    }
}
