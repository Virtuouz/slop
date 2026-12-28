package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.near;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.spawn;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.behavior.TestAbilities;
import io.github.virtuouz.slop.mobaffixes.command.AffixCommand;
import io.github.virtuouz.slop.mobaffixes.config.AffixConfig;
import io.github.virtuouz.slop.mobaffixes.config.KeywordSettings;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.AffixRequest;
import io.github.virtuouz.slop.mobaffixes.mob.AffixRoller;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The engine of the lesser abilities, tried with abilities that only tests have. */
public final class AbilityGameTest implements FabricGameTest {
    static {
        TestAbilities.register();
    }

    private static final ResourceLocation ENDERMITE =
            ResourceLocation.withDefaultNamespace("endermite");
    private static final ResourceLocation HUSK = ResourceLocation.withDefaultNamespace("husk");
    private static final int ROLLS = 500;

    private static Keyword keyword(String id) {
        return Keywords.get(id).orElseThrow();
    }

    private static List<String> abilities(List<Keyword> keywords) {
        return keywords.stream()
                .filter(k -> k.kind() == Keyword.Kind.ABILITY)
                .map(Keyword::id)
                .toList();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void eachTierRollsItsAbilities(GameTestHelper helper) {
        AffixRoller roller =
                new AffixRoller(SlopMobAffixes.CONFIG.get(), helper.getLevel().getRandom());
        Set<String> ironSeen = new HashSet<>();
        for (int i = 0; i < ROLLS; i++) {
            List<Keyword> iron = roller.rollKeywords(Tier.IRON, ENDERMITE, false);
            same(helper, 3, iron.size(), "iron upgrades");
            same(helper, 1, abilities(iron).size(), "iron abilities");
            ironSeen.addAll(abilities(iron));

            List<Keyword> diamond = roller.rollKeywords(Tier.DIAMOND, ENDERMITE, false);
            same(helper, 4, diamond.size(), "diamond upgrades");
            same(
                    helper,
                    Set.of("test_quake", "test_ward"),
                    Set.copyOf(abilities(diamond)),
                    "diamond abilities");

            for (Tier tier : List.of(Tier.LEATHER, Tier.GOLD, Tier.NETHERITE, Tier.NETHER_STAR)) {
                List<Keyword> other = roller.rollKeywords(tier, ENDERMITE, false);
                same(helper, List.of(), abilities(other), tier + " abilities");
            }
            // A called or split mob gets more keywords instead, as does a mob without abilities.
            for (Keyword keyword : roller.rollKeywords(Tier.DIAMOND, ENDERMITE, true)) {
                helper.assertTrue(keyword.kind() != Keyword.Kind.ABILITY, "called with ability");
            }
            same(helper, 4, roller.rollKeywords(Tier.DIAMOND, ENDERMITE, true).size(), "called");
            List<Keyword> husk = roller.rollKeywords(Tier.IRON, HUSK, false);
            same(helper, 3, husk.size(), "a mob without abilities");
            same(helper, List.of(), abilities(husk), "a husk's abilities");
        }
        same(helper, Set.of("test_jab", "test_burst"), ironSeen, "both iron abilities are rolled");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void anAbilityTurnedOffGivesAKeywordInstead(GameTestHelper helper) {
        AffixConfig d = AffixConfig.DEFAULT;
        Map<String, KeywordSettings> keywords = new LinkedHashMap<>(d.keywords());
        for (String id : List.of("test_jab", "test_burst")) {
            keywords.put(id, new KeywordSettings(false, 1, d.keyword(keyword(id)).values()));
        }
        AffixConfig config =
                new AffixConfig(
                        d.version(),
                        d.enabled(),
                        d.specificKeywordChance(),
                        d.excludedEntities(),
                        d.excludedMods(),
                        d.maxBlastDamage(),
                        d.unlocks(),
                        d.minibosses(),
                        d.cosmetics(),
                        d.aggro(),
                        d.tiers(),
                        d.rewards(),
                        keywords,
                        d.sizes(),
                        d.giants(),
                        d.bodies(),
                        d.farmLimit());
        AffixRoller roller = new AffixRoller(config, helper.getLevel().getRandom());
        for (int i = 0; i < ROLLS; i++) {
            List<Keyword> iron = roller.rollKeywords(Tier.IRON, ENDERMITE, false);
            same(helper, 3, iron.size(), "iron upgrades");
            same(helper, List.of(), abilities(iron), "abilities that are off");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void abilitiesAreSavedAndShownByInspectOnly(GameTestHelper helper) {
        Mob mob = spawn(helper, EntityType.ENDERMITE, Tier.IRON, keyword("test_jab"));
        String name = mob.getCustomName().getString();
        helper.assertFalse(name.contains("Jab"), "the name shows the ability: " + name);
        String inspect = AffixCommand.describe(mob).getString();
        helper.assertTrue(inspect.contains("test_jab"), inspect);

        CompoundTag saved = mob.saveWithoutId(new CompoundTag());
        Mob loaded = EntityType.ENDERMITE.create(helper.getLevel());
        loaded.load(saved);
        same(helper, AffixedMobs.get(mob), AffixedMobs.get(loaded), "after loading");
        mob.discard();
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theCommandsTakeAbilities(GameTestHelper helper) throws Exception {
        same(helper, Tier.IRON, AffixRequest.parse(ENDERMITE, "test_jab").tier(), "one");
        same(
                helper,
                Tier.DIAMOND,
                AffixRequest.parse(ENDERMITE, "test_quake test_ward").tier(),
                "two");
        helper.assertTrue(refused("netherite test_jab"), "a miniboss with an ability");
        helper.assertTrue(
                AffixRequest.suggestions(ENDERMITE, "").anyMatch("test_jab"::equals), "suggested");

        CommandDispatcher<CommandSourceStack> dispatcher =
                helper.getLevel().getServer().getCommands().getDispatcher();
        Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(TestMobs.POS));
        CommandSourceStack source =
                helper.getLevel()
                        .getServer()
                        .createCommandSourceStack()
                        .withPosition(at)
                        .withSuppressedOutput();
        same(helper, 1, dispatcher.execute("affix spawn endermite iron test_jab", source), "spawn");
        Mob mob =
                helper.getLevel()
                        .getEntitiesOfClass(
                                Mob.class,
                                helper.getBounds().inflate(1),
                                found -> found.getType() == EntityType.ENDERMITE)
                        .getFirst();
        mob.setNoAi(true);
        String move = "affix move " + mob.getStringUUID() + " test_jab";
        same(helper, 1, dispatcher.execute(move, source), "move");
        helper.assertTrue(Behaviors.isAttacking(mob), "not using it");
        try {
            dispatcher.execute(move, source);
            helper.fail("a second ability at once");
        } catch (CommandSyntaxException expected) {
            mob.discard();
        }
        helper.succeed();
    }

    private static boolean refused(String words) {
        try {
            AffixRequest.parse(ENDERMITE, words);
            return false;
        } catch (AffixRequest.InvalidRequestException e) {
            return true;
        }
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
    public void twoAbilitiesTakeTurns(GameTestHelper helper) {
        Mob mob =
                spawn(
                        helper,
                        EntityType.ENDERMITE,
                        Tier.IRON,
                        keyword("test_jab"),
                        keyword("test_burst"));
        Mob cow = victim(helper, TestMobs.POS.east(3));
        mob.setTarget(cow);
        helper.runAtTickTime(
                240,
                () -> {
                    List<TestAbilities.Event> seen = TestAbilities.seen(mob);
                    Set<String> used = new HashSet<>();
                    long free = 0;
                    long begun = 0;
                    String running = null;
                    for (TestAbilities.Event event : seen) {
                        String[] words = event.what().split(" ");
                        if (words[0].equals("begin")) {
                            helper.assertTrue(running == null, "two at once: " + seen);
                            helper.assertTrue(event.time() >= free, "too soon: " + seen);
                            running = words[1];
                            begun = event.time();
                            used.add(running);
                        } else if (words[0].equals("strike")) {
                            same(helper, running, words[1], "whose strike");
                            long windUp = words[1].equals("test_jab") ? 20 : 10;
                            same(helper, windUp, event.time() - begun, words[1] + " wind-up");
                        } else {
                            same(helper, running, words[1], "whose end");
                            running = null;
                            free = event.time() + 60;
                        }
                    }
                    same(helper, Set.of("test_jab", "test_burst"), used, "both were used");
                    helper.assertTrue(cow.getHealth() < cow.getMaxHealth(), "no harm done");
                    mob.discard();
                    cow.discard();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void vanillaAiGoesOnBetweenAbilities(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(0, 1, 0, 7, 1, 7)) {
            helper.setBlock(pos, Blocks.STONE);
        }
        Mob mob = spawn(helper, EntityType.ENDERMITE, Tier.IRON, keyword("test_jab"));
        Vec3 start = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 2, 4)));
        mob.moveTo(start.x, start.y, start.z, 0, 0);
        Mob cow = victim(helper, new BlockPos(7, 2, 4));
        mob.setTarget(cow);
        double[] apart = {0};
        helper.runAtTickTime(
                10,
                () -> {
                    mob.setNoAi(false);
                    helper.assertTrue(Behaviors.isImmobile(mob), "walking in the wind-up");
                });
        helper.runAtTickTime(
                30,
                () -> {
                    helper.assertFalse(Behaviors.isImmobile(mob), "held after the ability");
                    apart[0] = mob.distanceTo(cow);
                });
        helper.runAtTickTime(
                60,
                () -> {
                    helper.assertTrue(
                            mob.distanceTo(cow) < apart[0] - 1,
                            "its own AI did not take it closer");
                    mob.discard();
                    cow.discard();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void deathCancelsAnAbility(GameTestHelper helper) {
        Mob mob = spawn(helper, EntityType.ENDERMITE, Tier.IRON, keyword("test_jab"));
        Mob cow = victim(helper, TestMobs.POS.east(3));
        mob.setTarget(cow);
        helper.runAtTickTime(10, mob::kill);
        helper.runAtTickTime(
                50,
                () -> {
                    List<String> seen =
                            TestAbilities.seen(mob).stream()
                                    .map(TestAbilities.Event::what)
                                    .toList();
                    same(helper, List.of("begin test_jab", "end test_jab"), seen, "events");
                    near(helper, cow.getMaxHealth(), cow.getHealth(), "the cow's health");
                    cow.discard();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aPassiveCanSurviveOnceAndHoldTheMob(GameTestHelper helper) {
        Mob mob =
                spawn(
                        helper,
                        EntityType.ENDERMITE,
                        Tier.DIAMOND,
                        keyword("test_ward"),
                        keyword("test_quake"));
        Mob cow = victim(helper, TestMobs.POS.east(3));
        mob.setTarget(cow);
        helper.runAtTickTime(
                10,
                () -> {
                    helper.assertTrue(Behaviors.isAttacking(mob), "no quake yet");
                    mob.hurt(mob.damageSources().generic(), 1000);
                    helper.assertTrue(mob.isAlive(), "it died the first time");
                    helper.assertFalse(Behaviors.isAttacking(mob), "the hold did not cancel");
                    helper.assertTrue(Behaviors.isImmobile(mob), "not held");
                    helper.assertFalse(Behaviors.startMove(mob, "test_quake"), "used while held");
                });
        helper.runAtTickTime(
                100,
                () -> {
                    helper.assertFalse(TestAbilities.isHeld(mob), "still held");
                    mob.invulnerableTime = 0;
                    mob.hurt(mob.damageSources().generic(), 1000);
                    helper.assertFalse(mob.isAlive(), "it survived twice");
                    cow.discard();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void passivesSeeHitsAndPotionsAndChangeBites(GameTestHelper helper) {
        Mob mob = spawn(helper, EntityType.ENDERMITE, Tier.DIAMOND, keyword("test_ward"));
        Mob cow = victim(helper, TestMobs.POS.east(2));
        float bite = 2;
        cow.hurt(cow.damageSources().mobAttack(mob), bite);
        near(helper, cow.getMaxHealth() - bite, cow.getHealth(), "a plain bite");
        cow.setHealth(cow.getMaxHealth());
        cow.invulnerableTime = 0;
        cow.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100));
        cow.hurt(cow.damageSources().mobAttack(mob), bite);
        near(helper, cow.getMaxHealth() - bite * 2, cow.getHealth(), "a bite of the slowed");

        mob.hurt(mob.damageSources().generic(), 3);
        ThrownPotion potion = new ThrownPotion(helper.getLevel(), mob);
        potion.setItem(PotionContents.createItemStack(Items.SPLASH_POTION, Potions.SLOWNESS));
        potion.setPos(cow.position().add(0, 1, 0));
        potion.setDeltaMovement(0, -1, 0);
        helper.getLevel().addFreshEntity(potion);
        helper.runAtTickTime(
                20,
                () -> {
                    List<String> seen =
                            TestAbilities.seen(mob).stream()
                                    .map(TestAbilities.Event::what)
                                    .toList();
                    same(helper, List.of("hurt 3", "splash"), seen, "what it saw");
                    mob.discard();
                    cow.discard();
                    helper.succeed();
                });
    }

    /** A cow that stands still, for abilities to aim at. */
    private static Mob victim(GameTestHelper helper, BlockPos pos) {
        Mob cow = spawn(helper, EntityType.COW, Tier.NONE);
        Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(pos));
        cow.moveTo(at.x, at.y, at.z, 0, 0);
        return cow;
    }
}
