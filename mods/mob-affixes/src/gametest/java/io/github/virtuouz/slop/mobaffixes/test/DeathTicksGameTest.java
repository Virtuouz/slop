package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.POS;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.spawn;

import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

/** The tests have a table of their own, which only names a Nether Star husk. */
public final class DeathTicksGameTest implements FabricGameTest {
    private static final int LONG = 40;
    private static final int USUAL = 20;

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void onlyWhatTheTableNamesStaysLonger(GameTestHelper helper) {
        Mob named = spawn(helper, EntityType.HUSK, Tier.NETHER_STAR);
        List<Mob> others =
                List.of(
                        spawn(helper, EntityType.HUSK, Tier.NETHERITE),
                        spawn(helper, EntityType.HUSK, Tier.LEATHER),
                        spawn(helper, EntityType.ZOMBIE, Tier.IRON),
                        helper.spawnWithNoFreeWill(EntityType.COW, POS));
        named.kill();
        others.forEach(Mob::kill);
        helper.succeedWhen(() -> {
            helper.assertTrue(named.isRemoved(), "still there");
            same(helper, LONG, named.deathTime, "ticks of the one in the table");
            for (Mob other : others) {
                helper.assertTrue(other.isRemoved(), other + " still there");
                same(helper, USUAL, other.deathTime, "ticks of " + other);
            }
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void lootFallsOnceAndAtOnce(GameTestHelper helper) {
        Mob boss = killedWithLoot(helper);
        helper.succeedWhen(() -> {
            helper.assertTrue(boss.isRemoved(), "still there");
            same(helper, LONG, boss.deathTime, "ticks");
            nothingMore(helper, boss);
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aLongDeathGoesOnAfterLoading(GameTestHelper helper) {
        Mob boss = killedWithLoot(helper);
        Mob[] loaded = new Mob[1];
        helper.onEachTick(() -> {
            // Later than an ordinary body would have gone.
            if (loaded[0] != null || boss.deathTime < USUAL + 5) {
                return;
            }
            int before = boss.deathTime;
            CompoundTag saved = new CompoundTag();
            helper.assertTrue(boss.save(saved), "the dying are saved");
            boss.discard();
            loaded[0] = (Mob) EntityType.loadEntityRecursive(saved, helper.getLevel(), mob -> mob);
            helper.getLevel().addWithUUID(loaded[0]);
            same(helper, before, loaded[0].deathTime, "ticks so far");
            helper.assertTrue(loaded[0].isDeadOrDying(), "back to life");
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(loaded[0] != null && loaded[0].isRemoved(), "still there");
            same(helper, LONG, loaded[0].deathTime, "ticks in all");
            nothingMore(helper, loaded[0]);
        });
    }

    /** Killed by a player. What fell with the blow is checked and taken away. */
    private static Mob killedWithLoot(GameTestHelper helper) {
        Mob boss = spawn(helper, EntityType.HUSK, Tier.NETHER_STAR);
        boss.setItemSlot(EquipmentSlot.OFFHAND, Items.DRAGON_EGG.getDefaultInstance());
        boss.setGuaranteedDrop(EquipmentSlot.OFFHAND);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        boss.hurt(helper.getLevel().damageSources().playerAttack(player), 100_000);
        helper.assertTrue(boss.isDeadOrDying() && !boss.isRemoved(), "dying");
        same(
                helper,
                1,
                near(helper, boss, ItemEntity.class).stream()
                        .filter(drop -> drop.getItem().is(Items.DRAGON_EGG))
                        .mapToInt(drop -> drop.getItem().getCount())
                        .sum(),
                "eggs with the blow");
        helper.assertTrue(
                !near(helper, boss, ExperienceOrb.class).isEmpty(), "experience with the blow");
        near(helper, boss, ItemEntity.class).forEach(Entity::discard);
        near(helper, boss, ExperienceOrb.class).forEach(Entity::discard);
        return boss;
    }

    private static void nothingMore(GameTestHelper helper, Mob boss) {
        helper.assertTrue(near(helper, boss, ItemEntity.class).isEmpty(), "loot a second time");
        helper.assertTrue(
                near(helper, boss, ExperienceOrb.class).isEmpty(), "experience a second time");
    }

    private static <T extends Entity> List<T> near(GameTestHelper helper, Mob boss, Class<T> type) {
        return helper.getLevel().getEntitiesOfClass(type, boss.getBoundingBox().inflate(3));
    }
}
