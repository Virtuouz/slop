package io.github.virtuouz.slop.combat.impl.weapon;

import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import java.util.Map;
import java.util.ServiceLoader;
import java.util.function.Function;
import java.util.stream.Collectors;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/** Optional server rules. Implementations are shared. Put per-player state in States. */
public interface WeaponRule {
    String kind();

    /** Compiled profiles may use a graph id without the usual kind/ prefix. */
    default java.util.List<ResourceLocation> graphs() {
        return java.util.List.of();
    }

    default boolean tracksTurns(Run run) {
        return false;
    }

    default boolean cancelsTail(Run run) {
        return false;
    }

    default boolean canRaise(ServerPlayer player, Run active) {
        return true;
    }

    record Impact(
            net.minecraft.world.damagesource.DamageSource source,
            net.minecraft.world.entity.projectile.Projectile shot,
            net.minecraft.world.phys.Vec3 point,
            int pierce,
            float amount) {}

    /** Return true to consume the damage before ordinary mitigation and guard handling. */
    default boolean intercept(ServerPlayer player, Impact hit) {
        return false;
    }

    enum PressResult {
        DISCARDED,
        BUFFERED,
        ACCEPTED
    }

    default void pressed(ServerPlayer player, Run current, PressResult result) {}

    default double force(ServerPlayer player, Run run, Entity victim) {
        return 1;
    }

    /** Both options are captured on key down. A null branch preserves the normal route. */
    record Branch(ResourceLocation move, int cooldown, boolean main) {
        public Branch {
            if (move == null || cooldown < 0) throw new IllegalArgumentException("branch");
        }
    }

    record Choice(Branch tap, Branch hold) {}

    default Choice choose(
            ServerPlayer player, Run current, io.github.virtuouz.slop.combat.api.Steering keys) {
        return null;
    }

    /** Pure clock policy, used for prediction too. */
    record Window(double lead, double buffer, double late) {
        public Window {
            if (!(lead >= 0
                    && lead <= 100
                    && buffer >= 0
                    && buffer <= 100
                    && late >= 0
                    && late <= 100)) throw new IllegalArgumentException("window");
        }
    }

    default Window window(Run run) {
        return LinkWindows.get(run);
    }

    /** A different node in the same graph, or null to stay on the current one. */
    default String redirect(ServerPlayer player, Run run) {
        return null;
    }

    default float incoming(
            ServerPlayer owner, net.minecraft.world.damagesource.DamageSource source, float loss) {
        return loss;
    }

    static WeaponRule held(ServerPlayer owner) {
        var id =
                net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(
                        owner.getMainHandItem().getItem());
        if (!id.getNamespace().equals("slop_weapons")) return Index.NONE;
        return Index.ALL.getOrDefault("slop_combat:" + id.getPath(), Index.NONE);
    }

    /** Validate immediately and again when a queued ability is about to begin. */
    default boolean canBegin(ServerPlayer player, ResourceLocation ability) {
        return true;
    }

    default void ability(ServerPlayer player, ResourceLocation ability) {}

    default void tick(ServerPlayer player, Run run) {}

    enum Resolution {
        NORMAL,
        STORED,
        MISS
    }

    /** A stored cut advances the contact chain but skips immediate damage and stagger. */
    default Resolution beforeHit(
            ServerPlayer player,
            Run run,
            Graph.Blow blow,
            io.github.virtuouz.slop.combat.impl.move.Contact contact,
            Entity victim) {
        return Resolution.NORMAL;
    }

    default void entered(ServerPlayer player, Run run) {}

    default void hit(ServerPlayer player, Run run, Graph.Blow blow, Entity victim) {}

    default void over(ServerPlayer player, Run run) {}

    static WeaponRule of(Run run) {
        return forMove(run.plan().id());
    }

    /** Spend on completion for a windup that can be interrupted for free. */
    default boolean spendAtEnd(ResourceLocation move) {
        return false;
    }

    static WeaponRule forMove(ResourceLocation id) {
        String path = id.getPath();
        int slash = path.indexOf('/');
        return slash < 0
                ? Index.GRAPHS.getOrDefault(id, Index.NONE)
                : Index.ALL.getOrDefault(
                        id.getNamespace() + ":" + path.substring(0, slash), Index.NONE);
    }

    final class Index {
        private Index() {}

        private static final WeaponRule NONE = () -> "";
        private static final Map<String, WeaponRule> ALL =
                ServiceLoader.load(WeaponRule.class, WeaponRule.class.getClassLoader()).stream()
                        .map(ServiceLoader.Provider::get)
                        .collect(
                                Collectors.toUnmodifiableMap(
                                        WeaponRule::kind, Function.identity()));
        private static final Map<ResourceLocation, WeaponRule> GRAPHS =
                ALL.values().stream()
                        .flatMap(rule -> rule.graphs().stream().map(id -> Map.entry(id, rule)))
                        .collect(
                                Collectors.toUnmodifiableMap(
                                        Map.Entry::getKey, Map.Entry::getValue));
    }
}
