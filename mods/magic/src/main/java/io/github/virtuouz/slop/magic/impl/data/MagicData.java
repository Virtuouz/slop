package io.github.virtuouz.slop.magic.impl.data;

import io.github.virtuouz.slop.core.api.gear.Loaded;
import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.impl.trace.Sigil;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.registry.DynamicRegistries;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

/** Spells and sigils as data packs give them. Players get the server's, when the world starts. */
public final class MagicData {
    public static final ResourceKey<Registry<Loaded<Sigil>>> SIGILS =
            ResourceKey.createRegistryKey(SlopMagic.id("sigil"));
    public static final ResourceKey<Registry<Loaded<Spell>>> SPELLS =
            ResourceKey.createRegistryKey(SlopMagic.id("spell"));

    private MagicData() {}

    /** A spell with the sigil it is cast by. */
    public record Known(ResourceLocation id, Spell spell, Sigil sigil) {}

    public static void register() {
        DynamicRegistries.registerSynced(SIGILS, Loaded.codec(Sigil.CODEC));
        DynamicRegistries.registerSynced(SPELLS, Loaded.codec(Spell.CODEC));
        ServerLifecycleEvents.SERVER_STARTING.register(
                server -> problems(server.registryAccess()).forEach(SlopMagic.LOGGER::warn));
    }

    /** The spell, or empty if there is none, or it or its sigil can't be read. */
    public static Optional<Known> spell(HolderLookup.Provider registries, ResourceLocation id) {
        return Loaded.get(registries, SPELLS, id)
                .flatMap(spell ->
                        Loaded.get(registries, SIGILS, spell.sigil())
                                .map(sigil -> new Known(id, spell, sigil)));
    }

    /** What a pack's author should hear about: each line names the file. */
    public static List<String> problems(HolderLookup.Provider registries) {
        List<String> problems = new ArrayList<>();
        Loaded.report(registries, SIGILS, problems);
        Loaded.report(registries, SPELLS, problems);
        registries
                .lookupOrThrow(SPELLS)
                .listElements()
                .forEach(holder ->
                        holder.value()
                                .value()
                                .map(Spell::sigil)
                                .filter(sigil -> Loaded.get(registries, SIGILS, sigil).isEmpty())
                                .ifPresent(sigil ->
                                        problems.add(
                                                "The spell "
                                                        + holder.key().location()
                                                        + " can't be cast: there is no sigil "
                                                        + sigil)));
        return problems;
    }
}
