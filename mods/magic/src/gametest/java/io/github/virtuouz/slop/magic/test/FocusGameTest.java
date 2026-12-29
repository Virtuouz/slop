package io.github.virtuouz.slop.magic.test;

import static io.github.virtuouz.slop.magic.SlopMagic.id;

import io.github.virtuouz.slop.core.api.combat.Abilities;
import io.github.virtuouz.slop.core.api.gear.GearSource;
import io.github.virtuouz.slop.core.api.gear.RolledEffect;
import io.github.virtuouz.slop.core.api.gear.bench.BenchMenu;
import io.github.virtuouz.slop.core.api.gear.bench.BenchOffer;
import io.github.virtuouz.slop.core.api.gear.bench.BenchView;
import io.github.virtuouz.slop.core.api.gear.effect.EffectContext;
import io.github.virtuouz.slop.core.api.loot.LootRequest;
import io.github.virtuouz.slop.core.impl.gear.ActiveGems;
import io.github.virtuouz.slop.magic.api.Spells;
import io.github.virtuouz.slop.magic.impl.Focus;
import io.github.virtuouz.slop.magic.impl.FocusTab;
import io.github.virtuouz.slop.magic.impl.MagicItems;
import io.github.virtuouz.slop.magic.impl.cast.Casting;
import io.github.virtuouz.slop.weapons.impl.Network;
import io.github.virtuouz.slop.weapons.impl.Rework;
import io.github.virtuouz.slop.weapons.impl.TwoHanded;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.WeaponGear;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.WeaponRoller;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.Workbench;
import io.github.virtuouz.slop.weapons.impl.data.Base;
import io.github.virtuouz.slop.weapons.impl.gem.Shade;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;

public final class FocusGameTest implements FabricGameTest {
    private static final List<String> HEADS =
            List.of("pronged_crystal", "taloned_orb", "brazier", "halo");
    private static final Vec3 START = new Vec3(3.5, 2, 3.5);

    private static ResourceLocation weapon(String name) {
        return ResourceLocation.parse("slop_weapons:" + name);
    }

    private static ItemStack ornament(GameTestHelper h, String head) {
        var level = h.getLevel();
        return level.getRecipeManager()
                .byKey(id("iron_" + head))
                .orElseThrow()
                .value()
                .getResultItem(level.registryAccess())
                .copy();
    }

    private static ItemStack join(GameTestHelper h, ItemStack loose, boolean staff) {
        var view =
                new BenchView(
                        h.getLevel().registryAccess(),
                        loose,
                        ItemStack.EMPTY,
                        ItemStack.EMPTY,
                        false);
        var offer = Rework.offer(view, id(staff ? "gnarled_branch" : "wand_grip").toString());
        h.assertTrue(offer instanceof BenchOffer.Change, "Join refused " + offer);
        return ((BenchOffer.Change) offer).result();
    }

    static ItemStack epic(ItemStack stack) {
        return epic(stack, Weapons.data(stack).effects());
    }

    private static ItemStack epic(ItemStack stack, List<RolledEffect> effects) {
        var d = Weapons.data(stack);
        stack.set(
                WeaponComponent.TYPE,
                WeaponComponent.of(
                        new WeaponData(
                                d.score(),
                                d.base(),
                                Optional.of(weapon("epic")),
                                d.material(),
                                d.handleMaterial(),
                                d.blade(),
                                d.handle(),
                                effects,
                                d.gems(),
                                d.spell(),
                                d.named(),
                                d.version())));
        return stack;
    }

    private static void press(ServerPlayer player, int number) {
        var key = Network.standalone(player, player.getMainHandItem(), number).orElseThrow();
        var skill = Abilities.skill(player.registryAccess(), key).orElseThrow();
        var action = skill.action();
        action.run(new EffectContext(player, Optional.empty(), key, action.type(), 1, 0));
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void keyedEffectBeforeShade(GameTestHelper h) {
        Casters.floor(h);
        var mend = ResourceLocation.parse("slop_magic_test:mend");
        for (boolean staff : List.of(false, true)) {
            var player = Casters.player(h, START);
            try {
                var stack =
                        epic(
                                join(h, ornament(h, "halo"), staff),
                                List.of(new RolledEffect(mend, .1)));
                stack.set(
                        WeaponComponent.TYPE,
                        WeaponComponent.of(
                                Weapons.data(stack)
                                        .withGems(List.of(weapon("left_behind_shade")))));
                player.setItemInHand(InteractionHand.MAIN_HAND, stack);
                player.setOnGround(true);
                player.setHealth(6);
                h.assertTrue(
                        Abilities.own(player.registryAccess(), stack).size() == 2,
                        "Wrong tooltip ability count");
                press(player, 2);
                h.assertTrue(
                        player.getHealth() == 8 && Shade.state(player).isEmpty(),
                        "Expected only Mend on 2");
                press(player, 3);
                h.assertTrue(
                        player.getHealth() == 8 && Shade.state(player).isPresent(),
                        "Expected only Shade on 3");
            } finally {
                Casters.remove(player);
            }
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void combinations(GameTestHelper h) {
        var level = h.getLevel();
        var access = level.registryAccess();
        var player = Casters.player(h, START);
        try {
            h.assertTrue(
                    Rework.offered(access, new ItemStack(WeaponItems.SWORD)).stream()
                            .noneMatch(p -> p.id().equals(id("gnarled_branch"))),
                    "Branch on a sword");
            for (boolean staff : List.of(false, true)) {
                var item = staff ? MagicItems.STAFF : MagicItems.PART_WAND;
                var request =
                        new LootRequest(
                                Optional.empty(),
                                Optional.of(id(staff ? "staff" : "part_wand")),
                                Optional.empty(),
                                Optional.empty(),
                                Optional.of(GearSource.CHEST));
                var found =
                        WeaponRoller.roll(request, access, RandomSource.create(366)).orElseThrow();
                h.assertTrue(
                        found.is(item)
                                && Weapons.data(found).rarity().isPresent()
                                && Weapons.data(found).base().filter(b -> !b.crafted()).isPresent(),
                        "Found roll " + found);
                for (String head : HEADS) {
                    var stack = join(h, ornament(h, head), staff);
                    var data = Weapons.data(stack);
                    h.assertTrue(
                            stack.is(item)
                                    && data.blade().orElseThrow().equals(id(head))
                                    && data.base().orElseThrow().equals(Base.CRAFTED),
                            "Wrong parts " + data);
                    player.setItemInHand(InteractionHand.MAIN_HAND, stack);
                    h.assertTrue(TwoHanded.blocksOffHand(player) == staff, "Wrong hands");
                    var stats = Focus.stats(stack, level);
                    h.assertTrue(stats.damage() < 6 && stats.damage() > 0, "Iron shot " + stats);
                    if (staff)
                        h.assertTrue(
                                stats.damage()
                                        > Focus.stats(join(h, ornament(h, head), false), level)
                                                .damage(),
                                "Staff weaker than wand");
                    var reroll = new WeaponGear().reroll().orElseThrow();
                    h.assertTrue(
                            reroll.accepts(player, stack, new ItemStack(Items.AMETHYST_SHARD, 8)),
                            "Anvil refused " + data);
                    player.getRandom().setSeed(366);
                    reroll.roll(player, stack);
                    h.assertTrue(
                            Weapons.data(stack).base().equals(data.base())
                                    && Weapons.data(stack).blade().equals(data.blade()),
                            "Anvil changed parts");
                }
            }
        } finally {
            Casters.remove(player);
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void stonesSurviveAssemblyAndChanges(GameTestHelper h) {
        Casters.floor(h);
        var access = h.getLevel().registryAccess();
        var shade = weapon("left_behind_shade");
        for (boolean staff : List.of(false, true)) {
            var player = Casters.player(h, START);
            try {
                var menu =
                        new BenchMenu(
                                Workbench.MENU,
                                1,
                                player.getInventory(),
                                ContainerLevelAccess.NULL);
                var loose = epic(ornament(h, "halo"));
                loose.set(
                        WeaponComponent.TYPE,
                        WeaponComponent.of(Weapons.data(loose).withGems(List.of(shade))));
                menu.getSlot(BenchMenu.ITEM).set(loose);
                h.assertTrue(
                        menu.rework(
                                Workbench.HANDLE_TAB,
                                id(staff ? "gnarled_branch" : "wand_grip").toString(),
                                Optional.empty()),
                        "Assembly refused");
                menu.getSlot(BenchMenu.PART).set(loose.copy());
                h.assertFalse(
                        menu.rework(FocusTab.ID, id("halo").toString(), Optional.of(id("halo"))),
                        "Consumed socketed ornament");
                menu.getSlot(BenchMenu.PART).set(ornament(h, "brazier"));
                h.assertTrue(
                        menu.rework(FocusTab.ID, id("brazier").toString(), Optional.of(id("halo"))),
                        "Swap refused");
                var set =
                        new WeaponGear()
                                .withMaterial(menu.view().item(), weapon("diamond"), access)
                                .orElseThrow();
                set = ItemStack.parse(access, set.save(access)).orElseThrow();
                h.assertTrue(
                        Weapons.data(set).gems().equals(List.of(shade))
                                && Weapons.data(set).blade().equals(Optional.of(id("brazier"))),
                        "Lost stone or head");
                player.setItemInHand(InteractionHand.MAIN_HAND, set);
                var book = new ItemStack(MagicItems.SPELL_BOOK);
                book.set(
                        WeaponComponent.TYPE,
                        WeaponComponent.of(Weapons.data(book).withGems(List.of(shade))));
                player.setItemInHand(InteractionHand.OFF_HAND, book);
                h.assertTrue(ActiveGems.of(player).size() == 1, "Two shades");
                player.setOnGround(true);
                press(player, 2);
                h.assertTrue(Network.standalone(player, set, 3).isEmpty(), "Extra ability");
                h.assertTrue(Shade.state(player).isPresent(), "Shade did not activate");
                player.setItemInHand(
                        InteractionHand.MAIN_HAND,
                        new ItemStack(staff ? MagicItems.STAFF : MagicItems.PART_WAND));
                h.assertTrue(
                        ActiveGems.of(player).size() == (staff ? 0 : 1), "Wrong offhand limit");
            } finally {
                Casters.remove(player);
            }
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void changingLengthKeepsThePageAndMaterialTrade(GameTestHelper h) {
        var player = Casters.player(h, START);
        try {
            var level = h.getLevel();
            var access = level.registryAccess();
            var menu =
                    new BenchMenu(
                            Workbench.MENU, 1, player.getInventory(), ContainerLevelAccess.NULL);
            var staff = epic(join(h, ornament(h, "taloned_orb"), true));
            var shade = weapon("left_behind_shade");
            staff.set(
                    WeaponComponent.TYPE,
                    WeaponComponent.of(Weapons.data(staff).withGems(List.of(shade))));
            staff.set(MagicItems.PAGES, List.of(id("long_look")));
            staff.setDamageValue(7);
            menu.getSlot(BenchMenu.ITEM).set(staff);
            menu.getSlot(BenchMenu.MATERIAL).set(new ItemStack(Items.BONE, 8));
            h.assertTrue(
                    menu.rework(
                            Workbench.HANDLE_TAB,
                            id("wand_grip").toString(),
                            Optional.of(id("gnarled_branch"))),
                    "No shorter handle");
            var wand = menu.view().item();
            h.assertTrue(
                    wand.is(MagicItems.PART_WAND)
                            && Weapons.data(wand)
                                    .handleMaterial()
                                    .equals(Optional.of(weapon("bone")))
                            && menu.view().material().getCount() == 4,
                    "Wrong grip or cost");
            var iron = join(h, ornament(h, "taloned_orb"), false);
            h.assertTrue(
                    Focus.stats(wand, level).damage() < Focus.stats(iron, level).damage(),
                    "No trade for bone");
            h.assertTrue(
                    menu.rework(
                            Workbench.HANDLE_TAB,
                            id("gnarled_branch").toString(),
                            Optional.of(id("wand_grip"))),
                    "No longer handle");
            var changed = menu.view().item();
            h.assertTrue(
                    changed.is(MagicItems.STAFF)
                            && changed.getDamageValue() == 7
                            && Weapons.data(changed).gems().equals(List.of(shade))
                            && Focus.charge(access, changed) == 40,
                    "Lost wear, gem or charge time");
        } finally {
            Casters.remove(player);
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void chargingUsesTheMainHand(GameTestHelper h) {
        Casters.floor(h);
        var player = Casters.player(h, START);
        var stack = new ItemStack(MagicItems.STAFF);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        stack.use(h.getLevel(), player, InteractionHand.MAIN_HAND);
        h.assertTrue(player.isUsingItem() && !Casting.attack(player), "Shot during charge");
        // Advance item use explicitly for the embedded player.
        for (int i = 0; i < 20; i++) player.doTick();
        h.assertTrue(player.getTicksUsingItem() >= 20, "Charge interrupted");
        player.releaseUsingItem();
        h.assertTrue(Spells.rest(player, id("long_nail")) > 0, "Staff did not release");
        Casters.end(h, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void onePage(GameTestHelper h) {
        var player = Casters.player(h, START);
        try {
            var menu =
                    new BenchMenu(
                            Workbench.MENU, 1, player.getInventory(), ContainerLevelAccess.NULL);
            menu.getSlot(BenchMenu.ITEM).set(new ItemStack(MagicItems.STAFF));
            menu.getSlot(BenchMenu.PART).set(new ItemStack(MagicItems.SPELL_BOOK));
            var page = id("forked_tongue");
            h.assertFalse(
                    menu.rework(
                            FocusTab.ID, id("long_look").toString(), Optional.of(id("long_nail"))),
                    "Copied missing spell");
            h.assertTrue(
                    menu.rework(FocusTab.ID, page.toString(), Optional.of(id("long_nail"))),
                    "Copy refused");
            var staff = menu.view().item();
            h.assertTrue(
                    staff.get(MagicItems.PAGES).equals(List.of(page))
                            && !menu.view().part().isEmpty(),
                    "Book consumed or wrong page");
            player.setItemInHand(InteractionHand.MAIN_HAND, staff);
            h.assertTrue(MagicItems.pages(player).isEmpty(), "Staff traces with book");
            var level = h.getLevel();
            int charged =
                    staff.getUseDuration(player) - Focus.charge(level.registryAccess(), staff);
            staff.releaseUsing(level, player, charged + 1);
            h.assertTrue(Spells.rest(player, page) == 0, "Early release");
            staff.releaseUsing(level, player, charged);
            h.assertTrue(Spells.rest(player, page) > 0 && staff.getDamageValue() == 1, "No spell");
            staff.releaseUsing(level, player, charged);
            h.assertTrue(staff.getDamageValue() == 1, "Ignored rest");
        } finally {
            Casters.remove(player);
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void bolt(GameTestHelper h) {
        shot(h, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void cone(GameTestHelper h) {
        shot(h, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void burst(GameTestHelper h) {
        shot(h, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void ring(GameTestHelper h) {
        shot(h, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theFiringWeaponOwnsTheHit(GameTestHelper h) {
        Casters.floor(h);
        var player = Casters.player(h, new Vec3(3.5, 2, .5));
        var level = h.getLevel();
        var stack = join(h, ornament(h, "pronged_crystal"), false);
        var data =
                Weapons.data(stack)
                        .withMaterial(weapon("lapis"))
                        .withSpell(Optional.of(weapon("gathering_light")));
        stack.set(WeaponComponent.TYPE, WeaponComponent.of(data));
        stack.enchant(
                level.registryAccess()
                        .registryOrThrow(Registries.ENCHANTMENT)
                        .getHolderOrThrow(Enchantments.SHARPNESS),
                5);
        double plain = Focus.stats(stack, level).damage();
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var front = SpellGameTest.dummy(h, new Vec3(3.5, 2, 5.5));
        h.assertTrue(Casting.attack(player), "No shot");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        h.runAfterDelay(
                4,
                () -> {
                    h.assertTrue(500 - front.getHealth() > plain + .5, "Lost Sharpness");
                    h.assertTrue(
                            front.getZ() - h.absoluteVec(new Vec3(3.5, 2, 5.5)).z > .7,
                            "Lost Gathering Light");
                    Casters.end(h, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theKillingShotTriggersLastBreath(GameTestHelper h) {
        Casters.floor(h);
        var player = Casters.player(h, START);
        try {
            var stack = join(h, ornament(h, "halo"), true);
            var d = Weapons.data(stack);
            stack.set(
                    WeaponComponent.TYPE,
                    WeaponComponent.of(
                            new WeaponData(
                                    d.score(),
                                    d.base(),
                                    Optional.of(weapon("epic")),
                                    d.material(),
                                    d.handleMaterial(),
                                    d.blade(),
                                    d.handle(),
                                    List.of(new RolledEffect(weapon("last_breath"), .06)),
                                    d.gems(),
                                    d.spell(),
                                    d.named(),
                                    d.version())));
            player.setHealth(5);
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            var target = SpellGameTest.dummy(h, START.add(0, 0, 2));
            target.setHealth(1);
            h.assertTrue(
                    Casting.attack(player) && target.isDeadOrDying() && player.getHealth() > 5,
                    "No heal on a ring kill");
        } finally {
            Casters.remove(player);
        }
        h.succeed();
    }

    private void shot(GameTestHelper h, int index) {
        Casters.floor(h);
        var player = Casters.player(h, START);
        var stack = join(h, ornament(h, HEADS.get(index)), false);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var front = SpellGameTest.dummy(h, START.add(0, 0, 2));
        var beside = SpellGameTest.dummy(h, START.add(1.25, 0, 2));
        var behind = SpellGameTest.dummy(h, START.add(0, 0, -2));
        h.assertTrue(Casting.attack(player) && !Casting.attack(player), "Attack cadence");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        h.runAfterDelay(
                9,
                () -> {
                    h.assertTrue(front.getHealth() < 500, "Missed front " + index);
                    h.assertTrue(
                            (beside.getHealth() < 500) == (index != 0), "Side target " + index);
                    h.assertTrue((behind.getHealth() < 500) == (index == 3), "Behind " + index);
                    Casters.end(h, player);
                });
    }
}
