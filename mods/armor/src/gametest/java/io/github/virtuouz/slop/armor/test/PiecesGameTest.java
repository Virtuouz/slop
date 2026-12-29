package io.github.virtuouz.slop.armor.test;

import static io.github.virtuouz.slop.armor.test.TestArmor.near;

import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.impl.Armor;
import io.github.virtuouz.slop.armor.impl.ArmorConfig;
import io.github.virtuouz.slop.armor.impl.ArmorGear;
import io.github.virtuouz.slop.armor.impl.ArmorRegistries;
import io.github.virtuouz.slop.armor.impl.ArmorRoll;
import io.github.virtuouz.slop.armor.impl.ArmorRoller;
import io.github.virtuouz.slop.armor.impl.ArmorTooltip;
import io.github.virtuouz.slop.armor.impl.ArmorWorkbench;
import io.github.virtuouz.slop.armor.impl.Weight;
import io.github.virtuouz.slop.armor.impl.shell.ArmorSpells;
import io.github.virtuouz.slop.armor.impl.shell.Fit;
import io.github.virtuouz.slop.armor.impl.shell.Refit;
import io.github.virtuouz.slop.armor.impl.shell.ShellArmor;
import io.github.virtuouz.slop.armor.impl.shell.ShellMaterial;
import io.github.virtuouz.slop.armor.impl.shell.ShellMaterial.Trade;
import io.github.virtuouz.slop.armor.impl.shell.Shells;
import io.github.virtuouz.slop.core.api.combat.ArmorWeight;
import io.github.virtuouz.slop.core.api.gear.GearSource;
import io.github.virtuouz.slop.core.api.gear.MaterialFamily;
import io.github.virtuouz.slop.core.api.gear.bench.BenchMenu;
import io.github.virtuouz.slop.core.api.gear.score.GearScore;
import io.github.virtuouz.slop.core.api.gear.score.ScoreRange;
import io.github.virtuouz.slop.core.api.loot.LootRequest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;

/** Pieces put together from cut, material and lining. */
public final class PiecesGameTest implements FabricGameTest {
    private static final ResourceLocation PLATE = SlopArmor.id("plate");
    private static final ResourceLocation MAIL = SlopArmor.id("mail");
    private static final ResourceLocation WRAP = SlopArmor.id("wrap");
    private static final ResourceLocation COAT = test("coat");
    private static final ResourceLocation CORAL = test("coral");
    private static final ResourceLocation KELP = test("kelp");
    private static final ResourceLocation MARROW = SlopArmor.id("marrow_fat");
    private static final List<ResourceLocation> FAMILIES =
            List.of(MaterialFamily.METAL, MaterialFamily.BONE, MaterialFamily.ARCANE);

    private static ResourceLocation test(String name) {
        return ResourceLocation.fromNamespaceAndPath("slop_armor_test", name);
    }

    private static HolderLookup.Provider data(GameTestHelper helper) {
        return helper.getLevel().registryAccess();
    }

    private static ItemStack piece(
            GameTestHelper helper,
            ShellArmor item,
            ResourceLocation cut,
            ResourceLocation material,
            int tier) {
        return Shells.create(
                data(helper), item, new Fit.Parts(cut, material), Optional.of(MARROW), tier);
    }

    private static void wear(
            GameTestHelper helper, ServerPlayer player, ResourceLocation cut, ResourceLocation of) {
        for (ShellArmor item : Shells.PIECES) {
            player.setItemSlot(item.getEquipmentSlot(), piece(helper, item, cut, of, 3));
        }
        // Only then does the game see what is worn.
        player.doTick();
    }

    private static double gives(ItemStack stack, EquipmentSlot slot, Holder<Attribute> what) {
        double[] sum = {0};
        stack.forEachModifier(slot, (a, m) -> sum[0] += a.equals(what) ? m.amount() : 0);
        return sum[0];
    }

    private static String refused(Refit.Result result) {
        return result instanceof Refit.Refused(Component why) ? why.getString() : "";
    }

    static void freePieces(boolean on, Runnable test) {
        ArmorConfig before = ArmorConfig.file().get();
        try {
            ArmorConfig.file()
                    .save(
                            new ArmorConfig(
                                    before.version(),
                                    before.enabled(),
                                    before.found(),
                                    before.effects(),
                                    before.chances(),
                                    before.excluded(),
                                    before.gemsPerPiece(),
                                    before.rerollMaterials(),
                                    before.rerollLevels(),
                                    before.weight(),
                                    before.trims(),
                                    on,
                                    before.gemChests()));
            test.run();
        } finally {
            ArmorConfig.file().save(before);
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aPackAddsCutMaterialAndLiningWithFilesOnly(GameTestHelper helper) {
        var registries = data(helper);
        helper.assertTrue(
                ArmorRegistries.problems(registries).stream()
                        .noneMatch(line -> line.contains("coat") || line.contains("coral")),
                "Problems: " + ArmorRegistries.problems(registries));
        ItemStack made =
                Shells.create(
                        registries,
                        Shells.HELMET,
                        new Fit.Parts(COAT, CORAL),
                        Optional.of(KELP),
                        3);
        helper.assertTrue(Weight.of(made) == Weight.LIGHT, "Weight " + Weight.of(made));
        // Half of netherite's 407, rounded.
        near(helper, made.getMaxDamage(), 204, "Durability");
        near(
                helper,
                gives(made, EquipmentSlot.HEAD, Attributes.KNOCKBACK_RESISTANCE),
                0.12,
                "Knockback resistance");
        helper.assertTrue(
                Shells.HELMET.isValidRepairItem(made, new ItemStack(Items.BRAIN_CORAL))
                        && !Shells.HELMET.isValidRepairItem(made, new ItemStack(Items.BONE)),
                "What repairs it");
        helper.assertTrue(
                new ArmorGear().metals(made, registries).equals(Map.of(test("living"), 1.0)),
                "Trait of " + new ArmorGear().metals(made, registries));
        // Neither pair has a file: one has a look of its own, the other the cut's.
        helper.assertTrue(
                Shells.look(registries, ShellArmor.fit(made)).equals(test("coral_coat"))
                        && Shells.look(
                                        registries,
                                        new Fit(COAT, MaterialFamily.BONE, Optional.empty()))
                                .equals(test("coat")),
                "Looks");
        // The pack's material on our cut and ours on the pack's, at the bench.
        ItemStack ours = piece(helper, Shells.HELMET, PLATE, MaterialFamily.METAL, 3);
        ItemStack coral = new ItemStack(Items.BRAIN_CORAL, 9);
        if (!(Refit.shell(registries, ours, coral, COAT) instanceof Refit.Change change)) {
            helper.fail(refused(Refit.shell(registries, ours, coral, COAT)));
            return;
        }
        helper.assertTrue(
                change.cost() == 3
                        && ShellArmor.fit(change.item())
                                .equals(new Fit(COAT, CORAL, Optional.of(MARROW))),
                "Swapped to " + ShellArmor.fit(change.item()));
        near(helper, change.item().getMaxDamage(), 204, "Durability after the swap");
        helper.succeed();
    }

    /** As version 0.1.0 of #210 wrote them: only a shell and a lining. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void piecesSavedBeforeLoadUnchanged(GameTestHelper helper) throws Exception {
        var registries = data(helper);
        for (String set : List.of("bone_set", "rift_set")) {
            CompoundTag saved =
                    TagParser.parseTag(
                            "{id:\"slop_armor:shell_chestplate\",count:1,components:{"
                                    + "\"slop_armor:fit\":{shell:\"slop_armor:"
                                    + set
                                    + "\",lining:\"slop_armor:marrow_fat\"},"
                                    + "\"minecraft:damage\":17,\"minecraft:max_damage\":592,"
                                    + "\"minecraft:fire_resistant\":{},"
                                    + "\"minecraft:custom_data\":{\"slop_armor:roll\":{tier:5,"
                                    + "rarity:\"slop_armor:epic\"}},"
                                    + "\"minecraft:attribute_modifiers\":{modifiers:["
                                    + modifier("armor", 8)
                                    + ","
                                    + modifier("armor_toughness", 3)
                                    + ","
                                    + modifier("knockback_resistance", 0.1)
                                    + "]}}}");
            ItemStack stack = ItemStack.parse(registries, saved).orElseThrow();
            helper.assertTrue(
                    ShellArmor.fit(stack).equals(new Fit(SlopArmor.id(set), Optional.of(MARROW))),
                    set + " is " + ShellArmor.fit(stack));
            EquipmentSlot slot = EquipmentSlot.CHEST;
            near(helper, gives(stack, slot, Attributes.ARMOR), 9, set + ": armor");
            near(helper, gives(stack, slot, Attributes.ARMOR_TOUGHNESS), 3, set + ": toughness");
            near(helper, gives(stack, slot, Attributes.KNOCKBACK_RESISTANCE), 0.1, set + ": push");
            near(helper, gives(stack, slot, Attributes.ATTACK_DAMAGE), 0, set + ": damage");
            near(helper, stack.getMaxDamage(), 592, set + ": durability");
            near(helper, stack.getDamageValue(), 17, set + ": wear");
            helper.assertTrue(Armor.tier(stack) == 5, set + ": tier");
            helper.assertTrue(
                    Weight.of(stack) == (set.equals("bone_set") ? Weight.HEAVY : Weight.LIGHT),
                    set + ": weight");
            CompoundTag fit =
                    ((CompoundTag) stack.save(registries))
                            .getCompound("components")
                            .getCompound("slop_armor:fit");
            helper.assertTrue(
                    fit.equals(saved.getCompound("components").getCompound("slop_armor:fit")),
                    "Saved as " + fit);
        }
        helper.succeed();
    }

    private static String modifier(String attribute, double amount) {
        return "{type:\"minecraft:generic."
                + attribute
                + "\",id:\"minecraft:armor.chestplate\",amount:"
                + amount
                + "d,operation:\"add_value\",slot:\"chest\"}";
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aPieceIsSavedWithAllItsParts(GameTestHelper helper) {
        var registries = data(helper);
        ItemStack stack = piece(helper, Shells.BOOTS, WRAP, MaterialFamily.ARCANE, 2);
        stack.set(
                Fit.TYPE,
                new Fit(
                        Optional.empty(),
                        ShellArmor.fit(stack).parts(),
                        Optional.of(MARROW),
                        Optional.of(test("spell"))));
        ItemStack back = ItemStack.parse(registries, stack.save(registries)).orElseThrow();
        helper.assertTrue(ItemStack.matches(stack, back), "Loaded as " + back.getComponents());
        helper.succeed();
    }

    /** Every value so that more is better. */
    private static double[] values(Trade trade) {
        return new double[] {
            trade.armor(),
            trade.durability(),
            trade.knockbackResistance(),
            -trade.blockLeak(),
            -trade.blockCost(),
            trade.damage(),
            trade.spellChance()
        };
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void noMaterialIsAheadInEveryValue(GameTestHelper helper) {
        for (boolean spells : new boolean[] {false, true}) {
            for (ResourceLocation one : FAMILIES) {
                for (ResourceLocation other : FAMILIES) {
                    double[] a = values(family(helper, one).trade(spells));
                    double[] b = values(family(helper, other).trade(spells));
                    boolean better = false;
                    boolean worse = false;
                    for (int i = 0; i < a.length; i++) {
                        better |= a[i] > b[i];
                        worse |= a[i] < b[i];
                    }
                    helper.assertTrue(
                            !better || worse, one + " is ahead of " + other + ", " + spells);
                }
            }
        }
        helper.assertFalse(ArmorSpells.exist(), "There are spells: arcane pays now");
        helper.assertTrue(
                family(helper, MaterialFamily.ARCANE).trade(false).equals(Trade.NONE),
                "Arcane pays for nothing");
        helper.succeed();
    }

    private static ShellMaterial family(GameTestHelper helper, ResourceLocation id) {
        return Shells.material(data(helper), id).orElseThrow();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void fourPiecesStayWithinTheLimits(GameTestHelper helper) {
        ServerPlayer player = ShellGameTest.player(helper);
        double hit = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        for (ResourceLocation cut : List.of(PLATE, MAIL, WRAP)) {
            for (ResourceLocation material : FAMILIES) {
                String what = cut + " of " + material;
                wear(helper, player, cut, material);
                boolean bone = material.equals(MaterialFamily.BONE);
                near(helper, player.getAttributeValue(Attributes.ARMOR), 20, what + ": armor");
                near(
                        helper,
                        player.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE),
                        bone ? 0.6 : 0.4,
                        what + ": push");
                near(
                        helper,
                        player.getAttributeValue(Attributes.ATTACK_DAMAGE),
                        bone ? hit * 0.92 : hit,
                        what + ": damage");
                Trade all = Shells.trade(player);
                near(helper, all.blockLeak(), bone ? 0.88 : 1, what + ": block leak");
                near(helper, all.blockCost(), bone ? 0.88 : 1, what + ": block cost");
                // As soon as arcane pays, it is with less armor, never more.
                helper.assertTrue(
                        family(helper, material).trade(true).armor() <= 0, what + ": raises armor");
            }
        }
        // What the engine is told: mail changes nothing itself.
        wear(helper, player, MAIL, MaterialFamily.BONE);
        near(helper, ArmorWeight.of(player).blockLeak(), 0.88, "The engine's leak");
        ShellGameTest.done(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void setsPayNothingForTheirMaterialAndNeedNoOtherMod(GameTestHelper helper) {
        helper.assertFalse(
                FabricLoader.getInstance().isModLoaded("slop_weapons"), "Slop Weapons is here");
        ResourceLocation set = SlopArmor.id("bone_set");
        helper.assertTrue(
                Shells.shell(data(helper), set)
                        .orElseThrow()
                        .material()
                        .equals(Optional.of(MaterialFamily.BONE)),
                "The set has no material");
        ServerPlayer player = ShellGameTest.player(helper);
        double hit = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        for (ShellArmor item : Shells.PIECES) {
            player.setItemSlot(
                    item.getEquipmentSlot(), Shells.create(item, set, Optional.empty(), 3));
        }
        player.doTick();
        near(helper, player.getAttributeValue(Attributes.ATTACK_DAMAGE), hit, "Damage");
        near(helper, player.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0.4, "Push");
        helper.assertTrue(Shells.trade(player).equals(Trade.NONE), "A trade");
        ShellGameTest.done(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    @SuppressWarnings("removal")
    public void theBenchSwapsTheShellOnlyWithTheSetting(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack before = piece(helper, Shells.CHESTPLATE, PLATE, MaterialFamily.METAL, 3);
        before.set(DataComponents.CUSTOM_NAME, Component.literal("Mine"));
        before.setDamageValue(17);
        before.enchant(
                data(helper)
                        .lookupOrThrow(Registries.ENCHANTMENT)
                        .getOrThrow(Enchantments.PROTECTION),
                3);
        try {
            for (boolean on : new boolean[] {false, true}) {
                freePieces(
                        on,
                        () -> {
                            BlockPos at = new BlockPos(1, 2, 1);
                            helper.setBlock(at, ArmorWorkbench.BLOCK);
                            BenchMenu menu =
                                    new BenchMenu(
                                            ArmorWorkbench.MENU,
                                            1,
                                            player.getInventory(),
                                            ContainerLevelAccess.create(
                                                    helper.getLevel(), helper.absolutePos(at)));
                            menu.getSlot(BenchMenu.ITEM).set(before.copy());
                            ItemStack bones = new ItemStack(Items.BONE, 9);
                            menu.getSlot(BenchMenu.MATERIAL).set(bones);
                            helper.assertTrue(
                                    menu.rework(
                                                    Shells.SHELL_TAB,
                                                    MAIL.toString(),
                                                    Optional.of(PLATE))
                                            == on,
                                    "With the setting " + on);
                            ItemStack after = menu.getSlot(BenchMenu.ITEM).getItem();
                            Fit fit =
                                    on
                                            ? new Fit(
                                                    MAIL, MaterialFamily.BONE, Optional.of(MARROW))
                                            : ShellArmor.fit(before);
                            helper.assertTrue(
                                    ShellArmor.fit(after).equals(fit),
                                    "Fit " + ShellArmor.fit(after));
                            ItemStack copy = after.copy();
                            copy.set(Fit.TYPE, before.get(Fit.TYPE));
                            helper.assertTrue(
                                    ItemStack.matches(before, copy), "Something else changed");
                            near(
                                    helper,
                                    menu.getSlot(BenchMenu.MATERIAL).getItem().getCount(),
                                    on ? 3 : 9,
                                    "Bones left");
                        });
            }
        } finally {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void whatShellCantBeFittedSaysWhy(GameTestHelper helper) {
        var registries = data(helper);
        ItemStack free = piece(helper, Shells.HELMET, PLATE, MaterialFamily.METAL, 3);
        ItemStack worn = free.copy();
        worn.setDamageValue(300);
        ItemStack set = Shells.create(Shells.HELMET, SlopArmor.id("rift_set"), Optional.empty(), 3);
        ItemStack iron = new ItemStack(Items.IRON_INGOT, 9);
        List<String> reasons =
                List.of(
                        refused(
                                Refit.shell(
                                        registries, new ItemStack(Items.IRON_HELMET), iron, MAIL)),
                        refused(Refit.shell(registries, set, iron, MAIL)),
                        refused(Refit.shell(registries, free, iron, PLATE)),
                        refused(Refit.shell(registries, free, iron.copyWithCount(1), MAIL)),
                        refused(Refit.shell(registries, free, new ItemStack(Items.DIRT, 9), MAIL)),
                        refused(Refit.shell(registries, free, iron, test("nothing"))),
                        // It would be broken at once: coral lasts 204.
                        refused(
                                Refit.shell(
                                        registries,
                                        worn,
                                        new ItemStack(Items.BRAIN_CORAL, 9),
                                        MAIL)));
        helper.assertTrue(
                reasons.stream().distinct().count() == reasons.size()
                        && reasons.stream()
                                .noneMatch(r -> r.isEmpty() || r.contains("refit.slop_armor")),
                "Reasons: " + reasons);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void lootHasFreePiecesOnlyWithTheSettingAndOddPairsRarely(GameTestHelper helper) {
        helper.assertTrue(ArmorConfig.DEFAULT.freePieces(), "Off by itself");
        freePieces(false, () -> helper.assertTrue(found(helper).isEmpty(), "Free pieces in loot"));
        freePieces(
                true,
                () -> {
                    Map<Boolean, Long> usual =
                            found(helper).stream()
                                    .collect(
                                            Collectors.partitioningBy(
                                                    fit -> usual(helper, fit),
                                                    Collectors.counting()));
                    helper.assertTrue(
                            usual.get(false) > 0 && usual.get(true) > usual.get(false) * 3,
                            "Usual and odd: " + usual);
                });
        helper.succeed();
    }

    private static boolean usual(GameTestHelper helper, Fit fit) {
        ResourceLocation material = fit.parts().orElseThrow().material();
        return Shells.cut(data(helper), fit.parts().get().cut())
                        .orElseThrow()
                        .materials()
                        .containsKey(material)
                && Shells.lining(data(helper), fit.lining().orElseThrow())
                        .orElseThrow()
                        .materials()
                        .containsKey(material);
    }

    /** The free pieces among many finds, always the same ones. */
    private static List<Fit> found(GameTestHelper helper) {
        RandomSource random = RandomSource.create(314);
        List<Fit> found = new ArrayList<>();
        Map<ResourceLocation, Integer> sets = new HashMap<>();
        for (int i = 0; i < 3000; i++) {
            ItemStack stack =
                    ArmorRoller.create(
                                    new LootRequest(
                                            new ScoreRange(130, 165),
                                            Optional.of(SlopArmor.id("armor")),
                                            Optional.empty(),
                                            Optional.empty()),
                                    data(helper),
                                    random)
                            .orElseThrow();
            if (stack.getItem() instanceof ShellArmor) {
                Fit fit = ShellArmor.fit(stack);
                fit.shell().ifPresent(id -> sets.merge(id, 1, Integer::sum));
                if (fit.parts().isPresent()) {
                    found.add(fit);
                }
            }
        }
        helper.assertTrue(sets.size() == 2, "Sets " + sets);
        return found;
    }

    /** A look is only a look: loot takes a grand piece for no better than a plain one. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aLookAddsNothingToTheScore(GameTestHelper helper) {
        ResourceLocation set = SlopArmor.id("bone_set");
        for (ShellArmor item : Shells.PIECES) {
            for (int step = 1; step <= 3; step++) {
                double of =
                        Armor.score(Shells.create(item, set, Optional.empty(), step)).orElseThrow();
                for (ResourceLocation material : FAMILIES) {
                    double first = 0;
                    for (ResourceLocation cut : List.of(WRAP, MAIL, PLATE)) {
                        ItemStack stack = piece(helper, item, cut, material, step);
                        double plain = Armor.score(stack).orElseThrow();
                        first = first == 0 ? plain : first;
                        String what = item + " " + step + " " + cut + " of " + material;
                        near(helper, plain, first, what + " against another cut");
                        // What bone gives and takes counts a little.
                        helper.assertTrue(
                                Math.abs(plain / of - 1) < 0.03, what + ": " + plain + ", " + of);
                        List<String> names =
                                List.of("common", "uncommon", "rare", "epic", "legendary");
                        for (String name : names) {
                            new ArmorRoll(
                                            Optional.empty(),
                                            Optional.of(SlopArmor.id(name)),
                                            List.of(),
                                            List.of())
                                    .write(stack);
                            helper.assertTrue(
                                    Armor.form(stack, data(helper)) == names.indexOf(name) + 1,
                                    what + ": form of " + name);
                            near(helper, Armor.score(stack).orElseThrow(), plain, what + name);
                        }
                    }
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void freePiecesKeepToTheScoresTheirSourceAsksFor(GameTestHelper helper) {
        RandomSource random = RandomSource.create(330);
        freePieces(
                true,
                () -> {
                    for (GearSource source :
                            List.of(GearSource.CHEST, GearSource.STRONG_MOB, GearSource.BOSS)) {
                        ScoreRange wanted = GearScore.usual(source);
                        int free = 0;
                        for (int i = 0; i < 2000; i++) {
                            LootRequest request =
                                    new LootRequest(
                                            wanted,
                                            Optional.of(SlopArmor.id("armor")),
                                            Optional.empty(),
                                            Optional.empty());
                            ItemStack stack =
                                    ArmorRoller.create(request, data(helper), random).orElseThrow();
                            if (stack.getItem() instanceof ShellArmor
                                    && ShellArmor.fit(stack).parts().isPresent()) {
                                free++;
                                double score = Armor.score(stack).orElseThrow();
                                helper.assertTrue(
                                        wanted.away(score) == 0,
                                        source + ": " + score + " for " + ShellArmor.fit(stack));
                            }
                        }
                        helper.assertTrue(free > 50, source + ": only " + free);
                    }
                });
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aWornPieceSumsUpTheOutfit(GameTestHelper helper) {
        ServerPlayer player = ShellGameTest.player(helper);
        ResourceLocation set = SlopArmor.id("rift_set");
        for (ShellArmor item : List.of(Shells.HELMET, Shells.CHESTPLATE)) {
            player.setItemSlot(
                    item.getEquipmentSlot(), Shells.create(item, set, Optional.empty(), 3));
        }
        for (ShellArmor item : List.of(Shells.LEGGINGS, Shells.BOOTS)) {
            player.setItemSlot(
                    item.getEquipmentSlot(), piece(helper, item, PLATE, MaterialFamily.BONE, 3));
        }
        ArmorTooltip.viewer(() -> player);
        try {
            ItemStack boots = player.getItemBySlot(EquipmentSlot.FEET);
            String worn = lines(helper, boots);
            helper.assertTrue(
                    worn.contains("Everything you wear")
                            && worn.contains("Thin Place")
                            && worn.contains("10% more knockback resistance")
                            && worn.contains("4% less melee damage"),
                    worn);
            // There is no engine here, so blocks and weights mean nothing.
            helper.assertFalse(worn.contains("block"), worn);
            helper.assertFalse(
                    lines(helper, boots.copy()).contains("Everything you wear"), "Not worn");
            helper.assertTrue(
                    boots.getHoverName().getString().equals("Bone Plate Boots"),
                    boots.getHoverName().getString());
        } finally {
            ArmorTooltip.viewer(() -> null);
        }
        ShellGameTest.done(helper, player);
    }

    private static String lines(GameTestHelper helper, ItemStack stack) {
        return ArmorTooltip.lines(stack, data(helper), Optional.empty()).stream()
                .map(Component::getString)
                .collect(Collectors.joining("\n"));
    }
}
