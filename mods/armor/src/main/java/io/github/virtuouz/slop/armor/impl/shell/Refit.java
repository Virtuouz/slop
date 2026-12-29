package io.github.virtuouz.slop.armor.impl.shell;

import io.github.virtuouz.slop.core.api.gear.bench.BenchOffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * Changing the lining or the shell of a piece: what would come of it, what it costs, or why it
 * can't be done. The shell of a named set stays for good. Nothing here changes a stack or depends
 * on chance, so a preview is the result.
 *
 * <p>A material can set a new level. The base percentage, rarity, effects, gems, trim,
 * enchantments, name and wear stay.
 */
public final class Refit {
    private Refit() {}

    /** What a change comes to. */
    public sealed interface Result {
        /** The same for a bench. */
        default BenchOffer offer() {
            return switch (this) {
                case Refused refused -> new BenchOffer.Refused(refused.why());
                case Change change ->
                        new BenchOffer.Change(
                                change.item(),
                                change.cost(),
                                0,
                                change.breaks(),
                                change.says(),
                                Optional.empty());
            };
        }
    }

    /**
     * @param item a changed copy
     * @param cost how many items of the payment it takes
     * @param breaks the lining or cut that is lost, if there was one
     * @param says what will happen
     */
    public record Change(
            ItemStack item, int cost, Optional<ResourceLocation> breaks, Component says)
            implements Result {}

    public record Refused(Component why) implements Result {}

    /** All linings there are, in the same order for the server and the player. */
    public static List<ResourceLocation> linings(HolderLookup.Provider registries) {
        return Shells.ids(registries, Shells.LININGS);
    }

    /** Whether this is a piece whose lining can be changed. */
    public static boolean isFor(ItemStack stack) {
        return stack.getItem() instanceof ShellArmor;
    }

    /** Whether some lining is made of this. */
    public static boolean isMaterial(HolderLookup.Provider registries, ItemStack stack) {
        return linings(registries).stream()
                .flatMap(id -> Shells.lining(registries, id).stream())
                .anyMatch(lining -> lining.material().test(stack));
    }

    /** Why this lining can't go into this piece, whatever is paid. */
    public static Optional<Component> refusal(
            HolderLookup.Provider registries, ItemStack armor, ResourceLocation id) {
        if (!isFor(armor)) {
            return Optional.of(text("not_ours"));
        }
        if (Shells.lining(registries, id).isEmpty()) {
            return Optional.of(text("lining.unknown"));
        }
        if (ShellArmor.fit(armor).lining().equals(Optional.of(id))) {
            return Optional.of(text("lining.same", lining(id)));
        }
        return Optional.empty();
    }

    /** Sews a lining into the piece, made of what is paid. The old one is lost. */
    public static Result lining(
            HolderLookup.Provider registries,
            ItemStack armor,
            ItemStack payment,
            ResourceLocation id) {
        Optional<Component> refusal = refusal(registries, armor, id);
        if (refusal.isPresent()) {
            return new Refused(refusal.get());
        }
        Lining next = Shells.lining(registries, id).orElseThrow();
        Component wanted = material(next);
        if (!payment.isEmpty() && !next.material().test(payment)) {
            return refuse("lining.wrong_material", payment.getHoverName(), wanted);
        }
        if (payment.getCount() < next.cost()) {
            return refuse("lining.needs", next.cost(), wanted);
        }
        Optional<ResourceLocation> old = ShellArmor.fit(armor).lining();
        ItemStack result = one(armor);
        result.set(Fit.TYPE, ShellArmor.fit(armor).withLining(Optional.of(id)));
        Component says =
                old.map(was ->
                                text(
                                        "lining.says.replace",
                                        lining(id),
                                        next.cost(),
                                        wanted,
                                        lining(was)))
                        .orElseGet(() -> text("lining.says", lining(id), next.cost(), wanted));
        return new Change(result, next.cost(), old, says);
    }

    public static List<ResourceLocation> cuts(HolderLookup.Provider registries) {
        return Shells.ids(registries, Shells.CUTS);
    }

    /**
     * The material that this item is, or empty if it is none.
     *
     * @param first goes before others that the item could be as well
     */
    static Optional<ResourceLocation> materialOf(
            HolderLookup.Provider registries, ItemStack stack, Optional<ResourceLocation> first) {
        if (stack.isEmpty()) {
            return Optional.empty();
        }
        return Stream.concat(first.stream(), Shells.ids(registries, Shells.MATERIALS).stream())
                .filter(id ->
                        Shells.material(registries, id)
                                .filter(material -> material.repair().test(stack))
                                .isPresent())
                .findFirst();
    }

    /** What the piece would be made of. Without payment, of what it is made of now. */
    private static Optional<ResourceLocation> next(
            HolderLookup.Provider registries, Fit.Parts now, ItemStack payment) {
        return payment.isEmpty()
                ? Optional.of(now.material())
                : materialOf(registries, payment, Optional.of(now.material()));
    }

    /** Why this piece can't get this cut, however much is paid. */
    static Optional<Component> shellRefusal(
            HolderLookup.Provider registries,
            ItemStack armor,
            ItemStack payment,
            ResourceLocation id) {
        if (!isFor(armor)) {
            return Optional.of(text("not_ours"));
        }
        Optional<Fit.Parts> now = ShellArmor.fit(armor).parts();
        if (now.isEmpty()) {
            return Optional.of(text("shell.fixed"));
        }
        if (Shells.cut(registries, id).isEmpty()) {
            return Optional.of(text("cut.unknown"));
        }
        Optional<ResourceLocation> material = next(registries, now.get(), payment);
        if (material.isPresent() && now.get().equals(new Fit.Parts(id, material.get()))) {
            return Optional.of(text("shell.same", material(material.get()), cut(id)));
        }
        if (material.isPresent()
                && !material.get().equals(now.get().material())
                && Shells.material(registries, material.get())
                        .filter(ShellMaterial::onlyUpgraded)
                        .isPresent()) {
            return Optional.of(text("shell.only_upgraded", material(material.get())));
        }
        return Optional.empty();
    }

    /** Makes a new shell of what is paid. The old one is lost. */
    public static Result shell(
            HolderLookup.Provider registries,
            ItemStack armor,
            ItemStack payment,
            ResourceLocation id) {
        Optional<Component> refusal = shellRefusal(registries, armor, payment, id);
        if (refusal.isPresent()) {
            return new Refused(refusal.get());
        }
        Fit.Parts now = ShellArmor.fit(armor).parts().orElseThrow();
        Optional<ResourceLocation> found =
                next(registries, now, payment)
                        .filter(material -> Shells.material(registries, material).isPresent());
        if (found.isEmpty()) {
            return payment.isEmpty()
                    ? refuse("material.unknown")
                    : refuse("shell.wrong_material", payment.getHoverName());
        }
        ShellMaterial material = Shells.material(registries, found.get()).orElseThrow();
        int cost = Shells.cut(registries, id).orElseThrow().cost();
        Component wanted = first(material.repair());
        if (payment.getCount() < cost) {
            return refuse("shell.needs", cost, wanted);
        }
        ItemStack result = one(armor);
        result.set(Fit.TYPE, ShellArmor.fit(armor).withParts(new Fit.Parts(id, found.get())));
        Shells.refit(registries, armor, result);
        // Wear is kept, and a new shell never breaks the piece.
        if (result.getMaxDamage() < armor.getMaxDamage()
                && result.getDamageValue() >= result.getMaxDamage()) {
            return refuse("shell.too_worn");
        }
        Component says =
                text(
                        "shell.says",
                        material(found.get()),
                        cut(id),
                        cost,
                        payment.getHoverName(),
                        material(now.material()),
                        cut(now.cut()));
        return new Change(result, cost, Optional.of(now.cut()), says);
    }

    /** What a cut weighs, and what its material does. */
    static Component aboutCut(
            HolderLookup.Provider registries,
            ItemStack armor,
            ItemStack payment,
            ResourceLocation id,
            boolean engine) {
        List<Component> lines = new ArrayList<>();
        Shells.cut(registries, id)
                .ifPresent(cut ->
                        lines.add(
                                Component.translatable(
                                        "tooltip.slop_armor.weight", cut.weight().title())));
        ShellArmor.fit(armor)
                .parts()
                .flatMap(now -> next(registries, now, payment))
                .flatMap(material -> Shells.material(registries, material))
                .ifPresent(material ->
                        lines.addAll(TradeText.all(material.trade(ArmorSpells.exist()), engine)));
        MutableComponent about = Component.empty();
        for (int i = 0; i < lines.size(); i++) {
            about.append(i == 0 ? "" : "\n").append(lines.get(i));
        }
        return about;
    }

    private static ItemStack one(ItemStack armor) {
        return armor.copyWithCount(1);
    }

    private static Component material(Lining lining) {
        return first(lining.material());
    }

    private static Component first(Ingredient ingredient) {
        ItemStack[] items = ingredient.getItems();
        return items.length == 0 ? Component.literal("?") : items[0].getHoverName();
    }

    public static Component name(ResourceLocation shell) {
        return Component.translatable(Shell.key(shell));
    }

    public static Component lining(ResourceLocation id) {
        return Component.translatable(Lining.key(id));
    }

    public static Component cut(ResourceLocation id) {
        return Component.translatable(Cut.key(id));
    }

    public static Component material(ResourceLocation id) {
        return Component.translatable(ShellMaterial.key(id));
    }

    /** What a lining does, for one piece. */
    static Component about(HolderLookup.Provider registries, ResourceLocation id) {
        return Shells.lining(registries, id)
                .map(lining -> lining.about(lining.amount()))
                .orElse(Component.empty());
    }

    static Component text(String key, Object... values) {
        return Component.translatable("refit.slop_armor." + key, values);
    }

    private static Result refuse(String why, Object... values) {
        return new Refused(text(why, values));
    }
}
