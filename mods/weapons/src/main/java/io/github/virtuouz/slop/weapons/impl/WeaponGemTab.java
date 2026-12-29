package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.gear.GearSlot;
import io.github.virtuouz.slop.core.api.gear.bench.BenchChanges;
import io.github.virtuouz.slop.core.api.gear.bench.BenchOffer;
import io.github.virtuouz.slop.core.api.gear.bench.BenchView;
import io.github.virtuouz.slop.core.api.gear.bench.GemTab;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import io.github.virtuouz.slop.weapons.impl.gem.Seed;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** The gems of our own weapons and of others that were rolled. */
final class WeaponGemTab extends GemTab {
    @Override
    public Component gear() {
        return HandleTab.GEAR;
    }

    @Override
    public BenchChanges changes() {
        return new BenchChanges(Set.of(WeaponComponent.TYPE, Seed.FED), Set.of(OtherRoll.KEY));
    }

    @Override
    protected Optional<Gems> gems(BenchView view) {
        ItemStack weapon = view.item();
        GearSlot kind =
                io.github.virtuouz.slop.weapons.impl.gem.Gems.kind(view.registries(), weapon);
        if (kind == GearSlot.WEAPON
                && WeaponRegistries.typeOf(view.registries(), weapon.getItem()).isEmpty()
                && !Weapons.isRolled(weapon)) {
            return Optional.empty();
        }
        return Optional.of(
                new Gems(
                        kind,
                        Weapons.data(weapon).gems(),
                        io.github.virtuouz.slop.weapons.impl.gem.Gems.slots(
                                view.registries(), weapon, Rework.settings(view).gemsPerWeapon()),
                        Rework.damaged(weapon)));
    }

    @Override
    public BenchOffer offer(BenchView view, String row) {
        if (Gear.gemOf(view.part()).filter(Seed.ID::equals).isEmpty())
            return super.offer(view, row);
        if (!Seed.fits(view.registries(), view.item()))
            return new BenchOffer.Refused(Component.translatable("tooltip.slop_weapons.seed_fit"));
        var offer = super.offer(view, row);
        if (offer instanceof BenchOffer.Change change) {
            var warning =
                    Component.translatable(
                            "tooltip.slop_weapons.seed_cost", Seed.goal(view.registries()));
            change.warning().ifPresent(old -> warning.append(" ").append(old));
            return new BenchOffer.Change(
                    change.result(),
                    change.materials(),
                    change.parts(),
                    change.breaks(),
                    change.says(),
                    Optional.of(warning));
        }
        return offer;
    }

    @Override
    protected ItemStack with(BenchView view, List<ResourceLocation> gems) {
        ItemStack weapon = view.item().copy();
        if (!gems.contains(Seed.ID)) weapon.remove(Seed.FED);
        Weapons.write(weapon, Weapons.data(weapon).withGems(gems));
        return weapon;
    }
}
