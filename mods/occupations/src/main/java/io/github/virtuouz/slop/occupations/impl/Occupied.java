package io.github.virtuouz.slop.occupations.impl;

import io.github.virtuouz.slop.core.api.combat.Called;
import io.github.virtuouz.slop.core.api.config.ConfigReload;
import io.github.virtuouz.slop.core.api.mob.Mobs;
import io.github.virtuouz.slop.core.api.mob.Occupations;
import io.github.virtuouz.slop.occupations.SlopOccupations;
import io.github.virtuouz.slop.occupations.skill.Alarm;
import io.github.virtuouz.slop.occupations.skill.Skill;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalEntityTypeTags;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;

/** The mobs with an occupation: gives it, keeps it and takes it away. */
public final class Occupied {
    /**
     * Only its name is saved, so a changed file counts for old mobs too. Players' games are told,
     * to show it.
     */
    private static final AttachmentType<ResourceLocation> OCCUPATION =
            AttachmentRegistry.create(
                    SlopOccupations.id("occupation"),
                    builder ->
                            builder.persistent(ResourceLocation.CODEC)
                                    .syncWith(
                                            ResourceLocation.STREAM_CODEC,
                                            AttachmentSyncPredicate.all()));

    /** What ends each skill a mob in the world is using. */
    private static final AttachmentType<List<Runnable>> RUNNING =
            AttachmentRegistry.create(SlopOccupations.id("running"));

    private Occupied() {}

    public static void register() {
        Occupations.provide(
                new Occupations.Provider() {
                    @Override
                    public Optional<Occupations.Lineup> lineup(Mob mob) {
                        return Ranks.lineup(mob);
                    }

                    @Override
                    public boolean give(Mob mob, ResourceLocation occupation) {
                        return Occupied.give(mob, occupation);
                    }

                    @Override
                    public boolean active(Mob mob) {
                        return Occupied.active(mob).isPresent();
                    }

                    @Override
                    public Optional<ResourceLocation> of(Mob mob) {
                        return Occupied.of(mob);
                    }
                });
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof Mob mob) {
                start(mob);
            }
        });
        ServerLivingEntityEvents.MOB_CONVERSION.register(
                (previous, converted, keepEquipment) -> convert(previous, converted));
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register(
                (server, resources, success) -> restart(server));
        ConfigReload.EVENT.register(source -> restart(source.getServer()));
    }

    public static Optional<ResourceLocation> of(Mob mob) {
        return Optional.ofNullable(mob.getAttached(OCCUPATION));
    }

    /** Whether nothing but its kind keeps this mob from having an occupation. */
    static boolean mayHaveOne(Mob mob) {
        return !mob.isBaby()
                && !mob.getType().is(ConventionalEntityTypeTags.BOSSES)
                && !Called.is(mob)
                && !Mobs.hasTier(mob);
    }

    /** Returns whether the mob has it now. */
    static boolean give(Mob mob, ResourceLocation id) {
        Optional<Occupation> occupation = OccupationFiles.get(id);
        if (!SlopOccupations.CONFIG.get().enabled()
                || !(mob.level() instanceof ServerLevel level)
                || occupation.isEmpty()
                || !occupation.get().suits(mob)
                || !mayHaveOne(mob)) {
            return false;
        }
        if (!id.equals(mob.getAttached(OCCUPATION))) {
            Kits.equip(level, mob, occupation.get());
            change(mob, Optional.of(id));
        }
        return true;
    }

    /** Makes it an ordinary mob again. It keeps its gear. */
    static void take(Mob mob) {
        if (mob.hasAttached(OCCUPATION)) {
            change(mob, Optional.empty());
        }
    }

    /** Its gear has already moved to the new mob, or was left behind on purpose. */
    private static void convert(Mob previous, Mob converted) {
        Optional<ResourceLocation> had = of(previous);
        if (had.flatMap(OccupationFiles::get).filter(o -> o.suits(converted)).isPresent()) {
            converted.setAttached(OCCUPATION, had.get());
        } else if (had.isPresent()) {
            Occupations.CHANGED.invoker().changed(converted, had, Optional.empty());
        }
    }

    private static void change(Mob mob, Optional<ResourceLocation> now) {
        Optional<ResourceLocation> before = of(mob);
        Alarm.forget(mob);
        mob.setAttached(OCCUPATION, now.orElse(null));
        if (mob.level() instanceof ServerLevel level && level.getEntity(mob.getId()) == mob) {
            start(mob);
        }
        Occupations.CHANGED.invoker().changed(mob, before, now);
    }

    /** Ends the skills it has and starts those of its occupation, if there are any. */
    private static void start(Mob mob) {
        List<Runnable> running = mob.removeAttached(RUNNING);
        if (running != null) {
            running.forEach(Runnable::run);
        }
        active(mob)
                .ifPresent(occupation ->
                        mob.setAttached(
                                RUNNING,
                                occupation.skills().stream()
                                        .map(skill -> skill.start(mob))
                                        .toList()));
    }

    private static void restart(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            level.getAllEntities()
                    .forEach(entity -> {
                        if (entity instanceof Mob mob && mob.hasAttached(OCCUPATION)) {
                            start(mob);
                        }
                    });
        }
    }

    /** What a mob acts on now: nothing if its file is gone or the mod is switched off. */
    private static Optional<Occupation> active(Mob mob) {
        ResourceLocation id = mob.getAttached(OCCUPATION);
        return id == null || !SlopOccupations.CONFIG.get().enabled()
                ? Optional.empty()
                : OccupationFiles.get(id);
    }

    /** Live data, even if a command has re-read the mob's NBT. */
    public static boolean hasSkill(Mob mob, Skill.Type type) {
        return active(mob).stream()
                .flatMap(o -> o.skills().stream())
                .anyMatch(skill -> skill.type() == type);
    }

    /** Whether a mob would trade the weapon of its occupation for something else. */
    public static boolean wouldGiveUpWeapon(Mob mob, ItemStack found, ItemStack current) {
        Optional<Occupation> occupation = active(mob);
        List<ResourceLocation> kinds =
                occupation.map(o -> o.kit().get(EquipmentSlot.MAINHAND)).orElse(List.of());
        if (Kits.fits(current, kinds)) {
            return !Kits.fits(found, kinds);
        }
        // What belongs to no kind is its signature, if it has one there.
        return !current.isEmpty()
                && occupation
                        .flatMap(Occupation::signature)
                        .filter(own -> own.slot() == EquipmentSlot.MAINHAND)
                        .isPresent();
    }
}
