package io.github.virtuouz.slop.mobaffixes.miniboss;

import io.github.virtuouz.slop.core.api.gate.Gates;
import io.github.virtuouz.slop.core.api.memory.Signal;
import io.github.virtuouz.slop.core.api.memory.Signals;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.behavior.Fight;
import io.github.virtuouz.slop.mobaffixes.config.AffixConfig;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;

/** Tells the core that a miniboss died, and who was in its fight. */
final class BossMemory {
    private BossMemory() {}

    static void register() {
        Gates.neverHappens(BossMemory::switchedOff);
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (!(entity instanceof Mob mob)
                    || !AffixedMobs.get(mob).tier().isMiniboss()
                    || AffixedMobs.get(mob).summoned()) {
                return;
            }
            Set<UUID> players = new LinkedHashSet<>(Fight.fighters(mob));
            if (mob.getKillCredit() instanceof ServerPlayer killer) {
                players.add(killer.getUUID());
            }
            // One that dies without a player in its fight gets nobody anywhere.
            if (!players.isEmpty()) {
                Map<String, String> values = new HashMap<>();
                values.put("source", "slop_mob_affixes");
                values.put("boss", AffixedMobs.typeOf(mob).toString());
                values.put("rank", AffixedMobs.get(mob).tier().getSerializedName());
                // A title is what makes it one of the bosses of a mob family.
                AffixedMobs.get(mob).keywords().stream()
                        .filter(k -> k.kind() == Keyword.Kind.MINIBOSS_ENDING && k.isSpecific())
                        .forEach(title -> {
                            values.put("titled", "true");
                            values.put("title", title.id());
                        });
                Signals.send(mob.getServer(), new Signal(Signals.BOSS_DIED, values, players));
            }
        });
    }

    /** A title's fact that the config no longer lets anybody earn. */
    private static boolean switchedOff(ResourceLocation fact) {
        String prefix = "slain_title/";
        if (!fact.getNamespace().equals(SlopMobAffixes.MOD_ID)
                || !fact.getPath().startsWith(prefix)) {
            return false;
        }
        AffixConfig config = SlopMobAffixes.CONFIG.get();
        String title = fact.getPath().substring(prefix.length());
        return Keywords.all().stream()
                .filter(k -> k.kind() == Keyword.Kind.MINIBOSS_ENDING && k.id().equals(title))
                .anyMatch(k ->
                        !config.keyword(k).enabled()
                                || BuiltInRegistries.ENTITY_TYPE.keySet().stream()
                                        .filter(k::worksOn)
                                        .allMatch(config::excludes));
    }
}
