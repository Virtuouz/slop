package io.github.virtuouz.slop.combat.test;

import io.github.virtuouz.slop.combat.impl.Impacts;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.entity.LivingEntity;

/** An impact that was sent. */
public record Shown(int number, int blow, float damage, Impacts.Aim aim) {
    private static final Map<LivingEntity, List<Shown>> ALL = new HashMap<>();

    public static void add(LivingEntity target, Shown shown) {
        ALL.computeIfAbsent(target, key -> new ArrayList<>()).add(shown);
    }

    static List<Shown> of(LivingEntity target) {
        return ALL.getOrDefault(target, List.of());
    }
}
