package io.github.virtuouz.slop.armor.impl.trim;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.api.trim.TrimRule;
import io.github.virtuouz.slop.armor.api.trim.Trims;
import io.github.virtuouz.slop.core.api.effect.Effects;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stat;
import net.minecraft.stats.Stats;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * When the last of a stack is used up in a hand, the next one of its kind comes from the inventory.
 * Each number is the step from which the hand does more; one above the last means never.
 *
 * @param offHand it also looks after the other hand
 * @param tools it also replaces what broke
 * @param boxes it also reaches into boxes that are carried, such as shulker boxes
 * @param bundles and into bundles
 */
public record ThirdHand(int offHand, int tools, int boxes, int bundles) implements TrimRule {
    static final ResourceLocation ID = SlopArmor.id("refill_hand");
    static final MapCodec<ThirdHand> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    from("off_hand").forGetter(ThirdHand::offHand),
                                    from("tools").forGetter(ThirdHand::tools),
                                    from("boxes").forGetter(ThirdHand::boxes),
                                    from("bundles").forGetter(ThirdHand::bundles))
                            .apply(i, ThirdHand::new));

    /** Never refilled: a second totem would save a life. */
    private static final TagKey<Item> NEVER =
            TagKey.create(Registries.ITEM, SlopArmor.id("never_refilled"));

    private static final DustParticleOptions SHADOW =
            new DustParticleOptions(new Vector3f(0.16F, 0.15F, 0.19F), 0.9F);

    private static final class State {
        // The hands at the end of the last tick. By then what was in them is gone.
        private ItemStack main = ItemStack.EMPTY;
        private ItemStack off = ItemStack.EMPTY;
        private int slot;
        private final List<Item> used = new ArrayList<>();
        private final List<Item> broken = new ArrayList<>();
    }

    private static final Map<ServerPlayer, State> STATES = new WeakHashMap<>();

    private static MapCodec<Integer> from(String name) {
        return Codec.intRange(1, STEPS + 1).optionalFieldOf(name, STEPS + 1);
    }

    @Override
    public ResourceLocation type() {
        return ID;
    }

    @Override
    public Component describe(int step) {
        var line = RuleText.line(ID).copy();
        if (step >= offHand) {
            line.append(RuleText.line(ID.withSuffix(".off_hand")));
        }
        if (step >= tools) {
            line.append(RuleText.line(ID.withSuffix(".tools")));
        }
        if (step >= bundles) {
            line.append(RuleText.line(ID.withSuffix(".bundles")));
        } else if (step >= boxes) {
            line.append(RuleText.line(ID.withSuffix(".boxes")));
        }
        return line;
    }

    /** What this step adds. */
    @Override
    public Component value(int step) {
        String what =
                step == bundles
                        ? "bundles"
                        : step == boxes
                                ? "boxes"
                                : step == tools ? "tools" : step == offHand ? "off_hand" : "stacks";
        return RuleText.line(ID.withSuffix(".value." + what));
    }

    /** The game counts what a player uses up and breaks, whatever it is, and tells it here. */
    public static void counted(ServerPlayer player, Stat<?> stat) {
        if (STATES.isEmpty()
                || !(stat.getValue() instanceof Item item)
                || stat.getType() != Stats.ITEM_USED && stat.getType() != Stats.ITEM_BROKEN) {
            return;
        }
        State state = STATES.get(player);
        if (state != null) {
            (stat.getType() == Stats.ITEM_USED ? state.used : state.broken).add(item);
        }
    }

    static void tick(ServerPlayer player) {
        var active = Trims.rule(player, ThirdHand.class);
        if (active.isEmpty() || !player.isAlive()) {
            STATES.remove(player);
            return;
        }
        State state = STATES.computeIfAbsent(player, key -> new State());
        ThirdHand rule = active.get().rule();
        int step = active.get().step();
        if (!state.used.isEmpty() || !state.broken.isEmpty()) {
            if (state.slot == player.getInventory().selected) {
                rule.look(player, state, step, InteractionHand.MAIN_HAND, state.main);
            }
            if (step >= rule.offHand) {
                rule.look(player, state, step, InteractionHand.OFF_HAND, state.off);
            }
            state.used.clear();
            state.broken.clear();
        }
        state.slot = player.getInventory().selected;
        state.main = remember(state.main, player.getMainHandItem());
        state.off = remember(state.off, player.getOffhandItem());
    }

    /** A copy only when it is something else, as this runs each tick. */
    private static ItemStack remember(ItemStack before, ItemStack now) {
        return ItemStack.matches(before, now) ? before : now.copy();
    }

    private void look(
            ServerPlayer player, State state, int step, InteractionHand hand, ItemStack before) {
        if (before.isEmpty() || !player.getItemInHand(hand).isEmpty() || before.is(NEVER)) {
            return;
        }
        boolean broke = state.broken.contains(before.getItem());
        if (broke
                ? step < tools
                // Armor that was put on isn't used up.
                : !state.used.contains(before.getItem()) || Equipable.get(before) != null) {
            return;
        }
        // Tools differ in wear and enchantments, so any of the kind will do.
        ItemStack next =
                take(
                        player,
                        step,
                        broke
                                ? stack -> stack.is(before.getItem())
                                : stack -> ItemStack.isSameItemSameComponents(stack, before));
        if (next.isEmpty()) {
            return;
        }
        player.setItemInHand(hand, next);
        show(player, hand);
    }

    private ItemStack take(ServerPlayer player, int step, Predicate<ItemStack> fits) {
        Inventory inventory = player.getInventory();
        // The bag before the hotbar, where things lie for a reason.
        for (int i = 0; i < inventory.items.size(); i++) {
            int slot = (i + Inventory.getSelectionSize()) % inventory.items.size();
            if (slot != inventory.selected && fits.test(inventory.items.get(slot))) {
                return inventory.removeItemNoUpdate(slot);
            }
        }
        for (ItemStack holder : inventory.items) {
            ItemStack found = ItemStack.EMPTY;
            if (step >= boxes) {
                found = fromBox(holder, fits);
            }
            if (found.isEmpty() && step >= bundles) {
                found = fromBundle(holder, fits);
            }
            if (!found.isEmpty()) {
                return found;
            }
        }
        return ItemStack.EMPTY;
    }

    private static ItemStack fromBox(ItemStack box, Predicate<ItemStack> fits) {
        ItemContainerContents contents = box.get(DataComponents.CONTAINER);
        // Boxes don't stack once something is in them. If a mod's do, taking would multiply it.
        if (contents == null || box.getCount() != 1) {
            return ItemStack.EMPTY;
        }
        // With the gaps, so that everything else stays in its place.
        List<ItemStack> items = new ArrayList<>(contents.stream().toList());
        for (int i = 0; i < items.size(); i++) {
            if (!items.get(i).isEmpty() && fits.test(items.get(i))) {
                ItemStack found = items.set(i, ItemStack.EMPTY);
                box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(items));
                return found;
            }
        }
        return ItemStack.EMPTY;
    }

    private static ItemStack fromBundle(ItemStack bundle, Predicate<ItemStack> fits) {
        BundleContents contents = bundle.get(DataComponents.BUNDLE_CONTENTS);
        if (contents == null || bundle.getCount() != 1) {
            return ItemStack.EMPTY;
        }
        List<ItemStack> items = new ArrayList<>();
        ItemStack found = ItemStack.EMPTY;
        for (ItemStack item : contents.itemsCopy()) {
            if (found.isEmpty() && fits.test(item)) {
                found = item;
            } else {
                items.add(item);
            }
        }
        if (!found.isEmpty()) {
            bundle.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(items));
        }
        return found;
    }

    /** A shadow reaches past the shoulder. */
    private static void show(ServerPlayer player, InteractionHand hand) {
        double side = hand == InteractionHand.MAIN_HAND ? 1 : -1;
        Vec3 look = Vec3.directionFromRotation(0, player.yBodyRot);
        Vec3 right = new Vec3(-look.z, 0, look.x).scale(side);
        Vec3 shoulder = player.position().add(0, 1.45, 0).add(look.scale(-0.35));
        Vec3 to = player.position().add(0, 0.95, 0).add(right.scale(0.4)).add(look.scale(0.55));
        Effects.line(player.serverLevel(), SHADOW, shoulder, to, 0.12);
        player.level()
                .playSound(
                        null,
                        player.blockPosition(),
                        SoundEvents.BUNDLE_REMOVE_ONE,
                        SoundSource.PLAYERS,
                        0.7F,
                        0.7F);
    }
}
