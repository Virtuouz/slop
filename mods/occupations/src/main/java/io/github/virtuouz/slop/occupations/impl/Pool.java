package io.github.virtuouz.slop.occupations.impl;

import io.github.virtuouz.slop.core.api.fortune.Fortune;
import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.gear.GearSource;
import io.github.virtuouz.slop.core.api.gear.bench.Benches;
import io.github.virtuouz.slop.core.api.gear.score.GearScore;
import io.github.virtuouz.slop.core.api.gear.score.GearWorth;
import io.github.virtuouz.slop.core.api.gear.score.ScoreRange;
import io.github.virtuouz.slop.core.api.loot.LootRequest;
import io.github.virtuouz.slop.core.api.loot.LootRequests;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.Util;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.armortrim.ArmorTrim;
import net.minecraft.world.phys.Vec3;

/**
 * What one mob draws its gear from: every item of a kind, as good as the finds of the players
 * around it, or by the fixed odds of the settings. What is special is never in it.
 */
final class Pool {
    /** Within this, two pieces are about as good. */
    private static final double CLOSE = 10;

    private static final double WRONG_SIDE = 1000;

    /** Half of what a gear mod may choose from, so that more than one of its materials can fit. */
    private static final double ROOM = 2;

    /** How many rolls the closest one is taken from, if it has to be better than its material. */
    private static final int ROLLS = 12;

    private final ServerLevel level;
    private final HolderLookup.Provider registries;
    private final GearRules rules;
    private final Optional<Fortune.Finds> finds;

    Pool(ServerLevel level, Vec3 pos, GearRules rules) {
        this(level, rules, Fortune.finds(new Fortune.Site(level, pos, null, null)));
    }

    Pool(ServerLevel level, GearRules rules, Optional<Fortune.Finds> finds) {
        this.level = level;
        this.registries = level.registryAccess();
        this.rules = rules;
        this.finds = finds;
    }

    /** One piece of the kind, with its roll, or nothing if there is none. */
    ItemStack draw(TagKey<Item> kind, RandomSource random) {
        return draw(kind, wanted(random), random);
    }

    /** Only the winning draw gets these chances, however many candidates the pool tried. */
    ItemStack adorn(ItemStack stack, RandomSource random) {
        if (!(stack.getItem() instanceof ArmorItem) || Gear.isSpecial(stack)) {
            return stack;
        }
        double around =
                finds.map(Fortune.Finds::around)
                        .orElse(OptionalDouble.empty())
                        .orElse(GearScore.IRON);
        double scale = Math.min(around, rules.ceiling()) / GearScore.IRON;
        if (!stack.has(DataComponents.TRIM)
                && random.nextDouble() * 100 < rules.trimPercent() * scale) {
            var patterns =
                    registries
                            .lookupOrThrow(Registries.TRIM_PATTERN)
                            .listElements()
                            .filter(pattern ->
                                    !pattern.is(Gear.SPECIAL_TRIMS)
                                            && !pattern.value().templateItem().is(Gear.SPECIAL))
                            .toList();
            var materials =
                    registries
                            .lookupOrThrow(Registries.TRIM_MATERIAL)
                            .listElements()
                            .filter(material -> !material.value().ingredient().is(Gear.SPECIAL))
                            .toList();
            if (!patterns.isEmpty() && !materials.isEmpty()) {
                stack.set(
                        DataComponents.TRIM,
                        new ArmorTrim(
                                Util.getRandom(materials, random),
                                Util.getRandom(patterns, random)));
            }
        }
        return Benches.fillGems(
                stack, registries, random, rules.gemPercent() * scale / 100, rules.ceiling());
    }

    private double wanted(RandomSource random) {
        double wanted;
        if (finds.isPresent()) {
            ScoreRange range = finds.get().score(Optional.empty(), random);
            wanted = (range.min() + range.max()) / 2;
        } else {
            wanted = rules.usual(random);
        }
        return Math.min(wanted, rules.ceiling());
    }

    private ItemStack draw(TagKey<Item> kind, double wanted, RandomSource random) {
        List<ItemStack> plain = new ArrayList<>();
        List<ItemStack> pieces = new ArrayList<>();
        for (Holder<Item> item : BuiltInRegistries.ITEM.getTagOrEmpty(kind)) {
            ItemStack stack = new ItemStack(item);
            if (!Gear.isSpecial(stack)) {
                Optional<ItemStack> made = made(stack, wanted, random);
                made.ifPresentOrElse(pieces::add, () -> plain.add(stack));
            }
        }
        if (!plain.isEmpty()) {
            double top = plain.stream().mapToDouble(this::worth).max().orElseThrow();
            pieces.add(rolled(nearest(plain, wanted, random), wanted, top, random));
        }
        return pieces.isEmpty() ? ItemStack.EMPTY : nearest(pieces, wanted, random);
    }

    /** Gear that a mod makes to order, as it has no numbers of its own. */
    private Optional<ItemStack> made(ItemStack stack, double wanted, RandomSource random) {
        LootRequest request =
                new LootRequest(
                        Optional.of(
                                new ScoreRange(
                                        Math.max(0, wanted - ROOM),
                                        Math.min(rules.ceiling(), wanted + ROOM))),
                        Optional.of(BuiltInRegistries.ITEM.getKey(stack.getItem())),
                        Optional.empty(),
                        Optional.empty(),
                        Optional.of(GearSource.MOB));
        return LootRequests.create(request, level, null, random).stream()
                .filter(made -> made.is(stack.getItem()) && !Gear.isSpecial(made))
                .findFirst();
    }

    /** One of those that are about as close as the closest. */
    private ItemStack nearest(List<ItemStack> stacks, double wanted, RandomSource random) {
        double least = stacks.stream().mapToDouble(s -> off(s, wanted)).min().orElseThrow();
        return Util.getRandom(
                stacks.stream().filter(s -> off(s, wanted) <= Math.max(least, CLOSE)).toList(),
                random);
    }

    /** The piece as it is found, or rolled until it is close if no material is as good. */
    private ItemStack rolled(ItemStack plain, double wanted, double top, RandomSource random) {
        ItemStack drawn = plain.copy();
        Gear.draw(drawn, GearSource.MOB, registries, random);
        boolean fits = worth(drawn) <= Math.max(rules.ceiling(), worth(plain));
        if (!Gear.isRolled(drawn) && wanted <= top) {
            return drawn;
        }
        ItemStack best = fits ? drawn : plain;
        for (int i = 0; i < ROLLS && off(best, wanted) > CLOSE; i++) {
            ItemStack next = plain.copy();
            Gear.roll(next, GearSource.MOB, registries, random);
            if (!Gear.isRolled(next)) {
                break; // Nobody rolls this item.
            }
            if (off(next, wanted) < off(best, wanted) && worth(next) <= rules.ceiling()) {
                best = next;
            }
        }
        return best;
    }

    /**
     * How far it is from what was drawn. Whether it is worse, better or about as good as the
     * players' own counts first, as materials lie so far apart that the nearest is often on the
     * wrong side.
     */
    private double off(ItemStack stack, double wanted) {
        double worth = worth(stack);
        OptionalDouble around = finds.map(Fortune.Finds::around).orElse(OptionalDouble.empty());
        boolean wrong =
                around.isPresent()
                        && side(worth, around.getAsDouble()) != side(wanted, around.getAsDouble());
        return Math.abs(worth - wanted) + (wrong ? WRONG_SIDE : 0);
    }

    private static int side(double worth, double around) {
        return worth < around - CLOSE ? -1 : worth > around + CLOSE ? 1 : 0;
    }

    double worth(ItemStack stack) {
        double worth = GearWorth.of(stack, registries).orElse(GearScore.IRON);
        // An axe is slower in a player's hand, and so worth less. A mob strikes as fast with
        // everything, and an iron axe is its iron weapon.
        return stack.getItem() instanceof AxeItem
                ? worth
                        * GearScore.IRON
                        / GearWorth.of(new ItemStack(Items.IRON_AXE), registries)
                                .orElse(GearScore.IRON)
                : worth;
    }
}
