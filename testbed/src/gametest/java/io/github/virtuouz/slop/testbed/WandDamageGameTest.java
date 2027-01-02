package io.github.virtuouz.slop.testbed;

import static io.github.virtuouz.slop.magic.SlopMagic.id;

import io.github.virtuouz.slop.core.api.gear.bench.BenchOffer;
import io.github.virtuouz.slop.core.api.gear.bench.BenchView;
import io.github.virtuouz.slop.magic.impl.MagicConfig;
import io.github.virtuouz.slop.magic.impl.MagicItems;
import io.github.virtuouz.slop.magic.impl.cast.Casting;
import io.github.virtuouz.slop.weapons.impl.Rework;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.slf4j.LoggerFactory;

public final class WandDamageGameTest implements FabricGameTest {
    private static final String BATCH = "wand_damage";
    private static MagicConfig previous;

    // The testbed keeps settings between runs. Compare fresh defaults.
    @BeforeBatch(batch = BATCH)
    public void defaults(ServerLevel level) {
        previous = MagicConfig.get();
        MagicConfig.file().save(MagicConfig.DEFAULT);
    }

    @AfterBatch(batch = BATCH)
    public void restore(ServerLevel level) {
        MagicConfig.file().save(previous);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH, timeoutTicks = 160)
    public void bare(GameTestHelper h) {
        compare(h, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH, timeoutTicks = 160)
    public void iron(GameTestHelper h) {
        compare(h, true);
    }

    private static ItemStack crystal(GameTestHelper h) {
        var level = h.getLevel();
        var head =
                level.getRecipeManager()
                        .byKey(id("iron_pronged_crystal"))
                        .orElseThrow()
                        .value()
                        .getResultItem(level.registryAccess())
                        .copy();
        var view =
                new BenchView(
                        level.registryAccess(), head, ItemStack.EMPTY, ItemStack.EMPTY, false);
        return ((BenchOffer.Change) Rework.offer(view, id("wand_grip").toString())).result();
    }

    private static final class Lane {
        final ServerPlayer player;
        final Mob target;
        final Vec3 start;
        final List<Float> damage = new ArrayList<>();
        final List<Integer> times = new ArrayList<>();
        float health = 200;

        Lane(GameTestHelper h, double x, ItemStack item, boolean iron) {
            player = SwingEffectGameTest.player(h, item, new Vec3(x, 2, 1.5));
            start = player.position();
            if (MagicItems.holdsWand(player)) player.setXRot(20);
            target = h.spawnWithNoFreeWill(EntityType.COW, new Vec3(x, 2, 3.25));
            target.setNoAi(true);
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
            target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            target.setHealth(health);
            if (iron) {
                target.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                target.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
                target.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
                target.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
            }
        }

        void tick(int tick) {
            if (target.getHealth() < health) {
                damage.add(health - target.getHealth());
                times.add(tick);
                health = target.getHealth();
            }
            // Step back after each four-cut phrase.
            if (tick % 51 == 0) player.setPos(start);
            if (MagicItems.holdsWand(player)) Casting.attack(player);
            else Cuts.tap(player);
        }

        double dps() {
            // Skip the opening shot. The server accepts the second a tick early.
            // Measure eight intervals to include two whole sword phrases.
            return damage.stream().skip(1).limit(8).mapToDouble(Float::doubleValue).sum()
                    * 20
                    / (times.get(9) - times.get(1));
        }

        @Override
        public String toString() {
            return player.getMainHandItem()
                    + " "
                    + damage
                    + " at "
                    + times
                    + (times.size() < 10 ? "" : " DPS " + dps());
        }
    }

    private static void compare(GameTestHelper h, boolean iron) {
        var sword =
                new Lane(
                        h,
                        1,
                        GearWorthGameTest.set(h, "iron", RandomSource.create(786)).getFirst(),
                        iron);
        var crafted = new Lane(h, 3.5, crystal(h), iron);
        var prototype = new Lane(h, 6.5, new ItemStack(MagicItems.WAND), iron);
        var lanes = List.of(sword, crafted, prototype);
        for (int i = 0; i < 135; i++) {
            int tick = i;
            h.runAfterDelay(i + 3, () -> lanes.forEach(lane -> lane.tick(tick)));
        }
        h.runAfterDelay(
                139,
                () -> {
                    String result = "Iron armor " + iron + " " + lanes;
                    LoggerFactory.getLogger("wand").info(result);
                    for (var lane : lanes) {
                        h.assertTrue(
                                lane.target.getArmorValue() == (iron ? 15 : 0),
                                "Unexpected armor " + lane.target.getArmorValue());
                        lane.target.discard();
                        h.getLevel().getServer().getPlayerList().remove(lane.player);
                    }
                    h.assertTrue(lanes.stream().allMatch(lane -> lane.times.size() >= 10), result);
                    double share = prototype.dps() / sword.dps();
                    h.assertTrue(Math.abs(share - (iron ? .349 : .442)) < .01, result);
                    h.assertTrue(
                            Math.abs(prototype.damage.getFirst() - (iron ? 1.125 : 2.5)) < .001,
                            result);
                    // The crystal was already below half. Keep its damage intact.
                    h.assertTrue(Math.abs(crafted.dps() - (iron ? 2.072 : 4.599)) < .01, result);
                    h.assertTrue(crafted.dps() < sword.dps() * .5, result);
                    h.succeed();
                });
    }
}
