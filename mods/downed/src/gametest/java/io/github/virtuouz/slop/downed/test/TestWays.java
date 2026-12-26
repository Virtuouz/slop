package io.github.virtuouz.slop.downed.test;

import io.github.virtuouz.slop.downed.api.DownedEvents;
import io.github.virtuouz.slop.downed.api.GettingUp;
import io.github.virtuouz.slop.downed.api.ItemsWhileDown;
import io.github.virtuouz.slop.downed.api.Way;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.Items;

/** What another mod could do with this one, only through its public classes. */
public final class TestWays implements ModInitializer {
    static final ResourceLocation POTION = id("potion");
    static final ResourceLocation RITUAL = id("ritual");

    static final Map<UUID, List<DamageSource>> DEATHS = new HashMap<>();
    static final Map<UUID, List<DamageSource>> DOWNS = new HashMap<>();
    static final Map<UUID, List<ResourceLocation>> UPS = new HashMap<>();
    static final Set<UUID> STAYS_DOWN = Collections.synchronizedSet(new HashSet<>());
    static final Set<UUID> NEVER_DOWN = Collections.synchronizedSet(new HashSet<>());

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_downed_test", path);
    }

    @Override
    public void onInitialize() {
        // Drunk as always, and the end of the drinking gets them up.
        ItemsWhileDown.allow((player, stack) -> stack.is(Items.HONEY_BOTTLE));
        GettingUp.register(
                RITUAL,
                new Way() {
                    @Override
                    public int ticks(Attempt attempt) {
                        return 10;
                    }

                    @Override
                    public float health(Attempt attempt) {
                        return 0.1F;
                    }

                    @Override
                    public boolean brokenByHits() {
                        return false;
                    }

                    @Override
                    public boolean pay(Attempt attempt) {
                        if (attempt.helper().experienceLevel < 1) {
                            return false;
                        }
                        attempt.helper().giveExperienceLevels(-1);
                        return true;
                    }
                });
        DownedEvents.ALLOW_DOWN.register(
                (player, source) -> !NEVER_DOWN.contains(player.getUUID()));
        DownedEvents.ALLOW_UP.register(
                (player, cause, helper) -> !STAYS_DOWN.contains(player.getUUID()));
        DownedEvents.DOWN.register((player, source) -> add(DOWNS, player, source));
        DownedEvents.UP.register((player, cause, helper) -> add(UPS, player, cause));
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayer player) {
                add(DEATHS, player, source);
            }
        });
    }

    private static <T> void add(Map<UUID, List<T>> to, ServerPlayer player, T what) {
        to.computeIfAbsent(player.getUUID(), id -> new ArrayList<>()).add(what);
    }

    static <T> List<T> of(Map<UUID, List<T>> from, ServerPlayer player) {
        return from.getOrDefault(player.getUUID(), List.of());
    }
}
