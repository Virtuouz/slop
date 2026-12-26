package io.github.virtuouz.slop.armor.test;

import static io.github.virtuouz.slop.armor.test.TestArmor.near;

import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.api.trim.Trims;
import io.github.virtuouz.slop.armor.impl.Armor;
import io.github.virtuouz.slop.armor.impl.ArmorRoll;
import io.github.virtuouz.slop.armor.impl.ArmorRoller;
import io.github.virtuouz.slop.armor.impl.ArmorWorkbench;
import io.github.virtuouz.slop.armor.impl.Weight;
import io.github.virtuouz.slop.armor.impl.shell.Families;
import io.github.virtuouz.slop.armor.impl.shell.Fit;
import io.github.virtuouz.slop.armor.impl.shell.Linings;
import io.github.virtuouz.slop.armor.impl.shell.Refit;
import io.github.virtuouz.slop.armor.impl.shell.ShellArmor;
import io.github.virtuouz.slop.armor.impl.shell.Shells;
import io.github.virtuouz.slop.core.api.gear.bench.BenchMenu;
import io.github.virtuouz.slop.core.api.gear.score.ScoreRange;
import io.github.virtuouz.slop.core.api.loot.LootRequest;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Our own armor: what it is worth, what a set does, and swapping linings. */
public final class ShellGameTest implements FabricGameTest {
    private static final ResourceLocation BONE = SlopArmor.id("bone_set");
    private static final ResourceLocation RIFT = SlopArmor.id("rift_set");
    private static final Set<ServerPlayer> JOINED = Collections.newSetFromMap(new WeakHashMap<>());
    private static final ResourceLocation MARROW = SlopArmor.id("marrow_fat");
    private static final ResourceLocation PELT = SlopArmor.id("winter_pelt");

    // The mock server player is what equipment and hits need.
    @SuppressWarnings("removal")
    static ServerPlayer player(GameTestHelper helper, ResourceLocation... shells) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(helper.absoluteVec(new Vec3(4, 2, 4)));
        for (int i = 0; i < 70; i++) {
            player.tick();
        }
        player.setInvulnerable(false);
        player.setOnGround(true);
        player.setYRot(0);
        for (int i = 0; i < shells.length; i++) {
            if (shells[i] != null) {
                ShellArmor piece = Shells.PIECES.get(i);
                player.setItemSlot(
                        piece.getEquipmentSlot(),
                        Shells.create(piece, shells[i], Optional.empty(), 1));
            }
        }
        Families.tick(player);
        return player;
    }

    static void done(GameTestHelper helper, ServerPlayer player) {
        player.getInventory().clearContent();
        Families.tick(player);
        helper.getLevel().getServer().getPlayerList().remove(player);
        helper.succeed();
    }

    private static Mob zombie(GameTestHelper helper, double z) {
        Mob mob = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(4, 2, 4));
        mob.setPos(helper.absoluteVec(new Vec3(4, 2, z)));
        return mob;
    }

    private static void hit(GameTestHelper helper, ServerPlayer player, Mob by) {
        player.invulnerableTime = 0;
        player.setHealth(20);
        player.hurt(helper.getLevel().damageSources().mobAttack(by), 14);
    }

    private static void strike(ServerPlayer player, Mob target) {
        target.invulnerableTime = 0;
        target.setHealth(target.getMaxHealth());
        target.hurt(player.damageSources().playerAttack(player), 1);
    }

    private static boolean pinned(Mob mob) {
        return mob.getAttributeValue(Attributes.MOVEMENT_SPEED) < 1e-6;
    }

    /** Steps on the rib that lies there. */
    private static void pickUp(GameTestHelper helper, ServerPlayer player) {
        Vec3 rib = Families.ribOf(player).orElse(null);
        helper.assertTrue(rib != null, "No rib lies there");
        Vec3 before = player.position();
        helper.assertTrue(rib.distanceTo(before) < 4, "It flew too far");
        player.setPos(rib);
        Families.tick(player);
        helper.assertTrue(Families.ribOf(player).isEmpty(), "The rib wasn't picked up");
        player.setPos(before);
        Families.tick(player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void tiersAreWorthWhatVanillasArmorIs(GameTestHelper helper) {
        List<List<Item>> like =
                List.of(
                        List.of(
                                Items.IRON_HELMET,
                                Items.IRON_CHESTPLATE,
                                Items.IRON_LEGGINGS,
                                Items.IRON_BOOTS),
                        List.of(
                                Items.DIAMOND_HELMET,
                                Items.DIAMOND_CHESTPLATE,
                                Items.DIAMOND_LEGGINGS,
                                Items.DIAMOND_BOOTS),
                        TestArmor.NETHERITE);
        for (int tier = 1; tier <= 3; tier++) {
            for (int i = 0; i < 4; i++) {
                ShellArmor piece = Shells.PIECES.get(i);
                ItemStack made = Shells.create(piece, RIFT, Optional.empty(), tier);
                ItemStack vanilla = new ItemStack(like.get(tier - 1).get(i));
                String what = "Tier " + tier + " " + piece;
                helper.assertTrue(Armor.tier(made) == tier, what + " has " + Armor.tier(made));
                for (var attribute :
                        List.of(
                                Attributes.ARMOR,
                                Attributes.ARMOR_TOUGHNESS,
                                Attributes.KNOCKBACK_RESISTANCE)) {
                    double[] sums = new double[2];
                    EquipmentSlot slot = piece.getEquipmentSlot();
                    made.forEachModifier(
                            slot, (a, m) -> sums[0] += a.equals(attribute) ? m.amount() : 0);
                    vanilla.forEachModifier(
                            slot, (a, m) -> sums[1] += a.equals(attribute) ? m.amount() : 0);
                    near(helper, sums[0], sums[1], what);
                }
                near(helper, made.getMaxDamage(), vanilla.getMaxDamage(), what + " lasts");
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void recipesMakeTheSamePieces(GameTestHelper helper) {
        var recipes = helper.getLevel().getRecipeManager();
        for (ResourceLocation shell : List.of(BONE, RIFT)) {
            for (ShellArmor piece : Shells.PIECES) {
                ResourceLocation id = shell.withSuffix("_" + piece.getType().getName());
                RecipeHolder<?> recipe = recipes.byKey(id).orElse(null);
                helper.assertTrue(
                        recipe != null && recipe.value() instanceof CraftingRecipe,
                        "No recipe " + id);
                ItemStack result = recipe.value().getResultItem(helper.getLevel().registryAccess());
                ItemStack made = Shells.create(piece, shell, Optional.empty(), 1);
                helper.assertTrue(
                        ItemStack.isSameItemSameComponents(result, made),
                        id
                                + " makes "
                                + result.getComponentsPatch()
                                + " instead of "
                                + made.getComponentsPatch());
                for (String suffix : List.of("_1", "_2")) {
                    helper.assertTrue(
                            recipes.byKey(id.withSuffix(suffix)).isEmpty(),
                            "Extra recipe for " + id);
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void lootDressesAPieceForItsScore(GameTestHelper helper) {
        // All pieces of a tier come up sooner or later, so many are made with a fixed seed.
        RandomSource random = RandomSource.create(210);
        int own = 0;
        for (int i = 0; i < 400; i++) {
            int tier = 1 + i % 5;
            ItemStack found =
                    ArmorRoller.create(
                                    new LootRequest(
                                            ScoreRange.old(tier, tier),
                                            Optional.of(SlopArmor.id("armor")),
                                            Optional.empty(),
                                            Optional.empty()),
                                    helper.getLevel().registryAccess(),
                                    random)
                            .orElseThrow();
            if (found.getItem() instanceof ShellArmor) {
                own++;
                double score = Armor.score(found).orElseThrow();
                helper.assertTrue(
                        ScoreRange.old(tier, tier).contains(score),
                        "Score " + score + " for " + tier);
                helper.assertTrue(
                        ArmorRoll.read(found).orElseThrow().base().isPresent(), "Missing base");
                helper.assertTrue(ShellArmor.fit(found).lining().isPresent(), "Not lined");
            }
        }
        helper.assertTrue(own > 0, "Loot never holds our own armor");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theShellDecidesTheWeight(GameTestHelper helper) {
        helper.assertTrue(
                Weight.of(Shells.create(Shells.HELMET, BONE, Optional.empty(), 3)) == Weight.HEAVY,
                "Bone isn't heavy");
        helper.assertTrue(
                Weight.of(Shells.create(Shells.HELMET, RIFT, Optional.empty(), 3)) == Weight.LIGHT,
                "Rift isn't light");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void onePieceOfBoneDoesNothing(GameTestHelper helper) {
        ServerPlayer player = player(helper, BONE);
        hit(helper, player, zombie(helper, 5.5));
        helper.assertTrue(Families.ribOf(player).isEmpty(), "A rib came off one piece");
        done(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void twoPiecesOfBoneLoseARibThatMakesTheNextBlowPin(GameTestHelper helper) {
        ServerPlayer player = player(helper, BONE, BONE);
        Mob zombie = zombie(helper, 5.5);
        strike(player, zombie);
        helper.assertFalse(pinned(zombie), "Pinned without a rib");
        player.invulnerableTime = 0;
        player.setHealth(20);
        player.hurt(helper.getLevel().damageSources().mobAttack(zombie), 1);
        helper.assertTrue(Families.ribOf(player).isEmpty(), "A light hit knocked it off");
        hit(helper, player, zombie);
        pickUp(helper, player);
        strike(player, zombie);
        helper.assertTrue(pinned(zombie), "Not pinned");
        done(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aRibIsGoneAfterItsTime(GameTestHelper helper) {
        ServerPlayer player = player(helper, BONE, BONE);
        hit(helper, player, zombie(helper, 5.5));
        for (int i = 0; i < 99; i++) {
            Families.tick(player);
        }
        helper.assertTrue(Families.ribOf(player).isPresent(), "Gone too soon");
        Families.tick(player);
        helper.assertTrue(Families.ribOf(player).isEmpty(), "Still there");
        done(helper, player);
    }

    /** A rib in the world, not only what its owner remembers of it. */
    private static Entity lyingRib(GameTestHelper helper, ServerPlayer player) {
        hit(helper, player, zombie(helper, 5.5));
        Vec3 at = Families.ribOf(player).orElseThrow();
        List<Display.ItemDisplay> ribs =
                helper.getLevel()
                        .getEntitiesOfClass(
                                Display.ItemDisplay.class, AABB.ofSize(at, 0.5, 0.5, 0.5));
        helper.assertTrue(ribs.size() == 1, ribs.size() + " ribs lie there");
        return ribs.getFirst();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aRibGoesWithoutItsOwnersHelp(GameTestHelper helper) {
        ServerPlayer player = player(helper, BONE, BONE);
        Entity rib = lyingRib(helper, player);
        for (int i = 0; i < 99; i++) {
            rib.tick();
        }
        helper.assertFalse(rib.isRemoved(), "Gone too soon");
        rib.tick();
        helper.assertTrue(rib.isRemoved(), "Still there");
        // The owner may lose the next one.
        Families.tick(player);
        lyingRib(helper, player);
        done(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aRibGoesWhenItsOwnerDies(GameTestHelper helper) {
        ServerPlayer player = player(helper, BONE, BONE);
        Entity rib = lyingRib(helper, player);
        player.kill();
        helper.assertTrue(player.isDeadOrDying(), "Alive");
        helper.assertTrue(rib.isRemoved(), "The rib still lies there");
        done(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aRibGoesWhenItsOwnerLeaves(GameTestHelper helper) {
        ServerPlayer player = player(helper, BONE, BONE);
        Entity rib = lyingRib(helper, player);
        helper.getLevel().getServer().getPlayerList().remove(player);
        helper.assertTrue(rib.isRemoved(), "The rib still lies there");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void threeRibsWakeTheArmsOfAFullSetOnly(GameTestHelper helper) {
        for (boolean full : new boolean[] {false, true}) {
            ServerPlayer player = player(helper, BONE, BONE, BONE, full ? BONE : null);
            Mob zombie = zombie(helper, 5.5);
            Mob other = zombie(helper, 2.5);
            for (int i = 0; i < 3; i++) {
                hit(helper, player, zombie);
                helper.assertFalse(pinned(zombie), "Seized after " + i + " ribs");
                pickUp(helper, player);
            }
            hit(helper, player, other);
            helper.assertTrue(
                    pinned(other) == full, full ? "Not seized" : "Seized by three pieces");
            zombie.discard();
            other.discard();
            player.getInventory().clearContent();
            Families.tick(player);
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    /** Walks a little to the south, sneaks and jumps. */
    private static double step(GameTestHelper helper, ServerPlayer player) {
        player.setPos(helper.absoluteVec(new Vec3(4, 2, 1.4)));
        Families.tick(player);
        jump(player, 0.1);
        return helper.relativeVec(player.position()).z - 1.5;
    }

    /** As the player's game tells it: the server checks each move, and may put the player back. */
    private static void jump(ServerPlayer player, double south) {
        Vec3 from = player.position();
        // Where the player joined. Until that is answered, the server ignores all moves.
        if (JOINED.add(player)) {
            answerTeleport(player);
        }
        player.setPos(from);
        player.setOnGround(true);
        player.connection.resetPosition();
        player.setShiftKeyDown(true);
        player.connection.handleMovePlayer(
                new ServerboundMovePlayerPacket.Pos(from.x, from.y + 0.42, from.z + south, false));
        Families.tick(player);
        player.setShiftKeyDown(false);
        if (player.position().distanceTo(from) > 1) {
            answerTeleport(player);
        }
    }

    /** All but the number of the last teleport are ignored. */
    private static void answerTeleport(ServerPlayer player) {
        for (int id = 0; id < 20; id++) {
            player.connection.handleAcceptTeleportPacket(
                    new ServerboundAcceptTeleportationPacket(id));
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void twoPiecesOfRiftStepThroughAndRest(GameTestHelper helper) {
        ServerPlayer one = player(helper, RIFT);
        near(helper, step(helper, one), 0, "One piece");
        helper.getLevel().getServer().getPlayerList().remove(one);
        ServerPlayer player = player(helper, RIFT, null, RIFT);
        near(helper, step(helper, player), 4, "Two pieces");
        near(helper, step(helper, player), 0, "While it rests");
        for (int i = 0; i < 200; i++) {
            Families.tick(player);
        }
        // Only one jump of a player counts in a tick.
        helper.runAfterDelay(
                1,
                () -> {
                    near(helper, step(helper, player), 4, "After its rest");
                    done(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void nobodyStepsThroughAWall(GameTestHelper helper) {
        ServerPlayer player = player(helper, RIFT, RIFT);
        for (int x = 0; x < 8; x++) {
            for (int y = 2; y < 6; y++) {
                helper.setBlock(new BlockPos(x, y, 4), Blocks.GLASS);
            }
        }
        double far = step(helper, player);
        helper.assertTrue(far > 1 && far < 2.3, "It went " + far);
        done(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void twoAndTwoStepToTheRib(GameTestHelper helper) {
        ServerPlayer player = player(helper, BONE, BONE, RIFT, RIFT);
        Mob zombie = zombie(helper, 5.5);
        hit(helper, player, zombie);
        Vec3 rib = Families.ribOf(player).orElseThrow();
        jump(player, 0);
        helper.assertTrue(
                player.position().multiply(1, 0, 1).distanceTo(rib.multiply(1, 0, 1)) < 1,
                "Not at the rib");
        Families.tick(player);
        strike(player, zombie);
        helper.assertTrue(pinned(zombie), "The rib didn't count");
        done(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void anOpenRiftSendsArrowsBack(GameTestHelper helper) {
        ServerPlayer player = player(helper, RIFT, RIFT, RIFT, RIFT);
        Mob skeleton = helper.spawnWithNoFreeWill(EntityType.SKELETON, new BlockPos(6, 2, 1));
        near(helper, step(helper, player), 4, "The step");
        Vec3 rift = helper.absoluteVec(new Vec3(4, 3, 1.5));
        Arrow arrow =
                new Arrow(
                        helper.getLevel(),
                        skeleton,
                        new ItemStack(Items.ARROW),
                        new ItemStack(Items.BOW));
        arrow.setPos(rift.add(1.5, 0, 0));
        arrow.setNoGravity(true);
        arrow.setDeltaMovement(-0.5, 0, 0);
        helper.getLevel().addFreshEntity(arrow);
        helper.succeedWhen(() -> {
            helper.assertTrue(arrow.getOwner() == player, "Not sent back");
            helper.assertTrue(arrow.getDeltaMovement().x > 0 || arrow.isRemoved(), "Same way");
            helper.getLevel().getServer().getPlayerList().remove(player);
        });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aSetItsLiningAndItsTrimsWorkTogether(GameTestHelper helper) {
        ServerPlayer player = player(helper, RIFT, RIFT, RIFT, RIFT);
        ResourceLocation shaper = ResourceLocation.withDefaultNamespace("shaper");
        double reach = player.getAttributeValue(Attributes.BLOCK_INTERACTION_RANGE);
        for (EquipmentSlot slot : TestArmor.SLOTS) {
            ItemStack stack = player.getItemBySlot(slot).copy();
            stack.set(DataComponents.TRIM, TrimGameTest.trim(helper, "shaper", "gold"));
            stack.set(Fit.TYPE, new Fit(RIFT, Optional.of(MARROW)));
            player.setItemSlot(slot, stack);
        }
        player.doTick();
        // What trims change shows after the server's next tick.
        helper.runAfterDelay(
                2,
                () -> {
                    helper.assertTrue(Trims.step(player, shaper) == 4, "The trims don't count");
                    near(
                            helper,
                            player.getAttributeValue(Attributes.BLOCK_INTERACTION_RANGE),
                            reach + 3,
                            "Reach");
                    near(helper, step(helper, player), 4, "The step");
                    // The lining keeps the food, and the trims' gold hears of it.
                    player.eat(helper.getLevel(), new ItemStack(Items.GOLDEN_APPLE));
                    near(helper, Linings.stored(player), 4, "Kept food");
                    player.doTick();
                });
        // Materials are looked at once a second.
        helper.runAfterDelay(
                25,
                () -> {
                    helper.assertTrue(Trims.step(player, shaper) == 5, "Gold doesn't help");
                    done(helper, player);
                });
    }

    // ---- Swapping

    private static ItemStack treasured(GameTestHelper helper) {
        ItemStack stack = Shells.create(Shells.CHESTPLATE, BONE, Optional.of(MARROW), 3);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Mine"));
        stack.setDamageValue(17);
        stack.enchant(
                helper.getLevel()
                        .registryAccess()
                        .lookupOrThrow(Registries.ENCHANTMENT)
                        .getOrThrow(Enchantments.PROTECTION),
                3);
        new ArmorRoll(
                        Optional.of(5),
                        Optional.of(SlopArmor.id("legendary")),
                        List.of(),
                        List.of(SlopArmor.id("some_gem")))
                .write(stack);
        return stack;
    }

    /** All but the shell and the lining is as before. */
    private static void sameElse(GameTestHelper helper, ItemStack before, ItemStack after) {
        ItemStack copy = after.copy();
        copy.set(Fit.TYPE, before.get(Fit.TYPE));
        helper.assertTrue(ItemStack.matches(before, copy), "Something else changed");
    }

    private static String refused(Refit.Result result) {
        return result instanceof Refit.Refused(Component why) ? why.getString() : "";
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aLiningGoesInAndNothingElseChanges(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        ItemStack armor = treasured(helper);
        ItemStack before = armor.copy();
        if (!(Refit.lining(registries, armor, new ItemStack(Items.RABBIT_HIDE, 9), PELT)
                instanceof Refit.Change change)) {
            helper.fail("Refused");
            return;
        }
        helper.assertTrue(
                ShellArmor.fit(change.item()).equals(new Fit(BONE, Optional.of(PELT))),
                "Fit " + ShellArmor.fit(change.item()));
        helper.assertTrue(
                change.cost() == 8 && change.breaks().equals(Optional.of(MARROW)), "What it costs");
        sameElse(helper, before, change.item());
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    @SuppressWarnings("removal")
    public void theWorkbenchSwapsOnlyTheLining(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            BlockPos at = new BlockPos(1, 2, 1);
            helper.setBlock(at, ArmorWorkbench.BLOCK);
            BenchMenu menu =
                    new BenchMenu(
                            ArmorWorkbench.MENU,
                            1,
                            player.getInventory(),
                            ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(at)));
            ItemStack before = treasured(helper);
            menu.getSlot(BenchMenu.ITEM).set(before.copy());
            // A named set keeps its shell.
            helper.assertFalse(
                    menu.getSlot(BenchMenu.PART)
                            .mayPlace(Shells.create(Shells.CHESTPLATE, RIFT, Optional.empty(), 1)),
                    "Another piece fits in");
            ItemStack hides = new ItemStack(Items.RABBIT_HIDE, 9);
            helper.assertTrue(menu.getSlot(BenchMenu.MATERIAL).mayPlace(hides), "No room to pay");
            menu.getSlot(BenchMenu.MATERIAL).set(hides);
            helper.assertTrue(
                    menu.rework(Shells.LINING_TAB, PELT.toString(), Optional.of(MARROW)),
                    "The lining stays");
            helper.assertTrue(
                    menu.getSlot(BenchMenu.MATERIAL).getItem().getCount() == 1, "The price");
            ItemStack after = menu.getSlot(BenchMenu.ITEM).getItem();
            helper.assertTrue(
                    ShellArmor.fit(after).equals(new Fit(BONE, Optional.of(PELT))),
                    "Fit " + ShellArmor.fit(after));
            sameElse(helper, before, after);
        } finally {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void whatCantBeLinedSaysWhy(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        ItemStack armor = treasured(helper);
        ItemStack hides = new ItemStack(Items.RABBIT_HIDE, 7);
        List<String> reasons =
                List.of(
                        refused(
                                Refit.lining(
                                        registries,
                                        new ItemStack(Items.IRON_CHESTPLATE),
                                        hides,
                                        PELT)),
                        refused(Refit.lining(registries, armor, hides, PELT)),
                        refused(
                                Refit.lining(
                                        registries, armor, new ItemStack(Items.DIRT, 9), PELT)),
                        refused(Refit.lining(registries, armor, hides, MARROW)),
                        refused(Refit.lining(registries, armor, hides, SlopArmor.id("nothing"))));
        helper.assertTrue(
                reasons.stream().distinct().count() == reasons.size()
                        && reasons.stream()
                                .noneMatch(r -> r.isEmpty() || r.contains("refit.slop_armor")),
                "Reasons: " + reasons);
        helper.succeed();
    }
}
