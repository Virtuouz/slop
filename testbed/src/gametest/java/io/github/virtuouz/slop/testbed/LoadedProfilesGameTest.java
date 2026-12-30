package io.github.virtuouz.slop.testbed;

import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.Lifecycle;
import io.github.virtuouz.slop.combat.api.Moveset;
import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.impl.ability.AbilityData;
import io.github.virtuouz.slop.combat.impl.move.engine.Weapon;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

public final class LoadedProfilesGameTest implements FabricGameTest {
    private static final ResourceLocation SWORD = id("sword");
    private static final ResourceLocation HEAVY = id("sword_heavy");
    private static final ResourceLocation CUT = id("passing_cut");

    private static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath("slop_combat", name);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void swordRoutes(GameTestHelper helper) {
        var loaded = helper.getLevel().registryAccess();
        check(helper, "stock", loaded, true, Optional.of(HEAVY), Optional.of(CUT));

        // T2 will reject a broken revision by name. Today even light falls back to swings.
        check(
                helper,
                "broken heavy",
                without(loaded, "graph", HEAVY),
                false,
                Optional.of(HEAVY),
                Optional.of(CUT));
        check(
                helper,
                "missing sword path",
                without(loaded, "path", SWORD),
                false,
                Optional.of(HEAVY),
                Optional.of(CUT));
        check(helper, "omitted heavy", lightOnly(loaded), true, Optional.empty(), Optional.of(CUT));
        check(
                helper,
                "missing ability",
                without(loaded, "ability", CUT),
                true,
                Optional.of(HEAVY),
                Optional.empty());
        helper.succeed();
    }

    private static void check(
            GameTestHelper helper,
            String name,
            RegistryAccess data,
            boolean graph,
            Optional<ResourceLocation> heavy,
            Optional<ResourceLocation> ability) {
        var level = helper.getLevel();
        var player =
                new ServerPlayer(
                        level.getServer(),
                        level,
                        new GameProfile(UUID.randomUUID(), "swordsman"),
                        ClientInformation.createDefault()) {
                    @Override
                    public RegistryAccess registryAccess() {
                        return data;
                    }
                };
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(WeaponItems.SWORD));
        var found = Movesets.of(player.registryAccess(), player.getMainHandItem()).orElseThrow();
        helper.assertValueEqual(found.id(), SWORD, name + " moveset");
        var set = found.moveset();
        var moves = set.moves().orElseThrow();
        helper.assertValueEqual(moves.light(), SWORD, name + " light");
        helper.assertValueEqual(moves.heavy(), heavy, name + " heavy");
        helper.assertValueEqual(Weapon.of(player).isPresent(), graph, name + " graph route");
        if (!graph) {
            helper.assertTrue(
                    !set.light().isEmpty() && set.heavy().isPresent(),
                    name + " lost legacy swings");
        }
        helper.assertValueEqual(AbilityData.slots(player).getFirst(), ability, name + " base slot");
    }

    private static RegistryAccess lightOnly(RegistryAccess loaded) {
        ResourceKey<Registry<Moveset>> key = ResourceKey.createRegistryKey(id("moveset"));
        var sword = loaded.registryOrThrow(key).getOrThrow(ResourceKey.create(key, SWORD));
        var json =
                Moveset.CODEC.encodeStart(JsonOps.INSTANCE, sword).getOrThrow().getAsJsonObject();
        json.getAsJsonObject("moves").remove("heavy");
        var light = Moveset.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        return replace(loaded, key, SWORD, Optional.of(light));
    }

    private static RegistryAccess without(
            RegistryAccess loaded, String registry, ResourceLocation entry) {
        return replace(
                loaded, ResourceKey.createRegistryKey(id(registry)), entry, Optional.empty());
    }

    // Give only this player a changed registry. Other tests keep the server's data.
    private static <T> RegistryAccess replace(
            RegistryAccess loaded,
            ResourceKey<Registry<T>> key,
            ResourceLocation entry,
            Optional<T> replacement) {
        var original = loaded.registryOrThrow(key);
        var target = ResourceKey.create(key, entry);
        original.getOrThrow(target);
        var copy = new MappedRegistry<>(key, Lifecycle.stable());
        original.entrySet()
                .forEach(pair -> {
                    if (!pair.getKey().equals(target)) {
                        copy.register(pair.getKey(), pair.getValue(), RegistrationInfo.BUILT_IN);
                    }
                });
        replacement.ifPresent(value -> copy.register(target, value, RegistrationInfo.BUILT_IN));
        return new RegistryAccess.ImmutableRegistryAccess(
                Stream.concat(
                        loaded.registries().filter(r -> !r.key().equals(key)),
                        Stream.of(new RegistryAccess.RegistryEntry<>(key, copy.freeze()))));
    }
}
