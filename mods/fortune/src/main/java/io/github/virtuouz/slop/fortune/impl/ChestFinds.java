package io.github.virtuouz.slop.fortune.impl;

import io.github.virtuouz.slop.core.api.fortune.Fortune;
import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.gear.GearSource;
import io.github.virtuouz.slop.core.api.gear.score.GearScore;
import io.github.virtuouz.slop.core.api.gear.score.ScoreRange;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The finds of one chest: each is worth something around the score of those who are there. It may
 * come in another material for that, and gets a roll if no material is as good.
 *
 * @param score around which the finds are, the room included
 */
record ChestFinds(double score, FortuneFiles.Loaded files, HolderLookup.Provider registries)
        implements Fortune.Finds {
    /** What an item may have and still become one of another material. */
    private static final Set<DataComponentType<?>> USUAL =
            Set.of(
                    DataComponents.ENCHANTMENTS,
                    DataComponents.DAMAGE,
                    DataComponents.TRIM,
                    DataComponents.DYED_COLOR,
                    DataComponents.REPAIR_COST);

    /** Within this, two pieces are about as good. */
    private static final double CLOSE = 10;

    private static final double WRONG_SIDE = 1000;

    /** How many rolls the closest one is taken from, if it has to be better than its material. */
    private static final int ROLLS = 12;

    /** Half of what a gear mod may choose from, so that more than one of its materials can fit. */
    private static final double ROOM = 2;

    @Override
    public ItemStack find(ItemStack stack, RandomSource random) {
        if (Worth.of(stack, registries).isEmpty()) {
            // No weapon or armor, but perhaps gear of a kind we don't know.
            Gear.draw(stack, GearSource.CHEST, registries, random);
            return stack;
        }
        double wanted = score + files.finds().draw(random);
        ItemStack plain = material(stack, wanted);
        ItemStack drawn = plain.copy();
        Gear.draw(drawn, GearSource.CHEST, registries, random);
        // Otherwise rolled finds stay as rare as they are without us.
        if (!Gear.isRolled(drawn) && wanted <= top(plain)) {
            return drawn;
        }
        double most = GearScore.usual(GearSource.CHEST).max();
        ItemStack best = bare(drawn) <= most ? drawn : plain;
        for (int i = 0; i < ROLLS && off(best, wanted) > CLOSE; i++) {
            ItemStack rolled = plain.copy();
            Gear.roll(rolled, GearSource.CHEST, registries, random);
            if (!Gear.isRolled(rolled)) {
                break; // Nobody rolls this item.
            }
            if (off(rolled, wanted) < off(best, wanted) && bare(rolled) <= most) {
                best = rolled;
            }
        }
        return best;
    }

    /** What the item is worth in its best material. */
    private double top(ItemStack stack) {
        List<Item> ladder = files.ladders().getOrDefault(stack.getItem(), List.of());
        double top = Worth.of(stack, registries).orElse(0);
        for (Item item : ladder) {
            top = Math.max(top, Worth.of(inMaterial(stack, item), registries).orElse(0));
        }
        return top;
    }

    /** The enchantments' part of it isn't what the limit of chests is about. */
    private double bare(ItemStack stack) {
        return Worth.bare(stack, registries).orElse(0);
    }

    /**
     * How far it is from what was drawn. Whether it is worse, better or about as good as the score
     * comes first: materials lie so far apart that the nearest is often on the wrong side.
     */
    private double off(ItemStack stack, double wanted) {
        double worth = Worth.of(stack, registries).orElse(0);
        return Math.abs(worth - wanted) + (side(worth) == side(wanted) ? 0 : WRONG_SIDE);
    }

    private int side(double worth) {
        return worth < score - CLOSE ? -1 : worth > score + CLOSE ? 1 : 0;
    }

    /** The same item in the material that comes closest, with its enchantments and wear. */
    private ItemStack material(ItemStack stack, double wanted) {
        List<Item> ladder = files.ladders().get(stack.getItem());
        // What a pack or mod gave a name or numbers of its own is meant to be that very item.
        if (ladder == null
                || !stack.getComponentsPatch().entrySet().stream()
                        .allMatch(entry -> USUAL.contains(entry.getKey()))) {
            return stack;
        }
        ItemStack best = stack;
        double off = off(stack, wanted);
        for (Item item : ladder) {
            ItemStack other = item == stack.getItem() ? stack : inMaterial(stack, item);
            double othersOff = off(other, wanted);
            if (othersOff < off) {
                best = other;
                off = othersOff;
            }
        }
        return best;
    }

    private static ItemStack inMaterial(ItemStack stack, Item item) {
        ItemStack other = stack.transmuteCopy(item, 1);
        if (stack.isDamaged() && other.isDamageableItem()) {
            double worn = (double) stack.getDamageValue() / stack.getMaxDamage();
            other.setDamageValue((int) (worn * other.getMaxDamage()));
        }
        if (!other.is(ItemTags.DYEABLE)) {
            other.remove(DataComponents.DYED_COLOR);
        }
        return other;
    }

    @Override
    public OptionalDouble around() {
        return OptionalDouble.of(score);
    }

    @Override
    public ScoreRange score(Optional<ScoreRange> asked, RandomSource random) {
        double least = asked.map(ScoreRange::min).orElse(0.0);
        double most =
                asked.map(ScoreRange::max).orElseGet(() -> GearScore.usual(GearSource.CHEST).max());
        double wanted = Math.clamp(score + files.finds().draw(random), least, most);
        return new ScoreRange(Math.max(least, wanted - ROOM), Math.min(most, wanted + ROOM));
    }
}
