package io.github.virtuouz.slop.testbed;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.event.registry.RegistryAttribute;
import net.fabricmc.fabric.api.event.registry.RegistryAttributeHolder;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.metadata.ModMetadata;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/**
 * Players without the mods don't know about entries that a mod adds to a synced registry, so they
 * break as soon as the server sends one. This fails when a mod marked {@code "slop:side": "server"}
 * adds any.
 */
public final class VanillaClientGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void serverModsAddNothingToSyncedRegistries(GameTestHelper helper) {
        Set<String> serverMods =
                FabricLoader.getInstance().getAllMods().stream()
                        .map(mod -> mod.getMetadata())
                        .filter(VanillaClientGameTest::isServerSide)
                        .map(ModMetadata::getId)
                        .collect(Collectors.toSet());
        helper.assertTrue(serverMods.contains("slop_core"), "slop_core should be server side");

        List<String> synced =
                BuiltInRegistries.REGISTRY.stream()
                        .filter(VanillaClientGameTest::isSynced)
                        .flatMap(registry ->
                                registry.keySet().stream()
                                        .filter(id -> serverMods.contains(id.getNamespace()))
                                        .map(id -> registry.key().location() + " -> " + id))
                        .toList();
        helper.assertTrue(synced.isEmpty(), "Synced entries from server-side mods: " + synced);
        helper.succeed();
    }

    private static boolean isServerSide(ModMetadata mod) {
        return mod.containsCustomValue("slop:side")
                && mod.getCustomValue("slop:side").getAsString().equals("server");
    }

    private static boolean isSynced(Registry<?> registry) {
        return RegistryAttributeHolder.get(registry).hasAttribute(RegistryAttribute.SYNCED);
    }
}
