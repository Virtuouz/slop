package io.github.virtuouz.slop.factions;

import com.mojang.serialization.Codec;
import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.core.api.mob.Factions;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.PackType;
import net.minecraft.world.entity.Mob;

public final class SlopFactions implements ModInitializer, Factions.Provider {
    public static final String MOD_ID = "slop_factions";
    public static final ConfigFile<Rules> CONFIG =
            ConfigFile.register(MOD_ID, Rules.CODEC, Rules.DEFAULT);
    static final AttachmentType<java.util.UUID> LEADER =
            AttachmentRegistry.createPersistent(id("leader"), net.minecraft.core.UUIDUtil.CODEC);
    private static final AttachmentType<Map<ResourceLocation, Integer>> STANDING =
            AttachmentRegistry.create(
                    id("standing"),
                    builder ->
                            builder.persistent(
                                            Codec.unboundedMap(ResourceLocation.CODEC, Codec.INT))
                                    .copyOnDeath());

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(new Sides());
        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(new SquadFiles());
        Squads.register();
        Deployment.register();
        Factions.provide(this);
    }

    @Override
    public Optional<ResourceLocation> of(Mob mob) {
        return CONFIG.get().enabled() ? Optional.ofNullable(Sides.of(mob)) : Optional.empty();
    }

    @Override
    public boolean allowsLoot(Mob victim) {
        return !CONFIG.get().enabled() || Damage.allowsLoot(victim);
    }

    /** Kept for later. Neither a kill nor a change of standing affects a fight yet. */
    public static int standing(ServerPlayer player, ResourceLocation side) {
        return player.getAttachedOrElse(STANDING, Map.of()).getOrDefault(side, 0);
    }

    public static void setStanding(ServerPlayer player, ResourceLocation side, int value) {
        Map<ResourceLocation, Integer> changed =
                new HashMap<>(player.getAttachedOrElse(STANDING, Map.of()));
        if (value == 0) changed.remove(side);
        else changed.put(side, value);
        player.setAttached(STANDING, Map.copyOf(changed));
    }
}
