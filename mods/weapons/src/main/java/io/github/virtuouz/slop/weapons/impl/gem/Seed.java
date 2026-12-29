package io.github.virtuouz.slop.weapons.impl.gem;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.gear.gem.GemBehavior;
import io.github.virtuouz.slop.weapons.impl.NamedWeapons;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import io.github.virtuouz.slop.weapons.impl.zergit.Zergit;
import java.util.List;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;

/** Feeding belongs to the blade, even while its owner changes or its edge is broken. */
public record Seed(int kills) implements GemBehavior {
    public static final ResourceLocation ID = GemTypes.id("hungerseed");
    public static final DataComponentType<Integer> FED =
            DataComponentType.<Integer>builder()
                    .persistent(Codec.intRange(0, 1000000))
                    .networkSynchronized(ByteBufCodecs.VAR_INT)
                    .build();
    static final MapCodec<Seed> CODEC =
            Codec.intRange(1, 1000000).fieldOf("kills").xmap(Seed::new, Seed::kills);

    static void register() {
        Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, GemTypes.id("fed"), FED);
        ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> {
            if (!(victim instanceof Mob mob)) return;
            if (mob.getTags().contains("slop_events.host")
                    && mob.getType() == net.minecraft.world.entity.EntityType.HUSK) {
                mob.spawnAtLocation(GemItem.of(ID));
            }
            if (source.is(DamageTypes.PLAYER_ATTACK)
                    && source.getDirectEntity() instanceof ServerPlayer player) {
                feed(player, player.getMainHandItem(), mob);
            }
        });
    }

    @Override
    public ResourceLocation type() {
        return ID;
    }

    @Override
    public List<Component> describe() {
        return List.of(
                Component.translatable("tooltip.slop_weapons.seed_fit"),
                Component.translatable("tooltip.slop_weapons.seed_cost", kills));
    }

    public static boolean fits(HolderLookup.Provider regs, ItemStack stack) {
        var data = Weapons.data(stack);
        if (!stack.is(WeaponItems.DAGGER)
                || data.named().isPresent()
                || data.rarity()
                        .filter(r ->
                                r.equals(GemTypes.id("epic")) || r.equals(GemTypes.id("legendary")))
                        .isEmpty()) return false;
        var diamond =
                WeaponRegistries.get(regs, WeaponRegistries.MATERIALS, GemTypes.id("diamond"));
        return diamond.isPresent()
                && Weapons.material(regs, stack)
                        .filter(m -> m.level() >= diamond.get().level())
                        .isPresent();
    }

    public static int goal(HolderLookup.Provider regs) {
        return WeaponRegistries.get(regs, WeaponRegistries.GEMS, ID)
                .map(g -> g.behavior() instanceof Seed s ? s.kills : 0)
                .orElse(0);
    }

    public static int stage(HolderLookup.Provider regs, ItemStack stack) {
        int goal = goal(regs);
        return goal == 0 ? 0 : Math.min(2, stack.getOrDefault(FED, 0) * 3 / goal);
    }

    private static void feed(ServerPlayer player, ItemStack stack, Mob mob) {
        if (!stack.is(WeaponItems.DAGGER)
                || !Weapons.data(stack).gems().contains(ID)
                || !fits(player.registryAccess(), stack)
                || !Gear.activeGem(player, stack, ID)) return;
        // Some mobs roll their XP. Leave unrelated kills alone.
        if (!mob.shouldDropExperience()
                || mob.getExperienceReward(player.serverLevel(), player) <= 0) return;
        int goal = goal(player.registryAccess());
        if (goal == 0) return;
        int n = stack.getOrDefault(FED, 0) + 1;
        if (n < goal) {
            stack.set(FED, n);
            return;
        }
        NamedWeapons.create(Zergit.ID, player.registryAccess(), player.getRandom())
                .ifPresent(result -> {
                    // Preserve wear as a fraction across materials of different durability.
                    int wear =
                            (int)
                                    ((long) stack.getDamageValue()
                                            * result.getMaxDamage()
                                            / Math.max(1, stack.getMaxDamage()));
                    stack.applyComponents(result.getComponentsPatch());
                    stack.remove(FED);
                    stack.setDamageValue(wear);
                    Weapons.refresh(stack, player.registryAccess());
                    player.displayClientMessage(
                            Component.translatable("tooltip.slop_weapons.seed_full"), true);
                });
    }
}
