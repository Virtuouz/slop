package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.combat.Abilities;
import io.github.virtuouz.slop.core.api.gear.EffectData;
import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.gear.GearEffect;
import io.github.virtuouz.slop.core.api.gear.effect.Action;
import io.github.virtuouz.slop.core.api.gear.effect.EffectContext;
import io.github.virtuouz.slop.core.api.gear.effect.Effects;
import io.github.virtuouz.slop.core.api.gear.gem.GemBehavior;
import io.github.virtuouz.slop.core.api.gear.gem.GemContext;
import io.github.virtuouz.slop.core.impl.gear.ActiveGems;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import io.github.virtuouz.slop.weapons.impl.gem.Gems;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Adapt an existing use trigger or gem skill without changing the saved item or the pack. */
final class ItemSkills {
    private static final ResourceLocation USE = ResourceLocation.parse("slop_weapons:use");

    // Old mods only override skill. Inspect the declaration once, never probe by running it.
    private static final ClassValue<Boolean> HAS_SKILL =
            new ClassValue<>() {
                @Override
                protected Boolean computeValue(Class<?> type) {
                    try {
                        return type.getMethod("skill", GemContext.class).getDeclaringClass()
                                != GemBehavior.class;
                    } catch (NoSuchMethodException e) {
                        throw new IllegalStateException(e);
                    }
                }
            };

    private ItemSkills() {}

    static void register() {
        Abilities.own(Abilities.SPELL, ItemSkills::effects);
        Abilities.own(Abilities.GEM, ItemSkills::gems);
        Abilities.skills(ItemSkills::skill);
    }

    private static ResourceLocation key(String kind, ResourceLocation id) {
        return USE.withPath("skill/" + kind + "/" + id.getNamespace() + "/" + id.getPath());
    }

    private static boolean keyed(EffectData data) {
        return data.trigger().filter(trigger -> USE.equals(trigger.event())).isPresent();
    }

    private static void add(Set<ResourceLocation> ids, GearEffect effect) {
        if (effect.asleep().isEmpty() && effect.data().filter(ItemSkills::keyed).isPresent()) {
            ids.add(key("effect", effect.id()));
        }
    }

    private static List<ResourceLocation> effects(RegistryAccess access, ItemStack stack) {
        if (!(stack.getItem() instanceof WeaponItem) && !Weapons.isRolled(stack)) return List.of();
        Set<ResourceLocation> ids = new LinkedHashSet<>();
        var settings = Network.shown();
        LesserSpells.of(access, stack, settings.engine()).ifPresent(effect -> add(ids, effect));
        // Slot lookup runs every HUD tick. Don't price a loadout for passive rolls.
        if (Weapons.data(stack).effects().stream()
                .anyMatch(roll ->
                        Gear.effect(access, roll.id()).filter(ItemSkills::keyed).isPresent())) {
            Weapons.effects(stack, access, settings).forEach(effect -> add(ids, effect));
        }
        if (stack.getItem() instanceof WeaponItem) {
            Weapons.ofParts(stack, access, settings.engine()).forEach(effect -> add(ids, effect));
        }
        return List.copyOf(ids);
    }

    private static List<ResourceLocation> gems(RegistryAccess access, ItemStack stack) {
        if (Weapons.data(stack).gems().isEmpty()) return List.of();
        var settings = Network.shown();
        return Gems.sockets(access, List.of(stack), settings.gemsPerWeapon(), settings.activeGems())
                .getFirst()
                .stream()
                .filter(socket -> socket.asleep().isEmpty())
                .filter(socket -> HAS_SKILL.get(socket.data().orElseThrow().behavior().getClass()))
                .map(socket -> key("gem", socket.id()))
                .toList();
    }

    private static Optional<Abilities.Skill> skill(RegistryAccess access, ResourceLocation key) {
        if (!key.getNamespace().equals(USE.getNamespace()) || !key.getPath().startsWith("skill/"))
            return Optional.empty();
        String[] parts = key.getPath().split("/", 4);
        if (parts.length != 4) return Optional.empty();
        ResourceLocation id = ResourceLocation.tryBuild(parts[2], parts[3]);
        if (id == null) return Optional.empty();
        var name = Component.translatableWithFallback(id.toLanguageKey(parts[1]), id.toString());
        if (parts[1].equals("gem")) {
            return Gear.gem(access, id)
                    .filter(gem -> HAS_SKILL.get(gem.behavior().getClass()))
                    .map(gem -> new Abilities.Skill(name, 0, new Press(id, true)));
        }
        if (!parts[1].equals("effect")) return Optional.empty();
        return WeaponRegistries.get(access, WeaponRegistries.SPELLS, id)
                .or(() -> Gear.effect(access, id))
                .filter(ItemSkills::keyed)
                .map(data ->
                        new Abilities.Skill(
                                name, Math.max(0.5, data.cooldown()), new Press(id, false)));
    }

    private record Press(ResourceLocation id, boolean gem) implements Action {
        @Override
        public ResourceLocation type() {
            return USE;
        }

        @Override
        public void run(EffectContext context) {
            var player = context.owner();
            if (!gem) {
                Effects.use(player, USE, id);
                return;
            }
            ActiveGems.of(player).stream()
                    .filter(active -> active.context().weapon() == player.getMainHandItem())
                    .filter(active -> active.context().gem().equals(id))
                    .filter(active -> !active.behavior().sneakSkill() || player.isShiftKeyDown())
                    .findFirst()
                    .ifPresent(active -> active.behavior().skill(active.context()));
        }
    }
}
