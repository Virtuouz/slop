package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.POS;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.near;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.spawn;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.virtuouz.slop.core.api.event.EventActions;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.config.AffixConfig;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.AffixRoller;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.MobAffixes;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class MobAffixesGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void swarmLeaderKeepsItsPowersOnRecall(GameTestHelper helper) {
        for (int i = 0; i < 2; i++) {
            Mob mob = EntityType.VINDICATOR.create(helper.getLevel());
            helper.assertTrue(
                    EventActions.promote(SlopMobAffixes.id("netherite"), mob), "No leader");
            AffixedMobs.onFirstSpawn(mob);
            var powers = AffixedMobs.get(mob);
            same(helper, Tier.NETHERITE, powers.tier(), "rank");
            same(
                    helper,
                    List.of(Keywords.TITANIC, Keywords.SHIELDBREAKER),
                    powers.keywords(),
                    "powers");
            helper.assertTrue(powers.summoned(), "Leader can grant another boss reward");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void savedMobKeepsEverything(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Mob mob =
                spawn(
                        helper,
                        EntityType.ZOMBIE,
                        Tier.NETHERITE,
                        Keywords.ANCIENT,
                        Keywords.GRAVELORD,
                        Keywords.SWIFT);
        mob.setHealth(200);
        MobAffixes before = AffixedMobs.get(mob);
        CompoundTag saved = new CompoundTag();
        helper.assertTrue(mob.save(saved), "mob should save");
        mob.discard();

        Mob loaded = (Mob) EntityType.loadEntityRecursive(saved, level, entity -> entity);
        level.addWithUUID(loaded);
        same(helper, before, AffixedMobs.get(loaded), "affixes");
        same(
                helper,
                "Ancient Swift Zombie, the Charnel Titan",
                loaded.getCustomName().getString(),
                "name");
        near(helper, 900, loaded.getMaxHealth(), "max health");
        near(helper, 200, loaded.getHealth(), "health");
        near(helper, 30, loaded.getAttributeValue(Attributes.ATTACK_DAMAGE), "damage");
        near(helper, 16, loaded.getAttributeValue(Attributes.ARMOR), "armor");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void mobsRollOnceAndOnlyWhenHostile(GameTestHelper helper) {
        int withKeywords = 0;
        for (int i = 0; i < 200; i++) {
            Mob zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, POS);
            MobAffixes affixes = AffixedMobs.get(zombie);
            withKeywords += affixes.keywords().isEmpty() ? 0 : 1;
            AffixedMobs.onFirstSpawn(zombie);
            same(helper, affixes, AffixedMobs.get(zombie), "second roll");
            zombie.discard();

            Mob cow = helper.spawnWithNoFreeWill(EntityType.COW, POS);
            same(helper, MobAffixes.NONE, AffixedMobs.get(cow), "cow");
            cow.discard();
        }
        // 28% on average. Outside this range is less likely than one in a million.
        helper.assertTrue(withKeywords > 25 && withKeywords < 100, "rolled " + withKeywords);
        for (EntityType<? extends Mob> boss :
                List.of(EntityType.WARDEN, EntityType.WITHER, EntityType.ELDER_GUARDIAN)) {
            helper.assertFalse(
                    AffixedMobs.isEligible(boss.create(helper.getLevel())), boss + " is a boss");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void tierChangesStats(GameTestHelper helper) {
        Mob zombie = spawn(helper, EntityType.ZOMBIE, Tier.GOLD, Keywords.SWIFT, Keywords.MOLTEN);
        near(helper, 20 * 1.35, zombie.getHealth(), "health");
        near(helper, 3 * 1.2, zombie.getAttributeValue(Attributes.ATTACK_DAMAGE), "damage");

        Mob target = helper.spawnWithNoFreeWill(EntityType.COW, POS);
        DamageSource magic = helper.getLevel().damageSources().indirectMagic(zombie, zombie);
        target.hurt(magic, 5);
        near(helper, 10 - 5, target.getHealth(), "Gold raises only melee damage");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void minibossesDontBurnInDaylight(GameTestHelper helper) {
        // The time runs on from test to test, so it could be night by now.
        helper.setDayTime(6000);
        Mob boss = spawn(helper, EntityType.ZOMBIE, Tier.NETHERITE);
        // The sun sets one alight only by chance, and now and then misses one for all this time.
        List<Mob> plain = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            plain.add(spawn(helper, EntityType.ZOMBIE, Tier.NONE));
        }
        helper.runAtTickTime(
                95,
                () -> {
                    // Only means something if it is day, which the plain zombies show.
                    helper.assertTrue(
                            plain.stream().anyMatch(Mob::isOnFire), "normal zombies should burn");
                    helper.assertFalse(boss.isOnFire(), "a miniboss shouldn't");
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void mobWithoutATierHasNothingOnIt(GameTestHelper helper) {
        Mob zombie = spawn(helper, EntityType.ZOMBIE, Tier.NONE);
        same(helper, MobAffixes.NONE, AffixedMobs.get(zombie), "affixes");
        helper.assertFalse(zombie.hasCustomName(), "no name");
        near(helper, 20, zombie.getMaxHealth(), "health");
        near(helper, 3, zombie.getAttributeValue(Attributes.ATTACK_DAMAGE), "damage");
        helper.assertTrue(
                zombie.getAttribute(Attributes.MAX_HEALTH).getModifiers().stream()
                        .noneMatch(m -> m.id().getNamespace().equals(SlopMobAffixes.MOD_ID)),
                "no bonus from the mod");

        // Converting keeps the name it had, as it would without the mod.
        zombie.setCustomName(Component.literal("Bob"));
        Mob drowned = zombie.convertTo(EntityType.DROWNED, true);
        same(helper, "Bob", drowned.getCustomName().getString(), "name after converting");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void leatherHasOneKeywordAndAForm(GameTestHelper helper) {
        AffixRoller roller = new AffixRoller(AffixConfig.DEFAULT, helper.getLevel().getRandom());
        Mob zombie = EntityType.ZOMBIE.create(helper.getLevel());
        List<Keyword> keywords =
                roller.rollKeywords(Tier.LEATHER, AffixedMobs.typeOf(zombie), false);
        same(helper, 1, keywords.size(), "keywords");
        AffixedMobs.assign(zombie, Tier.LEATHER, List.of(), false);
        same(helper, "Barrow Zombie", zombie.getCustomName().getString(), "name");
        near(helper, 20 * 1.15, zombie.getMaxHealth(), "health");
        Mob husk = spawn(helper, EntityType.HUSK, Tier.LEATHER, Keywords.SWIFT);
        same(helper, "Swift Husk", husk.getCustomName().getString(), "name without a form");
        helper.succeed();
    }

    /** A Diamond mob of 0.1.0 had four keywords and 2.5 times the health. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void mobsFromAnOlderVersionKeepWhatTheyHad(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Mob mob =
                spawn(
                        helper,
                        EntityType.ZOMBIE,
                        Tier.DIAMOND,
                        Keywords.SWIFT,
                        Keywords.MOLTEN,
                        Keywords.BLINKING,
                        Keywords.HORDE);
        AttributeInstance health = mob.getAttribute(Attributes.MAX_HEALTH);
        health.addOrReplacePermanentModifier(
                new AttributeModifier(
                        SlopMobAffixes.id("tier"), 1.5, Operation.ADD_MULTIPLIED_TOTAL));
        mob.setCustomName(Component.literal("Swift Molten Zombie of Blinking and the Horde"));
        MobAffixes before = AffixedMobs.get(mob);
        Mob loaded = reload(helper, mob);
        same(helper, before, AffixedMobs.get(loaded), "affixes");
        near(helper, 50, loaded.getMaxHealth(), "health");
        same(
                helper,
                "Swift Molten Zombie of Blinking and the Horde",
                loaded.getCustomName().getString(),
                "name");
        level.getEntity(loaded.getUUID()).discard();
        helper.succeed();
    }

    /** Bosses show their new title, also those saved before it changed. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void savedBossesGetTheirNewTitle(GameTestHelper helper) {
        Mob mob =
                spawn(
                        helper,
                        EntityType.ZOMBIE,
                        Tier.NETHER_STAR,
                        Keywords.ANCIENT,
                        Keywords.GRAVELORD);
        same(
                helper,
                "Ancient Zombie, the Grave of Nations",
                mob.getCustomName().getString(),
                "name");
        mob.setCustomName(Component.literal("Ancient Zombie, the Gravelord"));
        Mob loaded = reload(helper, mob);
        same(
                helper,
                "Ancient Zombie, the Grave of Nations",
                loaded.getCustomName().getString(),
                "name after loading");
        loaded.discard();
        helper.succeed();
    }

    private static Mob reload(GameTestHelper helper, Mob mob) {
        ServerLevel level = helper.getLevel();
        CompoundTag saved = new CompoundTag();
        helper.assertTrue(mob.save(saved), "mob should save");
        mob.discard();
        Mob loaded = (Mob) EntityType.loadEntityRecursive(saved, level, entity -> entity);
        level.addWithUUID(loaded);
        return loaded;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void nameTagBecomesTheBaseName(GameTestHelper helper) {
        Mob zombie = spawn(helper, EntityType.ZOMBIE, Tier.LEATHER, Keywords.SWIFT);
        ItemStack tag = new ItemStack(Items.NAME_TAG);
        tag.set(DataComponents.CUSTOM_NAME, Component.literal("Bob"));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        tag.interactLivingEntity(player, zombie, InteractionHand.MAIN_HAND);
        same(helper, "Swift Bob", zombie.getCustomName().getString(), "name");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void conversionDropsSpecificKeywords(GameTestHelper helper) {
        Mob zombie =
                spawn(
                        helper,
                        EntityType.ZOMBIE,
                        Tier.NETHERITE,
                        Keywords.ANCIENT,
                        Keywords.GRAVELORD,
                        Keywords.HORDE,
                        Keywords.SWIFT);
        Mob drowned = zombie.convertTo(EntityType.DROWNED, true);
        MobAffixes affixes = AffixedMobs.get(drowned);
        same(helper, Tier.NETHERITE, affixes.tier(), "tier");
        helper.assertTrue(
                affixes.has(Keywords.ANCIENT) && affixes.has(Keywords.SWIFT), "kept universal");
        helper.assertTrue(
                affixes.keywords().stream().noneMatch(Keyword::isSpecific), "dropped specific");
        same(helper, 3, affixes.keywords().size(), "keywords, with a new ending");
        near(helper, 900, drowned.getHealth(), "health");

        Mob plain = spawn(helper, EntityType.ZOMBIE_VILLAGER, Tier.LEATHER, Keywords.SWIFT);
        Mob cured = plain.convertTo(EntityType.VILLAGER, false);
        same(helper, MobAffixes.NONE, AffixedMobs.get(cured), "cured villager");
        helper.assertFalse(cured.hasCustomName(), "cured villager should lose the name");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void slimePiecesRollForThemselves(GameTestHelper helper) {
        Slime slime = EntityType.SLIME.create(helper.getLevel());
        slime.setSize(4, true);
        Vec3 pos = Vec3.atBottomCenterOf(helper.absolutePos(POS));
        slime.moveTo(pos.x, pos.y, pos.z, 0, 0);
        AffixedMobs.assign(slime, Tier.NETHERITE, List.of(Keywords.ANCIENT), false);
        helper.getLevel().addFreshEntity(slime);
        near(helper, 900, slime.getMaxHealth(), "health");
        slime.setHealth(0);
        slime.remove(Entity.RemovalReason.KILLED);
        List<Slime> pieces =
                helper.getLevel()
                        .getEntitiesOfClass(Slime.class, slime.getBoundingBox().inflate(4));
        helper.assertTrue(pieces.size() >= 2, "should split");
        for (Slime piece : pieces) {
            MobAffixes affixes = AffixedMobs.get(piece);
            helper.assertTrue(affixes.summoned(), "pieces are marked");
            helper.assertFalse(affixes.tier().isMiniboss(), "pieces are never minibosses");
            helper.assertFalse(affixes.has(Keywords.ANCIENT), "pieces don't inherit");
            same(helper, affixes.tier() != Tier.NONE, piece.hasCustomName(), "has a name");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void commandsWork(GameTestHelper helper) throws CommandSyntaxException {
        ServerLevel level = helper.getLevel();
        var server = level.getServer();
        var source =
                server.createCommandSourceStack()
                        .withLevel(level)
                        .withPosition(Vec3.atBottomCenterOf(helper.absolutePos(POS)));
        var dispatcher = server.getCommands().getDispatcher();
        dispatcher.execute("affix spawn minecraft:skeleton hexed swift iron", source);
        Mob skeleton =
                level.getEntitiesOfClass(
                                Mob.class,
                                new AABB(helper.absolutePos(POS)).inflate(2),
                                m -> m.getType() == EntityType.SKELETON)
                        .getFirst();
        same(helper, Tier.IRON, AffixedMobs.get(skeleton).tier(), "tier");
        same(helper, "Hexed Swift Runebound Adept", skeleton.getCustomName().getString(), "name");

        for (String wrong :
                List.of("affix spawn cow swift", "affix spawn zombie hexed", "affix inspect")) {
            boolean refused = false;
            try {
                dispatcher.execute(wrong, source);
            } catch (CommandSyntaxException e) {
                refused = true;
            }
            helper.assertTrue(refused, wrong + " should be refused");
        }
        same(helper, 1, dispatcher.execute("affix reload", source), "reload");
        var player = source.withPermission(0);
        var affix = dispatcher.getRoot().getChild("affix");
        for (String name : List.of("spawn", "inspect", "reload")) {
            helper.assertFalse(affix.getChild(name).canUse(player), name + " is for operators");
        }
        helper.assertTrue(affix.getChild("log").canUse(player), "log is for everyone");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void everyKeywordDoesSomething(GameTestHelper helper) {
        for (Keyword keyword : Keywords.all()) {
            helper.assertTrue(Behaviors.isImplemented(keyword), keyword.id() + " does nothing");
        }
        helper.succeed();
    }

    /** Includes mobs from other mods when any are installed. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void everyHostileMobCanHaveEveryTier(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        AffixRoller roller = new AffixRoller(AffixConfig.DEFAULT, level.getRandom());
        List<Mob> mobs = new ArrayList<>();
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            for (Tier tier : List.of(Tier.DIAMOND, Tier.NETHER_STAR)) {
                if (!(type.create(level) instanceof Mob mob) || !AffixedMobs.isEligible(mob)) {
                    continue;
                }
                // Apart from each other and from other tests.
                BlockPos pos = helper.absolutePos(POS).above(120 + mobs.size() % 8 * 8);
                mob.moveTo(pos.getX(), pos.getY(), pos.getZ(), 0, 0);
                mob.setNoAi(true);
                mob.setNoGravity(true);
                mob.setPersistenceRequired();
                AffixedMobs.assign(
                        mob,
                        tier,
                        roller.rollKeywords(tier, AffixedMobs.typeOf(mob), false),
                        false);
                helper.assertTrue(mob.getHealth() > 0, type + " has no health");
                level.addFreshEntity(mob);
                mobs.add(mob);
            }
        }
        SlopMobAffixes.LOGGER.info("Testing {} mobs of every hostile type", mobs.size());
        helper.runAtTickTime(
                100,
                () -> {
                    mobs.forEach(Mob::discard);
                    helper.succeed();
                });
    }
}
