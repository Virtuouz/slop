package io.github.virtuouz.slop.magic.impl;

import io.github.virtuouz.slop.core.api.gear.bench.BenchChanges;
import io.github.virtuouz.slop.core.api.gear.bench.BenchOffer;
import io.github.virtuouz.slop.core.api.gear.bench.BenchRow;
import io.github.virtuouz.slop.core.api.gear.bench.BenchTab;
import io.github.virtuouz.slop.core.api.gear.bench.BenchView;
import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.impl.data.MagicData;
import io.github.virtuouz.slop.magic.impl.data.Spell;
import io.github.virtuouz.slop.weapons.impl.LooseBlade;
import io.github.virtuouz.slop.weapons.impl.Network;
import io.github.virtuouz.slop.weapons.impl.Rework;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.data.Part;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Swap the ornament or copy one known page, leaving the source book intact. */
public record FocusTab() implements BenchTab {
    public static final ResourceLocation ID = SlopMagic.id("focus");

    public int order() {
        return 25;
    }

    private static Component line(String key) {
        return Component.translatable("bench.slop_magic." + key);
    }

    public Component name() {
        return line("focus");
    }

    public Component gear() {
        return line("gear");
    }

    public BenchChanges changes() {
        return BenchChanges.components(
                MagicItems.PAGES,
                WeaponComponent.TYPE,
                DataComponents.MAX_DAMAGE,
                DataComponents.ATTRIBUTE_MODIFIERS);
    }

    public boolean isFor(BenchView v) {
        return v.item().getItem() instanceof Focus && !v.item().is(MagicItems.FORCE_STAFF);
    }

    public boolean takesPart(HolderLookup.Provider registries, ItemStack stack) {
        return stack.is(MagicItems.SPELL_BOOK)
                || LooseBlade.kind(registries, stack)
                        .filter(k -> k.item() instanceof Focus)
                        .isPresent();
    }

    public Component prompt(BenchView v) {
        return line(v.item().is(MagicItems.STAFF) ? "staff" : "wand");
    }

    public Component action(BenchView v, Optional<String> row) {
        return line(v.part().is(MagicItems.SPELL_BOOK) ? "copy" : "swap");
    }

    private List<ResourceLocation> options(BenchView v) {
        if (!isFor(v) || !takesPart(v.registries(), v.part())) return List.of();
        if (v.part().is(MagicItems.SPELL_BOOK)) {
            if (!v.item().is(MagicItems.STAFF)) return List.of();
            return v.part().getOrDefault(MagicItems.PAGES, List.<ResourceLocation>of()).stream()
                    .distinct()
                    .filter(id -> MagicData.spell(v.registries(), id).isPresent())
                    .toList();
        }
        return Weapons.data(v.part()).blade().stream().toList();
    }

    public List<BenchRow> rows(BenchView v) {
        boolean page = v.part().is(MagicItems.SPELL_BOOK);
        return options(v).stream()
                .map(id ->
                        new BenchRow(
                                id.toString(),
                                page ? Spell.name(id) : Rework.name(id),
                                Component.empty(),
                                false,
                                Optional.empty()))
                .toList();
    }

    public BenchOffer offer(BenchView v, String row) {
        var id = ResourceLocation.tryParse(row);
        var data = Weapons.data(v.item());
        if (id == null
                || !options(v).contains(id)
                || data.named().isPresent()
                || data.blade().isEmpty()
                || data.material().isEmpty()) return new BenchOffer.Refused(prompt(v));
        var result = v.item().copy();
        if (v.part().is(MagicItems.SPELL_BOOK)) {
            result.set(MagicItems.PAGES, List.of(id));
            return new BenchOffer.Change(
                    result,
                    0,
                    0,
                    Optional.of(Focus.page(v.item())),
                    line("replace"),
                    Optional.empty());
        }
        var part = Weapons.data(v.part());
        if (!part.gems().isEmpty()
                || part.named().isPresent()
                || part.rarity().isPresent()
                || !part.effects().isEmpty()
                || part.spell().isPresent()
                || v.part().isEnchanted()
                || part.material()
                        .flatMap(mat ->
                                WeaponRegistries.get(
                                        v.registries(), WeaponRegistries.MATERIALS, mat))
                        .isEmpty()) return new BenchOffer.Refused(line("plain"));
        var changed =
                new WeaponData(
                        data.score(),
                        data.base(),
                        data.rarity(),
                        part.material(),
                        data.material(Part.Slot.HANDLE),
                        Optional.of(id),
                        data.handle(),
                        data.effects(),
                        data.gems(),
                        data.spell(),
                        data.named(),
                        data.version());
        result.set(WeaponComponent.TYPE, WeaponComponent.of(changed));
        if (Weapons.durability(v.registries(), result).orElse(0) <= result.getDamageValue())
            return new BenchOffer.Refused(line("worn"));
        Weapons.refresh(
                result, v.registries(), v.client() ? Network.shown() : Network.Settings.own());
        return new BenchOffer.Change(result, 0, 1, data.blade(), line("breaks"), Optional.empty());
    }
}
