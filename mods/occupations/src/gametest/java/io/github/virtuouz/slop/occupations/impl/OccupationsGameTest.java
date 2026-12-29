package io.github.virtuouz.slop.occupations.impl;

import static io.github.virtuouz.slop.occupations.impl.TestMobs.ANYBODY;
import static io.github.virtuouz.slop.occupations.impl.TestMobs.GRAVEDIGGER;
import static io.github.virtuouz.slop.occupations.impl.TestMobs.GUARD;
import static io.github.virtuouz.slop.occupations.impl.TestMobs.MARKSMAN;
import static io.github.virtuouz.slop.occupations.impl.TestMobs.MIDDLE;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.virtuouz.slop.core.api.config.ConfigReload;
import io.github.virtuouz.slop.core.api.mob.Mobs;
import io.github.virtuouz.slop.core.api.mob.Occupations;
import io.github.virtuouz.slop.occupations.SlopOccupations;
import io.github.virtuouz.slop.occupations.mixin.MobAccessor;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.structures.DesertPyramidPiece;

/** Who gets an occupation, with what, and that it stays. */
public final class OccupationsGameTest implements FabricGameTest {
    /** Everybody who can gets one. Only for what happens within this call. */
    private static void always(Runnable run) {
        settings(
                new OccupationConfig(
                        OccupationConfig.DEFAULT.version(),
                        true,
                        100,
                        true,
                        100,
                        100,
                        100,
                        4,
                        GearRules.DEFAULT,
                        Spawns.DEFAULT,
                        Mining.DEFAULT),
                run);
    }

    static void settings(OccupationConfig settings, Runnable run) {
        OccupationConfig before = SlopOccupations.CONFIG.get();
        try {
            SlopOccupations.CONFIG.save(settings);
            run.run();
        } finally {
            SlopOccupations.CONFIG.save(before);
        }
    }

    private static int skills(Mob mob) {
        MobAccessor goals = (MobAccessor) mob;
        return goals.slop_occupations$goals().getAvailableGoals().size()
                + goals.slop_occupations$targets().getAvailableGoals().size();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aFileAloneAddsAnOccupation(GameTestHelper helper) {
        always(() -> {
            Mob zombie = TestMobs.spawn(helper, EntityType.ZOMBIE, MobSpawnType.NATURAL, MIDDLE);
            helper.assertTrue(
                    Occupied.of(zombie).equals(Optional.of(GRAVEDIGGER)),
                    "A zombie should dig graves, but has " + Occupied.of(zombie));
            helper.assertTrue(
                    zombie.getMainHandItem().is(Items.IRON_SHOVEL),
                    "A gravedigger holds " + zombie.getMainHandItem());
            Mob ordinary = TestMobs.plain(helper, EntityType.ZOMBIE);
            helper.assertTrue(
                    skills(zombie) == skills(ordinary) + 1, "The skill of its file is missing");
            zombie.discard();
            ordinary.discard();
        });
        helper.assertTrue(
                OccupationFiles.get(TestMobs.test("broken")).isEmpty(),
                "A file with a mistake should be left out");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "occupation_odds")
    public void theOddsFollowHowAMobCame(GameTestHelper helper) {
        Mob mob = TestMobs.plain(helper, EntityType.PILLAGER);
        odds(helper, mob, MobSpawnType.NATURAL, 2);
        odds(helper, mob, MobSpawnType.STRUCTURE, 40);
        odds(helper, mob, MobSpawnType.PATROL, 35);
        odds(helper, mob, MobSpawnType.EVENT, 25);
        for (MobSpawnType reason :
                List.of(
                        MobSpawnType.SPAWNER,
                        MobSpawnType.TRIAL_SPAWNER,
                        MobSpawnType.SPAWN_EGG,
                        MobSpawnType.COMMAND,
                        MobSpawnType.MOB_SUMMONED,
                        MobSpawnType.CONVERSION)) {
            odds(helper, mob, reason, 0);
        }
        castle(helper, mob.blockPosition());
        odds(helper, mob, MobSpawnType.NATURAL, 40);
        mob.discard();
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void onlyEligibleNewMobsShareTheTierRoll(GameTestHelper helper) {
        // Growing up a chicken jockey leaves it riding, so it can't draw a tier.
        ServerLevel level = helper.getLevel();
        Zombie added = EntityType.ZOMBIE.create(level);
        added.moveTo(helper.absoluteVec(MIDDLE));
        added.finalizeSpawn(
                level,
                level.getCurrentDifficultyAt(added.blockPosition()),
                MobSpawnType.NATURAL,
                new Zombie.ZombieGroupData(false, false));
        var lineup = Occupations.lineup(added).orElseThrow();
        helper.assertTrue(lineup.tiered().get() == added, "Missing file changed the kind");
        added.discard();
        for (var reason :
                List.of(
                        MobSpawnType.EVENT,
                        MobSpawnType.COMMAND,
                        MobSpawnType.SPAWN_EGG,
                        MobSpawnType.CONVERSION,
                        MobSpawnType.MOB_SUMMONED)) {
            Mob mob = TestMobs.create(helper, EntityType.PILLAGER, reason, MIDDLE);
            helper.assertTrue(Occupations.lineup(mob).isEmpty(), "Changed " + reason);
            mob.discard();
        }
        Mob wild = TestMobs.create(helper, EntityType.PILLAGER, MobSpawnType.NATURAL, MIDDLE);
        for (boolean enabled : List.of(false, true)) {
            settings(
                    new OccupationConfig(
                            OccupationConfig.DEFAULT.version(),
                            enabled,
                            2,
                            !enabled,
                            40,
                            35,
                            25,
                            4,
                            GearRules.DEFAULT,
                            Spawns.DEFAULT,
                            Mining.DEFAULT),
                    () -> helper.assertTrue(Occupations.lineup(wild).isEmpty(), "Switch ignored"));
        }
        wild.setCustomName(Component.literal("watch"));
        helper.assertTrue(Occupations.lineup(wild).isEmpty(), "Named replacement");
        wild.discard();
        helper.succeed();
    }

    private static void odds(GameTestHelper helper, Mob mob, MobSpawnType reason, double percent) {
        RandomSource random = RandomSource.create(545);
        int all = 20_000;
        int happened = 0;
        for (int i = 0; i < all; i++) {
            happened += Chances.happens(helper.getLevel(), mob, reason, random) ? 1 : 0;
        }
        double is = 100.0 * happened / all;
        helper.assertTrue(
                percent == 0 ? happened == 0 : Math.abs(is - percent) < 1.2,
                reason + " has " + is + "% instead of " + percent);
    }

    /** A place of the tag, as the world generator leaves it behind. */
    private static void castle(GameTestHelper helper, BlockPos inside) {
        ServerLevel level = helper.getLevel();
        Structure structure =
                level.registryAccess()
                        .registryOrThrow(Registries.STRUCTURE)
                        .get(TestMobs.test("castle"));
        ChunkPos chunk = new ChunkPos(inside);
        DesertPyramidPiece piece =
                new DesertPyramidPiece(level.random, inside.getX() - 5, inside.getZ() - 5);
        piece.move(0, inside.getY() - 64 - 2, 0);
        level.getChunk(chunk.x, chunk.z)
                .setStartForStructure(
                        structure,
                        new StructureStart(
                                structure, chunk, 0, new PiecesContainer(List.of(piece))));
        level.getChunk(inside).addReferenceForStructure(structure, chunk.toLong());
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void someNeverHaveOne(GameTestHelper helper) {
        always(() -> {
            Mob baby = TestMobs.create(helper, EntityType.PIGLIN, MobSpawnType.NATURAL, MIDDLE);
            baby.setBaby(true);
            helper.getLevel().addFreshEntity(baby);
            helper.assertTrue(Occupied.of(baby).isEmpty(), "A baby has an occupation");
            helper.assertFalse(Occupied.give(baby, GUARD), "A baby was given an occupation");

            Mob dragon = EntityType.ENDER_DRAGON.create(helper.getLevel());
            helper.assertFalse(Occupied.give(dragon, ANYBODY), "A boss was given an occupation");

            Mob vindicator = TestMobs.plain(helper, EntityType.VINDICATOR);
            helper.assertFalse(
                    Occupied.give(vindicator, MARKSMAN), "Vindicators can't use a crossbow");
            helper.assertFalse(
                    Occupied.give(vindicator, TestMobs.test("nothing")), "There is no such file");

            Mob named = TestMobs.create(helper, EntityType.PILLAGER, MobSpawnType.PATROL, MIDDLE);
            named.setCustomName(Component.literal("Bob"));
            helper.getLevel().addFreshEntity(named);
            helper.assertTrue(Occupied.of(named).isEmpty(), "Chance chose a named mob");

            Mob chosen = TestMobs.create(helper, EntityType.PILLAGER, MobSpawnType.PATROL, MIDDLE);
            Occupied.give(chosen, ANYBODY);
            helper.getLevel().addFreshEntity(chosen);
            helper.assertTrue(
                    Occupied.of(chosen).equals(Optional.of(ANYBODY)),
                    "Chance replaced the occupation a mob was given");

            try {
                Mobs.provideTiers(mob -> true);
                Mob tiered =
                        TestMobs.spawn(helper, EntityType.PILLAGER, MobSpawnType.PATROL, MIDDLE);
                helper.assertTrue(Occupied.of(tiered).isEmpty(), "It has a tier and a trade");
                helper.assertFalse(Occupied.give(tiered, GUARD), "It was given a second trade");
                tiered.discard();
            } finally {
                Mobs.provideTiers(mob -> false);
            }
            List.of(baby, vindicator, named, chosen).forEach(Mob::discard);
        });
        settings(
                new OccupationConfig(
                        OccupationConfig.DEFAULT.version(),
                        false,
                        100,
                        true,
                        100,
                        100,
                        100,
                        4,
                        GearRules.DEFAULT,
                        Spawns.DEFAULT,
                        Mining.DEFAULT),
                () -> {
                    Mob mob =
                            TestMobs.spawn(
                                    helper, EntityType.PILLAGER, MobSpawnType.PATROL, MIDDLE);
                    helper.assertTrue(
                            Occupied.of(mob).isEmpty(), "Switched off, somebody still got one");
                    mob.discard();
                });
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aSavedMobKeepsItsGearAndSkills(GameTestHelper helper) {
        for (int i = 0; i < 10; i++) {
            Mob piglin = TestMobs.with(helper, EntityType.PIGLIN, GUARD);
            List<ItemStack> gear = gear(piglin);
            Mob loaded = TestMobs.reload(helper, piglin);
            helper.assertTrue(
                    Occupied.of(loaded).equals(Optional.of(GUARD)), "It forgot what it is");
            List<ItemStack> kept = gear(loaded);
            for (int slot = 0; slot < gear.size(); slot++) {
                helper.assertTrue(
                        ItemStack.matches(gear.get(slot), kept.get(slot)), "Its gear changed");
            }
            loaded.discard();
        }
        Mob pillager = TestMobs.with(helper, EntityType.PILLAGER, GUARD);
        int before = skills(pillager);
        // Twice, as skills must not pile up either.
        Mob loaded = TestMobs.reload(helper, TestMobs.reload(helper, pillager));
        helper.assertTrue(skills(loaded) == before, "Its skills changed: " + skills(loaded));
        loaded.discard();
        helper.succeed();
    }

    private static List<ItemStack> gear(Mob mob) {
        List<ItemStack> gear = new ArrayList<>();
        mob.getAllSlots().forEach(stack -> gear.add(stack.copy()));
        return gear;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void takingItAwayLeavesAnOrdinaryMob(GameTestHelper helper) {
        Mob mob = TestMobs.plain(helper, EntityType.PILLAGER);
        int ordinary = skills(mob);
        Occupied.give(mob, MARKSMAN);
        helper.assertTrue(skills(mob) == ordinary + 1, "It should shoot further and back off");
        Occupied.give(mob, GUARD);
        helper.assertTrue(skills(mob) == ordinary + 2, "It should fight and defend");
        // The switch and changed files count at once.
        var source = helper.getLevel().getServer().createCommandSourceStack();
        settings(
                new OccupationConfig(
                        OccupationConfig.DEFAULT.version(),
                        false,
                        0,
                        true,
                        0,
                        0,
                        0,
                        4,
                        GearRules.DEFAULT,
                        Spawns.DEFAULT,
                        Mining.DEFAULT),
                () -> {
                    ConfigReload.EVENT.invoker().reloaded(source);
                    helper.assertTrue(
                            skills(mob) == ordinary, "Switched off, it still has its skills");
                    helper.assertTrue(
                            Occupied.of(mob).isPresent(), "Switched off, it forgot what it is");
                });
        ConfigReload.EVENT.invoker().reloaded(source);
        helper.assertTrue(skills(mob) == ordinary + 2, "Its skills didn't come back");

        Occupied.take(mob);
        helper.assertTrue(skills(mob) == ordinary, "Something of the skills was left");
        helper.assertTrue(Occupied.of(mob).isEmpty(), "It still has its occupation");
        helper.assertTrue(
                Occupied.of(TestMobs.reload(helper, mob)).isEmpty(), "It came back with the save");
        helper.killAllEntitiesOfClass(Pillager.class);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theKitFitsTheOccupationAndTheMob(GameTestHelper helper) {
        int armored = 0;
        int illagers = 0;
        for (int i = 0; i < 40; i++) {
            Mob piglin = TestMobs.with(helper, EntityType.PIGLIN, GUARD);
            ItemStack weapon = piglin.getMainHandItem();
            helper.assertTrue(
                    weapon.is(ItemTags.SWORDS) || weapon.is(ItemTags.AXES),
                    "A guard holds " + weapon);
            armored += piglin.getItemBySlot(EquipmentSlot.CHEST).isEmpty() ? 0 : 1;

            Mob pillager = TestMobs.with(helper, EntityType.PILLAGER, GUARD);
            helper.assertFalse(pillager.getMainHandItem().isEmpty(), "A guard without a weapon");
            illagers += pillager.getItemBySlot(EquipmentSlot.CHEST).isEmpty() ? 0 : 1;
            Mob marksman = TestMobs.with(helper, EntityType.PIGLIN, MARKSMAN);
            helper.assertTrue(marksman.getMainHandItem().is(Items.CROSSBOW), "No crossbow");
            List.of(piglin, pillager, marksman).forEach(Mob::discard);
        }
        helper.assertTrue(armored > 10, "Only " + armored + " of 40 piglins have a chestplate");
        helper.assertTrue(illagers > 10, "Only " + illagers + " of 40 pillagers have one");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void whoCantShowArmorGetsNone(GameTestHelper helper) {
        for (int i = 0; i < 20; i++) {
            Mob zombie = TestMobs.with(helper, EntityType.HUSK, TestMobs.GRAVEDIGGER);
            helper.assertTrue(
                    zombie.getItemBySlot(EquipmentSlot.HEAD).isEmpty(), "It wears a helmet");
            zombie.discard();
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void nothingAPlayerOwnedIsLost(GameTestHelper helper) {
        Mob piglin = TestMobs.plain(helper, EntityType.PIGLIN);
        ItemStack found = new ItemStack(Items.TRIDENT);
        helper.assertFalse(piglin.equipItemIfPossible(found).isEmpty(), "It should pick it up");
        Occupied.give(piglin, GUARD);
        List<ItemEntity> dropped =
                helper.getLevel()
                        .getEntitiesOfClass(
                                ItemEntity.class,
                                piglin.getBoundingBox().inflate(2),
                                item -> item.getItem().is(Items.TRIDENT));
        helper.assertTrue(dropped.size() == 1, "The player's trident is gone");
        dropped.getFirst().discard();
        helper.assertTrue(
                ((MobAccessor) piglin).slop_occupations$dropChance(EquipmentSlot.MAINHAND) < 0.1,
                "The drawn weapon always drops");
        piglin.discard();
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void othersGiveAskAndHear(GameTestHelper helper) {
        List<String> heard = new ArrayList<>();
        Mob mob = TestMobs.plain(helper, EntityType.PILLAGER);
        Occupations.CHANGED.register((who, before, now) -> {
            if (who == mob) {
                heard.add(name(before) + ">" + name(now));
            }
        });
        helper.assertTrue(Occupations.of(mob).isEmpty(), "Nobody gave it one yet");
        helper.assertTrue(Occupations.give(mob, GUARD), "It should become a guard");
        helper.assertTrue(Occupations.give(mob, GUARD), "It already is one");
        helper.assertTrue(Occupations.give(mob, MARKSMAN), "It should become a marksman");
        helper.assertFalse(Occupations.give(mob, GRAVEDIGGER), "Pillagers dig no graves");
        helper.assertTrue(Occupations.of(mob).equals(Optional.of(MARKSMAN)), "It should be one");
        Occupied.take(mob);
        helper.assertTrue(
                heard.equals(List.of("none>guard", "guard>marksman", "marksman>none")),
                "Heard " + heard);
        mob.discard();
        helper.succeed();
    }

    private static String name(Optional<ResourceLocation> id) {
        return id.map(ResourceLocation::getPath).orElse("none");
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void commandsWork(GameTestHelper helper) throws CommandSyntaxException {
        Mob mob = TestMobs.plain(helper, EntityType.PILLAGER);
        String who = mob.getStringUUID();
        helper.assertTrue(run(helper, "show " + who) == 0, "It has one already");
        helper.assertTrue(run(helper, "give " + who + " slop_occupations:guard") == 1, "give");
        helper.assertTrue(run(helper, "show " + who) == 1, "It should have one");
        helper.assertTrue(run(helper, "take " + who) == 1, "take");
        helper.assertTrue(Occupied.of(mob).isEmpty(), "It should be ordinary again");
        try {
            run(helper, "give " + who + " slop_occupations_test:gravedigger");
            helper.fail("A pillager was made a gravedigger");
        } catch (CommandSyntaxException expected) {
            helper.assertTrue(
                    expected.getMessage().contains("isn't for"), "Says " + expected.getMessage());
        }
        mob.discard();
        run(helper, "spawn minecraft:piglin slop_occupations:marksman");
        List<Mob> there =
                helper.getLevel()
                        .getEntitiesOfClass(
                                Mob.class,
                                mob.getBoundingBox().inflate(2),
                                found -> Occupied.of(found).equals(Optional.of(MARKSMAN)));
        helper.assertTrue(there.size() == 1, there.size() + " marksmen instead of one");
        there.forEach(Mob::discard);
        helper.succeed();
    }

    private static int run(GameTestHelper helper, String command) throws CommandSyntaxException {
        var server = helper.getLevel().getServer();
        return server.getCommands()
                .getDispatcher()
                .execute(
                        "slop_occupation " + command,
                        server.createCommandSourceStack()
                                .withLevel(helper.getLevel())
                                .withPosition(helper.absoluteVec(MIDDLE))
                                .withSuppressedOutput());
    }
}
