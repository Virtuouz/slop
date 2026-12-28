package io.github.virtuouz.slop.bosses.fight;

import io.github.virtuouz.slop.bosses.called.CalledMob;
import io.github.virtuouz.slop.bosses.config.BossConfig;
import io.github.virtuouz.slop.bosses.config.BossSettings;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.bosses.follower.Follower;
import io.github.virtuouz.slop.bosses.possession.Puppet;
import io.github.virtuouz.slop.core.api.gear.GearSource;
import io.github.virtuouz.slop.core.api.loot.LootBags;
import io.github.virtuouz.slop.core.api.loot.LootRequest;
import io.github.virtuouz.slop.core.api.loot.LootRequests;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * One set of drops for whoever takes it, and a bag of their own for everyone who took part. After
 * several lives they are those of the boss the fight began with.
 */
public final class Loot {
    private Loot() {}

    public static void register() {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, damage, blocked) -> {
            if (!blocked) {
                hurt(victim, source);
            }
        });
        // The event above leaves out a hit that kills.
        ServerLivingEntityEvents.AFTER_DEATH.register(Loot::hurt);
    }

    /** Whom a boss or its followers hurt takes part, though they may never get to strike. */
    private static void hurt(LivingEntity victim, DamageSource source) {
        if (victim instanceof ServerPlayer player) {
            Boss boss = side(source.getEntity());
            if (boss != null && boss.isAlive()) {
                boss.fight().traded(player.getUUID(), player.level().getGameTime());
            }
        }
    }

    @Nullable
    private static Boss side(@Nullable Entity by) {
        return switch (by) {
            case Boss boss -> boss;
            case Follower follower -> follower.boss();
            case CalledMob called -> called.boss();
            case Puppet puppet -> puppet.caster() instanceof Boss boss ? boss : null;
            case null, default -> null;
        };
    }

    public static void drop(Boss boss, DamageSource source) {
        ServerPlayer killer =
                source.getEntity() instanceof ServerPlayer striker
                        ? striker
                        : boss.getKillCredit() instanceof ServerPlayer credited ? credited : null;
        Set<UUID> participants = new LinkedHashSet<>(boss.fight().participants());
        if (killer != null) {
            participants.add(killer.getUUID());
        }
        // With nobody in the fight, such as after /kill, there is nobody to reward.
        if (participants.isEmpty()) {
            return;
        }
        dropSet(boss, source, killer);
        ResourceLocation bag = EntityType.getKey(boss.began());
        if (LootBags.exists(bag)) {
            participants.forEach(player -> LootBags.give(boss.getServer(), player, bag));
        }
    }

    private static void dropSet(Boss boss, DamageSource source, @Nullable ServerPlayer killer) {
        ServerLevel level = (ServerLevel) boss.level();
        LootTable table = level.getServer().reloadableRegistries().getLootTable(boss.lootOfAll());
        LootParams params =
                new LootParams.Builder(level)
                        .withParameter(LootContextParams.THIS_ENTITY, boss)
                        .withParameter(LootContextParams.ORIGIN, boss.position())
                        .withParameter(LootContextParams.DAMAGE_SOURCE, source)
                        .withOptionalParameter(LootContextParams.LAST_DAMAGE_PLAYER, killer)
                        .withLuck(killer == null ? 0 : killer.getLuck())
                        .create(LootContextParamSets.ENTITY);
        table.getRandomItems(params, boss.getRandom()).forEach(stack -> drop(boss, stack));
        BossSettings settings = Bosses.kind(boss.began()).settings();
        if (settings.weaponScore().max() > 0
                && boss.getRandom().nextDouble() * 100 < BossConfig.get().weaponDropPercent()) {
            // Without a weapon mod nothing answers, and nothing drops.
            LootRequest request =
                    new LootRequest(
                            Optional.of(settings.weaponScore()),
                            Optional.empty(),
                            Optional.empty(),
                            Optional.empty(),
                            Optional.of(GearSource.BOSS));
            LootRequests.create(request, level, killer, boss.getRandom())
                    .forEach(stack -> drop(boss, stack));
        }
    }

    private static void drop(Boss boss, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        Vec3 at = boss.behavior().dropsAt(boss);
        ItemEntity dropped = new ItemEntity(boss.level(), at.x, at.y, at.z, stack);
        dropped.setDefaultPickUpDelay();
        // Long enough to walk back from the respawn point.
        dropped.setExtendedLifetime();
        boss.level().addFreshEntity(dropped);
    }
}
