package io.github.virtuouz.slop.occupations.impl;

import io.github.virtuouz.slop.core.api.mob.Mobs;
import io.github.virtuouz.slop.core.api.mob.Occupations;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.occupations.SlopOccupations;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.PatrollingMonster;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.structures.DesertPyramidPiece;

/** Count the actual entities that entered the level, including their captains. */
final class Patrols {
    private Patrols() {}

    static void count(GameTestHelper helper) {
        var level = helper.getLevel();
        var blocked = EntityType.PILLAGER.create(level);
        blocked.moveTo(helper.absoluteVec(new net.minecraft.world.phys.Vec3(1, 2, 6)));
        blocked.finalizeSpawn(
                level,
                level.getCurrentDifficultyAt(blocked.blockPosition()),
                MobSpawnType.NATURAL,
                null);
        // A leather roll, but the player occupies the spot.
        blocked.getRandom().setSeed(4096);
        helper.assertTrue(
                level.addFreshEntity(blocked)
                        && level.getEntity(blocked.getUUID()) == blocked
                        && Occupations.of(blocked).isPresent(),
                "Evoker in a blocked spot");
        blocked.discard();
        var seeds = RandomSource.create(551);
        var origin = helper.absolutePos(new BlockPos(2, 2, 2));
        int evokers = 0, guards = 0, marksmen = 0;
        for (int group = 0; group < 200; group++) {
            List<Mob> members = new ArrayList<>();
            int casters = 0, archers = 0, melee = 0;
            for (int slot = 0; slot < 4; slot++) {
                Mob mob =
                        spawn(
                                helper,
                                origin.offset(slot, 0, 0),
                                MobSpawnType.PATROL,
                                slot == 0,
                                seeds);
                members.add(mob);
                if (slot == 0) {
                    helper.assertTrue(
                            mob.getType() == EntityType.PILLAGER
                                    && ((PatrollingMonster) mob).isPatrolLeader()
                                    && !mob.getItemBySlot(EquipmentSlot.HEAD).isEmpty(),
                            "Lost captain");
                } else if (mob.getType() == EntityType.EVOKER) {
                    helper.assertTrue(((PatrollingMonster) mob).hasPatrolTarget(), "Lost target");
                    casters++;
                } else if (Occupations.of(mob).isPresent()) {
                    if (Occupations.of(mob).orElseThrow().equals(SlopOccupations.id("guard")))
                        melee++;
                    if (Occupations.of(mob).orElseThrow().equals(SlopOccupations.id("marksman")))
                        archers++;
                }
            }
            helper.assertTrue(casters <= 1 && Math.abs(archers - melee) <= 1, "Unmixed patrol");
            helper.assertTrue(
                    level.getEntitiesOfClass(
                                            PatrollingMonster.class,
                                            members.getFirst().getBoundingBox().inflate(5))
                                    .size()
                            == 4,
                    "Patrol grew");
            evokers += casters;
            marksmen += archers;
            guards += melee;
            members.forEach(Mob::discard);
        }
        SlopOccupations.LOGGER.info("patrol551 {} {} {}", evokers, guards, marksmen);
        helper.assertTrue(
                evokers > 75 && evokers < 145 && guards > 20 && marksmen > 20, "Unexpected patrol");
        // Give the outpost start bounds around the test, without generating terrain.
        var structure =
                level.registryAccess()
                        .registryOrThrow(Registries.STRUCTURE)
                        .getOrThrow(BuiltinStructures.PILLAGER_OUTPOST);
        ChunkPos chunk = new ChunkPos(origin);
        var piece = new DesertPyramidPiece(seeds, origin.getX() - 5, origin.getZ() - 5);
        piece.move(0, origin.getY() - 66, 0);
        level.getChunk(origin)
                .setStartForStructure(
                        structure,
                        new StructureStart(
                                structure, chunk, 0, new PiecesContainer(List.of(piece))));
        level.getChunk(origin).addReferenceForStructure(structure, chunk.toLong());
        helper.assertTrue(
                level.structureManager().getStructureAt(origin, structure).isValid(),
                "Missing outpost");
        evokers = 0;
        guards = 0;
        marksmen = 0;
        int trades = 0;
        for (int i = 0; i < 200; i++) {
            Mob mob = spawn(helper, origin, MobSpawnType.NATURAL, false, seeds);
            helper.assertTrue(
                    level.getEntitiesOfClass(
                                            PatrollingMonster.class,
                                            mob.getBoundingBox().inflate(2))
                                    .size()
                            == 1,
                    "Extra outpost mob");
            if (mob.getType() == EntityType.EVOKER) {
                if (evokers++ == 0) {
                    var saved = mob.saveWithoutId(new CompoundTag());
                    mob.discard();
                    var restored = EntityType.EVOKER.create(level);
                    restored.load(saved);
                    helper.assertTrue(
                            AffixedMobs.substitute(restored) && level.addFreshEntity(restored),
                            "Replacement lost on reload");
                    restored.die(level.damageSources().generic());
                    restored.discard();
                    helper.assertFalse(
                            level
                                    .getEntitiesOfClass(
                                            ItemEntity.class, mob.getBoundingBox().inflate(3))
                                    .stream()
                                    .anyMatch(e -> e.getItem().is(Items.TOTEM_OF_UNDYING)),
                            "Extra totem");
                }
            } else if (Occupations.of(mob).isPresent()) {
                if (Occupations.of(mob).orElseThrow().equals(SlopOccupations.id("guard"))) guards++;
                else if (Occupations.of(mob).orElseThrow().equals(SlopOccupations.id("marksman")))
                    marksmen++;
                trades++;
            }
            mob.discard();
        }
        SlopOccupations.LOGGER.info("outpost551 {} {} {}", evokers, guards, marksmen);
        helper.assertTrue(
                evokers > 10
                        && evokers < 65
                        && guards > 0
                        && marksmen > 0
                        && trades >= 48
                        && trades <= 84,
                "Unexpected outpost");
        var regular = EntityType.EVOKER.create(level);
        regular.moveTo(origin, 0, 0);
        regular.getRandom().setSeed(5189);
        helper.assertTrue(level.addFreshEntity(regular), "Missing ordinary evoker");
        regular.die(level.damageSources().generic());
        helper.assertTrue(
                level
                        .getEntitiesOfClass(ItemEntity.class, regular.getBoundingBox().inflate(3))
                        .stream()
                        .anyMatch(e -> e.getItem().is(Items.TOTEM_OF_UNDYING)),
                "Ordinary evoker lost its totem");
        regular.discard();
        Mob resident = spawn(helper, origin, MobSpawnType.STRUCTURE, false, seeds);
        resident.discard();
        level.getChunk(origin).getReferencesForStructure(structure).remove(chunk.toLong());
        level.getChunk(origin).setStartForStructure(structure, StructureStart.INVALID_START);
    }

    private static Mob spawn(
            GameTestHelper helper,
            BlockPos pos,
            MobSpawnType reason,
            boolean captain,
            RandomSource seeds) {
        var level = helper.getLevel();
        var original = EntityType.PILLAGER.create(level);
        original.moveTo(pos, 0, 0);
        original.getRandom().setSeed(seeds.nextLong());
        if (captain) original.setPatrolLeader(true);
        if (reason == MobSpawnType.PATROL) original.setPatrolTarget(pos.offset(100, 0, 0));
        if (reason == MobSpawnType.STRUCTURE) original.setPersistenceRequired();
        original.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), reason, null);
        original.getRandom().setSeed(seeds.nextLong());
        helper.assertTrue(level.addFreshEntity(original), "No spawn");
        var result = (Mob) level.getEntity(original.getUUID());
        helper.assertTrue(
                result.position().equals(original.position())
                        && result.isPersistenceRequired() == original.isPersistenceRequired(),
                "Lost position or persistence");
        helper.assertTrue(
                (result.getType() == EntityType.EVOKER) == Mobs.hasTier(result),
                "Wrong tier holder");
        helper.assertFalse(Mobs.hasTier(result) && Occupations.of(result).isPresent(), "Both");
        return result;
    }
}
