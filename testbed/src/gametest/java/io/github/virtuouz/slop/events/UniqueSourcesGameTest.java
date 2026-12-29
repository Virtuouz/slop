package io.github.virtuouz.slop.events;

import io.github.virtuouz.slop.core.api.gear.Loaded;
import io.github.virtuouz.slop.core.api.loot.LootBags;
import io.github.virtuouz.slop.core.api.unique.PlainUnique;
import io.github.virtuouz.slop.core.api.unique.Unique;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import io.github.virtuouz.slop.weapons.impl.gem.Seed;
import io.github.virtuouz.slop.weapons.impl.zergit.Zergit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;

/** Check the shipped data with all providers present. An individual mod can't do this. */
public final class UniqueSourcesGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void everyUniqueHasAWayIn(GameTestHelper h) {
        var level = h.getLevel();
        var access = level.registryAccess();
        var server = level.getServer();
        List<String> errors = new ArrayList<>();
        Set<ResourceLocation> ids = new HashSet<>();
        Loaded.report(access, WeaponRegistries.NAMED, errors);
        for (var registry : PlainUnique.registries()) {
            Loaded.report(access, registry, errors);
            access.lookupOrThrow(registry)
                    .listElements()
                    .forEach(holder ->
                            holder.value()
                                    .value()
                                    .ifPresent(recipe -> {
                                        var id = holder.key().location();
                                        if (BuiltInRegistries.ITEM
                                                .getOptional(recipe.item())
                                                .map(ItemStack::new)
                                                .filter(ItemStack::isDamageableItem)
                                                .isEmpty())
                                            errors.add(id + " needs a durable base item");
                                        check(server, id, recipe.unique(), ids, errors);
                                    }));
        }
        access.lookupOrThrow(WeaponRegistries.NAMED)
                .listElements()
                .forEach(holder ->
                        holder.value()
                                .value()
                                .ifPresent(recipe ->
                                        check(
                                                server,
                                                holder.key().location(),
                                                recipe.unique(),
                                                ids,
                                                errors)));
        h.assertTrue(errors.isEmpty(), String.join("\n", errors));
        h.succeed();
    }

    private static void check(
            MinecraftServer server,
            ResourceLocation id,
            Unique recipe,
            Set<ResourceLocation> ids,
            List<String> errors) {
        if (!ids.add(id)) errors.add("Duplicate unique " + id);
        if (id.equals(Zergit.ID)) {
            // Transformation is its only route. The gem must be available from a real encounter.
            if (!recipe.sources().isEmpty()) errors.add(id + " must never roll directly");
            var host = EventBook.of(server).definitions.get(SlopEvents.id("host"));
            if (host == null
                    || host.phases().stream()
                            .flatMap(phase -> phase.actions().stream())
                            .noneMatch(action -> action.get() instanceof Host))
                errors.add(id + " needs the Host encounter");
            var access = server.registryAccess();
            var gem = WeaponRegistries.get(access, WeaponRegistries.GEMS, Seed.ID);
            if (gem.isEmpty() || gem.get().weight() != 0 || Seed.goal(access) != 250)
                errors.add(id + " needs a Host-only Hungerseed with 250 kills");
            if (WeaponRegistries.get(access, WeaponRegistries.NAMED, id)
                    .flatMap(named -> named.biters())
                    .isEmpty()) errors.add(id + " has no biter rules");
        } else if (recipe.sources().isEmpty()) errors.add(id + " has no sources");
        for (var source : recipe.sources()) {
            if (!known(server, source))
                errors.add(id + " cannot be found at " + source.kind() + " " + source.id());
        }
    }

    private static boolean known(MinecraftServer server, Unique.Source source) {
        var id = source.id();
        return switch (source.kind()) {
            case BOSS ->
                    direct(id)
                            || LootBags.exists(id)
                                    && (BuiltInRegistries.ENTITY_TYPE.containsKey(id)
                                            || id.getNamespace().equals("slop_mob_affixes"));
            case EVENT -> {
                var event = EventBook.of(server).definitions.get(id);
                yield event != null && event.reward() != null && LootBags.exists(event.reward());
            }
            case CARRIER ->
                    server.getResourceManager()
                            .getResource(id.withPrefix("slop_occupation/").withSuffix(".json"))
                            .isPresent();
            case CHEST ->
                    server.reloadableRegistries()
                                    .getLootTable(ResourceKey.create(Registries.LOOT_TABLE, id))
                                    .getParamSet()
                            == LootContextParamSets.CHEST;
            case TRADE ->
                    BuiltInRegistries.VILLAGER_PROFESSION
                            .getOptional(id)
                            .filter(p ->
                                    p != VillagerProfession.NONE && p != VillagerProfession.NITWIT)
                            .isPresent();
        };
    }

    private static boolean direct(ResourceLocation id) {
        if (!id.getNamespace().equals("slop_mob_affixes")) return false;
        for (Tier tier : Tier.values()) {
            String prefix = tier.getSerializedName() + "/";
            if (tier.isMiniboss() && id.getPath().startsWith(prefix))
                return Keywords.get(id.getPath().substring(prefix.length())).isPresent();
        }
        return false;
    }
}
