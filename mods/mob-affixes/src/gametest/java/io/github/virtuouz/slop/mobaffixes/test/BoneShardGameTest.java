package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.ZombieAbilityGameTest.player;
import static io.github.virtuouz.slop.mobaffixes.test.ZombieAbilityGameTest.remove;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.behavior.BoneShard;
import io.github.virtuouz.slop.mobaffixes.behavior.ThrowShardGoal;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.ArrayList;
import java.util.DoubleSummaryStatistics;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The Diamond skeleton throws shards of bone instead of using a bow (#87). */
public final class BoneShardGameTest implements FabricGameTest {
    private static final int ARENAS = 900;
    private static final int HALF = 20;
    // A new player and a new skeleton settle before anything is counted.
    private static final int FIGHT = 800;
    private static final int WIND_UP = 20;

    /**
     * The measure of the throw against the bow it replaces: a Diamond stray draws the same bow with
     * the same arrows, and both fight a player 8 blocks away without armor.
     */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = FIGHT + 100, batch = "shard_easy")
    public void throwsAsHardAndAsOftenAsTheBowOnEasy(GameTestHelper helper) {
        compare(helper, Difficulty.EASY, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = FIGHT + 100, batch = "shard_normal")
    public void throwsAsHardAndAsOftenAsTheBowOnNormal(GameTestHelper helper) {
        compare(helper, Difficulty.NORMAL, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = FIGHT + 100, batch = "shard_hard")
    public void throwsAsHardAndAsOftenAsTheBowOnHard(GameTestHelper helper) {
        compare(helper, Difficulty.HARD, 4);
    }

    private static void compare(GameTestHelper helper, Difficulty difficulty, int number) {
        ServerLevel level = helper.getLevel();
        Difficulty before = level.getDifficulty();
        level.getServer().setDifficulty(difficulty, true);
        List<Fight> fights = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            EntityType<? extends AbstractSkeleton> type =
                    i == 0 ? EntityType.STRAY : EntityType.SKELETON;
            fights.add(Fight.of(helper, ARENAS + number + i, type, 8));
        }
        helper.onEachTick(() -> fights.forEach(Fight::tick));
        helper.runAtTickTime(
                FIGHT,
                () -> {
                    level.getServer().setDifficulty(before, true);
                    Fight bow = fights.get(0);
                    Fight shard = fights.get(1);
                    bow.log(difficulty + " bow");
                    shard.log(difficulty + " shard");
                    fights.forEach(fight -> fight.end(helper));
                    TestMobs.near(helper, bow.interval(), shard.interval(), "ticks between shots");
                    double arrow = bow.damage().getAverage();
                    double bone = shard.damage().getAverage();
                    helper.assertTrue(
                            Math.abs(bone - arrow) <= arrow * 0.15,
                            "damage a hit: bow " + arrow + ", shard " + bone);
                    helper.assertTrue(
                            shard.hits.size() * 10 >= shard.shots.size() * 6,
                            "shard hits " + shard.hits.size() + " of " + shard.shots.size());
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300, batch = "shard")
    public void armComesUpForAsLongAsTheDraw(GameTestHelper helper) {
        Fight fight = Fight.of(helper, ARENAS + 6, EntityType.SKELETON, 8);
        long[] up = {-1};
        helper.onEachTick(() -> {
            int shots = fight.shots.size();
            fight.tick();
            boolean winding = "bone_throw".equals(BossPoses.windingUp(fight.mob));
            if (winding && up[0] < 0) {
                up[0] = fight.ticks;
                helper.assertTrue(fight.mob.isAggressive(), "arms raised");
                helper.assertTrue(fight.mob.getMainHandItem().isEmpty(), "no bow");
            }
            if (fight.shots.size() > shots) {
                TestMobs.near(helper, WIND_UP, fight.ticks - up[0], "wind-up");
                fight.end(helper);
                helper.succeed();
            }
        });
    }

    /** The player steps aside as the shard leaves. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300, batch = "shard")
    public void aSidestepMissesIt(GameTestHelper helper) {
        dodge(
                helper,
                ARENAS + 7,
                fight -> {
                    Vec3 aside = fight.arena.spot(3, 8);
                    fight.player.teleportTo(aside.x, aside.y, aside.z);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300, batch = "shard")
    public void aWallStopsIt(GameTestHelper helper) {
        dodge(helper, ARENAS + 8, fight -> fight.arena.fill(-6, 1, 5, 6, 4, 5, Blocks.BEDROCK));
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300, batch = "shard")
    public void aShieldStopsIt(GameTestHelper helper) {
        dodge(
                helper,
                ARENAS + 9,
                fight -> {
                    ServerPlayer player = fight.player;
                    player.setYRot(180);
                    player.setYHeadRot(180);
                    player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
                    player.startUsingItem(InteractionHand.OFF_HAND);
                    // Nobody ticks a test player, and a shield needs a moment.
                    for (int i = 0; i < 8; i++) {
                        player.doTick();
                    }
                });
    }

    private interface Dodge {
        void now(Fight fight);
    }

    private static void dodge(GameTestHelper helper, int arena, Dodge dodge) {
        Fight fight = Fight.of(helper, arena, EntityType.SKELETON, 8);
        long[] thrown = {-1};
        helper.onEachTick(() -> {
            fight.tick();
            if (!fight.shots.isEmpty() && thrown[0] < 0) {
                thrown[0] = fight.ticks;
                dodge.now(fight);
            }
            if (thrown[0] >= 0 && fight.ticks == thrown[0] + 20) {
                helper.assertTrue(fight.hits.isEmpty(), "hit");
                helper.assertTrue(fight.flying() == 0, "still flying");
                fight.end(helper);
                helper.succeed();
            }
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "shard")
    public void onlyTheDiamondSkeletonLosesTheBow(GameTestHelper helper) {
        Arena arena = Arena.at(helper.getLevel(), ARENAS + 10, HALF);
        Mob diamond = armed(arena, EntityType.SKELETON, Tier.DIAMOND, 0);
        Mob iron = armed(arena, EntityType.SKELETON, Tier.IRON, 3);
        Mob stray = armed(arena, EntityType.STRAY, Tier.DIAMOND, 6);
        Mob bogged = armed(arena, EntityType.BOGGED, Tier.DIAMOND, -3);
        Mob wither = armed(arena, EntityType.WITHER_SKELETON, Tier.DIAMOND, -6);
        helper.runAfterDelay(
                2,
                () -> {
                    helper.assertTrue(diamond.getMainHandItem().isEmpty(), "Diamond keeps a bow");
                    for (Mob mob : List.of(iron, stray, bogged, wither)) {
                        helper.assertTrue(
                                mob.getMainHandItem().is(Items.BOW),
                                "no bow: " + mob.getType().getDescriptionId());
                    }
                    // A bow from a command goes too.
                    diamond.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
                });
        helper.runAfterDelay(
                5,
                () -> {
                    helper.assertTrue(diamond.getMainHandItem().isEmpty(), "bow given later");
                    helper.assertTrue(dropped(arena, Items.BOW) == 0, "his own bow is dropped");
                    helper.assertFalse(
                            diamond.wantsToPickUp(new ItemStack(Items.BOW)), "picks up a bow");
                    helper.assertFalse(
                            diamond.wantsToPickUp(new ItemStack(Items.IRON_SWORD)), "or a sword");
                    helper.assertTrue(
                            diamond.wantsToPickUp(new ItemStack(Items.IRON_HELMET)), "armor");
                    Mob frozen = diamond.convertTo(EntityType.STRAY, true);
                    helper.assertTrue(
                            frozen.getMainHandItem().is(Items.BOW), "the stray has no bow");
                    List.of(frozen, iron, stray, bogged, wither).forEach(Mob::discard);
                    helper.succeed();
                });
    }

    /** As a world from before this version has it: a Diamond skeleton with its bow. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "shard")
    public void aSavedSkeletonLosesItsBow(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Arena arena = Arena.at(level, ARENAS + 11, HALF);
        Mob saved = armed(arena, EntityType.SKELETON, Tier.DIAMOND, 0);
        saved.setGuaranteedDrop(EquipmentSlot.OFFHAND);
        CompoundTag data = new CompoundTag();
        // Not yet disarmed by a tick, and with a bow that a player lost.
        saved.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        saved.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.CROSSBOW));
        saved.save(data);
        saved.discard();
        Mob[] loaded = new Mob[1];
        helper.runAfterDelay(
                2,
                () -> {
                    loaded[0] = (Mob) EntityType.create(data, level).orElseThrow();
                    level.addFreshEntity(loaded[0]);
                });
        helper.runAfterDelay(
                5,
                () -> {
                    helper.assertTrue(loaded[0].getMainHandItem().isEmpty(), "main hand");
                    helper.assertTrue(loaded[0].getOffhandItem().isEmpty(), "off hand");
                    helper.assertTrue(
                            dropped(arena, Items.CROSSBOW) == 1, "the player's crossbow is lost");
                    helper.assertTrue(dropped(arena, Items.BOW) == 0, "his own bow is dropped");
                    loaded[0].discard();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "shard")
    public void dropsBonesInPlaceOfArrows(GameTestHelper helper) {
        Arena arena = Arena.at(helper.getLevel(), ARENAS + 12, HALF);
        List<Mob> mobs = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            mobs.add(armed(arena, EntityType.SKELETON, Tier.DIAMOND, i % 10 - 5));
        }
        helper.runAfterDelay(2, () -> mobs.forEach(Mob::kill));
        helper.runAfterDelay(
                5,
                () -> {
                    helper.assertTrue(dropped(arena, Items.ARROW) == 0, "arrows");
                    helper.assertTrue(dropped(arena, Items.BOW) == 0, "bows");
                    helper.assertTrue(dropped(arena, Items.BONE) > 0, "bones");
                    helper.succeed();
                });
    }

    /** A skeleton with a bow and no goals that would take it anywhere. */
    private static Mob armed(
            Arena arena, EntityType<? extends AbstractSkeleton> type, Tier tier, int side) {
        Mob mob = type.create(arena.level());
        mob.moveTo(arena.spot(side, 0));
        mob.setPersistenceRequired();
        mob.setNoAi(true);
        mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        AffixedMobs.assign(mob, tier, List.of(), false);
        arena.level().addFreshEntity(mob);
        return mob;
    }

    private static int dropped(Arena arena, net.minecraft.world.item.Item item) {
        return arena.level().getEntitiesOfClass(ItemEntity.class, box(arena)).stream()
                .filter(entity -> entity.getItem().is(item))
                .mapToInt(entity -> entity.getItem().getCount())
                .sum();
    }

    private static AABB box(Arena arena) {
        BlockPos floor = arena.floor();
        return new AABB(floor).inflate(HALF, 12, HALF);
    }

    /** A skeleton that stands still and fights a player, and what is counted of it. */
    private static final class Fight {
        private final Arena arena;
        private final AbstractSkeleton mob;
        private final ServerPlayer player;
        private final Set<Projectile> seen = new HashSet<>();
        private final List<Long> shots = new ArrayList<>();
        private final List<Float> hits = new ArrayList<>();
        private long ticks;

        private Fight(Arena arena, AbstractSkeleton mob, ServerPlayer player) {
            this.arena = arena;
            this.mob = mob;
            this.player = player;
        }

        static Fight of(
                GameTestHelper helper,
                int number,
                EntityType<? extends AbstractSkeleton> type,
                int ahead) {
            ServerLevel level = helper.getLevel();
            Arena arena = Arena.at(level, number, HALF);
            ServerPlayer player = player(helper, arena.spot(0, ahead));
            player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            player.setHealth(1000);
            AbstractSkeleton mob = type.create(level);
            mob.moveTo(arena.spot(0, 0));
            mob.setPersistenceRequired();
            mob.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, -1));
            // It draws and throws where it stands.
            mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            AffixedMobs.assign(mob, Tier.DIAMOND, List.of(), false);
            if (type == EntityType.STRAY) {
                mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
            }
            level.addFreshEntity(mob);
            mob.removeAllGoals(goal ->
                    !(goal instanceof RangedBowAttackGoal || goal instanceof ThrowShardGoal));
            mob.setTarget(player);
            return new Fight(arena, mob, player);
        }

        void tick() {
            ticks++;
            mob.setTarget(player);
            for (Projectile projectile :
                    arena.level().getEntitiesOfClass(Projectile.class, box(arena))) {
                if (projectile.getOwner() == mob && seen.add(projectile)) {
                    shots.add(ticks);
                    if (mob.getType() == EntityType.SKELETON
                            && !(projectile instanceof BoneShard)) {
                        throw new IllegalStateException("shot " + projectile);
                    }
                }
            }
            float lost = 1000 - player.getHealth();
            if (lost > 0) {
                hits.add(lost);
                player.setHealth(1000);
            }
            // Nobody ticks a test player, whose safety after a hit would never end.
            player.invulnerableTime = 0;
            player.teleportTo(player.getX(), arena.floor().getY() + 1, player.getZ());
        }

        long flying() {
            return arena.level().getEntitiesOfClass(BoneShard.class, box(arena)).size();
        }

        /** The most common number of ticks between two shots. */
        long interval() {
            List<Long> gaps = new ArrayList<>();
            for (int i = 1; i < shots.size(); i++) {
                gaps.add(shots.get(i) - shots.get(i - 1));
            }
            return gaps.stream().sorted().toList().get(gaps.size() / 2);
        }

        DoubleSummaryStatistics damage() {
            return hits.stream().mapToDouble(Float::doubleValue).summaryStatistics();
        }

        void log(String what) {
            DoubleSummaryStatistics damage = damage();
            SlopMobAffixes.LOGGER.info(
                    "MEASURE {}: {} shots, {} ticks apart, {} hits, damage {} to {}, mean {}",
                    what,
                    shots.size(),
                    interval(),
                    hits.size(),
                    damage.getMin(),
                    damage.getMax(),
                    String.format("%.2f", damage.getAverage()));
        }

        void end(GameTestHelper helper) {
            mob.discard();
            seen.forEach(Projectile::discard);
            remove(helper, player);
        }
    }
}
