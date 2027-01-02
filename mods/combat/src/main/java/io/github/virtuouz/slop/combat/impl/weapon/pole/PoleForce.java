package io.github.virtuouz.slop.combat.impl.weapon.pole;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponRule;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponSettings;
import io.github.virtuouz.slop.core.impl.gear.Harm;
import java.util.List;
import java.util.WeakHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/** Scale damage only. Contact, the haft share, push and stagger stay in the profile. */
public abstract class PoleForce implements WeaponRule {
    private PoleForce() {}

    private record Factors(double ordinary, double large, double rushed) {}

    private final WeaponSettings<Factors> settings =
            new WeaponSettings<>(
                    kind(),
                    RecordCodecBuilder.create(i ->
                            i.group(
                                            Codec.doubleRange(0, 4)
                                                    .fieldOf("ordinary")
                                                    .forGetter(Factors::ordinary),
                                            Codec.doubleRange(0, 4)
                                                    .fieldOf("large")
                                                    .forGetter(Factors::large),
                                            Codec.doubleRange(0, 1)
                                                    .fieldOf("rushed")
                                                    .forGetter(Factors::rushed))
                                    .apply(i, Factors::new)));

    private static final class Rhythm {
        int previous = -100, last = -100, until;
    }

    private final WeakHashMap<ServerPlayer, Rhythm> players = new WeakHashMap<>();

    @Override
    public void pressed(ServerPlayer player, Run current, PressResult result) {
        var rhythm = players.computeIfAbsent(player, ignored -> new Rhythm());
        int tick = player.tickCount;
        if (tick == rhythm.last) return;
        // Allow a double tap for the slam. Three rapid taps during a move rush the next impact.
        if (current != null && tick - rhythm.previous <= 7) rhythm.until = tick + 12;
        rhythm.previous = rhythm.last;
        rhythm.last = tick;
    }

    @Override
    public double force(ServerPlayer player, Run run, Entity victim) {
        var factors = settings.get(player);
        boolean large =
                victim.getBbWidth() > 1.4
                        || victim.getBbHeight() > 2.5
                        || (victim instanceof net.minecraft.world.entity.LivingEntity living
                                && Harm.isBoss(living));
        var rhythm = players.get(player);
        double scale = large ? factors.large : factors.ordinary;
        return rhythm != null && rhythm.until > player.tickCount ? scale * factors.rushed : scale;
    }

    public static final class Hammer extends PoleForce {
        @Override
        public String kind() {
            return "slop_combat:great_hammer";
        }

        @Override
        public List<ResourceLocation> graphs() {
            return List.of(
                    ResourceLocation.parse("sketch:cut"), ResourceLocation.parse("sketch:heavy"));
        }
    }

    public static final class Scythe extends PoleForce {
        @Override
        public String kind() {
            return "slop_combat:scythe";
        }

        @Override
        public List<ResourceLocation> graphs() {
            return List.of(
                    ResourceLocation.parse("sketch:scythe"),
                    ResourceLocation.parse("sketch:scythe_special"),
                    ResourceLocation.parse("sketch:scythe_harvest"),
                    ResourceLocation.parse("sketch:scythe_halo"));
        }
    }
}
