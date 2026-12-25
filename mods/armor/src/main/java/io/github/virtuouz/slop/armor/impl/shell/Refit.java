package io.github.virtuouz.slop.armor.impl.shell;

import java.util.List;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Changing the shell or the lining of a piece: what would come of it, what it costs, or why it
 * can't be done. Nothing here changes a stack or depends on chance, so a preview is the result.
 *
 * <p>Only {@link Fit#TYPE} differs in the result: tier, rarity, effects, gems, trim, enchantments,
 * name and wear stay.
 */
public final class Refit {
    private Refit() {}

    /** What a change comes to. */
    public sealed interface Result {}

    /**
     * @param item a changed copy
     * @param cost how many items of the payment it takes
     * @param breaks the shell or lining that is lost, if there was one
     * @param says what will happen
     * @param warning set if something is lost that is hard to get back
     */
    public record Change(
            ItemStack item,
            int cost,
            Optional<ResourceLocation> breaks,
            Component says,
            Optional<Component> warning)
            implements Result {}

    public record Refused(Component why) implements Result {}

    /** All linings there are, in the same order for the server and the player. */
    public static List<ResourceLocation> linings(HolderLookup.Provider registries) {
        return Shells.ids(registries, Shells.LININGS);
    }

    /** Whether this is a piece whose shell and lining can be changed. */
    public static boolean isFor(ItemStack stack) {
        return stack.getItem() instanceof ShellArmor;
    }

    /** Whether some lining is made of this. */
    public static boolean isMaterial(HolderLookup.Provider registries, ItemStack stack) {
        return linings(registries).stream()
                .flatMap(id -> Shells.lining(registries, id).stream())
                .anyMatch(lining -> lining.material().test(stack));
    }

    /**
     * Puts the shell of another piece on this one. The other piece is used up.
     *
     * @param armor the piece to change
     * @param other a piece for the same part of the body
     */
    public static Result shell(HolderLookup.Provider registries, ItemStack armor, ItemStack other) {
        if (!(armor.getItem() instanceof ShellArmor piece)) {
            return refuse("not_ours");
        }
        if (other.isEmpty()) {
            return refuse("shell.missing", kind(piece));
        }
        if (!(other.getItem() instanceof ShellArmor)) {
            return refuse("shell.none", other.getHoverName());
        }
        if (!other.is(piece)) {
            return refuse("shell.wrong_slot", kind(piece));
        }
        ResourceLocation now = ShellArmor.fit(armor).shell();
        ResourceLocation next = ShellArmor.fit(other).shell();
        if (Shells.shell(registries, next).isEmpty()) {
            return refuse("shell.unknown");
        }
        if (next.equals(now)) {
            return refuse("shell.same", name(next));
        }
        ItemStack result = one(armor);
        result.set(Fit.TYPE, ShellArmor.fit(armor).withShell(next));
        return new Change(
                result,
                1,
                Optional.of(now),
                text("shell.says", name(next), name(now)),
                Optional.of(text("shell.warning", name(now), other.getHoverName())));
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
        return new Change(result, next.cost(), old, says, Optional.empty());
    }

    private static ItemStack one(ItemStack armor) {
        return armor.copyWithCount(1);
    }

    private static Component material(Lining lining) {
        ItemStack[] items = lining.material().getItems();
        return items.length == 0 ? Component.literal("?") : items[0].getHoverName();
    }

    public static Component name(ResourceLocation shell) {
        return Component.translatable(Shell.key(shell));
    }

    public static Component lining(ResourceLocation id) {
        return Component.translatable(Lining.key(id));
    }

    /** What a lining does, for one piece. */
    static Component about(HolderLookup.Provider registries, ResourceLocation id) {
        return Shells.lining(registries, id)
                .map(lining -> lining.about(lining.amount()))
                .orElse(Component.empty());
    }

    private static Component kind(ShellArmor piece) {
        return Component.translatable("piece.slop_armor." + piece.getType().getName());
    }

    static Component text(String key, Object... values) {
        return Component.translatable("refit.slop_armor." + key, values);
    }

    private static Result refuse(String why, Object... values) {
        return new Refused(text(why, values));
    }
}
