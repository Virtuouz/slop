package io.github.virtuouz.slop.testbed;

import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.Lifecycle;
import io.github.virtuouz.slop.combat.api.Moveset;
import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.impl.ability.AbilityData;
import io.github.virtuouz.slop.combat.impl.data.Loaded;
import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.combat.impl.move.engine.Weapon;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import java.io.IOException;
import java.util.List;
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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.progress.LoggerChunkProgressListener;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.storage.DerivedLevelData;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.LevelStorageSource;

public final class LoadedProfilesGameTest implements FabricGameTest {
    private static final ResourceLocation SWORD = id("sword_kit/main");
    private static final ResourceLocation HEAVY = id("sword_kit/special");
    private static final ResourceLocation CUT = id("passing_cut");

    private static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath("slop_combat", name);
    }

    // Weapon.of reads the level's registries. Never switch the shared test world's data.
    private static final class ProfileLevel extends ServerLevel {
        private RegistryAccess profiles;

        ProfileLevel(ServerLevel level, LevelStorageSource.LevelStorageAccess storage) {
            super(
                    level.getServer(),
                    Runnable::run,
                    storage,
                    new DerivedLevelData(
                            level.getServer().getWorldData(),
                            level.getServer().getWorldData().overworldData()),
                    level.dimension(),
                    new LevelStem(
                            level.dimensionTypeRegistration(),
                            level.getChunkSource().getGenerator()),
                    LoggerChunkProgressListener.createCompleted(),
                    false,
                    0L,
                    List.of(),
                    false,
                    null);
        }

        @Override
        public RegistryAccess registryAccess() {
            return profiles == null ? super.registryAccess() : profiles;
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void swordRoutes(GameTestHelper helper) throws IOException {
        var level = helper.getLevel();
        var loaded = level.registryAccess();
        var storage =
                LevelStorageSource.createDefault(
                        level.getServer().getWorldPath(LevelResource.ROOT));
        try (var access = storage.createAccess("loaded_profiles");
                var world = new ProfileLevel(level, access)) {
            var player =
                    new ServerPlayer(
                            level.getServer(),
                            world,
                            new GameProfile(new UUID(0, 793), "swordsman"),
                            ClientInformation.createDefault());
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(WeaponItems.SWORD));
            var sword = Movesets.of(loaded, player.getMainHandItem()).orElseThrow().moveset();
            world.profiles = loaded;
            check(helper, player, "stock", true, true, Optional.of(HEAVY), Optional.of(CUT));

            // T2 will reject a broken revision by name. Today even light falls back to swings.
            world.profiles = without(loaded, "graph", HEAVY);
            check(
                    helper,
                    player,
                    "broken heavy",
                    true,
                    false,
                    Optional.of(HEAVY),
                    Optional.of(CUT));

            // Plans are cached by graph registry. A path change needs fresh graphs too.
            world.profiles = freshGraphs(without(loaded, "path", id("sword_kit/forward")));
            check(
                    helper,
                    player,
                    "missing sword path",
                    false,
                    false,
                    Optional.of(HEAVY),
                    Optional.of(CUT));

            world.profiles = lightOnly(loaded, sword);
            check(helper, player, "omitted heavy", true, true, Optional.empty(), Optional.of(CUT));
            world.profiles = without(loaded, "ability", CUT);
            check(
                    helper,
                    player,
                    "missing ability",
                    true,
                    true,
                    Optional.of(HEAVY),
                    Optional.empty());
        }
        helper.succeed();
    }

    private static void check(
            GameTestHelper helper,
            ServerPlayer player,
            String name,
            boolean lightPlan,
            boolean heavyPlan,
            Optional<ResourceLocation> heavy,
            Optional<ResourceLocation> ability) {
        var data = player.registryAccess();
        helper.assertValueEqual(
                MoveData.plan(data, SWORD).isPresent(), lightPlan, name + " light plan");
        helper.assertValueEqual(
                MoveData.plan(data, HEAVY).isPresent(), heavyPlan, name + " heavy plan");
        boolean graph = lightPlan && (heavy.isEmpty() || heavyPlan);
        var found = Movesets.of(player.registryAccess(), player.getMainHandItem()).orElseThrow();
        helper.assertValueEqual(found.id(), id("sword"), name + " moveset");
        var set = found.moveset();
        var moves = set.moves().orElseThrow();
        helper.assertValueEqual(moves.light(), SWORD, name + " light");
        helper.assertValueEqual(moves.heavy(), heavy, name + " heavy");
        var selected = Weapon.of(player);
        helper.assertValueEqual(selected.isPresent(), graph, name + " graph route");
        selected.ifPresent(
                weapon -> helper.assertValueEqual(weapon.moves(), moves, name + " selected moves"));
        if (!graph) {
            helper.assertTrue(
                    !set.light().isEmpty() && set.heavy().isPresent(),
                    name + " lost legacy swings");
        }
        helper.assertValueEqual(AbilityData.slots(player).getFirst(), ability, name + " base slot");
    }

    private static RegistryAccess lightOnly(RegistryAccess loaded, Moveset sword) {
        ResourceKey<Registry<Loaded<Moveset>>> key = ResourceKey.createRegistryKey(id("moveset"));

        var json =
                Moveset.CODEC.encodeStart(JsonOps.INSTANCE, sword).getOrThrow().getAsJsonObject();
        json.getAsJsonObject("moves").remove("heavy");
        var light = Moveset.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        return replace(loaded, key, id("sword"), Optional.of(new Loaded<>(Optional.of(light), "")));
    }

    private static RegistryAccess freshGraphs(RegistryAccess loaded) {
        ResourceKey<Registry<Object>> key = ResourceKey.createRegistryKey(id("graph"));
        var sword = loaded.registryOrThrow(key).getOrThrow(ResourceKey.create(key, SWORD));
        return replace(loaded, key, SWORD, Optional.of(sword));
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
