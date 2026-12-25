package io.github.virtuouz.slop.weapons.test;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.gear.gem.GemBehaviors;
import io.github.virtuouz.slop.core.api.gear.gem.GemSocket;
import io.github.virtuouz.slop.core.impl.gear.ActiveGems;
import io.github.virtuouz.slop.weapons.impl.GemTooltip;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponConfig;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.Workbench;
import io.github.virtuouz.slop.weapons.impl.WorkbenchMenu;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import io.github.virtuouz.slop.weapons.impl.gem.BloodDebt;
import io.github.virtuouz.slop.weapons.impl.gem.GemItem;
import io.github.virtuouz.slop.weapons.impl.gem.GemLoot;
import io.github.virtuouz.slop.weapons.impl.gem.Gems;
import io.github.virtuouz.slop.weapons.impl.gem.Shade;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class GemGameTest implements FabricGameTest {
    private static final double CLOSE = 1e-3;
    private static final String DEBT = "blood_debt";
    private static final String SHADE = "left_behind_shade";
    private static final BlockPos FLOOR = new BlockPos(1, 1, 1);
    private static final BlockPos STAND = new BlockPos(1, 2, 1);

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void damageWaitsFourSecondsThenHitsAtOnce(GameTestHelper helper) {
        ServerPlayer player = player(helper, weapon(WeaponItems.SWORD, "epic", DEBT));
        hurt(player, 8);
        near(helper, 20, player.getHealth(), "Held back");
        near(helper, 8, BloodDebt.owed(player), "Owed");
        helper.runAfterDelay(70, () -> near(helper, 20, player.getHealth(), "Still held"));
        helper.runAfterDelay(
                90,
                () -> {
                    near(helper, 12, player.getHealth(), "Collected");
                    near(helper, 0, BloodDebt.owed(player), "Paid");
                    done(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void theBillCanKillAndSwappingWeaponsChangesNothing(GameTestHelper helper) {
        ServerPlayer player = player(helper, weapon(WeaponItems.SWORD, "epic", DEBT));
        hurt(player, 15);
        hurt(player, 15);
        helper.assertTrue(player.isAlive(), "Held back");
        hold(player, new ItemStack(Items.STICK));
        // Without the gem new damage lands, and the old debt stays.
        hurt(player, 3);
        near(helper, 17, player.getHealth(), "Not held");
        near(helper, 30, BloodDebt.owed(player), "Still owed");
        helper.runAfterDelay(
                90,
                () -> {
                    helper.assertTrue(player.isDeadOrDying(), "The debt kills");
                    done(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void ownHitsPayOffHalfOfWhatTheyDeal(GameTestHelper helper) {
        ServerPlayer player = player(helper, weapon(WeaponItems.SWORD, "epic", DEBT));
        Mob husk = helper.spawnWithNoFreeWill(EntityType.HUSK, 3, 2, 3);
        hurt(player, 12);
        // A swing that isn't ready is no hit.
        player.resetAttackStrengthTicker();
        player.attack(husk);
        near(helper, 12, BloodDebt.owed(player), "Weak swing");
        husk.setHealth(20);
        husk.invulnerableTime = 0;
        for (int i = 0; i < 40; i++) {
            player.doTick();
        }
        player.attack(husk);
        double dealt = 20 - husk.getHealth();
        helper.assertTrue(dealt > 1, "No damage dealt");
        near(helper, 12 - dealt / 2, BloodDebt.owed(player), "Half of the hit");
        // As the combat engine reports a hit, once each.
        double owed = BloodDebt.owed(player);
        CombatSignals.HIT.invoker().onHit(player, husk, 2, false, 0);
        near(helper, owed - 1, BloodDebt.owed(player), "Engine hit");
        CombatSignals.HIT.invoker().onHit(player, husk, 100, true, 1);
        near(helper, 0, BloodDebt.owed(player), "Paid off");
        done(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theVoidAndKillAreNeverHeld(GameTestHelper helper) {
        ServerPlayer player = player(helper, weapon(WeaponItems.SWORD, "epic", DEBT));
        player.hurt(player.damageSources().fellOutOfWorld(), 4);
        near(helper, 16, player.getHealth(), "The void");
        player.invulnerableTime = 0;
        player.kill();
        helper.assertTrue(player.isDeadOrDying(), "/kill");
        near(helper, 0, BloodDebt.owed(player), "Nothing held");
        done(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aGemWithoutASlotHoldsNothing(GameTestHelper helper) {
        ServerPlayer player = player(helper, weapon(WeaponItems.SWORD, "rare", DEBT));
        hurt(player, 5);
        near(helper, 15, player.getHealth(), "A rare weapon has no slot");
        done(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
    public void loggingOutKeepsTheDebt(GameTestHelper helper) {
        ServerPlayer first = player(helper, weapon(WeaponItems.SWORD, "epic", DEBT));
        hurt(first, 8);
        CompoundTag saved = first.saveWithoutId(new CompoundTag());
        helper.getLevel().getServer().getPlayerList().remove(first);
        // Back again, and for its first 3 s nothing can hurt it.
        ServerPlayer player = join(helper);
        player.load(saved);
        near(helper, 8, BloodDebt.owed(player), "Loaded");
        helper.runAfterDelay(
                100,
                () -> {
                    for (int i = 0; i < 70; i++) {
                        player.tick();
                    }
                });
        helper.runAfterDelay(
                110,
                () -> {
                    near(helper, 12, player.getHealth(), "Collected after all");
                    near(helper, 0, BloodDebt.owed(player), "Paid");
                    done(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void changingWorldsKeepsTheDebt(GameTestHelper helper) {
        ServerPlayer player = player(helper, weapon(WeaponItems.SWORD, "epic", DEBT));
        hurt(player, 8);
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        player.changeDimension(
                new DimensionTransition(
                        nether,
                        new Vec3(0.5, 100, 0.5),
                        Vec3.ZERO,
                        0,
                        0,
                        DimensionTransition.DO_NOTHING));
        near(helper, 8, BloodDebt.owed(player), "Kept");
        helper.runAfterDelay(
                100,
                () -> {
                    // Still arriving, so it waits.
                    near(helper, 8, BloodDebt.owed(player), "Waits");
                    player.hasChangedDimension();
                });
        helper.runAfterDelay(
                110,
                () -> {
                    near(helper, 12, player.getHealth(), "Collected there");
                    done(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void onlyDeathEndsADebt(GameTestHelper helper) {
        ServerPlayer player = player(helper, weapon(WeaponItems.SWORD, "epic", DEBT));
        hurt(player, 8);
        var players = helper.getLevel().getServer().getPlayerList();
        // As on the way home from the End, then after a death.
        ServerPlayer home = players.respawn(player, true, Entity.RemovalReason.CHANGED_DIMENSION);
        near(helper, 8, BloodDebt.owed(home), "Kept");
        home.setHealth(0);
        ServerPlayer back = players.respawn(home, false, Entity.RemovalReason.KILLED);
        near(helper, 0, BloodDebt.owed(back), "Gone with the life");
        done(helper, back);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theShadeTakesItsOwnerBack(GameTestHelper helper) {
        ServerPlayer player = shadePlayer(helper);
        Vec3 spot = player.position();
        ActiveGems.skill(player);
        helper.assertTrue(waiting(player), "No shade");
        player.moveTo(spot.add(4, 0, 3));
        // Swapping the weapon away and back changes nothing.
        ItemStack sword = player.getMainHandItem();
        hold(player, new ItemStack(Items.STICK));
        hold(player, sword);
        ActiveGems.skill(player);
        helper.assertTrue(player.position().distanceTo(spot) < CLOSE, "Not back");
        helper.assertTrue(!waiting(player), "The shade is used up");
        // Resting: no new shade.
        ActiveGems.skill(player);
        helper.assertTrue(!waiting(player), "No rest");
        int rest = Shade.state(player).orElseThrow().rest();
        helper.assertTrue(rest == 240, "12 s, not " + rest);
        done(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theShadeRefusesWallsGapsDistanceAndOtherWorlds(GameTestHelper helper) {
        ServerPlayer player = shadePlayer(helper);
        Vec3 spot = player.position();
        player.setOnGround(false);
        ActiveGems.skill(player);
        helper.assertTrue(!waiting(player), "No shade in the air");
        player.setOnGround(true);
        ActiveGems.skill(player);

        Vec3 away = spot.add(4, 0, 3);
        player.moveTo(away);
        helper.setBlock(STAND.above(), Blocks.STONE);
        stays(helper, player, away, "A wall");
        helper.setBlock(STAND.above(), Blocks.AIR);
        helper.setBlock(FLOOR, Blocks.AIR);
        stays(helper, player, away, "No floor");
        helper.setBlock(FLOOR, Blocks.STONE);
        Vec3 far = spot.add(0, 17, 0);
        player.moveTo(far);
        stays(helper, player, far, "Too far");

        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        player.teleportTo(nether, spot.x, spot.y, spot.z, 0, 0);
        stays(helper, player, spot, "Another world");
        helper.assertTrue(player.serverLevel() == nether, "Still there");

        // Back home it works.
        player.teleportTo(helper.getLevel(), away.x, away.y, away.z, 0, 0);
        ActiveGems.skill(player);
        helper.assertTrue(player.position().distanceTo(spot) < CLOSE, "Not back");
        done(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void theShadeFadesAfterSixSeconds(GameTestHelper helper) {
        ServerPlayer player = shadePlayer(helper);
        ActiveGems.skill(player);
        helper.runAfterDelay(110, () -> helper.assertTrue(waiting(player), "Too early"));
        helper.runAfterDelay(
                130,
                () -> {
                    helper.assertTrue(!waiting(player), "Faded");
                    helper.assertTrue(Shade.state(player).isPresent(), "Resting");
                    done(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "gemConfig")
    public void theCapHoldsWithBothHands(GameTestHelper helper) {
        ServerPlayer player = player(helper, weapon(WeaponItems.SWORD, "legendary", DEBT, SHADE));
        ItemStack off = weapon(WeaponItems.DAGGER, "legendary", SHADE, DEBT);
        player.setItemInHand(InteractionHand.OFF_HAND, off);
        List<List<GemSocket>> sockets = sockets(helper, player, 2);
        helper.assertTrue(awake(sockets.get(0)) == 2, "Main hand first");
        helper.assertTrue(awake(sockets.get(1)) == 0, "Off hand sleeps");
        helper.assertTrue(GemBehaviors.active(player).size() == 2, "Two work");

        sockets = sockets(helper, player, 1);
        helper.assertTrue(awake(sockets.get(0)) == 1, "A cap of one");

        WeaponConfig before = WeaponConfig.file().get();
        WeaponConfig.file().save(new WeaponConfig(1, 0.4, 2, 1, before.gemChests(), 8, 10));
        try {
            helper.assertTrue(GemBehaviors.active(player).size() == 1, "The config's cap");
            helper.assertTrue(asleep(player, player.getMainHandItem()) == 1, "Main: one");
            helper.assertTrue(asleep(player, off) == 2, "Off: both, and the tooltip says so");
        } finally {
            WeaponConfig.file().save(before);
        }

        // Room for more: the same gem still counts once, and two hands leave none for the other.
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon(WeaponItems.SWORD, "epic", DEBT));
        sockets = sockets(helper, player, 4);
        helper.assertTrue(why(sockets.get(1).get(1)).endsWith("twice"), "Twice");
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon(WeaponItems.HAMMER, "epic", DEBT));
        sockets = sockets(helper, player, 4);
        helper.assertTrue(why(sockets.get(1).get(0)).endsWith("two_handed"), "Two hands");
        done(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theWorkbenchSetsAndBreaksGems(GameTestHelper helper) {
        ServerPlayer player = player(helper, ItemStack.EMPTY);
        WorkbenchMenu menu = open(helper, player);
        menu.getSlot(WorkbenchMenu.WEAPON).set(weapon(WeaponItems.SWORD, "epic"));
        ItemStack debts = GemItem.of(id(DEBT)).copyWithCount(3);
        menu.getSlot(WorkbenchMenu.GEM).set(debts);
        int first = WorkbenchMenu.GEM_BUTTONS;

        helper.assertTrue(!menu.clickMenuButton(player, first + 1), "Only one slot");
        helper.assertTrue(menu.clickMenuButton(player, first), "Refused");
        helper.assertTrue(gems(menu).equals(List.of(id(DEBT))), "Set");
        helper.assertTrue(debts.getCount() == 2, "One used");
        helper.assertTrue(!menu.clickMenuButton(player, first), "The same gem again");
        helper.assertTrue(debts.getCount() == 2, "Nothing taken");

        menu.getSlot(WorkbenchMenu.GEM).set(GemItem.of(id(SHADE)));
        helper.assertTrue(menu.clickMenuButton(player, first), "Refused");
        helper.assertTrue(gems(menu).equals(List.of(id(SHADE))), "Replaced");
        helper.assertTrue(menu.getSlot(WorkbenchMenu.GEM).getItem().isEmpty(), "Used");
        helper.assertTrue(player.getInventory().countItem(GemItem.ITEM) == 0, "The old one broke");
        helper.assertTrue(!menu.clickMenuButton(player, first), "No gem in the slot");

        // Shift-click puts a gem in its slot, and closing gives it back.
        player.getInventory().setItem(9, GemItem.of(id(DEBT)));
        menu.clicked(WorkbenchMenu.OWN_SLOTS, 0, ClickType.QUICK_MOVE, player);
        helper.assertTrue(menu.getSlot(WorkbenchMenu.GEM).getItem().is(GemItem.ITEM), "Not moved");
        player.doCloseContainer();
        helper.assertTrue(player.getInventory().countItem(GemItem.ITEM) == 1, "Given back");
        done(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aReRollToFewerSlotsBreaksTheLastGemButNotTheDebt(GameTestHelper helper) {
        ItemStack sword = weapon(WeaponItems.SWORD, "legendary", SHADE, DEBT);
        ServerPlayer player = player(helper, sword);
        hurt(player, 8);
        near(helper, 8, BloodDebt.owed(player), "Owed");

        AnvilMenu anvil = new AnvilMenu(1, player.getInventory(), ContainerLevelAccess.NULL);
        ItemStack rolled = sword.copy();
        // Until the new rarity has one slot.
        for (int i = 0; i < 500; i++) {
            player.experienceLevel = 100;
            anvil.getSlot(1).set(ItemStack.EMPTY);
            anvil.getSlot(0).set(sword.copy());
            anvil.getSlot(1).set(new ItemStack(Items.AMETHYST_SHARD, 8));
            ItemStack preview = anvil.getSlot(AnvilMenu.RESULT_SLOT).getItem();
            helper.assertTrue(
                    preview.getTooltipLines(
                                    Item.TooltipContext.of(player.level()),
                                    player,
                                    TooltipFlag.NORMAL)
                            .toString()
                            .contains("gem.slop_weapons.blood_debt"),
                    "The warning names the gem");
            anvil.clicked(AnvilMenu.RESULT_SLOT, 0, ClickType.PICKUP, player);
            rolled = anvil.getCarried();
            anvil.setCarried(ItemStack.EMPTY);
            if (Weapons.data(rolled).rarity().equals(Optional.of(id("epic")))) {
                break;
            }
        }
        helper.assertTrue(
                Weapons.data(rolled).gems().equals(List.of(id(SHADE))),
                "The last gem breaks: " + Weapons.data(rolled));

        hold(player, rolled);
        hurt(player, 3);
        near(helper, 17, player.getHealth(), "Nothing more is held");
        near(helper, 8, BloodDebt.owed(player), "The debt stays");
        helper.runAfterDelay(
                90,
                () -> {
                    near(helper, 9, player.getHealth(), "And comes due");
                    done(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void chestsHoldGems(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        LootParams params =
                new LootParams.Builder(level)
                        .withParameter(LootContextParams.ORIGIN, Vec3.ZERO)
                        .create(LootContextParamSets.CHEST);
        for (var key : List.of(GemLoot.TABLE, BuiltInLootTables.ANCIENT_CITY)) {
            LootTable table = level.getServer().reloadableRegistries().getLootTable(key);
            Set<ResourceLocation> found = new HashSet<>();
            for (int i = 0; i < 600; i++) {
                table.getRandomItems(params).stream()
                        .filter(stack -> stack.is(GemItem.ITEM))
                        .forEach(stack -> found.add(stack.get(GemItem.GEM)));
            }
            helper.assertTrue(found.equals(Set.of(id(DEBT), id(SHADE))), key + ": " + found);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void gemFilesAreChecked(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        helper.assertTrue(
                WeaponRegistries.problems(registries).stream().noneMatch(p -> p.contains("/gem/")),
                "Our gems load");
        for (String[] bad :
                new String[][] {
                    {"{'behavior':{'type':'slop_weapons:nothing'},'color':'red'}", "nothing"},
                    {
                        "{'behavior':{'type':'slop_weapons:blood_debt','seconds':4},'color':'red'}",
                        "repaid"
                    },
                    {
                        "{'behavior':{'type':'slop_weapons:blood_debt','seconds':-1,'repaid':1},"
                                + "'color':'red'}",
                        "seconds"
                    },
                    {"{'color':'red'}", "behavior"}
                }) {
            String error =
                    Gems.codecError(
                            JsonOps.INSTANCE, JsonParser.parseString(bad[0].replace('\'', '"')));
            helper.assertTrue(error.contains(bad[1]), bad[0] + " gave: " + error);
        }
        helper.succeed();
    }

    private static void stays(GameTestHelper helper, ServerPlayer player, Vec3 where, String what) {
        ActiveGems.skill(player);
        helper.assertTrue(player.position().distanceTo(where) < CLOSE, what + ": moved");
        helper.assertTrue(waiting(player), what + ": the shade stays");
    }

    private static boolean waiting(ServerPlayer player) {
        return Shade.state(player).map(state -> state.world().isPresent()).orElse(false);
    }

    private static ServerPlayer shadePlayer(GameTestHelper helper) {
        helper.setBlock(FLOOR, Blocks.STONE);
        ServerPlayer player = player(helper, weapon(WeaponItems.SWORD, "epic", SHADE));
        player.moveTo(Vec3.atBottomCenterOf(helper.absolutePos(STAND)));
        player.setOnGround(true);
        return player;
    }

    private static List<List<GemSocket>> sockets(
            GameTestHelper helper, ServerPlayer player, int atOnce) {
        return Gems.sockets(helper.getLevel().registryAccess(), Gems.places(player), 2, atOnce);
    }

    private static long awake(List<GemSocket> sockets) {
        return sockets.stream().filter(socket -> socket.asleep().isEmpty()).count();
    }

    private static String why(GemSocket socket) {
        return socket.asleep()
                .map(reason -> ((TranslatableContents) reason.getContents()).getKey())
                .orElse("");
    }

    /** How many lines of the tooltip name a sleeping gem. */
    private static long asleep(ServerPlayer player, ItemStack stack) {
        List<Component> lines = new ArrayList<>();
        GemTooltip.add(lines, stack, player.registryAccess(), player);
        return lines.stream()
                .filter(line -> line.toString().contains("tooltip.slop_weapons.asleep"))
                .count();
    }

    private static List<ResourceLocation> gems(WorkbenchMenu menu) {
        return Weapons.data(menu.getSlot(WorkbenchMenu.WEAPON).getItem()).gems();
    }

    private static WorkbenchMenu open(GameTestHelper helper, ServerPlayer player) {
        helper.setBlock(STAND, Workbench.BLOCK);
        BlockPos pos = helper.absolutePos(STAND);
        player.moveTo(Vec3.atBottomCenterOf(pos.above()));
        helper.getBlockState(STAND)
                .useWithoutItem(
                        helper.getLevel(),
                        player,
                        new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        helper.assertTrue(player.containerMenu instanceof WorkbenchMenu, "No screen opened");
        return (WorkbenchMenu) player.containerMenu;
    }

    @SuppressWarnings("removal")
    private static ServerPlayer join(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.getInventory().selected = 0;
        return player;
    }

    /** A survival player who can be hurt. */
    private static ServerPlayer player(GameTestHelper helper, ItemStack held) {
        ServerPlayer player = join(helper);
        hold(player, held);
        // Nothing hurts a player who has just joined.
        for (int i = 0; i < 70; i++) {
            player.tick();
        }
        return player;
    }

    private static void done(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
        helper.succeed();
    }

    private static void hold(ServerPlayer player, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.doTick();
        player.doTick();
    }

    private static void hurt(ServerPlayer player, float amount) {
        player.invulnerableTime = 0;
        player.hurt(player.damageSources().generic(), amount);
    }

    private static ItemStack weapon(Item item, String rarity, String... gems) {
        List<ResourceLocation> set = new ArrayList<>();
        for (String gem : gems) {
            set.add(id(gem));
        }
        ItemStack stack = new ItemStack(item);
        stack.set(
                WeaponComponent.TYPE,
                WeaponComponent.of(
                        new WeaponData(
                                0.5,
                                Optional.of(id(rarity)),
                                Optional.empty(),
                                Optional.empty(),
                                Optional.empty(),
                                List.of(),
                                set,
                                Optional.empty(),
                                1)));
        return stack;
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_weapons", path);
    }

    private static void near(GameTestHelper helper, double want, double got, String what) {
        helper.assertTrue(
                Math.abs(want - got) < CLOSE, what + ": expected " + want + ", got " + got);
    }
}
