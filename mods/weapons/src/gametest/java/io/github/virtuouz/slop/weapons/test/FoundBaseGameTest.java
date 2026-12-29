package io.github.virtuouz.slop.weapons.test;

import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.gear.GearDraw;
import io.github.virtuouz.slop.core.api.gear.GearMod;
import io.github.virtuouz.slop.core.api.gear.GearSource;
import io.github.virtuouz.slop.core.api.gear.RolledEffect;
import io.github.virtuouz.slop.core.api.gear.score.Range;
import io.github.virtuouz.slop.core.api.gear.score.ScoreRange;
import io.github.virtuouz.slop.core.api.loot.LootRequest;
import io.github.virtuouz.slop.core.api.loot.LootRequests;
import io.github.virtuouz.slop.weapons.impl.Enchanting;
import io.github.virtuouz.slop.weapons.impl.OtherTooltip;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.WeaponGear;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.WeaponRoller;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.data.Base;
import io.github.virtuouz.slop.weapons.impl.data.FoundBase;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.ToDoubleFunction;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.enchantment.Enchantments;

/** Materials set the level, and a found weapon rolls its base once. */
public final class FoundBaseGameTest implements FabricGameTest {
    private static final int ROLLS = 2000;
    private static final Base GOOD = new Base(1.15, 1.02, 1.02, 1.1, 1.05);
    private static final Map<String, ToDoubleFunction<Base>> NUMBERS =
            Map.of(
                    "damage", Base::damage,
                    "speed", Base::speed,
                    "reach", Base::reach,
                    "durability", Base::durability,
                    "block", Base::block);

    @GameTest(template = EMPTY_STRUCTURE)
    public void onlyFindsRollOtherGreatBlades(GameTestHelper helper) {
        RegistryAccess registries = helper.getLevel().registryAccess();
        RandomSource random = RandomSource.create(630);
        Set<ResourceLocation> found = new HashSet<>();
        for (GearSource source : List.of(GearSource.CRAFTED, GearSource.CHEST)) {
            LootRequest request =
                    new LootRequest(
                            Optional.empty(),
                            Optional.of(id("ultra_greatsword")),
                            Optional.empty(),
                            Optional.empty(),
                            Optional.of(source));
            for (int i = 0; i < 100; i++) {
                ItemStack stack = WeaponRoller.roll(request, registries, random).orElseThrow();
                WeaponData data = Weapons.data(stack);
                ResourceLocation blade = data.blade().orElseThrow();
                if (source == GearSource.CRAFTED) {
                    helper.assertTrue(blade.equals(id("coulter")), "Crafted " + blade);
                    helper.assertTrue(
                            data.base().orElseThrow().equals(Base.CRAFTED), "Wrong base " + data);
                } else {
                    found.add(blade);
                }
            }
        }
        helper.assertTrue(
                found.containsAll(List.of(id("coulter"), id("tine"), id("ploughshare"))),
                "Found " + found);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theRangesOfTheSourcesAreAsDecided(GameTestHelper helper) {
        RegistryAccess registries = helper.getLevel().registryAccess();
        Map<GearSource, Range> decided =
                Map.of(
                        GearSource.CHEST, new Range(0.95, 1.15),
                        GearSource.FISHING, new Range(0.95, 1.15),
                        GearSource.TRADE, new Range(0.95, 1.15),
                        GearSource.MOB, new Range(0.95, 1.15),
                        GearSource.STRONG_MOB, new Range(1.05, 1.25),
                        GearSource.BOSS, new Range(1.2, 1.5),
                        GearSource.CRAFTED, Range.ONE);
        for (GearSource source : GearSource.values()) {
            FoundBase found = WeaponRegistries.found(registries, source);
            for (Range range : List.of(found.damage(), found.durability(), found.block())) {
                helper.assertTrue(range.equals(decided.get(source)), source + ": " + found);
            }
            for (Range narrow : List.of(found.speed(), found.reach())) {
                helper.assertTrue(narrow.min() >= 0.97 && narrow.max() <= 1.1, "Feel: " + found);
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void ourWeaponsAndOthersRollWithinTheirSource(GameTestHelper helper) {
        RegistryAccess registries = helper.getLevel().registryAccess();
        GearDraw draw = new WeaponGear().draw().orElseThrow();
        for (GearSource source : GearSource.values()) {
            RandomSource random = RandomSource.create(329);
            FoundBase found = WeaponRegistries.found(registries, source);
            Base low = new Base(9, 9, 9, 9, 9);
            Base high = new Base(0.01, 0.01, 0.01, 0.01, 0.01);
            for (int i = 0; i < ROLLS; i++) {
                Base base =
                        Weapons.data(roll(registries, 0, 265, source, random)).base().orElseThrow();
                within(helper, found, base, source);
                low = each(low, base, true);
                high = each(high, base, false);

                ItemStack sword = new ItemStack(Items.IRON_SWORD);
                draw.draw(sword, source, registries, random);
                Weapons.data(sword).base().ifPresent(b -> within(helper, found, b, source));
            }
            // All of each range comes up.
            Base least = low;
            Base most = high;
            NUMBERS.forEach((name, number) -> {
                Range range = range(found, name);
                double part = (range.max() - range.min()) * 0.05;
                helper.assertTrue(
                        number.applyAsDouble(least) <= range.min() + part
                                && number.applyAsDouble(most) >= range.max() - part,
                        source + " " + name + ": " + least + " to " + most);
            });
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void craftedOnesAreExactlyTheirMaterial(GameTestHelper helper) {
        RegistryAccess registries = helper.getLevel().registryAccess();
        GearDraw draw = new WeaponGear().draw().orElseThrow();
        RandomSource random = RandomSource.create(1);
        int rolled = 0;
        for (int i = 0; i < 400; i++) {
            ItemStack sword = new ItemStack(Items.IRON_SWORD);
            draw.draw(sword, GearSource.CRAFTED, registries, random);
            if (Weapons.isRolled(sword)) {
                rolled++;
                helper.assertTrue(
                        Weapons.data(sword).base().equals(Optional.of(Base.CRAFTED)),
                        "Crafted: " + Weapons.data(sword));
                near(helper, 6, damage(sword), "Vanilla's iron");
                helper.assertTrue(sword.getMaxDamage() == 250, "" + sword.getMaxDamage());
            }
        }
        helper.assertTrue(rolled > 50, "Only " + rolled + " rolled");

        // As much as vanilla's swords, and bone a tenth less for what it gives.
        near(helper, 5.5, damage(sword(registries, "copper", "copper", Base.CRAFTED)), "Copper");
        near(helper, 6, damage(sword(registries, "iron", "iron", Base.CRAFTED)), "Iron");
        near(helper, 7, damage(sword(registries, "diamond", "diamond", Base.CRAFTED)), "Diamond");
        ItemStack netherite = sword(registries, "netherite", "netherite", Base.CRAFTED);
        near(helper, 8, damage(netherite), "Netherite");
        near(helper, 1.6, speed(netherite), "Speed");
        near(helper, 0, more(netherite, Attributes.ENTITY_INTERACTION_RANGE), "Reach");
        near(helper, 5.4, damage(sword(registries, "bone", "bone", Base.CRAFTED)), "Bone");
        helper.succeed();
    }

    /** Trails of crafted weapons stop at Rare, so what is found must never count as crafted. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aFoundOneIsNeverTakenForACraftedOne(GameTestHelper helper) {
        RegistryAccess registries = helper.getLevel().registryAccess();
        Base plain = new Base(1, 1, 1, 1, 1);
        for (ItemStack found : List.of(sword(registries, "iron", "iron", plain), found(plain))) {
            helper.assertFalse(Gear.identity(found).crafted(), "Found: " + Weapons.data(found));
        }
        ItemStack crafted = sword(registries, "iron", "iron", Base.CRAFTED);
        for (ItemStack stack : List.of(crafted, found(Base.CRAFTED))) {
            helper.assertTrue(Gear.identity(stack).crafted(), "Crafted: " + Weapons.data(stack));
        }
        // It stays so when parts change, and when the weapon is saved.
        swap(helper, crafted, Items.DIAMOND, "straight_blade");
        var context = registries.createSerializationContext(NbtOps.INSTANCE);
        ItemStack loaded =
                ItemStack.CODEC
                        .parse(context, ItemStack.CODEC.encodeStart(context, crafted).getOrThrow())
                        .getOrThrow();
        helper.assertTrue(Gear.identity(loaded).crafted(), "Loaded: " + Weapons.data(loaded));
        helper.assertTrue(
                Gear.identity(new ItemStack(Items.IRON_SWORD)).equals(GearMod.Identity.PLAIN),
                "Without a roll");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aCheapPartNeverHasTheLevelOfADearOne(GameTestHelper helper) {
        RegistryAccess registries = helper.getLevel().registryAccess();
        double cheapHandle = damage(sword(registries, "netherite", "copper", Base.CRAFTED));
        double cheapBlade = damage(sword(registries, "copper", "netherite", Base.CRAFTED));
        near(helper, (8 * 2 + 5.5) / 3, cheapHandle, "Copper handle");
        near(helper, (5.5 * 2 + 8) / 3, cheapBlade, "Copper blade");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void eachNumberActsOnItsOwn(GameTestHelper helper) {
        RegistryAccess registries = helper.getLevel().registryAccess();
        ItemStack strong = sword(registries, "netherite", "netherite", new Base(1.5, 1, 1, 1, 1));
        near(helper, 12, damage(strong), "Damage");
        near(helper, 1.6, speed(strong), "Speed of a strong one");
        helper.assertTrue(strong.getMaxDamage() == 2031, "" + strong.getMaxDamage());

        ItemStack handy =
                sword(registries, "netherite", "netherite", new Base(1, 1.05, 1.06, 1.2, 1));
        near(helper, 8, damage(handy), "Damage of a fast one");
        near(helper, 1.68, speed(handy), "Speed");
        near(helper, 0.18, more(handy, Attributes.ENTITY_INTERACTION_RANGE), "Reach");
        helper.assertTrue(handy.getMaxDamage() == 2437, "" + handy.getMaxDamage());

        // A dagger is as fast as a weapon can be. More of it goes into the hit.
        ItemStack dagger = new ItemStack(WeaponItems.DAGGER);
        dagger.set(
                WeaponComponent.TYPE,
                WeaponComponent.of(
                        data("netherite", "netherite", "shiv_blade", List.of())
                                .withBase(new Base(1, 1.05, 1, 1, 1))));
        Weapons.refresh(dagger, registries);
        near(helper, 2, speed(dagger), "Speed of a dagger");
        near(helper, 8 * 1.6 * 0.9 / 2 * 1.05, damage(dagger), "Damage of a dagger");
        helper.succeed();
    }

    /** What is asked for chooses the material and the part of a range, never more than it. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void requestsStayWithinTheirSource(GameTestHelper helper) {
        RegistryAccess registries = helper.getLevel().registryAccess();
        RandomSource random = RandomSource.create(5);
        double iron = damage(new ItemStack(Items.IRON_SWORD));
        for (int i = 0; i < ROLLS; i++) {
            ItemStack star = roll(registries, 170, 265, GearSource.BOSS, random);
            double best = Weapons.score(star, registries).orElseThrow();
            helper.assertTrue(best >= 170 - 1e-6 && best <= 265 + 1e-6, "Nether Star " + best);
            ItemStack netherite = roll(registries, 145, 210, GearSource.BOSS, random);
            double score = Weapons.score(netherite, registries).orElseThrow();
            helper.assertTrue(
                    score >= 145 - 1e-6 && score <= 210 + 1e-6, "Netherite boss " + score);

            // No ordinary mob has something that good, so it gives its best instead.
            Base most =
                    Weapons.data(roll(registries, 205, 265, GearSource.MOB, random))
                            .base()
                            .orElseThrow();
            near(helper, 1.15, most.damage(), "The best of a mob");
        }
        near(helper, 6, iron, "Vanilla's iron stays");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aRefitKeepsThePercentagesAndGainsNothing(GameTestHelper helper) {
        RegistryAccess registries = helper.getLevel().registryAccess();
        ItemStack sword = sword(registries, "iron", "iron", GOOD);
        ItemStack start = sword.copy();
        near(helper, 6 * 1.15, damage(sword), "Iron");
        swap(helper, sword, Items.NETHERITE_INGOT, "straight_blade");
        near(helper, (8 * 2 + 6) / 3.0 * 1.15, damage(sword), "Netherite blade");
        swap(helper, sword, Items.NETHERITE_INGOT, "short_grip");
        near(helper, 8 * 1.15, damage(sword), "Netherite");
        near(helper, 1.6 * 1.02, speed(sword), "Speed");
        helper.assertTrue(sword.getMaxDamage() == Math.round(2031 * 1.1), "Durability");
        helper.assertTrue(
                Weapons.data(sword).base().equals(Optional.of(GOOD)), "" + Weapons.data(sword));

        // There and back is the same weapon.
        swap(helper, sword, Items.IRON_INGOT, "straight_blade");
        swap(helper, sword, Items.IRON_INGOT, "short_grip");
        helper.assertTrue(ItemStack.matches(start, sword), start + " became " + sword);

        // A crafted one stays crafted, however often its parts change.
        ItemStack crafted = sword(registries, "iron", "iron", Base.CRAFTED);
        for (Item item : List.of(Items.DIAMOND, Items.BONE, Items.NETHERITE_INGOT)) {
            swap(helper, crafted, item, "straight_blade");
            swap(helper, crafted, item, "short_grip");
            helper.assertTrue(
                    Weapons.data(crafted).base().equals(Optional.of(Base.CRAFTED)), "Raised");
        }
        near(helper, 8, damage(crafted), "Crafted netherite");
        helper.succeed();
    }

    /** A weapon from before keeps its strength, whatever it is made of later. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void anOldWeaponGoesByItsScore(GameTestHelper helper) {
        RegistryAccess registries = helper.getLevel().registryAccess();
        ItemStack old = new ItemStack(WeaponItems.SWORD);
        old.set(
                WeaponComponent.TYPE,
                WeaponComponent.of(data("iron", "iron", "straight_blade", List.of())));
        Weapons.refresh(old, registries);
        near(helper, 8, damage(old), "Old");
        swap(helper, old, Items.NETHERITE_INGOT, "straight_blade");
        near(helper, 8, damage(old), "Old with netherite");
        helper.assertTrue(Weapons.data(old).base().isEmpty(), "Got a base");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    @SuppressWarnings("removal")
    public void nothingAtTheAnvilRaisesABase(GameTestHelper helper) {
        RegistryAccess registries = helper.getLevel().registryAccess();
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            player.getAbilities().instabuild = false;
            ItemStack vanilla = new ItemStack(Items.IRON_SWORD);
            ItemStack chest = found(GOOD);
            for (ItemStack weapon :
                    List.of(
                            sword(registries, "iron", "iron", GOOD),
                            sword(registries, "iron", "iron", Base.CRAFTED),
                            chest,
                            vanilla)) {
                Optional<Base> before = Weapons.data(weapon).base();
                double damage = damage(weapon);
                for (int i = 0; i < 40; i++) {
                    ItemStack rolled =
                            anvil(player, weapon, new ItemStack(Items.AMETHYST_SHARD, 8));
                    helper.assertTrue(
                            Weapons.data(rolled).rarity().isPresent()
                                    && Weapons.data(rolled).base().equals(before),
                            "Re-roll: " + Weapons.data(rolled));
                }
                // Two of them: the left one's stays, a better one on the right adds nothing.
                ItemStack worn = weapon.copy();
                worn.setDamageValue(100);
                ItemStack better =
                        weapon.is(WeaponItems.SWORD)
                                ? sword(registries, "iron", "iron", new Base(1.5, 1, 1, 1.5, 1.5))
                                : found(new Base(1.5, 1, 1, 1.5, 1.5));
                ItemStack combined = anvil(player, worn, better);
                helper.assertTrue(
                        !combined.isEmpty() && Weapons.data(combined).base().equals(before),
                        "Combined: " + combined);
                near(helper, damage, damage(combined), "Combined");
                ItemStack repaired = anvil(player, worn, new ItemStack(Items.IRON_INGOT, 4));
                helper.assertTrue(
                        !repaired.isEmpty() && Weapons.data(repaired).base().equals(before),
                        "Repaired: " + repaired);
            }
        } finally {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void vanillasWeaponsFollowTheSameRule(GameTestHelper helper) {
        RegistryAccess registries = helper.getLevel().registryAccess();
        Base base = new Base(1.2, 1.05, 1.04, 1.1, 1);
        ItemStack sword = found(base);
        near(helper, 6 * 1.2, damage(sword), "Damage");
        near(helper, 1.6 * 1.05, speed(sword), "Speed");
        near(helper, 3 * 0.04, more(sword, Attributes.ENTITY_INTERACTION_RANGE), "Reach");
        helper.assertTrue(sword.getMaxDamage() == 275, "" + sword.getMaxDamage());
        // Nothing of the item itself is changed, so what it becomes starts from its own numbers.
        helper.assertTrue(
                sword.get(DataComponents.ATTRIBUTE_MODIFIERS)
                                .equals(
                                        new ItemStack(Items.IRON_SWORD)
                                                .get(DataComponents.ATTRIBUTE_MODIFIERS))
                        && sword.get(DataComponents.MAX_DAMAGE) == 250,
                "Written on the item");
        ItemStack upgraded = sword.transmuteCopy(Items.NETHERITE_SWORD);
        near(helper, 8 * 1.2, damage(upgraded), "Netherite");
        // Enchantments aren't rolled, and other hands get nothing.
        double[] off = {0};
        sword.forEachModifier(EquipmentSlot.OFFHAND, (a, m) -> off[0]++);
        near(helper, 0, off[0], "Off hand");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theTooltipHasBareNumbersOnly(GameTestHelper helper) {
        RegistryAccess registries = helper.getLevel().registryAccess();
        for (Base base : List.of(GOOD, new Base(0.95, 0.98, 0.98, 0.95, 0.95), Base.CRAFTED)) {
            for (ItemStack weapon :
                    List.of(
                            sword(registries, "bone", "iron", base),
                            sword(registries, "netherite", "netherite", base),
                            found(base))) {
                List<Component> lines =
                        weapon.getTooltipLines(
                                Item.TooltipContext.of(helper.getLevel()),
                                null,
                                TooltipFlag.NORMAL);
                String text = lines.toString();
                boolean ours = weapon.is(WeaponItems.SWORD);
                if (!ours) {
                    text += OtherTooltip.lines(weapon, registries, Optional.empty());
                }
                helper.assertTrue(
                        text.contains("base.reach") && text.contains("base.durability"), text);
                helper.assertTrue(text.contains("" + weapon.getMaxDamage()), text);
                helper.assertFalse(
                        text.contains("entity_interaction_range")
                                || text.contains("slop_weapons.trade")
                                || text.contains("115")
                                || text.contains("0.95"),
                        "More than numbers: " + text);
            }
        }
        // Without a combat engine there is nothing to block with.
        helper.assertFalse(
                sword(registries, "iron", "iron", GOOD)
                        .getTooltipLines(
                                Item.TooltipContext.of(helper.getLevel()), null, TooltipFlag.NORMAL)
                        .toString()
                        .contains("base.block"),
                "Blocks");
        helper.succeed();
    }

    /** Whatever is done to both, the crafted one stays behind a find that is above its material. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aCraftedOneStaysBelowAGoodFindModifiedTheSameWay(GameTestHelper helper) {
        RegistryAccess registries = helper.getLevel().registryAccess();
        var sharpness =
                registries
                        .registryOrThrow(Registries.ENCHANTMENT)
                        .getHolderOrThrow(Enchantments.SHARPNESS);
        List<RolledEffect> three =
                List.of(
                        new RolledEffect(id("bleeding"), 0.14),
                        new RolledEffect(id("vitality"), 0.1),
                        new RolledEffect(id("opportunist"), 0.1));
        for (String material :
                List.of("copper", "iron", "diamond", "netherite", "bone", "boss_bone")) {
            for (String handle : List.of(material, "iron")) {
                ItemStack crafted = new ItemStack(WeaponItems.SWORD);
                WeaponData data = data(material, handle, "straight_blade", three);
                crafted.set(WeaponComponent.TYPE, WeaponComponent.of(data.withBase(Base.CRAFTED)));
                ItemStack find = new ItemStack(WeaponItems.SWORD);
                find.set(
                        WeaponComponent.TYPE,
                        WeaponComponent.of(data.withBase(new Base(1.1, 1, 1, 1.1, 1.1))));
                for (ItemStack weapon : List.of(crafted, find)) {
                    weapon.enchant(sharpness, 5);
                    Weapons.refresh(weapon, registries);
                }
                near(helper, damage(crafted) * 1.1, damage(find), material + " on " + handle);
                helper.assertTrue(
                        sharp(registries, crafted) > damage(crafted) + 1
                                && sharp(registries, crafted) < sharp(registries, find),
                        "With Sharpness: " + material);
                var weak = Weapons.effects(crafted, registries);
                var strong = Weapons.effects(find, registries);
                for (int i = 0; i < three.size(); i++) {
                    helper.assertTrue(
                            strong.get(i).strength() > weak.get(i).strength(),
                            "Effect " + strong.get(i));
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void mobsAreWhatTheyAre(GameTestHelper helper) {
        Map<EntityType<? extends LivingEntity>, GearSource> wanted =
                Map.of(
                        EntityType.ZOMBIE, GearSource.MOB,
                        EntityType.WITHER_SKELETON, GearSource.STRONG_MOB,
                        EntityType.PIGLIN_BRUTE, GearSource.STRONG_MOB,
                        EntityType.WITHER, GearSource.BOSS);
        wanted.forEach((type, source) -> {
            LivingEntity mob = type.create(helper.getLevel());
            helper.assertTrue(GearSource.of(mob) == source, type + ": " + GearSource.of(mob));
        });
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void onlyBossesLeaveTheirBones(GameTestHelper helper) {
        for (GearSource source : List.of(GearSource.BOSS, GearSource.STRONG_MOB)) {
            List<ItemStack> loot =
                    LootRequests.create(
                            request(145, 210, source),
                            helper.getLevel(),
                            null,
                            RandomSource.create(3));
            boolean bones =
                    loot.stream()
                            .anyMatch(stack ->
                                    BuiltInRegistries.ITEM
                                            .getKey(stack.getItem())
                                            .equals(id("boss_bone")));
            helper.assertTrue(bones == (source == GearSource.BOSS), source + ": " + loot);
        }
        helper.succeed();
    }

    private static void within(
            GameTestHelper helper, FoundBase found, Base base, GearSource source) {
        NUMBERS.forEach((name, number) -> {
            Range range = range(found, name);
            double value = number.applyAsDouble(base);
            helper.assertTrue(
                    value >= range.min() - 1e-9 && value <= range.max() + 1e-9,
                    source + " rolled " + name + " " + value + ", not " + range);
        });
    }

    private static Range range(FoundBase found, String name) {
        return switch (name) {
            case "damage" -> found.damage();
            case "speed" -> found.speed();
            case "reach" -> found.reach();
            case "durability" -> found.durability();
            default -> found.block();
        };
    }

    private static Base each(Base a, Base b, boolean least) {
        return least
                ? new Base(
                        Math.min(a.damage(), b.damage()),
                        Math.min(a.speed(), b.speed()),
                        Math.min(a.reach(), b.reach()),
                        Math.min(a.durability(), b.durability()),
                        Math.min(a.block(), b.block()))
                : new Base(
                        Math.max(a.damage(), b.damage()),
                        Math.max(a.speed(), b.speed()),
                        Math.max(a.reach(), b.reach()),
                        Math.max(a.durability(), b.durability()),
                        Math.max(a.block(), b.block()));
    }

    private static ItemStack anvil(ServerPlayer player, ItemStack left, ItemStack right) {
        player.experienceLevel = 100;
        AnvilMenu menu =
                new AnvilMenu(
                        1,
                        player.getInventory(),
                        ContainerLevelAccess.create(player.level(), player.blockPosition()));
        menu.getSlot(0).set(left.copy());
        menu.getSlot(1).set(right.copy());
        menu.createResult();
        menu.clicked(2, 0, net.minecraft.world.inventory.ClickType.PICKUP, player);
        ItemStack taken = menu.getCarried();
        menu.setCarried(ItemStack.EMPTY);
        return taken;
    }

    private static void swap(GameTestHelper helper, ItemStack weapon, Item item, String part) {
        Optional<Component> refusal =
                BenchPresses.swap(
                        helper.getLevel().registryAccess(),
                        weapon,
                        new ItemStack(item, 8),
                        id(part));
        helper.assertTrue(refusal.isEmpty(), "Refused: " + refusal);
    }

    private static ItemStack roll(
            RegistryAccess registries,
            double min,
            double max,
            GearSource source,
            RandomSource random) {
        return WeaponRoller.roll(request(min, max, source), registries, random).orElseThrow();
    }

    private static LootRequest request(double min, double max, GearSource source) {
        return new LootRequest(
                Optional.of(new ScoreRange(min, max)),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.of(source));
    }

    private static ItemStack sword(
            RegistryAccess registries, String blade, String handle, Base base) {
        ItemStack stack = new ItemStack(WeaponItems.SWORD);
        stack.set(
                WeaponComponent.TYPE,
                WeaponComponent.of(
                        data(blade, handle, "straight_blade", List.of()).withBase(base)));
        Weapons.refresh(stack, registries);
        return stack;
    }

    /** Vanilla's iron sword as it is found. */
    private static ItemStack found(Base base) {
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        CompoundTag roll = new CompoundTag();
        roll.putString("rarity", "slop_weapons:common");
        roll.put("base", Base.CODEC.encodeStart(NbtOps.INSTANCE, base).getOrThrow());
        CustomData.update(
                DataComponents.CUSTOM_DATA, sword, data -> data.put("slop_weapons:roll", roll));
        return sword;
    }

    private static WeaponData data(
            String blade, String handle, String head, List<RolledEffect> effects) {
        return new WeaponData(
                0.5,
                Optional.of(id("common")),
                Optional.of(id(blade)),
                Optional.of(id(handle)),
                Optional.of(id(head)),
                Optional.of(id("short_grip")),
                effects,
                List.of(),
                Optional.empty(),
                1);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_weapons", path);
    }

    private static double damage(ItemStack stack) {
        return 1 + more(stack, Attributes.ATTACK_DAMAGE);
    }

    /** A hit with Sharpness V, which adds 3 on a sword. */
    private static double sharp(RegistryAccess registries, ItemStack stack) {
        return Enchanting.damage(registries, stack, (float) damage(stack), hit -> hit + 3);
    }

    private static double speed(ItemStack stack) {
        return 4 + more(stack, Attributes.ATTACK_SPEED);
    }

    /** As vanilla hears of it, whatever is written on the item. */
    private static double more(ItemStack stack, Holder<Attribute> attribute) {
        double[] sum = {0};
        stack.forEachModifier(
                EquipmentSlot.MAINHAND,
                (found, modifier) -> {
                    if (found.equals(attribute)
                            && modifier.operation() == AttributeModifier.Operation.ADD_VALUE) {
                        sum[0] += modifier.amount();
                    }
                });
        return sum[0];
    }

    private static void near(GameTestHelper helper, double want, double got, String what) {
        helper.assertTrue(
                Math.abs(want - got) < 1e-6, what + ": expected " + want + ", got " + got);
    }
}
